#!/bin/sh
# True Miuix build: Gradle 8.14.3 + AGP 8.13.2 + Kotlin 2.3.20 + Miuix 0.8.8
set -eu
DIR=$(CDPATH= cd -- "$(dirname -- "$0")" && pwd)
export JAVA_HOME="$HOME/workspace/android-sdk/jdk"
export ANDROID_HOME="$HOME/workspace/android-sdk"
export ANDROID_SDK_ROOT="$ANDROID_HOME"
export GRADLE_USER_HOME="$HOME/workspace/toolchain/gradle-home"
mkdir -p "$GRADLE_USER_HOME"
# Inject egress proxy from environment into gradle user home (not committed)
python3 - <<'PY'
import os, pathlib, urllib.parse
u = urllib.parse.urlparse(os.environ.get("https_proxy") or os.environ.get("HTTPS_PROXY") or "")
lines = []
if u.hostname:
    for proto in ("http", "https"):
        lines.append(f"systemProp.{proto}.proxyHost={u.hostname}")
        lines.append(f"systemProp.{proto}.proxyPort={u.port or 3128}")
        if u.username: lines.append(f"systemProp.{proto}.proxyUser={urllib.parse.unquote(u.username)}")
        if u.password: lines.append(f"systemProp.{proto}.proxyPassword={urllib.parse.unquote(u.password)}")
    lines.append("systemProp.http.nonProxyHosts=localhost|127.0.0.1")
    lines.append("systemProp.https.nonProxyHosts=localhost|127.0.0.1")
p = pathlib.Path(os.environ["GRADLE_USER_HOME"]) / "gradle.properties"
p.write_text("\n".join(lines) + "\n")
PY
echo "sdk.dir=$ANDROID_HOME" > "$DIR/local.properties"
cd "$DIR"
"$HOME/workspace/toolchain/gradle-8.14.3/bin/gradle" --no-daemon -q :app:assembleRelease "$@"
APK="$DIR/app/build/outputs/apk/release/app-release.apk"
mkdir -p "$HOME/workspace/surfing-webui/dist"
cp "$APK" "$HOME/workspace/surfing-webui/dist/SurfingAllInOne-v3.2.7.apk"
"$ANDROID_HOME/build-tools/36.0.0/apksigner" verify --verbose "$HOME/workspace/surfing-webui/dist/SurfingAllInOne-v3.2.7.apk" | head -5
"$ANDROID_HOME/build-tools/36.0.0/aapt" dump badging "$HOME/workspace/surfing-webui/dist/SurfingAllInOne-v3.2.7.apk" | head -5
ls -l "$HOME/workspace/surfing-webui/dist/SurfingAllInOne-v3.2.7.apk"
sha256sum "$HOME/workspace/surfing-webui/dist/SurfingAllInOne-v3.2.7.apk"
