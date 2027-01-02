<div align="center">

<img src="../assets/logo.svg" width="112" height="112" alt="BandLock">

# BandLock

**Android'inizi hızlı 5 GHz (ve 6 GHz) Wi-Fi'da tutun.**
Android'in aynı ağ adına sahip yavaş bir 2,4 GHz erişim noktasına geçmesini engeller.

[**APK'yı indir**](https://github.com/nourddinak/BandLock/releases/latest/download/BandLock.apk) · [Tam İngilizce sürüm](../../README.md)

<a href="https://play.google.com/store/apps/details?id=com.nourddinak.bandlock.play"><img src="../assets/google-play/tr.png" width="210" alt="Google Play'den indirin"></a>

<sub>Google Play sürümü reklam gösterir. GitHub'daki APK reklamsızdır.</sub>

🌍 [English](../../README.md) · [Español](README.es.md) · [Français](README.fr.md) · [Deutsch](README.de.md) · [Português](README.pt-BR.md) · [Italiano](README.it.md) · [Русский](README.ru.md) · [العربية](README.ar.md) · [中文](README.zh-CN.md) · [日本語](README.ja.md) · [한국어](README.ko.md) · [हिन्दी](README.hi.md) · [Türkçe](README.tr.md) · [Bahasa Indonesia](README.id.md)

</div>

> [!NOTE]
> **📱 iPhone sürümü: üzerinde çalışıyoruz.** iPhone için BandLock geliştiriliyor.
> **🔓 BandLock 2 artık açık kaynak.** Kodun tamamı bu depoda.

<div>

## Sorun

Birçok modem ve tekrarlayıcı 2,4 GHz ve 5 GHz'te aynı ağ adını yayınlar. Android bunları tek ağ sayar ve çoğu zaman çok daha yavaş olan 2,4 GHz'i seçer. Test telefonunda: 2,4 GHz'te ~2 Mbit/s, BandLock ile 5 GHz'te ~203 Mbit/s.

## Özellikler

- Telefonu seçtiğiniz ağların en güçlü 5/6 GHz erişim noktasına sabitler.
- Modem ve tekrarlayıcılar arasında akıllı dolaşım (yalnızca diğeri ≥ 8 dB daha iyiyse).
- Güvenli geri dönüş: kullanılabilir 5 GHz yoksa Android normal bağlanır, 5 GHz geri gelince BandLock yeniden sabitler.
- Birden çok ağ; bant, kanal, sinyal ve BSSID gösteren seçici; hız testi; Hızlı Ayarlar kutucuğu ve yeniden başlatma sonrası otomatik mod.
- Anında geçiş için isteğe bağlı Shizuku.

## Kurulum

1. Son sürümden BandLock.apk'yı indirin.
2. Açın ve kuruluma izin verin.
3. BandLock'u açın ve 5 adımlı kurulumu izleyin.

Android 11 veya üzeri gerekir. [https://github.com/nourddinak/BandLock/releases/latest](https://github.com/nourddinak/BandLock/releases/latest)

## Gizlilik

Reklam, analiz veya hesap yok. Uygulama interneti yalnızca sizin başlattığınız hız testi, güncelleme kontrolü (GitHub) ve çökme raporları (Firebase Crashlytics) için kullanır: BandLock çökerse yalnızca hata, telefon modeli ve Android sürümü gönderilir; Wi-Fi adları, MAC adresleri veya şifreler asla gönderilmez. Firebase ayrıca sizinle ilişkilendirilmeyen rastgele bir kurulum kimliği alır. Raporlar Ayarlar'dan kapatılabilir. Wi-Fi şifresi Android Keystore ile şifrelenir ve telefondan asla çıkmaz.

## Sınırlamalar

Android kendi kaydettiğiniz ağı tercih ederse BandLock bir kez onu unutmanızı ister. Konum izninde "Uygulamayı kullanırken"i seçin ("Yalnızca bu sefer" kilidi durdurur).

---

MIT lisansı — açık kaynak.

</div>
