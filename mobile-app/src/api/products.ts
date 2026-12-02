import { apiClient } from "./client";
import type { Page, Product } from "./types";

export async function searchProducts(search: string, page = 0, size = 20): Promise<Page<Product>> {
  const response = await apiClient.get<Page<Product>>("/api/v1/products", { params: { search, page, size } });
  return response.data;
}

export async function getProductByBarcode(barcode: string): Promise<Product> {
  const response = await apiClient.get<Product>(`/api/v1/products/barcode/${encodeURIComponent(barcode)}`);
  return response.data;
}
