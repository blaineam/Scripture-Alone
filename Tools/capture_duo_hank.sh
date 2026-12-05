#!/usr/bin/env bash
#
# The same Duo captures as capture_duo.sh (every scene once, on the panel DUO_PLAN in .local-screenshots.conf assigns it; English plus
# CAP_LOCALES through launch arguments only), driven by Hank (see _shared/screenshots/hank-capture.sh: hank_capture_duo). Same
# precondition: two booted iPhone Duo simulators, one folded and one unfolded; this never boots or shuts one down.
# Output: screenshots/iphone-duo-cover/ and iphone-duo-inner/ (+ <locale>/ with CAP_LOCALES). (CAP_SCENES-style retakes stay in capture_duo.sh.)
set -euo pipefail
PROJECT_ROOT="$(cd "$(dirname "$0")/.." && pwd)"
cd "$PROJECT_ROOT"
SHARED=""; d="$PROJECT_ROOT"
while [ "$d" != "/" ]; do [ -d "$d/_shared/screenshots" ] && { SHARED="$d/_shared"; break; }; d="$(dirname "$d")"; done
[ -n "$SHARED" ] || { echo "could not locate _shared" >&2; exit 1; }
# shellcheck disable=SC1091
source "$SHARED/screenshots/hank-capture.sh"
# shellcheck disable=SC1091
source "$PROJECT_ROOT/.local-screenshots.conf"
BUNDLE_ID="com.blainemiller.ScriptureAlone"
SCHEME="ScriptureAlone"; PROJECT="ScriptureAlone.xcodeproj"
SCENES_FILE="Tools/scripturealone-duo.shots.json"
OUT_DIR="${HANK_DUO_OUT:-$PROJECT_ROOT/screenshots}"
XCODEGEN=1
BUILD_SDK="none"
export CAP_APP_NAME="Scripture Alone"
# The English set shows the NASB 2020 once Tools/prepare_licensed_local.sh has put it into the local build, otherwise the ASV;
# ENGLISH_BIBLE=BSB gives an English set that is safe to review. THE NASB TEXT MUST NEVER BE SHOWN TO AN AI SYSTEM.
if [ -z "${ENGLISH_BIBLE:-}" ]; then
    if [ -f "$PROJECT_ROOT/ScriptureAlone/Resources/Packages/NASB2020.sabible" ] &&
        ! grep -q 'masked: \[UInt8\] = \[\]' "$PROJECT_ROOT/ScriptureAlone/Generated/ContentKeySeed.swift" 2>/dev/null; then ENGLISH_BIBLE=NASB2020; else ENGLISH_BIBLE=ASV; fi
fi
export ENGLISH_BIBLE
HANK_SHOTS_ARGS="--allow-commands"
export HANK_BASE=true; [ "${CAP_SKIP_CLEAN:-0}" = 1 ] && HANK_BASE=false
[ "${CAP_SKIP_CLEAN:-0}" = 1 ] && CAP_SKIP_BASE=1
hank_capture_duo
