# FUComplete Android — v1.1

App sencilla (fondo negro, con botón para cambiar a tema oscuro) con tres pestañas:

1. **ISO**: parchea la ISO japonesa de Monster Hunter Portable 2nd G (UMD o PSN) con FUComplete.
   También acepta la ISO de FUComplete 1.4.0 en inglés (MD5 `e24eef00987be415166ca49dec7446c7`).
   Sigue los pasos de FUCTool: comprueba el MD5, aplica `compat.xdelta` si la ISO es de UMD,
   descifra `DATA.BIN` dentro de la ISO, aplica `FUC.xdelta` y comprueba el resultado.
   FUComplete no va incluido en la app: se descarga solo de las publicaciones oficiales
   (github.com/FUComplete/Patch), o se puede elegir el zip a mano.
   Admite parches extra en formato .xdelta (por ejemplo el español), que se aplican después de FUComplete.
2. **Ajustes**: edita `CONFIG.BIN` de FUComplete (FoV, minimapa, Audio Dos, cuerno de caza, etc.).
   El parcheo corre en un servicio en primer plano: muestra una notificación con el paso ("Paso 2 de 5")
   y el progreso, y sigue aunque salgas de la app o cambies de pantalla.
3. **Mods**: File Replacer. Copia los archivos a `NATIVEPSP/` con su número (`filelist.csv`),
   les añade la cabecera de tamaño y actualiza `FILE.BIN`.

Ajustes y Mods trabajan sobre `PSP/SAVEDATA/FUCDAT` de PPSSPP. El juego debe abrirse una vez para que cree esa carpeta.

## Compatibilidad
El APK de GitHub Actions es universal para ARM e incluye las bibliotecas nativas de xdelta3
para `arm64-v8a` (64 bits) y `armeabi-v7a` (32 bits). Mantiene `minSdk 24` (Android 7.0).

## Compilar
Sube todo el contenido a un repositorio de GitHub. En **Actions** se ejecuta "Compilar APK":
descarga el código de xdelta3 (motor nativo para aplicar los parches), compila la app y deja
`FUComplete-Android-1.1-ARM64-ARM32` (contiene `app-debug.apk` con ambas ABI ARM).

## Licencias
- Lógica basada en FUCTool y mhef/mhff (GPLv3): este proyecto debe publicarse bajo GPLv3.
- xdelta3 (Apache 2.0) se descarga en la compilación.
- XZ for Java (dominio público).

## Créditos
Desarrollador: Jesuito241 (ZaxProject Community). Gracias al equipo de FUComplete y a Romuleto (plugins).
