export type PendingSaleStage = "DRAFT_PENDING" | "POST_PENDING" | "SYNCED" | "FAILED";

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
  serverSaleId: string | null;
  serverSaleNumber: string | null;
  errorMessage: string | null;
  vehicleNo: string | null;
  referenceNo: string | null;
  cartageAmount: number | null;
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
  server_sale_id: string | null;
  server_sale_number: string | null;
  error_message: string | null;
  vehicle_no: string | null;
  reference_no: string | null;
  cartage_amount: number | null;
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
    serverSaleId: row.server_sale_id,
    serverSaleNumber: row.server_sale_number,
    errorMessage: row.error_message,
    vehicleNo: row.vehicle_no,
    referenceNo: row.reference_no,
    cartageAmount: row.cartage_amount,
    createdAt: row.created_at,
    updatedAt: row.updated_at,
  };
}

export type PendingPaymentStage = "PENDING" | "SYNCED" | "FAILED";

export type PendingPaymentMethod = "CASH" | "BANK_TRANSFER" | "CHEQUE" | "OTHER";

export interface PendingPaymentAllocation {
  invoiceId: string;
  invoiceNumber: string;
  amount: number;
}

/**
 * One row = one offline-originated payment attempt. Unlike a sale (create-then-post, two server
 * steps), recording a payment is a single `POST /api/v1/payments` call, so there's no
 * intermediate stage - `id` doubles as the idempotencyKey the same way a pending sale's `id`
 * doubles as its clientTransactionId/idempotencyKey (see docs/OFFLINE_SYNC_DESIGN.md).
 */
export interface PendingPayment {
  id: string;
  customerId: string;
  customerName: string;
  amount: number;
  paymentMethod: PendingPaymentMethod;
  allocations: PendingPaymentAllocation[];
  stage: PendingPaymentStage;
  serverPaymentId: string | null;
  serverPaymentNumber: string | null;
  errorMessage: string | null;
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
  server_payment_id: string | null;
  server_payment_number: string | null;
  error_message: string | null;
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
    serverPaymentId: row.server_payment_id,
    serverPaymentNumber: row.server_payment_number,
    errorMessage: row.error_message,
    createdAt: row.created_at,
    updatedAt: row.updated_at,
  };
}
