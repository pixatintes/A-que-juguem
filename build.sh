#!/usr/bin/env bash
# Build a debug-signed APK using only the Android SDK command-line tools.
# Requirements: JDK 17+, Android SDK platform 34 and build-tools 34.0.0.
set -euo pipefail

ROOT="$(cd "$(dirname "$0")" && pwd)"
cd "$ROOT"

SDK="${ANDROID_HOME:-${ANDROID_SDK_ROOT:-$ROOT/../tools/android-sdk}}"
BT="$SDK/build-tools/34.0.0"
AJAR="$SDK/platforms/android-34/android.jar"

if [ ! -x "$BT/aapt2" ] || [ ! -f "$AJAR" ]; then
    echo "Android SDK platform 34 / build-tools 34.0.0 not found in: $SDK" >&2
    exit 1
fi
if [ -n "${JAVA_HOME:-}" ]; then
    export PATH="$JAVA_HOME/bin:$PATH"
fi

VERSION_CODE=1
VERSION_NAME=1.0.0
OUT_APK="${OUT_APK:-$ROOT/build/AQueJuguem-$VERSION_NAME-signed.apk}"

rm -rf build
mkdir -p build/gen build/classes

RES_DIR="app/src/main/res"
if [ -n "${BGG_APP_TOKEN:-}" ]; then
    RES_DIR="build/res_src"
    cp -r app/src/main/res "$RES_DIR"
    BGG_APP_TOKEN="$BGG_APP_TOKEN" python3 - <<'PY'
import html, os, re
p = 'build/res_src/values/strings.xml'
s = open(p, encoding='utf-8').read()
token = html.escape(os.environ['BGG_APP_TOKEN'].strip(), quote=False)
s = re.sub(r'(<string name="bgg_app_token"[^>]*>).*?(</string>)',
           lambda m: m.group(1) + token + m.group(2), s, count=1, flags=re.S)
open(p, 'w', encoding='utf-8').write(s)
PY
    echo "Using BGG_APP_TOKEN from environment"
fi

"$BT/aapt2" compile --dir "$RES_DIR" -o build/res.zip
python3 - <<'PY'
s = open('app/src/main/AndroidManifest.xml', encoding='utf-8').read()
s = s.replace('<manifest ', '<manifest package="org.aquejuguem.app" ', 1)
open('build/manifest.xml', 'w', encoding='utf-8').write(s)
PY

"$BT/aapt2" link -o build/base.apk \
    -I "$AJAR" \
    --manifest build/manifest.xml \
    --java build/gen build/res.zip \
    --min-sdk-version 21 --target-sdk-version 34 \
    --version-code "$VERSION_CODE" --version-name "$VERSION_NAME"

javac -encoding UTF-8 -source 8 -target 8 \
    -classpath "$AJAR" \
    -d build/classes \
    $(find app/src/main/java build/gen -name '*.java')

"$BT/d8" --lib "$AJAR" --min-api 21 \
    --output build $(find build/classes -name '*.class')

python3 - <<'EOF'
import zipfile
src = 'build/base.apk'
dst = 'build/unsigned.apk'
with zipfile.ZipFile(src) as zi, zipfile.ZipFile(dst, 'w') as zo:
    for info in zi.infolist():
        zo.writestr(info, zi.read(info.filename))
    zi_info = zipfile.ZipInfo('classes.dex')
    zi_info.compress_type = zipfile.ZIP_DEFLATED
    with open('build/classes.dex', 'rb') as f:
        zo.writestr(zi_info, f.read())
EOF

"$BT/zipalign" -f -p 4 build/unsigned.apk build/aligned.apk

KEYSTORE="${DEBUG_KEYSTORE:-$HOME/.android/debug.keystore}"
mkdir -p "$(dirname "$KEYSTORE")"
if [ ! -f "$KEYSTORE" ]; then
    keytool -genkeypair -keystore "$KEYSTORE" \
        -storepass android -keypass android -alias androiddebugkey \
        -keyalg RSA -keysize 2048 -validity 10000 \
        -dname "CN=AQueJuguem Debug,O=Android,C=US" >/dev/null 2>&1
fi

mkdir -p "$(dirname "$OUT_APK")"
rm -f "$OUT_APK" "$OUT_APK.idsig"
"$BT/apksigner" sign \
    --ks "$KEYSTORE" \
    --ks-pass pass:android --key-pass pass:android \
    --ks-key-alias androiddebugkey \
    --out "$OUT_APK" build/aligned.apk

"$BT/apksigner" verify --verbose "$OUT_APK"
echo "APK: $OUT_APK"
