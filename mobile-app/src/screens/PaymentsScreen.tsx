import { useMemo, useState } from "react";
import { useQuery } from "@tanstack/react-query";
import { Alert, FlatList, ScrollView, StyleSheet, Text, TouchableOpacity, View } from "react-native";
import { listOutstandingInvoicesForCustomer } from "../api/invoices";
import { useCart } from "../cart/CartContext";
import { useSync } from "../offline/SyncContext";
import type { PendingPayment, PendingPaymentStage } from "../offline/types";
import type { InvoiceResponse, PaymentMethod } from "../api/types";
import { Card } from "../components/Card";
import { AppTextField } from "../components/AppTextField";
import { Chip } from "../components/Chip";
import { PrimaryButton } from "../components/Button";
import { EmptyState } from "../components/EmptyState";
import { LoadingState } from "../components/LoadingState";
import { StatusBadge, syncStageTone } from "../components/StatusBadge";
import { spacing, useAppTheme, type AppColors, type AppTypography } from "../theme";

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
  const { colors, typography } = useAppTheme();
  const styles = useMemo(() => makeStyles(colors, typography), [colors, typography]);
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
        <EmptyState icon="person-outline" title="No customer selected" message="Pick one on the Customers tab first." />
      </View>
    );
  }

  return (
    <ScrollView style={styles.container} contentContainerStyle={styles.content}>
      <Card style={styles.card}>
        <Text style={typography.sectionTitle}>Customer</Text>
        <Text style={typography.cardTitle}>
          {customer.name} ({customer.customerCode})
        </Text>
        <Text style={typography.bodyMuted}>Outstanding balance: {customer.outstandingBalance}</Text>
      </Card>

      <Text style={styles.sectionHeading}>Outstanding Invoices</Text>
      {isLoading ? (
        <LoadingState />
      ) : outstandingInvoices.length === 0 ? (
        <Card style={styles.card}>
          <EmptyState icon="checkmark-done-outline" title="No outstanding invoices" />
        </Card>
      ) : (
        <Card style={styles.card}>
          <FlatList
            data={outstandingInvoices}
            keyExtractor={(invoice) => invoice.id}
            scrollEnabled={false}
            renderItem={({ item: invoice }) => {
              const allocation = allocations.find((a) => a.invoiceId === invoice.id);
              return (
                <View style={styles.invoiceRow}>
                  <View style={{ flex: 1 }}>
                    <Text style={typography.cardTitle}>{invoice.invoiceNumber}</Text>
                    <Text style={typography.bodyMuted}>
                      Due {invoice.dueDate ?? "—"} · Balance {invoice.balanceDue}
                    </Text>
                  </View>
                  {allocation && <StatusBadge label={`Apply ${allocation.amount.toFixed(2)}`} tone="success" />}
                </View>
              );
            }}
          />
          <View style={styles.divider} />
          <Text style={typography.bodyMuted}>Total outstanding: {totalOutstanding.toFixed(2)}</Text>
        </Card>
      )}

      <Text style={styles.sectionHeading}>Collect Payment</Text>
      <Card style={styles.card}>
        <AppTextField
          placeholder="Amount"
          keyboardType="decimal-pad"
          value={amountText}
          onChangeText={setAmountText}
          style={styles.amountInput}
        />
        <View style={styles.methodRow}>
          {PAYMENT_METHODS.map((method) => (
            <Chip
              key={method}
              label={method.replace("_", " ")}
              active={paymentMethod === method}
              onPress={() => setPaymentMethod(method)}
            />
          ))}
        </View>
        {isAmountValid && amount > totalOutstanding && totalOutstanding > 0 && (
          <View style={styles.warningBanner}>
            <Text style={styles.warningText}>
              This exceeds the total outstanding - the extra {(amount - totalOutstanding).toFixed(2)} will be
              recorded as an advance (unallocated) payment.
            </Text>
          </View>
        )}
        <Text style={[typography.caption, styles.note]}>
          Recording a payment works fully offline: it's saved to this device immediately and synced to the
          server automatically once a connection is available.
        </Text>
        <PrimaryButton
          label={isSubmitting ? "Queuing…" : "Record Payment"}
          onPress={handleSubmit}
          disabled={!isAmountValid}
          loading={isSubmitting}
          fullWidth
        />
      </Card>

      {pendingPayments.length > 0 && (
        <Card style={styles.card}>
          <View style={styles.pendingHeader}>
            <Text style={typography.sectionTitle}>Offline sync queue</Text>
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
        </Card>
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

function PendingPaymentRow({ payment, onRetry }: { payment: PendingPayment; onRetry: () => void }) {
  const { colors, typography } = useAppTheme();
  const styles = useMemo(() => makeStyles(colors, typography), [colors, typography]);
  return (
    <View style={styles.pendingRow}>
      <View style={styles.pendingInfo}>
        <Text style={typography.body}>{payment.customerName}</Text>
        <Text style={typography.caption}>
          {payment.paymentMethod.replace("_", " ")} · {payment.amount.toFixed(2)}
          {payment.serverPaymentNumber ? ` · ${payment.serverPaymentNumber}` : ""}
        </Text>
        <StatusBadge label={stageLabel(payment.stage)} tone={syncStageTone(payment.stage)} />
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

const makeStyles = (colors: AppColors, typography: AppTypography) => StyleSheet.create({
  container: { flex: 1, backgroundColor: colors.background },
  content: { padding: spacing.lg },
  card: { padding: spacing.md, marginBottom: spacing.lg },
  sectionHeading: { ...typography.sectionTitle, marginBottom: spacing.sm },
  invoiceRow: {
    flexDirection: "row",
    justifyContent: "space-between",
    alignItems: "center",
    paddingVertical: spacing.sm,
    borderTopWidth: 1,
    borderTopColor: colors.border,
  },
  divider: { height: 1, backgroundColor: colors.border, marginTop: spacing.sm, marginBottom: spacing.sm },
  amountInput: { fontSize: 20 },
  methodRow: { flexDirection: "row", flexWrap: "wrap", marginBottom: spacing.sm },
  warningBanner: { backgroundColor: colors.warningBg, borderRadius: 8, padding: spacing.sm, marginBottom: spacing.md },
  warningText: { color: colors.warning, fontSize: 12 },
  note: { marginBottom: spacing.md },
  pendingHeader: { flexDirection: "row", justifyContent: "space-between", alignItems: "center", marginBottom: spacing.sm },
  syncNowText: { color: colors.secondary, fontWeight: "600", fontSize: 13 },
  pendingRow: {
    flexDirection: "row",
    justifyContent: "space-between",
    alignItems: "center",
    paddingVertical: spacing.sm,
    borderTopWidth: 1,
    borderTopColor: colors.border,
    gap: spacing.xs,
  },
  pendingInfo: { flex: 1, gap: 3 },
  pendingError: { fontSize: 11, color: colors.error },
  retryButton: { borderWidth: 1, borderColor: colors.secondary, borderRadius: 6, paddingVertical: 4, paddingHorizontal: 10 },
  retryButtonText: { color: colors.secondary, fontWeight: "600", fontSize: 12 },
});
