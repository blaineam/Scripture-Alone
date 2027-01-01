#!/usr/bin/env python3
"""Static check of what ships in the app: privacy manifests and third-party notices. Reads files only."""
import os
import plistlib
import re
import sys

ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..")

# manifest -> the sources compiled into that bundle
MANIFESTS = {
    "ScriptureAlone/Resources/PrivacyInfo.xcprivacy": {
        "sources": [
            "ScriptureAlone",
            "ScriptureAloneCore/Sources"
        ]
    },
    "ScriptureAloneWidgets/PrivacyInfo.xcprivacy": {
        "sources": [
            "ScriptureAloneWidgets",
            "ScriptureAlone/Shared/AppGroup.swift",
            "ScriptureAlone/Shared/DailyVerseLibrary.swift",
            "ScriptureAloneCore/Sources"
        ]
    },
    "ScriptureAloneAssets/PrivacyInfo.xcprivacy": {
        "sources": [
            "ScriptureAloneAssets"
        ]
    },
    "ScriptureAloneWatch/PrivacyInfo.xcprivacy": {
        "sources": [
            "ScriptureAloneWatch",
            "ScriptureAlone/Persistence/Models.swift",
            "ScriptureAlone/Shared/DemoLibrary.swift",
            "ScriptureAlone/App/UITestMode.swift",
            "ScriptureAlone/Shared/DailyVerseLibrary.swift",
            "ScriptureAlone/Shared/WatchLinkKeys.swift",
            "ScriptureAlone/Shared/AppGroup.swift",
            "ScriptureAloneWidgets/VerseStyling.swift",
            "ScriptureAloneCore/Sources"
        ]
    },
    "ScriptureAloneWatchWidgets/PrivacyInfo.xcprivacy": {
        "sources": [
            "ScriptureAloneWatchWidgets",
            "ScriptureAloneWidgets/VerseOfDayShared.swift",
            "ScriptureAlone/Shared/AppGroup.swift",
            "ScriptureAloneWidgets/VerseStyling.swift",
            "ScriptureAlone/Shared/DailyVerseLibrary.swift",
            "ScriptureAloneCore/Sources"
        ]
    }
}
# file -> text that keeps the manifests and notices in the build
WIRED = {
    "ScriptureAlone.xcodeproj/project.pbxproj": {
        "PrivacyInfo.xcprivacy in Resources": 10
    }
}
# bundled notices -> text they must contain
NOTICES = {}

# Apple's required-reason API categories, as they appear in Swift and Objective-C source.
PATTERNS = {
    "UserDefaults": r"\bUserDefaults\b|@AppStorage\b|\bNSUserDefaults\b",
    "FileTimestamp": r"creationDateKey|contentModificationDateKey|\.creationDate\b(?=\))|\.modificationDate\b|"
                     r"fileModificationDate|\bgetattrlist\b|(?<![\w.])[fl]?stat\([^()\n]*,\s*&",  # C stat(path, &buffer), not helpers so named
    "DiskSpace": r"volumeAvailableCapacity|volumeTotalCapacity|systemFreeSize|\.systemSize\b|\bstatv?fs\(",
    "SystemBootTime": r"\.systemUptime\b|\bmach_absolute_time\b",
    "ActiveKeyboards": r"\.activeInputModes\b",
}

errors = []


def read(path):
    with open(os.path.join(ROOT, path), encoding="utf-8", errors="replace") as handle:
        return handle.read()


def sources(entries):
    for entry in entries:
        full = os.path.join(ROOT, entry)
        if os.path.isfile(full):
            yield entry
        elif os.path.isdir(full):
            for folder, _, names in os.walk(full):
                for name in names:
                    if name.endswith((".swift", ".m", ".mm")):
                        yield os.path.relpath(os.path.join(folder, name), ROOT)
        else:
            errors.append(f"{entry}: listed in this check but missing")


for manifest, spec in MANIFESTS.items():
    try:
        with open(os.path.join(ROOT, manifest), "rb") as handle:
            plist = plistlib.load(handle)
    except Exception as error:  # missing or not a property list
        errors.append(f"{manifest}: {error}")
        continue
    if plist.get("NSPrivacyTracking") is not False:
        errors.append(f"{manifest}: NSPrivacyTracking must be false")
    declared = {}
    for item in plist.get("NSPrivacyAccessedAPITypes", []):
        category = item.get("NSPrivacyAccessedAPIType", "").replace("NSPrivacyAccessedAPICategory", "")
        declared[category] = item.get("NSPrivacyAccessedAPITypeReasons", [])
        if category not in PATTERNS or not declared[category]:
            errors.append(f"{manifest}: bad entry {category!r}")
    for source in sources(spec["sources"]):
        # Comments are dropped so that prose about an API does not count as using it.
        code = re.sub(r"//.*", "", read(source))
        for category, pattern in PATTERNS.items():
            if category not in declared and re.search(pattern, code):
                errors.append(f"{manifest}: {source} uses {category}, which is not declared")

for path, needles in WIRED.items():
    text = read(path)
    for needle, count in needles.items():
        if text.count(needle) < count:
            errors.append(f"{path}: expected {needle!r} at least {count} time(s)")

for path, needles in NOTICES.items():
    if not os.path.isfile(os.path.join(ROOT, path)):
        errors.append(f"{path}: missing")
        continue
    text = read(path)
    for needle in needles:
        if needle not in text:
            errors.append(f"{path}: lacks {needle!r}")


for line in errors:
    print("error:", line)
print(f"checked {len(MANIFESTS)} privacy manifest(s), {len(NOTICES)} notices file(s): {len(errors)} problem(s)")
sys.exit(1 if errors else 0)
