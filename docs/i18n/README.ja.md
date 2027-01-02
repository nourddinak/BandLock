<div align="center">

<img src="../assets/logo.svg" width="112" height="112" alt="BandLock">

# BandLock

**Android を高速な 5 GHz（と 6 GHz）Wi-Fi に保ちます。**
同じネットワーク名の遅い 2.4 GHz アクセスポイントへ Android が切り替わるのを防ぎます。

[**APK をダウンロード**](https://github.com/nourddinak/BandLock/releases/latest/download/BandLock.apk) · [英語の完全版](../../README.md)

<a href="https://play.google.com/store/apps/details?id=com.nourddinak.bandlock.play"><img src="../assets/google-play/ja.png" width="210" alt="Google Play で手に入れよう"></a>

<sub>Google Play 版には広告が表示されます。GitHub の APK に広告はありません。</sub>

🌍 [English](../../README.md) · [Español](README.es.md) · [Français](README.fr.md) · [Deutsch](README.de.md) · [Português](README.pt-BR.md) · [Italiano](README.it.md) · [Русский](README.ru.md) · [العربية](README.ar.md) · [中文](README.zh-CN.md) · [日本語](README.ja.md) · [한국어](README.ko.md) · [हिन्दी](README.hi.md) · [Türkçe](README.tr.md) · [Bahasa Indonesia](README.id.md)

</div>

> [!NOTE]
> **📱 iPhone 版：開発中です。** iPhone 版 BandLock を制作中です。
> **🔓 BandLock 2 がオープンソースになりました。** すべてのコードはこのリポジトリにあります。

<div>

## 問題

多くのルーターや中継器は 2.4 GHz と 5 GHz で同じネットワーク名を使います。Android はそれを 1 つのネットワークとみなし、はるかに遅い 2.4 GHz を選ぶことがよくあります。テスト端末では 2.4 GHz で約 2 Mbit/s、BandLock で 5 GHz に固定すると約 203 Mbit/s でした。

## 機能

- 選んだネットワークで最も強い 5/6 GHz アクセスポイントに固定します。
- ルーターと中継器の間でスマートにローミング（8 dB 以上強い場合のみ）。
- 安全なフォールバック：使える 5 GHz がなければ Android が通常どおり接続し、5 GHz が戻ると自動で再固定します。
- 複数ネットワーク、バンド・チャンネル・信号・BSSID 表示の選択画面、速度テスト、クイック設定タイル、再起動後の自動モード。
- 即時切り替えのための Shizuku（任意）。

## インストール

1. 最新リリースから BandLock.apk をダウンロード。
2. 開いてインストールを許可。
3. BandLock を開き、5 ステップの設定に従う。

Android 11 以降が必要です。 [https://github.com/nourddinak/BandLock/releases/latest](https://github.com/nourddinak/BandLock/releases/latest)

## プライバシー

広告なし、解析なし、アカウントなし。インターネットを使うのは、あなたが開始する速度テスト、アップデート確認（GitHub）、クラッシュレポート（Firebase Crashlytics）だけです。BandLock がクラッシュした場合、送信されるのはエラー、機種名、Android バージョンのみで、Wi-Fi 名、MAC アドレス、パスワードは送信されません。Firebase はあなたと結び付かないランダムなインストール ID も受け取ります。レポートは設定でオフにできます。Wi-Fi パスワードは Android Keystore で暗号化され、端末から出ることはありません。

## 制限

Android が自分で保存したネットワークを優先する場合、BandLock は一度だけその削除をお願いします。位置情報は「アプリの使用中のみ」を選んでください（「今回のみ」ではロックが止まります）。

---

MIT ライセンス — オープンソース。

</div>
