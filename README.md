# Lovejoy Launcher

A dark, hacker-terminal Android home screen replacement built around
real device telemetry and real security features — not decoration.

## What's actually real here

- **Battery temperature** — read straight from the battery fuel gauge's
  thermistor via `BatteryManager`/`ACTION_BATTERY_CHANGED`. Genuine
  hardware sensor value, updates live.
- **Live accelerometer oscilloscope** — the horizontal trace on the
  home screen is driven by `SensorManager`/`TYPE_ACCELEROMETER` in real
  time. Pick the phone up — it visibly reacts.
- **WiFi telemetry** — SSID, signal strength (dBm), and security
  protocol (WPA2/WPA3/WEP/open) read via `WifiManager`. SSID requires
  `ACCESS_FINE_LOCATION` on Android 8+ — this is an OS-enforced
  requirement, not a design choice, and the app requests it as a real
  runtime permission dialog on first launch.
- **Secure Vault** — an encrypted notes vault where the AES-256/GCM key
  is generated inside Android Keystore (StrongBox-backed where the
  device supports it — the S21 Ultra does) with
  `setUserAuthenticationRequired(true)`. The OS itself refuses to
  release the key to the cipher without a fresh fingerprint scan —
  the app has no code path that can bypass this. If you re-enroll a
  fingerprint, Android invalidates the key automatically (by design)
  and the vault resets cleanly rather than silently failing.
- **Permission Auditor** — long-press any app in the drawer → "Permission
  audit" shows exactly which sensitive permissions (camera, mic,
  location, contacts, SMS, call log, storage, body sensors) that app
  currently holds, read directly from `PackageManager`.
- **Device Integrity indicator** — checks standard root/tamper markers
  (su binaries, Magisk paths, test-keys build tag). This is the same
  category of heuristic used by banking apps — it is **not** a
  definitive verdict; a well-hidden root can evade it. Labeled
  honestly on-screen as a heuristic, not a guarantee.

## Permissions this app will actually ask you for

- **Location (fine)** — required by Android itself to expose WiFi
  SSID/security details to any app. You'll see the real system
  permission dialog on first launch. Deny it and the NET panel still
  shows signal connectivity, just without the SSID/security label.
- **Biometric** — requested each time you open the Secure Vault, never
  cached or bypassed.
- **Query all packages** — needed to enumerate every installed app for
  the drawer and the permission auditor.

No location tracking happens in the background, no network calls are
made anywhere in this app, and the vault's contents never leave the
device — there's no server, no analytics, no telemetry sent anywhere.

## Build it (on your own machine, not in this chat)

1. Install **Android Studio** (2023.1+): https://developer.android.com/studio
2. Unzip this project, **File → Open** the `LovejoyLauncher` folder.
3. Let Gradle sync (downloads build tools + the new biometric/activity
   dependencies automatically).
4. Plug in your S21 Ultra with USB debugging on.
5. Click **Run ▶**.

Or use the included GitHub Actions workflow (`.github/workflows/build.yml`)
to build the APK on GitHub's servers and download it — no local Android
SDK needed. Push to `main`, check the Actions tab, download the
`LovejoyLauncher-debug-apk` artifact once the run finishes.

## Set it as your default launcher

Press Home → pick **LOVEJOY** → "Always" (or "Just once" to try it first).
Switch back anytime: Settings → Apps → Choose default apps → Home app.

## Known v2 limitations (clear next steps)

- Dock apps are auto-detected by package name, not yet
  long-press-remappable.
- Vault holds one note, not multiple entries.
- No home screen widgets yet (`AppWidgetHost` — a bigger addition).
- Cellular signal strength isn't read yet (WiFi telemetry only) —
  would need `READ_PHONE_STATE` plus more permission-handling code.
- Single home page, no horizontal paging.

## Uninstalling

Settings → Apps → LOVEJOY → Uninstall.
