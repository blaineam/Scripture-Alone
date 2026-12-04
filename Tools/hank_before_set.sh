#!/usr/bin/env bash
# Run by `hank shots --allow-commands` before each locale set (see scripturealone.shots.json).
#   ios   put that locale's sample slide where the app's temporary directory is (the sermon-notes scene imports it)
#   watch put the Bible edition the watch would have received from a phone where a transfer lands
# Environment from Hank: HANK_LOCALE ("base" = English), HANK_UDID, HANK_VAR_bible.
set -euo pipefail
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
BUNDLE_ID="com.blainemiller.ScriptureAlone"
WATCH_BUNDLE="com.blainemiller.ScriptureAlone.watchkitapp"
locale="${HANK_LOCALE:-base}"; [ "$locale" = base ] && locale="en-US"
bible="${HANK_VAR_bible:-ASV}"

case "${1:-}" in
ios)
    slide="$ROOT/docs/appstore-screenshots/sample-slide.$locale.jpg"
    [ -f "$slide" ] || slide="$ROOT/docs/appstore-screenshots/sample-slide.jpg"
    container="$(xcrun simctl get_app_container "$HANK_UDID" "$BUNDLE_ID" data)"
    mkdir -p "$container/tmp"
    cp "$slide" "$container/tmp/sample-slide.jpg"
    ;;
watch)
    # The watch app carries only the NASB 2020; without it, the English set gets the ASV's edition the same way.
    editions="${TMPDIR:-/tmp}/sa-watch-editions"
    received="$(xcrun simctl get_app_container "$HANK_UDID" "$WATCH_BUNDLE" data)/Documents/Translations"
    mkdir -p "$received" "$editions"
    rm -f "$received"/*-Watch.sqlite
    if [ "$bible" = "ASV" ]; then
        cp "$ROOT/ScriptureAloneWatch/Resources/ASV-Watch.sqlite" "$received/"
    elif [ "$bible" != "NASB2020" ]; then
        [ -f "$editions/$bible-Watch.sqlite" ] ||
            python3 "$ROOT/Tools/build_companion_data.py" --watch-edition "$bible" "$editions/$bible-Watch.sqlite" >/dev/null ||
            { echo "could not build the $bible watch edition" >&2; exit 1; }
        cp "$editions/$bible-Watch.sqlite" "$received/"
    fi
    ;;
*) echo "usage: hank_before_set.sh ios|watch" >&2; exit 2 ;;
esac
