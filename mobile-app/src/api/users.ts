import { apiClient } from "./client";
import type { UserSummary } from "./types";

export async function getMyProfile(): Promise<UserSummary> {
  const response = await apiClient.get<UserSummary>("/api/v1/users/me");
  return response.data;
}
