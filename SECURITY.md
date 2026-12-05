# Security

Scripture Alone is a quiet, private Bible. It has no accounts, no ads and no tracking, and we want
to keep it that way. If you find something that could weaken that, we would like to hear about it.

## How to report a problem

Please report it privately, so it can be fixed before anyone can misuse it:

1. Open this repository's **Security** tab.
2. Choose **Report a vulnerability**.
3. Tell us what you found, how to reproduce it, and which version or commit you tested.

Please do not open a public issue or share details elsewhere until a fix is out. Please leave
your own notes, API keys and anything personal out of the report; made-up examples are enough.

## What to expect

- A reply within a few days.
- A fix as quickly as we can make a safe one.
- Credit in the release notes, unless you would rather stay unnamed.

## What is in scope

- **Your data and keys:** highlights, notes and settings that sync through your own iCloud, and the
  API keys kept in the Keychain (Android: Keystore). Anything that sends them anywhere else, or
  exposes them.
- **Family sharing:** the invite-only shared notes and what the people you invite can see.
- **Share links:** the link format in [docs/share-links.md](docs/share-links.md), and anything that
  lets a link reveal more than the verse it carries.
- **Imports and downloads:** USFM and ePub imports, the translation catalogue and downloaded Bible
  databases. Think parsers that can be crashed or tricked, and downloads that are not checked.
- **Protected translations:** the signed, encrypted package format in
  [docs/encrypted-translations.md](docs/encrypted-translations.md).
- **The online key guide:** the in-app browser that helps you set up a Bible API key, and anything
  that lets another site read your key.
- **The Android app and the watch and widget extensions.**

## What is not in scope

- Someone who already has your unlocked device or your iCloud account.
- Bible text errors. Those are welcome as ordinary issues.

## Supported versions

Only the latest release gets security fixes. Please update before reporting, if you can.

Thank you for helping keep this a safe place to read.
