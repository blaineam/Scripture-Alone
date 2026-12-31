<p align="center">
  <a href="https://wemiller.com/apps/scripture-alone/"><img src="docs/readme/icon.png" width="128" height="128" alt="Scripture Alone's app icon: a sunrise over an open Bible"></a>
</p>

<h1 align="center">Scripture Alone</h1>

<p align="center"><b>The Word, and nothing in the way.</b></p>

<p align="center">
  <a href="https://apps.apple.com/app/id6813729762"><img src="docs/readme/app-store.png" height="44" alt="Get it on the App Store"></a>&nbsp;
  <a href="https://play.google.com/store/apps/details?id=com.blainemiller.scripturealone"><img src="docs/readme/google-play.png" height="44" alt="Get it on Google Play"></a>&nbsp;
  <a href="https://wemiller.com/apps/scripture-alone/"><img src="docs/readme/website.png" height="44" alt="See more on the website"></a>
</p>

<p align="center">
  <img src="docs/readme/hero.webp" width="100%" alt="Four Scripture Alone screens: John 3 with the words of Christ in red, a verse made into a picture, a map of the places in Acts, and a sermon slide turned into a note">
</p>

Most apps greet you with something to tap, buy or answer. This one opens to the page you were reading.

Scripture Alone is a free Bible for iPhone, iPad, Mac, Apple Watch and Android. It has no ads, no accounts and nothing for sale, and it will stay that way. It's made to help people study God's word and grow closer to Christ.

## What's inside

- **The whole Bible, offline.** The words of Christ are in red, poetry is set as poetry, and footnotes are a tap away.
- **Help with hard passages.** Follow cross-references, read John Calvin, John Gill and Jamieson-Fausset-Brown, or see the Hebrew and Greek word by word.
- **A verse for today.** Anxious, grieving, waiting? Topics gathers passages for 72 things people go through.
- **Sermon notes.** Photograph the slide, and your note starts with its title and passages filled in.
- **A Bible to hand down.** Save your highlights and notes, with a dedication, as one file your family can open and read.
- **Nine languages.** Each comes with a whole Bible of its own: 和合本, 文語訳, Lutherbibel 1912, Louis Segond, Reina-Valera 1909, 개역한글, Bíblia Livre and Riveduta, beside the English ones.

## The translations

The NASB 2020 is there from the moment you install, by permission of [The Lockman Foundation](https://www.lockman.org). The NASB 1995, the American Standard Version, the Berean Standard Bible and the King James Version are one download away. You can add many more, or a Bible file you already own.

## Yours alone

Your highlights and notes sync only through your own iCloud. On Android they stay on your device. There are no trackers, and nobody is counting what you read.

## Get it

[The App Store](https://apps.apple.com/app/id6813729762) has it for iOS and iPadOS 26 or later, Macs with Apple silicon, and Apple Watch. [Google Play](https://play.google.com/store/apps/details?id=com.blainemiller.scripturealone) has it for phones and tablets with Android 10 or later, and for Wear OS. There's also [an illustrated guide](https://github.com/blaineam/Scripture-Alone/releases/download/user-guide/UserGuide-en.pdf).

## Build it yourself

You need a Mac with Xcode 27.

```sh
git clone https://github.com/blaineam/Scripture-Alone.git
cd Scripture-Alone
python3 ci_scripts/write_content_key_seed.py
open ScriptureAlone.xcodeproj
```

The third line writes an empty stand-in for a file that isn't in this repository. Licensed translations aren't here either, so your build opens to the American Standard Version.

[The building guide](docs/BUILDING.md) covers tests, tools and Android. [How it works](docs/HOW-IT-WORKS.md) explains every feature and where its data comes from.

## Lend a hand

Corrections, ideas and pull requests are all welcome. [Open an issue](https://github.com/blaineam/Scripture-Alone/issues), or read [how to contribute](CONTRIBUTING.md) first. We keep things kind here, and the [code of conduct](CODE_OF_CONDUCT.md) says how. For a security problem, please use **Report a vulnerability** on the Security tab.

## License

The code is free software under the [GNU AGPL, version 3 or later](LICENSE), with [an exception for app stores](LICENSE-EXCEPTIONS.md). The name, icon and artwork stay with Scripture Alone, as [TRADEMARKS.md](TRADEMARKS.md) explains.

The Bible texts and commentaries in this repository are in the public domain, and so are Nave's Topical Bible and the Natural Earth base map. A few parts are CC BY 4.0: the Bíblia Livre, the cross-references and place data from [OpenBible.info](https://www.openbible.info), and the Hebrew and Greek dictionary entries from [STEPBible](https://www.stepbible.org). [The sources page](docs/HOW-IT-WORKS.md#sources-and-licenses) names each one. The pictures above show the Berean Standard Bible.

<p align="center"><sub>Made by <a href="https://wemiller.com">Blaine Miller</a>, along with <a href="https://wemiller.com/apps/">a whole family of apps</a>.</sub></p>
