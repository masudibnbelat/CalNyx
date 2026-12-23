# CalNyx

**Kotlin + Jetpack Compose + Room** — a fast, lightweight, offline-first
calculator with a set of quiet everyday tools built in. Everything is
stored on the phone; the only network use is the update check.
Android backup is disabled, so the vault and your settings never leave
the phone through cloud backup or device transfer.

## Install

Download the APK from the GitHub releases page and install it. Because
CalNyx contains an accessibility service (App Lock) and a notification
listener (hiding locked apps' notifications), Google Play Protect may
block the install with "App blocked to protect your device" and offer
no "Install anyway" button. This is Play Protect's blanket rule for
internet-downloaded apps with those features, not a problem with the
APK. Either install with `adb install -r CalNyx-vX.Y.Z.apk`, or
temporarily turn off Play Store → profile → Play Protect → gear →
"Scan apps with Play Protect", install, and turn it straight back on.

## Features

### Calculators
- **Normal** — everyday calculator with history and Ans
- **Scientific** — advanced functions, pull the keypad down to reveal them
- **CalTape** — tape calculator with sheets and totals, saved automatically
- **Converter** — length, weight, volume and more
- **Base System** — binary, decimal, octal and hex
- **ICT Calculator** — binary arithmetic for ICT study
- **History** — past calculations, kept in Room

### Tools
- **Third Eye** — front/back camera recording and screen recording with
  drawing tools. Videos stay inside the app, in folders you can rename,
  move and export to the gallery.
- **Clipboard** — copied text and images saved offline, automatically.
- **Black Hole** — a hidden vault for photos, videos, documents and audio,
  opened from the calculator with a secret calculation. It closes itself
  the moment you leave the app, and screenshots / the Recents thumbnail
  are blocked while it is open (Screen protection in Black Hole
  settings, on by default, can be turned off).
- **App Lock** — lock any app (locked apps are listed first); opening
  it shows the calculator until the secret code is entered. It also holds in split-screen and floating
  (mini) windows, hides locked apps' notifications, and protects its
  own Settings pages and uninstall while it is on — turn App Lock off
  inside the app before uninstalling CalNyx.

> **Set your own secret code.** Black Hole and App Lock share one code.
> Until you set your own (Black Hole settings), a built-in default code
> works — and anyone can read it in the source. Use a long code only
> you know. Five wrong tries on the lock screen start a growing
> lockout (30 seconds, doubling, up to 15 minutes).
- **Moan** — ringer modes and media/ringtone/alarm/call volumes.
- **Hardcore** — power menu, lock screen, screen-orientation lock and the
  floating ball.
- **Network** — network switcher and Open in WhatsApp.
- **Floating ball** — a small ball over other apps that opens a quick panel.
  Single, double and triple tap can each be assigned an action in
  Hardcore > Floating Ball > Ball gestures (open panel, paste
  clipboard, screenshot, flashlight, power menu, lock screen, Back,
  Home, recent apps, or nothing). Defaults: single tap opens the
  panel, double tap pastes the clipboard into the focused text
  field, triple tap does nothing. Paste and the system actions need
  Accessibility on, same as App Lock.
- Dark / light theme, remembered between launches.
- Automatic update: checks GitHub in the background after launch,
  downloads a newer APK by itself, then shows the install prompt.
  Tapping "Later" silences that version; the menu check always works.

> Screen Share and Camera Live were removed in December 2026. There is no
> live streaming of your screen or camera anywhere in the app.

## Permissions

Nothing is asked on first open. A feature asks only when you use it:

| Permission | Asked when | Why |
|---|---|---|
| Camera, Microphone | First Third Eye recording | Record video, with sound if you allow it |
| Display over other apps | Turning the floating ball on | Show the ball over other apps |
| Accessibility | Setting up App Lock | Detect a locked app opening |
| Notification access | Setting up App Lock | Hide locked apps' notifications |
| Modify system settings | Locking orientation | Hold the rotation everywhere |
| Do Not Disturb access | Switching to Silent | Change the ringer mode |
| Install app updates | Installing an update | Install CalNyx's own update |
| Ignore battery optimization | From About, if you grant it | Keep background tools running |

The full list, with Grant buttons, is in **About this app** in the menu.
Unused permissions (Vibrate, Read phone state, data-sync foreground
service, network state, modify audio settings, Notifications, and
Photos/videos/audio) were removed from the manifest in December 2026.
Black Hole imports through the system picker, which needs no media
permission, and background services run without the notification
grant.

## First open

There is no introduction or setup flow: installing and opening the app
goes straight to the calculator. Permissions are asked only when the
feature that needs them is used.

## App icon

Four black circles with white **−**, **×**, **+**, **=** symbols on white,
large with a little empty space around them inside the adaptive-icon safe
zone, circles almost touching, with matching legacy and round icons for
every density. Three versions are built in — Default, Black (white
circles on black) and Green (dark green circles on light green): tap
**App icon** in About (the **i** button) to switch the launcher icon
any time. A matching monochrome layer keeps themed icons the same size.

## Build

Requirements: JDK 17 and Android SDK 37.2 (AGP 9.5.3, Gradle 9.9.4, Kotlin 2.5.0).

```bash
./gradlew assembleDebug
```

The debug APK lands in `app/build/outputs/apk/debug/`.
`minSdk` is 26 (Android 8), `targetSdk` is 35, `compileSdk` is 37.2 (Compose UI 1.13.1 needs 37.1+). Library versions are pinned explicitly in `app/build.gradle.kts` (no Compose BOM).

Version name comes from the latest git tag (`vX.Y.Z`) and version code
from the commit count, so a release is: commit → tag → build → push.
See `RELEASE.md` and `release.sh` for the release flow.

### Baseline Profile

The `:baselineprofile` module generates the real Baseline Profile.
No phone or USB is needed: run the **Generate Baseline Profile**
workflow manually from the GitHub Actions tab and it generates the
profile on an emulator and commits it back to the branch. Pull after
it finishes, then release as usual.

It can also be generated on a connected phone (Android 13+ needs no
root) with USB debugging on:

```bash
./gradlew :app:generateBaselineProfile
```

The generated profile is saved to
`app/src/main/generated/baselineProfiles/` and merged into the next
release build. Generation is manual only — `assembleRelease` never
needs a phone, and until a profile is generated the hand-written
`app/src/main/baseline-prof.txt` ships instead.

## Project structure

```
app/src/main/java/com/calnyx/app/
├── applock/      App Lock (accessibility + notification hiding)
├── ball/         Floating ball service and its panel
├── blackhole/    Hidden vault
├── calculator/   The six calculators and history
├── clipboard/    Clipboard history and background listener
├── core/         MainActivity, Application, theme preference
├── data/         Room entities, DAO, database, repository
├── hardcore/     Power, orientation lock
├── moan/         Sound controls
├── navigation/   Drawer, routes, About page
├── network/      Network switcher, Open in WhatsApp
├── onboarding/   The permission list shown in About
├── spy/          Third Eye recorder (camera + screen) and its store
├── theme/        Material 3 colours and typography
└── update/       Automatic update download and install prompt
```

## Tech stack

- Kotlin, Jetpack Compose + Material 3, Navigation Compose
- Room for history, worksheets and clipboard
- ViewModel + StateFlow, coroutines
- exp4j for expression evaluation
- Release builds are minified and resource-shrunk with R8
