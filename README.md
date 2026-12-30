# HYPRTV

Un inicio para Android TV con aire de escritorio Hyprland: violeta, carbón y melocotón, con salvapantallas y un panel en el control remoto. Sin root y sin flashear nada.

![Inicio](docs/inicio.jpg)

| Aplicaciones | Ajustes del inicio |
|---|---|
| ![Biblioteca de aplicaciones](docs/aplicaciones.jpg) | ![Ajustes](docs/ajustes.jpg) |

![Salvapantallas](docs/salvapantallas.jpg)

*El salvapantallas es una captura del TV. Las otras tres se generaron en un navegador con datos de ejemplo. Los dibujos son de relleno: pon los tuyos (ver [Personalizar](#personalizar)).*

## Qué hace

- **Inicio**: reloj, clima, tus apps favoritas (hasta 16), biblioteca, RAM (con limpieza en un toque de procesos en segundo plano) y disco reales.
- **Spotify**: canción actual, anterior, pausa y siguiente (necesita que actives el acceso a notificaciones en el TV; no las lee ni las guarda).
- **Salvapantallas**: tu ilustración con hora, fecha, clima y música.
- **Panel de la rueda** (experimental): al oprimir el botón de ajustes del control aparece un panel sobre cualquier app; una segunda pulsación abre los Ajustes de Android.

No puede rediseñar los Ajustes de Android, la barra de volumen ni el arranque: eso requiere root.

## Probado en

Skyworth 4K Google TV Stick, Android 14, 2 GB de RAM. En otros equipos puede variar; el botón del control depende de cada fabricante. El panel de la rueda y `install.sh` con `adb` todavía no están confirmados en un TV real.

## Instalar

### 1. Primero limpia el TV con CleanYourTV (recomendado)

Un stick de 2 GB va justo. [CleanYourTV](https://github.com/Gathin23/cleanyourtv) desactiva el bloatware de forma reversible, hace respaldo y trata con cuidado el cambio de inicio. En Google TV el inicio de fábrica puede imponerse hasta que se desactive, y su guía lo hace con protecciones.

### 2. Compila e instala HYPRTV

Necesitas JDK 17, Android SDK (platform 34, build-tools 34.0.0, platform-tools), python3 y la depuración USB/red activada en el TV (`rsvg-convert` e `imagemagick` son opcionales si usas logos `.svg` propios en `private/`).

```bash
git clone https://github.com/JaredBautist/HYPRTV.git && cd HYPRTV
ANDROID_HOME=/ruta/android-sdk ./build.sh
ADB=/ruta/android-sdk/platform-tools/adb ./install.sh 192.168.1.50 --wheel --screensaver
```

`--wheel` y `--screensaver` son opcionales. `--wheel` activa un servicio de accesibilidad que solo filtra teclas. El inicio solo cambia después de confirmar que HYPRTV está en pantalla.

**¿Prefieres que lo haga un asistente?** Copia el contenido de [PROMPT.md](PROMPT.md) en Claude Code, Codex u otro agente.

### Volver atrás

```bash
./restore.sh 192.168.1.50
```

Al terminar, apaga la depuración del TV.

## Personalizar

Todo lo que pongas en `private/` queda fuera de git:

| Archivo | Para qué |
|---|---|
| `private/web/assets/wallpaper.png` | Fondo del inicio |
| `private/web/assets/art.jpeg` | Salvapantallas (se recorta por abajo) |
| `private/config.env` | Ciudad y coordenadas del clima (copia `config.env`) |
| `private/web/adapters/brands.js` y `private/web/assets/brands/*.svg` | Logos propios para las tarjetas |
| `private/preview.keystore` | Tu firma; se crea sola. Guárdala para poder actualizar |

Usa imágenes y logos que tengas derecho a usar.

## Desarrollo

```bash
cd web && npm test           # lógica de la interfaz
tests/install_test.sh        # protección del inicio y restauración
```

`android/` dibuja toda la interfaz en vistas y `Canvas` nativos de Android (`0` WebView) con la fuente variable Outfit para ahorrar ~160 MB de RAM en equipos de 2 GB; `web/` conserva el prototipo de referencia y sus pruebas en navegador. La app usa `INTERNET` solo para el clima ([Open-Meteo](https://open-meteo.com), CC BY 4.0).

## Créditos y licencia

MIT. Nace de [CleanYourTV](https://github.com/Gathin23/cleanyourtv). Fuente Outfit bajo SIL OFL.
