<div align="center">

<img src="../assets/logo.svg" width="112" height="112" alt="BandLock">

# BandLock

**让你的安卓手机保持在高速 5 GHz（及 6 GHz）Wi-Fi 上。**
防止安卓切换到同名但很慢的 2.4 GHz 接入点。

[**下载 APK**](https://github.com/nourddinak/BandLock/releases/latest/download/BandLock.apk) · [完整英文版](../../README.md)

<a href="https://play.google.com/store/apps/details?id=com.nourddinak.bandlock.play"><img src="../assets/google-play/zh-cn.png" width="210" alt="去 Google Play 商店下载"></a>

<sub>Google Play 版本含有广告。GitHub 上的 APK 没有广告。</sub>

🌍 [English](../../README.md) · [Español](README.es.md) · [Français](README.fr.md) · [Deutsch](README.de.md) · [Português](README.pt-BR.md) · [Italiano](README.it.md) · [Русский](README.ru.md) · [العربية](README.ar.md) · [中文](README.zh-CN.md) · [日本語](README.ja.md) · [한국어](README.ko.md) · [हिन्दी](README.hi.md) · [Türkçe](README.tr.md) · [Bahasa Indonesia](README.id.md)

</div>

> [!NOTE]
> **📱 iPhone 版：正在开发中。** BandLock iPhone 版正在制作。
> **🔓 BandLock 2 现已开源。** 全部代码都在这个仓库中。

<div>

## 问题

很多路由器和中继器在 2.4 GHz 和 5 GHz 上使用同一个网络名称。安卓把它们当成一个网络，经常选中慢得多的 2.4 GHz。在测试手机上：2.4 GHz 约 2 Mbit/s，使用 BandLock 锁定 5 GHz 后约 203 Mbit/s。

## 功能

- 把手机固定到所选网络中信号最强的 5/6 GHz 接入点。
- 在路由器和中继器之间智能漫游（仅当另一个强 ≥ 8 dB 时）。
- 安全回退：没有可用的 5 GHz 时安卓正常连接，5 GHz 恢复后 BandLock 自动重新锁定。
- 支持多个网络、显示频段/信道/信号/BSSID 的选择器、测速、快捷设置磁贴，以及重启后自动恢复。
- 可选 Shizuku，实现即时切换。

## 安装

1. 从最新版本下载 BandLock.apk。
2. 打开并允许安装。
3. 打开 BandLock，按 5 步完成设置。

需要 Android 11 或更高版本。 [https://github.com/nourddinak/BandLock/releases/latest](https://github.com/nourddinak/BandLock/releases/latest)

## 隐私

无广告、无统计、无账号。应用只在三种情况下联网：你手动启动的测速、检查更新（GitHub）和崩溃报告（Firebase Crashlytics）。BandLock 崩溃时只发送错误信息、手机型号和 Android 版本，绝不发送 Wi-Fi 名称、MAC 地址或密码。Firebase 还会收到一个与你无关的随机安装 ID。崩溃报告可在设置中关闭。Wi-Fi 密码使用 Android Keystore 加密，绝不离开手机。

## 限制

如果安卓优先使用你自己保存的网络，BandLock 会请你删除一次。位置权限请选择“仅在使用该应用时允许”（“仅限这一次”会让锁定停止）。

---

MIT 许可证 — 开源。

</div>
