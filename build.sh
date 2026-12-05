#!/usr/bin/env bash
# Builds build/hyprtv.apk. Needs JDK 17, Android SDK platform 34 + build-tools 34.0.0, bun and python3.
#   ANDROID_HOME=/path/to/sdk JAVA_HOME=/path/to/jdk ./build.sh
set -euo pipefail
root="$(cd -- "$(dirname -- "$0")" && pwd)"
[[ -f "$root/private/env.sh" ]] && source "$root/private/env.sh"
source "$root/config.env"
[[ -f "$root/private/config.env" ]] && source "$root/private/config.env"
: "${ANDROID_HOME:?Define ANDROID_HOME con la ruta del Android SDK}"
[[ -n "${JAVA_HOME:-}" ]] && export JAVA_HOME PATH="$JAVA_HOME/bin:$PATH"
tools="$ANDROID_HOME/build-tools/34.0.0"
jar="$ANDROID_HOME/platforms/android-34/android.jar"
out="$root/build"
rm -rf "$out"; mkdir -p "$out/classes" "$out/dex" "$out/gen" "$out/res/values" "$out/assets/site"
export HYPR_CITY HYPR_LATITUDE HYPR_LONGITUDE
python3 - "$root" "$out" <<'PY'
from pathlib import Path
from xml.sax.saxutils import escape
import os, shutil, sys
root, out = map(Path, sys.argv[1:])
web, site = out / 'web', out / 'assets/site'
shutil.copytree(root / 'web', web, ignore=shutil.ignore_patterns('tests'))
if (root / 'private/web').is_dir():
    shutil.copytree(root / 'private/web', web, dirs_exist_ok=True)
index = (web / 'index.html').read_text()
index = index.replace('width=device-width,initial-scale=1', 'width=1920').replace('<link rel="stylesheet" href="styles.css">', '<link rel="preload" href="assets/outfit.ttf" as="font" type="font/ttf" crossorigin><link rel="stylesheet" href="styles.css">')
(site / 'index.html').write_text(index)
shutil.copy2(web / 'styles.css', site / 'styles.css')
shutil.copytree(web / 'assets', site / 'assets')
float(os.environ['HYPR_LATITUDE']), float(os.environ['HYPR_LONGITUDE'])
values = {'weather_city': 'HYPR_CITY', 'weather_latitude': 'HYPR_LATITUDE', 'weather_longitude': 'HYPR_LONGITUDE'}
rows = ''.join(f'<string name="{k}">{escape(os.environ[v]).replace(chr(39), chr(92) + chr(39))}</string>' for k, v in values.items())
(out / 'res/values/weather.xml').write_text(f'<resources>{rows}</resources>')
PY
# Only the bundle ships; the source modules stay out of the APK.
bun build "$out/web/app.js" --target browser --minify --outfile "$out/assets/site/app.js"
cp -r "$root/android/res/." "$out/res/"
"$tools/aapt2" compile --dir "$out/res" -o "$out/resources.zip"
"$tools/aapt2" link -o "$out/unsigned.apk" -I "$jar" --manifest "$root/android/AndroidManifest.xml" -A "$out/assets" --java "$out/gen" "$out/resources.zip"
mapfile -t sources < <(find "$root/android/src" "$out/gen" -name '*.java')
javac --release 8 -Xlint:-options -classpath "$jar" -d "$out/classes" "${sources[@]}"
mapfile -t classes < <(find "$out/classes" -name '*.class')
"$tools/d8" --release --lib "$jar" --min-api 26 --output "$out/dex" "${classes[@]}"
(cd "$out/dex" && python3 -c "import zipfile; zipfile.ZipFile('../unsigned.apk','a',zipfile.ZIP_DEFLATED).write('classes.dex')")
"$tools/zipalign" -f 4 "$out/unsigned.apk" "$out/aligned.apk"
# Your own signing key: keep it, Android only updates an app signed with the same one.
key="$root/private/preview.keystore"
if [[ ! -f "$key" ]]; then
    mkdir -p "$root/private"
    keytool -genkeypair -keystore "$key" -storepass android -keypass android -alias preview -keyalg RSA -keysize 2048 -validity 3650 -dname "CN=Hypr TV local" >/dev/null 2>&1
fi
"$tools/apksigner" sign --ks "$key" --ks-pass pass:android --key-pass pass:android --out "$out/hyprtv.apk" "$out/aligned.apk"
"$tools/apksigner" verify "$out/hyprtv.apk"
echo "Listo: $out/hyprtv.apk ($(stat -c %s "$out/hyprtv.apk" 2>/dev/null || stat -f %z "$out/hyprtv.apk") bytes)"
