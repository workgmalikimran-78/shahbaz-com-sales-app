import { apiClient } from "./client";
import type { Role } from "./types";

export async function listRoles(): Promise<Role[]> {
  const response = await apiClient.get<Role[]>("/api/v1/roles");
  return response.data;
}
