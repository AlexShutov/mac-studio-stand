#!/bin/sh
DIR="$(cd "$(dirname "$0")" && pwd)"
cd "$DIR"
if [ -x "./mac/runtime/bin/java" ]; then
  JAVA="./mac/runtime/bin/java"
elif [ -x "./runtime/bin/java" ]; then
  JAVA="./runtime/bin/java"
elif [ -x "./runtime/bin/java.exe" ]; then
  JAVA="./runtime/bin/java.exe"
elif [ -n "${JAVA_HOME:-}" ]; then
  JAVA="$JAVA_HOME/bin/java"
else
  JAVA="java"
fi
if [ -z "${COLOR_PICKER_OUT:-}" ]; then
  COLOR_PICKER_OUT="$DIR/colors.json"
  export COLOR_PICKER_OUT
fi
APP="./mac/dist/Mac Studio Color Picker.app"
APP_BIN="$APP/Contents/MacOS/Mac Studio Color Picker"
APP_JAR="$APP/Contents/app/color-picker.jar"
if [ "$(uname -s)" = "Darwin" ] && [ -x "$APP_BIN" ] && [ -f "$APP_JAR" ] \
    && cmp -s "$APP_JAR" "./color-picker.jar" && [ "${1:-}" != "--test" ]; then
  exec "$APP_BIN" "$@"
fi
if [ "$(uname -s)" = "Darwin" ] && [ -f "./assets/app_icon_wb.png" ]; then
  exec "$JAVA" -Xdock:icon="./assets/app_icon_wb.png" -jar "./color-picker.jar" "$@"
fi
exec "$JAVA" -jar "./color-picker.jar" "$@"
