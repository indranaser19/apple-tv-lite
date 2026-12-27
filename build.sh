#!/usr/bin/env bash
set -euo pipefail
HERE="$(cd "$(dirname "$0")" && pwd)"
WORK="${WORK:-$HOME/AppData/Local/Temp/opencode/android-build}"
SDK="$WORK/sdk"
JDK="${JDK:-$(ls -d "$WORK"/jdk-17* | head -1)}"
BT="$SDK/build-tools/34.0.0"
ANDROID_JAR="$SDK/platforms/android-23/android.jar"
export JAVA_HOME="$JDK"
export PATH="$JDK/bin:$PATH"

rm -rf "$HERE/build"
mkdir -p "$HERE/build/classes" "$HERE/build/dex"
set +e
javac -encoding UTF-8 -source 8 -target 8 -classpath "$ANDROID_JAR" \
  -d "$HERE/build/classes" "$HERE/src/id/b860h/launcher/MainActivity.java" > "$HERE/build/javac.log" 2>&1
JAVAC_RC=$?
set -e
grep -v -E 'warning: \[options\]|bootstrap class path|source value 8|target value 8' "$HERE/build/javac.log" || true
if [ "$JAVAC_RC" -ne 0 ]; then
  cat "$HERE/build/javac.log"
  exit "$JAVAC_RC"
fi

java -Xmx1024M -cp "$BT/lib/d8.jar" com.android.tools.r8.D8 --lib "$ANDROID_JAR" --min-api 23 \
  --output "$HERE/build/dex" "$HERE/build/classes/id/b860h/launcher/"*.class

"$BT/aapt2.exe" link -o "$HERE/build/unsigned.apk" \
  --manifest "$HERE/AndroidManifest.xml" -I "$ANDROID_JAR" -A "$HERE/assets"

python -I - "$HERE/build/unsigned.apk" "$HERE/build/dex/classes.dex" "$HERE/build/with-dex.apk" <<'PY'
import shutil, sys, zipfile
src, dex, dst = sys.argv[1:4]
shutil.copyfile(src, dst)
with zipfile.ZipFile(dst, "a", zipfile.ZIP_DEFLATED) as z:
    z.write(dex, "classes.dex")
PY

"$BT/zipalign.exe" -f -p 4 "$HERE/build/with-dex.apk" "$HERE/build/aligned.apk"

if [ ! -f "$HERE/debug.keystore" ]; then
  keytool -genkeypair -keystore "$HERE/debug.keystore" -storepass android \
    -alias androiddebugkey -keypass android -keyalg RSA -keysize 2048 \
    -validity 10000 -dname "CN=Android Debug,O=Android,C=US" >/dev/null 2>&1
fi
java -jar "$BT/lib/apksigner.jar" sign --ks "$HERE/debug.keystore" --ks-pass pass:android \
  --key-pass pass:android --ks-key-alias androiddebugkey \
  --out "$HERE/apple-tv-lite.apk" "$HERE/build/aligned.apk"
java -jar "$BT/lib/apksigner.jar" verify --verbose "$HERE/apple-tv-lite.apk" | head -5
ls -lh "$HERE/apple-tv-lite.apk"
