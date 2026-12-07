import * as SecureStore from "expo-secure-store";
import { Platform } from "react-native";

// Same cross-platform split as src/api/tokenStorage.ts: expo-secure-store has no web
// implementation at all, so the web dev-preview falls back to localStorage. Real devices
// (the actual shipped target) always go through SecureStore.
const THEME_PREFERENCE_KEY = "sales_app_theme_preference";

const webStorage = {
  getItemAsync: async (key: string) => localStorage.getItem(key),
  setItemAsync: async (key: string, value: string) => localStorage.setItem(key, value),
};

const storage = Platform.OS === "web" ? webStorage : SecureStore;

export const themeStorage = {
  getPreference: (): Promise<string | null> => storage.getItemAsync(THEME_PREFERENCE_KEY),
  setPreference: (value: string): Promise<void> => storage.setItemAsync(THEME_PREFERENCE_KEY, value),
};
