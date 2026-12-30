#!/bin/sh
set -eu
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
cd "$ROOT"

if [ "$#" -lt 1 ] || [ "$#" -gt 2 ]; then
  echo "Usage: sh tools/apply-scheme.sh <colors.json> [scheme-name]" >&2
  exit 2
fi
COLORS="$1"
NAME="${2:-custom}"
if [ ! -f "$COLORS" ]; then
  echo "apply-scheme.sh: colors.json не найден: $COLORS" >&2
  exit 1
fi
if [ -n "${JAVA_HOME:-}" ] && [ -x "$JAVA_HOME/bin/java" ]; then
  JAVA="$JAVA_HOME/bin/java"
elif [ -x "$ROOT/runtime/jdk/bin/java" ]; then
  JAVA="$ROOT/runtime/jdk/bin/java"
else
  JAVA="java"
fi

echo "== 1/7 build jar (code + old resources)"
sh "$ROOT/build.sh"

echo "== 2/7 set factory defaults from $COLORS"
"$JAVA" -Djava.awt.headless=true -cp color-picker.jar tools/SetDefaultScheme.java "$COLORS" \
  --out assets/default_scheme.json --name "$NAME"

TMP="$(mktemp -d)"
trap 'rm -rf "$TMP"' EXIT INT TERM
SIDE_FRAME="$TMP/side_frame.png"

echo "== 3/7 render side-view master (yaw 0, pitch 7, zoom 0.55)"
"$JAVA" -Djava.awt.headless=true -jar color-picker.jar --stand-poster "$SIDE_FRAME" \
  --size 1024x1024 --yaw 0 --pitch 7 --zoom 0.55 --theme wildberries --colors assets/default_scheme.json
"$JAVA" -Djava.awt.headless=true -cp color-picker.jar tools/RenderIconMaster.java "$SIDE_FRAME" \
  assets/app_icon_wb.png
cp assets/app_icon_wb.png assets/app_icon.png

echo "== 4/7 render transparent 3D system master (yaw 35, pitch 18, zoom 0.58)"
"$JAVA" -Djava.awt.headless=true -jar color-picker.jar --stand-poster assets/app_icon_app.png \
  --size 1024x1024 --yaw 35 --pitch 18 --zoom 0.58 --theme wildberries --transparent \
  --colors assets/default_scheme.json

echo "== 5/7 regenerate Windows ICO and verify macOS iconset PNG set"
"$JAVA" -Djava.awt.headless=true -cp color-picker.jar tools/RenderIconIco.java assets/app_icon.ico \
  assets/app_icon_app.png
ICONSET="$TMP/AppIcon.iconset"
mkdir -p "$ICONSET"
"$JAVA" -Djava.awt.headless=true -cp color-picker.jar mac/tools/RenderIcon.java "$ICONSET" \
  assets/app_icon_app.png
COUNT="$(find "$ICONSET" -name '*.png' -type f | wc -l | tr -d ' ')"
if [ "$COUNT" != "10" ]; then
  echo "apply-scheme.sh: iconset должен содержать 10 PNG, найдено $COUNT" >&2
  exit 1
fi

echo "== 6/7 rebuild jar (embeds new scheme, masters and ICO)"
sh "$ROOT/build.sh"

echo "== 7/7 self-tests"
"$JAVA" -Djava.awt.headless=true -jar color-picker.jar --test | tail -n 6

if [ "$(uname -s)" = "Darwin" ] && command -v iconutil >/dev/null 2>&1; then
  echo "== macOS: build AppIcon.icns"
  sh "$ROOT/mac/make-icon.sh"
  echo "macOS: sh mac/build-app.sh (пересоберёт .app и проверит AppIcon.icns в бандле)"
fi

echo "== Result"
for f in assets/default_scheme.json assets/app_icon_wb.png assets/app_icon.png assets/app_icon_app.png assets/app_icon.ico; do
  if command -v shasum >/dev/null 2>&1; then
    shasum -a 256 "$f"
  else
    sha256sum "$f"
  fi
done
