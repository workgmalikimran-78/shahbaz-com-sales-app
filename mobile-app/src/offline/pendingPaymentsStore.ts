import * as Crypto from "expo-crypto";
import { getDatabase } from "./db";
import {
  type PendingPayment,
  type PendingPaymentAllocation,
  type PendingPaymentMethod,
  type PendingPaymentRow,
  rowToPendingPayment,
} from "./types";

export async function createPendingPayment(
  customerId: string,
  customerName: string,
  amount: number,
  paymentMethod: PendingPaymentMethod,
  allocations: PendingPaymentAllocation[],
  notes: string | null = null,
  discountAmount: number | null = null,
  relatedPaymentId: string | null = null,
  paymentDate: string | null = null,
): Promise<PendingPayment> {
  const db = await getDatabase();
  const id = Crypto.randomUUID();
  const now = new Date().toISOString();
  await db.runAsync(
    `INSERT INTO pending_payments
       (id, customer_id, customer_name, amount, payment_method, allocations_json, stage, intended_stage, notes, discount_amount, related_payment_id, payment_date, created_at, updated_at)
     VALUES (?, ?, ?, ?, ?, ?, 'DRAFT_PENDING', 'DRAFT_SYNCED', ?, ?, ?, ?, ?, ?)`,
    [
      id,
      customerId,
      customerName,
      amount,
      paymentMethod,
      JSON.stringify(allocations),
      notes,
      discountAmount,
      relatedPaymentId,
      paymentDate,
      now,
      now,
    ],
  );
  return {
    id,
    customerId,
    customerName,
    amount,
    paymentMethod,
    allocations,
    stage: "DRAFT_PENDING",
    intendedStage: "DRAFT_SYNCED",
    serverPaymentId: null,
    serverPaymentNumber: null,
    errorMessage: null,
    notes,
    discountAmount,
    relatedPaymentId,
    paymentDate,
    createdAt: now,
    updatedAt: now,
  };
}

/**
 * Overwrites a draft's fields for editing. If it hasn't reached the server yet, this just
 * rewrites what DRAFT_PENDING will send; if it has (server_payment_id is set), it queues an
 * UPDATE_PENDING so the next sync pass calls PUT /api/v1/payments/{id} on the existing draft.
 * Never touches a row that's already SYNCED (posted) - callers must not offer editing there.
 */
export async function updatePendingPayment(
  id: string,
  amount: number,
  paymentMethod: PendingPaymentMethod,
  allocations: PendingPaymentAllocation[],
  notes: string | null,
  discountAmount: number | null,
  relatedPaymentId: string | null,
  paymentDate: string | null,
): Promise<void> {
  const db = await getDatabase();
  await db.runAsync(
    `UPDATE pending_payments
     SET amount = ?, payment_method = ?, allocations_json = ?, notes = ?, discount_amount = ?,
         related_payment_id = ?, payment_date = ?, error_message = NULL, updated_at = ?,
         stage = CASE WHEN server_payment_id IS NULL THEN 'DRAFT_PENDING' ELSE 'UPDATE_PENDING' END
     WHERE id = ?`,
    [
      amount,
      paymentMethod,
      JSON.stringify(allocations),
      notes,
      discountAmount,
      relatedPaymentId,
      paymentDate,
      new Date().toISOString(),
      id,
    ],
  );
}

/** Marks a draft (whatever its current stage) as wanting to be posted - the next sync pass creates/updates it first if needed, then posts it. */
export async function markPaymentPosting(id: string): Promise<void> {
  const db = await getDatabase();
  await db.runAsync(
    `UPDATE pending_payments SET stage = 'POST_PENDING', intended_stage = 'SYNCED', error_message = NULL, updated_at = ? WHERE id = ?`,
    [new Date().toISOString(), id],
  );
}

export async function listPendingPayments(): Promise<PendingPayment[]> {
  const db = await getDatabase();
  const rows = await db.getAllAsync<PendingPaymentRow>(
    "SELECT * FROM pending_payments ORDER BY created_at DESC",
  );
  return rows.map(rowToPendingPayment);
}

export async function listPaymentsNeedingSync(): Promise<PendingPayment[]> {
  const db = await getDatabase();
  const rows = await db.getAllAsync<PendingPaymentRow>(
    "SELECT * FROM pending_payments WHERE stage IN ('DRAFT_PENDING', 'UPDATE_PENDING', 'POST_PENDING') ORDER BY created_at ASC",
  );
  return rows.map(rowToPendingPayment);
}

/** The draft now exists on the server (freshly created, or just edited) - rests here unless intendedStage says it should keep going to POST_PENDING. */
export async function markPaymentDraftSynced(
  id: string,
  serverPaymentId: string,
  serverPaymentNumber: string | null,
): Promise<void> {
  const db = await getDatabase();
  await db.runAsync(
    `UPDATE pending_payments
     SET stage = 'DRAFT_SYNCED', server_payment_id = ?, server_payment_number = ?, error_message = NULL, updated_at = ?
     WHERE id = ?`,
    [serverPaymentId, serverPaymentNumber, new Date().toISOString(), id],
  );
}

export async function markPaymentPosted(id: string, serverPaymentNumber: string | null): Promise<void> {
  const db = await getDatabase();
  await db.runAsync(
    `UPDATE pending_payments
     SET stage = 'SYNCED', server_payment_number = ?, error_message = NULL, updated_at = ?
     WHERE id = ?`,
    [serverPaymentNumber, new Date().toISOString(), id],
  );
}

export async function markPaymentFailed(id: string, errorMessage: string): Promise<void> {
  const db = await getDatabase();
  await db.runAsync(
    `UPDATE pending_payments SET stage = 'FAILED', error_message = ?, updated_at = ? WHERE id = ?`,
    [errorMessage, new Date().toISOString(), id],
  );
}

/**
 * Lets the user retry a FAILED row - resumes toward whatever it was actually trying to reach
 * (intended_stage), not always toward posting, since a draft-only save can fail too.
 */
export async function retryPendingPayment(id: string): Promise<void> {
  const db = await getDatabase();
  await db.runAsync(
    `UPDATE pending_payments
     SET stage = CASE
           WHEN intended_stage = 'SYNCED' THEN 'POST_PENDING'
           WHEN server_payment_id IS NULL THEN 'DRAFT_PENDING'
           ELSE 'UPDATE_PENDING'
         END,
         error_message = NULL, updated_at = ?
     WHERE id = ?`,
    [new Date().toISOString(), id],
  );
}

/** Discards a draft locally. Callers should best-effort DELETE it server-side first if it has already synced (see SyncContext.discardDraftPayment). */
export async function discardPendingPayment(id: string): Promise<void> {
  const db = await getDatabase();
  await db.runAsync("DELETE FROM pending_payments WHERE id = ?", [id]);
}
