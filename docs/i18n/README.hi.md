<div align="center">

<img src="../assets/logo.svg" width="112" height="112" alt="BandLock">

# BandLock

**अपने Android को तेज़ 5 GHz (और 6 GHz) Wi-Fi पर रखें।**
Android को उसी नेटवर्क नाम वाले धीमे 2.4 GHz एक्सेस पॉइंट पर जाने से रोकता है।

[**APK डाउनलोड करें**](https://github.com/nourddinak/BandLock/releases/latest/download/BandLock.apk) · [पूरा अंग्रेज़ी संस्करण](../../README.md)

<a href="https://play.google.com/store/apps/details?id=com.nourddinak.bandlock.play"><img src="../assets/google-play/hi.png" width="210" alt="इसे Google Play पर पाएं"></a>

<sub>Google Play वाले संस्करण में विज्ञापन हैं। GitHub के APK में विज्ञापन नहीं हैं।</sub>

🌍 [English](../../README.md) · [Español](README.es.md) · [Français](README.fr.md) · [Deutsch](README.de.md) · [Português](README.pt-BR.md) · [Italiano](README.it.md) · [Русский](README.ru.md) · [العربية](README.ar.md) · [中文](README.zh-CN.md) · [日本語](README.ja.md) · [한국어](README.ko.md) · [हिन्दी](README.hi.md) · [Türkçe](README.tr.md) · [Bahasa Indonesia](README.id.md)

</div>

> [!NOTE]
> **📱 iPhone वर्ज़न: हम इस पर काम कर रहे हैं।** iPhone के लिए BandLock बन रहा है।
> **🔓 BandLock 2 अब ओपन सोर्स है।** पूरा कोड इसी रिपॉज़िटरी में है।

<div>

## समस्या

कई राउटर और रिपीटर 2.4 GHz और 5 GHz पर एक ही नेटवर्क नाम भेजते हैं। Android इन्हें एक नेटवर्क मानता है और अक्सर बहुत धीमा 2.4 GHz चुन लेता है। टेस्ट फ़ोन पर: 2.4 GHz पर ~2 Mbit/s, BandLock से 5 GHz पर ~203 Mbit/s।

## सुविधाएँ

- आपके चुने नेटवर्क के सबसे मज़बूत 5/6 GHz एक्सेस पॉइंट पर फ़ोन को लॉक करता है।
- राउटर और रिपीटर के बीच स्मार्ट रोमिंग (केवल तब जब दूसरा ≥ 8 dB बेहतर हो)।
- सुरक्षित फ़ॉलबैक: इस्तेमाल लायक 5 GHz न हो तो Android सामान्य रूप से जुड़ता है, और 5 GHz लौटने पर BandLock फिर से लॉक करता है।
- कई नेटवर्क, बैंड/चैनल/सिग्नल/BSSID वाला पिकर, स्पीड टेस्ट, क्विक सेटिंग्स टाइल और रीबूट के बाद ऑटो मोड।
- तुरंत बदलने के लिए वैकल्पिक Shizuku।

## इंस्टॉल

1. नवीनतम रिलीज़ से BandLock.apk डाउनलोड करें।
2. इसे खोलें और इंस्टॉल की अनुमति दें।
3. BandLock खोलें और 5 चरणों का सेटअप पूरा करें।

Android 11 या नया ज़रूरी है। [https://github.com/nourddinak/BandLock/releases/latest](https://github.com/nourddinak/BandLock/releases/latest)

## गोपनीयता

कोई विज्ञापन, एनालिटिक्स या खाता नहीं। ऐप इंटरनेट का उपयोग केवल आपके द्वारा चलाए गए स्पीड टेस्ट, अपडेट जाँच (GitHub) और क्रैश रिपोर्ट (Firebase Crashlytics) के लिए करता है: BandLock क्रैश होने पर केवल त्रुटि, फ़ोन मॉडल और Android संस्करण भेजा जाता है, Wi-Fi नाम, MAC या पासवर्ड कभी नहीं। Firebase को एक रैंडम इंस्टॉल ID भी मिलती है, जो आपसे जुड़ी नहीं है। क्रैश रिपोर्ट सेटिंग्स में बंद की जा सकती है। Wi-Fi पासवर्ड Android Keystore से एन्क्रिप्ट होता है और फ़ोन से बाहर नहीं जाता।

## सीमाएँ

अगर Android आपकी खुद सेव की गई नेटवर्क कॉपी को प्राथमिकता देता है, तो BandLock एक बार उसे भूलने को कहेगा। लोकेशन अनुमति में "ऐप इस्तेमाल करते समय" चुनें ("सिर्फ़ इस बार" लॉक रोक देता है)।

---

MIT लाइसेंस — ओपन सोर्स।

</div>
