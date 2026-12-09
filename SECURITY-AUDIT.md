# Security Audit

- **Last audit:** 2026-12-09 (AI-assisted, Claude, iterative loop)
- **Audited commit:** f0de5ee554a012deb93df8301b0d4a9d9a513e9e
- **Result:** clean with accepted risks (2 passes; fixes unverified locally, CI to confirm)
- **Method:** see AUDIT-PROMPT.md template (checklist + fix-until-clean loop)

## Findings fixed
| # | Severity | Area | Summary | Fix commit |
|---|----------|------|---------|------------|
| 1 | Low | Memory/DoS | Keepsake ZIP reader (Swift): DEFLATE entries were fully inflated before the declared-size check (decompression bomb); now a bounded chunked inflate, plus a 256 MB whole-archive cap (Kotlin too) | this audit's commit |
| 2 | Low | Memory/DoS | Android keepsake import read the whole picked file unbounded; capped at 128 MB | this audit's commit |
| 3 | Low | Memory/DoS | Android plan-feed fetcher read arbitrary site responses unbounded; capped at 16 MB | this audit's commit |
| 4 | Info | Data exposure | Voice-search query was written to Logcat in release builds (ListenPlaybackService); now debug builds only | this audit's commit |
| 5 | Low | Supply chain | GitHub Actions pinned to commit SHAs (checkout, setup-java, setup-node, upload-artifact, android-actions/setup-android); Dependabot keeps them current | this audit's commit |

## Accepted risks (do not re-raise)
- The sealed-translation content-key seed ships in the app binary on purpose (documented in SealedKeys.kt, ContentKeyVault.kt); it is obfuscation against casual extraction, not a secret.
- Exported Android components (media session service, MEDIA_BUTTON receiver, widget receivers, Wear data-layer listeners, tile/complication services) are required by their platform contracts; deep links resolve to a closed command set.
- Debug-only cleartext exception for localhost / 10.0.2.2 (src/debug network_security_config) and the debug WidgetDemoReceiver never ship in release.
- iOS entitlement aps-environment "development" in the checked-in file is rewritten by distribution signing.

## Owner action required
- None. Branch protection is the owner's call (not changed).

## History
| Date | Commit | Passes | Result |
|------|--------|--------|--------|
| 2026-12-09 | f0de5ee554a012deb93df8301b0d4a9d9a513e9e | 2 | clean with accepted risks |
