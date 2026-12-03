import { useState } from "react";
import { ActivityIndicator, Alert, ScrollView, StyleSheet, Text, TextInput, TouchableOpacity, View } from "react-native";
import { Ionicons } from "@expo/vector-icons";
import * as Sharing from "expo-sharing";
import { useAuth } from "../auth/AuthContext";
import { extractErrorMessage } from "../api/client";
import { downloadInvoicePdf, listInvoices, sendInvoiceEmail, sendInvoiceWhatsApp } from "../api/invoices";
import { listPayments } from "../api/payments";
import { useSync } from "../offline/SyncContext";
import { PaginatedFlatList } from "../components/PaginatedFlatList";
import { useDebouncedValue } from "../hooks/useDebouncedValue";
import { usePaginatedQuery } from "../hooks/usePaginatedQuery";
import type { InvoiceResponse, PaymentMethod, PaymentResponse } from "../api/types";

type Tab = "INVOICES" | "PAYMENTS";

const INVOICE_STATUSES: (InvoiceResponse["status"] | "ALL")[] = ["ALL", "ISSUED", "PARTIALLY_PAID", "PAID", "VOID"];
const PAYMENT_STATUSES: (PaymentResponse["status"] | "ALL")[] = ["ALL", "RECORDED", "ALLOCATED", "REVERSED"];
const PAYMENT_METHODS: (PaymentMethod | "ALL")[] = ["ALL", "CASH", "BANK_TRANSFER", "CHEQUE", "OTHER"];

/** "YYYY-MM-DD" (or partial) -> start-of-day ISO instant, or undefined if not a valid date yet. */
function toFromInstant(dateText: string): string | undefined {
  if (!/^\d{4}-\d{2}-\d{2}$/.test(dateText)) {
    return undefined;
  }
  const date = new Date(`${dateText}T00:00:00`);
  return Number.isNaN(date.getTime()) ? undefined : date.toISOString();
}

/** Same as toFromInstant but end-of-day, for the "to" bound of a date range. */
function toToInstant(dateText: string): string | undefined {
  if (!/^\d{4}-\d{2}-\d{2}$/.test(dateText)) {
    return undefined;
  }
  const date = new Date(`${dateText}T23:59:59.999`);
  return Number.isNaN(date.getTime()) ? undefined : date.toISOString();
}

export function HistoryScreen() {
  const { user } = useAuth();
  const { isOnline } = useSync();
  const [tab, setTab] = useState<Tab>("INVOICES");
  const [printingId, setPrintingId] = useState<string | null>(null);
  const [emailingId, setEmailingId] = useState<string | null>(null);
  const [whatsAppingId, setWhatsAppingId] = useState<string | null>(null);

  // Invoice filters
  const [invoiceSearch, setInvoiceSearch] = useState("");
  const [invoiceStatus, setInvoiceStatus] = useState<(typeof INVOICE_STATUSES)[number]>("ALL");
  const [invoiceFrom, setInvoiceFrom] = useState("");
  const [invoiceTo, setInvoiceTo] = useState("");
  const [invoiceSortAsc, setInvoiceSortAsc] = useState(false);
  const debouncedInvoiceSearch = useDebouncedValue(invoiceSearch);

  // Payment filters
  const [paymentSearch, setPaymentSearch] = useState("");
  const [paymentStatus, setPaymentStatus] = useState<(typeof PAYMENT_STATUSES)[number]>("ALL");
  const [paymentMethodFilter, setPaymentMethodFilter] = useState<(typeof PAYMENT_METHODS)[number]>("ALL");
  const [paymentFrom, setPaymentFrom] = useState("");
  const [paymentTo, setPaymentTo] = useState("");
  const [paymentSortAsc, setPaymentSortAsc] = useState(false);
  const debouncedPaymentSearch = useDebouncedValue(paymentSearch);

  const invoicesResult = usePaginatedQuery({
    queryKey: [
      "invoices",
      "mine",
      user?.id,
      debouncedInvoiceSearch,
      invoiceStatus,
      invoiceFrom,
      invoiceTo,
      invoiceSortAsc,
    ],
    queryFn: (page) =>
      listInvoices(
        {
          salesmanId: user?.id,
          invoiceNumberPrefix: debouncedInvoiceSearch || undefined,
          status: invoiceStatus === "ALL" ? undefined : invoiceStatus,
          from: toFromInstant(invoiceFrom),
          to: toToInstant(invoiceTo),
          sort: `createdAt,${invoiceSortAsc ? "asc" : "desc"}`,
        },
        page,
      ),
    enabled: Boolean(user) && tab === "INVOICES",
  });

  const paymentsResult = usePaginatedQuery({
    queryKey: [
      "payments",
      "mine",
      user?.id,
      debouncedPaymentSearch,
      paymentStatus,
      paymentMethodFilter,
      paymentFrom,
      paymentTo,
      paymentSortAsc,
    ],
    queryFn: (page) =>
      listPayments(
        {
          receivedByUserId: user?.id,
          paymentNumberPrefix: debouncedPaymentSearch || undefined,
          status: paymentStatus === "ALL" ? undefined : paymentStatus,
          paymentMethod: paymentMethodFilter === "ALL" ? undefined : paymentMethodFilter,
          from: toFromInstant(paymentFrom),
          to: toToInstant(paymentTo),
          sort: `receivedAt,${paymentSortAsc ? "asc" : "desc"}`,
        },
        page,
      ),
    enabled: Boolean(user) && tab === "PAYMENTS",
  });

  async function handlePrint(invoice: InvoiceResponse) {
    setPrintingId(invoice.id);
    try {
      const fileUri = await downloadInvoicePdf(invoice.id, invoice.invoiceNumber);
      const available = await Sharing.isAvailableAsync();
      if (!available) {
        Alert.alert("Not available", "Sharing/printing isn't available on this device.");
        return;
      }
      await Sharing.shareAsync(fileUri, { mimeType: "application/pdf", dialogTitle: invoice.invoiceNumber });
    } catch (error) {
      Alert.alert("Could not open invoice", extractErrorMessage(error));
    } finally {
      setPrintingId(null);
    }
  }

  async function handleEmail(invoice: InvoiceResponse) {
    setEmailingId(invoice.id);
    try {
      const result = await sendInvoiceEmail(invoice.id);
      const lines = [
        result.customerEmailSent
          ? `Sent to customer (${result.customerEmail})`
          : `Customer: ${result.customerEmailError}`,
        result.adminEmailSent ? `Sent to admin (${result.adminEmail})` : `Admin: ${result.adminEmailError}`,
      ];
      Alert.alert("Email invoice", lines.join("\n"));
    } catch (error) {
      Alert.alert("Could not send email", extractErrorMessage(error));
    } finally {
      setEmailingId(null);
    }
  }

  async function handleWhatsApp(invoice: InvoiceResponse) {
    setWhatsAppingId(invoice.id);
    try {
      const result = await sendInvoiceWhatsApp(invoice.id);
      Alert.alert(
        "WhatsApp invoice",
        result.whatsappSent ? `Sent to ${result.whatsappNumber}` : result.whatsappError ?? "Could not send.",
      );
    } catch (error) {
      Alert.alert("Could not send WhatsApp message", extractErrorMessage(error));
    } finally {
      setWhatsAppingId(null);
    }
  }

  function renderInvoice({ item }: { item: InvoiceResponse }) {
    return (
      <View style={styles.row}>
        <View style={styles.rowHeader}>
          <Text style={styles.rowTitle}>{item.invoiceNumber}</Text>
          <Text style={[styles.statusTag, statusStyle(item.status)]}>{item.status}</Text>
        </View>
        <Text style={styles.meta}>{item.customerName}</Text>
        <Text style={styles.meta}>Total: {item.totalAmount}</Text>
        <Text style={styles.meta}>Balance Due: {item.balanceDue}</Text>
        {item.dueDate && <Text style={styles.meta}>Due: {item.dueDate}</Text>}
        <View style={styles.invoiceActions}>
          <TouchableOpacity
            style={styles.invoiceActionButton}
            onPress={() => handlePrint(item)}
            disabled={printingId === item.id}
          >
            {printingId === item.id ? (
              <ActivityIndicator size="small" color="#1565c0" />
            ) : (
              <Ionicons name="print-outline" size={18} color="#1565c0" />
            )}
            <Text style={styles.invoiceActionText}>Print</Text>
          </TouchableOpacity>
          <TouchableOpacity
            style={styles.invoiceActionButton}
            onPress={() => handleEmail(item)}
            disabled={emailingId === item.id}
          >
            {emailingId === item.id ? (
              <ActivityIndicator size="small" color="#1565c0" />
            ) : (
              <Ionicons name="mail-outline" size={18} color="#1565c0" />
            )}
            <Text style={styles.invoiceActionText}>Email</Text>
          </TouchableOpacity>
          <TouchableOpacity
            style={styles.invoiceActionButton}
            onPress={() => handleWhatsApp(item)}
            disabled={whatsAppingId === item.id}
          >
            {whatsAppingId === item.id ? (
              <ActivityIndicator size="small" color="#1565c0" />
            ) : (
              <Ionicons name="logo-whatsapp" size={18} color="#1565c0" />
            )}
            <Text style={styles.invoiceActionText}>WhatsApp</Text>
          </TouchableOpacity>
        </View>
      </View>
    );
  }

  function renderPayment({ item }: { item: PaymentResponse }) {
    return (
      <View style={styles.row}>
        <View style={styles.rowHeader}>
          <Text style={styles.rowTitle}>{item.paymentNumber ?? "(pending)"}</Text>
          <Text style={styles.statusTag}>{item.paymentMethod}</Text>
        </View>
        <Text style={styles.meta}>{item.customerName}</Text>
        <Text style={styles.meta}>Amount: {item.amount}</Text>
        <Text style={styles.meta}>{new Date(item.receivedAt).toLocaleString()}</Text>
        {item.allocations.length > 0 && (
          <Text style={styles.meta}>Applied to: {item.allocations.map((a) => a.invoiceNumber).join(", ")}</Text>
        )}
      </View>
    );
  }

  function chipRow<T extends string>(options: T[], selected: T, onSelect: (value: T) => void) {
    return (
      <ScrollView
        horizontal
        showsHorizontalScrollIndicator={false}
        style={styles.chipRow}
        contentContainerStyle={styles.chipRowContent}
      >
        {options.map((option) => (
          <TouchableOpacity
            key={option}
            style={[styles.chip, selected === option && styles.chipActive]}
            onPress={() => onSelect(option)}
          >
            <Text style={[styles.chipText, selected === option && styles.chipTextActive]}>
              {option.replace("_", " ")}
            </Text>
          </TouchableOpacity>
        ))}
      </ScrollView>
    );
  }

  return (
    <View style={styles.container}>
      <View style={styles.tabBar}>
        <TouchableOpacity
          style={[styles.tabButton, tab === "INVOICES" && styles.tabButtonActive]}
          onPress={() => setTab("INVOICES")}
        >
          <Text style={[styles.tabLabel, tab === "INVOICES" && styles.tabLabelActive]}>Invoices</Text>
        </TouchableOpacity>
        <TouchableOpacity
          style={[styles.tabButton, tab === "PAYMENTS" && styles.tabButtonActive]}
          onPress={() => setTab("PAYMENTS")}
        >
          <Text style={[styles.tabLabel, tab === "PAYMENTS" && styles.tabLabelActive]}>Payments</Text>
        </TouchableOpacity>
      </View>

      {tab === "INVOICES" ? (
        <>
          <TextInput
            style={styles.search}
            placeholder="Search by invoice number"
            value={invoiceSearch}
            onChangeText={setInvoiceSearch}
          />
          {chipRow(INVOICE_STATUSES, invoiceStatus, setInvoiceStatus)}
          <View style={styles.dateRow}>
            <TextInput
              style={styles.dateInput}
              placeholder="From (YYYY-MM-DD)"
              value={invoiceFrom}
              onChangeText={setInvoiceFrom}
            />
            <TextInput
              style={styles.dateInput}
              placeholder="To (YYYY-MM-DD)"
              value={invoiceTo}
              onChangeText={setInvoiceTo}
            />
            <TouchableOpacity style={styles.sortButton} onPress={() => setInvoiceSortAsc((v) => !v)}>
              <Ionicons name={invoiceSortAsc ? "arrow-up" : "arrow-down"} size={18} color="#1565c0" />
            </TouchableOpacity>
          </View>
          <PaginatedFlatList
            items={invoicesResult.items}
            keyExtractor={(item) => item.id}
            renderItem={renderInvoice}
            isLoading={invoicesResult.isLoading}
            isFetchingNextPage={invoicesResult.isFetchingNextPage}
            isRefetching={invoicesResult.isRefetching}
            hasNextPage={invoicesResult.hasNextPage}
            error={invoicesResult.error}
            onEndReached={invoicesResult.fetchNextPage}
            onRefresh={invoicesResult.refetch}
            isOnline={isOnline}
            emptyMessage="No invoices found."
          />
        </>
      ) : (
        <>
          <TextInput
            style={styles.search}
            placeholder="Search by receipt number"
            value={paymentSearch}
            onChangeText={setPaymentSearch}
          />
          {chipRow(PAYMENT_STATUSES, paymentStatus, setPaymentStatus)}
          {chipRow(PAYMENT_METHODS, paymentMethodFilter, setPaymentMethodFilter)}
          <View style={styles.dateRow}>
            <TextInput
              style={styles.dateInput}
              placeholder="From (YYYY-MM-DD)"
              value={paymentFrom}
              onChangeText={setPaymentFrom}
            />
            <TextInput
              style={styles.dateInput}
              placeholder="To (YYYY-MM-DD)"
              value={paymentTo}
              onChangeText={setPaymentTo}
            />
            <TouchableOpacity style={styles.sortButton} onPress={() => setPaymentSortAsc((v) => !v)}>
              <Ionicons name={paymentSortAsc ? "arrow-up" : "arrow-down"} size={18} color="#1565c0" />
            </TouchableOpacity>
          </View>
          <PaginatedFlatList
            items={paymentsResult.items}
            keyExtractor={(item) => item.id}
            renderItem={renderPayment}
            isLoading={paymentsResult.isLoading}
            isFetchingNextPage={paymentsResult.isFetchingNextPage}
            isRefetching={paymentsResult.isRefetching}
            hasNextPage={paymentsResult.hasNextPage}
            error={paymentsResult.error}
            onEndReached={paymentsResult.fetchNextPage}
            onRefresh={paymentsResult.refetch}
            isOnline={isOnline}
            emptyMessage="No payments found."
          />
        </>
      )}
    </View>
  );
}

function statusStyle(status: InvoiceResponse["status"]) {
  if (status === "PAID") return styles.statusPaid;
  if (status === "VOID") return styles.statusVoid;
  if (status === "PARTIALLY_PAID") return styles.statusPartial;
  return styles.statusIssued;
}

const styles = StyleSheet.create({
  container: { flex: 1, backgroundColor: "#f4f6f8", padding: 16 },
  tabBar: { flexDirection: "row", marginBottom: 8, backgroundColor: "#fff", borderRadius: 8, padding: 4 },
  tabButton: { flex: 1, paddingVertical: 8, borderRadius: 6, alignItems: "center" },
  tabButtonActive: { backgroundColor: "#1565c0" },
  tabLabel: { fontSize: 14, fontWeight: "600", color: "#444" },
  tabLabelActive: { color: "#fff" },
  search: {
    backgroundColor: "#fff",
    borderRadius: 8,
    borderWidth: 1,
    borderColor: "#ddd",
    paddingHorizontal: 12,
    paddingVertical: 10,
    marginBottom: 8,
  },
  chipRow: { marginBottom: 8, maxHeight: 36 },
  chipRowContent: { alignItems: "center" },
  chip: {
    backgroundColor: "#fff",
    borderRadius: 16,
    borderWidth: 1,
    borderColor: "#ddd",
    paddingHorizontal: 12,
    paddingVertical: 6,
    marginRight: 8,
  },
  chipActive: { backgroundColor: "#1565c0", borderColor: "#1565c0" },
  chipText: { fontSize: 12, color: "#333" },
  chipTextActive: { color: "#fff", fontWeight: "600" },
  dateRow: { flexDirection: "row", gap: 8, marginBottom: 12, alignItems: "center" },
  dateInput: {
    flex: 1,
    backgroundColor: "#fff",
    borderRadius: 8,
    borderWidth: 1,
    borderColor: "#ddd",
    paddingHorizontal: 10,
    paddingVertical: 8,
    fontSize: 12,
  },
  sortButton: {
    width: 36,
    height: 36,
    borderRadius: 8,
    backgroundColor: "#fff",
    borderWidth: 1,
    borderColor: "#ddd",
    alignItems: "center",
    justifyContent: "center",
  },
  row: { backgroundColor: "#fff", borderRadius: 8, padding: 12, marginBottom: 8 },
  rowHeader: { flexDirection: "row", justifyContent: "space-between", alignItems: "center" },
  rowTitle: { fontSize: 16, fontWeight: "600" },
  statusTag: {
    fontSize: 11,
    fontWeight: "700",
    paddingHorizontal: 8,
    paddingVertical: 2,
    borderRadius: 10,
    backgroundColor: "#eee",
    color: "#444",
  },
  statusPaid: { backgroundColor: "#e3f2e5", color: "#2e7d32" },
  statusPartial: { backgroundColor: "#fff4e0", color: "#b26a00" },
  statusVoid: { backgroundColor: "#fdecea", color: "#c62828" },
  statusIssued: { backgroundColor: "#eee", color: "#666" },
  meta: { fontSize: 13, color: "#666", marginTop: 2 },
  invoiceActions: {
    flexDirection: "row",
    gap: 16,
    marginTop: 10,
    borderTopWidth: 1,
    borderTopColor: "#eee",
    paddingTop: 8,
  },
  invoiceActionButton: { flexDirection: "row", alignItems: "center", gap: 4 },
  invoiceActionText: { fontSize: 13, fontWeight: "600", color: "#1565c0" },
});
