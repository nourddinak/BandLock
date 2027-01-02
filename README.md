<div align="center">

<img src="docs/assets/logo.svg" width="120" height="120" alt="BandLock logo">

# BandLock

### Lock your Android phone to 5 GHz or 2.4 GHz Wi-Fi. Per network. No root.

Stop your phone from jumping to the slow 2.4 GHz access point of a network that uses the same name on both bands.

[![Download](https://img.shields.io/github/v/release/nourddinak/BandLock?label=download&color=1E5AA8&style=for-the-badge&logo=android&logoColor=white)](https://github.com/nourddinak/BandLock/releases/latest/download/BandLock.apk)
[![Downloads](https://img.shields.io/github/downloads/nourddinak/BandLock/total?color=2E7D32&style=for-the-badge&label=downloads)](https://github.com/nourddinak/BandLock/releases)
[![Stars](https://img.shields.io/github/stars/nourddinak/BandLock?color=F5B301&style=for-the-badge&logo=github)](https://github.com/nourddinak/BandLock)

![Android 11+](https://img.shields.io/badge/Android-11%2B-3DDC84?logo=android&logoColor=white)
![No root](https://img.shields.io/badge/root-not%20needed-blue)
![No ads in the APK](https://img.shields.io/badge/ads-none%20in%20the%20APK-blue)
![23 languages](https://img.shields.io/badge/languages-23-8A2BE2)
[![License: MIT](https://img.shields.io/badge/license-MIT-green.svg)](LICENSE)

<img src="docs/assets/screens/demo.gif" width="280" alt="BandLock: locked to 5G, the network page, sharing by QR code and the network list">

<a href="https://play.google.com/store/apps/details?id=com.nourddinak.bandlock.play"><img src="docs/assets/google-play/en.png" width="240" alt="Get it on Google Play"></a>

<sub>The Google Play version shows ads and has no Shizuku. The APK from GitHub has no ads.</sub>

⭐ **If BandLock helps you, please star the repo. It helps other people find it.**

[**⬇️ Download APK**](https://github.com/nourddinak/BandLock/releases/latest/download/BandLock.apk) &nbsp;·&nbsp;
[Google Play](https://play.google.com/store/apps/details?id=com.nourddinak.bandlock.play) &nbsp;·&nbsp;
[Website](https://bandlock.bridgeapi.top/) &nbsp;·&nbsp;
[Features](#-features) &nbsp;·&nbsp;
[Install](#-install) &nbsp;·&nbsp;
[FAQ](#-faq)

🌍 **English** · [Español](docs/i18n/README.es.md) · [Français](docs/i18n/README.fr.md) · [Deutsch](docs/i18n/README.de.md) · [Português](docs/i18n/README.pt-BR.md) · [Italiano](docs/i18n/README.it.md) · [Русский](docs/i18n/README.ru.md) · [العربية](docs/i18n/README.ar.md) · [中文](docs/i18n/README.zh-CN.md) · [日本語](docs/i18n/README.ja.md) · [한국어](docs/i18n/README.ko.md) · [हिन्दी](docs/i18n/README.hi.md) · [Türkçe](docs/i18n/README.tr.md) · [Bahasa Indonesia](docs/i18n/README.id.md)

</div>

> [!IMPORTANT]
> **🎉 BandLock 2.0 is out.** Rebuilt from scratch: simpler, smoother, better.
> New design with a pure black dark mode, a quick setup wizard, 5 GHz or 2.4 GHz Wi-Fi for each network, a **Fix it** button, a phone MAC switch and **23 languages**.
> **[⬇️ Download the latest BandLock APK](https://github.com/nourddinak/BandLock/releases/latest/download/BandLock.apk)**. It installs over 1.x; add your networks again after updating.

> [!NOTE]
> **📱 iPhone version: we're working on it.** BandLock for iPhone is in progress.
> **🔓 BandLock 2 is now open source.** The full code is in this repository, under the MIT license. [Build it yourself](#️-build-from-source).

---

## 🤔 The problem

Most routers and repeaters broadcast **the same network name (SSID) on 2.4 GHz and 5 GHz**. Android treats them as one network and often picks the **2.4 GHz** access point, even with a 5 GHz one right next to it.

2.4 GHz is crowded and slow. On the phone BandLock was built on, the same network gave:

| Connected to | Link speed | Real download |
|---|:---:|:---:|
| Repeater, **2.4 GHz** | 78 Mbit/s | **~2 Mbit/s** 🐢 |
| Repeater/router, **5 GHz** (locked by BandLock) | 351–390 Mbit/s | **~203 Mbit/s** 🚀 |

Most phones have no "5 GHz only" switch. **BandLock adds one, per network, with a safe fallback.**

## ✨ Features

| | |
|---|---|
| 🔒 **5G or 2.4G, per network** | Pick the band for each network. 5G for speed, 2.4G for range. Networks that only have one band are marked "5G only" or "2.4G only". |
| 🏠 **Several networks** | Home, work, a friend's place. Each one keeps its own band and password. |
| 🔁 **Smart roaming** | Moves between your router and repeaters when another access point on your band is clearly stronger, without flapping. |
| 🛟 **You choose the fallback** | **Never lose Wi-Fi:** use any band until yours is back. **Keep the lock:** stay on your band, even if Wi-Fi drops. |
| 🛠️ **Fix it** | One screen that finds what's wrong (permissions, location, battery limits, a saved copy in the way, wrong password) and fixes it in one tap. |
| 📷 **Share & scan Wi-Fi QR codes** | Share a saved network as a QR code that other phones scan to join. Scan any Wi-Fi QR code to connect. Saved passwords stay hidden until you confirm with your fingerprint or PIN. |
| ⚡ **Optional Shizuku** | Grants every permission in one tap and switches access points instantly. No root. |
| 🪪 **Phone MAC switch** | One switch to connect with your phone's real MAC instead of a random one. Useful for MAC filtering and DHCP reservations (needs Shizuku). |
| 🌍 **23 languages** | Pick the language right in the app, in setup, on Home or in Settings. Right-to-left for Arabic, Persian and Urdu. |
| 🎨 **Clean design** | Light mode and a pure black dark mode. Big icons, little text. |
| 📊 **Speed test** | One-tap download test to see the difference. |
| 🔔 **Updates** | Tells you when a new version is out, with a one-tap download. |
| 🧩 **Quick Settings tile** | Turn the lock on or off from the notification shade. |

## 📥 Install

**From Google Play:** [install BandLock](https://play.google.com/store/apps/details?id=com.nourddinak.bandlock.play) and open it.

**From GitHub:**

1. On your phone, download **[BandLock.apk](https://github.com/nourddinak/BandLock/releases/latest/download/BandLock.apk)**.
2. Open it. The first time, Android asks to allow installs from your browser or file manager. Allow it.
3. Open BandLock and follow the short setup.

**Requires Android 11 or newer** and a phone with 5 GHz Wi-Fi. The two versions install as separate apps, so use just one. The Google Play version shows ads and has no Shizuku. The APK from GitHub has no ads.

> [!TIP]
> Every GitHub release is signed with the same key, so updates install over the old version. The SHA-256 of each APK is in the release notes.

## 📸 Screenshots

| Home | Network | Share by QR | Networks |
|:---:|:---:|:---:|:---:|
| <img src="docs/assets/screens/home.png" width="200" alt="Home screen locked to 5G"> | <img src="docs/assets/screens/net.png" width="200" alt="Network page with band choice"> | <img src="docs/assets/screens/share.png" width="200" alt="Share a network by QR code"> | <img src="docs/assets/screens/list.png" width="200" alt="Network list with the QR scan button"> |

## 🚀 Getting started

1. **Setup wizard.** Choose your language, optionally connect [Shizuku](https://shizuku.rikka.app/), allow the permissions, and choose what happens when your band is gone.
2. **Add a network.** Tap **Add network**, pick yours from the list, choose **5G** or **2.4G**, type the password once and tap **Connect**.
3. **Done.** BandLock keeps your phone on that band in the background. If something needs your attention, the 🛠️ **Fix it** button tells you what and fixes it.

> [!NOTE]
> **Why location?** Android only shows Wi-Fi scan results to apps that have location access. BandLock never records where you are.

## ⚙️ How it works

BandLock uses Android's official **Wi-Fi suggestion API** and pins your network to the best access point on the band you chose.

```
            strong AP on your band                  clearly stronger AP on your band
  ┌───────┐ ──────────────────────▶ ┌────────────┐ ────────────────────────────────▶ move (roam)
  │ Start │                         │   LOCKED   │
  └───────┘ ──┐                     │ one access │ ◀──┐
              │ band not around     │   point    │    │ your band is back
              ▼                     └────────────┘    │
        ┌────────────┐  weak / gone / no internet     │
        │  FALLBACK  │ ◀───────────────────────────── ┤
        │ any band*  │ ───────────────────────────────┘
        └────────────┘      * "Never lose Wi-Fi" only. "Keep the lock" waits instead.
```

- A small background service watches Wi-Fi and respects Android's scan limits.
- A safety check runs every 15 minutes in case Android stopped the service.
- With **Shizuku**, BandLock switches access points right away instead of waiting for Android.

## 🔐 Privacy & security

- **No ads, no analytics, no accounts** in the GitHub version (the code in this repository). The Google Play version shows ads (Google AdMob) and has [its own privacy policy](https://nourddinak.github.io/apps-privacy/bandlock.html).
- The app makes three kinds of network request: the speed test (`speed.cloudflare.com`) when you start it, the update check (`api.github.com`), and crash reports (Firebase Crashlytics, since 2.2). The update check and crash reports can both be turned off in Settings.
- **Crash reports** are on by default so problems on new phones get fixed fast. If BandLock crashes, it sends the error, app version, phone maker and model, Android and One UI version. Firebase also receives a random install ID that isn't linked to you. Reports never include Wi-Fi names, BSSIDs, MAC addresses or passwords.
- Wi-Fi passwords are encrypted with a key held in the **Android Keystore** and never leave your phone.

<details>
<summary><b>Permissions and why they're needed</b></summary>

| Permission | Why |
|---|---|
| Location (precise, all the time) | Android requires it to see Wi-Fi networks, including in the background |
| Nearby Wi-Fi devices | To control Wi-Fi |
| Notifications | Lock status and alerts |
| No battery limit | So Android doesn't stop the lock |
| Wi-Fi state / change | Read Wi-Fi info and suggest networks |
| Foreground service, boot | Keep the lock running, also after a restart |
| Internet | **Only** the speed test, the update check and crash reports |

</details>

## ⚠️ Limitations

- **Your own saved network can win.** Android may prefer a network you saved yourself. BandLock spots this and tells you how to fix it.
- **Phone makers differ.** Some Wi-Fi stacks behave differently. With *Never lose Wi-Fi*, BandLock always falls back rather than leave you offline.
- **Switching isn't always instant** without Shizuku. Android picks the new access point in its own time, usually under a minute.
- Non-root Shizuku stops when the phone restarts. BandLock keeps working without it.
- Enterprise (802.1X) and WEP networks aren't supported. Open, WPA2, WPA3 and WPA2/WPA3 are.

## ❓ FAQ

<details>
<summary><b>How do I force 5 GHz Wi-Fi on Android?</b></summary>

Android has no built-in "5 GHz only" option for networks that use the same name on both bands. BandLock pins your phone to an access point on the band you choose, and falls back if you want it to.
</details>

<details>
<summary><b>Why does my phone keep connecting to 2.4 GHz?</b></summary>

2.4 GHz often shows a stronger signal, so Android picks it even though 5 GHz is much faster. Repeaters that copy your network name make it worse.
</details>

<details>
<summary><b>Why does BandLock need location all the time?</b></summary>

Android groups Wi-Fi scan results (including which access points and bands are nearby) under the **Location** permission, because nearby Wi-Fi networks can theoretically be used to estimate your physical position. BandLock needs location access **All the time** so it can check available Wi-Fi bands and switch back to your preferred band in the background when you roam between access points or when the screen is off.

BandLock does not track or send your GPS location — it only uses Android's Wi-Fi APIs to see nearby access points for the networks you configured.
</details>

<details>
<summary><b>Do I need root?</b></summary>

No. Shizuku is optional and doesn't need root either.
</details>

<details>
<summary><b>Will I lose Wi-Fi if 5 GHz goes down?</b></summary>

Not with **Never lose Wi-Fi** (the default): BandLock lets Android use any band and locks again when yours is back. Pick **Keep the lock** if you'd rather wait for your band.
</details>

<details>
<summary><b>Does it work with mesh Wi-Fi and repeaters?</b></summary>

Yes, that's the main use case. BandLock roams between the access points of the same network on your band.
</details>

<details>
<summary><b>Is it on Google Play?</b></summary>

Yes: [BandLock on Google Play](https://play.google.com/store/apps/details?id=com.nourddinak.bandlock.play). The Google Play version shows ads and has no Shizuku. The APK from GitHub has no ads. They install as separate apps, so use just one.
</details>

<details>
<summary><b>Is BandLock 2 open source?</b></summary>

Yes. The code in this repository is **BandLock 2**, under the [MIT license](LICENSE). The old 1.x code is still there under the [v1.1.0 tag](https://github.com/nourddinak/BandLock/tree/v1.1.0).
</details>

## ⭐ Star history

<a href="https://star-history.com/#nourddinak/BandLock&Date">
  <picture>
    <source media="(prefers-color-scheme: dark)" srcset="https://api.star-history.com/svg?repos=nourddinak/bandlock&type=Date&theme=dark">
    <source media="(prefers-color-scheme: light)" srcset="https://api.star-history.com/svg?repos=nourddinak/bandlock&type=Date">
    <img alt="Star history chart" src="https://api.star-history.com/svg?repos=nourddinak/bandlock&type=Date" width="600">
  </picture>
</a>

If BandLock made your Wi-Fi faster, a ⭐ helps others find it.

## 🛠️ Build from source

```bash
git clone https://github.com/nourddinak/BandLock.git
cd BandLock
./gradlew testDebugUnitTest assembleDebug
```

Needs JDK 17+ and the Android SDK (compileSdk 36). The APK lands in `app/build/outputs/apk/debug/`.

- **Signing:** your build is signed with your own key, so it can't install over the official app. Uninstall that one first (this also removes the networks you added in it).
- **Crash reports:** your build sends none. They only work with a Firebase config file (`app/google-services.json`), which isn't in this repository.

**Tech:** Kotlin · Jetpack Compose · Material 3 · WorkManager · minSdk 29 · targetSdk 36.

## 🤝 Contributing

Bug reports and test results from different phone brands are very welcome. Include your phone model, Android version and what happened. Please **never post passwords, BSSIDs or MAC addresses** in issues.

### 🔧 Want to work on BandLock?

Pull requests are welcome: features, fixes, translations, design or testing. For a bigger change, [open an issue](https://github.com/nourddinak/BandLock/issues) first so we can agree on it.

- The band decisions are in `app/src/main/java/com/nourddinak/bandlock/core/`, plain Kotlin with unit tests. Run them with `./gradlew testDebugUnitTest`.
- Translations are in `app/src/main/res/values-*/strings.xml`.

### 👥 Contributors

Thanks to everyone who helps make BandLock better.

<a href="https://github.com/nourddinak/BandLock/graphs/contributors">
  <img src="https://contrib.rocks/image?repo=nourddinak/BandLock" alt="Contributors">
</a>

## 📄 License

[MIT](LICENSE) © BandLock contributors

<sub>Keywords: force 5GHz Wi-Fi Android · 5 GHz only · prefer 5GHz · disable 2.4GHz · Wi-Fi band lock · BSSID lock · Wi-Fi band selection · repeater · mesh · Shizuku · open source Android Wi-Fi tool</sub>
