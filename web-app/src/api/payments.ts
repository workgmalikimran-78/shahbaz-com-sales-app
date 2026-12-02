import { apiClient } from "./client";
import type { Page, Payment, PaymentMethod } from "./types";

export interface PaymentSearchFilters {
  customerId?: string;
  paymentMethod?: PaymentMethod;
  status?: Payment["status"];
  from?: string;
  to?: string;
  paymentNumberPrefix?: string;
}

export async function listPayments(
  page: number,
  size: number,
  filters: PaymentSearchFilters = {},
): Promise<Page<Payment>> {
  const response = await apiClient.get<Page<Payment>>("/api/v1/payments", { params: { page, size, ...filters } });
  return response.data;
}
