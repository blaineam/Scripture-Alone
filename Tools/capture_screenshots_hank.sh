#!/usr/bin/env bash
#
# The same captures as capture_screenshots.sh, driven by Hank (see _shared/screenshots/hank-capture.sh):
# iPhone, iPad and Apple Watch, the English base set plus each big-8 locale, in Tools/scripturealone.shots.json.
# Same environment: SHOT_LOCALES="en-US fr-FR", ENGLISH_BIBLE=BSB (English without the NASB), SHOTS_DIR.
# Usage: ./Tools/capture_screenshots_hank.sh [all|iphone|ipad|watch]
#
# THE NASB TEXT MUST NEVER BE SHOWN TO AN AI SYSTEM (docs/lockman/README.md): this only writes PNGs.
set -euo pipefail
PROJECT_ROOT="$(cd "$(dirname "$0")/.." && pwd)"
cd "$PROJECT_ROOT"
# shellcheck disable=SC1091
source "$PROJECT_ROOT/../_shared/screenshots/hank-capture.sh"

BUNDLE_ID="com.blainemiller.ScriptureAlone"
WATCH_BUNDLE="com.blainemiller.ScriptureAlone.watchkitapp"
PROJECT="ScriptureAlone.xcodeproj"
SCHEME="ScriptureAlone"

# The English set shows what a new install opens to: the NASB 2020 once Tools/prepare_licensed_local.sh has put it
# (and the seed that opens it) into the local build; otherwise the ASV.
if [ -n "${ENGLISH_BIBLE:-}" ]; then
    echo "note: English shows the $ENGLISH_BIBLE (ENGLISH_BIBLE override)" >&2
elif [ -f "$PROJECT_ROOT/ScriptureAlone/Resources/Packages/NASB2020.sabible" ] &&
    ! grep -q 'masked: \[UInt8\] = \[\]' "$PROJECT_ROOT/ScriptureAlone/Generated/ContentKeySeed.swift" 2>/dev/null; then
    ENGLISH_BIBLE=NASB2020
else
    ENGLISH_BIBLE=ASV
    echo "note: the NASB 2020 isn't in the local build, so English shows the ASV" >&2
fi
export ENGLISH_BIBLE

# SHOT_LOCALES picks the sets (default: English + big 8); English is the base set, the others go to <key>/<locale>/.
read -r -a WANT <<<"${SHOT_LOCALES:-en-US zh-Hans ja de-DE fr-FR es-ES ko pt-BR it}"
export HANK_BASE=false; HANK_LOCALES=""
for l in "${WANT[@]}"; do if [ "$l" = en-US ]; then HANK_BASE=true; else HANK_LOCALES="$HANK_LOCALES $l"; fi; done
export HANK_LOCALES HANK_BASE

OUT_DIR="${SHOTS_DIR:-$PROJECT_ROOT/screenshots}"
SCENES_FILE="Tools/scripturealone.shots.json"
HANK_SHOTS_ARGS="--allow-commands"
CAP_SKIP_BASE=1   # never wipe a key's folder: the locale sets live inside it (Hank overwrites by file name)
export CAP_SKIP_BASE
# Dedicated simulators, so this rig never shares a device (or its status-bar breadcrumbs) with another app's rig.
DEVICES=(
    "Scripture Alone Shots iPhone 17 Pro Max|com.apple.CoreSimulator.SimDeviceType.iPhone-17-Pro-Max:iphone-6.9"
    "Scripture Alone Shots iPad Pro 13-inch (M5)|com.apple.CoreSimulator.SimDeviceType.iPad-Pro-13-inch-M5-12GB:ipad-13"
    "Scripture Alone Shots Apple Watch Series 11 (46mm)|com.apple.CoreSimulator.SimDeviceType.Apple-Watch-Series-11-46mm:watch-46mm"
)
case "${1:-all}" in
    all) ;; iphone) export CAP_DEVICES="iphone-6.9" ;; ipad) export CAP_DEVICES="ipad-13" ;; watch) export CAP_DEVICES="watch-46mm" ;;
    *) echo "usage: $0 [all|iphone|ipad|watch]" >&2; exit 2 ;;
esac

hank_build_install() {  # udid key
    local udid="$1" key="$2" derived="/tmp/scripture-alone-shots-dd-$2" app bundle
    mkdir -p "$derived"
    if [ "$key" = watch-46mm ]; then
        xcodebuild -project "$PROJECT" -scheme ScriptureAloneWatch -configuration Debug \
            -destination "platform=watchOS Simulator,id=$udid" -derivedDataPath "$derived" CODE_SIGNING_ALLOWED=NO build >"$derived/build.log" 2>&1 \
            || { echo "  watch build failed; tail of $derived/build.log:" >&2; tail -30 "$derived/build.log" >&2; return 1; }
        app="$derived/Build/Products/Debug-watchsimulator/Scripture Alone.app"; bundle="$WATCH_BUNDLE"
    else
        xcodebuild -project "$PROJECT" -scheme "$SCHEME" -configuration Debug \
            -destination "platform=iOS Simulator,id=$udid" -derivedDataPath "$derived" CODE_SIGNING_ALLOWED=NO build >"$derived/build.log" 2>&1 \
            || { echo "  build failed; tail of $derived/build.log:" >&2; tail -30 "$derived/build.log" >&2; return 1; }
        app="$derived/Build/Products/Debug-iphonesimulator/Scripture Alone.app"; bundle="$BUNDLE_ID"
    fi
    xcrun simctl bootstatus "$udid" -b >/dev/null 2>&1 || true
    xcrun simctl terminate "$udid" "$bundle" >/dev/null 2>&1 || true
    xcrun simctl uninstall "$udid" "$bundle" >/dev/null 2>&1 || true
    xcrun simctl install "$udid" "$app"
}
XCODEGEN=1
hank_capture
