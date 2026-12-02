import * as SecureStore from "expo-secure-store";
import { Platform } from "react-native";

// expo-secure-store wraps iOS Keychain / Android Keystore - the right place for auth tokens
// on a device that may be handed between salesmen or left unlocked, unlike the web-app's
// localStorage choice (see docs/MOBILE_APP_DESIGN.md). expo-secure-store has no web
// implementation at all (it throws "not a function"), so this app also runs with
// `expo start --web` as a quick dev-preview convenience, not a shipped target platform -
// a localStorage fallback there is just about not crashing that preview, nothing more.
const ACCESS_TOKEN_KEY = "sales_app_access_token";
const REFRESH_TOKEN_KEY = "sales_app_refresh_token";

const webStorage = {
  getItemAsync: async (key: string) => localStorage.getItem(key),
  setItemAsync: async (key: string, value: string) => localStorage.setItem(key, value),
  deleteItemAsync: async (key: string) => localStorage.removeItem(key),
};

const storage = Platform.OS === "web" ? webStorage : SecureStore;

export const tokenStorage = {
  getAccessToken: (): Promise<string | null> => storage.getItemAsync(ACCESS_TOKEN_KEY),
  getRefreshToken: (): Promise<string | null> => storage.getItemAsync(REFRESH_TOKEN_KEY),
  setTokens: async (accessToken: string, refreshToken: string): Promise<void> => {
    await storage.setItemAsync(ACCESS_TOKEN_KEY, accessToken);
    await storage.setItemAsync(REFRESH_TOKEN_KEY, refreshToken);
  },
  clear: async (): Promise<void> => {
    await storage.deleteItemAsync(ACCESS_TOKEN_KEY);
    await storage.deleteItemAsync(REFRESH_TOKEN_KEY);
  },
};
