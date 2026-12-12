<div align="center">

<img src="../assets/logo.svg" width="112" height="112" alt="BandLock">

# BandLock

**Mantieni il tuo Android sul Wi-Fi veloce a 5 GHz (e 6 GHz).**
Impedisce ad Android di passare a un lento punto di accesso a 2,4 GHz con lo stesso nome di rete.

[**Scarica l'APK**](https://github.com/nourddinak/BandLock/releases/latest/download/BandLock.apk) · [Versione completa in inglese](../../README.md)

🌍 [English](../../README.md) · [Español](README.es.md) · [Français](README.fr.md) · [Deutsch](README.de.md) · [Português](README.pt-BR.md) · [Italiano](README.it.md) · [Русский](README.ru.md) · [العربية](README.ar.md) · [中文](README.zh-CN.md) · [日本語](README.ja.md) · [한국어](README.ko.md) · [हिन्दी](README.hi.md) · [Türkçe](README.tr.md) · [Bahasa Indonesia](README.id.md)

</div>

> [!NOTE]
> **📱 Versione per iPhone: ci stiamo lavorando.** BandLock per iPhone è in sviluppo.
> **🔓 Codice sorgente di BandLock 2: in arrivo.** Sarà pubblicato in questo repository.

<div>

## Il problema

Molti router e ripetitori trasmettono lo stesso nome di rete a 2,4 GHz e 5 GHz. Android li vede come un'unica rete e spesso sceglie quello a 2,4 GHz, molto più lento. Sul telefono di prova: ~2 Mbit/s a 2,4 GHz contro ~203 Mbit/s a 5 GHz con BandLock.

## Funzioni

- Blocca il telefono sul punto di accesso a 5/6 GHz più forte delle reti scelte.
- Roaming intelligente tra router e ripetitori (solo se un altro è migliore di ≥ 8 dB).
- Ripiego sicuro: senza 5 GHz utilizzabile Android si connette normalmente e BandLock riblocca quando il 5 GHz torna.
- Più reti, selettore con banda, canale, segnale e BSSID, test di velocità, riquadro Impostazioni rapide e modalità automatica dopo il riavvio.
- Shizuku opzionale per il passaggio istantaneo.

## Installazione

1. Scarica BandLock.apk dall'ultima release.
2. Aprilo e consenti l'installazione.
3. Apri BandLock e segui la configurazione in 5 passi.

Richiede Android 11 o successivo. [https://github.com/nourddinak/BandLock/releases/latest](https://github.com/nourddinak/BandLock/releases/latest)

## Privacy

Niente pubblicità, niente analisi, niente account. L'app usa internet solo per il test di velocità che avvii tu, il controllo degli aggiornamenti (GitHub) e le segnalazioni di arresti (Firebase Crashlytics): se BandLock si arresta, vengono inviati solo l'errore, il modello del telefono e la versione di Android, mai nomi Wi-Fi, indirizzi MAC o password. Firebase riceve anche un ID di installazione casuale, non collegato a te. Le segnalazioni si possono disattivare nelle Impostazioni. La password Wi-Fi è cifrata con l'Android Keystore e non lascia mai il telefono.

## Limiti

Se Android preferisce la tua copia salvata della rete, BandLock ti chiede di dimenticarla una volta. Scegli la posizione “Mentre usi l'app” (“Solo questa volta” interrompe il blocco).

---

Licenza MIT — open source.

</div>
