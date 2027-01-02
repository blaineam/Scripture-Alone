# Changelog

## 1.4.9

- **Fixed: section headings from online translations no longer read as verse text.** Translations read through API.Bible (the NKJV among them) mark their headings in many ways: without a level number (`s`, `q`), or at a level the app didn't know (`s5`, `ms4`, `sd1`). Every heading and poetry marker in the USFM standard is now read for what it is, so selecting, copying, sharing, searching or listening to a verse no longer takes the heading with it, and a heading before verse 1 appears. A table right after a heading keeps its verses, and a psalm title that is itself a verse can be quoted. Saved chapters are fetched again once. iPhone, iPad, Mac and Android. Reported by @cdborinstein ([#33](https://github.com/blaineam/Scripture-Alone/issues/33)).
- **Fixed: red letters and combined verses in online translations.** The words of Jesus stay red after an italic or small-capital word inside them, and verses a translation prints together (6-7) are no longer read as part of the verse before. iPhone, iPad, Mac and Android.
- **Security.** A church reading-plan feed has a size limit, the app and each of its extensions carry a privacy manifest, and the Android build checks the Gradle it downloads.
- **QA: iPhone and iPad UI suites pass again.** Three tests had fallen behind the app or the simulator: reading plans are opened from the bottom bar, the word-by-word test downloads the Original Languages pack and scrolls to its attribution, and the Verse Numbers switch is pressed rather than tapped (the iOS 27 simulator drops a momentary tap on a switch in the iPad popover). No change to the app.
- **QA: iPhone coverage is measured again.** The app and watch targets build as one plain executable in Debug (`ENABLE_DEBUG_DYLIB: NO`). Xcode's stub plus `.debug.dylib` split hid the app's code from the unit-test coverage report (35% instead of 64%). No change to shipped builds.

## 1.4.8 (Android)

- **Android: a crash on phones whose Keystore can't reopen its own key.** Play vitals reported an `AEADBadTagException` while the home-screen widgets were opening a Bible: the sealed content key wouldn't open, and neither would a freshly sealed one. When the Keystore can't hold the key, the app now derives it from its built-in seed for that use, so the translation still opens. Android only.

## 1.4.7 (Wear OS)

- **Wear OS: complication ANR.** Play vitals reported an ANR in the Verse of the Day complication. The platform asks for the picker preview on the main thread, and that read the verse list from storage under a lock the real data request can hold. The preview now uses the list only if it is already in memory and otherwise shows a built-in Psalm 23:1, so it never waits. A test holds the lock from another thread and checks the preview still returns. Wear OS only.

## 1.4.6 (Wear OS and Apple Watch)

- **The watch reads Scripture in your language without a phone.** A Korean (or Chinese, Japanese, German, French, Spanish, Portuguese, Italian) watch showed a translated interface over an English Bible until the phone had downloaded and sent that language's Bible, so a watch used alone, or before the phone finished, looked entirely English. The watch app now carries compact editions of all eight languages' Bibles, copies the one for the device's language on first launch and opens to it when no Bible has been chosen; a Bible the phone sends later replaces it, and removing it on the watch keeps it removed. The app grows by about 12 MB to download. The Apple Watch app does the same (about 36 MB more on the watch). A reader who already picked a Bible keeps it.

## 1.4.5 (Android)

- **Lint clean.** Dates, numbers and labels read the live locale and resources, so a language or display-size change while the app is open shows at once. The Activity lookup uses `LocalActivity`, the API 33 string conversion is replaced, byte-order marks in the importers are explicit escapes, and the remaining lint rules that are false positives are suppressed with a reason. Android only.

## 1.4.4 (Android and Wear OS)

- **Security hardening from code scanning.** The Android widget clock receiver now ignores any action it is not registered for, and a downloaded user-guide package is checked again to stay inside its staging folder as it is written. Release scripts and a topic-label cleanup got safer pattern handling. No change to what you see.

- **Android toolchain.** Gradle 9.9.3, Android Gradle Plugin 9.5.3 (built-in Kotlin), Kotlin 2.4.21, Compose BOM 2026.11.01
  (compiled against API 37.1; the app still targets 36), play-services-wearable 20.0.1 and the other library updates
  (Navigation, coroutines, serialization, Tink, DataStore, CameraX, Wear tiles, Guava, Robolectric; the JVM test PDF reader now uses
  PDFBox 3.0.8 and `Loader.loadPDF`; AppSearch moved to the 1.1.0 release). The shrunk release builds keep libraries' reflective constructors again (`android.r8.strictFullModeForKeepRules=false`): without it AGP 9 made them crash at launch. Android only.

- **Android text fields, clipboard and slider moved to the current Compose APIs.** The search, note, form and key fields now use Compose's state-based text fields (one shared `ValueTextField`), the copy buttons use `LocalClipboard`, and the share designer's colour sliders use `SliderState`. Behaviour is unchanged; the deprecation warnings that were being silenced are gone, so they fail the build again. Android only.

- **The watch's Topics screens are now translated** into Spanish, French, Italian, Portuguese, Japanese, Korean and Chinese. They were
  English-only in those languages (Android lint flagged 14 missing strings). Wear OS only.

## 1.4.3 and earlier

- **Fixes a crash in the Wear OS Verse of the Day tile.** If the watch let the tile's service go while a request to draw
  the tile was still on its way, the app ended (RejectedExecutionException, reported through Google Play). The late
  request is now answered like any other. Wear OS only.

- **The app can no longer crash while opening because a chapter loaded very quickly.** The first load starts while the
  reader is still being set up. When its reads finished at once, the rest ran before some of the reader's own state
  existed, ending the app. Startup now runs after all of it is in place. Android only.

- **Compare Translations no longer closes the app when what it is comparing changes.** With verses on screen, choosing
  another translation starts a new load, and the list could be rebuilt before the screen had caught up, ending the app.
  The list is now handed the verses it was drawn with. Android only.

- **A library kept in memory is never mirrored to iCloud.** When the app cannot open its library on disk it keeps one in
  memory so the Bible stays readable. That store still got an iCloud mirror, which fails without an iCloud account and
  closes the store under it; the next save then ended the app ("No eligible connection available"). The same thing broke
  eleven screen tests on a simulator with no account. In-memory stores now have no mirror. iPhone, iPad and Mac.

- **Round Wear OS watches: nothing is cut off by the edge of the screen.** Verses, notes and messages ran the full width of
  the list, so on a round watch the ends of the lines near the top and bottom were cut by the circle, and the time sat on
  top of the text (Google Play's Wear OS quality check turned 1.4.2 down for it). Running text now keeps a margin a round
  screen can hold, the bands at the very top and bottom where a line would still be cut are faded out, lists start below
  the time and their last row scrolls up clear of the bottom, and a book's chapter buttons are three across instead of
  four. Square watches are unchanged. Wear OS only.

- **The Wear OS app reads its library off the main thread when it opens.** A slow read of the watch's storage at launch
  could leave the app without a window long enough for the system to call it unresponsive (one "not responding" report,
  Galaxy Watch8 Classic). The report carried no stack, so this removes the one piece of storage work the launch did on the
  main thread rather than a proven cause. Wear OS only.

- **A download an old copy of the app can no longer get says to update.** When a newer version is out, the App Store can
  stop offering an older copy its downloads; Commentary then failed with the system's own text (the pack's identifier and
  size in bytes). It now says this version may be too old and to update from the App Store, and the Commentary tab adds an
  "Update Scripture Alone" button beside Try Again. Being offline still asks for a connection, and a full device is not
  blamed on the app's version. iPhone, iPad and Mac.

- **Fixes a crash when opening the Wear OS app.** On Galaxy Watch 4, 5 and 6, Wear OS refuses the app a read of its
  reduce-motion setting, and the watch app ended as its first screen opened. It now opens and treats the refusal as
  "motion is fine". Wear OS only.

- **Fixes a crash at launch on iPhone and iPad.** If iOS suspended the app while it was opening your notes and highlights
  (which it can do when it starts the app in the background), it ended the app instead of letting it finish. Opening the
  library now holds the app awake until it is done. iPhone and iPad.

- **Importing the Stuttgarter Erklärungsbibel (and other Deutsche Bibelgesellschaft ePubs).** The importer now reads that
  publisher's markup: chapter ids `cref-<chapter>` and verse ids `vref-<chapter>-<verse>` with the `bvn`/`bcn` classes (a
  verse span with no id is still a verse, read from its number), German book names ("1. Mose", "Offenbarung") in chapter
  labels, bridged verses (3-4), verses split in two (40a, 40b), and `span.va` alternative numbers left out of the text.
  The running commentary (`p.ip`) between the scripture paragraphs is kept as study notes on the verses it discusses, no
  longer folded into verse text, and the EPUB 3 endnote files are ignored. This was "No Bible text was found" on Android
  and the same on iPhone, iPad and Mac. (#7)
- **German Joel and Malachi keep their own chapters.** German Bibles divide Joel into four chapters and Malachi into
  three; an import with Joel 4 merged it into Joel 3. An import numbered the German way is now renumbered to the usual
  division, so verses line up with search, cross-references and the other translations: Joel 3:1-5 becomes 2:28-32,
  Joel 4 becomes 3, Malachi 3:19-24 becomes 4:1-6. On iPhone, iPad, Mac and Android. (#7)
- **Topics on Wear OS.** The phone's Topics directory is on the watch: browse the life themes grouped as on the phone, each with
  its number of passages, or find one by speaking it or typing it on the system input screen. The search uses the same names and
  search words as the phone, in the watch's language ("Angst" finds "Angst & Sorgen", "Furcht" and "Angst vor der Zukunft").
  A topic's passages are read one at a time in the Verse of the Day's look, in the watch's translation, with "3 of 12": swipe left
  for the next passage (or tap Next passage), swipe right to go back to the topics. After the last passage, Start over or All
  topics. English and German; other languages show English for now. Nave's Topical Bible stays on the phone. Wear OS only.

- **Guided ESV setup.** Online Translations now has a single "Use the ESV online" switch. It opens Crossway's own
  sign-up pages in a guide that dims the page and highlights the next thing to tap, fills in the application form,
  signs you in, agrees to Crossway's terms on your behalf, submits it, then finds, checks and saves your key. You
  enter your own details and complete Crossway's reCAPTCHA. Your email and password are held in memory only long
  enough to sign you in, and no Crossway session is kept afterwards. Arrow keys and ‹ › buttons step back and forward
  through the guide. On iPhone, iPad, Mac and Android.

## 1.2.4 (2026-10-27)

- **Your reading plans in the car.** With two or more plans started, Listen has a "Reading Plans" list: choose a plan and
  today's reading in it plays. A church plan with a weekly study (Disciples Church's Saturday study) adds a "Weekly Study"
  row that reads the latest message aloud — fetched when the phone is online, else the last one it kept. CarPlay and Android Auto.

- **Android Auto: a reading you start from the car is no longer silenced by a phone set to vibrate.** Listen mutes itself when
  the phone is silenced (the verses are followed on screen); in a car the phone is in a cupholder and the car's volume decides,
  as on CarPlay. The system's announcement of the ringer when Listen starts no longer re-mutes it either.
- **Android Auto: choosing something in the car no longer starts John 1.** A row chosen on the car's screen arrives as
  set-item, prepare, play, and the play's resume came back as "continue", replacing the choice a moment later; it always read where
  the reader left off. The car's **search box** (typed or spoken) is now answered: it offers the passage, today's reading or
  "continue" it understood as a row to play. Google's assistant on the car's home screen ("Hey Google, play John 3 on Scripture Alone")
  does not hand the app a passage — Gemini answers that it needs "Spotify or a supported media app" (Google's Media Actions
  partner programme) — so spoken passages go through the car's search box, whose microphone sends the words straight to the app.

- **Android Auto: "Read John chapter 1 in Scripture Alone" works.** Google Assistant hands the app its words with the verb
  and the app's name still on them, and the app only understood a bare reference — so "read John chapter 1 in Scripture
  Alone" found nothing. It now takes the verb, the app's name, "the book of" and "the gospel of" off, understands spoken
  numbers ("Psalm twenty three", "a hundred and fifty", "chapter one"), numbered books ("first John", "the second letter to
  the Corinthians"), "chapter 3 of John", and a book alone as the whole book ("read the book of Romans"). "Continue" and
  "read something" carry on where you left off, and so does a car's or headset's play button when nothing is playing. It
  also reads the assistant's structured title, album and playlist when the words come that way, and when a request can't be
  found the car now says so (before, only the phone's screen did). Android Auto only; CarPlay's Siri path is unchanged.

## 1.2.2 (2026-10-27)

- **Scripture Alone in the car.** On CarPlay and Android Auto the app reads aloud from the car's own screen: today's reading
  from your plan (Spurgeon's meditation included), where you left off, any book and chapter, or a favorite — with the car's
  play, pause and skip, and a speed button. A favorite plays on through the rest of your favorites as a playlist. In a car the Silent switch no longer mutes Listen. Ask Siri in CarPlay, or Google Assistant in Android Auto — “Play John 3:16–21 in Scripture Alone”. The player shows the app icon and the Bible version's name. On iPhone and Android.

## 1.2.1 (2026-10-25)

- **Reading plans, further ahead.** A church's plan that you follow now shows the days still to come, not just
  today's: the app finds where the church last read the same passages and lays what followed on the days ahead,
  marked *Expected* until the real post appears. For Disciples Church the days come straight from the church's published yearly plan (the PDF on its Download Plan page). Reading Plans has its own button in the bottom bar, beside
  Listen. Read Aloud on a weekly study or a meditation now opens the player on the page and marks the paragraph
  (and, on iPhone, iPad and Mac with a system voice, the word) being read. On iPhone, iPad, Mac and Android.

## 1.2.0 (2026-10-24)

- **Reading plans.** Read through the Bible in a year (in order, or in the order it happened), or one chapter
  a day through any book; or follow a church's plan — Disciples Church's daily reading is built in, and you can
  paste the address of any WordPress site or feed whose posts name the day's passage. Only the schedule comes
  from the site, and it is kept on your device so it works offline: every passage is read in your own
  translation. Today shows what to read, with Read, Listen and Mark as Read; missed days wait under Catch Up, and
  a streak counts the days in a row. Set a daily reminder, and Listen reads the day's passages aloud. A church's
  weekly study can be fetched on demand, read aloud, and kept for offline reading, with a link back to the
  church. Spurgeon's *Morning and Evening* — a morning and an evening meditation for every day, in his own words, with the verse in your translation and read-aloud — is included for English devices, and the Disciples Church plan is one tap away in Add a Plan. Reading Plans is in the translation menu. The Shortcuts app gains **Start Today's Reading** (it takes the
  Siri phrase *Add to Favorites* had; that action stays in Shortcuts). On iPhone, iPad, Mac and Android.
## 1.1.7 (2026-10-18)

- Fixed a crash that could happen the first time the app opened on some Android phones, when the reader and a
  widget both set up the notes database at once. On Android.

## 1.1.6 (2026-10-12)

- **Optimized for iPhone Duo.** Unfolded, the reader's two columns, the study and notes panels beside the text, and
  the map use the full width of the inner display; folded, every screen fits the cover display. The app is
  rebuilt on the iOS 27.1 SDK and the store listing gains iPhone Duo previews and the new header and
  search-result images. No other changes. On iPhone.

## 1.1.5 (2026-10-10)

- More PDF Bibles import. The PDF reader now follows layouts it used to give up on: a book's title
  set barely larger than its headings, chapters printed as "1:1", verse numbers set in the line a
  little smaller than the text, notes gathered at the end of each book (now kept as footnotes on
  their verses), psalms headed "PSALM 2", a book title centred across both columns, and narrow
  single-column pages. A PDF with no copyright page that names a translation the app knows in its
  title or file name now carries that publisher's notice instead of asking for one. On iPhone,
  iPad, Mac and Android.
- An imported translation that marks no words of Christ takes them from the BSB, and the BSB is
  now downloaded for it when neither the BSB nor the KJV is on the device yet (once, about 15 MB;
  offline, the import goes on without red letters). Files set with straight quotation marks
  ("…") now carry red letters through speeches that run over several verses, as files with
  curly ones did. A book's last page, with only a line or two in its right-hand column, is read
  in column order. On iPhone, iPad, Mac and Android.

## 1.1.4 (2026-10-08)

- Minimize the Listen player without stopping it. The chevron on the player's top edge (or a swipe
  down on it, or ⌥⌘L — Ctrl+Alt+L on Android and Chromebooks) folds the player into the Listen
  (headphones) button in the toolbar: nothing is left over the text, and reading goes on — the verse
  stays marked, the columns keep turning, the lock screen keeps its controls. The button shows the
  session: filled while reading, an outlined ring while paused, and a small bell badge when Silent
  mode (silent or vibrate on Android) muted it. Tap it to bring the full player back, with Unmute
  when muted; ✕ in the player still stops. When reading ends or listening is stopped (on Android,
  also from the notification) the button goes back to Listen, and each new Listen opens the full
  player. VoiceOver and TalkBack read the button as "Listening — Ephesians 2:3, expand player" (or
  Paused). All nine languages. On iPhone, iPad, Mac and Android.

- A better verse image. The designer opens on a row of ready-made **Styles** — each a background
  with the text color, shadow and typeface made for it, so one tap gives a finished card:
  Parchment, Watercolor, Golden Hour, Linen, Night, Bokeh, Dawn, Lattice, Mist, Film, Contour,
  Dusk, Canvas, Sage, Tide, Ink, Stone, Sand, Blush, Olive and Minimal. The grounds are drawn on
  the device from code (paper fibres and grain, linen and canvas weaves, film grain, a watercolor
  wash, soft bokeh, a golden-hour light leak, a fine lattice and contour lines, plus soft solids,
  two-tones and duotones) — no image files — and stay crisp at the 2160-pixel export. **Customize**
  (one tap down) holds the background (Clean and Textured), the text color (Automatic, five colors
  that suit the background, or any color), the shadow (None, Soft, Strong) and the typeface,
  alignment and what to show. The text color follows the background until you pick one. Every card
  is checked for contrast against the background as drawn — 4.5:1 on its average, 3:1 on its
  busiest patch — and a picked color that wouldn't read is nudged darker or lighter (or given a
  soft shadow), with a note saying so. The last design is remembered (and synced with your other
  devices on iPhone, iPad and Mac); share links carry the nearest of the web's eight templates.
  VoiceOver and TalkBack name every style, background and color; all nine languages. Shortcuts'
  Create Verse Image can use any of the styles. On iPhone, iPad, Mac and Android.

- Importing a USFM zip or a PDF with no copyright line no longer says "That ePub carries no
  copyright line": the message now says "That file", whatever the format. All nine languages. On
  iPhone, iPad, Mac and Android.
- A damaged USFM zip — or one with an oversized file or password-protected contents — is no longer
  called an ePub when it's refused: "That file is damaged", "That archive contains an implausibly
  large file", "That file's contents are password-encrypted". All nine languages. On iPhone, iPad,
  Mac and Android.
- The watch's Translation screen names the phone's translation as the phone does ("NASB 1995",
  or an import's own abbreviation) when it can't show it, instead of an internal name like
  "NASB1995". On Apple Watch and Wear OS.
- Wear OS: the watch no longer keeps a database open for every translation the phone sends it.
- Favorite a verse on Wear OS. A passage on the watch has a heart, as on Apple Watch: tap it to add
  the verse to your favorites or take it off. The phone keeps your library, so the tap goes to the
  phone (when it's out of reach, as soon as it's back) and the watch shows the heart filled at once.
  The watch's Favorites list now says you can favorite there too. On Wear OS.
- Remove a translation from Wear OS. The watch's Translation screen lists the Bibles your phone sent
  under Remove from Watch; the watch's own Bible stays. One you remove doesn't come back by itself:
  choose it again on the phone to send it again. On Wear OS.
- Two more app shortcuts on Android (long-press the icon): Listen, named for the chapter you're
  reading ("Listen to John 3") and kept current as you read, and Create Verse Image, which opens the
  designer on today's verse. Both work from Google Assistant too. On Android.
- Scan Slide finds the slide's screen by its text on Android, as on iPhone: the bright shape that
  holds the words you photographed — not a bigger lit doorway or window — is straightened, and with
  no screen around the text the photo is cropped to the text. On Android.
- The slide camera on Android focuses where you tap, and only the shutter takes the picture. Phones
  with an ultra-wide camera get a 0.5× zoom step. On Android.
- Favoriting a verse on Android gives a light tap you can feel, as on iPhone (following the phone's
  touch-feedback setting). On Android.
- Ctrl+S saves the verse image to Photos from a keyboard on Android. On Android.
- Imported Bibles of up to 16 MB now travel with your Android backup to a new phone, after your
  settings, notes and keepsakes, while they fit Google's 25 MB backup allowance; larger ones need
  importing again. The Translations screen says so under Added by You. On Android.
- Select a reference anywhere on Android ("Rom 8:28") and choose Open in Scripture Alone, or share
  text to Scripture Alone: the passage opens; text that isn't a reference is searched for. A Verse of
  the Day tile for Quick Settings shows today's reference and opens it. On Android.
- A licensed translation can be kept off watches entirely. A sealed package's signed terms gain a
  `wearables` term — `allowed` or `prohibited` — set with `--no-wearables` when packaging
  (`Tools/package_translation.py build|licensed`, or `build_bibles.py --licensed … --no-wearables`)
  and covered by the package's signature, so it can't be stripped or flipped. With it, the iPhone
  and Android phone never send the translation to the watch, nor any of its text (the Wear OS
  snapshot of favorites, highlights and notes then carries references only); the Apple Watch and
  Wear OS refuse to open such a package, refuse one sent to them and delete one they find; the
  watch's translation list leaves it out and says why when the phone is reading it ("NASB1995 on
  your iPhone isn't available on the watch: its licence doesn't allow it", in all nine languages);
  and Verse of the Day, complications and tiles fall back to the daily list's own translation. A
  package without the term behaves exactly as before, so nothing changes for the NASB, whose
  agreements cover watches. A watch app never bundles a package licensed off wearables: the Wear OS
  build falls back to the ASV, and both release pipelines stop and say so. iPhone, iPad and Mac
  read such a translation as before. `python3 Tools/sabible_wearables.py <package>` prints the term
  without a key. On iPhone, Apple Watch, Android and Wear OS.

- Android reads in columns on a wide screen, as iPhone, iPad and Mac do. A phone held sideways, a
  tablet, an unfolded foldable or a wide Chromebook window shows the chapter as a spread of two
  columns, turned with a swipe or the bottom bar's arrows (Previous / Next Page), and past the last
  spread on to the next chapter. The columns run from just under the top bar to just above the bottom
  one; the selection bar, Listen and Now Playing float over the last lines while they're up. Lines are
  never cut at a column's foot, and a section heading never ends a column alone. Highlights, notes,
  footnotes, selecting verses and TalkBack work as before, and Listen turns the page to follow the
  verse it is reading. A phone held sideways gets the one-line header ("EPHESIANS 2"). Turning the
  phone keeps your place. Appearance → Columns on Wide Screens turns it off. Portrait phones read
  as before. Ephesians 2 (BSB) on a phone held sideways: 9 lines on the first spread instead of 1
  clear line; on a tablet held sideways, 30 instead of 13. On Android.

- An iPhone held sideways reads in two columns whatever the system text size. On iPhone the
  reader's text is the size you set times the system text size, and the columns wanted 18 ems each
  on a pane at least 360 points tall: an iPhone Pro Max lost them at any system text size above the
  default (19 points becomes 21 at the next size up, and two 18-em columns across its 832-point pane
  need 19.8 or less), the height cleared by two points, and an iPhone Pro, or a Pro Max with Display
  Zoom, never got them. Now two columns are set whenever each holds a comfortable line of your font
  at your size (at least 30 characters; 16 in Chinese, Japanese and Korean) and the page between the
  top and bottom bars holds at least six lines a column; otherwise one scrolling column, as before.
  A Pro Max keeps its columns through the three system text sizes above the default; an iPhone Pro
  gets them too. On iPhone, iPad and Mac.

- The floating bars take no room from the page. The selection bar and Listen's Now Playing bar float
  over the text and are gone in a moment, so nothing is kept clear for them: the columns on iPad and
  Mac no longer stop 110 (Mac: 96) points above the foot of the window, and on iPhone and iPad the
  page no longer shrinks while a bar is up. A tap anywhere on a bar stays on the bar instead of
  selecting the verse under it. On iPhone, iPad and Mac; Android's bars already floated.

- In the column reader the bottom bar's arrows turn the page. Previous Page and Next Page move a
  spread at a time and change the chapter only past the first or last spread, as on Android and as
  the Mac's arrow keys already did; in the scrolling reader they change the chapter as before. On
  iPhone, iPad and Mac.

- Listen respects Silent mode. On an iPhone set to Silent (the ring/silent switch or the Action
  button), Listen starts muted: the verse marker moves on as the chapter is read, without a sound,
  your music keeps playing, and the bar says "Silent mode — tap to unmute". Unmute reads aloud for the
  rest of that listening session, with the lock screen's controls; the next Listen asks the phone
  again. iOS has no way to ask for the switch, so the app times a silent system sound, as Haven does.
  On Android, Silent and Vibrate do the same (and moving the ringer while listening applies at once).
  iPad and Mac have no switch and are unchanged. On iPhone and Android.

- Highlights have rounded corners. A highlighted passage was a stack of hard rectangles, one per
  line; now it is one band with its outer corners rounded (about 5 points, scaled to the line), the
  corners where one line meets the next left square, and two lines of poetry a few points apart
  joined into the same shape. The verse being read aloud is tinted the same way. Colours and the
  text's layout are unchanged. On iPhone, iPad, Mac and Android (each paragraph's highlight on
  Android); the watches already drew theirs as rounded blocks.

- A phone held sideways fills the page. Its two columns used to keep 110 points free above the
  bottom bar for the selection and Now Playing bars, which on a screen about 360 points tall left a
  band of empty page and each column five lines; and the chapter's header took half the first
  column. Now the text runs from just under the top bar to just above the bottom one, the header
  is one line ("EPHESIANS 2"), and the floating bars sit over the last lines while they are up.
  Ephesians 2 on an iPhone Pro Max: 13 lines to the first spread instead of 4. Lines are still never
  cut at a column's foot. iPad and Mac, and portrait, are unchanged. Android reads a chapter as one
  scrolling column in either orientation, so it has nothing to change. On iPhone.

- Listen on Android no longer freezes when you skip verses quickly. Some phones' speech engines hold
  up every call for seconds, and Previous / Next waited on them on the screen's own thread until
  Android offered to close the app. Now all speech runs on a thread of its own: a skip answers at
  once, and several quick skips read from the verse you land on. The same on Wear OS. On Android.
- Pictures take less memory on Android: imported study-Bible pictures, slide photos and the User
  Guide's screenshots are decoded at the size they're shown rather than their full size (a large
  photo in the picture viewer goes from 37 MB to 3.3 MB, a guide screenshot from 14 MB to 3.3 MB),
  and an exported share card is let go as soon as it's written. On Android.
- Android draws edge to edge from the first frame on every version, behind the status and
  navigation bars, with the newer AndroidX Activity that doesn't use the window APIs Android 15
  deprecated. In landscape with 3-button navigation, the reader's toolbar, the sheets and the Study
  pane no longer reach under the navigation bar at the side. On Android.
- Development: Soren suites `android-release-smoke` (the R8-minified release on the emulator:
  launch, a chapter, Listen with fast skips, the share card, a photo import, then the instrumented
  tests) and `android-wear` (the watch's release build). The Play workflow uploads R8's mapping
  with each build and has a read-only `probe_production` check. No change for readers.

- Development: UI tests (XCUITest) for every screen on iPhone, iPad (and so the Mac) and Apple Watch —
  the reader, selection, Go To and Topics, translations, Appearance, Notes, Study, Original Language,
  Share, Listen, sermon slides, Keepsake & Export, family sharing, the User Guide; and on the watch
  home, favorites, notes, highlights, books and the translation picker. A DEBUG-only `-UITestMode`
  makes each launch deterministic and offline. Soren suites `ui-iphone`, `ui-ipad` and `ui-watch`.
  No change for readers.

## After 1.0.0, through 1.1.3

- On a phone the passage title is always in the toolbar, so Go To is always a tap away: the
  translation button is a symbol (the translation is checked in its menu), and a book name too long
  for the room left becomes its abbreviation ("1 Thess 5", "Song 2"). iPad, Mac and Android tablets
  still show the translation's abbreviation. On iPhone and Android phones.
- A User Guide, in all nine languages: an illustrated guide to everything the app does — reading,
  Go To and Topics, adding and importing Bibles (with the Reformation Study Bible ePub and the CSB
  pew Bible PDF as known-good imports), step-by-step setup of your own Crossway (ESV) and API.Bible
  (CSB, NKJV) keys, notes and sermon slides, Study, Listen, sharing, keepsakes, widgets and the watch.
  It is drawn natively, so it fits the screen and follows your text size, and it downloads the first
  time you open it (Aa › User Guide), so the app stays small. On first launch a welcome card offers
  it, with Skip. Each device gets its own edition — the iPhone, iPad and Mac editions speak of that
  device (and a Mac's say click, not tap), and Android's is written for Android, with Android
  screenshots, Wear OS and Android's backup. On iPhone, iPad, Mac and Android. `docs/manual/` is the source;
  `.github/workflows/user-guide.yml` builds each language's package (and a PDF for the website) and
  publishes them to the `user-guide` GitHub release.
- The NASB 2020 is the Bible inside the app, and what it opens to — on iPhone, iPad, Mac, Apple Watch,
  Android and Wear OS, and in the widgets and complications. The NASB 1995, the ASV and every other Bible
  download the first time you choose them, so the app itself is smaller. The watches carry the NASB 2020
  themselves and receive any other Bible you read from the phone.
- API.Bible's NASB is no longer listed beside the app's own NASB; if you were reading it, you're moved
  to the app's edition.
- Groundwork for the NASB: the reader can show a footnote with its own mark instead of a letter
  (the NASB's * for a historical present, which explains itself when tapped), and draws Old
  Testament quotations in the New Testament in small caps, on iPhone, iPad, Mac and Android.
- The slide camera looks for the screen the slide is shown on. After the photo is taken, the
  review finds the projector screen, TV or monitor, straightens it out and reads only that, so the
  text in the room around it doesn't get mixed in. "Crop to the screen" in the review turns this
  off to read the whole photo. Photos chosen from the library get the same treatment. The camera
  also has 1×, 2×, 3× and 5× zoom steps to bring a far-off screen close. On Android the camera
  outlines the screen as it finds it, says to zoom in when the screen is small in the frame, and
  zooms with a pinch.
- The slide camera on iPhone works every time it opens, not just the first: it waits until the
  scanner is really running before offering zoom and the shutter, so zooming works, the zoom
  buttons show right away, and the photo is in focus. The review no longer says a slide
  "couldn't be read" when its reading was only interrupted by the camera closing. When the crop to
  the screen finds no text, on either platform, the whole photo is read instead.
- On iPhone the screen is found by the slide's own text: of the rectangles in the photo, the one
  that holds the text is the screen, however small it is across the room, not the biggest one (a
  doorway, a wall). With no rectangle around the text, the review crops to the text itself.
- The iPhone camera's zoom buttons show as soon as the camera does, instead of seconds later; a
  zoom tapped before the camera is ready is put through when it is.
- The iPhone slide camera is a plain camera that opens at once: nothing is read live any more (the
  slide is read from the photo after the shutter), so there's no tapping highlighted text — take
  the photo with the shutter. Its zoom steps are the ones the Camera app shows on that iPhone
  (0.5×, 1×, 2× and its telephoto's, e.g. 4× and 8×), switching lenses as the Camera app does; pinch
  to zoom and tap to focus.
- The German Luther Bible numbers John 10:10–12 as Luther does: "Ich bin der gute Hirte" is 10:11 again (the source text had split 10:10 and run 11 into 12).
- A sermon slide whose title is a short Chinese, Japanese or Korean word (好牧人) keeps it as the
  note's title, instead of passing it over as too short and titling the note from a bullet line —
  on Android as well as iPhone, iPad and Mac.
- The map's place search reads "Find a place" in Spanish, French and Japanese (it said "find a
  passage").
- The App Store and Google Play listings, in all nine languages, now describe Topics, importing
  your own Bibles (ePub, PDF, study-Bible material), the Highlights list, Study's Context and what
  the watch carries. `play-listing.yml` (`scripts/play-listing.mjs`) uploads the Play listing text,
  and optionally its screenshots, for every locale in one edit; it is a dry run unless told not to be.
- The Verse of the Day complication on the watch face reads in the translation the watch is reading, an imported one included.
- On Android, every translation you import is sent to your Wear OS watch too (when its terms
  allow keeping it offline), listed in the watch's translation picker by its abbreviation, and
  removed from the watch when you remove it from the phone. The watch tells the phone what it
  holds, so a watch reinstalled or holding an older copy is sent it again.
- The Verse of the Day on the watch reads in the translation the watch is reading, an imported one included.
- On iPhone, Study's Context tab holds everything Maps & Timeline did — Overview, Map, Timeline
  and Charts — so the reader loses its map button (on iPad and Mac too) and its bottom bar sits balanced. The overview
  map is a still picture (scrolling passes over it; a tap opens the Map view to explore). Study's
  button is an open book.
- On Android too, Study's Context tab switches in place between Overview, Map, Timeline and
  Charts, and its overview map is a still picture — no pan, zoom or zoom buttons, so scrolling
  passes over it — that opens the Map view with a tap anywhere.
- The Wear OS Verse of the Day — home card, tile and complication — reads in the translation the
  watch is reading, from the watch's own copy when the daily list doesn't carry it (the ASV only
  failing that).
- Apple Watch wears the accent colour you chose on your iPhone, and has a Highlights list beside
  Favorites and Notes: every highlighted verse in Bible order, in its colour, a tap from reading.
- The Verse of the Day widget reads in the translation you're reading even when it's one you
  imported (the next two weeks are written for it ahead), and is labelled with its abbreviation.
- Words of Christ carried over to an import are read by its own quotation marks: each quotation
  is His or not as a whole, so a parable turns red from its first word to its last however
  differently it is worded, the narration around a saying stays black, and His words quoted by
  someone else (Paul telling what the Lord said to him) are found too. Checked against the BSB,
  an imported ESV now matches 2,045 of its 2,047 red verses (a PDF 2,028) with none marked
  wrongly. A book in another language, or without English quotation marks, is matched word by
  word as before. Re-import a translation to get it.
- Android reads an import's quotation marks for the words of Christ the same way, with the same
  results: the ESV 2,045 of the BSB's 2,047 red verses, the PDF 2,028, none marked wrongly.
- Android's Notes panel has the Highlights list too — every highlighted verse in Bible order,
  neighbouring verses in one colour as one passage with its colour's dot, tap to go there, long
  press to remove — and Notes, Highlights and Favorites all narrow to All Books, This Book or This
  Chapter.
- On Android, Commentary picks from a menu of full names once there are more than three
  commentaries; a topic opened from Go To's search is kept in Recent Searches (a crisis search
  never is), and Return opens the topic when no verse uses the words typed.
- On an Android phone, a verse you tap with Study open stays above the Study sheet, and the end of
  a chapter can be scrolled clear of it. The highlighter bar stays beneath the sheet.
- The Wear OS app wears the accent colour chosen on the phone and has a Highlights list beside
  Favorites and Notes. Android's Verse of the Day widget reads in an imported translation too (the
  next two weeks are written for it ahead, when its terms allow keeping the text) and is labelled
  with its abbreviation.
- Compare names an imported translation by its abbreviation, not its internal file name.
- "Find my notes", "Show my notes" or "Pull up my notes in Scripture Alone" makes Siri show the
  notes it found, each opening in the app with a tap, instead of only saying how many.
- Notes has a Highlights list beside Notes and Favorites: every highlighted verse in Bible
  order, neighbouring verses in one colour read as one passage, tap to go there, swipe to remove.
  All three narrow to All Books, This Book or This Chapter.
- With more than three commentaries (a library of imported study Bibles), Commentary picks one
  from a menu instead of a row of segments.
- A topic opened from Go To's search is kept in Recent Searches, like a verse opened from it.
- A search that sounds like someone thinking of suicide — "want to die", "suicide", "quiero
  morir", "死にたい" and the like, in all nine languages — shows a crisis card first: a crisis
  line for your country to call (or text, where it takes messages), a directory of lines
  everywhere else, passages of hope, and a reminder to call emergency services if in danger.
- Android: the same crisis card at the top of Go To and the Topics search — call opens the dialer
  with the number filled in, text opens Messages where the line takes texts — with the same
  phrases, helplines and findahelpline.com fallback as iPhone and Mac.
- Android: a PDF page set as a table, each line ending in a count tabbed to the edge of the column
  ("his sons, and his relatives — 12"), no longer mistakes the count for a verse number, so the
  verses after it are no longer lost (a PDF now gives all 31,086 verses, as on iPhone and Mac).
- Android: the same fix for a verse run on without its number after a verse the translation
  leaves out, and the import summary now lists verses left out by the translation on their own,
  apart from Gaps.
- A printing that leaves out a verse with only a footnote mark, then runs the next verse on
  without its number, imports that next verse as its own again (a PDF now gives all 31,086
  verses a modern translation prints).
- Opening the iPhone app no longer risks the watch briefly dropping, then downloading again,
  the translations you imported.
- The import summary no longer repeats, under Gaps, verses it already lists as left out by the
  translation.
- On iPhone, a verse you tap with Study open stays above the Study sheet (and the maps and
  places it opens): the page scrolls it into the part of the screen still showing, and the end of
  a chapter can be scrolled clear of the sheet. The highlighter bar stays with the page,
  beneath the Study sheet, and never floats over the commentary or the maps.
- In Go To, Return opens the topic when the words you typed name one and no verse uses them.
- Topics: a way to find what the Bible says about what you're going through. In Go To there is
  now a Topics row — Anxiety & Worry, Fear, Grief & Loss, Loneliness and more — and See All opens
  72 topics in seven groups, from Depression & Despair and Guilt & Shame to Marriage, Parenting,
  Work, Waiting and God's Presence. Each one gathers a dozen or so well-known passages, shown in
  the translation you're reading; tap one to go there, or press and hold to add it to your
  Favorites, copy it or share it (as far as the translation's publisher allows). Typing a word
  like "anxious", "lonely" or "burned out" in Go To offers the matching topic above the verses, in
  any of the app's nine languages. In English, the directory also holds Nave's Topical Bible from
  A to Z — more than 5,000 topics, each passage a link. On iPhone, iPad, Mac and Android.
- With an imported study Bible, the Commentary tab still offers the bundled commentators
  (Calvin, Gill, and Jamieson, Fausset & Brown) to download, in a row above the study Bible's notes.
- Fixed a crash opening Manage Translations on a Mac.
- The iCloud record types for notes, highlights, favorites, family sharing and imported
  translations are now written down in `Tools/cloudkit/schema.ckdb`, to import with `cktool`.
- On a wide screen — an iPhone on its side, an iPad, a wide Mac window — the reader lays a
  chapter out in two columns, like a printed Bible, and turns page by page with a
  swipe (or the arrow keys, space bar or trackpad on a Mac); swiping past the last page moves
  to the next chapter. Tapping a verse still selects it. Columns can be turned off under
  Appearance, and auto-scroll keeps the single column.
- The import summary lists verses a translation leaves out because the oldest manuscripts
  don't have them (such as Acts 8:37) under their own heading instead of as gaps, so a clean
  file of a modern translation reads as clean.
- Android imports ePubs the way iPhone, iPad and Mac do: study-Bible shapes bring in the whole
  Bible and nothing else (drop-cap chapters, each file's own title, headings above the verse they
  introduce, notes pages, boxed essays, captions and "next book" links kept out of the text, red
  letters wherever the stylesheet colors them), every import is judged by the same quality gate
  and refused with its score when it reads too poorly, and a study Bible titled for itself is
  recognised from its copyright page.
- On Android too, an imported study Bible brings its notes into the Commentary picker (each
  note on every verse it covers, in any language), its book introductions with each book's first
  chapter, its essays at the verse they stand beside, and its maps and pictures under Maps &
  Images in the Context tab, full size on a tap. They go when the translation is removed.
- On Android, an imported translation whose file doesn't mark the words of Christ takes them,
  verse by verse, from the BSB (or KJV) on the device, marking only words that line up closely.
- Android copies and shares by each publisher's own terms too: the verse limit, the whole-book
  and share-of-a-book rules, no verse images where the publisher licenses them separately, no
  sharing where it allows none from an app, and the exact notice with every copy (the short form
  on a verse image, where the publisher accepts one). The import summary says which terms apply,
  and imported translations show their abbreviation, not an internal id, in the pickers.
- On Android, a translation you've imported is used in place of the same translation behind an
  online key, which no longer shows beside it, and an import can be removed with a long press as
  well as with its delete button.
- Android imports Bible PDFs with a text layer too, read from how they are typeset: sizes against
  the file's own body type tell titles, drop caps, verse numbers, headings, footnotes and page
  furniture apart; rows, word spaces and two-column reading order are rebuilt from where each
  glyph sits; words broken across lines are joined (or keep their hyphen) from the book's own
  vocabulary; small capitals come back as LORD; and each footnote finds its verse. Locked and
  copy-protected PDFs are refused, and a PDF meets the same quality gate as any import.
- Importing a Bible PDF on iPhone, iPad and Mac no longer drops or scrambles verses: the gap
  between the columns is found from the text itself, so a short last line or a verse number
  beside the gutter stays in its own column; lines set beside a chapter's large number read in
  order; a verse number stacked in a list or run onto the page's printer mark is found; measures
  like "10 1/2 feet" and a psalm's printed "1" after its title are no longer taken for verse
  numbers; words split by the type ("profi t", "diff icult") or broken across lines are joined,
  while a compound keeps its hyphen; and running heads, headings in two type sizes and double
  footnote marks are recognised.
- An imported English translation whose file doesn't mark the words of Christ gets them from
  the BSB (or KJV) on the device: each verse is matched word for word, and only the words that
  line up with red ones turn red — "Jesus said to him" stays black, "I am the way" turns red. A
  verse that doesn't line up closely, or a translation in another language, is left as it is,
  and a file that marks its own red letters keeps them.
- A study Bible you import brings its study material with it, kept apart from the text: its
  notes appear as a source in the Commentary picker (each note on every verse it covers), book
  introductions and outlines open with each book's first chapter, essays sit at the verse they
  stand beside, and its maps and pictures appear under Maps & Images in the Context tab, full
  size on a tap. The notes are credited to the study Bible's publisher, travel with the
  translation through iCloud, and go when it is removed. Commentary shows for an imported study
  Bible in any language.
- A Bible PDF with a text layer can be imported, read from how it is typeset rather than how
  any one publisher lays it out: the size of its text against its own body type tells book
  titles, chapter drop caps, verse numbers, headings, footnotes and page furniture apart; its
  columns are read in order, whatever side of the sheet; words broken across lines or at
  ligatures are joined from the book's own vocabulary; small capitals come back as LORD; and
  each footnote finds its verse. Locked and copy-protected PDFs are refused.
- Every import is judged before it is kept: chapters whole and in order, and text free of the
  debris a bad read leaves. A file that reads too poorly is refused with its score, and nothing
  is added.
- A translation you've imported is used in place of the same translation behind an online key,
  which no longer shows beside it. Imports can be removed from a long-press or right-click menu
  as well as by swiping.
- Translations you import follow you: each one is kept in your own private iCloud and appears on
  your other iPhone, iPad and Mac when it arrives — nothing is shared with anyone else, launch
  never waits on it, and removing one removes it everywhere.
- Every translation you import goes to your Apple Watch too, not only the one you're reading,
  when its publisher's terms allow keeping it offline. A re-imported translation is sent again,
  one removed on the phone leaves the watch, and the watch lists imports by abbreviation.
- Copying and sharing follow each translation's own published terms. The app knows the
  permissions pages of the ESV, CSB, HCSB, NIV, NKJV, NASB, AMP, LSB, NLT, The Message, NRSV,
  NRSVue, RSV, NET and CEB: its verse limit, whether a whole book or more than half of one may be
  quoted, and the exact notice to carry, which now travels with every copy, share and Shortcut.
  Publishers that license verse art separately (NIV, NKJV, NLT, The Message) have no verse
  images; those that don't allow sharing from an app (NRSV, NRSVue, RSV, The Message) can still
  be copied for your own use. An import is recognised from its copyright page — a study Bible
  titled for itself still quotes as the ESV — and the import summary says which terms apply.
  Imported translations show their abbreviation, not an internal id, in the picker.
- Importing a study-Bible ePub brings in the whole Bible and nothing but the Bible. Chapters set
  as drop caps keep their first verse; each file's own title says which book it is; psalm titles,
  acrostic letters and section headings land above the verse they introduce; indented poetry
  keeps its indent. Study notes, cross-reference letters, boxed essays, map captions,
  concordances, footnote and cross-reference pages, and "next book" links no longer run into
  the text, and the translation's own footnotes keep only their note. Red letters are kept
  wherever the file colors them, under any class name its stylesheet makes red or an inline
  color.
- The commentary picker has an ⓘ that says where each commentator stands — Calvin (Reformed, infant
  baptism, Presbyterian), Gill (Particular Baptist) and Jamieson-Fausset-Brown (Presbyterian and
  Anglican) — so a reader knows whose tradition is speaking on baptism and church-order passages.
- Scripture Alone speaks eight more languages — Simplified Chinese, Japanese, German, French,
  Spanish, Korean, Brazilian Portuguese and Italian — on iPhone, iPad, Apple Watch, the widgets
  and Android. Each language comes with a whole 66-book Bible of its own: the 和合本, the 文語訳,
  the Lutherbibel 1912, Louis Segond, the Reina-Valera 1909, the 개역한글, the Bíblia Livre and the
  Riveduta. The app opens to the ASV at once and switches when the reader's Bible has downloaded;
  it never waits on it. Each Bible keeps its own verse numbering on screen while highlights,
  notes and shared links stay interchangeable between translations. Book names, typed
  references (3章16節, 3장 16절, Joh 3,16), search (Chinese, Japanese and Korean included), the
  study panel's places, people and feasts, the Verse of the Day and Listen all follow the
  reader's language. The commentary and lexicon definitions exist only in English and are hidden
  elsewhere; the Hebrew and Greek keep their words, parsing and Strong's numbers.
- Shortcuts and Siri: open a passage, get a verse in any translation, make a verse image, create
  and find notes, favorite or unfavorite a verse, and open the Verse of the Day. Notes and
  favorites can be added to Spotlight (off until switched on in Settings), and a result opens
  straight to the note or verse. Any standard OSIS reference opens the app — urn:osis:John.3.16,
  scripturealone://open?ref=Ps.23 — as do wemiller.com passage links. Tapping the Verse of the
  Day widget opens that verse.
- Android has the same links, app shortcuts and system search for notes and favorites.
- Settings come back on a reinstall or a new device: the theme, accent colour, typeface, text
  size (kept per iPhone, iPad and Mac), spacing, layout, red letters, the translation, recent
  chapters and searches, study, Listen, share-card and Spotlight choices, the keepsake owner and
  dedication, and the API.Bible translations picked all sync through iCloud key-value storage,
  and apply as soon as they arrive — launch never waits on them. API keys stay in the keychain
  and ride iCloud Keychain; a key saved by an early build as a device-only item is moved over
  once. Voices stay on the device that has them. On Android the same settings return through
  Android's backup, now limited to the reader's settings and library so downloaded Bibles can
  no longer push it over its size limit and skip it altogether; keys stay in Block Store.

- A fresh install always opens to the Bible. The American Standard Version ships inside the app
  again rather than as an asset pack meant to arrive with the install: App Review's iPad launched
  to a spinner that never ended when it didn't. If the ASV ever can't be opened, the reader now
  says why and offers Try Again instead of spinning forever, and a device key that can't be read
  is re-sealed rather than locking the translation away. The app is about 16 MB larger; the BSB,
  KJV, commentary and original languages still download the first time they're chosen.

- Scripture Alone for Android is in closed beta on Google Play: phones, tablets and a Wear OS
  app, built from the same bundled Bibles and study data as the iPhone app. Join the
  scripture-alone-android-beta Google Group, then opt in on Google Play.
- Imported ePub and USFM Bibles come out whole. Words of Christ marked `class="WJ"` are red;
  footnote letters no longer stick to the word before them ("saidb"), and a verse number styled
  as a superscript no longer loses its verse; a line break keeps its space ("children. These");
  a psalm title written straight before verse 1 no longer swallows the verse; soft hyphens are
  removed, so the words they sat in can be searched. Damaged or hostile files are refused rather
  than exhausting memory, and a crashed import leaves no stale journal behind. The bundled
  ASV, BSB and KJV import exactly as before.
- Importing notes from Life Bible or a pasted list no longer invents highlights. A highlight that
  crossed a chapter break (Genesis 1:30–2:2) was filled in verse by verse through every possible
  verse number, nearly a thousand verses that don't exist; it now follows the chapter's real
  length. Six-letter words made of the letters a–f ("decade", "facade") are no longer read as
  highlight colours, and a catalogue listing with a repeated column no longer crashes the app.
- Section headings in an online translation's cached chapters keep their words. API.Bible
  chapters were cached with each heading ("Jesus and Nicodemus" in John 3) stored blank, so
  headings vanished once a chapter was read offline; existing caches are discarded and refetched.
  Words of Christ ending in a space at a verse boundary are no longer dropped.
- A notes export that quotes a copyrighted translation always ends with the publisher's notice.
  It was missing from a single-note Markdown export, from each file of a Markdown folder, and
  from the PDF. The bundled ASV, BSB and KJV are public domain and carry no notice, so no export
  so far was affected; a licensed translation's would have been.
- A verse with two footnotes letters them in reading order. They were lettered "b … a" — the
  markers were inserted from the end of the verse, which is right, but lettered in that same
  reversed pass. 345 verses of the Berean Standard Bible have more than one note, starting at
  Genesis 5:2. The Android port lettered them correctly, which is how this came to light.

## 1.0.0 (in review)

- The Apple Watch reads the ASV, the BSB and the KJV, and follows the translation you are reading
  on your iPhone. It had carried the ASV alone. Each translation the phone bundles now has a
  compact watch edition — verse text and red letters without the phone's layout data or search
  index, about 4.5 MB each — and a Translation row on the watch's home screen picks between them.
  Switch translation on the phone and the watch switches too; pick one on the watch and it keeps
  that until you change the phone again — the most recent choice wins. A translation you imported
  on the phone reaches the watch as well: the phone writes a compact edition of it and sends it
  over WatchConnectivity, but only if its terms allow offline storage, and only if the watch
  doesn't already hold it. Online translations stay on the phone, since their terms forbid storing
  them, and the watch says so rather than silently showing something else.

- Signed, encrypted translation packages (`.sabible`), for a licensed translation a publisher has
  agreed to: a plaintext, Ed25519-signed header carrying the translation's identity and the
  publisher's terms, and a body of chapters sealed one at a time with AES-256-GCM, each bound to
  its package, translation, chapter and the exact header — so a chapter moved between packages, a
  chapter replayed after the terms tightened, and an edited policy all fail rather than pass. A
  package is decrypted a chapter at a time and never as a whole; the terms (copy, share, verse
  images, notes export, hand-off to other apps, offline storage, quotation limit, expiry) are
  enforced by the same `TranslationRights` gate that governs the bundled public-domain texts.
  `Tools/package_translation.py` builds packages on the publisher's own machine and refuses to
  read a key from inside this repository. The mechanism is demonstrated on the bundled ASV and
  BSB; see `docs/encrypted-translations.md`, which also states what the design cannot do.
- A packaged translation is fully searchable, phrases included, without a plaintext index existing at
  any point. Postings carry word positions, so a phrase is an adjacency check rather than a text scan;
  prefixes of three to ten characters have their own postings, so results narrow while typing. The
  postings are bucketed by a keyed hash and each bucket is sealed like a chapter — a hashed-token
  index left in the clear would, for a Bible, let an attacker align frequencies against a public
  edition until every hash was identified. Searching the commonest word in scripture opens one bucket
  of 256 and decrypts at most thirty chapters of 1,189, and the reader counts what it opened so the
  tests can say so.
- The icon's starburst is white, and no longer seams. It had been drawn as a hub rectangle with
  four triangles abutting it, and two independently anti-aliased edges never sum to full coverage
  along the edge they share — so every join showed a hairline, which the layer's glass shading then
  lit. It is one continuous outline now, with no internal edges to seam. The sun is centred in the
  square, and the burst's left and right arms match its top; the bottom still reaches down into
  the sun.

- The app itself is about 37 MB instead of about 124 MB. The Bibles and the study databases are
  Apple-hosted Background Assets now. The American Standard Version arrives with the install, so a
  fresh install reads offline before it has ever reached a network. The Berean Standard Bible and
  the King James Version are listed from the start and download once, the first time you choose
  one — the reader keeps what you were reading, with a banner showing progress, and switches when
  it arrives. The commentary and the original languages download the first time you open them.
  Each is downloaded once and kept: they had been On-Demand Resources, and ODR ties a pack to an
  app *version* — Apple's own words: the system "does not have any notion of understanding whether
  the files in an asset pack are identical across app versions" — so 55 MB came down again after
  every update even though nothing in it had changed. ODR is also deprecated as of iOS 27.

- Cross references no longer wait on the commentary. They lived in the same database, so the
  whole Study panel — references, commentary and even Context — asked for a 44 MB download before
  showing anything. Cross references are now a small database of their own that ships in the app;
  only the Commentary tab asks to download.

- The Hebrew and Greek behind a verse is available in every translation, not only the Berean
  Standard Bible. The word-by-word data is keyed to the BSB's wording, and the whole feature was
  gated on that — so anyone reading the ASV, the KJV, an import or an online translation was denied
  the original languages, the parsing, the Strong's numbers and the lexicon as well, none of which
  depend on the English in front of them. The lookup is offered everywhere now; the English beside
  each word is the BSB's, and the sheet says so rather than leaving it to be noticed.

- Closing the Listen player closes it. The lock-screen and headset transport controls were
  registered once and never switched off, and toggling play from one of them while nothing was
  playing would *start* a new chapter — so a stray command from a headset, a car or a stale
  now-playing entry could restart playback right after you tapped the X, and put the player back on
  screen. Toggling can no longer start a session (that is the toolbar's job), remote commands are
  ignored while the player is closed, and closing it takes the app out of the now-playing role.

- An online translation opens on launch instead of claiming it needs a key. The app installed the
  code that fetches chapters *after* registering the translations — and registering them can
  select one immediately, now that your last translation is restored. So the first fetch of the
  session failed and reported a missing key, when the key was fine and the app simply wasn't wired
  up yet. Switching away and back fixed it, which is the signature of an ordering problem rather
  than a missing key. The order is right now, and installing the fetcher also retries a chapter
  that was waiting on it, so the same mistake can't be reintroduced by rearranging startup.
- Notes can come from any app, not only Life Bible. Paste them, or choose a CSV or text file you
  exported from somewhere else: entries are read by shape — a reference, and the text belonging to
  it — rather than by a list of vendors whose files nobody here has seen. Quoted commas and
  newlines inside a cell are handled, a colour column becomes highlights, a bare reference becomes
  a saved verse, and anything that names no verse is shown to you rather than guessed at.

- Your notes can come with you from Life Bible — the app that used to be called Tecarta Bible.
  Keepsake & Export → Bring Notes From Another App reads the `LifeBibleData.zip` it exports, and
  brings across notes on verses, journal entries, highlights with their colours, and saved verses.
  It says what it found before writing anything, names anything it could not place rather than
  guessing at a verse, and running it twice adds nothing twice.

- The translation you were reading comes back when you reopen the app. Only the bundled
  translations exist at launch — imports arrive from the library and online ones from your keys, a
  moment later — so a reader whose translation was either of those found it missing, and the app
  fell back. Worse, the fallback was written down as though you had chosen it, which destroyed the
  real preference before the translation could arrive: the choice could never return, on that
  launch or any after it. A fallback is no longer mistaken for a choice, and the moment the
  translation registers it is selected.
- The API.Bible translations you picked survive a restart. Which Bibles a key may read is chosen on
  API.Bible's dashboard and identified by opaque ids, and the app only ever learned them from the
  keys screen — so they vanished from the picker until you opened that screen again. The picks are
  remembered now (the ids and names, not the key, which stays in the keychain) and restored at
  launch with no network call. Removing the key still removes the translations.

- An online translation no longer shows the chapter you navigated away from. The toolbar moved to
  the new reference as soon as you turned the page, but the text underneath was the previous
  chapter's until the fetch returned — the right address over the wrong words, which for scripture
  is the worst way to be wrong. The layout now travels with the chapter it was built for, the
  reader refuses to draw a mismatch, and a fetch for a different chapter shows that it is loading.
  Re-reading the chapter already on screen keeps its text, since there is nothing to confuse.

- Online translations have the words of Christ in red, and psalms that look like psalms. Both
  services were being asked for plain text, which is a *rendering* — and everything that makes
  scripture look like scripture is thrown away in making it. Crossway's text endpoint has no
  red-letter option at all, and API.Bible's text output is a flat string. Asked for HTML instead,
  both state their structure outright: the ESV marks the words of Christ and its poetry lines, and
  API.Bible's markup is USFM with the markers as class names — the same vocabulary this app's own
  layout speaks. So an online chapter now arrives with its red letters, its poetry, its psalm
  superscriptions and its headings, rather than as one flat paragraph. Chapters cached under the
  old rules are re-fetched.

- An online translation no longer renders with broken spacing. Both APIs send poetry as hard
  newlines and leading spaces — the shape a terminal would print — and the reader was drawing them
  literally, which produced breaks in the middle of a sentence, stray indents, and two verses
  colliding on one line. That whitespace is now collapsed to ordinary spaces, so an online chapter
  reads as clean prose. It is a real loss for the Psalms, and deliberate: whitespace cannot tell a
  poetic line from a wrapped one, and printing scripture in a shape we guessed at is worse than
  printing it plainly. Chapters cached under the old rules are discarded and re-fetched, so the fix
  reaches passages already read.

- The American Standard Version now ships as a signed, encrypted package instead of a database, and
  it is still the translation the app opens by default. There is no `ASV.sqlite` in the app to fall
  back on: every launch derives the content key, unwraps it from the Secure Enclave, verifies the
  publisher signature and reads chapters decrypted one at a time, and searching it searches a
  sealed index. Nothing about it looks different to a reader, which is the point — the encrypted
  path is the ordinary path now, not a sample sitting beside the real thing.
- Sealing it takes nothing away. The text is public domain, so the package permits everything a
  public-domain text may do — no disabled controls, no quotation cap. That a package can *forbid*
  things, and that the app obeys, is proved separately against packages built to forbid them.
- The reader draws every translation through one seam (`ChapterTextSource`), so a bundled store, an
  imported file, an online translation's cache and an encrypted package are read by the same code
  rather than by four branches that have to be kept in step. Listening, sharing, favourites, notes,
  cross references, commentary, compare and the slide scanner all ask the source rather than
  demanding a SQLite file, so none of them goes quiet on a packaged translation.
- A translation's terms now reach the controls a reader touches. Copy and share are disabled, with
  a line saying whose limit it is and what it is, when a selection is larger than the translation
  allows; exporting notes is refused when its terms forbid carrying the text out; and the Mi Speaks
  hand-off already asked. The terms come from the signed package for a packaged translation and
  from the licence line for everything else — one question, asked the same way.
- On-demand resources now work on the Mac, where they do not exist. `NSBundleResourceRequest` is
  unavailable on macOS, so the Mac build ships every pack inside the app and asks the bundle rather
  than the network; a Mac download is one file either way.
- App icon: a gold sun on the horizon behind the open Bible, with a cross-shaped starburst
  flaring off its rim — the crossing sits on the sun's edge the way a camera flares a light,
  its arms reaching into the sky and its long foot down the sun's face.
- First build: offline ASV, BSB and KJV with full-text search, red letters, section headings,
  poetry and footnotes.
- Reader with paragraph and verse-by-verse layouts, seven typefaces, five themes, adjustable
  size and spacing, and auto-scroll.
- The commentary and the original-language data download the first time you open them, which
  halves the initial install. All three translations, the maps, the timeline and the cross
  references stay in the app, so a fresh install reads scripture offline with no network at all.
- Compare two translations side by side, verse aligned, with a verse only one of them prints
  marked rather than silently shifting the rest.
- Original-language study: select a verse in the Berean Standard Bible to see the Hebrew or Greek
  behind each English word, with transliteration, parsing, Strong's number and the lexicon entry.
- Online translations: the ESV through Crossway's API and the CSB, NASB and NKJV through
  API.Bible, each read with a free key you register yourself. Nobody may give these away, so they
  are read over the network and cached within the publisher's own limit.
- Add a translation: browse the free translations published by eBible.org — over 1,200 in more
  than 1,000 languages, with your own languages first — or import a USFM zip or a DRM-free ePub
  you already own. Nothing is downloaded until you choose something, imported translations stay
  on the device, and anything copy-protected is refused outright. Every import ends with a
  coverage report, so a file that yields half of Genesis says so.
- Accent colour: seven accents (Sunrise, Ember, Olive, Sea, Lapis, Plum, Ink) for verse
  numbers, links, selection and the app's controls, each tuned separately for light and dark
  pages. Under Appearance, beside the themes.
- Feedback, rating and About rows (MillerKit): a guided bug report that carries version and
  device, a link to the other apps, and the privacy policy — no analytics behind any of it.
- Quick passage jump ("jn 3 16", "rom 8:28-39") and book/chapter browsing, with recent chapters
  and recent searches kept between launches — tap a past search to run it again, or clear the list.
- Highlights in five colors and notes on verse ranges, shown inline and in a Notes panel,
  synced through your private iCloud.
- Camera notes: photograph a sermon slide (live text scanner, camera, Photos; image file, paste
  or Continuity Camera on Mac) and review a note titled from the slide, linked to its passages,
  with its other lines as bullets — or add a later slide to an existing note. Recognition runs
  on device; the photo is kept only if you choose to.
- Study mode: turn it on from the toolbar and the Study panel follows the verse you tap. It shows
  ranked cross references with their text (jump there and back, or press and hold to preview) and
  commentary from Calvin, Gill and Jamieson‑Fausset‑Brown with linked references. An About Study
  Resources page lists every source's license and attribution. Everything works offline.
- Maps & Timeline: each chapter's era on a timeline of the biblical periods, an offline map of
  the places it names (tap a place for every verse that mentions it), and charts of the kings
  of Israel and Judah, Paul's journeys, the twelve tribes and the feasts of Israel. Opens in its
  own window on iPad and Mac to sit beside the text.
- Keepsake Bible: make a keepsake of your highlights and notes for family, optionally protected
  with a passphrase; open keepsakes you're given and read them as a read-only "Dad's Bible",
  with their highlights, notes and dedication, kept apart from your own.
- Share with Family: invite named family members to see your highlights, notes and favorites
  live and read-only, through iCloud with no server in between. They read it as "Dad's Bible —
  shared live, updated 5 min. ago", offline too, apart from their own notes. Stop sharing any
  time; family keep the last copy and can save it as a keepsake.
- Export notes as a PDF, Markdown (one file or a folder) or plain text, with verse text, from
  the Notes panel.
- Favorites: tap verses, then the heart. Favorites have their own tab in the Notes panel and
  sync through iCloud.
- Widgets for iPhone, iPad and Mac: Verse of the Day (a hand-picked passage for every day of
  the year, in your translation, with red letters) and Favorites & Notes (rotates through your
  favorited, highlighted and noted verses, with a Next button). Lock Screen widgets on iPhone.
  Tapping a widget opens the passage.
- Apple Watch app: Verse of the Day, favorites, notes, and a reader for the whole ASV, all
  offline and synced through iCloud. Speak reads a passage aloud. Watch face complications
  show the day's reference.
- App icon: an open book as the horizon with the sun rising from its fold, built as a layered
  Liquid Glass icon with light, dark, tinted and clear appearances.
