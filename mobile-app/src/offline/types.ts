/**
 * Mirrors PendingPaymentStage: a sale can now rest indefinitely at DRAFT_SYNCED (saved, editable,
 * not yet posted) instead of always auto-chaining through to POST_PENDING. UPDATE_PENDING is an
 * edit queued against an already-synced draft. `intendedStage` (DRAFT_SYNCED or SYNCED) records
 * which of those two the row is ultimately trying to reach, independent of `stage`.
 */
export type PendingSaleStage = "DRAFT_PENDING" | "UPDATE_PENDING" | "POST_PENDING" | "DRAFT_SYNCED" | "SYNCED" | "FAILED";

export type PendingSaleIntendedStage = "DRAFT_SYNCED" | "SYNCED";

export interface PendingSaleItem {
  productId: string;
  productName: string;
  quantity: number;
  unitPriceEstimate: number;
}

/**
 * One row = one offline-originated sale attempt. `id` is both the SQLite primary key and the
 * value sent to the backend as clientTransactionId AND idempotencyKey (see
 * docs/OFFLINE_SYNC_DESIGN.md) - every retry of this same row must reuse the same id so the
 * server can deduplicate a create-sale call that actually succeeded but whose response was
 * lost to a dropped connection.
 */
export interface PendingSale {
  id: string;
  customerId: string;
  customerName: string;
  items: PendingSaleItem[];
  estimatedGrandTotal: number;
  stage: PendingSaleStage;
  intendedStage: PendingSaleIntendedStage;
  serverSaleId: string | null;
  serverSaleNumber: string | null;
  errorMessage: string | null;
  vehicleNo: string | null;
  referenceNo: string | null;
  cartageAmount: number | null;
  comments: string | null;
  invoiceDate: string | null;
  createdAt: string;
  updatedAt: string;
}

export interface PendingSaleRow {
  id: string;
  customer_id: string;
  customer_name: string;
  items_json: string;
  estimated_grand_total: number;
  stage: PendingSaleStage;
  intended_stage: PendingSaleIntendedStage;
  server_sale_id: string | null;
  server_sale_number: string | null;
  error_message: string | null;
  vehicle_no: string | null;
  reference_no: string | null;
  cartage_amount: number | null;
  comments: string | null;
  invoice_date: string | null;
  created_at: string;
  updated_at: string;
}

export function rowToPendingSale(row: PendingSaleRow): PendingSale {
  return {
    id: row.id,
    customerId: row.customer_id,
    customerName: row.customer_name,
    items: JSON.parse(row.items_json) as PendingSaleItem[],
    estimatedGrandTotal: row.estimated_grand_total,
    stage: row.stage,
    intendedStage: row.intended_stage ?? "SYNCED",
    serverSaleId: row.server_sale_id,
    serverSaleNumber: row.server_sale_number,
    errorMessage: row.error_message,
    vehicleNo: row.vehicle_no,
    referenceNo: row.reference_no,
    cartageAmount: row.cartage_amount,
    comments: row.comments,
    invoiceDate: row.invoice_date,
    createdAt: row.created_at,
    updatedAt: row.updated_at,
  };
}

/**
 * A payment collection slip goes through the same create-draft-then-post two-step as a sale
 * (DRAFT_PENDING -> POST_PENDING -> SYNCED), but - unlike a sale, which always auto-chains
 * straight through to POST_PENDING - a slip can rest indefinitely at DRAFT_SYNCED: the user may
 * save it and come back to edit it (cheque not cleared yet, amount still being confirmed) before
 * ever posting. UPDATE_PENDING is that edit, queued the same way once the draft already exists
 * on the server. `intendedStage` (DRAFT_SYNCED or SYNCED) records which of those two states the
 * row is ultimately trying to reach, independent of `stage` - the in-progress/failed step -
 * because a FAILED row must resume toward the right target instead of always chaining to post.
 */
export type PendingPaymentStage = "DRAFT_PENDING" | "UPDATE_PENDING" | "POST_PENDING" | "DRAFT_SYNCED" | "SYNCED" | "FAILED";

export type PendingPaymentIntendedStage = "DRAFT_SYNCED" | "SYNCED";

export type PendingPaymentMethod = "CASH" | "BANK_TRANSFER" | "CHEQUE" | "MIXED" | "OTHER";

export type PendingPaymentInstrumentType = "CASH" | "CHEQUE";

export interface PendingPaymentAllocation {
  invoiceId: string;
  invoiceNumber: string;
  amount: number;
  instrumentType: PendingPaymentInstrumentType;
  chequeNumber: string | null;
  bankName: string | null;
  clearingDate: string | null;
}

export interface PendingPayment {
  id: string;
  customerId: string;
  customerName: string;
  amount: number;
  paymentMethod: PendingPaymentMethod;
  allocations: PendingPaymentAllocation[];
  stage: PendingPaymentStage;
  intendedStage: PendingPaymentIntendedStage;
  serverPaymentId: string | null;
  serverPaymentNumber: string | null;
  errorMessage: string | null;
  notes: string | null;
  discountAmount: number | null;
  relatedPaymentId: string | null;
  paymentDate: string | null;
  createdAt: string;
  updatedAt: string;
}

export interface PendingPaymentRow {
  id: string;
  customer_id: string;
  customer_name: string;
  amount: number;
  payment_method: PendingPaymentMethod;
  allocations_json: string;
  stage: PendingPaymentStage;
  intended_stage: PendingPaymentIntendedStage;
  server_payment_id: string | null;
  server_payment_number: string | null;
  error_message: string | null;
  notes: string | null;
  discount_amount: number | null;
  related_payment_id: string | null;
  payment_date: string | null;
  created_at: string;
  updated_at: string;
}

export function rowToPendingPayment(row: PendingPaymentRow): PendingPayment {
  return {
    id: row.id,
    customerId: row.customer_id,
    customerName: row.customer_name,
    amount: row.amount,
    paymentMethod: row.payment_method,
    allocations: JSON.parse(row.allocations_json) as PendingPaymentAllocation[],
    stage: row.stage,
    intendedStage: row.intended_stage ?? "SYNCED",
    serverPaymentId: row.server_payment_id,
    serverPaymentNumber: row.server_payment_number,
    errorMessage: row.error_message,
    notes: row.notes,
    discountAmount: row.discount_amount,
    relatedPaymentId: row.related_payment_id,
    paymentDate: row.payment_date,
    createdAt: row.created_at,
    updatedAt: row.updated_at,
  };
}
