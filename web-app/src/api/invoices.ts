import { apiClient } from "./client";
import type { Invoice, InvoiceEmailResult, InvoiceWhatsAppResult, Page } from "./types";

export interface InvoiceSearchFilters {
  customerId?: string;
  status?: Invoice["status"];
  invoiceNumberPrefix?: string;
}

export async function listInvoices(
  page: number,
  size: number,
  filters: InvoiceSearchFilters = {},
): Promise<Page<Invoice>> {
  const response = await apiClient.get<Page<Invoice>>("/api/v1/invoices", { params: { page, size, ...filters } });
  return response.data;
}

/**
 * Fetched as a blob (not a plain <a href>) because the endpoint needs the Bearer token - a raw
 * link wouldn't carry auth. Callers should URL.revokeObjectURL the returned URL once done with it
 * (e.g. after the print window has loaded, or on a timer) to avoid leaking memory.
 */
export async function getInvoicePdfBlobUrl(id: string): Promise<string> {
  const response = await apiClient.get(`/api/v1/invoices/${id}/pdf`, { responseType: "blob" });
  return URL.createObjectURL(response.data as Blob);
}

export async function sendInvoiceEmail(id: string): Promise<InvoiceEmailResult> {
  const response = await apiClient.post<InvoiceEmailResult>(`/api/v1/invoices/${id}/send-email`);
  return response.data;
}

export async function sendInvoiceWhatsApp(id: string): Promise<InvoiceWhatsAppResult> {
  const response = await apiClient.post<InvoiceWhatsAppResult>(`/api/v1/invoices/${id}/send-whatsapp`);
  return response.data;
}
