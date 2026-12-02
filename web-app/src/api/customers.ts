import { apiClient } from "./client";
import type { Customer, Page } from "./types";

export interface CreateCustomerRequest {
  name: string;
  contactPerson?: string;
  mobile?: string;
  whatsappNumber?: string;
  email?: string;
  taxRegistrationNo?: string;
  openingBalance?: number;
  creditLimit?: number;
  paymentTermsDays?: number;
  assignedSalesmanId?: string | null;
}

export type UpdateCustomerRequest = Omit<CreateCustomerRequest, "openingBalance">;

export async function listCustomers(
  page: number,
  size: number,
  search?: string,
  hasOutstandingBalance?: boolean,
): Promise<Page<Customer>> {
  const response = await apiClient.get<Page<Customer>>("/api/v1/customers", {
    params: { page, size, search, hasOutstandingBalance },
  });
  return response.data;
}

export async function createCustomer(payload: CreateCustomerRequest): Promise<Customer> {
  const response = await apiClient.post<Customer>("/api/v1/customers", payload);
  return response.data;
}

export async function updateCustomer(id: string, payload: UpdateCustomerRequest): Promise<Customer> {
  const response = await apiClient.put<Customer>(`/api/v1/customers/${id}`, payload);
  return response.data;
}

export async function activateCustomer(id: string): Promise<Customer> {
  const response = await apiClient.post<Customer>(`/api/v1/customers/${id}/activate`);
  return response.data;
}

export async function deactivateCustomer(id: string): Promise<Customer> {
  const response = await apiClient.post<Customer>(`/api/v1/customers/${id}/deactivate`);
  return response.data;
}
