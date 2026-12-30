#!/bin/sh
set -eu
MAC_DIR="$(cd "$(dirname "$0")" && pwd)"
ROOT="$(cd "$MAC_DIR/.." && pwd)"
OUT="${1:-$MAC_DIR/build/AppIcon.icns}"

if [ ! -f "$ROOT/color-picker.jar" ]; then
  echo "make-icon.sh: не найден $ROOT/color-picker.jar (сначала выполните build.sh)" >&2
  exit 1
fi

if [ ! -s "$ROOT/assets/app_icon_app.png" ]; then
  echo "make-icon.sh: не найден прозрачный 3D-мастер $ROOT/assets/app_icon_app.png (перегенерируйте иконки)" >&2
  exit 1
fi

mkdir -p "$(dirname "$OUT")"
TMP="$(mktemp -d)"
trap 'rm -rf "$TMP"' EXIT INT TERM

if ! command -v unzip >/dev/null 2>&1; then
  echo "make-icon.sh: unzip недоступен; проверьте мастер в jar вручную" >&2
  exit 1
fi
unzip -p "$ROOT/color-picker.jar" assets/app_icon_app.png > "$TMP/jar_app_icon_app.png" 2>/dev/null || {
  echo "make-icon.sh: в jar нет assets/app_icon_app.png — пересоберите jar (build.sh)" >&2
  exit 1
}
if ! cmp -s "$TMP/jar_app_icon_app.png" "$ROOT/assets/app_icon_app.png"; then
  echo "make-icon.sh: jar содержит устаревший 3D-мастер — пересоберите jar (build.sh)" >&2
  exit 1
fi

ICONSET="$TMP/AppIcon.iconset"
mkdir -p "$ICONSET"

if [ -n "${JAVA_HOME:-}" ]; then
  JAVA="$JAVA_HOME/bin/java"
else
  JAVA="java"
fi

"$JAVA" -Djava.awt.headless=true -cp "$ROOT/color-picker.jar" "$MAC_DIR/tools/RenderIcon.java" "$ICONSET"

EXPECTED="icon_16x16.png icon_16x16@2x.png icon_32x32.png icon_32x32@2x.png icon_128x128.png icon_128x128@2x.png icon_256x256.png icon_256x256@2x.png icon_512x512.png icon_512x512@2x.png"
for name in $EXPECTED; do
  file="$ICONSET/$name"
  if [ ! -s "$file" ]; then
    echo "make-icon.sh: iconset неполный, нет $name" >&2
    exit 1
  fi
  magic="$(od -An -tx1 -N4 "$file" | tr -d ' \n')"
  if [ "$magic" != "89504e47" ]; then
    echo "make-icon.sh: $name не PNG (magic $magic)" >&2
    exit 1
  fi
done

if ! command -v iconutil >/dev/null 2>&1; then
  echo "make-icon.sh: iconutil недоступен (нужен macOS для сборки .icns)" >&2
  exit 1
fi
if ! iconutil -c icns "$ICONSET" -o "$OUT"; then
  echo "make-icon.sh: iconutil завершился с ошибкой" >&2
  exit 1
fi
if [ ! -s "$OUT" ]; then
  echo "make-icon.sh: файл значка не создан или пуст: $OUT" >&2
  exit 1
fi
ICNS_MAGIC="$(od -An -tx1 -N4 "$OUT" | tr -d ' \n')"
if [ "$ICNS_MAGIC" != "69636e73" ]; then
  echo "make-icon.sh: $OUT не является ICNS (magic $ICNS_MAGIC)" >&2
  exit 1
fi
ICNS_SIZE="$(wc -c < "$OUT" | tr -d ' ')"
if [ "$ICNS_SIZE" -lt 4096 ]; then
  echo "make-icon.sh: подозрительно маленький .icns ($ICNS_SIZE байт)" >&2
  exit 1
fi
if command -v shasum >/dev/null 2>&1; then
  echo "ICNS SHA256: $(shasum -a 256 "$OUT" | cut -d' ' -f1)"
fi
echo "Icon: $OUT"
