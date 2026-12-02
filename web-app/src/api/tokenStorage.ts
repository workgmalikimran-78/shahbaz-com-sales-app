// Phase 1's backend returns both tokens in the login response body specifically so Phase 3
// can choose its own storage strategy (see docs/WEB_APP_DESIGN.md). This app's choice:
// localStorage, for simplicity - acceptable for an internal admin tool, revisit if this ever
// needs to defend against XSS-based token theft more strictly (httpOnly cookie + CSRF token).
const ACCESS_TOKEN_KEY = "sales_app_access_token";
const REFRESH_TOKEN_KEY = "sales_app_refresh_token";

export const tokenStorage = {
  getAccessToken: (): string | null => localStorage.getItem(ACCESS_TOKEN_KEY),
  getRefreshToken: (): string | null => localStorage.getItem(REFRESH_TOKEN_KEY),
  setTokens: (accessToken: string, refreshToken: string): void => {
    localStorage.setItem(ACCESS_TOKEN_KEY, accessToken);
    localStorage.setItem(REFRESH_TOKEN_KEY, refreshToken);
  },
  clear: (): void => {
    localStorage.removeItem(ACCESS_TOKEN_KEY);
    localStorage.removeItem(REFRESH_TOKEN_KEY);
  },
};
