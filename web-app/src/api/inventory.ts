import { apiClient } from "./client";
import type { Inventory, Page } from "./types";

export interface StockAdjustmentRequest {
  productId: string;
  warehouseId: string;
  delta: number;
  notes?: string;
  allowNegative: boolean;
}

export async function listInventory(page: number, size: number): Promise<Page<Inventory>> {
  const response = await apiClient.get<Page<Inventory>>("/api/v1/inventory", { params: { page, size } });
  return response.data;
}

export async function adjustStock(payload: StockAdjustmentRequest): Promise<Inventory> {
  const response = await apiClient.post<Inventory>("/api/v1/inventory/adjustments", payload);
  return response.data;
}
