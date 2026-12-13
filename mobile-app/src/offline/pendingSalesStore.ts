import * as Crypto from "expo-crypto";
import { getDatabase } from "./db";
import { type PendingSale, type PendingSaleItem, type PendingSaleRow, rowToPendingSale } from "./types";

export async function createPendingSale(
  customerId: string,
  customerName: string,
  items: PendingSaleItem[],
  estimatedGrandTotal: number,
  vehicleNo: string | null = null,
  referenceNo: string | null = null,
  cartageAmount: number | null = null,
  comments: string | null = null,
  invoiceDate: string | null = null,
): Promise<PendingSale> {
  const db = await getDatabase();
  const id = Crypto.randomUUID();
  const now = new Date().toISOString();
  await db.runAsync(
    `INSERT INTO pending_sales
       (id, customer_id, customer_name, items_json, estimated_grand_total, stage, intended_stage, vehicle_no, reference_no, cartage_amount, comments, invoice_date, created_at, updated_at)
     VALUES (?, ?, ?, ?, ?, 'DRAFT_PENDING', 'DRAFT_SYNCED', ?, ?, ?, ?, ?, ?, ?)`,
    [
      id,
      customerId,
      customerName,
      JSON.stringify(items),
      estimatedGrandTotal,
      vehicleNo,
      referenceNo,
      cartageAmount,
      comments,
      invoiceDate,
      now,
      now,
    ],
  );
  return {
    id,
    customerId,
    customerName,
    items,
    estimatedGrandTotal,
    stage: "DRAFT_PENDING",
    intendedStage: "DRAFT_SYNCED",
    serverSaleId: null,
    serverSaleNumber: null,
    errorMessage: null,
    vehicleNo,
    referenceNo,
    cartageAmount,
    comments,
    invoiceDate,
    createdAt: now,
    updatedAt: now,
  };
}

/**
 * Overwrites a draft's fields for editing - mirrors updatePendingPayment. If it hasn't reached
 * the server yet this just rewrites what DRAFT_PENDING will send; if it has (server_sale_id is
 * set), it queues an UPDATE_PENDING so the next sync pass calls PUT /api/v1/sales/{id}.
 */
export async function updatePendingSale(
  id: string,
  customerId: string,
  customerName: string,
  items: PendingSaleItem[],
  estimatedGrandTotal: number,
  vehicleNo: string | null,
  referenceNo: string | null,
  cartageAmount: number | null,
  comments: string | null,
): Promise<void> {
  const db = await getDatabase();
  await db.runAsync(
    `UPDATE pending_sales
     SET customer_id = ?, customer_name = ?, items_json = ?, estimated_grand_total = ?,
         vehicle_no = ?, reference_no = ?, cartage_amount = ?, comments = ?, error_message = NULL, updated_at = ?,
         stage = CASE WHEN server_sale_id IS NULL THEN 'DRAFT_PENDING' ELSE 'UPDATE_PENDING' END
     WHERE id = ?`,
    [
      customerId,
      customerName,
      JSON.stringify(items),
      estimatedGrandTotal,
      vehicleNo,
      referenceNo,
      cartageAmount,
      comments,
      new Date().toISOString(),
      id,
    ],
  );
}

/** Marks a draft (whatever its current stage) as wanting to be posted - the next sync pass creates/updates it first if needed, then posts it. */
export async function markSalePosting(id: string): Promise<void> {
  const db = await getDatabase();
  await db.runAsync(
    `UPDATE pending_sales SET stage = 'POST_PENDING', intended_stage = 'SYNCED', error_message = NULL, updated_at = ? WHERE id = ?`,
    [new Date().toISOString(), id],
  );
}

export async function listPendingSales(): Promise<PendingSale[]> {
  const db = await getDatabase();
  const rows = await db.getAllAsync<PendingSaleRow>("SELECT * FROM pending_sales ORDER BY created_at DESC");
  return rows.map(rowToPendingSale);
}

export async function listSalesNeedingSync(): Promise<PendingSale[]> {
  const db = await getDatabase();
  const rows = await db.getAllAsync<PendingSaleRow>(
    "SELECT * FROM pending_sales WHERE stage IN ('DRAFT_PENDING', 'UPDATE_PENDING', 'POST_PENDING') ORDER BY created_at ASC",
  );
  return rows.map(rowToPendingSale);
}

/** The draft now exists on the server (freshly created, or just edited) - rests here unless intendedStage says it should keep going to POST_PENDING. */
export async function markSaleDraftSynced(id: string, serverSaleId: string, serverSaleNumber: string | null): Promise<void> {
  const db = await getDatabase();
  await db.runAsync(
    `UPDATE pending_sales
     SET stage = 'DRAFT_SYNCED', server_sale_id = ?, server_sale_number = ?, error_message = NULL, updated_at = ?
     WHERE id = ?`,
    [serverSaleId, serverSaleNumber, new Date().toISOString(), id],
  );
}

export async function markSalePosted(id: string, serverSaleNumber: string | null): Promise<void> {
  const db = await getDatabase();
  await db.runAsync(
    `UPDATE pending_sales
     SET stage = 'SYNCED', server_sale_number = ?, error_message = NULL, updated_at = ?
     WHERE id = ?`,
    [serverSaleNumber, new Date().toISOString(), id],
  );
}

export async function markSaleFailed(id: string, errorMessage: string): Promise<void> {
  const db = await getDatabase();
  await db.runAsync(
    `UPDATE pending_sales SET stage = 'FAILED', error_message = ?, updated_at = ? WHERE id = ?`,
    [errorMessage, new Date().toISOString(), id],
  );
}

/**
 * Lets the user retry a FAILED row - resumes toward whatever it was actually trying to reach
 * (intended_stage), not always toward posting, since a draft-only save can fail too.
 */
export async function retryPendingSale(id: string): Promise<void> {
  const db = await getDatabase();
  await db.runAsync(
    `UPDATE pending_sales
     SET stage = CASE
           WHEN intended_stage = 'SYNCED' THEN 'POST_PENDING'
           WHEN server_sale_id IS NULL THEN 'DRAFT_PENDING'
           ELSE 'UPDATE_PENDING'
         END,
         error_message = NULL, updated_at = ?
     WHERE id = ?`,
    [new Date().toISOString(), id],
  );
}

/** Discards a draft locally. Callers should best-effort DELETE it server-side first if it has already synced (see SyncContext.discardDraftSale). */
export async function discardPendingSale(id: string): Promise<void> {
  const db = await getDatabase();
  await db.runAsync("DELETE FROM pending_sales WHERE id = ?", [id]);
}
