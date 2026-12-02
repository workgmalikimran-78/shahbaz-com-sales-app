import { useMemo, useState } from "react";
import { useQuery } from "@tanstack/react-query";
import {
  ActivityIndicator,
  Alert,
  FlatList,
  ScrollView,
  StyleSheet,
  Text,
  TouchableOpacity,
  TextInput,
  View,
} from "react-native";
import { listOutstandingInvoicesForCustomer } from "../api/invoices";
import { useCart } from "../cart/CartContext";
import { useSync } from "../offline/SyncContext";
import type { PendingPayment, PendingPaymentStage } from "../offline/types";
import type { InvoiceResponse, PaymentMethod } from "../api/types";

const PAYMENT_METHODS: PaymentMethod[] = ["CASH", "BANK_TRANSFER", "CHEQUE", "OTHER"];

/**
 * Allocates a payment across a customer's outstanding invoices oldest-due-date-first (a
 * standard, explainable collections default) rather than letting the salesman hand-pick
 * per-invoice amounts - full allocation control is a web/admin concern (see
 * docs/WEB_APP_DESIGN.md), this keeps the field flow to one number. Any amount left over after
 * every outstanding invoice is covered is submitted unallocated, which the backend accepts as
 * an advance payment (see PaymentApplicationService.recordPayment).
 */
function allocateFifo(
  invoices: InvoiceResponse[],
  amount: number,
): { invoiceId: string; invoiceNumber: string; amount: number }[] {
  let remaining = amount;
  const allocations: { invoiceId: string; invoiceNumber: string; amount: number }[] = [];
  for (const invoice of invoices) {
    if (remaining <= 0) {
      break;
    }
    const due = Number(invoice.balanceDue);
    const allocated = Math.min(remaining, due);
    if (allocated > 0) {
      allocations.push({
        invoiceId: invoice.id,
        invoiceNumber: invoice.invoiceNumber,
        amount: Math.round(allocated * 100) / 100,
      });
      remaining -= allocated;
    }
  }
  return allocations;
}

export function PaymentsScreen() {
  const { customer } = useCart();
  const { pendingPayments, isSyncing, enqueuePayment, syncNow, retryPayment } = useSync();
  const [amountText, setAmountText] = useState("");
  const [paymentMethod, setPaymentMethod] = useState<PaymentMethod>("CASH");
  const [isSubmitting, setIsSubmitting] = useState(false);

  // outstandingOnly + sort=dueDate,asc are applied server-side (see api/invoices.ts) - the FIFO
  // allocation below needs the complete outstanding set for this one customer, not just a page
  // of it, which is why this is a generous single fetch rather than paginated/infinite-scroll.
  const { data, isLoading } = useQuery({
    queryKey: ["invoices", "customer", customer?.id, "outstanding"],
    queryFn: () => listOutstandingInvoicesForCustomer(customer!.id),
    enabled: Boolean(customer),
  });

  const outstandingInvoices = useMemo(() => data?.content ?? [], [data]);

  const amount = Number(amountText);
  const isAmountValid = amountText.length > 0 && !Number.isNaN(amount) && amount > 0;
  const allocations = useMemo(
    () => (isAmountValid ? allocateFifo(outstandingInvoices, amount) : []),
    [outstandingInvoices, amount, isAmountValid],
  );
  const totalOutstanding = outstandingInvoices.reduce((sum, inv) => sum + Number(inv.balanceDue), 0);

  async function handleSubmit() {
    if (!customer || !isAmountValid) {
      return;
    }
    setIsSubmitting(true);
    try {
      await enqueuePayment(customer.id, customer.name, amount, paymentMethod, allocations);
      setAmountText("");
      Alert.alert(
        "Payment queued",
        "This payment is saved on this device and will sync automatically once a connection is available.",
      );
    } catch (error) {
      Alert.alert(
        "Could not save payment",
        error instanceof Error ? error.message : "The payment could not be saved to this device.",
      );
    } finally {
      setIsSubmitting(false);
    }
  }

  if (!customer) {
    return (
      <View style={styles.container}>
        <Text style={styles.empty}>No customer selected — pick one on the Customers tab first.</Text>
      </View>
    );
  }

  return (
    <ScrollView style={styles.container} contentContainerStyle={styles.content}>
      <View style={styles.card}>
        <Text style={styles.cardLabel}>Customer</Text>
        <Text style={styles.customerName}>
          {customer.name} ({customer.customerCode})
        </Text>
        <Text style={styles.meta}>Outstanding balance: {customer.outstandingBalance}</Text>
      </View>

      <Text style={styles.sectionTitle}>Outstanding Invoices</Text>
      {isLoading ? (
        <ActivityIndicator style={styles.loader} />
      ) : outstandingInvoices.length === 0 ? (
        <Text style={styles.empty}>No outstanding invoices for this customer.</Text>
      ) : (
        <View style={styles.card}>
          <FlatList
            data={outstandingInvoices}
            keyExtractor={(invoice) => invoice.id}
            scrollEnabled={false}
            renderItem={({ item: invoice }) => {
              const allocation = allocations.find((a) => a.invoiceId === invoice.id);
              return (
                <View style={styles.invoiceRow}>
                  <View style={{ flex: 1 }}>
                    <Text style={styles.invoiceNumber}>{invoice.invoiceNumber}</Text>
                    <Text style={styles.meta}>
                      Due {invoice.dueDate ?? "—"} · Balance {invoice.balanceDue}
                    </Text>
                  </View>
                  {allocation && (
                    <Text style={styles.allocationTag}>Apply {allocation.amount.toFixed(2)}</Text>
                  )}
                </View>
              );
            }}
          />
          <View style={styles.divider} />
          <Text style={styles.meta}>Total outstanding: {totalOutstanding.toFixed(2)}</Text>
        </View>
      )}

      <Text style={styles.sectionTitle}>Collect Payment</Text>
      <View style={styles.card}>
        <TextInput
          style={styles.amountInput}
          placeholder="Amount"
          keyboardType="decimal-pad"
          value={amountText}
          onChangeText={setAmountText}
        />
        <View style={styles.methodRow}>
          {PAYMENT_METHODS.map((method) => (
            <TouchableOpacity
              key={method}
              style={[styles.methodButton, paymentMethod === method && styles.methodButtonSelected]}
              onPress={() => setPaymentMethod(method)}
            >
              <Text
                style={[styles.methodButtonText, paymentMethod === method && styles.methodButtonTextSelected]}
              >
                {method.replace("_", " ")}
              </Text>
            </TouchableOpacity>
          ))}
        </View>
        {isAmountValid && amount > totalOutstanding && totalOutstanding > 0 && (
          <Text style={styles.note}>
            This exceeds the total outstanding - the extra {(amount - totalOutstanding).toFixed(2)} will be
            recorded as an advance (unallocated) payment.
          </Text>
        )}
        <Text style={styles.note}>
          Recording a payment works fully offline: it's saved to this device immediately and synced to the
          server automatically once a connection is available.
        </Text>
        <TouchableOpacity
          style={[styles.submitButton, (!isAmountValid || isSubmitting) && styles.submitButtonDisabled]}
          onPress={handleSubmit}
          disabled={!isAmountValid || isSubmitting}
        >
          <Text style={styles.submitButtonText}>{isSubmitting ? "Queuing…" : "Record Payment"}</Text>
        </TouchableOpacity>
      </View>

      {pendingPayments.length > 0 && (
        <View style={styles.pendingSection}>
          <View style={styles.pendingHeader}>
            <Text style={styles.sectionTitle}>Offline sync queue</Text>
            <TouchableOpacity onPress={() => syncNow()} disabled={isSyncing}>
              <Text style={styles.syncNowText}>{isSyncing ? "Syncing…" : "Sync now"}</Text>
            </TouchableOpacity>
          </View>
          <FlatList
            data={pendingPayments}
            keyExtractor={(payment) => payment.id}
            scrollEnabled={false}
            renderItem={({ item }) => <PendingPaymentRow payment={item} onRetry={() => retryPayment(item.id)} />}
          />
        </View>
      )}
    </ScrollView>
  );
}

function stageLabel(stage: PendingPaymentStage): string {
  switch (stage) {
    case "PENDING":
      return "Queued — awaiting sync";
    case "SYNCED":
      return "Synced";
    case "FAILED":
      return "Failed";
  }
}

function stageColor(stage: PendingPaymentStage): string {
  switch (stage) {
    case "SYNCED":
      return "#2e7d32";
    case "FAILED":
      return "#c62828";
    default:
      return "#946c00";
  }
}

function PendingPaymentRow({ payment, onRetry }: { payment: PendingPayment; onRetry: () => void }) {
  return (
    <View style={styles.pendingRow}>
      <View style={styles.pendingInfo}>
        <Text style={styles.pendingCustomer}>{payment.customerName}</Text>
        <Text style={styles.pendingMeta}>
          {payment.paymentMethod.replace("_", " ")} · {payment.amount.toFixed(2)}
          {payment.serverPaymentNumber ? ` · ${payment.serverPaymentNumber}` : ""}
        </Text>
        <Text style={[styles.pendingStage, { color: stageColor(payment.stage) }]}>
          {stageLabel(payment.stage)}
        </Text>
        {payment.stage === "FAILED" && payment.errorMessage && (
          <Text style={styles.pendingError}>{payment.errorMessage}</Text>
        )}
      </View>
      {payment.stage === "FAILED" && (
        <TouchableOpacity style={styles.retryButton} onPress={onRetry}>
          <Text style={styles.retryButtonText}>Retry</Text>
        </TouchableOpacity>
      )}
    </View>
  );
}

const styles = StyleSheet.create({
  container: { flex: 1, backgroundColor: "#f4f6f8" },
  content: { padding: 16 },
  card: { backgroundColor: "#fff", borderRadius: 8, padding: 12, marginBottom: 16 },
  cardLabel: { fontSize: 12, color: "#888", textTransform: "uppercase" },
  customerName: { fontSize: 16, fontWeight: "700", marginTop: 2 },
  meta: { fontSize: 13, color: "#666", marginTop: 2 },
  sectionTitle: { fontSize: 13, fontWeight: "700", color: "#333", textTransform: "uppercase", marginBottom: 8 },
  loader: { marginVertical: 20 },
  empty: { textAlign: "center", color: "#888", marginTop: 20 },
  invoiceRow: {
    flexDirection: "row",
    justifyContent: "space-between",
    alignItems: "center",
    paddingVertical: 8,
    borderTopWidth: 1,
    borderTopColor: "#eee",
  },
  invoiceNumber: { fontSize: 14, fontWeight: "600" },
  allocationTag: { fontSize: 13, fontWeight: "700", color: "#1b5e20" },
  divider: { height: 1, backgroundColor: "#eee", marginTop: 8, marginBottom: 6 },
  amountInput: {
    borderWidth: 1,
    borderColor: "#ddd",
    borderRadius: 8,
    paddingHorizontal: 12,
    paddingVertical: 10,
    fontSize: 18,
    marginBottom: 12,
  },
  methodRow: { flexDirection: "row", flexWrap: "wrap", gap: 8, marginBottom: 8 },
  methodButton: {
    borderWidth: 1,
    borderColor: "#ccc",
    borderRadius: 20,
    paddingVertical: 6,
    paddingHorizontal: 14,
  },
  methodButtonSelected: { backgroundColor: "#1565c0", borderColor: "#1565c0" },
  methodButtonText: { fontSize: 13, color: "#444" },
  methodButtonTextSelected: { color: "#fff", fontWeight: "600" },
  note: { fontSize: 12, color: "#946c00", marginBottom: 10 },
  submitButton: {
    backgroundColor: "#1b5e20",
    borderRadius: 8,
    paddingVertical: 12,
    alignItems: "center",
    marginTop: 4,
  },
  submitButtonDisabled: { backgroundColor: "#ccc" },
  submitButtonText: { color: "#fff", fontWeight: "700" },
  pendingSection: { backgroundColor: "#fff", borderRadius: 8, padding: 12 },
  pendingHeader: { flexDirection: "row", justifyContent: "space-between", alignItems: "center", marginBottom: 4 },
  syncNowText: { color: "#1565c0", fontWeight: "600", fontSize: 13 },
  pendingRow: {
    flexDirection: "row",
    justifyContent: "space-between",
    alignItems: "center",
    paddingVertical: 8,
    borderTopWidth: 1,
    borderTopColor: "#eee",
  },
  pendingInfo: { flex: 1, paddingRight: 8 },
  pendingCustomer: { fontSize: 14, fontWeight: "600" },
  pendingMeta: { fontSize: 12, color: "#666", marginTop: 1 },
  pendingStage: { fontSize: 12, fontWeight: "600", marginTop: 2 },
  pendingError: { fontSize: 11, color: "#c62828", marginTop: 1 },
  retryButton: { borderWidth: 1, borderColor: "#1565c0", borderRadius: 6, paddingVertical: 4, paddingHorizontal: 10 },
  retryButtonText: { color: "#1565c0", fontWeight: "600", fontSize: 12 },
});
