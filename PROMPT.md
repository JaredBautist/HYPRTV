# Prompt para instalar HYPRTV con un agente

Copia todo lo de abajo en tu agente, dentro de la carpeta del repositorio.

---

Instala HYPRTV en mi Android TV siguiendo el README. Háblame en español sencillo.

1. Pregúntame la IP del TV, mi ciudad para el clima y si tengo imágenes propias para el fondo y el salvapantallas. Guárdalo solo en `private/`.
2. Pregunta si ya limpié el TV con CleanYourTV (https://github.com/Gathin23/cleanyourtv). Si no, recomiéndalo primero y, si acepto, sigue su PROMPT.md completo.
3. Revisa los requisitos (JDK 17, SDK 34, bun, python3, adb). Comprueba que el TV es Android 8 o superior. Si no es Android TV, detente.
4. Antes de cambiar nada, guarda en `backup/` la lista de paquetes, los desactivados y los ajustes.
5. Compila con `./build.sh` e instala con `./install.sh <ip>`. Pregúntame antes de añadir `--wheel` o `--screensaver`.
6. Pídeme que pruebe con el control real: Home, las flechas, la rueda y reiniciar una vez. Una tecla simulada no prueba el botón.
7. Para conectar Spotify, guíame para activar el acceso en la pantalla del TV; no lo concedas tú.
8. Al terminar, ayúdame a cerrar la depuración del TV y explícame cómo volver atrás con `./restore.sh <ip>`.

Reglas: nada de root, flasheo ni `pm uninstall`. No desactives paquetes del sistema fuera de la guía de CleanYourTV. No subas `private/`, `backup/`, claves, IPs ni capturas con datos personales.
