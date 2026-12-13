// See invoices.ts's downloadInvoicePdf comment - /legacy keeps the function-style FileSystem API
// working as of expo-file-system v19 (SDK 54).
import * as FileSystem from "expo-file-system/legacy";
import { apiClient } from "./client";
import type { CreatePaymentRequest, Page, PaymentEmailResult, PaymentResponse, PaymentWhatsAppResult } from "./types";

function blobToBase64(blob: Blob): Promise<string> {
  return new Promise((resolve, reject) => {
    const reader = new FileReader();
    reader.onload = () => resolve((reader.result as string).split(",")[1]);
    reader.onerror = () => reject(reader.error);
    reader.readAsDataURL(blob);
  });
}

/**
 * These three calls are what the offline sync engine (src/offline/syncEngine.ts) replays once
 * connectivity returns, mirroring sales.ts's createSale/postSale - createPayment creates a DRAFT
 * (idempotent on idempotencyKey), updatePayment replaces a still-DRAFT payment's lines wholesale,
 * and postPayment is what actually settles the invoice/ledger (safe to retry since the server
 * rejects posting anything that isn't DRAFT).
 */
export async function createPayment(request: CreatePaymentRequest): Promise<PaymentResponse> {
  const response = await apiClient.post<PaymentResponse>("/api/v1/payments", request);
  return response.data;
}

export async function updatePayment(id: string, request: CreatePaymentRequest): Promise<PaymentResponse> {
  const response = await apiClient.put<PaymentResponse>(`/api/v1/payments/${id}`, request);
  return response.data;
}

export async function postPayment(id: string): Promise<PaymentResponse> {
  const response = await apiClient.post<PaymentResponse>(`/api/v1/payments/${id}/post`);
  return response.data;
}

export async function deletePayment(id: string): Promise<void> {
  await apiClient.delete(`/api/v1/payments/${id}`);
}

/**
 * Downloads the payment receipt PDF to a local cache file and returns its file:// URI, ready to
 * hand to expo-sharing's shareAsync - same "share sheet as printing" approach as
 * invoices.ts's downloadInvoicePdf.
 */
export async function downloadPaymentPdf(id: string, paymentNumber: string): Promise<string> {
  const response = await apiClient.get(`/api/v1/payments/${id}/pdf`, { responseType: "blob" });
  const base64 = await blobToBase64(response.data as Blob);
  const fileUri = `${FileSystem.cacheDirectory}${paymentNumber}.pdf`;
  await FileSystem.writeAsStringAsync(fileUri, base64, { encoding: FileSystem.EncodingType.Base64 });
  return fileUri;
}

export async function sendPaymentEmail(id: string): Promise<PaymentEmailResult> {
  const response = await apiClient.post<PaymentEmailResult>(`/api/v1/payments/${id}/send-email`);
  return response.data;
}

export async function sendPaymentWhatsApp(id: string): Promise<PaymentWhatsAppResult> {
  const response = await apiClient.post<PaymentWhatsAppResult>(`/api/v1/payments/${id}/send-whatsapp`);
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
