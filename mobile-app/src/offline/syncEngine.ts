import axios from "axios";
import { createSale, postSale, updateSale } from "../api/sales";
import { createPayment, postPayment, updatePayment } from "../api/payments";
import { isOnline } from "./network";
import {
  listSalesNeedingSync,
  markSaleDraftSynced,
  markSaleFailed,
  markSalePosted,
} from "./pendingSalesStore";
import {
  listPaymentsNeedingSync,
  markPaymentDraftSynced,
  markPaymentFailed,
  markPaymentPosted,
} from "./pendingPaymentsStore";
import type { CreatePaymentAllocationRequest, CreatePaymentRequest, CreateSaleRequest } from "../api/types";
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

function toCreateSaleRequest(sale: PendingSale): CreateSaleRequest {
  return {
    customerId: sale.customerId,
    items: sale.items.map((item) => ({ productId: item.productId, quantity: item.quantity })),
    idempotencyKey: sale.id,
    clientTransactionId: sale.id,
    originalCreatedAt: sale.invoiceDate ?? sale.createdAt,
    vehicleNo: sale.vehicleNo,
    referenceNo: sale.referenceNo,
    cartageAmount: sale.cartageAmount,
    comments: sale.comments,
  };
}

/**
 * Resumable the same way syncOnePayment is, but a sale can now rest at DRAFT_SYNCED indefinitely
 * (saved, editable, not yet posted) instead of always auto-chaining through to posted - see
 * offline/types.ts's PendingSaleStage doc comment.
 */
async function syncOne(sale: PendingSale): Promise<void> {
  const needsDraftStep =
    sale.stage === "DRAFT_PENDING" ||
    sale.stage === "UPDATE_PENDING" ||
    (sale.stage === "POST_PENDING" && !sale.serverSaleId);

  if (needsDraftStep) {
    try {
      const request = toCreateSaleRequest(sale);
      const result = sale.serverSaleId ? await updateSale(sale.serverSaleId, request) : await createSale(request);
      await markSaleDraftSynced(sale.id, result.id, result.saleNumber);
      sale = {
        ...sale,
        stage: sale.intendedStage === "SYNCED" ? "POST_PENDING" : "DRAFT_SYNCED",
        serverSaleId: result.id,
        serverSaleNumber: result.saleNumber,
      };
    } catch (error) {
      if (isTerminalFailure(error)) {
        await markSaleFailed(sale.id, terminalErrorMessage(error));
      }
      return;
    }
  }

  if (sale.stage === "POST_PENDING" && sale.serverSaleId) {
    try {
      const posted = await postSale(sale.serverSaleId);
      await markSalePosted(sale.id, posted.saleNumber);
    } catch (error) {
      if (isTerminalFailure(error)) {
        await markSaleFailed(sale.id, terminalErrorMessage(error));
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

function toCreatePaymentRequest(payment: PendingPayment): CreatePaymentRequest {
  const allocations: CreatePaymentAllocationRequest[] = payment.allocations.map((a) => ({
    invoiceId: a.invoiceId,
    amount: a.amount,
    instrumentType: a.instrumentType,
    chequeNumber: a.chequeNumber,
    bankName: a.bankName,
    clearingDate: a.clearingDate,
  }));
  return {
    customerId: payment.customerId,
    amount: payment.amount,
    paymentMethod: payment.paymentMethod,
    idempotencyKey: payment.id,
    notes: payment.notes,
    discountAmount: payment.discountAmount,
    relatedPaymentId: payment.relatedPaymentId,
    receivedAt: payment.paymentDate ?? payment.createdAt,
    allocations,
  };
}

/**
 * Resumable the same way syncOne(sale) is, but a payment can rest at DRAFT_SYNCED indefinitely
 * (the user may save a collection slip and come back to edit it before ever posting) instead of
 * always auto-chaining through to posted - see offline/types.ts's PendingPaymentStage doc comment.
 */
async function syncOnePayment(payment: PendingPayment): Promise<void> {
  const needsDraftStep =
    payment.stage === "DRAFT_PENDING" ||
    payment.stage === "UPDATE_PENDING" ||
    (payment.stage === "POST_PENDING" && !payment.serverPaymentId);

  if (needsDraftStep) {
    try {
      const request = toCreatePaymentRequest(payment);
      const result = payment.serverPaymentId
          ? await updatePayment(payment.serverPaymentId, request)
          : await createPayment(request);
      await markPaymentDraftSynced(payment.id, result.id, result.paymentNumber);
      payment = {
        ...payment,
        stage: payment.intendedStage === "SYNCED" ? "POST_PENDING" : "DRAFT_SYNCED",
        serverPaymentId: result.id,
        serverPaymentNumber: result.paymentNumber,
      };
    } catch (error) {
      if (isTerminalFailure(error)) {
        await markPaymentFailed(payment.id, terminalErrorMessage(error));
      }
      return;
    }
  }

  if (payment.stage === "POST_PENDING" && payment.serverPaymentId) {
    try {
      const posted = await postPayment(payment.serverPaymentId);
      await markPaymentPosted(payment.id, posted.paymentNumber);
    } catch (error) {
      if (isTerminalFailure(error)) {
        await markPaymentFailed(payment.id, terminalErrorMessage(error));
      }
    }
  }
}

/** Same one-row-at-a-time, skip-already-settled-rows shape as syncPendingSales. */
export async function syncPendingPayments(): Promise<void> {
  if (!(await isOnline())) {
    return;
  }
  const pending = await listPaymentsNeedingSync();
  for (const payment of pending) {
    await syncOnePayment(payment);
  }
}
