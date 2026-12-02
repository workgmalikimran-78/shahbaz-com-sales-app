# Offline Sync Design

**Status**: implemented in **Phase 6** (`mobile-app/src/offline/`) against Phase 5's live sales API, and **verified end-to-end on a real Android emulator** (§7) — not just typecheck/web-preview as originally documented. Payment collection is now **also offline-capable** (`pending_payments`, a second queue sharing the same SQLite database and `SyncContext`/`syncEngine` machinery as sales) — see §5.

## 1. Problem Statement

The mobile salesman app must support **complete offline sales invoice creation and payment collection**, not a degraded read-only offline mode. A salesman with no connectivity must be able to: look up a (locally cached) customer and products, build a cart, post a sale, generate an invoice, and collect a payment — all while offline — with the device automatically synchronizing everything to the backend once connectivity returns, with no data loss and no duplication.

## 2. Sync Protocol (as built)

1. **Local draft**: `CartScreen`'s "Post Sale" button calls `SyncContext.enqueueSale`, which writes a row to the client's own SQLite `pending_sales` table (`mobile-app/src/offline/db.ts`) with a client-generated UUID primary key and the true transaction timestamp (`created_at`), regardless of connectivity. There is no separate client-side `sales`/`sale_items` mirror — a pending row stores just what's needed to replay the create-sale call (customer id, line items, estimated total for display).
2. **One id, two jobs**: that same UUID is sent to the backend as **both** `clientTransactionId` and `idempotencyKey` on `POST /api/v1/sales`. A pending row represents exactly one offline sale *attempt*; reusing one UUID for both fields means every retry of that same row is guaranteed to hit the backend's idempotency check with the same key, so a dropped-response retry can never create a duplicate sale.
3. **Two-stage replay, not one call**: because posting a sale is two HTTP calls (`createDraft` then `postSale`), the queue tracks a `stage` per row — `DRAFT_PENDING` (needs the create call) → `POST_PENDING` (created; needs the post call) → `SYNCED`. If the app is killed between the two calls, the row resumes from `POST_PENDING` using the `server_sale_id` already recorded — it never re-issues `createSale` once a server id exists.
4. **Background sync**: `SyncContext` (`mobile-app/src/offline/SyncContext.tsx`) drains the queue on app start, on every foreground transition (`AppState` listener), on a 15s poll while foregrounded, and on-demand (enqueue, manual "Sync now", retry). `expo-network`'s installed version only exposes a point-in-time check (`getNetworkStateAsync`), not a change-event listener, so polling — not a reachability callback — is what drives retries; see §7 for the one consequence of that.
5. **Server-side idempotency**: the backend's uniqueness constraint on `sales.idempotency_key` (see [DATABASE_DESIGN.md](DATABASE_DESIGN.md) §1, §3 Group D) guarantees a retried `createSale` call never creates a duplicate row.
6. **Authoritative numbering**: the backend's response carries the real `sale_number`; the client stores it (`server_sale_number`) purely for display. The client-generated id is never presented as the official number.
7. **Terminal vs. transient failure**: `syncEngine.ts`'s `isTerminalFailure` treats any HTTP response (4xx/5xx — the server actually looked at the request and rejected it) as terminal, moving the row to `FAILED` with the server's message. No response at all (timeout, DNS failure, device offline) is transient — the row is left exactly where it was and retried on the next pass, untouched. A `FAILED` row is never retried automatically; the salesman must tap "Retry" (`retrySale`), which resumes from `POST_PENDING` if a `server_sale_id` is already recorded, else restarts from `DRAFT_PENDING`.
8. **Auth-state gating**: sync is skipped entirely while `AuthContext.isAuthenticated` is false, so a 401 from a logged-out device (refresh token missing/expired) is never mistaken for the server rejecting the sale's content — see `SyncContext.tsx`'s `syncNow`.

## 3. Idempotency Storage Design

`sales.idempotency_key`, `sales.client_transaction_id`, and `sales.original_created_at` — added in Phase 1's baseline migrations, unused until now — are populated end-to-end: `CreateSaleRequest` → `CreateSaleCommand` → `SalesApplicationService.createDraft` → the persisted `Sale` row (see [IMPLEMENTATION_PLAN.md](IMPLEMENTATION_PLAN.md) Phase 6). Regression-guarded by `SalesApplicationServiceTest#createDraftPreservesTheOfflineClientTransactionIdAndOriginalTimestamp`.

## 4. Status Machine (as built)

```
DRAFT_PENDING ──(createSale succeeds)──> POST_PENDING ──(postSale succeeds)──> SYNCED
      │                                        │
      └──(4xx/5xx response)──> FAILED <────────┘
                                   │
                                   └──(user taps Retry)──> resumes at DRAFT_PENDING or
                                                            POST_PENDING, whichever the
                                                            stored server_sale_id implies
```

A network-level failure (no response) leaves a row exactly where it is — it is not a stage transition, just a no-op pass that the next poll/foreground/manual sync retries. **Rule**: a sale is never shown as "synced" until the backend has actually confirmed the post (`SYNCED`); `CartScreen`'s pending-queue list shows every row's real stage (including "Created on server — finishing post" for `POST_PENDING`) rather than collapsing them into a single "pending" label.

## 5. Payment Collection Is Now Offline-Capable

`PaymentsScreen` (`mobile-app/src/screens/PaymentsScreen.tsx`) lets a salesman collect a payment against the selected customer's outstanding invoices — FIFO auto-allocation across invoices by due date. Recording a payment now goes through the same offline-first path as a sale: `SyncContext.enqueuePayment` writes a row to a second SQLite table, `pending_payments` (`mobile-app/src/offline/db.ts`), with a client-generated UUID that doubles as the `idempotencyKey` on `POST /api/v1/payments` — same one-id-two-jobs rationale as §2.2, reusing the backend's existing `payments.idempotency_key` column (Phase 5, previously unused by the client).

**Simpler status machine than sales**: recording a payment is a single HTTP call (`POST /api/v1/payments`), not sale's create-then-post pair, so there's no `DRAFT_PENDING`/`POST_PENDING` split — just `PENDING` → `SYNCED`, or `PENDING` → `FAILED` on a 4xx/5xx response (terminal/transient distinction identical to §2.7). `syncEngine.ts`'s `syncPendingPayments()` mirrors `syncPendingSales()`'s one-row-at-a-time loop and is driven by the same `SyncContext` poll/foreground/manual-sync triggers — both queues are drained together on every sync pass.

`PaymentsScreen` shows its own "Offline sync queue" list (mirroring `CartScreen`'s), with the same Retry action for `FAILED` rows. **Verified live end-to-end on the real Android emulator** (same device as §7's sales verification): logged in as `demo.salesman`, selected "Metro Chemical Traders" (a real customer with a real outstanding invoice, INV-000004), entered an amount, tapped Record Payment, got the "Payment queued" alert, and watched the queue row auto-advance to **Synced** with a real server-assigned payment number (`PMT-000003`). Confirmed independently via `GET /api/v1/payments`: correct amount (500.00), correctly allocated to INV-000004, `receivedById` matching the logged-in salesman. Not yet specifically re-tested with the device in airplane mode (same open item as sales — see §7's last paragraph).

## 6. Conflict Handling (still explicitly open)

What happens when two offline-originated transactions (e.g., from two salesmen, or the same salesman on two devices) interact with the *same* downstream resource in a conflicting way is **not resolved by this document or by the current implementation**. In practice today, two offline sales that both sell the last unit of a product simply resolve in sync order: whichever `createSale`/`postSale` pair reaches the server first succeeds, and the second legitimately fails `InsufficientStockException` as a terminal (4xx) error — surfaced to the salesman as a `FAILED` row, not silently dropped, but with no reconciliation UI beyond that. Concrete cases still unaddressed:
- Two salesmen both sell the last unit of the same product while both offline.
- A customer's credit limit is exceeded only when two offline sales are combined after both sync.
- A salesman edits a locally-cached customer record that an admin changed on the web app in the meantime.

Phase 1's optimistic-locking columns (`version` on `customers`, `inventory`, `sales`, etc. — see [DATABASE_DESIGN.md](DATABASE_DESIGN.md) §6) give a future pass a mechanism to *detect* these conflicts; the business policy for *resolving* them (reject, queue for manual review, auto-merge) is deliberately left open.

## 7. Runtime Verification (now confirmed on a real emulator)

**Confirmed end-to-end on an Android emulator** (Pixel 10, API 37, via a Homebrew-installed Android Studio + manually-created AVD, after the standalone `avdmanager` CLI tool turned out to be incompatible with this SDK release and the AVD had to be created through Android Studio's own Device Manager instead): logged in as `demo.salesman` against the real dockerized backend, selected a real customer, added a real product, built a cart, and tapped **Post Sale**. The app showed a native "Sale queued" alert (confirming `Alert.alert` works correctly on a real device, unlike the web no-op noted below), cleared the cart, and displayed an "Offline sync queue" entry that progressed to **Synced** with a real server-assigned sale number. Verified independently via `GET /api/v1/sales` on the backend: the sale exists, `status: POSTED`, correct customer/product/amounts — the full `createSale` → `postSale` two-stage replay genuinely works, not just in theory.

**What's confirmed via the web preview** (useful for fast iteration, not a substitute for the above): TypeScript typecheck (`npx tsc --noEmit`, clean across `src/offline/`); login → customer search/select → product search/add-to-cart → Cart screen all work there too, and `SyncProvider` wrapping the whole app doesn't hang or crash it. The offline queue itself still cannot run there — confirmed directly: `expo-sqlite`'s own `expo-module.config.json` declares `"platforms": ["ios", "android"]`, no web entry for any of its APIs. Tapping "Post Sale" on web throws inside `enqueuePendingSale`'s first `getDatabase()` call every time; the cart is preserved and no network call is made (`handlePostSale`'s catch block works correctly), but the failure is silent there specifically because `react-native-web`'s `Alert.alert` is a documented no-op.

**Still not verified**: the iOS path (this machine still has no full Xcode install — `mcp__Claude_Code_iOS_Simulator__control`'s `attach` still fails with the same error as Phase 4, needing the user to install Xcode and run `sudo xcode-select -s /Applications/Xcode.app/Contents/Developer` themselves), the `FAILED`/retry path (deliberately posting against an out-of-stock product), and genuinely-offline queuing (airplane mode, confirming a row sits at `DRAFT_PENDING` until connectivity returns, then auto-syncs without a duplicate). The emulator run above was online the whole time, so it exercised the sync *mechanism* but not the *offline* trigger itself — worth a follow-up pass specifically toggling the emulator's network off before tapping Post Sale.
