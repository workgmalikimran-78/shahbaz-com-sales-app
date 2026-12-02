import { apiClient } from "./client";
import type { CreatePaymentRequest, Page, PaymentResponse } from "./types";

/** Called both directly (online submission) and by the offline sync engine replaying the pending_payments queue. */
export async function createPayment(request: CreatePaymentRequest): Promise<PaymentResponse> {
  const response = await apiClient.post<PaymentResponse>("/api/v1/payments", request);
  return response.data;
}

export interface PaymentSearchFilters {
  customerId?: string;
  paymentMethod?: PaymentResponse["paymentMethod"];
  status?: PaymentResponse["status"];
  receivedByUserId?: string;
  from?: string;
  to?: string;
  paymentNumberPrefix?: string;
  sort?: string;
}

export async function listPayments(
  filters: PaymentSearchFilters,
  page = 0,
  size = 50,
): Promise<Page<PaymentResponse>> {
  const response = await apiClient.get<Page<PaymentResponse>>("/api/v1/payments", {
    params: { ...filters, page, size },
  });
  return response.data;
}
