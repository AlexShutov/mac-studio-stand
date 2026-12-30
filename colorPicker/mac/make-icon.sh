#!/bin/sh
set -eu
MAC_DIR="$(cd "$(dirname "$0")" && pwd)"
ROOT="$(cd "$MAC_DIR/.." && pwd)"
OUT="${1:-$MAC_DIR/build/AppIcon.icns}"

if [ ! -f "$ROOT/color-picker.jar" ]; then
  echo "make-icon.sh: не найден $ROOT/color-picker.jar (сначала выполните build.sh)" >&2
  exit 1
fi

mkdir -p "$(dirname "$OUT")"
TMP="$(mktemp -d)"
trap 'rm -rf "$TMP"' EXIT INT TERM
ICONSET="$TMP/AppIcon.iconset"
mkdir -p "$ICONSET"

if [ -n "${JAVA_HOME:-}" ]; then
  JAVA="$JAVA_HOME/bin/java"
else
  JAVA="java"
fi

"$JAVA" -Djava.awt.headless=true -cp "$ROOT/color-picker.jar" "$MAC_DIR/tools/RenderIcon.java" "$ICONSET"

if ! command -v iconutil >/dev/null 2>&1; then
  echo "make-icon.sh: iconutil недоступен (нужен macOS для сборки .icns)" >&2
  exit 1
fi
if ! iconutil -c icns "$ICONSET" -o "$OUT"; then
  echo "make-icon.sh: iconutil завершился с ошибкой" >&2
  exit 1
fi
if [ ! -f "$OUT" ]; then
  echo "make-icon.sh: файл значка не создан: $OUT" >&2
  exit 1
fi
echo "Icon: $OUT"
