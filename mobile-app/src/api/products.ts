import { apiClient } from "./client";
import type { Page, Product, ProductCategory } from "./types";

export interface ProductSearchFilters {
  search?: string;
  categoryId?: string;
  inStockOnly?: boolean;
  sort?: string;
}

export async function searchProducts(filters: ProductSearchFilters, page = 0, size = 20): Promise<Page<Product>> {
  const response = await apiClient.get<Page<Product>>("/api/v1/products", {
    params: { ...filters, page, size },
  });
  return response.data;
}

export async function getProductByBarcode(barcode: string): Promise<Product> {
  const response = await apiClient.get<Product>(`/api/v1/products/barcode/${encodeURIComponent(barcode)}`);
  return response.data;
}

/** Used to reconstruct full Product objects for the cart when loading a saved draft invoice for editing. */
export async function getProduct(id: string): Promise<Product> {
  const response = await apiClient.get<Product>(`/api/v1/products/${id}`);
  return response.data;
}

export async function listProductCategories(): Promise<ProductCategory[]> {
  const response = await apiClient.get<ProductCategory[]>("/api/v1/product-categories");
  return response.data;
}
