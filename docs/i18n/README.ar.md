<div align="center" dir="rtl">

<img src="../assets/logo.svg" width="112" height="112" alt="BandLock">

# BandLock

**أبقِ هاتف أندرويد على شبكة Wi-Fi سريعة بتردد 5 غيغاهرتز (و6 غيغاهرتز).**
يمنع أندرويد من الانتقال إلى نقطة وصول بطيئة بتردد 2.4 غيغاهرتز تحمل اسم الشبكة نفسه.

[**تنزيل APK**](https://github.com/nourddinak/BandLock/releases/latest/download/BandLock.apk) · [النسخة الإنجليزية الكاملة](../../README.md)

<a href="https://play.google.com/store/apps/details?id=com.nourddinak.bandlock.play"><img src="../assets/google-play/ar.png" width="240" alt="احصل عليه من Google Play"></a>

<sub>نسخة Google Play تعرض إعلانات. ملف APK من GitHub بلا إعلانات.</sub>

🌍 [English](../../README.md) · [Español](README.es.md) · [Français](README.fr.md) · [Deutsch](README.de.md) · [Português](README.pt-BR.md) · [Italiano](README.it.md) · [Русский](README.ru.md) · [العربية](README.ar.md) · [中文](README.zh-CN.md) · [日本語](README.ja.md) · [한국어](README.ko.md) · [हिन्दी](README.hi.md) · [Türkçe](README.tr.md) · [Bahasa Indonesia](README.id.md)

</div>

> [!NOTE]
> **📱 نسخة iPhone: نعمل عليها.** تطبيق BandLock لأجهزة iPhone قيد التطوير.
> **🔓 BandLock 2 أصبح مفتوح المصدر.** الشيفرة كاملة في هذا المستودع.

<div dir="rtl">

## المشكلة

كثير من أجهزة الراوتر والمقوّيات تبث اسم الشبكة نفسه على 2.4 و5 غيغاهرتز. يرى أندرويد شبكة واحدة وغالبًا يختار 2.4 غيغاهرتز الأبطأ بكثير. على هاتف الاختبار: نحو 2 ميغابت/ث على 2.4 غيغاهرتز مقابل نحو 203 ميغابت/ث على 5 غيغاهرتز مع BandLock.

## المزايا

- يثبّت الهاتف على أقوى نقطة وصول 5/6 غيغاهرتز في الشبكات التي تختارها.
- تنقّل ذكي بين الراوتر والمقوّيات (فقط إذا كانت نقطة أخرى أقوى بـ 8 ديسيبل أو أكثر).
- رجوع آمن: إذا لم يتوفر 5 غيغاهرتز صالح يتصل أندرويد بشكل طبيعي، ثم يعيد BandLock التثبيت عند عودته.
- عدة شبكات، قائمة بالنطاق والقناة والإشارة وBSSID، اختبار سرعة، بلاطة إعدادات سريعة ووضع تلقائي بعد إعادة التشغيل.
- دعم اختياري لـ Shizuku للتبديل الفوري.

## التثبيت

1. نزّل BandLock.apk من أحدث إصدار.
2. افتحه واسمح بالتثبيت.
3. افتح BandLock واتبع الإعداد المكوّن من 5 خطوات.

يتطلب أندرويد 11 أو أحدث. [https://github.com/nourddinak/BandLock/releases/latest](https://github.com/nourddinak/BandLock/releases/latest)

## الخصوصية

بلا إعلانات ولا تحليلات ولا حسابات. يتصل التطبيق بالإنترنت فقط لاختبار السرعة الذي تبدأه أنت، وللتحقق من التحديثات (GitHub)، ولإرسال تقارير الأعطال (Firebase Crashlytics): إذا تعطّل BandLock يُرسَل الخطأ وطراز الهاتف وإصدار Android فقط، دون أسماء Wi-Fi أو عناوين MAC أو كلمات مرور. يتلقى Firebase أيضًا معرّف تثبيت عشوائيًا غير مرتبط بك. يمكن إيقاف التقارير من الإعدادات. تُشفَّر كلمة مرور Wi-Fi عبر Android Keystore ولا تغادر الهاتف أبدًا.

## القيود

إذا فضّل أندرويد نسختك المحفوظة من الشبكة، سيطلب منك BandLock حذفها مرة واحدة. اختر إذن الموقع «أثناء استخدام التطبيق» (خيار «هذه المرة فقط» يوقف القفل).

---

رخصة MIT — مفتوح المصدر.

</div>
