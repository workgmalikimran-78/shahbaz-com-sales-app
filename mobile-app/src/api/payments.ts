import { apiClient } from "./client";
import type { CreatePaymentRequest, Page, PaymentResponse } from "./types";

/**
 * Online-only for now (no offline queue, unlike sales) - a salesman needs connectivity to
 * collect a payment. See docs/OFFLINE_SYNC_DESIGN.md §5 for why: extending the same
 * clientTransactionId/idempotencyKey queue pattern used for sales is the natural next step,
 * not a redesign, whenever that's prioritized.
 */
export async function createPayment(request: CreatePaymentRequest): Promise<PaymentResponse> {
  const response = await apiClient.post<PaymentResponse>("/api/v1/payments", request);
  return response.data;
}

/**
 * Same "flat paginated list, filter client-side" limitation as listRecentSales - no server-side
 * filter by the receiving salesman exists on this endpoint.
 */
export async function listRecentPayments(size = 50): Promise<Page<PaymentResponse>> {
  const response = await apiClient.get<Page<PaymentResponse>>("/api/v1/payments", { params: { page: 0, size } });
  return response.data;
}
