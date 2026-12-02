import { useState } from "react";
import { Alert, FlatList, StyleSheet, Text, TextInput, TouchableOpacity, View } from "react-native";
import { useCart } from "../cart/CartContext";
import type { CartLine } from "../cart/CartContext";
import { useSync } from "../offline/SyncContext";
import type { PendingSale, PendingSaleStage } from "../offline/types";

export function CartScreen() {
  const { customer, lines, updateQuantity, removeLine, clear, subtotal, taxTotal, grandTotal } = useCart();
  const { pendingSales, isSyncing, enqueueSale, syncNow, retrySale } = useSync();
  const [isSubmitting, setIsSubmitting] = useState(false);
  const [vehicleNo, setVehicleNo] = useState("");
  const [referenceNo, setReferenceNo] = useState("");
  const [cartageText, setCartageText] = useState("");

  const cartageAmount = Number(cartageText) || 0;
  const estimatedTotalWithCartage = grandTotal + cartageAmount;

  async function handlePostSale() {
    if (!customer || lines.length === 0) {
      return;
    }
    setIsSubmitting(true);
    try {
      await enqueueSale(
        customer.id,
        customer.name,
        lines.map((line) => ({
          productId: line.product.id,
          productName: line.product.name,
          quantity: line.quantity,
          unitPriceEstimate: Number(line.product.salePrice),
        })),
        estimatedTotalWithCartage,
        {
          vehicleNo: vehicleNo.trim() || null,
          referenceNo: referenceNo.trim() || null,
          cartageAmount: cartageAmount > 0 ? cartageAmount : null,
        },
      );
      clear();
      setVehicleNo("");
      setReferenceNo("");
      setCartageText("");
      Alert.alert(
        "Sale queued",
        "This sale is saved on this device and will sync automatically once a connection is available.",
      );
    } catch (error) {
      Alert.alert(
        "Could not save sale",
        error instanceof Error ? error.message : "The sale could not be saved to this device.",
      );
    } finally {
      setIsSubmitting(false);
    }
  }

  function renderLine({ item }: { item: CartLine }) {
    const lineTotal = Number(item.product.salePrice) * item.quantity;
    return (
      <View style={styles.row}>
        <View style={styles.info}>
          <Text style={styles.name}>{item.product.name}</Text>
          <Text style={styles.meta}>
            {item.product.salePrice} × {item.quantity} = {lineTotal.toFixed(2)}
          </Text>
        </View>
        <View style={styles.qtyControls}>
          <TouchableOpacity
            style={styles.qtyButton}
            onPress={() => updateQuantity(item.product.id, item.quantity - 1)}
          >
            <Text style={styles.qtyButtonText}>−</Text>
          </TouchableOpacity>
          <Text style={styles.qtyValue}>{item.quantity}</Text>
          <TouchableOpacity
            style={styles.qtyButton}
            onPress={() => updateQuantity(item.product.id, item.quantity + 1)}
          >
            <Text style={styles.qtyButtonText}>+</Text>
          </TouchableOpacity>
          <TouchableOpacity onPress={() => removeLine(item.product.id)}>
            <Text style={styles.remove}>Remove</Text>
          </TouchableOpacity>
        </View>
      </View>
    );
  }

  const canPost = Boolean(customer) && lines.length > 0 && !isSubmitting;

  return (
    <View style={styles.container}>
      <View style={styles.customerBanner}>
        <Text style={styles.customerLabel}>Customer</Text>
        <Text style={styles.customerName}>
          {customer ? `${customer.name} (${customer.customerCode})` : "None selected — pick one on the Customers tab"}
        </Text>
      </View>

      <FlatList
        data={lines}
        keyExtractor={(line) => line.product.id}
        renderItem={renderLine}
        ListEmptyComponent={<Text style={styles.empty}>Cart is empty — add products from the Products tab.</Text>}
      />

      <View style={styles.deliveryDetails}>
        <Text style={styles.sectionTitle}>Delivery Details (optional)</Text>
        <TextInput
          style={styles.deliveryInput}
          placeholder="Vehicle No. (e.g. JZ-8850)"
          value={vehicleNo}
          onChangeText={setVehicleNo}
        />
        <TextInput
          style={styles.deliveryInput}
          placeholder="Reference No."
          value={referenceNo}
          onChangeText={setReferenceNo}
        />
        <TextInput
          style={styles.deliveryInput}
          placeholder="Cartage / delivery charge"
          keyboardType="decimal-pad"
          value={cartageText}
          onChangeText={setCartageText}
        />
      </View>

      <View style={styles.summary}>
        <SummaryRow label="Subtotal" value={subtotal} />
        <SummaryRow label="Tax" value={taxTotal} />
        {cartageAmount > 0 && <SummaryRow label="Cartage" value={cartageAmount} />}
        <SummaryRow label="Grand total" value={estimatedTotalWithCartage} bold />
      </View>

      <Text style={styles.note}>
        Posting a sale works fully offline: it's saved to this device immediately and synced to
        the server automatically once a connection is available — pricing and stock are always
        validated server-side when it syncs, never trusted from this estimate.
      </Text>

      <View style={styles.actions}>
        <TouchableOpacity style={styles.clearButton} onPress={clear} disabled={lines.length === 0}>
          <Text style={styles.clearButtonText}>Clear Cart</Text>
        </TouchableOpacity>
        <TouchableOpacity
          style={[styles.postButton, !canPost && styles.postButtonDisabled]}
          onPress={handlePostSale}
          disabled={!canPost}
        >
          <Text style={styles.postButtonText}>{isSubmitting ? "Queuing…" : "Post Sale"}</Text>
        </TouchableOpacity>
      </View>

      {pendingSales.length > 0 && (
        <View style={styles.pendingSection}>
          <View style={styles.pendingHeader}>
            <Text style={styles.pendingTitle}>Offline sync queue</Text>
            <TouchableOpacity onPress={() => syncNow()} disabled={isSyncing}>
              <Text style={styles.syncNowText}>{isSyncing ? "Syncing…" : "Sync now"}</Text>
            </TouchableOpacity>
          </View>
          <FlatList
            data={pendingSales}
            keyExtractor={(sale) => sale.id}
            style={styles.pendingList}
            renderItem={({ item }) => <PendingSaleRow sale={item} onRetry={() => retrySale(item.id)} />}
          />
        </View>
      )}
    </View>
  );
}

function stageLabel(stage: PendingSaleStage): string {
  switch (stage) {
    case "DRAFT_PENDING":
      return "Queued — awaiting sync";
    case "POST_PENDING":
      return "Created on server — finishing post";
    case "SYNCED":
      return "Synced";
    case "FAILED":
      return "Failed";
  }
}

function stageColor(stage: PendingSaleStage): string {
  switch (stage) {
    case "SYNCED":
      return "#2e7d32";
    case "FAILED":
      return "#c62828";
    default:
      return "#946c00";
  }
}

function PendingSaleRow({ sale, onRetry }: { sale: PendingSale; onRetry: () => void }) {
  return (
    <View style={styles.pendingRow}>
      <View style={styles.pendingInfo}>
        <Text style={styles.pendingCustomer}>{sale.customerName}</Text>
        <Text style={styles.pendingMeta}>
          {sale.items.length} item(s) · est. {sale.estimatedGrandTotal.toFixed(2)}
          {sale.serverSaleNumber ? ` · ${sale.serverSaleNumber}` : ""}
        </Text>
        <Text style={[styles.pendingStage, { color: stageColor(sale.stage) }]}>{stageLabel(sale.stage)}</Text>
        {sale.stage === "FAILED" && sale.errorMessage && <Text style={styles.pendingError}>{sale.errorMessage}</Text>}
      </View>
      {sale.stage === "FAILED" && (
        <TouchableOpacity style={styles.retryButton} onPress={onRetry}>
          <Text style={styles.retryButtonText}>Retry</Text>
        </TouchableOpacity>
      )}
    </View>
  );
}

function SummaryRow({ label, value, bold }: { label: string; value: number; bold?: boolean }) {
  return (
    <View style={styles.summaryRow}>
      <Text style={[styles.summaryLabel, bold && styles.summaryBold]}>{label}</Text>
      <Text style={[styles.summaryValue, bold && styles.summaryBold]}>{value.toFixed(2)}</Text>
    </View>
  );
}

const styles = StyleSheet.create({
  container: { flex: 1, backgroundColor: "#f4f6f8", padding: 16 },
  customerBanner: { backgroundColor: "#fff", borderRadius: 8, padding: 12, marginBottom: 12 },
  customerLabel: { fontSize: 12, color: "#888", textTransform: "uppercase" },
  customerName: { fontSize: 15, fontWeight: "600", marginTop: 2 },
  row: {
    backgroundColor: "#fff",
    borderRadius: 8,
    padding: 12,
    marginBottom: 8,
    flexDirection: "row",
    justifyContent: "space-between",
    alignItems: "center",
  },
  info: { flex: 1, paddingRight: 8 },
  name: { fontSize: 15, fontWeight: "600" },
  meta: { fontSize: 13, color: "#666", marginTop: 2 },
  qtyControls: { flexDirection: "row", alignItems: "center", gap: 8 },
  qtyButton: {
    width: 28,
    height: 28,
    borderRadius: 14,
    backgroundColor: "#eee",
    alignItems: "center",
    justifyContent: "center",
  },
  qtyButtonText: { fontSize: 18, fontWeight: "600" },
  qtyValue: { minWidth: 20, textAlign: "center", fontWeight: "600" },
  remove: { color: "#c62828", marginLeft: 8, fontSize: 13 },
  empty: { textAlign: "center", color: "#888", marginTop: 40 },
  deliveryDetails: { backgroundColor: "#fff", borderRadius: 8, padding: 12, marginTop: 8 },
  sectionTitle: { fontSize: 12, fontWeight: "700", color: "#888", textTransform: "uppercase", marginBottom: 8 },
  deliveryInput: {
    borderWidth: 1,
    borderColor: "#ddd",
    borderRadius: 8,
    paddingHorizontal: 12,
    paddingVertical: 8,
    marginBottom: 8,
    fontSize: 14,
  },
  summary: { backgroundColor: "#fff", borderRadius: 8, padding: 12, marginTop: 8 },
  summaryRow: { flexDirection: "row", justifyContent: "space-between", paddingVertical: 2 },
  summaryLabel: { color: "#666" },
  summaryValue: { color: "#222" },
  summaryBold: { fontWeight: "700", color: "#000" },
  note: { fontSize: 12, color: "#888", marginTop: 10, marginBottom: 10 },
  actions: { flexDirection: "row", gap: 10 },
  clearButton: {
    flex: 1,
    borderWidth: 1,
    borderColor: "#c62828",
    borderRadius: 8,
    paddingVertical: 12,
    alignItems: "center",
  },
  clearButtonText: { color: "#c62828", fontWeight: "600" },
  postButton: {
    flex: 1,
    backgroundColor: "#1b5e20",
    borderRadius: 8,
    paddingVertical: 12,
    alignItems: "center",
  },
  postButtonDisabled: { backgroundColor: "#ccc" },
  postButtonText: { color: "#fff", fontWeight: "600" },
  pendingSection: { marginTop: 14, backgroundColor: "#fff", borderRadius: 8, padding: 12, maxHeight: 220 },
  pendingHeader: { flexDirection: "row", justifyContent: "space-between", alignItems: "center", marginBottom: 8 },
  pendingTitle: { fontSize: 13, fontWeight: "700", color: "#333", textTransform: "uppercase" },
  syncNowText: { color: "#1565c0", fontWeight: "600", fontSize: 13 },
  pendingList: { flexGrow: 0 },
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
