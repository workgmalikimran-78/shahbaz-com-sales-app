import { useMemo, useState } from "react";
import { useQuery } from "@tanstack/react-query";
import { Alert, FlatList, ScrollView, StyleSheet, Text, TextInput, TouchableOpacity, View } from "react-native";
import { Ionicons } from "@expo/vector-icons";
import * as Sharing from "expo-sharing";
import { useAuth } from "../auth/AuthContext";
import { extractErrorMessage } from "../api/client";
import { downloadInvoicePdf, listInvoices, sendInvoiceEmail, sendInvoiceWhatsApp } from "../api/invoices";
import { downloadPaymentPdf, listPayments, sendPaymentEmail, sendPaymentWhatsApp } from "../api/payments";
import { useSync } from "../offline/SyncContext";
import { PaginatedFlatList } from "../components/PaginatedFlatList";
import { Card } from "../components/Card";
import { Chip } from "../components/Chip";
import { SearchField } from "../components/SearchField";
import { StatusBadge, invoiceStatusTone } from "../components/StatusBadge";
import { useDebouncedValue } from "../hooks/useDebouncedValue";
import { usePaginatedQuery } from "../hooks/usePaginatedQuery";
import type { InvoiceResponse, PaymentMethod, PaymentResponse } from "../api/types";
import { radius, spacing, useAppTheme, type AppColors, type AppTypography } from "../theme";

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
  const { colors, typography } = useAppTheme();
  const styles = useMemo(() => makeStyles(colors, typography), [colors, typography]);
  const [tab, setTab] = useState<Tab>("INVOICES");
  const [printingId, setPrintingId] = useState<string | null>(null);
  const [emailingId, setEmailingId] = useState<string | null>(null);
  const [whatsAppingId, setWhatsAppingId] = useState<string | null>(null);
  const [printingPaymentId, setPrintingPaymentId] = useState<string | null>(null);
  const [emailingPaymentId, setEmailingPaymentId] = useState<string | null>(null);
  const [whatsAppingPaymentId, setWhatsAppingPaymentId] = useState<string | null>(null);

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

  async function handlePrintPayment(payment: PaymentResponse) {
    setPrintingPaymentId(payment.id);
    try {
      const fileUri = await downloadPaymentPdf(payment.id, payment.paymentNumber ?? payment.id);
      const available = await Sharing.isAvailableAsync();
      if (!available) {
        Alert.alert("Not available", "Sharing/printing isn't available on this device.");
        return;
      }
      await Sharing.shareAsync(fileUri, {
        mimeType: "application/pdf",
        dialogTitle: payment.paymentNumber ?? "Payment receipt",
      });
    } catch (error) {
      Alert.alert("Could not open receipt", extractErrorMessage(error));
    } finally {
      setPrintingPaymentId(null);
    }
  }

  async function handleEmailPayment(payment: PaymentResponse) {
    setEmailingPaymentId(payment.id);
    try {
      const result = await sendPaymentEmail(payment.id);
      const lines = [
        result.customerEmailSent
          ? `Sent to customer (${result.customerEmail})`
          : `Customer: ${result.customerEmailError}`,
        result.adminEmailSent ? `Sent to admin (${result.adminEmail})` : `Admin: ${result.adminEmailError}`,
      ];
      Alert.alert("Email receipt", lines.join("\n"));
    } catch (error) {
      Alert.alert("Could not send email", extractErrorMessage(error));
    } finally {
      setEmailingPaymentId(null);
    }
  }

  async function handleWhatsAppPayment(payment: PaymentResponse) {
    setWhatsAppingPaymentId(payment.id);
    try {
      const result = await sendPaymentWhatsApp(payment.id);
      Alert.alert(
        "WhatsApp receipt",
        result.whatsappSent ? `Sent to ${result.whatsappNumber}` : result.whatsappError ?? "Could not send.",
      );
    } catch (error) {
      Alert.alert("Could not send WhatsApp message", extractErrorMessage(error));
    } finally {
      setWhatsAppingPaymentId(null);
    }
  }

  function renderInvoice({ item }: { item: InvoiceResponse }) {
    return (
      <Card style={styles.row}>
        <View style={styles.rowHeader}>
          <Text style={typography.cardTitle}>{item.invoiceNumber}</Text>
          <StatusBadge label={item.status} tone={invoiceStatusTone(item.status)} />
        </View>
        <Text style={typography.bodyMuted}>{item.customerName}</Text>
        <Text style={typography.bodyMuted}>Total: {item.totalAmount}</Text>
        <Text style={typography.bodyMuted}>Balance Due: {item.balanceDue}</Text>
        {item.dueDate && <Text style={typography.bodyMuted}>Due: {item.dueDate}</Text>}
        <View style={styles.invoiceActions}>
          <InvoiceAction icon="print-outline" label="Print" loading={printingId === item.id} onPress={() => handlePrint(item)} />
          <InvoiceAction icon="mail-outline" label="Email" loading={emailingId === item.id} onPress={() => handleEmail(item)} />
          <InvoiceAction
            icon="logo-whatsapp"
            label="WhatsApp"
            loading={whatsAppingId === item.id}
            onPress={() => handleWhatsApp(item)}
          />
        </View>
      </Card>
    );
  }

  function renderPayment({ item }: { item: PaymentResponse }) {
    return (
      <Card style={styles.row}>
        <View style={styles.rowHeader}>
          <Text style={typography.cardTitle}>{item.paymentNumber ?? "(pending)"}</Text>
          <StatusBadge label={item.paymentMethod.replace("_", " ")} tone="info" />
        </View>
        <Text style={typography.bodyMuted}>{item.customerName}</Text>
        <Text style={typography.bodyMuted}>Amount: {item.amount}</Text>
        <Text style={typography.bodyMuted}>{new Date(item.receivedAt).toLocaleString()}</Text>
        {item.allocations.length > 0 && (
          <Text style={typography.bodyMuted}>Applied to: {item.allocations.map((a) => a.invoiceNumber).join(", ")}</Text>
        )}
        <View style={styles.invoiceActions}>
          <InvoiceAction
            icon="print-outline"
            label="Print"
            loading={printingPaymentId === item.id}
            onPress={() => handlePrintPayment(item)}
          />
          <InvoiceAction
            icon="mail-outline"
            label="Email"
            loading={emailingPaymentId === item.id}
            onPress={() => handleEmailPayment(item)}
          />
          <InvoiceAction
            icon="logo-whatsapp"
            label="WhatsApp"
            loading={whatsAppingPaymentId === item.id}
            onPress={() => handleWhatsAppPayment(item)}
          />
        </View>
      </Card>
    );
  }

  function chipRow<T extends string>(options: T[], selected: T, onSelect: (value: T) => void) {
    return (
      <ScrollView horizontal showsHorizontalScrollIndicator={false} style={styles.chipRow} contentContainerStyle={styles.chipRowContent}>
        {options.map((option) => (
          <Chip key={option} label={option.replace("_", " ")} active={selected === option} onPress={() => onSelect(option)} />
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
          <SearchField value={invoiceSearch} onChangeText={setInvoiceSearch} placeholder="Search by invoice number" />
          {chipRow(INVOICE_STATUSES, invoiceStatus, setInvoiceStatus)}
          <View style={styles.dateRow}>
            <AppDateField placeholder="From (YYYY-MM-DD)" value={invoiceFrom} onChangeText={setInvoiceFrom} />
            <AppDateField placeholder="To (YYYY-MM-DD)" value={invoiceTo} onChangeText={setInvoiceTo} />
            <TouchableOpacity style={styles.sortButton} onPress={() => setInvoiceSortAsc((v) => !v)}>
              <Ionicons name={invoiceSortAsc ? "arrow-up" : "arrow-down"} size={18} color={colors.primary} />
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
          <SearchField value={paymentSearch} onChangeText={setPaymentSearch} placeholder="Search by receipt number" />
          {chipRow(PAYMENT_STATUSES, paymentStatus, setPaymentStatus)}
          {chipRow(PAYMENT_METHODS, paymentMethodFilter, setPaymentMethodFilter)}
          <View style={styles.dateRow}>
            <AppDateField placeholder="From (YYYY-MM-DD)" value={paymentFrom} onChangeText={setPaymentFrom} />
            <AppDateField placeholder="To (YYYY-MM-DD)" value={paymentTo} onChangeText={setPaymentTo} />
            <TouchableOpacity style={styles.sortButton} onPress={() => setPaymentSortAsc((v) => !v)}>
              <Ionicons name={paymentSortAsc ? "arrow-up" : "arrow-down"} size={18} color={colors.primary} />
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

function InvoiceAction({
  icon,
  label,
  loading,
  onPress,
}: {
  icon: keyof typeof Ionicons.glyphMap;
  label: string;
  loading: boolean;
  onPress: () => void;
}) {
  const { colors, typography } = useAppTheme();
  const styles = useMemo(() => makeStyles(colors, typography), [colors, typography]);
  return (
    <TouchableOpacity style={styles.invoiceActionButton} onPress={onPress} disabled={loading}>
      {loading ? <Ionicons name="hourglass-outline" size={16} color={colors.secondary} /> : <Ionicons name={icon} size={16} color={colors.secondary} />}
      <Text style={styles.invoiceActionText}>{label}</Text>
    </TouchableOpacity>
  );
}

function AppDateField({ placeholder, value, onChangeText }: { placeholder: string; value: string; onChangeText: (value: string) => void }) {
  const { colors, typography } = useAppTheme();
  const styles = useMemo(() => makeStyles(colors, typography), [colors, typography]);
  return (
    <View style={styles.dateInputWrapper}>
      <TextInput
        style={styles.dateInputValue}
        placeholder={placeholder}
        placeholderTextColor={colors.placeholder}
        value={value}
        onChangeText={onChangeText}
      />
    </View>
  );
}

const makeStyles = (colors: AppColors, typography: AppTypography) => StyleSheet.create({
  container: { flex: 1, backgroundColor: colors.background, padding: spacing.lg },
  tabBar: { flexDirection: "row", marginBottom: spacing.sm, backgroundColor: colors.surface, borderRadius: radius.md, padding: 4 },
  tabButton: { flex: 1, paddingVertical: spacing.sm, borderRadius: radius.sm, alignItems: "center" },
  tabButtonActive: { backgroundColor: colors.primary },
  tabLabel: { fontSize: 14, fontWeight: "600", color: colors.textSecondary },
  tabLabelActive: { color: colors.textInverse },
  chipRow: { marginBottom: spacing.sm, maxHeight: 40 },
  chipRowContent: { alignItems: "center" },
  dateRow: { flexDirection: "row", gap: spacing.sm, marginBottom: spacing.md, alignItems: "center" },
  dateInputWrapper: {
    flex: 1,
    backgroundColor: colors.surface,
    borderRadius: radius.md,
    borderWidth: 1,
    borderColor: colors.border,
    paddingHorizontal: spacing.sm + 2,
  },
  dateInputValue: { fontSize: 12, color: colors.textPrimary, paddingVertical: spacing.sm + 2 },
  sortButton: {
    width: 38,
    height: 38,
    borderRadius: radius.md,
    backgroundColor: colors.surface,
    borderWidth: 1,
    borderColor: colors.border,
    alignItems: "center",
    justifyContent: "center",
  },
  row: { marginBottom: spacing.sm },
  rowHeader: { flexDirection: "row", justifyContent: "space-between", alignItems: "center" },
  invoiceActions: {
    flexDirection: "row",
    gap: spacing.lg,
    marginTop: spacing.sm,
    borderTopWidth: 1,
    borderTopColor: colors.border,
    paddingTop: spacing.sm,
  },
  invoiceActionButton: { flexDirection: "row", alignItems: "center", gap: 4 },
  invoiceActionText: { fontSize: 13, fontWeight: "600", color: colors.secondary },
});
