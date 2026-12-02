import { apiClient } from "./client";
import type { Page, Product, ProductCategory } from "./types";

export interface CreateProductRequest {
  sku: string;
  barcode?: string;
  name: string;
  description?: string;
  categoryId?: string | null;
  uom?: string;
  purchasePrice?: number;
  salePrice?: number;
  taxRatePercent?: number;
  minStockLevel?: number;
}

export type UpdateProductRequest = Omit<CreateProductRequest, "sku" | "barcode">;

export interface ProductSearchFilters {
  search?: string;
  categoryId?: string;
  inStockOnly?: boolean;
  sort?: string;
}

export async function listProducts(
  page: number,
  size: number,
  filters: ProductSearchFilters = {},
): Promise<Page<Product>> {
  const response = await apiClient.get<Page<Product>>("/api/v1/products", { params: { page, size, ...filters } });
  return response.data;
}

export async function createProduct(payload: CreateProductRequest): Promise<Product> {
  const response = await apiClient.post<Product>("/api/v1/products", payload);
  return response.data;
}

export async function updateProduct(id: string, payload: UpdateProductRequest): Promise<Product> {
  const response = await apiClient.put<Product>(`/api/v1/products/${id}`, payload);
  return response.data;
}

export async function discontinueProduct(id: string): Promise<Product> {
  const response = await apiClient.post<Product>(`/api/v1/products/${id}/discontinue`);
  return response.data;
}

export async function reactivateProduct(id: string): Promise<Product> {
  const response = await apiClient.post<Product>(`/api/v1/products/${id}/reactivate`);
  return response.data;
}

export async function listProductCategories(): Promise<ProductCategory[]> {
  const response = await apiClient.get<ProductCategory[]>("/api/v1/product-categories");
  return response.data;
}

export async function createProductCategory(name: string, parentCategoryId?: string | null): Promise<ProductCategory> {
  const response = await apiClient.post<ProductCategory>("/api/v1/product-categories", { name, parentCategoryId });
  return response.data;
}

export async function updateProductCategory(
  id: string,
  name: string,
  parentCategoryId?: string | null,
): Promise<ProductCategory> {
  const response = await apiClient.put<ProductCategory>(`/api/v1/product-categories/${id}`, {
    name,
    parentCategoryId,
  });
  return response.data;
}
