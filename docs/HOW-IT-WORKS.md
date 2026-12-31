# How Scripture Alone works

The long tour: every feature, where its data comes from, and what stays private. For the short version, start with the [readme](../README.md). To build the app, see [Building Scripture Alone](BUILDING.md).

The App Store and Google Play editions open to the NASB 2020, by permission of [The Lockman Foundation](https://www.lockman.org). A build made from this repository carries no licensed text and opens to the American Standard Version, which is why this page calls the ASV the default.

## What's here

- **Offline text** — the American Standard Version (default), Berean Standard Bible and King
  James Version are bundled as SQLite databases with full-text search. All three are public
  domain. The ASV's words of Christ are aligned from the KJV it revised; its section headings
  come from the BSB.
- **Nine languages** — English plus Simplified Chinese, Japanese, German, French, Spanish, Korean,
  Brazilian Portuguese and Italian, each with a whole 66-book Bible of its own (和合本, 文語訳,
  Lutherbibel 1912, Louis Segond, Reina-Valera 1909, 개역한글, Bíblia Livre, Riveduta), downloaded
  on first launch and drawn with its own verse numbering. See [docs/localization.md](localization.md).
- **Reader** — paragraph or verse-by-verse layout, poetry indentation, words of Christ in red,
  footnotes, seven typefaces, five themes (Auto, Light, Sepia, Dark, Black), Dynamic Type,
  auto-scroll that carries on into the next chapter.
- **Add a translation** — browse eBible.org's free catalogue (filtered to your own languages) or
  import a USFM zip or DRM-free ePub you own. Imports are local to the device and never synced,
  shared or exported; protected files are refused, and no decryption code ships in the app.
- **The ESV, online** — nobody may give the ESV away, so it is read from Crossway's own API with your
  own free key and never ships in the app. One switch (Translations › Online Translations › *Use the
  ESV online*) sets the key up: a guide on Crossway's real pages dims everything but the next step and
  steps back and forward (buttons, or the arrow keys on a keyboard). Turning the switch on is your
  consent for it to agree to Crossway's terms, sign you in on their developer site with the account you
  just made, answer and submit the application, then find, check and save the key. You still enter your
  own details and complete Crossway's "I'm not a robot" check. Your email and password are held in
  memory only long enough to sign in and are never saved; no Crossway cookie, storage or cached page
  outlives the guide; only `esv.org` loads inside it. The key is kept in the Keychain (Android:
  Keystore, carried by Block Store) and up to 500 verses are cached, Crossway's limit. API.Bible keys
  (CSB, NKJV…) are set up by hand, as the User Guide shows. One script,
  [`ScriptureAlone/Shared/ESVKeyGuide.js`](../ScriptureAlone/Shared/ESVKeyGuide.js), serves both apps; see
  [`ESVKeyGuideView.swift`](../ScriptureAlone/Translations/ESVKeyGuideView.swift) and, on Android,
  [`data/online/EsvKeyGuide.kt`](../android/app/src/main/java/com/blainemiller/scripturealone/data/online/EsvKeyGuide.kt).
- **Quick navigation** — type `jn 3 16`, `rom 8:28-39`, `1co13` or a word to search; or browse
  books and chapters. The chapters you've read and the words you've searched wait at the top,
  ready to run again. ⌘L on Mac and iPad keyboards.
- **Topics** — in Go To, passages for what you're going through: 72 themes (anxiety, grief,
  temptation, marriage, waiting, God's presence…), each with a dozen or so well-loved passages in
  the translation you're reading, and found by the words people use ("anxious", "burned out") in
  all nine languages. Searching Go To for such a word offers the topic above the verses. English
  readers also get Nave's Topical Bible from A to Z (5,310 topics, public domain). The themes and
  their passages are listed in [docs/topics.md](topics.md).
- **Highlights and notes** — tap verses to select; highlight in five colors; attach a note to one
  or more verse ranges (a sermon on Romans 8:1–17). Notes show inline beside the verse and in a
  searchable Notes panel.
- **Shortcuts, Siri and Spotlight** — verse lookup in any translation, verse images, notes and
  favorites as App Intents; notes and favorites in Spotlight when switched on; any OSIS reference
  (`urn:osis:John.3.16`) or `scripturealone://open?ref=` link opens the passage.
- **Camera notes** — snap the sermon slide (or pick a photo; on Mac, an image file, the clipboard
  or Import from iPhone) and on-device text recognition starts the note: titled with the sermon
  title, linked to every passage on the slide, with the other lines as bullets. Review and edit
  before saving; later slides add to the same note. The photo is discarded unless you keep it.
- **Reading plans** — Bible in a year (canonical or chronological), book by book, or a church's plan imported
  from its feed (schedule only; the text is your own translation), with progress, catch-up, a streak, daily
  reminders and a read-aloud path (`docs/reading-plans.md`).
- **In the car** — CarPlay Audio and Android Auto read today's plan reading, where you left off, any chapter or a favorite from the car's screen (`docs/car.md`).
- **Listen** — read aloud from the top of the screen or a selection with any installed system voice
  (Premium, Enhanced and Personal Voice included), the spoken verse marked and kept in view, on
  into the next chapter, with speed, sleep timer, lock-screen controls and background audio. On
  iPhone and iPad, [Mi Speaks](https://wemiller.com/apps/mi-speaks/) subscribers can have its
  Studio voices record the chapter instead (see `ScriptureAlone/Listen/MiSpeaksClient.swift`).
- **Favorites** — a heart in the selection bar; a Favorites tab in the Notes panel.
- **Widgets** — Verse of the Day (365 hand-picked passages across the canon, listed in
  [docs/daily-verses.md](daily-verses.md)) and Favorites & Notes, on the iPhone Home and
  Lock Screens, iPad and the Mac desktop. The app writes a small JSON snapshot to its App Group
  for them; widgets never open the Bible databases or the SwiftData store.
- **Apple Watch** — Verse of the Day, favorites, read-only notes, a reader and Speak, with
  complications for the day's reference. Standalone: a compact 4.7 MB ASV ships in the watch
  app, and data syncs through the same private iCloud database.
- **Sync** — SwiftData over the private CloudKit database; reading position and the reader's
  settings (theme, accent colour, typeface, the API.Bible translations picked, and the rest —
  `SettingsSync.swift`) through iCloud key-value storage, so a reinstall or a new device opens
  the way you left it. API keys ride iCloud Keychain. On Android, the same settings come back
  through Android's own backup and the keys through Block Store.
- **Share** — verse images designed on-device (eight templates, three shapes, any of the reader's
  typefaces; save to Photos or share), plain text, or a link that rebuilds the card in any browser
  from the link itself — the verse rides in the URL fragment, so no server stores it. Contract:
  [docs/share-links.md](share-links.md).
- **Study mode** — a toggle in the toolbar. The Study panel follows the verse you tap: ranked
  cross references (OpenBible.info, CC BY 4.0), each with its text in the translation you're
  reading, one tap to jump there and back; and classic commentary from John Calvin, John Gill and
  Jamieson‑Fausset‑Brown (public domain), with the references inside it linked. The panel sits
  beside the text on iPad and Mac, and in a resizable sheet on iPhone. Sources and licenses:
  [docs/study-sources.md](study-sources.md).
- **Maps, timeline and charts** — for the chapter you're reading: its era on a timeline of
  the biblical periods, a map of every place it names (tap one for every verse that mentions
  it), and charts — the kings of Israel and Judah, Paul's journeys drawn on the map, the twelve
  tribes, the feasts of Israel. The map is drawn on-device from bundled Natural Earth data, so
  it works with no connection. On iPad and Mac it opens in its own window to keep beside the
  text. Places are from [OpenBible.info](https://www.openbible.info/geo/) (CC BY 4.0); see
  [docs/context-sources.md](context-sources.md).
- **Keepsake Bible** — make a keepsake of your highlights and notes for family: one file, given by
  AirDrop, Messages, a USB drive or with your will, optionally passphrase-protected. Family open
  it and read your Bible as you marked it, read-only, kept apart from their own notes. The format
  is an open ZIP of JSON ([docs/heir-mode.md](heir-mode.md)).
- **Share with Family** — invite named family members to see your highlights, notes and
  favorites live and read-only, as you keep reading. Your data is mirrored into a CloudKit zone
  in your private iCloud database and shared with a zone-wide, invite-only `CKShare`; family
  read it from their shared database through the keepsake reader ("Reading Dad's Bible ·
  shared live, updated 5 min. ago"), cached for offline reading. Stop sharing any time; family
  keep the last copy and can save it as a keepsake. Design in [docs/heir-mode.md](heir-mode.md).
- **User Guide** — an illustrated guide in all nine languages, drawn natively (it reflows and
  follows Dynamic Type) and downloaded on demand the first time it's opened (Aa › User Guide), with
  a one-time welcome card offering it. Includes how the ESV switch works and step-by-step
  setup of your own API.Bible key. Also a PDF on the website. Source and build: [docs/manual/](manual/README.md).
- **Notes export** — all notes, the ones you've filtered, or one note, as a typeset PDF,
  Markdown (one file or a folder) or plain text, with the verses quoted in your translation.

## Android

A native Kotlin/Compose port for phones, tablets and Wear OS, on
[Google Play](https://play.google.com/store/apps/details?id=com.blainemiller.scripturealone). Without Google Play, the
[APK on GitHub](https://github.com/blaineam/Scripture-Alone/releases/tag/android-v1.0.0-beta.8)
has everything built in (read its notes first). Its source is in [`android/`](../android/); what it does and doesn't
match on iOS is tracked in [docs/android-parity.md](android-parity.md).

## Privacy

- No ads, no trackers, no analytics, no account, and no server of ours holding your data — not
  now, not ever.
- Your highlights, notes, favorites, reading position and settings sync only through your own
  iCloud (the app's private CloudKit database and iCloud key-value storage); API keys you enter
  sync through iCloud Keychain, end-to-end encrypted.
- Keepsakes are files you hand over yourself; nothing is sent anywhere.
- **Share with Family** only happens when you tap *Start Sharing and Invite…*. It copies your
  highlights, notes, favorites, and the name, dedication and translation you choose into a zone
  in *your* private iCloud database, shared read-only with the people you invite — nobody else
  can open it, even with the link. Your reading position, settings and slide photos are never
  shared. What family receive is stored in their iCloud and on their device, apart from their
  own notes. Stop Sharing deletes the shared copy from iCloud. Data travels only between your
  iCloud and theirs, on Apple's servers.
- Camera notes and verse images are processed on device.
- Opening the User Guide downloads it once from this project's GitHub releases (and checks there for
  a newer edition when you open it again); no cookies or identifiers are sent.

## On the way

- **More translations** — the NASB 2020 and NASB 1995 are licensed from The Lockman Foundation, the first publisher to
  license a translation to Scripture Alone, and built in; CSB and LSB licenses have been
  requested from their publishers; the ESV is read online with your own key (above). The NKJV and NIV are not being pursued at this time. Licensed texts will never be committed to this repository. A licensed translation
  ships as a signed, encrypted package (`.sabible`): chapters sealed one at a time with
  AES-256-GCM, terms in a header signed with the publisher's Ed25519 key and enforced by the same
  code that governs the bundled texts, and a sealed search index so a packaged translation is fully
  searchable — phrases included — without a plaintext index ever existing. Read
  [docs/encrypted-translations.md](encrypted-translations.md) for the format, what it does
  not do, and how to check it yourself. The mechanism is not demonstrated on the side: the American
  Standard Version — the app's default translation — ships sealed as `ASV.sabible` with no `.sqlite`
  to fall back on, so every launch exercises it. Being public domain, it grants readers everything;
  enforcement of terms that forbid things is proved separately.

## Sources and licenses

Bible texts and commentaries in this repository are in the public domain, with one exception below. Nave's Topical Bible is in the public domain, and so is the Natural Earth base map.

- **Bíblia Livre:** Bíblia Livre (BLIVRE), Copyright © 2018 Diego Santos, Mario Sérgio e Marco Teles, https://sites.google.com/site/biblialivre/. Licença Creative Commons Atribuição 4.0 (https://creativecommons.org/licenses/by/4.0/). See [the list of Bibles](localization.md#the-bibles).
- **Cross references and place data:** © OpenBible.info, CC BY 4.0. See [study sources](study-sources.md) and [map sources](context-sources.md).
- **Hebrew and Greek:** word data from the Berean Standard Bible Translation Tables, Berean Bible, bereanbible.com (public domain). Dictionary entries from TBESH and TBESG, created by www.STEPBible.org based on work at Tyndale House Cambridge, CC BY 4.0. See [original language data](original-language-data.md).
- **NASB 2020 and NASB 1995:** licensed from The Lockman Foundation ([www.Lockman.org](https://www.lockman.org)). The texts are never in this repository. See [the NASB in Scripture Alone](lockman/README.md).

The code has its own license: the [GNU AGPL, version 3 or later](../LICENSE), with the [additional permissions](../LICENSE-EXCEPTIONS.md).
