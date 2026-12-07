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

## Building an installable app (EAS Build)

`npm run ios`/`npm run android`/`npm start` above are for live development only (Metro + Expo Go
or a simulator) — they don't produce a file you can hand to someone else. For that, this repo
uses [EAS Build](https://docs.expo.dev/build/introduction/) (config: `eas.json`'s `preview`
profile), which builds in Expo's cloud — no local Android Studio or Xcode install required.

One-time setup: `npx eas-cli login` (needs a free Expo account; this project is already linked
to one via `app.json`'s `extra.eas.projectId`).

### Android APK

```bash
npx eas-cli build --platform android --profile preview
```

Produces a real, installable `.apk` (not published to the Play Store — `distribution: internal`
in `eas.json`). Takes roughly 10–15 minutes; the command prints a build page URL, and the
finished APK is downloadable from there (or via `eas build:view <build-id>`). Transfer the file
to an Android phone and open it — the phone will prompt to allow installing from that source.
The app is signed with a keystore EAS generates and manages automatically; that's fine for
internal distribution like this, but a Play Store release would need its own signing setup.

### iOS

iOS has two very different paths depending on whether you have a paid Apple Developer Program
membership ($99/year):

**No paid account (free) — Simulator only:**

```bash
npx eas-cli build --platform ios --profile preview
```

`eas.json`'s `preview` profile sets `ios.simulator: true`, so this produces a `.app` bundle that
only runs in the iOS Simulator (on a Mac with Xcode), not on a real iPhone. Download and drag it
onto a running simulator, or use `xcrun simctl install <device> <path-to-.app>`. This is the only
free way to get a built (not just `expo start`-served) iOS app.

**Paid Apple Developer account — real device:**

Requires enrolling in the [Apple Developer Program](https://developer.apple.com/programs/) first.
Then a separate build profile without `simulator: true` (e.g. add an `"ios": { "simulator": false
}` override, or a new profile) lets `eas build --platform ios` produce a real signed `.ipa`.
First run walks through device registration and provisioning profile setup interactively
(`eas device:create` to register a test device, then EAS handles signing). From there, either
install directly via EAS's internal distribution (a install link/QR code, similar to TestFlight)
or upload to TestFlight for wider testing.

Without a paid account, the free alternatives for trying the app on iOS are: the iOS Simulator
(above), or **Expo Go** (`npm start`, then open the Expo Go app and connect — see "Running
locally" above) directly on a real iPhone, no build step needed.

## Type-checking

```bash
npm run typecheck
```

## Stack

Expo SDK 51, React Native 0.74, TypeScript, React Navigation (bottom tabs), TanStack Query, Axios, `expo-secure-store` for token persistence, `expo-sqlite` for the offline sales/payments queues, `expo-network` for connectivity polling, `expo-crypto` for client-side UUID generation. `expo-notifications` remains declared but unused until Phase 8.
