#!/usr/bin/env bash
set -euo pipefail
sdk="${ANDROID_HOME:-$HOME/Library/Android/sdk}"
export PATH="$sdk/build-tools/${BUILD_TOOLS_VERSION:-37.0.0}:$PATH"
lib="$sdk/platforms/android-35/android.jar"
work="$PWD/app/build/package-$1"
out="$PWD/app/build/outputs/apk"
rm -rf "$work"
mkdir -p "$work/classes" "$work/dex" "$out"
python3 tools/verify.py engine/build/engine.zip "$work/BuildInfo.java"
javac -encoding UTF-8 -source 8 -target 8 -Xlint:-options -cp "$lib" -d "$work/classes" \
    "$work/BuildInfo.java" app/src/main/java/app/ururu/ui/*.java
jar cf "$work/ui.jar" -C "$work/classes" .
d8 --lib "$lib" --min-api 24 --output "$work/dex" "$work/ui.jar"
mv "$work/dex/classes.dex" "$work/classes3.dex"
cp engine/build/engine.zip "$work/plain.zip"
(cd "$work" && zip -q plain.zip classes3.dex)
zipalign -P 16 -f 4 "$work/plain.zip" "$work/aligned.apk"
aapt2 dump xmltree "$work/aligned.apk" --file AndroidManifest.xml > "$work/manifest.txt"
if grep -Fq 'com.polestar.superclone.reward.VIPActivity' "$work/manifest.txt"; then
    echo "Unexpected subscription activity" >&2
    exit 1
fi
aapt2 dump permissions "$work/aligned.apk" | grep -x "uses-permission: name='android.permission.REQUEST_INSTALL_PACKAGES'"
if [[ "$1" == Unsigned ]]; then
    mv "$work/aligned.apk" "$out/Ururu-unsigned.apk"
    exit 0
fi
key="${URURU_KEYSTORE:-$PWD/.signing/release.p12}"
pass="${URURU_PASSWORD_FILE:-$PWD/.signing/release.pass}"
apksigner sign --ks "$key" --ks-pass "file:$pass" --out "$work/signed.apk" "$work/aligned.apk"
apksigner verify --print-certs "$work/signed.apk" > "$work/certificate.txt"
grep -F 'certificate SHA-256 digest: 5d0fb3767001de34c35014da7e70641e8cb5594d6133535e2346f0e1ef634690' "$work/certificate.txt"
zipalign -c -P 16 4 "$work/signed.apk"
mv "$work/signed.apk" "$out/Ururu-v2-Linear-arm64.apk"
# Stamp the docs from the manifest and this signed APK so they cannot drift.
python3 tools/release.py sync
