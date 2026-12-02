import axios from "axios";
import { createSale, postSale } from "../api/sales";
import { createPayment } from "../api/payments";
import { isOnline } from "./network";
import { listSalesNeedingSync, markAwaitingPost, markFailed, markSynced } from "./pendingSalesStore";
import {
  listPaymentsNeedingSync,
  markPaymentFailed,
  markPaymentSynced,
} from "./pendingPaymentsStore";
import type { PendingPayment, PendingSale } from "./types";

/**
 * A 4xx/5xx response means the server looked at the request and rejected it (e.g. insufficient
 * stock, unknown customer) - retrying the same payload will fail the same way, so the row is
 * terminal until a human intervenes (retryPendingSale). No response at all (timeout, offline,
 * DNS failure) means the request never really happened from the server's point of view - the
 * row stays in its current stage and the next sync pass tries again untouched.
 */
function isTerminalFailure(error: unknown): boolean {
  return axios.isAxiosError(error) && error.response !== undefined;
}

function terminalErrorMessage(error: unknown): string {
  if (axios.isAxiosError(error) && error.response?.data) {
    const data = error.response.data as { message?: string };
    if (data.message) {
      return data.message;
    }
  }
  return error instanceof Error ? error.message : "Sync failed for an unknown reason.";
}

async function syncOne(sale: PendingSale): Promise<void> {
  if (sale.stage === "DRAFT_PENDING") {
    try {
      const created = await createSale({
        customerId: sale.customerId,
        items: sale.items.map((item) => ({ productId: item.productId, quantity: item.quantity })),
        idempotencyKey: sale.id,
        clientTransactionId: sale.id,
        originalCreatedAt: sale.createdAt,
        vehicleNo: sale.vehicleNo,
        referenceNo: sale.referenceNo,
        cartageAmount: sale.cartageAmount,
      });
      await markAwaitingPost(sale.id, created.id, created.saleNumber);
      sale = { ...sale, stage: "POST_PENDING", serverSaleId: created.id };
    } catch (error) {
      if (isTerminalFailure(error)) {
        await markFailed(sale.id, terminalErrorMessage(error));
      }
      return;
    }
  }

  if (sale.stage === "POST_PENDING" && sale.serverSaleId) {
    try {
      const posted = await postSale(sale.serverSaleId);
      await markSynced(sale.id, posted.saleNumber);
    } catch (error) {
      if (isTerminalFailure(error)) {
        await markFailed(sale.id, terminalErrorMessage(error));
      }
    }
  }
}

/**
 * Processes the offline queue one row at a time (not in parallel) so a flaky connection fails
 * predictably per-sale rather than firing a burst of concurrent requests that may all time out
 * together. Safe to call opportunistically (app start, foreground, a connectivity poll, or a
 * manual "Sync Now") - rows already SYNCED/FAILED are skipped by the query itself.
 */
export async function syncPendingSales(): Promise<void> {
  if (!(await isOnline())) {
    return;
  }
  const pending = await listSalesNeedingSync();
  for (const sale of pending) {
    await syncOne(sale);
  }
}

async function syncOnePayment(payment: PendingPayment): Promise<void> {
  try {
    const created = await createPayment({
      customerId: payment.customerId,
      amount: payment.amount,
      paymentMethod: payment.paymentMethod,
      idempotencyKey: payment.id,
      allocations: payment.allocations.map((a) => ({ invoiceId: a.invoiceId, amount: a.amount })),
    });
    await markPaymentSynced(payment.id, created.id, created.paymentNumber);
  } catch (error) {
    if (isTerminalFailure(error)) {
      await markPaymentFailed(payment.id, terminalErrorMessage(error));
    }
  }
}

/**
 * Same one-row-at-a-time, SYNCED/FAILED-rows-skipped shape as syncPendingSales, but simpler -
 * recording a payment is a single POST (no create-then-post two-step), so there's no
 * intermediate stage to resume from.
 */
export async function syncPendingPayments(): Promise<void> {
  if (!(await isOnline())) {
    return;
  }
  const pending = await listPaymentsNeedingSync();
  for (const payment of pending) {
    await syncOnePayment(payment);
  }
}
