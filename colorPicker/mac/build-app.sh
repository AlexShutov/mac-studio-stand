#!/bin/sh
set -eu
MAC_DIR="$(cd "$(dirname "$0")" && pwd)"
ROOT="$(cd "$MAC_DIR/.." && pwd)"
cd "$ROOT"

if [ "$(uname -s)" != "Darwin" ]; then
  echo "build-app.sh: требуется macOS (uname -s = $(uname -s))" >&2
  exit 1
fi
if [ "$(uname -m)" != "arm64" ]; then
  echo "build-app.sh: требуется Apple Silicon, arm64 (uname -m = $(uname -m))" >&2
  exit 1
fi

JDK=""
if [ -n "${JDK_HOME:-}" ]; then
  JDK="$JDK_HOME"
elif [ -n "${JAVA_HOME:-}" ]; then
  JDK="$JAVA_HOME"
elif /usr/libexec/java_home -v 21 >/dev/null 2>&1; then
  JDK="$(/usr/libexec/java_home -v 21)"
elif /usr/libexec/java_home -v 17 >/dev/null 2>&1; then
  JDK="$(/usr/libexec/java_home -v 17)"
elif /usr/libexec/java_home >/dev/null 2>&1; then
  JDK="$(/usr/libexec/java_home)"
fi
if [ -z "$JDK" ]; then
  echo "build-app.sh: JDK не найден (JDK_HOME, JAVA_HOME, /usr/libexec/java_home)" >&2
  exit 1
fi

JAVA="$JDK/bin/java"
if [ ! -x "$JAVA" ]; then
  echo "build-app.sh: не найден исполняемый java: $JAVA" >&2
  exit 1
fi
if ! "$JAVA" -XshowSettings:properties -version 2>&1 | grep -q 'os.arch = aarch64'; then
  echo "build-app.sh: JDK должен быть arm64 (os.arch = aarch64): $JAVA" >&2
  exit 1
fi

JAVA_HOME="$JDK" sh "$ROOT/build.sh"

BUILD_DIR="$MAC_DIR/build"
mkdir -p "$BUILD_DIR"
sh "$MAC_DIR/make-icon.sh" "$BUILD_DIR/AppIcon.icns"

STAGE="$(mktemp -d)"
trap 'rm -rf "$STAGE"' EXIT INT TERM
mkdir -p "$STAGE/input"
cp "$ROOT/color-picker.jar" "$STAGE/input/color-picker.jar"

APP="$MAC_DIR/dist/Mac Studio Color Picker.app"
rm -rf "$APP"

set -- --type app-image --dest "$MAC_DIR/dist" --name "Mac Studio Color Picker" \
  --input "$STAGE/input" --main-jar color-picker.jar \
  --main-class ru.macstudio.colorpicker.ColorPickerApp --app-version 1.0 \
  --vendor "Mac Studio" --mac-package-identifier ru.macstudio.colorpicker \
  --mac-app-category utilities --icon "$BUILD_DIR/AppIcon.icns" \
  --add-modules java.base,java.desktop,java.prefs,java.logging,jdk.unsupported \
  --java-options "-Dcolorpicker.app=true"

MAJOR="$("$JAVA" -version 2>&1 | sed -n 's/.*version "\([0-9][0-9]*\).*/\1/p' | head -n 1)"
if [ -n "$MAJOR" ] && [ "$MAJOR" -ge 24 ]; then
  set -- "$@" --java-options=--enable-native-access=ALL-UNNAMED
fi

"$JDK/bin/jpackage" "$@"

if ! codesign --verify --deep --strict "$APP"; then
  echo "build-app.sh: не пройдена проверка подписи: $APP" >&2
  exit 1
fi
plutil -p "$APP/Contents/Info.plist"
PLIST_DUMP="$(plutil -p "$APP/Contents/Info.plist")"
printf '%s\n' "$PLIST_DUMP" | grep -q '"LSApplicationCategoryType" => "public.app-category.utilities"' || {
  echo "build-app.sh: в Info.plist нет LSApplicationCategoryType = public.app-category.utilities" >&2
  exit 1
}
printf '%s\n' "$PLIST_DUMP" | grep -Eq '"NSHighResolutionCapable" => (true|"true")' || {
  echo "build-app.sh: в Info.plist нет NSHighResolutionCapable = true" >&2
  exit 1
}
printf '%s\n' "$PLIST_DUMP" | grep -q '"CFBundleIdentifier" => "ru.macstudio.colorpicker"' || {
  echo "build-app.sh: в Info.plist нет CFBundleIdentifier = ru.macstudio.colorpicker" >&2
  exit 1
}
if ! grep -q 'colorpicker.app=true' "$APP/Contents/app/Mac Studio Color Picker.cfg"; then
  echo "build-app.sh: в cfg нет java-options с colorpicker.app=true" >&2
  exit 1
fi

ICON_KEY="$(printf '%s\n' "$PLIST_DUMP" | sed -n 's/.*"CFBundleIconFile" => "\([^"]*\)".*/\1/p' | head -n 1)"
if [ -z "$ICON_KEY" ]; then
  echo "build-app.sh: в Info.plist нет CFBundleIconFile (иконка .app не подключена)" >&2
  exit 1
fi
ICON_REL="$ICON_KEY"
case "$ICON_REL" in
  *.icns) ;;
  *) ICON_REL="$ICON_REL.icns" ;;
esac
BUNDLE_ICON="$APP/Contents/Resources/$ICON_REL"
if [ ! -s "$BUNDLE_ICON" ]; then
  echo "build-app.sh: в бандле нет иконки $BUNDLE_ICON (CFBundleIconFile=$ICON_KEY)" >&2
  exit 1
fi
BUNDLE_MAGIC="$(od -An -tx1 -N4 "$BUNDLE_ICON" | tr -d ' \n')"
if [ "$BUNDLE_MAGIC" != "69636e73" ]; then
  echo "build-app.sh: $BUNDLE_ICON не ICNS (magic $BUNDLE_MAGIC)" >&2
  exit 1
fi
if ! cmp -s "$BUILD_DIR/AppIcon.icns" "$BUNDLE_ICON"; then
  echo "build-app.sh: иконка бандла устарела/не совпадает с $BUILD_DIR/AppIcon.icns" >&2
  exit 1
fi
echo "Bundle icon: $BUNDLE_ICON (valid ICNS, matches $BUILD_DIR/AppIcon.icns)"
echo "Launch with system icon: open \"$APP\""

echo "$APP"
