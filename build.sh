#!/usr/bin/env bash
# Builds build/hyprtv.apk (100% Native Android UI, zero WebView).
# Needs JDK 17, Android SDK platform 34 + build-tools 34.0.0, python3 (and rsvg-convert + magick when private brand SVGs exist).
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
rm -rf "$out"; mkdir -p "$out/classes" "$out/dex" "$out/gen" "$out/res/values" "$out/assets/site/assets" "$out/assets/site/brands"
export HYPR_CITY HYPR_LATITUDE HYPR_LONGITUDE
python3 - "$root" "$out" <<'PY'
from pathlib import Path
from xml.sax.saxutils import escape
import json, os, re, shutil, subprocess, sys

root, out = map(Path, sys.argv[1:])
site_assets = out / 'assets/site/assets'
site_brands = out / 'assets/site/brands'

for asset_dir in [root / 'web/assets', root / 'private/web/assets']:
    if asset_dir.is_dir():
        for item in asset_dir.iterdir():
            if item.is_file() and item.suffix.lower() in {'.ttf', '.png', '.jpg', '.jpeg'}:
                shutil.copy2(item, site_assets / item.name)

brands_map = {}
for brands_js in [root / 'web/adapters/brands.js', root / 'private/web/adapters/brands.js']:
    if brands_js.is_file():
        for pkg, brand in re.findall(r"['\"]([^'\"]+)['\"]\s*:\s*['\"]([^'\"]+)['\"]", brands_js.read_text()):
            brands_map[pkg] = brand

svg_sources = {}
for svg_dir in [root / 'web/assets/brands', root / 'private/web/assets/brands']:
    if svg_dir.is_dir():
        for svg in svg_dir.glob('*.svg'):
            svg_sources[svg.stem] = svg

rendered = {}
has_rsvg = shutil.which('rsvg-convert') is not None
has_magick = shutil.which('magick') is not None
for pkg, brand in brands_map.items():
    svg = svg_sources.get(brand)
    if not svg or not has_rsvg:
        continue
    png_out = site_brands / f'{brand}.png'
    if not png_out.exists():
        if brand == 'youtube':
            patched = out / f'{brand}-patched.svg'
            text = svg.read_text().replace('rgb(40, 40, 40)', '#ffffff')
            patched.write_text(text)
            subprocess.run(['rsvg-convert', '-w', '480', str(patched), '-o', str(png_out)], check=True)
        elif brand in {'disney', 'prime'} and has_magick:
            raw_png = subprocess.run(['rsvg-convert', '-w', '480', str(svg)], check=True, capture_output=True).stdout
            subprocess.run(['magick', 'png:-', '-channel', 'RGB', '-evaluate', 'set', '100%', '+channel', str(png_out)],
                           input=raw_png, check=True)
        else:
            subprocess.run(['rsvg-convert', '-w', '480', str(svg), '-o', str(png_out)], check=True)
    rendered[pkg] = brand

(site_brands / 'brands.json').write_text(json.dumps(rendered))

float(os.environ['HYPR_LATITUDE']), float(os.environ['HYPR_LONGITUDE'])
values = {'weather_city': 'HYPR_CITY', 'weather_latitude': 'HYPR_LATITUDE', 'weather_longitude': 'HYPR_LONGITUDE'}
rows = ''.join(f'<string name="{k}">{escape(os.environ[v]).replace(chr(39), chr(92) + chr(39))}</string>' for k, v in values.items())
(out / 'res/values/weather.xml').write_text(f'<resources>{rows}</resources>')
PY
cp -r "$root/android/res/." "$out/res/"
"$tools/aapt2" compile --dir "$out/res" -o "$out/resources.zip"
"$tools/aapt2" link -0 ttf -o "$out/unsigned.apk" -I "$jar" --manifest "$root/android/AndroidManifest.xml" -A "$out/assets" --java "$out/gen" "$out/resources.zip"
mapfile -t sources < <(find "$root/android/src" "$out/gen" -name '*.java')
javac --release 8 -Xlint:-options -classpath "$jar" -d "$out/classes" "${sources[@]}"
mapfile -t classes < <(find "$out/classes" -name '*.class')
"$tools/d8" --release --lib "$jar" --min-api 26 --output "$out/dex" "${classes[@]}"
(cd "$out/dex" && python3 -c "import zipfile; zipfile.ZipFile('../unsigned.apk','a',zipfile.ZIP_DEFLATED).write('classes.dex')")
"$tools/zipalign" -f 4 "$out/unsigned.apk" "$out/aligned.apk"
key="$root/private/preview.keystore"
if [[ ! -f "$key" ]]; then
    mkdir -p "$root/private"
    keytool -genkeypair -keystore "$key" -storepass android -keypass android -alias preview -keyalg RSA -keysize 2048 -validity 3650 -dname "CN=Hypr TV local" >/dev/null 2>&1
fi
"$tools/apksigner" sign --ks "$key" --ks-pass pass:android --key-pass pass:android --out "$out/hyprtv.apk" "$out/aligned.apk"
"$tools/apksigner" verify "$out/hyprtv.apk"
echo "Listo: $out/hyprtv.apk ($(stat -c %s "$out/hyprtv.apk" 2>/dev/null || stat -f %z "$out/hyprtv.apk") bytes)"
