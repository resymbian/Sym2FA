#!/usr/bin/env bash
# Download the pinned J2ME toolchain into sdk/ (CLDC/MIDP stubs and ProGuard).
set -eu

ROOT="$(cd "$(dirname "$0")/.." && pwd)"
SDK="$ROOT/sdk"
mkdir -p "$SDK"

BASE_MAVEN="https://repo1.maven.org/maven2"

download() {
    url="$1"
    out="$2"
    if [ ! -f "$out" ]; then
        echo "==> Downloading $(basename "$out")..."
        curl -fsSL "$url" -o "$out"
    fi
}

download "$BASE_MAVEN/org/microemu/microemu-cldc/2.0.4/microemu-cldc-2.0.4.jar" \
    "$SDK/microemu-cldc-2.0.4.jar"
download "$BASE_MAVEN/org/microemu/microemu-midp/2.0.4/microemu-midp-2.0.4.jar" \
    "$SDK/microemu-midp-2.0.4.jar"

if [ ! -f "$SDK/proguard-7.4.2/lib/proguard.jar" ]; then
    download "https://github.com/Guardsquare/proguard/releases/download/v7.4.2/proguard-7.4.2.zip" \
        "$SDK/proguard-7.4.2.zip"
    unzip -q -o "$SDK/proguard-7.4.2.zip" -d "$SDK"
    rm -f "$SDK/proguard-7.4.2.zip"
fi

echo "==> SDK bootstrap complete."
