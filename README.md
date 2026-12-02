> [!IMPORTANT]
> **🎉 BandLock 2.0 is out!**
> Rebuilt from scratch: **simpler, smoother, better.** New design with a pure black dark mode, a quick setup wizard, 5G or 2.4G for each network, a **Fix it** button that repairs problems for you, and a phone MAC switch.
> **[⬇️ Download BandLock 2.0](https://github.com/nourddinak/BandLock/releases/latest/download/BandLock.apk)**. It installs over 1.x; add your networks again after updating.
> The source code in this repo is BandLock 1.x.

<div align="center">

<img src="docs/assets/logo.svg" width="128" height="128" alt="BandLock logo">

# BandLock

**Keep your Android phone on fast 5 GHz (and 6 GHz) Wi-Fi.**
Stop Android from falling back to a slow 2.4 GHz access point that has the same network name.

[![Latest release](https://img.shields.io/github/v/release/nourddinak/BandLock?label=download&color=1E5AA8)](https://github.com/nourddinak/BandLock/releases/latest)
[![Build](https://github.com/nourddinak/BandLock/actions/workflows/build.yml/badge.svg)](https://github.com/nourddinak/BandLock/actions/workflows/build.yml)
[![License: MIT](https://img.shields.io/badge/license-MIT-green.svg)](LICENSE)
![Android 11+](https://img.shields.io/badge/Android-11%2B-3DDC84?logo=android&logoColor=white)
![No ads, no tracking](https://img.shields.io/badge/ads%20%26%20tracking-none-blue)

[**Download APK**](https://github.com/nourddinak/BandLock/releases/latest/download/BandLock.apk) ·
[Website](https://nourddinak.github.io/BandLock/) ·
[How it works](#how-it-works) ·
[FAQ](#faq)

🌍 **English** · [Español](docs/i18n/README.es.md) · [Français](docs/i18n/README.fr.md) · [Deutsch](docs/i18n/README.de.md) · [Português](docs/i18n/README.pt-BR.md) · [Italiano](docs/i18n/README.it.md) · [Русский](docs/i18n/README.ru.md) · [العربية](docs/i18n/README.ar.md) · [中文](docs/i18n/README.zh-CN.md) · [日本語](docs/i18n/README.ja.md) · [한국어](docs/i18n/README.ko.md) · [हिन्दी](docs/i18n/README.hi.md) · [Türkçe](docs/i18n/README.tr.md) · [Bahasa Indonesia](docs/i18n/README.id.md)

</div>

---

## The problem

Most routers and Wi-Fi repeaters broadcast **the same network name (SSID) on 2.4 GHz and 5 GHz**. Android sees them as one network and is free to pick any of those access points — and it often picks the **2.4 GHz** one, even when a 5 GHz one is right next to it.

2.4 GHz is crowded and slow. On the phone BandLock was developed on, the same network gave:

| Connected to | Link speed | Real download |
|---|---|---|
| Repeater, **2.4 GHz** | 78 Mbit/s | **~2 Mbit/s** |
| Repeater/router, **5 GHz** (locked by BandLock) | 351–390 Mbit/s | **~203 Mbit/s** |

Most phones have no "5 GHz only" switch. **BandLock adds one — per network, safely.**

## What it does

- 🔒 **Locks to 5 / 6 GHz** — pins the phone to the strongest 5 GHz (or 6 GHz) access point of the networks you choose.
- 🔁 **Smart roaming** — moves between your router and repeaters when another 5 GHz access point is clearly stronger (≥ 8 dB, so it never flaps). It never pins a 2.4 GHz one.
- 🛟 **Fail-safe fallback** — if no usable 5 GHz access point is around (out of range, 5 GHz radio off, weak signal for ~30 s, wrong password, no internet), BandLock releases the pin so Android connects normally. You get a small notice — *"5 GHz not available — using normal Wi-Fi"* — and it re-locks by itself when 5 GHz is back.
- 🏠 **Several networks** — home, work, a friend's place.
- 📡 **Network picker** — every nearby access point grouped by name, with band, channel, signal (dBm) and BSSID.
- 📊 **Status + speed test** — SSID, BSSID, band, channel, signal, Rx/Tx link speed, lock state, and a one-tap download test.
- ⚡ **Quick Settings tile** and **Auto mode** that re-arms the lock after a reboot.
- 📶 **2.4 GHz mode** — flip *Lock to* to 2.4 GHz for longer range, or for phones whose driver misbehaves on 5 GHz. Same roaming and fallback rules.
- ⚙️ **Optional Shizuku** support for instant switching, and for connecting with the phone's **real (device) MAC** instead of a randomized one (Android 12+).
- 🔔 **Updates** — checks GitHub Releases in the background and shows an *Update available* sheet with a one-tap download.
- 🧹 **One-tap undo** — unlock a network, or *Remove everything* to restore normal Android behaviour.

## Install

1. On your phone, download **[BandLock.apk](https://github.com/nourddinak/BandLock/releases/latest/download/BandLock.apk)** from the [latest release](https://github.com/nourddinak/BandLock/releases/latest).
2. Open it. Android asks to allow installs from your browser or file manager the first time — allow it.
3. Open BandLock and follow the 5-step setup.

Requires **Android 11 or newer** (API 30+) and a phone with 5 GHz Wi-Fi. BandLock is distributed through GitHub Releases only.

> Every release APK is signed with the same key, so updates install over the old version. The SHA-256 of each APK is listed in the release notes.

## First setup

1. **Permissions** — *Location* ("While using the app"), *location services on*, and *notifications*.
   *Why location?* Android only shows Wi-Fi scan results to apps that have location access. BandLock never records where you are.
2. **Pick your Wi-Fi** — tap the network you know the password for. On its page choose **5 GHz or 2.4 GHz** for that network, type the password once, and tap **Connect**. Android doesn't let apps read saved passwords; yours is encrypted with the Android Keystore and never leaves the phone.
3. **Connect** — a live guide watches the connection and tells you the one thing to do, if any: tap *Allow* on Android's "allow suggestions" notification, or **Forget your own saved copy** of the network in Wi-Fi settings (Android always prefers networks you saved yourself, and apps can't forget them for you). It shows *Connected* when you're done.

Later, tap any network on the home screen to change its band or password. If the wrong password was entered, BandLock asks you to retype it.

Turn on **Auto mode** (needs location *"Allow all the time"*) if the lock should come back after a reboot.

## How it works

BandLock uses Android's official **Wi-Fi suggestion API** (`WifiNetworkSuggestion` with a pinned BSSID). Each locked network has exactly one suggestion:

```
               strong 5/6 GHz AP seen                  ≥ 8 dB stronger 5/6 GHz AP
   ┌────────┐ ─────────────────────▶ ┌─────────────┐ ───────────────────────────▶ re-pin (roam)
   │ Start  │                        │   LOCKED    │
   └────────┘ ──┐                    │ pinned to   │ ◀──┐
                │ no 5/6 GHz AP      │ one BSSID   │    │ good 5/6 GHz AP again
                ▼                    └─────────────┘    │ (after 60 s cooldown)
          ┌─────────────┐  weak / gone / no internet    │
          │  FALLBACK   │ ◀──────── for ~30 s ──────────┤
          │ any AP,     │ ──────────────────────────────┘
          │ 2.4 GHz OK  │
          └─────────────┘
```

- **Locked:** the suggestion is pinned to the best 5/6 GHz BSSID, so Android can only join that access point.
- **Fallback:** the suggestion is unpinned, so Android may join any access point of the network, including 2.4 GHz.
- A small foreground service watches Wi-Fi changes and scan results. It respects Android's scan limit (about 4 scans per 2 minutes) and scans less when the screen is off.
- A WorkManager safety check runs every 15 minutes in case the service was killed.
- If Android ever refuses to run the watcher, BandLock **turns the lock off** instead of leaving a pin unwatched.

The decision logic is a small pure-Kotlin function ([`LockPolicy.kt`](app/src/main/java/com/nourddinak/bandlock/core/LockPolicy.kt)) with unit tests for best-AP choice, hysteresis and fallback rules.

### Optional: Shizuku

[Shizuku](https://shizuku.rikka.app/) lets apps run a few system commands with adb-level rights, without root. With Shizuku running, BandLock calls `cmd wifi connect-network … -b <bssid>` to **switch immediately** instead of waiting for Android to re-select. It does this by updating Android's saved entry for the network (pinned, auto-join off); *Unlock* and *Remove everything* put it back.

**Use device MAC** (Android 12+, needs Shizuku): Android only lets regular apps suggest networks with a randomized MAC. With this on, BandLock keeps each network as a single entry in Android's saved list with `-r none` (the phone's real MAC), pinned and moved between access points through Shizuku, and removes its own suggestion so Android can't fall back to the randomized one — handy for MAC filtering or DHCP reservations. If Shizuku stops, BandLock brings its suggestion back (randomized MAC) so you stay connected.

Non-root Shizuku **stops when the phone restarts**. BandLock keeps working without it and always shows the real Shizuku state.

## Permissions

| Permission | Why |
|---|---|
| Location (precise) | Required by Android to read Wi-Fi scan results and the connected network name |
| Background location | Only for *Auto mode*, so the lock can restart after a reboot |
| Notifications | Lock status and the "5 GHz not available" notice |
| Wi-Fi state / change | Read Wi-Fi info and add network suggestions |
| Foreground service | The lightweight watcher |
| Boot completed | Re-arm the lock after reboot (Auto mode) |
| Internet | **Only** the speed test you start yourself |

## Privacy & security

- No ads, no analytics, no crash reporting, no accounts.
- The only network requests are the speed test (`speed.cloudflare.com`) when you tap it, and the update check (`api.github.com`), which runs when you open the app and every 12 hours in the background. It sends nothing about you; turn it off under *Advanced › Updates*.
- Wi-Fi passwords are encrypted with an AES-GCM key held in the **Android Keystore**, excluded from backups, and never logged or exported.
- Fully open source under the MIT license — read every line.

## Limitations

- **Your own saved network can win.** Android may prefer a network you saved yourself over an app's suggestion. If so, BandLock asks you to forget your saved copy (once).
- **"Only this time" location** expires when the app closes and stops the lock — choose *While using the app*.
- **Phone makers differ.** Some vendor Wi-Fi stacks behave differently; BandLock always falls back to normal Wi-Fi rather than leave you offline.
- **Switching isn't always instant** without Shizuku — Android re-selects in its own time (usually under a minute).
- Enterprise (802.1X) and WEP networks aren't supported. Open, WPA2, WPA3 and WPA2/WPA3 mixed networks are.
- If you uninstall BandLock after forgetting your own saved network, save the network again in Android settings (BandLock offers to do this when you unlock).

## FAQ

**How do I force 5 GHz Wi-Fi on Android?**
Android has no built-in "5 GHz only" option for networks that use the same name on both bands. BandLock pins your phone to the 5 GHz access point and falls back automatically when 5 GHz isn't available.

**Why does my phone keep connecting to 2.4 GHz?**
2.4 GHz often has a stronger signal reading, so Android picks it even though 5 GHz is much faster. Repeaters that copy your network name make this worse.

**Do I need root?**
No. Shizuku is optional and doesn't need root either.

**Will I lose Wi-Fi if 5 GHz goes down?**
No. After ~30 seconds without a usable 5 GHz access point, BandLock releases the pin and Android connects normally.

**Does it work with mesh Wi-Fi and repeaters?**
Yes — that's the main use case. BandLock roams between 5 GHz access points of the same network.

**Does it support 6 GHz (Wi-Fi 6E / Wi-Fi 7)?**
Yes, on phones whose hardware supports 6 GHz.

**Is it on Google Play?**
No, GitHub Releases only.

## Build from source

```bash
git clone https://github.com/nourddinak/BandLock.git
cd BandLock
./gradlew testDebugUnitTest assembleDebug
```

Needs JDK 17+ and the Android SDK (compileSdk 36). The APK lands in `app/build/outputs/apk/debug/`.

**Release signing.** Local release builds read a git-ignored `keystore.properties`:

```properties
storeFile=keystore/bandlock-release.jks
storePassword=…
keyAlias=bandlock
keyPassword=…
```

CI (`.github/workflows/build.yml`) builds a debug and a release APK on every push and publishes a GitHub Release for `v*` tags. For signed CI releases, set the repository secrets `BANDLOCK_KEYSTORE_BASE64`, `BANDLOCK_KEYSTORE_PASSWORD`, `BANDLOCK_KEY_ALIAS` and `BANDLOCK_KEY_PASSWORD`.

**Tech:** Kotlin · Jetpack Compose · Material 3 (light/dark, dynamic color) · single activity · WorkManager · minSdk 30 · targetSdk 36.

## Contributing

Issues and pull requests are welcome — especially test reports from different phone brands (include model, Android version and what `adb shell dumpsys wifi` shows). Please **never post passwords or your BSSIDs/MAC addresses** in issues.

## License

[MIT](LICENSE) © BandLock contributors

<sub>Keywords: force 5GHz Wi-Fi Android · 5 GHz only · prefer 5GHz · disable 2.4GHz · Wi-Fi band lock · BSSID lock · Wi-Fi band selection · repeater · mesh · Wi-Fi 6E · open source Android Wi-Fi tool</sub>
