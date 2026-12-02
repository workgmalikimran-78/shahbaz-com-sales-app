import { apiClient } from "./client";
import type { Warehouse } from "./types";

export interface CreateWarehouseRequest {
  code: string;
  name: string;
  address?: string;
  defaultWarehouse: boolean;
}

export type UpdateWarehouseRequest = Omit<CreateWarehouseRequest, "code">;

export async function listWarehouses(): Promise<Warehouse[]> {
  const response = await apiClient.get<Warehouse[]>("/api/v1/warehouses");
  return response.data;
}

export async function createWarehouse(payload: CreateWarehouseRequest): Promise<Warehouse> {
  const response = await apiClient.post<Warehouse>("/api/v1/warehouses", payload);
  return response.data;
}

export async function updateWarehouse(id: string, payload: UpdateWarehouseRequest): Promise<Warehouse> {
  const response = await apiClient.put<Warehouse>(`/api/v1/warehouses/${id}`, payload);
  return response.data;
}

export async function activateWarehouse(id: string): Promise<Warehouse> {
  const response = await apiClient.post<Warehouse>(`/api/v1/warehouses/${id}/activate`);
  return response.data;
}

export async function deactivateWarehouse(id: string): Promise<Warehouse> {
  const response = await apiClient.post<Warehouse>(`/api/v1/warehouses/${id}/deactivate`);
  return response.data;
}
