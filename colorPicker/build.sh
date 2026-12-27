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
find src -name '*.java' > "$TMP/src.txt"
"$JAVAC" --release 17 -encoding UTF-8 -cp "lib/*" -d "$TMP/classes" @"$TMP/src.txt"

for j in flatlaf-3.8.jar gdx-1.14.2.jar gdx-jnigen-loader-2.5.2.jar gdx-backend-lwjgl3-1.14.2.jar gdx-platform-1.14.2-natives-desktop.jar \
         lwjgl-3.3.3.jar lwjgl-3.3.3-natives-windows.jar lwjgl-3.3.3-natives-macos-arm64.jar \
         lwjgl-glfw-3.3.3.jar lwjgl-glfw-3.3.3-natives-windows.jar lwjgl-glfw-3.3.3-natives-macos-arm64.jar \
         lwjgl-opengl-3.3.3.jar lwjgl-opengl-3.3.3-natives-windows.jar lwjgl-opengl-3.3.3-natives-macos-arm64.jar \
         lwjgl-openal-3.3.3.jar hid4java-0.8.0.jar jna-5.14.0.jar; do
  base="$(basename "$j" .jar)"
  mkdir -p "$TMP/u/$base"
  (cd "$TMP/u/$base" && "$JAR" xf "$DIR/lib/$j")
  cd "$TMP/u/$base"
  find . -type f | while IFS= read -r f; do
    rel="${f#./}"
    name="$(basename "$f")"
    [ "$rel" = "META-INF/MANIFEST.MF" ] && continue
    [ "$name" = "module-info.class" ] && continue
    case "$name" in *.SF|*.RSA|*.DSA) continue ;; esac
    case "$rel" in
      META-INF/versions/*) case "$base" in flatlaf-*) ;; *) continue ;; esac ;;
      META-INF/services/*) ;;
      META-INF/*) rel="META-INF/$base/${rel#META-INF/}" ;;
    esac
    target="$TMP/fat/$rel"
    mkdir -p "$(dirname "$target")"
    if [ -e "$target" ]; then
      cmp -s "$f" "$target" || { echo "Duplicate with different content: $rel ($base)"; exit 1; }
    else
      cp "$f" "$target"
    fi
  done
  cd "$DIR"
done

cp -R "$TMP/classes/." "$TMP/fat/"
for lic in lib/LICENSE-* lib/NOTICE-*; do
  [ -e "$lic" ] && cp "$lic" "$TMP/fat/META-INF/"
done
if [ -d assets ]; then cp -R assets "$TMP/fat/assets"; fi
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
