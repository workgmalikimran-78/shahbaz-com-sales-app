import { apiClient } from "./client";
import type { CreateSaleRequest, Page, SaleResponse, SalesSummary } from "./types";

/**
 * These calls are what the offline sync engine (src/offline/syncEngine.ts) replays once
 * connectivity returns - createSale is idempotent on idempotencyKey, so a retried call after a
 * dropped response is always safe to resend. updateSale replaces a still-DRAFT sale's lines
 * wholesale (used while editing a saved draft). postSale is a no-op from the client's point of
 * view (it just advances a DRAFT it already created) but is similarly safe to retry since the
 * server rejects posting/editing anything that isn't DRAFT.
 */
export async function createSale(request: CreateSaleRequest): Promise<SaleResponse> {
  const response = await apiClient.post<SaleResponse>("/api/v1/sales", request);
  return response.data;
}

export async function updateSale(saleId: string, request: CreateSaleRequest): Promise<SaleResponse> {
  const response = await apiClient.put<SaleResponse>(`/api/v1/sales/${saleId}`, request);
  return response.data;
}

export async function postSale(saleId: string): Promise<SaleResponse> {
  const response = await apiClient.post<SaleResponse>(`/api/v1/sales/${saleId}/post`);
  return response.data;
}

export async function deleteSale(saleId: string): Promise<void> {
  await apiClient.delete(`/api/v1/sales/${saleId}`);
}

export interface SaleSearchFilters {
  salesmanId?: string;
  status?: SaleResponse["status"];
  from?: string;
  to?: string;
  saleNumberPrefix?: string;
  sort?: string;
}

export async function listSales(filters: SaleSearchFilters, page = 0, size = 50): Promise<Page<SaleResponse>> {
  const response = await apiClient.get<Page<SaleResponse>>("/api/v1/sales", { params: { ...filters, page, size } });
  return response.data;
}

/** Server-computed count/total of POSTED sales - never paginated/row-limited, unlike listSales. */
export async function getSalesSummary(salesmanId?: string, from?: string, to?: string): Promise<SalesSummary> {
  const response = await apiClient.get<SalesSummary>("/api/v1/sales/summary", { params: { salesmanId, from, to } });
  return response.data;
}
