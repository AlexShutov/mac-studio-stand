#!/bin/sh
set -eu
DIR="$(cd "$(dirname "$0")" && pwd)"
cd "$DIR"
./mvnw -q -DskipTests package
echo "Built: $DIR/color-picker.jar"
