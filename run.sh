#!/usr/bin/env sh
set -eu

ROOT_DIR=$(CDPATH= cd -- "$(dirname -- "$0")" && pwd)
BUILD_DIR="$ROOT_DIR/out"
SOURCES_FILE="$BUILD_DIR/sources.txt"

mkdir -p "$BUILD_DIR"

find "$ROOT_DIR/src/main/java" -name "*.java" | sort > "$SOURCES_FILE"
javac -encoding UTF-8 -d "$BUILD_DIR" @"$SOURCES_FILE"
java -cp "$BUILD_DIR" client.Main
