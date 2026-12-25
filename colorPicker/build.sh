#!/bin/sh
set -eu
DIR="$(cd "$(dirname "$0")" && pwd)"
cd "$DIR"
if [ -n "${JAVA_HOME:-}" ]; then
  JAVAC="$JAVA_HOME/bin/javac"
  JAR="$JAVA_HOME/bin/jar"
else
  JAVAC="javac"
  JAR="jar"
fi
TMP="$(mktemp -d)"
mkdir -p "$TMP/classes" "$TMP/fat"
(cd "$DIR" && find "src" -name '*.java' > "$TMP/src.txt")
"$JAVAC" --release 17 -encoding UTF-8 -cp "lib/flatlaf-3.8.jar" -d "$TMP/classes" @"$TMP/src.txt"
(cd "$TMP/fat" && "$JAR" xf "$DIR/lib/flatlaf-3.8.jar")
rm -f "$TMP/fat/META-INF/MANIFEST.MF" "$TMP/fat/module-info.class"
cp -R "$TMP/classes/." "$TMP/fat/"
cp "$DIR/lib/LICENSE-FlatLaf-Apache-2.0.txt" "$TMP/fat/META-INF/LICENSE-FlatLaf-Apache-2.0.txt"
cat > "$TMP/MANIFEST.MF" <<'EOF'
Manifest-Version: 1.0
Main-Class: ru.macstudio.colorpicker.ColorPickerApp
Implementation-Title: Mac Studio Color Picker
Implementation-Version: 1.0
Multi-Release: true

EOF
"$JAR" --create --file "$DIR/color-picker.jar" --manifest "$TMP/MANIFEST.MF" -C "$TMP/fat" .
rm -rf "$TMP"
echo "Built: $DIR/color-picker.jar"
