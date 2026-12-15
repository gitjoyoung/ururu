#!/usr/bin/env bash
set -euo pipefail
src="$PWD/engine/src/main"
work="$PWD/engine/build"
tree="$work/source"
rm -rf "$tree"
mkdir -p "$tree"
for file in "$src"/*.json "$PWD/app/src/main/AndroidManifest.xml"; do cp "$file" "$tree/"; done
ln -sfn "$src/smali" "$tree/smali"
cp -R "$src/root" "$tree/"
cp -R "$src/jniLibs" "$tree/root/lib"
cp -R "$PWD/app/src/main/assets/." "$tree/root/assets/"
cp -R "$src/resources" "$tree/"
cp -R "$PWD/app/src/main/res/." "$tree/resources/package_1/res/"
java -Xmx4g -jar "${APKEDITOR_JAR:-tools/APKEditor.jar}" b -f -no-cache -t xml -i "$tree" -o "$work/engine.zip"
