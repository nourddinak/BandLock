<div align="center">

<img src="../assets/logo.svg" width="112" height="112" alt="BandLock">

# BandLock

**Mantén tu Android en Wi-Fi rápido de 5 GHz (y 6 GHz).**
Evita que Android se conecte a un punto de acceso lento de 2,4 GHz con el mismo nombre de red.

[**Descargar APK**](https://github.com/nourddinak/BandLock/releases/latest/download/BandLock.apk) · [Versión completa en inglés](../../README.md)

<a href="https://play.google.com/store/apps/details?id=com.nourddinak.bandlock.play"><img src="../assets/google-play/es.png" width="210" alt="Disponible en Google Play"></a>

<sub>La versión de Google Play muestra anuncios. El APK de GitHub no tiene anuncios.</sub>

🌍 [English](../../README.md) · [Español](README.es.md) · [Français](README.fr.md) · [Deutsch](README.de.md) · [Português](README.pt-BR.md) · [Italiano](README.it.md) · [Русский](README.ru.md) · [العربية](README.ar.md) · [中文](README.zh-CN.md) · [日本語](README.ja.md) · [한국어](README.ko.md) · [हिन्दी](README.hi.md) · [Türkçe](README.tr.md) · [Bahasa Indonesia](README.id.md)

</div>

> [!NOTE]
> **📱 Versión para iPhone: estamos trabajando en ella.** BandLock para iPhone está en desarrollo.
> **🔓 BandLock 2 ya es de código abierto.** Todo el código está en este repositorio.

<div>

## El problema

Muchos routers y repetidores emiten el mismo nombre de red en 2,4 GHz y 5 GHz. Android los ve como una sola red y a menudo elige el de 2,4 GHz, mucho más lento. En el teléfono de pruebas: ~2 Mbit/s en 2,4 GHz frente a ~203 Mbit/s en 5 GHz con BandLock.

## Funciones

- Fija el teléfono al punto de acceso de 5/6 GHz más fuerte de las redes que elijas.
- Itinerancia inteligente entre router y repetidores (solo si otro es ≥ 8 dB mejor).
- Respaldo seguro: si no hay 5 GHz utilizable, Android se conecta normalmente y BandLock vuelve a fijar cuando regresa.
- Varias redes, selector con banda, canal, señal y BSSID, prueba de velocidad, mosaico de Ajustes rápidos y modo automático tras reiniciar.
- Shizuku opcional para cambiar al instante.

## Instalación

1. Descarga BandLock.apk desde la última versión.
2. Ábrelo y permite la instalación.
3. Abre BandLock y sigue la configuración de 5 pasos.

Requiere Android 11 o superior. [https://github.com/nourddinak/BandLock/releases/latest](https://github.com/nourddinak/BandLock/releases/latest)

## Privacidad

Sin anuncios, sin analíticas, sin cuentas. La app solo usa internet para la prueba de velocidad que tú inicias, la búsqueda de actualizaciones (GitHub) y los informes de errores (Firebase Crashlytics): si BandLock falla, solo se envían el error, el modelo del teléfono y la versión de Android, nunca nombres de Wi-Fi, MAC ni contraseñas. Firebase también recibe un ID de instalación aleatorio que no está vinculado a ti. Los informes se pueden desactivar en Ajustes. La contraseña Wi-Fi se cifra con el Android Keystore y nunca sale del teléfono.

## Limitaciones

Si Android prefiere tu propia copia guardada de la red, BandLock te pedirá olvidarla una vez. Elige el permiso de ubicación «Mientras se usa la app» («Solo esta vez» detiene el bloqueo).

---

Licencia MIT — código abierto.

</div>
