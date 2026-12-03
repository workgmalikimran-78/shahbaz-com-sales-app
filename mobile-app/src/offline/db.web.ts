import type { SQLiteDatabase } from "expo-sqlite";

/**
 * expo-sqlite has no usable web backend for this app's purposes (its wasm/web implementation
 * needs Metro cross-origin-isolation config this project doesn't otherwise need just for the
 * `expo start --web` dev preview - see docs/OFFLINE_SYNC_DESIGN.md). Newer expo-sqlite versions
 * throw this failure at import time rather than call time, which would otherwise crash the whole
 * web preview before any of our own try/catch runs. Metro/Expo picks this file over db.native.ts
 * automatically when bundling for web, so the real iOS/Android app is entirely unaffected - this
 * only changes what happens in the web preview, restoring the original "no queue available here"
 * fallback that pendingSalesStore/pendingPaymentsStore/SyncContext already handle.
 */
export function getDatabase(): Promise<SQLiteDatabase> {
  return Promise.reject(new Error("SQLite is not available in the web preview"));
}
