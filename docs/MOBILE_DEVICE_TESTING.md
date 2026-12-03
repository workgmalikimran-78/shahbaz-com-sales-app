# Testing the Mobile App on a Real iPhone or Android Phone

## Why this is different from the simulator/emulator

The mobile app is plain [Expo Go](https://expo.dev/go) — no custom native code — so no Xcode/Android
Studio build is required to test on real hardware. The only thing that actually changes between
"simulator" and "real phone" is **networking**: a simulator/emulator can reach a backend running on
your Mac via `localhost` (iOS Simulator) or `10.0.2.2` (Android Emulator), because it shares the
Mac's network stack. A real phone is a separate device on your Wi-Fi network and has no idea what
"localhost" on your Mac means — it has to call your Mac's actual **LAN IP address** instead. That
address swap is 90% of what this guide is about; the rest is standard Expo Go setup.

## Prerequisites

- Your Mac and the phone (iPhone 12, Android phone) are on the **same Wi-Fi network**. Not a guest
  network with "client isolation" enabled (common on office/cafe Wi-Fi — it deliberately blocks
  devices from reaching each other even on the same network). A home network or a personal hotspot
  works fine.
- **Expo Go** installed on the phone:
  - iPhone: [App Store — Expo Go](https://apps.apple.com/app/expo-go/id982107779)
  - Android: [Play Store — Expo Go](https://play.google.com/store/apps/details?id=host.exp.exponent)
- **iPhone only**: a free Expo account, signed into both the terminal (`npx expo login`) and the
  Expo Go app on the phone. See "iOS: 'You need to be signed in to Expo Go and Expo CLI'" under
  Troubleshooting — this is a real requirement from Expo itself (not a project bug), currently iOS-only.
- The backend + Postgres running locally (see `backend/README.md` / `infrastructure/docker-compose.yml`).
- Node.js and the `mobile-app` dependencies already installed (`npm install` inside `mobile-app/`, if
  you haven't already).

## Step 1 — Start the backend

```bash
cd infrastructure
docker compose up -d
```

Confirm it's actually up before moving on:

```bash
curl http://localhost:8080/actuator/health
```

should print `{"status":"UP"}`.

## Step 2 — Find your Mac's LAN IP address

Either:

- **Terminal**: `ipconfig getifaddr en0` (Wi-Fi on most Macs — if that prints nothing, try `en1`)
- **GUI**: System Settings → Wi-Fi → click the ⓘ next to your connected network → "IP Address"

You're looking for something like `192.168.1.8` or `192.168.0.42` — a private address, not a public
one. This address **changes** if your Mac reconnects to Wi-Fi or switches networks, so re-check it
any time the phone stops reaching the backend.

## Step 3 — Point the mobile app at that IP

Open `mobile-app/app.json` and change `expo.extra.apiBaseUrl`:

```jsonc
{
  "expo": {
    // ...
    "extra": {
      "apiBaseUrl": "http://192.168.1.8:8080"   // ← your Mac's IP from Step 2, port 8080
    }
  }
}
```

This is a **local-only, temporary edit** — see "Before you commit anything" at the bottom. Do not
push your personal LAN IP to the shared repo.

## Step 4 — Start Expo

```bash
cd mobile-app
npx expo start
```

A QR code appears in the terminal (and in the browser tab Expo opens). Leave this running — it's the
dev server that streams your JS bundle to the phone over Wi-Fi.

## Step 5 — Open it on the iPhone 12

1. Open the iPhone's **Camera** app (not Expo Go directly) and point it at the QR code in the terminal/browser.
2. A notification banner appears — tap it. It opens the link in **Expo Go**, which downloads and
   runs the app.
3. First load takes a few seconds (bundling); subsequent reloads are fast.

## Step 6 — Open it on an Android phone

1. Open the **Expo Go** app itself and use its built-in **"Scan QR code"** button (Android's Camera
   app doesn't deep-link into Expo Go the way iOS's does).
2. Scan the same QR code from the terminal/browser.

You can have the iPhone and an Android phone both connected to the same running Expo session at once
— each just needs its own scan.

## Step 7 — Log in

Use one of the seeded accounts (see `backend/README.md` for the full list):

| Username | Password | Role |
|---|---|---|
| `superadmin` | `ChangeMe123!` | SUPER_ADMIN |
| `demo.salesman` | `ChangeMe123!` | SALESMAN |

The salesman account is the one that matches this app's actual intended user — use it to exercise
the real flows (browse customers/products, build a cart, post a sale, collect a payment, check
History).

## Troubleshooting

**Phone can't reach the backend at all (network errors on every screen)**
- Double check phone and Mac are on the *same* Wi-Fi network (not phone on cellular/hotspot while
  Mac is on Wi-Fi, or vice versa).
- Re-check the Mac's IP (Step 2) — it may have changed since you last set it.
- macOS Firewall: if you have it enabled (System Settings → Network → Firewall), the first time
  `java` (the backend) or `node` (Metro) tries to accept an incoming connection, macOS may prompt
  "Do you want the application to accept incoming network connections?" — click **Allow**. If you
  missed that prompt, check System Settings → Network → Firewall → Options for `java`/`node` entries
  set to "Block" and switch them to "Allow."
- Guest/public Wi-Fi with client isolation will silently block phone↔Mac traffic with no error
  message on either side — switch to a home network or a personal hotspot to rule this out.

**The QR code scan works but the app immediately shows a network error on every API call**
- This means Metro/Expo Go reached your Mac fine (that's a separate connection, port 8081), but the
  app's *own* API calls (port 8080) can't — almost always `app.json`'s `apiBaseUrl` still says
  `localhost` instead of your LAN IP. Re-check Step 3.

**Expo's QR code / "Starting Metro Bundler" hangs, or you're on a network where LAN discovery is
blocked (e.g. a corporate VPN)**
- Run `npx expo start --tunnel` instead — this routes the JS bundle through Expo's relay servers
  instead of your LAN, which works around most network-discovery issues.
- **Important caveat**: tunnel mode only fixes how the phone downloads the JavaScript bundle. It does
  **not** help the app's own backend calls reach your Mac — those still need the phone to literally
  reach your Mac's LAN IP over the network. If you need tunnel mode because the phone truly can't
  reach your Mac's LAN at all (different network entirely), the backend itself would need to be
  exposed the same way (e.g. a tool like `ngrok http 8080`), and `apiBaseUrl` pointed at that tunnel
  URL instead. For same-Wi-Fi testing (the normal case), you shouldn't need any of this — Step 2-3's
  plain LAN IP is enough.

**Android only: "Network request failed" even though the IP looks right**
- Confirm you used your Mac's real LAN IP, not `10.0.2.2` (that address is specific to the Android
  *Emulator* reaching the host loopback — it means nothing on a real Android phone).

**iOS: "You need to be signed in to Expo Go and Expo CLI to open your project"**
- This is a real, current Expo requirement — not a bug in this project. As of a recent Expo Go/CLI
  release, opening a project in the public **Expo Go app on iOS** requires both the terminal running
  `npx expo start` *and* the Expo Go app on the phone to be signed into the **same** Expo account.
  Android is not affected.
- Fix: run `npx expo login` in the terminal where `expo start` is running (create a free account at
  [expo.dev](https://expo.dev) first if you don't have one — the CLI will prompt for this). Then on
  the iPhone, open Expo Go, tap the account icon in the top-right corner, and sign into that same
  account.
- No restart needed: Expo CLI reads your sign-in state each time Expo Go requests the project, so
  this takes effect immediately once you're signed in on both ends — just rescan the QR code.
- This requirement is specific to the public Expo Go app; it does not apply to a custom EAS
  development build.

## Before you commit anything

`app.json`'s `apiBaseUrl` edit from Step 3 is machine-specific (your personal LAN IP) and must not
be pushed. Before committing anything in `mobile-app/`, check:

```bash
git diff mobile-app/app.json
```

and revert it back to `"http://localhost:8080"` (or just `git checkout -- mobile-app/app.json`) if
it still shows your LAN IP.

## Known limitation of this approach

Expo Go works here because the app uses only standard Expo SDK modules (`expo-sqlite`,
`expo-secure-store`, `expo-file-system`, `expo-sharing`, `expo-network`, `expo-notifications`) — no
custom native code. If a future feature needs a native module Expo Go doesn't bundle, this same
QR-code flow stops working and the project would need an EAS development build instead (a one-time
`eas build --profile development` per platform, then installed on the phone like any other app —
not covered here since nothing in this app currently requires it).
