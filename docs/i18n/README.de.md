<div align="center">

<img src="../assets/logo.svg" width="112" height="112" alt="BandLock">

# BandLock

**Hält dein Android im schnellen 5-GHz- (und 6-GHz-) WLAN.**
Verhindert, dass Android zu einem langsamen 2,4-GHz-Zugangspunkt mit demselben Netzwerknamen wechselt.

[**APK herunterladen**](https://github.com/nourddinak/BandLock/releases/latest/download/BandLock.apk) · [Vollständige englische Version](../../README.md)

<a href="https://play.google.com/store/apps/details?id=com.nourddinak.bandlock.play"><img src="../assets/google-play/de.png" width="210" alt="Jetzt bei Google Play"></a>

<sub>Die Google-Play-Version zeigt Werbung. Die APK von GitHub ist werbefrei.</sub>

🌍 [English](../../README.md) · [Español](README.es.md) · [Français](README.fr.md) · [Deutsch](README.de.md) · [Português](README.pt-BR.md) · [Italiano](README.it.md) · [Русский](README.ru.md) · [العربية](README.ar.md) · [中文](README.zh-CN.md) · [日本語](README.ja.md) · [한국어](README.ko.md) · [हिन्दी](README.hi.md) · [Türkçe](README.tr.md) · [Bahasa Indonesia](README.id.md)

</div>

> [!NOTE]
> **📱 iPhone-Version: Wir arbeiten daran.** BandLock für iPhone ist in Arbeit.
> **🔓 BandLock 2 ist jetzt Open Source.** Der gesamte Code liegt in diesem Repository.

<div>

## Das Problem

Viele Router und Repeater senden denselben Netzwerknamen auf 2,4 GHz und 5 GHz. Android sieht ein einziges Netz und wählt oft den viel langsameren 2,4-GHz-Zugangspunkt. Auf dem Testgerät: ~2 Mbit/s auf 2,4 GHz gegenüber ~203 Mbit/s auf 5 GHz mit BandLock.

## Funktionen

- Bindet das Handy an den stärksten 5/6-GHz-Zugangspunkt deiner gewählten Netze.
- Intelligentes Roaming zwischen Router und Repeatern (nur bei ≥ 8 dB besserem Signal).
- Sicherer Rückfall: Ohne nutzbares 5 GHz verbindet sich Android normal, BandLock bindet automatisch neu, sobald 5 GHz zurück ist.
- Mehrere Netze, Auswahl mit Band, Kanal, Signal und BSSID, Speedtest, Schnelleinstellungs-Kachel und Auto-Modus nach Neustart.
- Optional Shizuku für sofortiges Umschalten.

## Installation

1. BandLock.apk aus dem neuesten Release herunterladen.
2. Öffnen und Installation erlauben.
3. BandLock öffnen und die 5-Schritte-Einrichtung durchgehen.

Benötigt Android 11 oder neuer. [https://github.com/nourddinak/BandLock/releases/latest](https://github.com/nourddinak/BandLock/releases/latest)

## Datenschutz

Keine Werbung, keine Analyse, kein Konto. Das Internet wird nur für den Speedtest, den du startest, die Update-Prüfung (GitHub) und Absturzberichte (Firebase Crashlytics) genutzt: Stürzt BandLock ab, werden nur der Fehler, das Handymodell und die Android-Version gesendet, nie WLAN-Namen, MAC-Adressen oder Passwörter. Firebase erhält außerdem eine zufällige Installations-ID, die nicht mit dir verknüpft ist. Absturzberichte lassen sich in den Einstellungen abschalten. Das WLAN-Passwort wird mit dem Android Keystore verschlüsselt und verlässt nie das Handy.

## Einschränkungen

Wenn Android deine eigene gespeicherte Kopie des Netzes bevorzugt, bittet BandLock dich einmal, sie zu entfernen. Wähle beim Standort „Während der Nutzung der App“ („Nur dieses Mal“ beendet die Sperre).

---

MIT-Lizenz — Open Source.

</div>
