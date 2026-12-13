import { apiClient } from "./client";
import type { Customer, Page } from "./types";

/**
 * Module 3 "Customer Management" (mobile): salesmen view/search THEIR assigned customers and
 * can register new ones in the field - full CRUD/edit stays admin-side on web (see
 * docs/MOBILE_APP_DESIGN.md). Phase 4 wires up search/browse only; registering a new
 * customer from the field is left for a later pass once the offline queue (Phase 6) exists,
 * since customer creation should work offline too, same as sales entry.
 */
export interface CustomerSearchFilters {
  search?: string;
  hasOutstandingBalance?: boolean;
}

export async function searchCustomers(
  filters: CustomerSearchFilters,
  page = 0,
  size = 20,
): Promise<Page<Customer>> {
  const response = await apiClient.get<Page<Customer>>("/api/v1/customers", {
    params: { ...filters, page, size },
  });
  return response.data;
}

/** Used to reconstruct the full Customer when loading a saved draft invoice for editing. */
export async function getCustomer(id: string): Promise<Customer> {
  const response = await apiClient.get<Customer>(`/api/v1/customers/${id}`);
  return response.data;
}
