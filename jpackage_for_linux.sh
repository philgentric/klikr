#!/usr/bin/env bash
#-----------------------------------------------------------------------
#  jpackage_for_linux.sh
#
#  Builds the fat JAR with Gradle (shadowJar) then creates a native
#  Linux installer (.deb or .rpm) with jpackage.
#
#  Mirrors jpackage_for_macos.sh. Differences for Linux:
#    - package type is deb (default) or rpm, selectable
#    - icon is a .png used directly (no sips/iconutil/.icns needed)
#    - no --mac-entitlements
#    - JavaFX modules come from the SDKMAN "fx" JDK ($JAVA_HOME/jmods),
#      so no Homebrew/openjfx path is needed by default
#
#  jpackage must run ON Linux (it cannot cross-compile installers).
#
#  Prerequisites:
#    - a JDK with JavaFX bundled (e.g. sdk install java 25.fx-zulu)
#    - for .deb : dpkg, fakeroot        (Debian/Ubuntu)
#    - for .rpm : rpm-build             (Fedora/RHEL/openSUSE)
#
#  Usage:
#    ./jpackage_for_linux.sh          # builds a .deb (default)
#    ./jpackage_for_linux.sh rpm      # builds a .rpm
#    ./jpackage_for_linux.sh deb      # builds a .deb explicitly
#-----------------------------------------------------------------------

set -euo pipefail

# -------------------------------------------------------
# Package type: deb (default) or rpm
# -------------------------------------------------------
PKG_TYPE="${1:-deb}"
if [[ "$PKG_TYPE" != "deb" && "$PKG_TYPE" != "rpm" ]]; then
    echo "ERROR: package type must be 'deb' or 'rpm' (got '$PKG_TYPE')"
    exit 1
fi

# -------------------------------------------------------
# Choose the JDK (SDKMAN current, or pick from the JDKs on this machine).
# Sets JAVA_HOME, PATH and MODULE_PATH.
# Override: KLIKR_JAVA_HOME=/path ./jpackage_for_linux.sh
# -------------------------------------------------------
cd "$(dirname "$0")"
source ./select_jdk.sh
select_jdk

# -------------------------------------------------------
# Build the fat JAR
# -------------------------------------------------------
echo "Building the fat JAR with Gradle ..."
gradle shadowJar

# -------------------------------------------------------
# Run jpackage
# -------------------------------------------------------
echo "Packaging with jpackage (--type $PKG_TYPE) ..."

jpackage \
  --type "$PKG_TYPE" \
  --name Klikr \
  --app-version 1.0.1 \
  --vendor "Klikr" \
  --description "Klikr JavaFX application" \
  --input build/libs \
  --main-jar klikr.jar \
  --main-class klikr.Klikr_application \
  --module-path "$MODULE_PATH" \
  --add-modules javafx.base,javafx.graphics,javafx.controls,javafx.fxml,javafx.media,javafx.web,java.base,java.compiler,java.desktop,java.instrument,java.management,java.naming,java.net.http,java.scripting,java.security.jgss,java.sql,jdk.httpserver,jdk.jfr,jdk.jsobject,jdk.unsupported,jdk.xml.dom \
  --icon src/main/resources/icons/klikr.png \
  --java-options "-Xmx8g --enable-native-access=ALL-UNNAMED" \
  --resource-dir src/main/resources/scripts \
  --linux-package-name klikr \
  --linux-shortcut \
  --dest build/jpackage

echo "Done. ${PKG_TYPE} package created in build/jpackage/"
