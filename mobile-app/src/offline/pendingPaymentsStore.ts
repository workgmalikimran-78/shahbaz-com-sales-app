import * as Crypto from "expo-crypto";
import { getDatabase } from "./db";
import {
  type PendingPayment,
  type PendingPaymentAllocation,
  type PendingPaymentMethod,
  type PendingPaymentRow,
  rowToPendingPayment,
} from "./types";

export async function enqueuePendingPayment(
  customerId: string,
  customerName: string,
  amount: number,
  paymentMethod: PendingPaymentMethod,
  allocations: PendingPaymentAllocation[],
): Promise<PendingPayment> {
  const db = await getDatabase();
  const id = Crypto.randomUUID();
  const now = new Date().toISOString();
  await db.runAsync(
    `INSERT INTO pending_payments
       (id, customer_id, customer_name, amount, payment_method, allocations_json, stage, created_at, updated_at)
     VALUES (?, ?, ?, ?, ?, ?, 'PENDING', ?, ?)`,
    [id, customerId, customerName, amount, paymentMethod, JSON.stringify(allocations), now, now],
  );
  return {
    id,
    customerId,
    customerName,
    amount,
    paymentMethod,
    allocations,
    stage: "PENDING",
    serverPaymentId: null,
    serverPaymentNumber: null,
    errorMessage: null,
    createdAt: now,
    updatedAt: now,
  };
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
    "SELECT * FROM pending_payments WHERE stage = 'PENDING' ORDER BY created_at ASC",
  );
  return rows.map(rowToPendingPayment);
}

export async function markPaymentSynced(id: string, serverPaymentId: string, serverPaymentNumber: string | null): Promise<void> {
  const db = await getDatabase();
  await db.runAsync(
    `UPDATE pending_payments
     SET stage = 'SYNCED', server_payment_id = ?, server_payment_number = ?, error_message = NULL, updated_at = ?
     WHERE id = ?`,
    [serverPaymentId, serverPaymentNumber, new Date().toISOString(), id],
  );
}

export async function markPaymentFailed(id: string, errorMessage: string): Promise<void> {
  const db = await getDatabase();
  await db.runAsync(
    `UPDATE pending_payments SET stage = 'FAILED', error_message = ?, updated_at = ? WHERE id = ?`,
    [errorMessage, new Date().toISOString(), id],
  );
}

/** Lets the user retry a FAILED row - resets it back to PENDING so the next sync pass retries it. */
export async function retryPendingPayment(id: string): Promise<void> {
  const db = await getDatabase();
  await db.runAsync(
    `UPDATE pending_payments SET stage = 'PENDING', error_message = NULL, updated_at = ? WHERE id = ?`,
    [new Date().toISOString(), id],
  );
}
