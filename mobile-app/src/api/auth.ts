import { apiClient } from "./client";
import type { LoginResponse } from "./types";

export async function login(username: string, password: string): Promise<LoginResponse> {
  const response = await apiClient.post<LoginResponse>("/api/v1/auth/login", { username, password });
  return response.data;
}

export async function logout(refreshToken: string): Promise<void> {
  await apiClient.post("/api/v1/auth/logout", { refreshToken });
}
