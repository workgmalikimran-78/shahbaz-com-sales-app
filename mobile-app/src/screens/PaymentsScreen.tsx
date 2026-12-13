import { useMemo, useState } from "react";
import { useQuery } from "@tanstack/react-query";
import { Alert, FlatList, ScrollView, StyleSheet, Text, TouchableOpacity, View } from "react-native";
import { Ionicons } from "@expo/vector-icons";
import { searchCustomers } from "../api/customers";
import { listOutstandingInvoicesForCustomer } from "../api/invoices";
import { listPayments } from "../api/payments";
import { useCart } from "../cart/CartContext";
import { useSync } from "../offline/SyncContext";
import type { PendingPayment, PendingPaymentAllocation, PendingPaymentStage } from "../offline/types";
import type { Customer, InvoiceResponse, PaymentInstrumentType, PaymentMethod, PaymentResponse } from "../api/types";
import { amountToWordsPhrase } from "../utils/numberToWords";
import { Card } from "../components/Card";
import { AppTextField } from "../components/AppTextField";
import { Chip } from "../components/Chip";
import { PrimaryButton, SecondaryButton } from "../components/Button";
import { ConfirmationDialog } from "../components/ConfirmationDialog";
import { EmptyState } from "../components/EmptyState";
import { LoadingState } from "../components/LoadingState";
import { SearchField } from "../components/SearchField";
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

/** A plain "YYYY-MM-DD" (or null if blank/unparseable) - what the backend's LocalDate clearingDate expects. */
function dateInputToLocalDate(text: string): string | null {
  const trimmed = text.trim();
  if (!trimmed) {
    return null;
  }
  const parsed = new Date(`${trimmed}T00:00:00`);
  return Number.isNaN(parsed.getTime()) ? null : trimmed;
}

interface SlipLine {
  invoiceId: string;
  invoiceNumber: string;
  balanceDue: number;
  instrumentType: PaymentInstrumentType;
  amountText: string;
  chequeNumber: string;
  bankName: string;
  clearingDateText: string;
}

function emptyLine(invoice: InvoiceResponse): SlipLine {
  return {
    invoiceId: invoice.id,
    invoiceNumber: invoice.invoiceNumber,
    balanceDue: Number(invoice.balanceDue),
    instrumentType: "CASH",
    amountText: "",
    chequeNumber: "",
    bankName: "",
    clearingDateText: "",
  };
}

function lineFromAllocation(allocation: PendingPaymentAllocation): SlipLine {
  return {
    invoiceId: allocation.invoiceId,
    invoiceNumber: allocation.invoiceNumber,
    balanceDue: allocation.amount,
    instrumentType: allocation.instrumentType,
    amountText: String(allocation.amount),
    chequeNumber: allocation.chequeNumber ?? "",
    bankName: allocation.bankName ?? "",
    clearingDateText: allocation.clearingDate ?? "",
  };
}

function resolvePaymentMethod(lines: SlipLine[]): PaymentMethod {
  const hasCash = lines.some((line) => line.instrumentType === "CASH");
  const hasCheque = lines.some((line) => line.instrumentType === "CHEQUE");
  if (hasCash && hasCheque) return "MIXED";
  return hasCheque ? "CHEQUE" : "CASH";
}

export function PaymentsScreen() {
  const { customer, setCustomer } = useCart();
  const { pendingPayments, isSyncing, saveDraftPayment, postDraftPayment, discardDraftPayment, syncNow, retryPayment } =
    useSync();
  const { colors, typography } = useAppTheme();
  const styles = useMemo(() => makeStyles(colors, typography), [colors, typography]);
  const [isChangingCustomer, setIsChangingCustomer] = useState(false);
  const [customerSearch, setCustomerSearch] = useState("");
  const [lines, setLines] = useState<SlipLine[]>([]);
  const [editingDraftId, setEditingDraftId] = useState<string | null>(null);
  const [paymentDateText, setPaymentDateText] = useState(todayDateInput());
  const [discountText, setDiscountText] = useState("");
  const [notes, setNotes] = useState("");
  const [relatedPayment, setRelatedPayment] = useState<PaymentResponse | null>(null);
  const [isPickingRelatedPayment, setIsPickingRelatedPayment] = useState(false);
  const [isSubmitting, setIsSubmitting] = useState(false);
  const [postingDraftId, setPostingDraftId] = useState<string | null>(null);
  const [discardingDraftId, setDiscardingDraftId] = useState<string | null>(null);

  const debouncedCustomerSearch = useDebouncedValue(customerSearch);
  const showCustomerSearch = !customer || isChangingCustomer;

  const customerResults = useQuery({
    queryKey: ["payments", "customerSearch", debouncedCustomerSearch],
    queryFn: () => searchCustomers({ search: debouncedCustomerSearch }, 0, 6),
    enabled: showCustomerSearch && debouncedCustomerSearch.length > 0,
  });

  function selectCustomer(selected: Customer) {
    setCustomer(selected);
    setIsChangingCustomer(false);
    setCustomerSearch("");
  }

  // outstandingOnly is applied server-side (see api/invoices.ts) - a generous single fetch since
  // the slip should offer every bill the customer still owes on, not just a page of them.
  const { data, isLoading } = useQuery({
    queryKey: ["invoices", "customer", customer?.id, "outstanding"],
    queryFn: () => listOutstandingInvoicesForCustomer(customer!.id),
    enabled: Boolean(customer),
  });

  const outstandingInvoices = useMemo(() => data?.content ?? [], [data]);

  const relatedPaymentResults = useQuery({
    queryKey: ["payments", "related", customer?.id],
    queryFn: () => listPayments({ customerId: customer!.id, sort: "receivedAt,desc" }, 0, 10),
    enabled: Boolean(customer) && isPickingRelatedPayment,
  });

  const draftsForCustomer = useMemo(
    () => pendingPayments.filter((payment) => customer && payment.customerId === customer.id),
    [pendingPayments, customer],
  );

  const amount = lines.reduce((sum, line) => sum + (Number(line.amountText) || 0), 0);
  const discountAmount = Number(discountText) || 0;
  const total = amount + discountAmount;
  const hasValidLines =
    lines.length > 0 &&
    lines.every(
      (line) =>
        Number(line.amountText) > 0 &&
        (line.instrumentType === "CASH" ||
          (line.chequeNumber.trim().length > 0 &&
            line.bankName.trim().length > 0 &&
            dateInputToLocalDate(line.clearingDateText) !== null)),
    );

  function toggleLine(invoice: InvoiceResponse) {
    setLines((current) => {
      const exists = current.some((line) => line.invoiceId === invoice.id);
      if (exists) {
        return current.filter((line) => line.invoiceId !== invoice.id);
      }
      return [...current, emptyLine(invoice)];
    });
  }

  function updateLine(invoiceId: string, patch: Partial<SlipLine>) {
    setLines((current) => current.map((line) => (line.invoiceId === invoiceId ? { ...line, ...patch } : line)));
  }

  function removeLine(invoiceId: string) {
    setLines((current) => current.filter((line) => line.invoiceId !== invoiceId));
  }

  function resetForm() {
    setLines([]);
    setEditingDraftId(null);
    setDiscountText("");
    setNotes("");
    setRelatedPayment(null);
    setPaymentDateText(todayDateInput());
  }

  function loadDraftForEditing(draft: PendingPayment) {
    setEditingDraftId(draft.id);
    setLines(draft.allocations.map(lineFromAllocation));
    setDiscountText(draft.discountAmount ? String(draft.discountAmount) : "");
    setNotes(draft.notes ?? "");
    setPaymentDateText(draft.paymentDate ? draft.paymentDate.slice(0, 10) : todayDateInput());
  }

  async function handleSaveDraft() {
    if (!customer || !hasValidLines) {
      return;
    }
    setIsSubmitting(true);
    try {
      const allocations: PendingPaymentAllocation[] = lines.map((line) => ({
        invoiceId: line.invoiceId,
        invoiceNumber: line.invoiceNumber,
        amount: Number(line.amountText),
        instrumentType: line.instrumentType,
        chequeNumber: line.instrumentType === "CHEQUE" ? line.chequeNumber.trim() : null,
        bankName: line.instrumentType === "CHEQUE" ? line.bankName.trim() : null,
        clearingDate: line.instrumentType === "CHEQUE" ? dateInputToLocalDate(line.clearingDateText) : null,
      }));
      await saveDraftPayment(customer.id, customer.name, amount, resolvePaymentMethod(lines), allocations, {
        notes: notes.trim() || null,
        discountAmount: discountAmount > 0 ? discountAmount : null,
        relatedPaymentId: relatedPayment?.id ?? null,
        paymentDate: dateInputToIso(paymentDateText),
        existingId: editingDraftId ?? undefined,
      });
      resetForm();
      Alert.alert(
        "Draft saved",
        "This collection slip is saved on this device and will sync automatically. Post it once you're ready to settle it against the invoice(s).",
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
      await postDraftPayment(postingDraftId);
    } finally {
      setPostingDraftId(null);
    }
  }

  async function handleConfirmDiscard() {
    if (!discardingDraftId) {
      return;
    }
    try {
      await discardDraftPayment(discardingDraftId);
      if (editingDraftId === discardingDraftId) {
        resetForm();
      }
    } finally {
      setDiscardingDraftId(null);
    }
  }

  const postingDraft = draftsForCustomer.find((draft) => draft.id === postingDraftId) ?? null;

  return (
    <ScrollView style={styles.container} contentContainerStyle={styles.content}>
      <Text style={styles.sectionHeading}>Customer</Text>
      {showCustomerSearch ? (
        <Card style={styles.card}>
          <SearchField value={customerSearch} onChangeText={setCustomerSearch} placeholder="Search by name or code" />
          {customer && (
            <TouchableOpacity onPress={() => setIsChangingCustomer(false)}>
              <Text style={styles.changeLinkText}>Keep {customer.name}</Text>
            </TouchableOpacity>
          )}
          <FlatList
            scrollEnabled={false}
            data={customerResults.data?.content ?? []}
            keyExtractor={(item) => item.id}
            renderItem={({ item }) => (
              <TouchableOpacity
                onPress={() => {
                  selectCustomer(item);
                  resetForm();
                }}
                activeOpacity={0.75}
              >
                <View style={styles.invoiceRow}>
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
        <Card style={styles.card}>
          <View style={styles.customerBannerRow}>
            <View>
              <Text style={typography.cardTitle}>{customer!.customerCode}</Text>
              <Text style={typography.bodyMuted}>Outstanding balance: {customer!.outstandingBalance}</Text>
            </View>
            <TouchableOpacity onPress={() => setIsChangingCustomer(true)}>
              <Text style={styles.changeLinkText}>Change</Text>
            </TouchableOpacity>
          </View>
        </Card>
      )}

      {!customer ? (
        <EmptyState icon="person-outline" title="No customer selected" message="Search above to find a customer." />
      ) : (
        <>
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
                  const onSlip = lines.some((line) => line.invoiceId === invoice.id);
                  return (
                    <TouchableOpacity onPress={() => toggleLine(invoice)} activeOpacity={0.75}>
                      <View style={styles.invoiceRow}>
                        <View style={{ flex: 1 }}>
                          <Text style={typography.cardTitle}>{invoice.invoiceNumber}</Text>
                          <Text style={typography.bodyMuted}>
                            Due {invoice.dueDate ?? "—"} · Balance {invoice.balanceDue}
                          </Text>
                        </View>
                        <StatusBadge label={onSlip ? "On slip" : "Add"} tone={onSlip ? "success" : "neutral"} />
                      </View>
                    </TouchableOpacity>
                  );
                }}
              />
            </Card>
          )}

          <Text style={styles.sectionHeading}>Collection Slip Lines</Text>
          {lines.length === 0 ? (
            <Card style={styles.card}>
              <EmptyState icon="document-text-outline" title="No bills added" message="Tap an outstanding invoice above to add it to this slip." />
            </Card>
          ) : (
            <FlatList
              scrollEnabled={false}
              data={lines}
              keyExtractor={(line) => line.invoiceId}
              renderItem={({ item: line }) => (
                <Card style={styles.lineCard}>
                  <View style={styles.lineHeader}>
                    <Text style={typography.cardTitle}>{line.invoiceNumber}</Text>
                    <TouchableOpacity onPress={() => removeLine(line.invoiceId)}>
                      <Ionicons name="trash-outline" size={16} color={colors.error} />
                    </TouchableOpacity>
                  </View>
                  <View style={styles.methodRow}>
                    <Chip
                      label="Cash"
                      active={line.instrumentType === "CASH"}
                      onPress={() => updateLine(line.invoiceId, { instrumentType: "CASH" })}
                    />
                    <Chip
                      label="Cheque"
                      active={line.instrumentType === "CHEQUE"}
                      onPress={() => updateLine(line.invoiceId, { instrumentType: "CHEQUE" })}
                    />
                  </View>
                  <AppTextField
                    placeholder="Amount"
                    keyboardType="decimal-pad"
                    value={line.amountText}
                    onChangeText={(text) => updateLine(line.invoiceId, { amountText: text })}
                  />
                  {line.instrumentType === "CHEQUE" && (
                    <>
                      <AppTextField
                        placeholder="Cheque No."
                        value={line.chequeNumber}
                        onChangeText={(text) => updateLine(line.invoiceId, { chequeNumber: text })}
                      />
                      <AppTextField
                        placeholder="Bank Name"
                        value={line.bankName}
                        onChangeText={(text) => updateLine(line.invoiceId, { bankName: text })}
                      />
                      <AppTextField
                        placeholder="Clearing Date (YYYY-MM-DD)"
                        value={line.clearingDateText}
                        onChangeText={(text) => updateLine(line.invoiceId, { clearingDateText: text })}
                      />
                    </>
                  )}
                </Card>
              )}
            />
          )}

          <Text style={styles.sectionHeading}>Slip Details</Text>
          <Card style={styles.card}>
            <Text style={typography.label}>Date</Text>
            <AppTextField placeholder="YYYY-MM-DD" value={paymentDateText} onChangeText={setPaymentDateText} />
            <AppTextField
              placeholder="Discount amount"
              keyboardType="decimal-pad"
              value={discountText}
              onChangeText={setDiscountText}
            />
            <AppTextField placeholder="Comments" value={notes} onChangeText={setNotes} multiline style={styles.commentsField} />

            <Text style={typography.label}>Related Payment</Text>
            {relatedPayment ? (
              <View style={styles.relatedPaymentChip}>
                <Text style={typography.body}>
                  {relatedPayment.paymentNumber} · {relatedPayment.amount}
                </Text>
                <TouchableOpacity onPress={() => setRelatedPayment(null)}>
                  <Text style={styles.changeLinkText}>Remove</Text>
                </TouchableOpacity>
              </View>
            ) : (
              <TouchableOpacity onPress={() => setIsPickingRelatedPayment((value) => !value)}>
                <Text style={styles.changeLinkText}>
                  {isPickingRelatedPayment ? "Hide payments" : "Link to a previous payment"}
                </Text>
              </TouchableOpacity>
            )}
            {isPickingRelatedPayment && !relatedPayment && (
              <FlatList
                scrollEnabled={false}
                data={relatedPaymentResults.data?.content ?? []}
                keyExtractor={(item) => item.id}
                ListEmptyComponent={<Text style={typography.bodyMuted}>No previous payments for this customer.</Text>}
                renderItem={({ item }) => (
                  <TouchableOpacity
                    onPress={() => {
                      setRelatedPayment(item);
                      setIsPickingRelatedPayment(false);
                    }}
                    style={styles.relatedPaymentRow}
                  >
                    <Text style={typography.body}>{item.paymentNumber}</Text>
                    <Text style={typography.bodyMuted}>
                      {item.paymentMethod.replace("_", " ")} · {item.amount}
                    </Text>
                  </TouchableOpacity>
                )}
              />
            )}

            <View style={styles.divider} />
            <View style={styles.totalRow}>
              <Text style={typography.bodyMuted}>Amount collected</Text>
              <Text style={typography.body}>{amount.toFixed(2)}</Text>
            </View>
            {discountAmount > 0 && (
              <View style={styles.totalRow}>
                <Text style={typography.bodyMuted}>Discount</Text>
                <Text style={typography.body}>{discountAmount.toFixed(2)}</Text>
              </View>
            )}
            <View style={styles.totalRow}>
              <Text style={[typography.body, styles.totalBold]}>Total</Text>
              <Text style={[typography.body, styles.totalBold]}>{total.toFixed(2)}</Text>
            </View>
            {total > 0 && <Text style={[typography.caption, styles.amountInWords]}>{amountToWordsPhrase(total)}</Text>}

            <Text style={[typography.caption, styles.note]}>
              Saving a draft works fully offline. Posting settles it against the invoice(s) and updates the
              customer's balance - do that once cheques are confirmed, not before.
            </Text>
            <View style={styles.actions}>
              <View style={styles.actionSlot}>
                <SecondaryButton label="Clear" onPress={resetForm} disabled={lines.length === 0 && !editingDraftId} fullWidth />
              </View>
              <View style={styles.actionSlot}>
                <PrimaryButton
                  label={isSubmitting ? "Saving…" : editingDraftId ? "Save Changes" : "Save Draft"}
                  onPress={handleSaveDraft}
                  disabled={!hasValidLines}
                  loading={isSubmitting}
                  fullWidth
                />
              </View>
            </View>
          </Card>

          {draftsForCustomer.length > 0 && (
            <>
              <Text style={styles.sectionHeading}>This Customer's Slips</Text>
              <Card style={styles.card}>
                <FlatList
                  scrollEnabled={false}
                  data={draftsForCustomer}
                  keyExtractor={(draft) => draft.id}
                  renderItem={({ item }) => (
                    <DraftRow
                      draft={item}
                      onEdit={() => loadDraftForEditing(item)}
                      onPost={() => setPostingDraftId(item.id)}
                      onDiscard={() => setDiscardingDraftId(item.id)}
                      onRetry={() => retryPayment(item.id)}
                    />
                  )}
                />
              </Card>
            </>
          )}

          {pendingPayments.length > 0 && (
            <Card style={styles.card}>
              <View style={styles.pendingHeader}>
                <Text style={typography.sectionTitle}>Offline sync queue</Text>
                <TouchableOpacity onPress={() => syncNow()} disabled={isSyncing}>
                  <Text style={styles.syncNowText}>{isSyncing ? "Syncing…" : "Sync now"}</Text>
                </TouchableOpacity>
              </View>
            </Card>
          )}
        </>
      )}

      <ConfirmationDialog
        visible={Boolean(postingDraftId)}
        title="Post this collection slip?"
        message={
          postingDraft
            ? `${postingDraft.customerName} · ${postingDraft.allocations.length} bill(s) · Total ${postingDraft.amount.toFixed(2)} - this will update the invoice balance(s) and cannot be edited afterward.`
            : undefined
        }
        confirmLabel="Post"
        onConfirm={handleConfirmPost}
        onCancel={() => setPostingDraftId(null)}
      />
      <ConfirmationDialog
        visible={Boolean(discardingDraftId)}
        title="Discard this draft?"
        message="This collection slip has not been posted and will be permanently removed."
        confirmLabel="Discard"
        destructive
        onConfirm={handleConfirmDiscard}
        onCancel={() => setDiscardingDraftId(null)}
      />
    </ScrollView>
  );
}

function stageLabel(stage: PendingPaymentStage): string {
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

function DraftRow({
  draft,
  onEdit,
  onPost,
  onDiscard,
  onRetry,
}: {
  draft: PendingPayment;
  onEdit: () => void;
  onPost: () => void;
  onDiscard: () => void;
  onRetry: () => void;
}) {
  const { colors, typography } = useAppTheme();
  const styles = useMemo(() => makeStyles(colors, typography), [colors, typography]);
  const isPosted = draft.stage === "SYNCED";
  const isPosting = draft.stage === "POST_PENDING";

  return (
    <View style={styles.draftRow}>
      <View style={styles.pendingInfo}>
        <Text style={typography.body}>
          {draft.serverPaymentNumber ?? "Draft"} · {draft.amount.toFixed(2)}
        </Text>
        <Text style={typography.caption}>
          {draft.allocations.length} bill(s) · {draft.paymentMethod.replace("_", " ")}
        </Text>
        <StatusBadge label={stageLabel(draft.stage)} tone={syncStageTone(draft.stage)} />
        {draft.stage === "FAILED" && draft.errorMessage && <Text style={styles.pendingError}>{draft.errorMessage}</Text>}
      </View>
      <View style={styles.draftActions}>
        {draft.stage === "FAILED" ? (
          <TouchableOpacity style={styles.retryButton} onPress={onRetry}>
            <Text style={styles.retryButtonText}>Retry</Text>
          </TouchableOpacity>
        ) : !isPosted ? (
          <>
            <TouchableOpacity onPress={onEdit} disabled={isPosting} style={styles.draftActionButton}>
              <Ionicons name="create-outline" size={18} color={isPosting ? colors.border : colors.secondary} />
            </TouchableOpacity>
            <TouchableOpacity onPress={onDiscard} disabled={isPosting} style={styles.draftActionButton}>
              <Ionicons name="trash-outline" size={18} color={isPosting ? colors.border : colors.error} />
            </TouchableOpacity>
            <SecondaryButton label={isPosting ? "Posting…" : "Post"} onPress={onPost} disabled={isPosting} loading={isPosting} />
          </>
        ) : null}
      </View>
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
  lineCard: { padding: spacing.md, marginBottom: spacing.sm },
  lineHeader: { flexDirection: "row", justifyContent: "space-between", alignItems: "center", marginBottom: spacing.sm },
  divider: { height: 1, backgroundColor: colors.border, marginTop: spacing.sm, marginBottom: spacing.sm },
  methodRow: { flexDirection: "row", flexWrap: "wrap", marginBottom: spacing.sm },
  commentsField: { minHeight: 70, textAlignVertical: "top" },
  changeLinkText: { color: colors.secondary, fontWeight: "600", fontSize: 13, marginBottom: spacing.sm },
  customerBannerRow: { flexDirection: "row", justifyContent: "space-between", alignItems: "center" },
  relatedPaymentChip: {
    flexDirection: "row",
    justifyContent: "space-between",
    alignItems: "center",
    backgroundColor: colors.surfaceAlt,
    borderRadius: radius.md,
    padding: spacing.sm,
    marginBottom: spacing.sm,
  },
  relatedPaymentRow: {
    paddingVertical: spacing.sm,
    borderTopWidth: 1,
    borderTopColor: colors.border,
  },
  totalRow: { flexDirection: "row", justifyContent: "space-between", paddingVertical: 2 },
  totalBold: { fontWeight: "700" },
  amountInWords: { marginTop: spacing.xs, fontStyle: "italic" },
  note: { marginTop: spacing.md, marginBottom: spacing.md },
  actions: { flexDirection: "row", gap: spacing.md },
  actionSlot: { flex: 1 },
  pendingHeader: { flexDirection: "row", justifyContent: "space-between", alignItems: "center" },
  syncNowText: { color: colors.secondary, fontWeight: "600", fontSize: 13 },
  draftRow: {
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
  retryButton: { borderWidth: 1, borderColor: colors.secondary, borderRadius: 6, paddingVertical: 4, paddingHorizontal: 10 },
  retryButtonText: { color: colors.secondary, fontWeight: "600", fontSize: 12 },
});
