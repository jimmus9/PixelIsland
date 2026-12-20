# Pixel Island

Dynamic Island nativa para **Google Pixel** construida con **Kotlin**, **Jetpack Compose** y **Material 3 Expressive (Material You)**, sin root y optimizada por eventos.

## Descarga directa (Android 13+)

- **[Descargar APK v1.0.0 (2.37 MB)](https://github.com/jimmus9/PixelIsland/releases/latest/download/PixelIsland-v1.0.0-release.apk)**
- [Ver página del último Release](https://github.com/jimmus9/PixelIsland/releases/latest)

## Características principales

- **Estética Material 3 Expressive (Material You)** en la app **y** en la isla:
  - En modo **minimizado**: cápsula negro puro (`#000000`) centrada en el *punch-hole* de la cámara con íconos y ondas en el color de acentuación del sistema.
  - En modo **maximizado**: silueta líquida que nace de la cámara y despliega la tarjeta **por debajo de la barra de estado** (sin tapar el reloj ni batería/señal), con degradado *Frosted Translúcido* al **76%** adaptado en vivo al **Modo Claro / Oscuro** y paleta de tu Pixel.
- **Música y multimedia**: carátula real a la izquierda, ondas animadas en el acento del Pixel, barra de progreso ondulada (*squiggly*) y botón Play/Pause que muta con física de resorte. Ignora apps abiertas sin reproducir y se oculta sola tras 10 s en pausa.
- **Llamadas y videollamadas**: soporte para Teléfono, WhatsApp, Google Meet, Zoom, Teams y Discord con cronómetro en vivo y controles rápidos.
- **Indicador de carga y conexión Bluetooth**: 100% por eventos (sin polling), captura y caché local de fotos reales de Fast Pair y clasificador inteligente de 11 categorías de hardware.
- **Notificaciones inteligentes (opcional)**: desactivadas por defecto para no chocar con las notificaciones nativas del Pixel.
- **Animaciones y eficiencia**: emerge y se retrae hacia la cámara frontal, se contrae sola tras **2.5 s** de inactividad o al instante al abrir la app, se oculta en horizontal y queda en `View.GONE` cuando está inactiva.
- **Calibración en vivo**: sliders de opacidad (`65%–98%`), posición X/Y, altura (predeterminada **41 dp**) y curvatura.

## Cómo instalarla y activarla en tu Pixel

1. Descarga e instala [`PixelIsland-v1.0.0-release.apk`](https://github.com/jimmus9/PixelIsland/releases/latest/download/PixelIsland-v1.0.0-release.apk) (permite "Instalar apps desconocidas" si el navegador lo pide).
2. Abre **Pixel Island** y activa los permisos:
   - **Servicio de Accesibilidad** → *Pixel Island Overlay*
     > *(Si Android muestra "Ajuste restringido", ve a **Ajustes → Apps → Pixel Island → menú `⋮` → Permitir ajustes restringidos** y vuelve a activarlo.)*
   - **Acceso a Notificaciones** → *Pixel Island Notificaciones y Multimedia*
   - **Dispositivos cercanos** *(opcional)* → para mostrar nombre, ícono exacto y batería de tus dispositivos Bluetooth.
3. Usa la sección **Probar Isla en vivo** para ajustar opacidad y calibración a tu gusto.

## Compilar desde código fuente

```bash
./gradlew testDebugUnitTest assembleRelease
```

---

*Desarrollado para Google Pixel (probado en Pixel 11 Pro y compatible con Pixel 9 Pro / Android 13+).*
