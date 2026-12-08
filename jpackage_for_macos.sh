#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"

# Choose the JDK (SDKMAN current, or pick from the JDKs on this machine).
# Sets JAVA_HOME, PATH and MODULE_PATH. Override: KLIKR_JAVA_HOME=/path ./jpackage_for_macos.sh
source ./select_jdk.sh
select_jdk

gradle shadowJar

rm -rf myicon.iconset
mkdir myicon.iconset
sips -z 16 16   src/main/resources/icons/klikr.png --out myicon.iconset/icon_16x16.png
sips -z 32 32   src/main/resources/icons/klikr.png --out myicon.iconset/icon_32x32.png
sips -z 128 128 src/main/resources/icons/klikr.png --out myicon.iconset/icon_128x128.png
sips -z 256 256 src/main/resources/icons/klikr.png --out myicon.iconset/icon_256x256.png
sips -z 512 512 src/main/resources/icons/klikr.png --out myicon.iconset/icon_512x512.png
iconutil -c icns myicon.iconset -o myicon.icns

# Create resource directory for scripts
mkdir -p build/app-resources/scripts

# Copy the mutool wrapper script to resources
cp src/main/resources/scripts/mupdf-wrapper.sh build/app-resources/scripts/
chmod +x build/app-resources/scripts/mupdf-wrapper.sh

jpackage \
  --type dmg \
  --mac-entitlements mac-entitlements.plist \
  --name Klikr \
  --app-version 1.0.1 \
  --vendor "Klikr" \
  --description "Klikr JavaFX application" \
  --input build/libs \
  --main-jar klikr.jar \
  --main-class klikr.Klikr_application \
  --module-path "$MODULE_PATH" \
  --add-modules javafx.base,javafx.graphics,javafx.controls,javafx.fxml,javafx.media,javafx.web,java.base,java.compiler,java.desktop,java.instrument,java.management,java.naming,java.net.http,java.scripting,java.security.jgss,java.sql,jdk.httpserver,jdk.jfr,jdk.jsobject,jdk.unsupported,jdk.xml.dom \
  --icon myicon.icns \
  --java-options "-Xmx8g --enable-native-access=ALL-UNNAMED" \
  --resource-dir build/app-resources
