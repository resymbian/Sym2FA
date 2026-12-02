#!/usr/bin/env bash
# Build sym2fa for MIDP 2.0 / CLDC 1.1 phones.
#
#   ./tools/build.sh
#   ./tools/build.sh -Version 2.1.0
#
# Output: dist/sym2fa-<version>.jar and .jad. The MIDlet is compiled against
# CLDC/MIDP plus the small compile-only stubs in stubs/ for JSR-75 (file
# import) and JSR-135/234 (camera QR scanner). Those stubs are never packaged:
# the phone firmware provides the real implementations.
set -eu

ROOT="$(cd "$(dirname "$0")/.." && pwd)"
VERSION="$(cat "$ROOT/VERSION")"
VENDOR="resymbian"
MIDLET="hotpants.Midlet"

while [ $# -gt 0 ]; do
    case "$1" in
        -Version) VERSION="$2"; shift 2 ;;
        -Vendor)  VENDOR="$2"; shift 2 ;;
        -h|--help) sed -n '2,12p' "$0"; exit 0 ;;
        *) echo "unknown option: $1" >&2; exit 2 ;;
    esac
done

# --- toolchain --------------------------------------------------------------
if [ -z "${JDK8_HOME:-}" ] && [ -n "${JAVA_HOME:-}" ]; then
    JDK8_HOME="$JAVA_HOME"
fi

if [ -n "${JDK8_HOME:-}" ] && [ -x "$JDK8_HOME/bin/javac" ]; then
    JAVAC="$JDK8_HOME/bin/javac"
    JAVA="$JDK8_HOME/bin/java"
    JAR="$JDK8_HOME/bin/jar"
elif [ -x "$ROOT/../resygram/.tools/jdk8/bin/javac" ]; then
    JDK8_HOME="$ROOT/../resygram/.tools/jdk8"
    JAVAC="$JDK8_HOME/bin/javac"
    JAVA="$JDK8_HOME/bin/java"
    JAR="$JDK8_HOME/bin/jar"
else
    JAVAC="javac"
    JAVA="java"
    JAR="jar"
fi

if [ -n "${MIDP_CP:-}" ]; then
    BOOT_CP="$MIDP_CP"
elif [ -f "$ROOT/sdk/microemu-cldc-2.0.4.jar" ]; then
    BOOT_CP="$ROOT/sdk/microemu-cldc-2.0.4.jar:$ROOT/sdk/microemu-midp-2.0.4.jar"
else
    BOOT_CP="$ROOT/../stube/sdk/microemu-cldc-2.0.4.jar:$ROOT/../stube/sdk/microemu-midp-2.0.4.jar"
fi

RT_JAR=""
if [ -n "${JDK8_HOME:-}" ]; then
    if [ -f "$JDK8_HOME/jre/lib/rt.jar" ]; then
        RT_JAR="$JDK8_HOME/jre/lib/rt.jar"
    elif [ -f "$JDK8_HOME/lib/rt.jar" ]; then
        RT_JAR="$JDK8_HOME/lib/rt.jar"
    fi
fi
if [ -n "$RT_JAR" ]; then
    BOOT_CP="$BOOT_CP:$RT_JAR"
fi
if [ ! -f "${BOOT_CP%%:*}" ]; then
    echo "CLDC/MIDP jars not found: $BOOT_CP" >&2
    echo "Run ./tools/bootstrap.sh or set MIDP_CP=..." >&2
    exit 1
fi

if [ -n "${PROGUARD_JAR:-}" ]; then
    PROGUARD="$PROGUARD_JAR"
elif [ -f "$ROOT/sdk/proguard-7.4.2/lib/proguard.jar" ]; then
    PROGUARD="$ROOT/sdk/proguard-7.4.2/lib/proguard.jar"
else
    PROGUARD="$ROOT/../stube/sdk/proguard-7.4.2/lib/proguard.jar"
fi
if [ ! -f "$PROGUARD" ]; then
    echo "ProGuard not found: $PROGUARD (run ./tools/bootstrap.sh or set PROGUARD_JAR)" >&2
    exit 1
fi

BUILD="$ROOT/build"
CLASSES="$BUILD/classes"
PREVER="$BUILD/preverified"
DIST="$ROOT/dist"
rm -rf "$CLASSES" "$PREVER" "$BUILD/stubs" "$BUILD/stubs.jar"
mkdir -p "$CLASSES" "$PREVER" "$BUILD/stubs" "$DIST"

# --- compile-only API stubs (JSR-75 / JSR-135 / JSR-234) ---------------------
echo "==> compiling compile-only API stubs"
find "$ROOT/stubs/src" -name '*.java' | sort > "$BUILD/stub-sources.txt"
"$JAVAC" -source 1.3 -target 1.1 -nowarn -encoding UTF-8 \
    -bootclasspath "$BOOT_CP" -d "$BUILD/stubs" @"$BUILD/stub-sources.txt"
"$JAR" cf "$BUILD/stubs.jar" -C "$BUILD/stubs" .

# --- compile ----------------------------------------------------------------
find "$ROOT/src" -name '*.java' | sort > "$BUILD/sources.txt"
echo "==> compiling $(wc -l < "$BUILD/sources.txt") source files"
"$JAVAC" -source 1.3 -target 1.1 -nowarn -encoding UTF-8 \
    -bootclasspath "$BOOT_CP" -classpath "$BUILD/stubs.jar" \
    -d "$CLASSES" @"$BUILD/sources.txt"

# --- preverify --------------------------------------------------------------
echo "==> preverifying"
PG_ARGS=("-injars" "$CLASSES" "-outjars" "$PREVER" "-microedition"
         "-dontshrink" "-dontoptimize" "-dontobfuscate" "-dontwarn"
         "-keep" "class $MIDLET { public <init>(); }")
IFS=: read -r -a BOOT_JARS <<< "$BOOT_CP"
for jar in "${BOOT_JARS[@]}"; do
    PG_ARGS+=("-libraryjars" "$jar")
done
PG_ARGS+=("-libraryjars" "$BUILD/stubs.jar")
PG_LOG="$BUILD/proguard.log"
if ! "$JAVA" -jar "$PROGUARD" "${PG_ARGS[@]}" > "$PG_LOG" 2>&1; then
    cat "$PG_LOG" >&2
    echo "ProGuard failed" >&2
    exit 1
fi
grep -Ev '^(ProGuard|Copyright|^$)' "$PG_LOG" || true

if ! find "$PREVER" -name '*.class' | grep -q .; then
    echo "preverification produced no classes" >&2
    exit 1
fi

# --- package ----------------------------------------------------------------
cp -R "$ROOT/res/." "$PREVER/"

ARTIFACT="sym2fa-$VERSION"
MANIFEST="$BUILD/MANIFEST.MF"
cat > "$MANIFEST" <<EOF
Manifest-Version: 1.0
MIDlet-1: sym2fa, /icon32.png, $MIDLET
MIDlet-Name: sym2fa
MIDlet-Version: $VERSION
MIDlet-Vendor: $VENDOR
MIDlet-Icon: /icon32.png
MIDlet-Description: HOTP/TOTP codes on a feature phone, with TXT key import.
MIDlet-Permissions: javax.microedition.media.control.VideoControl.getSnapshot
MIDlet-Permissions-Opt: javax.microedition.io.file.FileConnection
MicroEdition-Configuration: CLDC-1.1
MicroEdition-Profile: MIDP-2.0
Nokia-MIDlet-On-Screen-Keypad: no
Created-By: sym2fa build
EOF

JARFILE="$DIST/$ARTIFACT.jar"
"$JAR" cfm "$JARFILE" "$MANIFEST" -C "$PREVER" .
SIZE=$(wc -c < "$JARFILE" | tr -d ' ')

cat > "$DIST/$ARTIFACT.jad" <<EOF
MIDlet-1: sym2fa, /icon32.png, $MIDLET
MIDlet-Name: sym2fa
MIDlet-Version: $VERSION
MIDlet-Vendor: $VENDOR
MIDlet-Icon: /icon32.png
MIDlet-Description: HOTP/TOTP codes on a feature phone, with TXT key import.
MIDlet-Permissions: javax.microedition.media.control.VideoControl.getSnapshot
MIDlet-Permissions-Opt: javax.microedition.io.file.FileConnection
MIDlet-Jar-URL: $ARTIFACT.jar
MIDlet-Jar-Size: $SIZE
MicroEdition-Configuration: CLDC-1.1
MicroEdition-Profile: MIDP-2.0
Nokia-MIDlet-On-Screen-Keypad: no
EOF

echo "==> $JARFILE ($SIZE bytes)"
echo "==> $DIST/$ARTIFACT.jad"
