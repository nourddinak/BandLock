<div align="center">

<img src="../assets/logo.svg" width="112" height="112" alt="BandLock">

# BandLock

**안드로이드를 빠른 5 GHz(및 6 GHz) Wi-Fi에 고정하세요.**
같은 네트워크 이름의 느린 2.4 GHz 액세스 포인트로 안드로이드가 넘어가는 것을 막습니다.

[**APK 다운로드**](https://github.com/nourddinak/BandLock/releases/latest/download/BandLock.apk) · [영어 전체 버전](../../README.md)

<a href="https://play.google.com/store/apps/details?id=com.nourddinak.bandlock.play"><img src="../assets/google-play/ko.png" width="210" alt="Google Play에서 다운로드"></a>

<sub>Google Play 버전에는 광고가 표시됩니다. GitHub APK에는 광고가 없습니다.</sub>

🌍 [English](../../README.md) · [Español](README.es.md) · [Français](README.fr.md) · [Deutsch](README.de.md) · [Português](README.pt-BR.md) · [Italiano](README.it.md) · [Русский](README.ru.md) · [العربية](README.ar.md) · [中文](README.zh-CN.md) · [日本語](README.ja.md) · [한국어](README.ko.md) · [हिन्दी](README.hi.md) · [Türkçe](README.tr.md) · [Bahasa Indonesia](README.id.md)

</div>

> [!NOTE]
> **📱 iPhone 버전: 작업 중입니다.** iPhone용 BandLock을 개발하고 있습니다.
> **🔓 BandLock 2가 이제 오픈 소스입니다.** 전체 코드가 이 저장소에 있습니다.

<div>

## 문제

많은 공유기와 중계기가 2.4 GHz와 5 GHz에서 같은 네트워크 이름을 씁니다. 안드로이드는 이를 하나의 네트워크로 보고 훨씬 느린 2.4 GHz를 자주 고릅니다. 테스트 폰에서 2.4 GHz는 약 2 Mbit/s, BandLock으로 5 GHz에 고정하면 약 203 Mbit/s였습니다.

## 기능

- 선택한 네트워크에서 가장 강한 5/6 GHz 액세스 포인트에 고정합니다.
- 공유기와 중계기 사이 스마트 로밍(다른 쪽이 8 dB 이상 강할 때만).
- 안전한 대체: 쓸 수 있는 5 GHz가 없으면 안드로이드가 평소처럼 연결하고, 5 GHz가 돌아오면 자동으로 다시 고정합니다.
- 여러 네트워크, 대역·채널·신호·BSSID를 보여 주는 선택 화면, 속도 테스트, 빠른 설정 타일, 재부팅 후 자동 모드.
- 즉시 전환을 위한 Shizuku(선택).

## 설치

1. 최신 릴리스에서 BandLock.apk를 받으세요.
2. 파일을 열고 설치를 허용하세요.
3. BandLock을 열고 5단계 설정을 따르세요.

Android 11 이상이 필요합니다. [https://github.com/nourddinak/BandLock/releases/latest](https://github.com/nourddinak/BandLock/releases/latest)

## 개인정보

광고, 분석, 계정이 없습니다. 인터넷은 직접 시작하는 속도 테스트, 업데이트 확인(GitHub), 오류 보고서(Firebase Crashlytics)에만 사용됩니다. BandLock이 멈추면 오류, 휴대폰 모델, Android 버전만 전송되며 Wi-Fi 이름, MAC 주소, 비밀번호는 절대 전송되지 않습니다. Firebase는 사용자와 연결되지 않은 임의의 설치 ID도 받습니다. 보고서는 설정에서 끌 수 있습니다. Wi-Fi 비밀번호는 Android Keystore로 암호화되며 폰 밖으로 나가지 않습니다.

## 제한 사항

안드로이드가 직접 저장한 네트워크를 우선하면 BandLock이 한 번 삭제를 요청합니다. 위치 권한은 '앱 사용 중에만 허용'을 고르세요('이번만 허용'은 잠금을 멈춥니다).

---

MIT 라이선스 — 오픈 소스.

</div>
