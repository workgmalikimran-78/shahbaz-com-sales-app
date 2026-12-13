import { useEffect, useMemo, useState } from "react";
import { useQuery } from "@tanstack/react-query";
import { Alert, FlatList, ScrollView, StyleSheet, Text, TextInput, TouchableOpacity, View } from "react-native";
import { Ionicons } from "@expo/vector-icons";
import { getCustomer, searchCustomers } from "../api/customers";
import { getProduct, searchProducts } from "../api/products";
import { useCart } from "../cart/CartContext";
import type { CartLine } from "../cart/CartContext";
import { useSync } from "../offline/SyncContext";
import type { PendingSale, PendingSaleStage } from "../offline/types";
import type { Customer, Product } from "../api/types";
import { Card } from "../components/Card";
import { AppTextField } from "../components/AppTextField";
import { SearchField } from "../components/SearchField";
import { DangerButton, PrimaryButton, SecondaryButton } from "../components/Button";
import { ConfirmationDialog } from "../components/ConfirmationDialog";
import { EmptyState } from "../components/EmptyState";
import { StatusBadge, syncStageTone } from "../components/StatusBadge";
import { useDebouncedValue } from "../hooks/useDebouncedValue";
import { radius, spacing, useAppTheme, type AppColors, type AppTypography } from "../theme";

function todayDateInput(): string {
  const now = new Date();
  const month = `${now.getMonth() + 1}`.padStart(2, "0");
  const day = `${now.getDate()}`.padStart(2, "0");
  return `${now.getFullYear()}-${month}-${day}`;
}

/** Accepts "YYYY-MM-DD"; falls back to right now if the text isn't a parseable date. */
function dateInputToIso(text: string): string {
  const trimmed = text.trim();
  const parsed = trimmed ? new Date(`${trimmed}T00:00:00`) : null;
  return parsed && !Number.isNaN(parsed.getTime()) ? parsed.toISOString() : new Date().toISOString();
}

export function CartScreen() {
  const {
    customer,
    setCustomer,
    lines,
    addProduct,
    updateQuantity,
    removeLine,
    clear,
    loadCart,
    subtotal,
    taxTotal,
    grandTotal,
  } = useCart();
  const { pendingSales, isSyncing, saveDraftSale, postDraftSale, discardDraftSale, syncNow, retrySale } = useSync();
  const { colors, typography } = useAppTheme();
  const styles = useMemo(() => makeStyles(colors, typography), [colors, typography]);
  const [isSubmitting, setIsSubmitting] = useState(false);
  const [editingDraftId, setEditingDraftId] = useState<string | null>(null);
  const [loadingDraftId, setLoadingDraftId] = useState<string | null>(null);
  const [postingDraftId, setPostingDraftId] = useState<string | null>(null);
  const [discardingDraftId, setDiscardingDraftId] = useState<string | null>(null);
  const [isChangingCustomer, setIsChangingCustomer] = useState(false);
  const [customerSearch, setCustomerSearch] = useState("");
  const [productSearch, setProductSearch] = useState("");
  const [invoiceDateText, setInvoiceDateText] = useState(todayDateInput());
  const [comments, setComments] = useState("");
  const [vehicleNo, setVehicleNo] = useState("");
  const [referenceNo, setReferenceNo] = useState("");
  const [cartageText, setCartageText] = useState("");

  const debouncedCustomerSearch = useDebouncedValue(customerSearch);
  const debouncedProductSearch = useDebouncedValue(productSearch);
  const showCustomerSearch = !customer || isChangingCustomer;

  const customerResults = useQuery({
    queryKey: ["cart", "customerSearch", debouncedCustomerSearch],
    queryFn: () => searchCustomers({ search: debouncedCustomerSearch }, 0, 6),
    enabled: showCustomerSearch && debouncedCustomerSearch.length > 0,
  });

  const productResults = useQuery({
    queryKey: ["cart", "productSearch", debouncedProductSearch],
    queryFn: () => searchProducts({ search: debouncedProductSearch }, 0, 6),
    enabled: debouncedProductSearch.length > 0,
  });

  const cartageAmount = Number(cartageText) || 0;
  const estimatedTotalWithCartage = grandTotal + cartageAmount;

  function selectCustomer(selected: Customer) {
    setCustomer(selected);
    setIsChangingCustomer(false);
    setCustomerSearch("");
  }

  function handleCancel() {
    clear();
    setEditingDraftId(null);
    setIsChangingCustomer(false);
    setCustomerSearch("");
    setProductSearch("");
    setInvoiceDateText(todayDateInput());
    setComments("");
    setVehicleNo("");
    setReferenceNo("");
    setCartageText("");
  }

  async function loadDraftForEditing(draft: PendingSale) {
    setLoadingDraftId(draft.id);
    try {
      const [loadedCustomer, products] = await Promise.all([
        getCustomer(draft.customerId),
        Promise.all(draft.items.map((item) => getProduct(item.productId))),
      ]);
      const loadedLines: CartLine[] = draft.items.map((item, index) => ({
        product: products[index],
        quantity: item.quantity,
      }));
      loadCart(loadedCustomer, loadedLines);
      setEditingDraftId(draft.id);
      setVehicleNo(draft.vehicleNo ?? "");
      setReferenceNo(draft.referenceNo ?? "");
      setCartageText(draft.cartageAmount ? String(draft.cartageAmount) : "");
      setComments(draft.comments ?? "");
      setInvoiceDateText(draft.invoiceDate ? draft.invoiceDate.slice(0, 10) : todayDateInput());
    } catch (error) {
      Alert.alert(
        "Could not load draft",
        error instanceof Error ? error.message : "This draft's customer or products could not be fetched.",
      );
    } finally {
      setLoadingDraftId(null);
    }
  }

  async function handleSaveDraft() {
    if (!customer || lines.length === 0) {
      return;
    }
    setIsSubmitting(true);
    try {
      await saveDraftSale(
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
          comments: comments.trim() || null,
          invoiceDate: dateInputToIso(invoiceDateText),
          existingId: editingDraftId ?? undefined,
        },
      );
      handleCancel();
      Alert.alert(
        "Draft saved",
        "This invoice is saved on this device and will sync automatically. Post it once you're ready to finalize it.",
      );
    } catch (error) {
      Alert.alert(
        "Could not save draft",
        error instanceof Error ? error.message : "The draft could not be saved to this device.",
      );
    } finally {
      setIsSubmitting(false);
    }
  }

  async function handleConfirmPost() {
    if (!postingDraftId) {
      return;
    }
    try {
      await postDraftSale(postingDraftId);
    } finally {
      setPostingDraftId(null);
    }
  }

  async function handleConfirmDiscard() {
    if (!discardingDraftId) {
      return;
    }
    try {
      await discardDraftSale(discardingDraftId);
      if (editingDraftId === discardingDraftId) {
        handleCancel();
      }
    } finally {
      setDiscardingDraftId(null);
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
          <QtyInput
            quantity={item.quantity}
            onChangeQuantity={(quantity) => updateQuantity(item.product.id, quantity)}
          />
          <TouchableOpacity onPress={() => removeLine(item.product.id)} style={styles.removeButton}>
            <Ionicons name="trash-outline" size={16} color={colors.error} />
          </TouchableOpacity>
        </View>
      </Card>
    );
  }

  const canSaveDraft = Boolean(customer) && lines.length > 0 && !isSubmitting;
  const postingDraft = pendingSales.find((sale) => sale.id === postingDraftId) ?? null;

  return (
    <ScrollView style={styles.container} contentContainerStyle={styles.content}>
      <Text style={styles.sectionHeading}>Customer</Text>
      {showCustomerSearch ? (
        <Card style={styles.searchCard}>
          <SearchField value={customerSearch} onChangeText={setCustomerSearch} placeholder="Search by name or code" />
          {customer && (
            <TouchableOpacity onPress={() => setIsChangingCustomer(false)} style={styles.cancelChangeLink}>
              <Text style={styles.cancelChangeLinkText}>Keep {customer.name}</Text>
            </TouchableOpacity>
          )}
          <FlatList
            scrollEnabled={false}
            data={customerResults.data?.content ?? []}
            keyExtractor={(item) => item.id}
            renderItem={({ item }) => (
              <TouchableOpacity onPress={() => selectCustomer(item)} activeOpacity={0.75}>
                <View style={styles.pickRow}>
                  <Text style={typography.cardTitle}>{item.name}</Text>
                  <Text style={typography.bodyMuted}>
                    {item.customerCode}
                    {item.mobile ? ` · ${item.mobile}` : ""}
                  </Text>
                </View>
              </TouchableOpacity>
            )}
          />
        </Card>
      ) : (
        <Card style={styles.customerBanner}>
          <View style={styles.customerBannerRow}>
            <Text style={typography.cardTitle}>{customer!.customerCode}</Text>
            <TouchableOpacity onPress={() => setIsChangingCustomer(true)}>
              <Text style={styles.changeLinkText}>Change</Text>
            </TouchableOpacity>
          </View>
        </Card>
      )}

      <Text style={styles.sectionHeading}>Invoice Date</Text>
      <AppTextField placeholder="YYYY-MM-DD" value={invoiceDateText} onChangeText={setInvoiceDateText} />

      <Text style={styles.sectionHeading}>Products</Text>
      <Card style={styles.searchCard}>
        <SearchField value={productSearch} onChangeText={setProductSearch} placeholder="Search by name, SKU, or barcode" />
        <FlatList
          scrollEnabled={false}
          data={productResults.data?.content ?? []}
          keyExtractor={(item) => item.id}
          renderItem={({ item }: { item: Product }) => (
            <View style={styles.productResultRow}>
              <View style={styles.info}>
                <Text style={typography.cardTitle}>{item.name}</Text>
                <Text style={typography.bodyMuted}>
                  {item.sku} · {item.salePrice} / {item.uom}
                </Text>
              </View>
              <TouchableOpacity style={styles.addButton} onPress={() => addProduct(item)}>
                <Ionicons name="add" size={16} color={colors.textInverse} />
                <Text style={styles.addButtonText}>Add</Text>
              </TouchableOpacity>
            </View>
          )}
        />
      </Card>

      <FlatList
        scrollEnabled={false}
        data={lines}
        keyExtractor={(line) => line.product.id}
        renderItem={renderLine}
        ListEmptyComponent={
          <EmptyState icon="receipt-outline" title="No products added" message="Search above to add products to this invoice." />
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
        <AppTextField
          placeholder="Comments"
          value={comments}
          onChangeText={setComments}
          multiline
          style={styles.commentsField}
        />
      </Card>

      <Card style={styles.summary}>
        <SummaryRow label="Subtotal" value={subtotal} />
        <SummaryRow label="Tax" value={taxTotal} />
        {cartageAmount > 0 && <SummaryRow label="Cartage" value={cartageAmount} />}
        <SummaryRow label="Grand total" value={estimatedTotalWithCartage} bold />
      </Card>

      <Text style={styles.note}>
        Saving a draft works fully offline: it's saved to this device immediately and synced to the
        server automatically once a connection is available. Posting (from the drafts list below) is
        what actually generates the invoice and updates stock — pricing and stock are always
        validated server-side when it syncs, never trusted from this estimate.
      </Text>

      <View style={styles.actions}>
        <View style={styles.actionSlot}>
          <DangerButton label="Cancel" onPress={handleCancel} disabled={lines.length === 0 && !customer} fullWidth />
        </View>
        <View style={styles.actionSlot}>
          <PrimaryButton
            label={isSubmitting ? "Saving…" : editingDraftId ? "Save Changes" : "Save Draft"}
            onPress={handleSaveDraft}
            disabled={!canSaveDraft}
            loading={isSubmitting}
            fullWidth
          />
        </View>
      </View>

      {pendingSales.length > 0 && (
        <>
          <Text style={styles.sectionHeading}>Invoice Drafts</Text>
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
              renderItem={({ item }) => (
                <PendingSaleRow
                  sale={item}
                  isLoading={loadingDraftId === item.id}
                  onEdit={() => loadDraftForEditing(item)}
                  onPost={() => setPostingDraftId(item.id)}
                  onDiscard={() => setDiscardingDraftId(item.id)}
                  onRetry={() => retrySale(item.id)}
                />
              )}
            />
          </Card>
        </>
      )}

      <ConfirmationDialog
        visible={Boolean(postingDraftId)}
        title="Post this invoice?"
        message={
          postingDraft
            ? `${postingDraft.customerName} · ${postingDraft.items.length} item(s) · est. ${postingDraft.estimatedGrandTotal.toFixed(2)} - this will generate the invoice and update stock, and cannot be edited afterward.`
            : undefined
        }
        confirmLabel="Post"
        onConfirm={handleConfirmPost}
        onCancel={() => setPostingDraftId(null)}
      />
      <ConfirmationDialog
        visible={Boolean(discardingDraftId)}
        title="Discard this draft?"
        message="This invoice has not been posted and will be permanently removed."
        confirmLabel="Discard"
        destructive
        onConfirm={handleConfirmDiscard}
        onCancel={() => setDiscardingDraftId(null)}
      />
    </ScrollView>
  );
}

/**
 * Keeps its own text while typing (so the field can briefly be empty or "0" mid-edit without
 * snapping back to the last committed quantity), and only calls onChangeQuantity with a valid
 * positive integer. Quantity 0 is treated as "remove" the same way the old stepper did.
 */
function QtyInput({ quantity, onChangeQuantity }: { quantity: number; onChangeQuantity: (quantity: number) => void }) {
  const { colors } = useAppTheme();
  const [text, setText] = useState(String(quantity));

  useEffect(() => {
    setText(String(quantity));
  }, [quantity]);

  function handleChangeText(value: string) {
    const digitsOnly = value.replace(/[^0-9]/g, "");
    setText(digitsOnly);
    if (digitsOnly.length > 0) {
      onChangeQuantity(Number(digitsOnly));
    }
  }

  function handleBlur() {
    if (text.length === 0) {
      setText(String(quantity));
    }
  }

  return (
    <TextInput
      style={[
        qtyInputStyle,
        { backgroundColor: colors.surfaceAlt, color: colors.textPrimary, borderColor: colors.border },
      ]}
      value={text}
      onChangeText={handleChangeText}
      onBlur={handleBlur}
      keyboardType="number-pad"
      selectTextOnFocus
      placeholderTextColor={colors.placeholder}
    />
  );
}

const qtyInputStyle = {
  minWidth: 44,
  textAlign: "center" as const,
  fontWeight: "600" as const,
  fontSize: 15,
  borderWidth: 1,
  borderRadius: radius.sm,
  paddingVertical: 6,
  paddingHorizontal: 8,
};

function stageLabel(stage: PendingSaleStage): string {
  switch (stage) {
    case "DRAFT_PENDING":
      return "Queued — awaiting sync";
    case "UPDATE_PENDING":
      return "Edited — awaiting sync";
    case "DRAFT_SYNCED":
      return "Draft saved";
    case "POST_PENDING":
      return "Posting…";
    case "SYNCED":
      return "Posted";
    case "FAILED":
      return "Failed";
  }
}

function PendingSaleRow({
  sale,
  isLoading,
  onEdit,
  onPost,
  onDiscard,
  onRetry,
}: {
  sale: PendingSale;
  isLoading: boolean;
  onEdit: () => void;
  onPost: () => void;
  onDiscard: () => void;
  onRetry: () => void;
}) {
  const { colors, typography } = useAppTheme();
  const styles = useMemo(() => makeStyles(colors, typography), [colors, typography]);
  const isPosted = sale.stage === "SYNCED";
  const isPosting = sale.stage === "POST_PENDING";

  return (
    <View style={styles.pendingRow}>
      <View style={styles.pendingInfo}>
        <Text style={typography.body}>
          {sale.serverSaleNumber ?? sale.customerName} · {sale.items.length} item(s)
        </Text>
        <Text style={typography.caption}>
          {sale.customerName} · est. {sale.estimatedGrandTotal.toFixed(2)}
        </Text>
        <StatusBadge label={stageLabel(sale.stage)} tone={syncStageTone(sale.stage)} />
        {sale.stage === "FAILED" && sale.errorMessage && <Text style={styles.pendingError}>{sale.errorMessage}</Text>}
      </View>
      <View style={styles.draftActions}>
        {sale.stage === "FAILED" ? (
          <TouchableOpacity style={styles.retryButton} onPress={onRetry}>
            <Text style={styles.retryButtonText}>Retry</Text>
          </TouchableOpacity>
        ) : !isPosted ? (
          <>
            <TouchableOpacity onPress={onEdit} disabled={isPosting || isLoading} style={styles.draftActionButton}>
              <Ionicons name="create-outline" size={18} color={isPosting || isLoading ? colors.border : colors.secondary} />
            </TouchableOpacity>
            <TouchableOpacity onPress={onDiscard} disabled={isPosting || isLoading} style={styles.draftActionButton}>
              <Ionicons name="trash-outline" size={18} color={isPosting || isLoading ? colors.border : colors.error} />
            </TouchableOpacity>
            <SecondaryButton label={isPosting ? "Posting…" : "Post"} onPress={onPost} disabled={isPosting} loading={isPosting} />
          </>
        ) : null}
      </View>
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
  sectionHeading: { ...typography.sectionTitle, marginBottom: spacing.sm },
  searchCard: { marginBottom: spacing.md, padding: spacing.md },
  pickRow: { paddingVertical: spacing.sm, borderTopWidth: 1, borderTopColor: colors.border },
  cancelChangeLink: { marginBottom: spacing.sm },
  cancelChangeLinkText: { color: colors.secondary, fontWeight: "600", fontSize: 13 },
  customerBanner: { marginBottom: spacing.md, padding: spacing.md },
  customerBannerRow: { flexDirection: "row", justifyContent: "space-between", alignItems: "center" },
  changeLinkText: { color: colors.secondary, fontWeight: "600", fontSize: 13 },
  productResultRow: {
    flexDirection: "row",
    alignItems: "center",
    justifyContent: "space-between",
    paddingVertical: spacing.sm,
    borderTopWidth: 1,
    borderTopColor: colors.border,
  },
  addButton: {
    flexDirection: "row",
    alignItems: "center",
    gap: 4,
    backgroundColor: colors.primary,
    borderRadius: radius.md,
    paddingVertical: spacing.sm,
    paddingHorizontal: spacing.md,
  },
  addButtonText: { color: colors.textInverse, fontWeight: "600", fontSize: 13 },
  row: { marginBottom: spacing.sm, flexDirection: "row", justifyContent: "space-between", alignItems: "center" },
  info: { flex: 1, paddingRight: spacing.sm },
  qtyControls: { flexDirection: "row", alignItems: "center", gap: spacing.sm },
  removeButton: { marginLeft: spacing.xs, padding: 4 },
  deliveryDetails: { marginTop: spacing.sm, padding: spacing.md },
  deliveryRow: { flexDirection: "row", gap: spacing.sm },
  deliveryField: { flex: 1 },
  commentsField: { marginTop: spacing.sm, minHeight: 70, textAlignVertical: "top" },
  summary: { marginTop: spacing.sm, padding: spacing.md },
  summaryRow: { flexDirection: "row", justifyContent: "space-between", paddingVertical: 2 },
  summaryBold: { fontWeight: "700", color: colors.textPrimary },
  note: { ...typography.caption, marginTop: spacing.md, marginBottom: spacing.md },
  actions: { flexDirection: "row", gap: spacing.md },
  actionSlot: { flex: 1 },
  pendingSection: { marginTop: spacing.sm, padding: spacing.md },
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
  draftActions: { flexDirection: "row", alignItems: "center", gap: spacing.sm },
  draftActionButton: { padding: 4 },
  pendingInfo: { flex: 1, gap: 3 },
  pendingError: { fontSize: 11, color: colors.error },
  retryButton: { borderWidth: 1, borderColor: colors.secondary, borderRadius: radius.sm, paddingVertical: 4, paddingHorizontal: 10 },
  retryButtonText: { color: colors.secondary, fontWeight: "600", fontSize: 12 },
});
