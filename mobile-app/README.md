# mobile-app

React Native/Expo salesman app — Phase 4: auth, dashboard, customer search, product catalog browsing, and a local shopping cart. Phase 6 added a fully offline-capable "Post Sale": it queues a sale to local SQLite and syncs it automatically. See [../docs/MOBILE_APP_DESIGN.md](../docs/MOBILE_APP_DESIGN.md) for the design and [../docs/OFFLINE_SYNC_DESIGN.md](../docs/OFFLINE_SYNC_DESIGN.md) for the sync protocol, [../docs/IMPLEMENTATION_PLAN.md](../docs/IMPLEMENTATION_PLAN.md) for what's deferred.

This app is the **sole owner of the salesman transactional workflow**. "Post Sale" works fully offline (see `src/offline/`) — it queues locally and syncs once connectivity returns, with a visible per-sale status (queued/created-on-server/synced/failed+retry) on the Cart screen. A **Payments** tab lets a salesman collect a payment against the selected customer's outstanding invoices (FIFO auto-allocation by due date) and is now **also offline-capable** via its own `pending_payments` queue (simpler single-stage status machine than sales, since recording a payment is one HTTP call, not a create-then-post pair) — see [../docs/OFFLINE_SYNC_DESIGN.md](../docs/OFFLINE_SYNC_DESIGN.md) §5. A **History** tab shows the salesman's own recent invoices and payments.

**Verified on a real Android emulator** (Pixel 10, API 37): logged in, built a cart, tapped Post Sale, watched it queue and sync to a real server-assigned sale number, confirmed independently via the backend API. The web preview still can't run the offline queue at all (`expo-sqlite` declares `"platforms": ["ios", "android"]` only in its own module config), and the iOS path remains unverified (no full Xcode on this machine) — see [../docs/OFFLINE_SYNC_DESIGN.md](../docs/OFFLINE_SYNC_DESIGN.md) §7 for exactly what's confirmed vs. still open (the `FAILED`/retry path, and a true airplane-mode trigger).

## Running locally

1. Start the backend (see [../backend/README.md](../backend/README.md)).
2. `npm install`
3. `npm run ios` (iOS Simulator) or `npm run android` or `npm start` (Expo Go / dev client, scan the QR code).

The API base URL defaults to `http://localhost:8080` for iOS Simulator (which shares the Mac's network) and `http://10.0.2.2:8080` for the Android emulator (see `src/api/client.ts`). Testing on a **real device** needs the host machine's LAN IP — override `expo.extra.apiBaseUrl` in `app.json` (or set it via an EAS/env-specific config) to that address.

Seeded dev accounts (see [../backend/README.md](../backend/README.md)): `demo.salesman` / `ChangeMe123!` (a SALESMAN account — this app's intended user).

## Type-checking

```bash
npm run typecheck
```

## Stack

Expo SDK 51, React Native 0.74, TypeScript, React Navigation (bottom tabs), TanStack Query, Axios, `expo-secure-store` for token persistence, `expo-sqlite` for the offline sales/payments queues, `expo-network` for connectivity polling, `expo-crypto` for client-side UUID generation. `expo-notifications` remains declared but unused until Phase 8.
