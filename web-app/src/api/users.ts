import { apiClient } from "./client";
import type { Page, UserProfile, UserSummary } from "./types";

export interface CreateUserRequest {
  username: string;
  email: string;
  phone?: string | null;
  fullName: string;
  password: string;
  roleCodes: string[];
}

export async function getMyProfile(): Promise<UserProfile> {
  const response = await apiClient.get<UserProfile>("/api/v1/users/me");
  return response.data;
}

export async function listUsers(page: number, size: number): Promise<Page<UserSummary>> {
  const response = await apiClient.get<Page<UserSummary>>("/api/v1/users", { params: { page, size } });
  return response.data;
}

export async function createUser(request: CreateUserRequest): Promise<UserSummary> {
  const response = await apiClient.post<UserSummary>("/api/v1/users", request);
  return response.data;
}

export async function activateUser(id: string): Promise<UserSummary> {
  const response = await apiClient.post<UserSummary>(`/api/v1/users/${id}/activate`);
  return response.data;
}

export async function deactivateUser(id: string): Promise<UserSummary> {
  const response = await apiClient.post<UserSummary>(`/api/v1/users/${id}/deactivate`);
  return response.data;
}
