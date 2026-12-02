import { useMemo, useState } from "react";
import { ActivityIndicator, Alert, FlatList, StyleSheet, Text, TouchableOpacity, View } from "react-native";
import { useQuery } from "@tanstack/react-query";
import { Ionicons } from "@expo/vector-icons";
import * as Sharing from "expo-sharing";
import { useAuth } from "../auth/AuthContext";
import { extractErrorMessage } from "../api/client";
import { listRecentSales } from "../api/sales";
import { downloadInvoicePdf, listRecentInvoices, sendInvoiceEmail, sendInvoiceWhatsApp } from "../api/invoices";
import { listRecentPayments } from "../api/payments";
import type { InvoiceResponse, PaymentResponse } from "../api/types";

type Tab = "INVOICES" | "PAYMENTS";

export function HistoryScreen() {
  const { user } = useAuth();
  const [tab, setTab] = useState<Tab>("INVOICES");
  const [printingId, setPrintingId] = useState<string | null>(null);
  const [emailingId, setEmailingId] = useState<string | null>(null);
  const [whatsAppingId, setWhatsAppingId] = useState<string | null>(null);

  const salesQuery = useQuery({
    queryKey: ["sales", "recent"],
    queryFn: () => listRecentSales(),
    enabled: Boolean(user) && tab === "INVOICES",
  });

  const invoicesQuery = useQuery({
    queryKey: ["invoices", "recent"],
    queryFn: () => listRecentInvoices(),
    enabled: Boolean(user) && tab === "INVOICES",
  });

  const paymentsQuery = useQuery({
    queryKey: ["payments", "recent"],
    queryFn: () => listRecentPayments(),
    enabled: Boolean(user) && tab === "PAYMENTS",
  });

  const myInvoices = useMemo(() => {
    const mySaleIds = new Set(
      (salesQuery.data?.content ?? []).filter((sale) => sale.salesmanId === user?.id).map((sale) => sale.id),
    );
    return (invoicesQuery.data?.content ?? []).filter((invoice) => mySaleIds.has(invoice.saleId));
  }, [salesQuery.data, invoicesQuery.data, user?.id]);

  const myPayments = useMemo(
    () => (paymentsQuery.data?.content ?? []).filter((payment) => payment.receivedById === user?.id),
    [paymentsQuery.data, user?.id],
  );

  const isFetching = tab === "INVOICES" ? salesQuery.isFetching || invoicesQuery.isFetching : paymentsQuery.isFetching;

  function refresh() {
    if (tab === "INVOICES") {
      salesQuery.refetch();
      invoicesQuery.refetch();
    } else {
      paymentsQuery.refetch();
    }
  }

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
          <Text style={styles.meta}>
            Applied to: {item.allocations.map((a) => a.invoiceNumber).join(", ")}
          </Text>
        )}
      </View>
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

      <Text style={styles.note}>
        Shows your most recent {tab === "INVOICES" ? "invoices" : "payments"} out of the latest 50 system-wide -
        no dedicated per-salesman endpoint exists yet, so older activity may not appear here.
      </Text>

      {tab === "INVOICES" ? (
        <FlatList
          data={myInvoices}
          keyExtractor={(item) => item.id}
          renderItem={renderInvoice}
          refreshing={isFetching}
          onRefresh={refresh}
          ListEmptyComponent={<Text style={styles.empty}>No invoices found.</Text>}
        />
      ) : (
        <FlatList
          data={myPayments}
          keyExtractor={(item) => item.id}
          renderItem={renderPayment}
          refreshing={isFetching}
          onRefresh={refresh}
          ListEmptyComponent={<Text style={styles.empty}>No payments found.</Text>}
        />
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
  note: { fontSize: 12, color: "#888", marginBottom: 12 },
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
  empty: { textAlign: "center", color: "#888", marginTop: 40 },
  invoiceActions: { flexDirection: "row", gap: 16, marginTop: 10, borderTopWidth: 1, borderTopColor: "#eee", paddingTop: 8 },
  invoiceActionButton: { flexDirection: "row", alignItems: "center", gap: 4 },
  invoiceActionText: { fontSize: 13, fontWeight: "600", color: "#1565c0" },
});
