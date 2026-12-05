import { apiClient } from "./client";
import type { CompanySettings } from "./types";

export interface UpdateCompanySettingsRequest {
  companyName: string;
  headOfficeAddress?: string;
  factoryAddress?: string;
  taxRegistrationNo?: string;
  defaultCurrency: string;
  invoicePrefix: string;
  logoDataUri?: string;
  adminNotificationEmail?: string;
}

export async function getCompanySettings(): Promise<CompanySettings> {
  const response = await apiClient.get<CompanySettings>("/api/v1/settings");
  return response.data;
}

export async function updateCompanySettings(payload: UpdateCompanySettingsRequest): Promise<CompanySettings> {
  const response = await apiClient.put<CompanySettings>("/api/v1/settings", payload);
  return response.data;
}
