<div align="center">

<img src="../assets/logo.svg" width="112" height="112" alt="BandLock">

# BandLock

**Jaga Android tetap di Wi-Fi 5 GHz (dan 6 GHz) yang cepat.**
Mencegah Android pindah ke titik akses 2,4 GHz yang lambat dengan nama jaringan yang sama.

[**Unduh APK**](https://github.com/nourddinak/BandLock/releases/latest/download/BandLock.apk) · [Versi lengkap bahasa Inggris](../../README.md)

<a href="https://play.google.com/store/apps/details?id=com.nourddinak.bandlock.play"><img src="../assets/google-play/id.png" width="210" alt="Dapatkan di Google Play"></a>

<sub>Versi Google Play menampilkan iklan. APK dari GitHub tanpa iklan.</sub>

🌍 [English](../../README.md) · [Español](README.es.md) · [Français](README.fr.md) · [Deutsch](README.de.md) · [Português](README.pt-BR.md) · [Italiano](README.it.md) · [Русский](README.ru.md) · [العربية](README.ar.md) · [中文](README.zh-CN.md) · [日本語](README.ja.md) · [한국어](README.ko.md) · [हिन्दी](README.hi.md) · [Türkçe](README.tr.md) · [Bahasa Indonesia](README.id.md)

</div>

> [!NOTE]
> **📱 Versi iPhone: sedang kami kerjakan.** BandLock untuk iPhone sedang dikembangkan.
> **🔓 BandLock 2 kini sumber terbuka.** Seluruh kodenya ada di repositori ini.

<div>

## Masalahnya

Banyak router dan repeater memancarkan nama jaringan yang sama di 2,4 GHz dan 5 GHz. Android menganggapnya satu jaringan dan sering memilih 2,4 GHz yang jauh lebih lambat. Di ponsel uji: ~2 Mbit/s di 2,4 GHz versus ~203 Mbit/s di 5 GHz dengan BandLock.

## Fitur

- Mengunci ponsel ke titik akses 5/6 GHz terkuat dari jaringan pilihan Anda.
- Roaming pintar antara router dan repeater (hanya jika yang lain ≥ 8 dB lebih baik).
- Cadangan aman: tanpa 5 GHz yang layak, Android terhubung seperti biasa, lalu BandLock mengunci lagi saat 5 GHz kembali.
- Banyak jaringan, pemilih dengan pita, kanal, sinyal dan BSSID, tes kecepatan, ubin Setelan Cepat, dan mode otomatis setelah reboot.
- Shizuku opsional untuk perpindahan instan.

## Instalasi

1. Unduh BandLock.apk dari rilis terbaru.
2. Buka dan izinkan instalasi.
3. Buka BandLock dan ikuti penyiapan 5 langkah.

Memerlukan Android 11 atau lebih baru. [https://github.com/nourddinak/BandLock/releases/latest](https://github.com/nourddinak/BandLock/releases/latest)

## Privasi

Tanpa iklan, analitik, atau akun. Aplikasi hanya memakai internet untuk tes kecepatan yang Anda mulai, pemeriksaan pembaruan (GitHub), dan laporan error (Firebase Crashlytics): jika BandLock error, hanya pesan error, model ponsel, dan versi Android yang dikirim, tidak pernah nama Wi-Fi, MAC, atau kata sandi. Firebase juga menerima ID instalasi acak yang tidak terkait dengan Anda. Laporan bisa dimatikan di Pengaturan. Kata sandi Wi-Fi dienkripsi dengan Android Keystore dan tidak pernah keluar dari ponsel.

## Batasan

Jika Android lebih memilih salinan jaringan yang Anda simpan sendiri, BandLock akan meminta Anda melupakannya sekali. Pilih izin lokasi "Saat aplikasi digunakan" ("Hanya kali ini" menghentikan kunci).

---

Lisensi MIT — sumber terbuka.

</div>
