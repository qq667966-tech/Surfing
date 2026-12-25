#!/bin/sh
# Manual true-Miuix build (Gradle daemon cannot start in this VM: ~300MB
# available RAM). aapt2 + kotlinc(compose plugin) + javac + d8 + apksigner.
# Miuix 0.8.8 / Kotlin 2.3.20 / compileSdk 36 / minSdk 29 / targetSdk 34.
set -eu
DIR=$(CDPATH= cd -- "$(dirname -- "$0")" && pwd)
SDK="$HOME/workspace/android-sdk"
export JAVA_HOME="$SDK/jdk"
export PATH="$JAVA_HOME/bin:$PATH"
BT="$SDK/build-tools/36.0.0"
ANDROID_JAR="$SDK/platforms/android-36/android.jar"
DEPS="$DIR/deps"
OUT="$DIR/build-manual"
rm -rf "$OUT"; mkdir -p "$OUT/aar" "$OUT/res" "$OUT/gen" "$OUT/classes" "$OUT/dex"

echo "== extract AARs"
CP="$ANDROID_JAR"
EXTRA_PKGS=""
for aar in "$DEPS"/*.aar; do
  name=$(basename "$aar" .aar)
  mkdir -p "$OUT/aar/$name"
  (cd "$OUT/aar/$name" && unzip -q -o "$aar")
  if [ -f "$OUT/aar/$name/classes.jar" ]; then CP="$CP:$OUT/aar/$name/classes.jar"; fi
  # nested jars
  for j in "$OUT/aar/$name"/libs/*.jar; do [ -f "$j" ] && CP="$CP:$j"; done
  if [ -d "$OUT/aar/$name/res" ]; then
    "$BT/aapt2" compile --dir "$OUT/aar/$name/res" -o "$OUT/res/$name.zip" 2>/dev/null || true
  fi
  pkg=$(grep -o 'package="[^"]*"' "$OUT/aar/$name/AndroidManifest.xml" 2>/dev/null | head -1 | cut -d'"' -f2 || true)
  if [ -n "$pkg" ]; then EXTRA_PKGS="$EXTRA_PKGS:$pkg"; fi
done
for jar in "$DEPS"/*.jar; do
  case "$jar" in *kotlin-compiler*|*kotlin-compose*|*kotlin-daemon*|*trove4j*|*kotlin-script*|*kotlin-reflect*) ;;
    *) CP="$CP:$jar";; esac
done
CP="$CP:$DIR/app/libs/zxing-core-3.5.3.jar"
echo "$CP" > "$OUT/classpath.txt"
echo "extra packages:$EXTRA_PKGS"

echo "== aapt2 compile app res"
"$BT/aapt2" compile --dir "$DIR/app/src/main/res" -o "$OUT/res/app.zip"
echo "== aapt2 link"
# shellcheck disable=SC2046
"$BT/aapt2" link -o "$OUT/app-unsigned.apk" \
  -I "$ANDROID_JAR" \
  --manifest "$DIR/app/src/main/AndroidManifest.xml" \
  --java "$OUT/gen" \
  --extra-packages "com.qq667966.surfingallinone$EXTRA_PKGS" \
  --auto-add-overlay \
  $(ls "$OUT"/res/*.zip)

echo "== kotlinc (compose plugin)"
KOTLINC_JARS="$DEPS/kotlin-compiler-embeddable-2.3.20.jar:$DEPS/kotlin-compose-compiler-plugin-embeddable-2.3.20.jar:$DEPS/kotlin-daemon-embeddable-2.3.20.jar:$DEPS/kotlin-script-runtime-2.3.20.jar:$DEPS/trove4j.jar:$DEPS/kotlin-reflect-2.3.20.jar:$DEPS/kotlin-stdlib-2.3.20.jar:$DEPS/annotations-23.0.0.jar:$DEPS/kotlinx-coroutines-core-jvm-1.9.0.jar"
java -Xmx768m -cp "$KOTLINC_JARS" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler \
  -cp "$CP" \
  -Xplugin="$DEPS/kotlin-compose-compiler-plugin-embeddable-2.3.20.jar" \
  -jvm-target 11 -no-stdlib -no-reflect \
  -d "$OUT/classes" \
  "$DIR/app/src/main/kotlin/com/qq667966/surfingallinone/MainActivity.kt" \
  "$DIR"/app/src/main/java/com/qq667966/surfingallinone/*.java \
  $(find "$OUT/gen" -name '*.java')

echo "== javac"
javac -J-Xmx512m -encoding UTF-8 --release 11 \
  -cp "$CP:$OUT/classes" -d "$OUT/classes" \
  "$DIR"/app/src/main/java/com/qq667966/surfingallinone/*.java \
  $(find "$OUT/gen" -name '*.java')

echo "== d8"
# shellcheck disable=SC2046
java -Xmx768m -cp "$BT/lib/d8.jar" com.android.tools.r8.D8 \
  --release --min-api 29 --lib "$ANDROID_JAR" \
  --output "$OUT/dex" \
  $(find "$OUT/classes" -name '*.class') \
  $(echo "$CP" | tr ':' '\n' | grep -v android.jar | grep -v '^$')

echo "== package"
cp "$OUT/app-unsigned.apk" "$OUT/app-packaged.apk"
cd "$OUT/dex" && zip -q "$OUT/app-packaged.apk" classes*.dex
# JAR resources the manual pipeline must not drop: ServiceLoader
# registrations (kotlinx-coroutines MainDispatcherFactory /
# CoroutineExceptionHandler). Missing these crashes Dispatchers.Main.
mkdir -p "$OUT/services/META-INF/services"
for jar in "$DEPS"/*.jar; do
  case "$jar" in *kotlin-compiler*|*kotlin-compose*|*kotlin-daemon*|*trove4j*|*kotlin-script*|*kotlin-reflect*) continue;; esac
  (cd "$OUT/services" && unzip -q -o "$jar" 'META-INF/services/*' 2>/dev/null || true)
done
if [ -d "$OUT/services/META-INF" ]; then
  (cd "$OUT/services" && zip -q -r "$OUT/app-packaged.apk" META-INF)
fi
# native libs from AARs (graphics-path)
for d in "$OUT"/aar/*/jni; do
  if [ -d "$d" ]; then (cd "$(dirname "$d")" && zip -q -r "$OUT/app-packaged.apk" jni); fi
done
cd "$DIR"
"$BT/zipalign" -f 4 "$OUT/app-packaged.apk" "$OUT/app-aligned.apk"
"$BT/apksigner" sign --ks "$HOME/workspace/surfing-webui/app/signing/surfing-allinone.keystore" \
  --ks-key-alias surfing-allinone --ks-pass "pass:$(cat "$HOME/workspace/surfing-webui/signing.local")" --key-pass "pass:$(cat "$HOME/workspace/surfing-webui/signing.local")" \
  --out "$HOME/workspace/surfing-webui/dist/SurfingAllInOne-v0.9.1beta.apk" "$OUT/app-aligned.apk"
"$BT/apksigner" verify --verbose "$HOME/workspace/surfing-webui/dist/SurfingAllInOne-v0.9.1beta.apk" | head -5
"$BT/aapt" dump badging "$HOME/workspace/surfing-webui/dist/SurfingAllInOne-v0.9.1beta.apk" | head -5
ls -l "$HOME/workspace/surfing-webui/dist/SurfingAllInOne-v0.9.1beta.apk"
sha256sum "$HOME/workspace/surfing-webui/dist/SurfingAllInOne-v0.9.1beta.apk"
