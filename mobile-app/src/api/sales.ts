import { apiClient } from "./client";
import type { CreateSaleRequest, Page, SaleResponse } from "./types";

/**
 * These two calls are what the offline sync engine (src/offline/syncEngine.ts) replays once
 * connectivity returns - createSale is idempotent on idempotencyKey, so a retried call after a
 * dropped response is always safe to resend. postSale is a no-op from the client's point of
 * view (it just advances a DRAFT it already created) but is similarly safe to retry since the
 * server rejects posting anything that isn't DRAFT.
 */
export async function createSale(request: CreateSaleRequest): Promise<SaleResponse> {
  const response = await apiClient.post<SaleResponse>("/api/v1/sales", request);
  return response.data;
}

export async function postSale(saleId: string): Promise<SaleResponse> {
  const response = await apiClient.post<SaleResponse>(`/api/v1/sales/${saleId}/post`);
  return response.data;
}

/**
 * No server-side filter by salesman/date exists on this endpoint (it's a flat paginated list),
 * so the Dashboard's "today's sales" summary filters the first page client-side. That's a real
 * limitation for a salesman with more than `size` sales already today, not a fabricated number -
 * acceptable for now, revisit if a dedicated summary endpoint is ever added.
 */
export async function listRecentSales(size = 50): Promise<Page<SaleResponse>> {
  const response = await apiClient.get<Page<SaleResponse>>("/api/v1/sales", { params: { page: 0, size } });
  return response.data;
}
