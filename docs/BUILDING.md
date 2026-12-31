# Building Scripture Alone

Everything for people who want to build, test or change the app. What the parts do is in [How Scripture Alone works](HOW-IT-WORKS.md).

## First build

You need a Mac with Xcode 27.

```bash
python3 ci_scripts/write_content_key_seed.py   # writes an empty stand-in for a file that isn't in the repository
open ScriptureAlone.xcodeproj
```

The project file is made from `project.yml` with [XcodeGen](https://github.com/yonaskolb/XcodeGen). You only need XcodeGen when you change that file. The licensed translations are never in this repository, so your build opens to the American Standard Version.

## Layout

| Path | What |
|---|---|
| `ScriptureAlone/` | The app (SwiftUI, one multiplatform target: iOS 26+, macOS 26+) |
| `ScriptureAloneCore/` | Swift package: canon, passage parser, reference detector, Bible store, keepsake format, family-sharing mirror mapping and diff, Verse of the Day, widget snapshot |
| `ScriptureAlone/Shared/` | App Group bridge to the widgets, deep links, the Verse of the Day list |
| `ScriptureAloneWidgets/` | WidgetKit extension (iOS, macOS) |
| `ScriptureAloneWatch/`, `ScriptureAloneWatchWidgets/` | Apple Watch app and its complications |
| `ScriptureAloneCore/Sources/ScriptureAloneCore/Package/` | The `.sabible` package: reader, policy → rights mapping, writer, encrypted search index, and the source seam the reader draws through |
| `Tools/package_translation.py` | Builds a signed, encrypted package from a store, with keys the tool refuses to read from inside this repository |
| `Tools/build_bibles.py` | Compiles `Data/source/*.zip` (USFM) into `ScriptureAlone/Resources/Bibles/*.sqlite` |
| `Tools/build_companion_data.py` | Builds the widgets' `DailyVerses.json`, `docs/daily-verses.md` and the watch's compact ASV from `Data/daily-verses.tsv` |
| `Data/source/` | Source texts: BSB from berean.bible, ASV and KJV from eBible.org |
| `Tools/build_study.py` | Compiles `Data/source/study/` (cross references, commentary) into `ScriptureAlone/Resources/Study/Study.sqlite` |
| `Tools/build_context.py` | Builds `Resources/Study/Context.sqlite` + `Basemap.bin` from OpenBible.info places, Natural Earth and `Data/context/` |
| `Data/context/` | Authored eras, events, chapter→era map, charts and map labels |
| `Data/topics/` | The curated life themes (references only) and their translations |
| `Tools/build_topics.py` | Checks every theme passage against the BSB and KJV, writes `LifeThemes.json`, the catalog entries, Android's arrays and `docs/topics.md`; builds `Resources/Study/Topics.sqlite` from Nave's Topical Bible (`Data/source/topics/`) |

## Check the data and the core

```bash
xcodegen generate
python3 Tools/build_bibles.py --check
python3 Tools/build_study.py --check
python3 Tools/build_context.py --check   # fetches pinned sources once into Data/cache/
python3 Tools/build_companion_data.py --check
python3 Tools/build_topics.py --check
cd ScriptureAloneCore && swift test
```

The encrypted-package demonstration, on the bundled public-domain texts:

```bash
python3 Tools/package_translation.py demo          # keys and packages in ~/.scripture-alone-demo
python3 Tools/package_translation.py inspect --package ~/.scripture-alone-demo/ASV.sabible
cd ScriptureAloneCore && swift test                # the demo packages are then read by the app's reader
```

### Tests

`cd ScriptureAloneCore && swift test` covers the shared core; the ScriptureAlone scheme's test action
runs the app-layer unit tests (`ScriptureAloneTests`, iOS and macOS). UI tests (XCUITest) cover every
screen and key flow:

```bash
# iPhone and iPad (the iPad run stands in for the Mac, which runs the iPad app)
xcodebuild test -project ScriptureAlone.xcodeproj -scheme ScriptureAloneUITests \
  -destination 'platform=iOS Simulator,name=iPhone 17 Pro,OS=27.0' CODE_SIGNING_ALLOWED=NO
# Apple Watch
xcodebuild test -project ScriptureAlone.xcodeproj -scheme ScriptureAloneWatch \
  -destination 'platform=watchOS Simulator,name=Apple Watch Series 11 (46mm),OS=27.0' CODE_SIGNING_ALLOWED=NO
```

They launch the app with `-UITestMode` (`ScriptureAlone/App/UITestMode.swift`, DEBUG only): an
in-memory store seeded with the demo library (`-noSeed` for an empty one), a fresh install's
settings, no iCloud, WatchConnectivity or network (the eBible.org catalogue is a fixture, the User
Guide behaves as offline), a silent Listen, and always the BSB — never a licensed text. Hooks:
`-uiTestSelect 43:3:16[-17]` selects verses as a tap would, `-uiTestSlide` reads the sample sermon
slide. The watch installs its BSB edition (Debug builds only). Soren runs them all
(`node ../_shared/soren/soren.mjs run "Scripture Alone" ui-iphone ui-ipad ui-watch`).

Android: `./gradlew testDebugUnitTest :shared:test` runs the JVM tests of `:app`, `:wear` and
`:shared`, including whole-app tests under Robolectric (`app/src/test/…/app/`: MainActivity with the
real reader, the sealed ASV opened through an in-memory stand-in for the Android Keystore, and the
real databases through androidx.sqlite's JVM library) and the Wear OS screens. Tests in
`app/src/sharedTest` run both there and on the emulator (`connectedDebugAndroidTest`, inside the
`android-release-smoke` suite).

**Coverage.** Every Soren suite reports line coverage: the core through `scripts/swift-coverage.mjs`
(llvm-cov, `Sources/` only), the app suites from their result bundles (the app's own targets — the
core is the core suite's), Android through JaCoCo (`./gradlew … :app:coverageSummary`, reports in
`<module>/build/reports/coverage/`). The unit and UI suites measure separate builds; for the app's
lines covered by any of them, keep the bundles and add them up:

```bash
SOREN_KEEP_RESULTS=1 node ../_shared/soren/soren.mjs run "Scripture Alone" ios ui-iphone ui-ipad
node scripts/xcode-coverage-union.mjs <the .xcresult paths Soren logged>
```

App Store screenshots come from real simulator captures of DEBUG-only scenes over an invented
demo library (`ScriptureAlone/App/ScreenshotScene.swift`, `ScriptureAlone/Shared/DemoLibrary.swift`),
framed in [Monkr](https://github.com/blaineam/Monkr) with a caption per scene:

```bash
./scripts/update-screenshots.sh --no-upload   # capture iPhone, iPad and Watch, then frame for review
```

Designs and captions live in `docs/appstore-screenshots/`; the rig is `Tools/capture_screenshots.sh`.
