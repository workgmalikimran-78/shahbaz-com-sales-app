import { apiClient } from "./client";
import type { Page, Payment } from "./types";

export async function listPayments(page: number, size: number): Promise<Page<Payment>> {
  const response = await apiClient.get<Page<Payment>>("/api/v1/payments", { params: { page, size } });
  return response.data;
}
