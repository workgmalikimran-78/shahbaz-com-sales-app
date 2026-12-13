import { apiClient } from "./client";
import type { Page, Payment, PaymentEmailResult, PaymentMethod, PaymentWhatsAppResult } from "./types";

export interface PaymentSearchFilters {
  customerId?: string;
  paymentMethod?: PaymentMethod;
  status?: Payment["status"];
  from?: string;
  to?: string;
  paymentNumberPrefix?: string;
}

export async function listPayments(
  page: number,
  size: number,
  filters: PaymentSearchFilters = {},
): Promise<Page<Payment>> {
  const response = await apiClient.get<Page<Payment>>("/api/v1/payments", { params: { page, size, ...filters } });
  return response.data;
}

/**
 * Fetched as a blob (not a plain <a href>) because the endpoint needs the Bearer token - a raw
 * link wouldn't carry auth. Callers should URL.revokeObjectURL the returned URL once done with it,
 * same as getInvoicePdfBlobUrl.
 */
export async function getPaymentPdfBlobUrl(id: string): Promise<string> {
  const response = await apiClient.get(`/api/v1/payments/${id}/pdf`, { responseType: "blob" });
  return URL.createObjectURL(response.data as Blob);
}

export async function sendPaymentEmail(id: string): Promise<PaymentEmailResult> {
  const response = await apiClient.post<PaymentEmailResult>(`/api/v1/payments/${id}/send-email`);
  return response.data;
}

export async function sendPaymentWhatsApp(id: string): Promise<PaymentWhatsAppResult> {
  const response = await apiClient.post<PaymentWhatsAppResult>(`/api/v1/payments/${id}/send-whatsapp`);
  return response.data;
}
