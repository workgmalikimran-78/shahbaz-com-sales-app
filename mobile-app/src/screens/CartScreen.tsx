import { useMemo, useState } from "react";
import { Alert, FlatList, ScrollView, StyleSheet, Text, TouchableOpacity, View } from "react-native";
import { Ionicons } from "@expo/vector-icons";
import { useCart } from "../cart/CartContext";
import type { CartLine } from "../cart/CartContext";
import { useSync } from "../offline/SyncContext";
import type { PendingSale, PendingSaleStage } from "../offline/types";
import { Card } from "../components/Card";
import { AppTextField } from "../components/AppTextField";
import { DangerButton, PrimaryButton } from "../components/Button";
import { ConfirmationDialog } from "../components/ConfirmationDialog";
import { EmptyState } from "../components/EmptyState";
import { StatusBadge, syncStageTone } from "../components/StatusBadge";
import { radius, spacing, useAppTheme, type AppColors, type AppTypography } from "../theme";

export function CartScreen() {
  const { customer, lines, updateQuantity, removeLine, clear, subtotal, taxTotal, grandTotal } = useCart();
  const { pendingSales, isSyncing, enqueueSale, syncNow, retrySale } = useSync();
  const { colors, typography } = useAppTheme();
  const styles = useMemo(() => makeStyles(colors, typography), [colors, typography]);
  const [isSubmitting, setIsSubmitting] = useState(false);
  const [confirmingPost, setConfirmingPost] = useState(false);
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
      setConfirmingPost(false);
      Alert.alert(
        "Sale queued",
        "This sale is saved on this device and will sync automatically once a connection is available.",
      );
    } catch (error) {
      setConfirmingPost(false);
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
      <Card style={styles.row}>
        <View style={styles.info}>
          <Text style={typography.cardTitle}>{item.product.name}</Text>
          <Text style={typography.bodyMuted}>
            {item.product.salePrice} × {item.quantity} = {lineTotal.toFixed(2)}
          </Text>
        </View>
        <View style={styles.qtyControls}>
          <TouchableOpacity style={styles.qtyButton} onPress={() => updateQuantity(item.product.id, item.quantity - 1)}>
            <Ionicons name="remove" size={16} color={colors.textPrimary} />
          </TouchableOpacity>
          <Text style={styles.qtyValue}>{item.quantity}</Text>
          <TouchableOpacity style={styles.qtyButton} onPress={() => updateQuantity(item.product.id, item.quantity + 1)}>
            <Ionicons name="add" size={16} color={colors.textPrimary} />
          </TouchableOpacity>
          <TouchableOpacity onPress={() => removeLine(item.product.id)} style={styles.removeButton}>
            <Ionicons name="trash-outline" size={16} color={colors.error} />
          </TouchableOpacity>
        </View>
      </Card>
    );
  }

  const canPost = Boolean(customer) && lines.length > 0 && !isSubmitting;

  return (
    <ScrollView style={styles.container} contentContainerStyle={styles.content}>
      <Card style={styles.customerBanner}>
        <Text style={typography.sectionTitle}>Customer</Text>
        <Text style={typography.cardTitle}>
          {customer ? `${customer.name} (${customer.customerCode})` : "None selected — pick one on the Customers tab"}
        </Text>
      </Card>

      <FlatList
        scrollEnabled={false}
        data={lines}
        keyExtractor={(line) => line.product.id}
        renderItem={renderLine}
        ListEmptyComponent={
          <EmptyState icon="cart-outline" title="Cart is empty" message="Add products from the Products tab." />
        }
      />

      <Card style={styles.deliveryDetails}>
        <Text style={typography.sectionTitle}>Delivery Details (optional)</Text>
        <View style={styles.deliveryRow}>
          <View style={styles.deliveryField}>
            <AppTextField placeholder="Vehicle No." value={vehicleNo} onChangeText={setVehicleNo} />
          </View>
          <View style={styles.deliveryField}>
            <AppTextField placeholder="Reference No." value={referenceNo} onChangeText={setReferenceNo} />
          </View>
        </View>
        <AppTextField
          placeholder="Cartage / delivery charge"
          keyboardType="decimal-pad"
          value={cartageText}
          onChangeText={setCartageText}
        />
      </Card>

      <Card style={styles.summary}>
        <SummaryRow label="Subtotal" value={subtotal} />
        <SummaryRow label="Tax" value={taxTotal} />
        {cartageAmount > 0 && <SummaryRow label="Cartage" value={cartageAmount} />}
        <SummaryRow label="Grand total" value={estimatedTotalWithCartage} bold />
      </Card>

      <Text style={styles.note}>
        Posting a sale works fully offline: it's saved to this device immediately and synced to
        the server automatically once a connection is available — pricing and stock are always
        validated server-side when it syncs, never trusted from this estimate.
      </Text>

      <View style={styles.actions}>
        <View style={styles.actionSlot}>
          <DangerButton label="Clear Cart" onPress={clear} disabled={lines.length === 0} fullWidth />
        </View>
        <View style={styles.actionSlot}>
          <PrimaryButton label="Post Sale" onPress={() => setConfirmingPost(true)} disabled={!canPost} fullWidth />
        </View>
      </View>

      {pendingSales.length > 0 && (
        <Card style={styles.pendingSection}>
          <View style={styles.pendingHeader}>
            <Text style={typography.sectionTitle}>Offline sync queue</Text>
            <TouchableOpacity onPress={() => syncNow()} disabled={isSyncing}>
              <Text style={styles.syncNowText}>{isSyncing ? "Syncing…" : "Sync now"}</Text>
            </TouchableOpacity>
          </View>
          <FlatList
            scrollEnabled={false}
            data={pendingSales}
            keyExtractor={(sale) => sale.id}
            renderItem={({ item }) => <PendingSaleRow sale={item} onRetry={() => retrySale(item.id)} />}
          />
        </Card>
      )}

      <ConfirmationDialog
        visible={confirmingPost}
        title="Post this sale?"
        message={`${customer?.name ?? ""} · ${lines.length} item(s) · Grand total ${estimatedTotalWithCartage.toFixed(2)}`}
        confirmLabel="Post Sale"
        loading={isSubmitting}
        onConfirm={handlePostSale}
        onCancel={() => setConfirmingPost(false)}
      />
    </ScrollView>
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

function PendingSaleRow({ sale, onRetry }: { sale: PendingSale; onRetry: () => void }) {
  const { colors, typography } = useAppTheme();
  const styles = useMemo(() => makeStyles(colors, typography), [colors, typography]);
  return (
    <View style={styles.pendingRow}>
      <View style={styles.pendingInfo}>
        <Text style={typography.body}>{sale.customerName}</Text>
        <Text style={typography.caption}>
          {sale.items.length} item(s) · est. {sale.estimatedGrandTotal.toFixed(2)}
          {sale.serverSaleNumber ? ` · ${sale.serverSaleNumber}` : ""}
        </Text>
        <StatusBadge label={stageLabel(sale.stage)} tone={syncStageTone(sale.stage)} />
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
  const { colors, typography } = useAppTheme();
  const styles = useMemo(() => makeStyles(colors, typography), [colors, typography]);
  return (
    <View style={styles.summaryRow}>
      <Text style={[typography.bodyMuted, bold && styles.summaryBold]}>{label}</Text>
      <Text style={[typography.body, bold && styles.summaryBold]}>{value.toFixed(2)}</Text>
    </View>
  );
}

const makeStyles = (colors: AppColors, typography: AppTypography) => StyleSheet.create({
  container: { flex: 1, backgroundColor: colors.background },
  content: { padding: spacing.lg },
  customerBanner: { marginBottom: spacing.md, padding: spacing.md },
  row: { marginBottom: spacing.sm, flexDirection: "row", justifyContent: "space-between", alignItems: "center" },
  info: { flex: 1, paddingRight: spacing.sm },
  qtyControls: { flexDirection: "row", alignItems: "center", gap: spacing.sm },
  qtyButton: {
    width: 30,
    height: 30,
    borderRadius: radius.pill,
    backgroundColor: colors.surfaceAlt,
    alignItems: "center",
    justifyContent: "center",
  },
  qtyValue: { minWidth: 20, textAlign: "center", fontWeight: "600", color: colors.textPrimary },
  removeButton: { marginLeft: spacing.xs, padding: 4 },
  deliveryDetails: { marginTop: spacing.sm, padding: spacing.md },
  deliveryRow: { flexDirection: "row", gap: spacing.sm },
  deliveryField: { flex: 1 },
  summary: { marginTop: spacing.sm, padding: spacing.md },
  summaryRow: { flexDirection: "row", justifyContent: "space-between", paddingVertical: 2 },
  summaryBold: { fontWeight: "700", color: colors.textPrimary },
  note: { ...typography.caption, marginTop: spacing.md, marginBottom: spacing.md },
  actions: { flexDirection: "row", gap: spacing.md },
  actionSlot: { flex: 1 },
  pendingSection: { marginTop: spacing.lg, padding: spacing.md },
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
  retryButton: { borderWidth: 1, borderColor: colors.secondary, borderRadius: radius.sm, paddingVertical: 4, paddingHorizontal: 10 },
  retryButtonText: { color: colors.secondary, fontWeight: "600", fontSize: 12 },
});
