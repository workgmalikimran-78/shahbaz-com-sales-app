import * as FileSystem from "expo-file-system";
import { apiClient } from "./client";
import type { InvoiceEmailResult, InvoiceResponse, InvoiceWhatsAppResult, Page } from "./types";

export async function listInvoicesForCustomer(customerId: string): Promise<Page<InvoiceResponse>> {
  const response = await apiClient.get<Page<InvoiceResponse>>("/api/v1/invoices", {
    params: { customerId, page: 0, size: 50 },
  });
  return response.data;
}

/**
 * Same "flat paginated list, filter client-side" limitation as listRecentSales - no server-side
 * filter by salesman exists on this endpoint (invoices don't even carry a salesmanId column, only
 * saleId), so HistoryScreen cross-references this against listRecentSales to find "my" invoices.
 */
export async function listRecentInvoices(size = 50): Promise<Page<InvoiceResponse>> {
  const response = await apiClient.get<Page<InvoiceResponse>>("/api/v1/invoices", { params: { page: 0, size } });
  return response.data;
}

function blobToBase64(blob: Blob): Promise<string> {
  return new Promise((resolve, reject) => {
    const reader = new FileReader();
    reader.onload = () => resolve((reader.result as string).split(",")[1]);
    reader.onerror = () => reject(reader.error);
    reader.readAsDataURL(blob);
  });
}

/**
 * Downloads the invoice PDF to a local cache file and returns its file:// URI, ready to hand to
 * expo-sharing's shareAsync - the device's own share sheet includes a "Print" option (AirPrint on
 * iOS, the system print service on Android), which is how this app does invoice printing without
 * a thermal-printer hardware transport (see docs/IMPLEMENTATION_PLAN.md Phase 7).
 */
export async function downloadInvoicePdf(id: string, invoiceNumber: string): Promise<string> {
  const response = await apiClient.get(`/api/v1/invoices/${id}/pdf`, { responseType: "blob" });
  const base64 = await blobToBase64(response.data as Blob);
  const fileUri = `${FileSystem.cacheDirectory}${invoiceNumber}.pdf`;
  await FileSystem.writeAsStringAsync(fileUri, base64, { encoding: FileSystem.EncodingType.Base64 });
  return fileUri;
}

export async function sendInvoiceEmail(id: string): Promise<InvoiceEmailResult> {
  const response = await apiClient.post<InvoiceEmailResult>(`/api/v1/invoices/${id}/send-email`);
  return response.data;
}

export async function sendInvoiceWhatsApp(id: string): Promise<InvoiceWhatsAppResult> {
  const response = await apiClient.post<InvoiceWhatsAppResult>(`/api/v1/invoices/${id}/send-whatsapp`);
  return response.data;
}
