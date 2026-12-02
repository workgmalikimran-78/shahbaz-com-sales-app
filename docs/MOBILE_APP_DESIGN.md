# Mobile App Design

**Status**: Phase 4 implemented auth, dashboard, customer search, product catalog, and a fully-functional local cart against real Phase 1/2 APIs. Phase 6 added the offline sales queue — "Post Sale" now creates a local `pending_sales` row and syncs it automatically (§4). Barcode scanning, offline **payment** collection, and real device/native-Keychain verification (this dev machine lacks a full Xcode install) remain outstanding — see [OFFLINE_SYNC_DESIGN.md](OFFLINE_SYNC_DESIGN.md) §5, §7.

## 1. Platform Role (binding principle, not just a suggestion)

The mobile app is the **sole owner of the salesman transactional workflow**: customer/product lookup, barcode scanning, cart, sales entry, invoice generation, and payment collection. All of it must work **fully offline**, with automatic background synchronization to the backend when connectivity returns. The web app is explicitly **not** a second place to enter a sale or collect a payment — see [WEB_APP_DESIGN.md](WEB_APP_DESIGN.md) and [ARCHITECTURE.md](ARCHITECTURE.md) §2.

## 2. Module Boundaries (18 modules, per the original spec)

| # | Module | One-line responsibility |
|---|---|---|
| 1 | Salesman Authentication | Login, token storage, session |
| 2 | Salesman Dashboard | Today's sales, quick actions |
| 3 | Customer Management | View/search assigned customers (full CRUD stays admin-side on web) |
| 4 | Product Catalog | Browse/search products, cached for offline |
| 5 | Barcode Scanner | Scan to add a product to the cart |
| 6 | Shopping Cart | Build a sale before posting |
| 7 | Sales Entry | Quantities, discounts, tax calculation (backend-validated on sync) |
| 8 | Invoice Generation | Client-side draft now, server-assigned number on sync |
| 9 | Payment Collection | ✅ Record a payment against a customer's outstanding invoices (FIFO auto-allocation) — now offline-capable via its own `pending_payments` sync queue, same mechanism as sales (see [OFFLINE_SYNC_DESIGN.md](OFFLINE_SYNC_DESIGN.md) §5) |
| 10 | Payment Receipt | Generate/display a receipt for a collected payment |
| 11 | Thermal Printing | Bluetooth/USB ESC/POS |
| 12 | WhatsApp Sharing | Share invoice/receipt via WhatsApp (device share sheet or Business API, TBD Phase 7) |
| 13 | Email Invoice | Send invoice by email |
| 14 | Sales History | Local + synced sales list |
| 15 | Customer Ledger | Read-only view of a customer's balance/history |
| 16 | Daily Sales Report | Salesman's own daily summary |
| 17 | Push Notifications | Expo Notifications for sync status, admin messages |
| 18 | Offline Sales Management | ✅ The queue, sync status, retry — see [OFFLINE_SYNC_DESIGN.md](OFFLINE_SYNC_DESIGN.md) |

## 3. Client Architecture (as built)

- **Stack**: Expo SDK 51 + React Native 0.74 + TypeScript, React Navigation (currently a single bottom-tab navigator, swapped for a login screen while unauthenticated), TanStack Query for server-state caching, `expo-secure-store` for JWT storage, `expo-sqlite` (the offline sales queue, Phase 6), `expo-network` (connectivity polling, Phase 6), `expo-crypto` (client-side UUID generation, Phase 6). Expo Notifications remains declared but unused until Phase 8.
- **Folder layout**: `src/api/` (typed client per resource, mirroring web-app's convention, now including `sales.ts`), `src/auth/AuthContext.tsx`, `src/cart/CartContext.tsx` (in-memory cart-building only — "Post Sale" hands off to `src/offline/`), `src/offline/` (the Phase 6 queue: `db.ts` SQLite setup, `pendingSalesStore.ts` CRUD, `syncEngine.ts` the replay logic, `network.ts` connectivity check, `SyncContext.tsx` the React integration), `src/navigation/`, `src/screens/`.
- **Dev-only web preview**: `expo start --web` renders the same code via `react-native-web` in a browser — useful for fast iteration on UI/auth/data-fetching code (and was how Phase 4 was verified, this machine having no full Xcode install). Re-verified live after Phase 6: login, customer search/select, product search/add-to-cart, and cart totals all still work correctly against the real dockerized backend with `SyncProvider` now wrapping the app. It **cannot**, however, run the offline queue itself — `expo-sqlite`'s own `expo-module.config.json` declares `"platforms": ["ios", "android"]` only — so tapping "Post Sale" there throws inside the queue's first SQLite call every time; confirmed this fails safely (cart preserved, no stray network call, no crash) rather than claiming it works (see [OFFLINE_SYNC_DESIGN.md](OFFLINE_SYNC_DESIGN.md) §7). `tokenStorage` has a `localStorage` fallback purely so that preview doesn't crash, since `expo-secure-store` has no web implementation either.

## 4. Offline-First Contract (as built — see [OFFLINE_SYNC_DESIGN.md](OFFLINE_SYNC_DESIGN.md) for full detail)

1. Salesman builds a cart and taps "Post Sale" — this works identically online or offline. The client generates one UUID, stores a `pending_sales` row locally (`src/offline/db.ts`) with the real transaction time, and clears the cart immediately; nothing waits on the network.
2. That UUID is sent as **both** `clientTransactionId` and `idempotencyKey` on every `createSale` attempt for that row, so a retried request after a dropped connection can never create a duplicate sale.
3. `SyncContext` drains the queue automatically (app start, foreground, a 15s poll, or on demand) once a connection is available, replaying `createSale` → `postSale` in order and persisting progress after each step so a killed app resumes rather than restarts.
4. The backend assigns the **authoritative** `saleNumber`/`invoiceNumber` — the client-generated id is *never* treated as the official number (see [DATABASE_DESIGN.md](DATABASE_DESIGN.md) §1).
5. `CartScreen` shows every queued sale's real stage (`Queued — awaiting sync`, `Created on server — finishing post`, `Synced`, `Failed` with the server's message and a Retry button) — a sale is never shown as posted until the server has actually confirmed it.
6. The salesman's identity (`SaleController` always uses the authenticated caller, never a client-supplied field) and the original transaction timestamp (`originalCreatedAt`) are preserved end-to-end through the sync.

**Not yet offline**: payment collection — there is no payment-entry screen on mobile yet, so only sale creation/posting goes through this queue today (see [OFFLINE_SYNC_DESIGN.md](OFFLINE_SYNC_DESIGN.md) §5).

## 5. Printing (noted, not designed)

Bluetooth/USB ESC/POS integration (58mm/80mm) is a Phase 7 concern. Not every printer supports every connection method — hardware compatibility must be verified per device, not assumed.

## 6. What Phase 1's Backend Must Not Foreclose (confirmed, not re-litigated here)

- Server-assigned invoice/sale/payment numbers, independent of any client-generated id — already the schema's design (UUID PKs, separate number columns).
- Idempotent transaction creation — already has the supporting unique columns.
- Preserved original timestamp + salesman identity through sync — `original_created_at` and `salesman_id` (a real FK, not inferred from the syncing session) already exist on `sales`.
