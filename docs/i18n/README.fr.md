<div align="center">

<img src="../assets/logo.svg" width="112" height="112" alt="BandLock">

# BandLock

**Gardez votre Android sur un Wi-Fi rapide en 5 GHz (et 6 GHz).**
Empêche Android de basculer vers un point d'accès 2,4 GHz lent portant le même nom de réseau.

[**Télécharger l'APK**](https://github.com/nourddinak/BandLock/releases/latest/download/BandLock.apk) · [Version complète en anglais](../../README.md)

<a href="https://play.google.com/store/apps/details?id=com.nourddinak.bandlock.play"><img src="../assets/google-play/fr.png" width="210" alt="Disponible sur Google Play"></a>

<sub>La version Google Play affiche des publicités. L'APK de GitHub n'en a pas.</sub>

🌍 [English](../../README.md) · [Español](README.es.md) · [Français](README.fr.md) · [Deutsch](README.de.md) · [Português](README.pt-BR.md) · [Italiano](README.it.md) · [Русский](README.ru.md) · [العربية](README.ar.md) · [中文](README.zh-CN.md) · [日本語](README.ja.md) · [한국어](README.ko.md) · [हिन्दी](README.hi.md) · [Türkçe](README.tr.md) · [Bahasa Indonesia](README.id.md)

</div>

> [!NOTE]
> **📱 Version iPhone : on y travaille.** BandLock pour iPhone est en cours de développement.
> **🔓 BandLock 2 est maintenant open source.** Tout le code est dans ce dépôt.

<div>

## Le problème

Beaucoup de box et de répéteurs diffusent le même nom de réseau en 2,4 GHz et en 5 GHz. Android les voit comme un seul réseau et choisit souvent le 2,4 GHz, bien plus lent. Sur le téléphone de test : ~2 Mbit/s en 2,4 GHz contre ~203 Mbit/s en 5 GHz avec BandLock.

## Fonctionnalités

- Verrouille le téléphone sur le point d'accès 5/6 GHz le plus fort des réseaux choisis.
- Itinérance intelligente entre box et répéteurs (seulement si un autre est meilleur de ≥ 8 dB).
- Repli sûr : sans 5 GHz utilisable, Android se connecte normalement, puis BandLock reverrouille dès que le 5 GHz revient.
- Plusieurs réseaux, sélecteur avec bande, canal, signal et BSSID, test de débit, tuile de réglages rapides et mode auto après redémarrage.
- Shizuku en option pour un changement instantané.

## Installation

1. Téléchargez BandLock.apk depuis la dernière version.
2. Ouvrez-le et autorisez l'installation.
3. Lancez BandLock et suivez la configuration en 5 étapes.

Nécessite Android 11 ou plus récent. [https://github.com/nourddinak/BandLock/releases/latest](https://github.com/nourddinak/BandLock/releases/latest)

## Confidentialité

Pas de pub, pas de statistiques, pas de compte. L'app n'utilise internet que pour le test de débit que vous lancez, la vérification des mises à jour (GitHub) et les rapports de plantage (Firebase Crashlytics) : si BandLock plante, seuls l'erreur, le modèle du téléphone et la version d'Android sont envoyés, jamais les noms Wi-Fi, adresses MAC ou mots de passe. Firebase reçoit aussi un identifiant d'installation aléatoire, non lié à vous. Les rapports peuvent être désactivés dans les Réglages. Le mot de passe Wi-Fi est chiffré avec l'Android Keystore et ne quitte jamais le téléphone.

## Limites

Si Android préfère votre propre copie enregistrée du réseau, BandLock vous demandera de l'oublier une fois. Choisissez la localisation « Pendant l'utilisation de l'appli » (« Cette fois seulement » arrête le verrouillage).

---

Licence MIT — open source.

</div>
