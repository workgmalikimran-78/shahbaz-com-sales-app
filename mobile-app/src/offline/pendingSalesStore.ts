import * as Crypto from "expo-crypto";
import { getDatabase } from "./db";
import { type PendingSale, type PendingSaleItem, type PendingSaleRow, rowToPendingSale } from "./types";

export async function enqueuePendingSale(
  customerId: string,
  customerName: string,
  items: PendingSaleItem[],
  estimatedGrandTotal: number,
  vehicleNo: string | null = null,
  referenceNo: string | null = null,
  cartageAmount: number | null = null,
): Promise<PendingSale> {
  const db = await getDatabase();
  const id = Crypto.randomUUID();
  const now = new Date().toISOString();
  await db.runAsync(
    `INSERT INTO pending_sales
       (id, customer_id, customer_name, items_json, estimated_grand_total, stage, vehicle_no, reference_no, cartage_amount, created_at, updated_at)
     VALUES (?, ?, ?, ?, ?, 'DRAFT_PENDING', ?, ?, ?, ?, ?)`,
    [id, customerId, customerName, JSON.stringify(items), estimatedGrandTotal, vehicleNo, referenceNo, cartageAmount, now, now],
  );
  return {
    id,
    customerId,
    customerName,
    items,
    estimatedGrandTotal,
    stage: "DRAFT_PENDING",
    serverSaleId: null,
    serverSaleNumber: null,
    errorMessage: null,
    vehicleNo,
    referenceNo,
    cartageAmount,
    createdAt: now,
    updatedAt: now,
  };
}

export async function listPendingSales(): Promise<PendingSale[]> {
  const db = await getDatabase();
  const rows = await db.getAllAsync<PendingSaleRow>("SELECT * FROM pending_sales ORDER BY created_at DESC");
  return rows.map(rowToPendingSale);
}

export async function listSalesNeedingSync(): Promise<PendingSale[]> {
  const db = await getDatabase();
  const rows = await db.getAllAsync<PendingSaleRow>(
    "SELECT * FROM pending_sales WHERE stage IN ('DRAFT_PENDING', 'POST_PENDING') ORDER BY created_at ASC",
  );
  return rows.map(rowToPendingSale);
}

export async function markAwaitingPost(id: string, serverSaleId: string, serverSaleNumber: string | null): Promise<void> {
  const db = await getDatabase();
  await db.runAsync(
    `UPDATE pending_sales
     SET stage = 'POST_PENDING', server_sale_id = ?, server_sale_number = ?, error_message = NULL, updated_at = ?
     WHERE id = ?`,
    [serverSaleId, serverSaleNumber, new Date().toISOString(), id],
  );
}

export async function markSynced(id: string, serverSaleNumber: string | null): Promise<void> {
  const db = await getDatabase();
  await db.runAsync(
    `UPDATE pending_sales
     SET stage = 'SYNCED', server_sale_number = ?, error_message = NULL, updated_at = ?
     WHERE id = ?`,
    [serverSaleNumber, new Date().toISOString(), id],
  );
}

export async function markFailed(id: string, errorMessage: string): Promise<void> {
  const db = await getDatabase();
  await db.runAsync(
    `UPDATE pending_sales SET stage = 'FAILED', error_message = ?, updated_at = ? WHERE id = ?`,
    [errorMessage, new Date().toISOString(), id],
  );
}

/**
 * Lets the user retry a FAILED row. Resumes from POST_PENDING if the create-sale call already
 * succeeded (server_sale_id is set), otherwise restarts from DRAFT_PENDING - never re-derived
 * from the stage the row failed at, since that's exactly the information `server_sale_id`
 * already encodes more reliably.
 */
export async function retryPendingSale(id: string): Promise<void> {
  const db = await getDatabase();
  await db.runAsync(
    `UPDATE pending_sales
     SET stage = CASE WHEN server_sale_id IS NULL THEN 'DRAFT_PENDING' ELSE 'POST_PENDING' END,
         error_message = NULL, updated_at = ?
     WHERE id = ?`,
    [new Date().toISOString(), id],
  );
}
