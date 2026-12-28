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
exec "$JAVA" -jar "./color-picker.jar" "$@"
