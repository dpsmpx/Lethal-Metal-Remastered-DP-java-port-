# Phase 1: original-game parity

- [x] Pin upstream revision and identify original author notices and resource bundle.
- [x] Implement first native Android compatibility layer and reproducible import.
- [ ] Verify first Android compilation and fix missing compatibility methods.
- [ ] Compare boot, credits, main menu, help, options and exit against reference emulator.
- [ ] Compare all original map interactions, player actions, enemies, health, ammo, traps, lifts, triggers, save/load and ending.
- [ ] Verify ARGB4444 transparency, transforms, sprite pixels and HUD with golden screenshots.
- [ ] Verify original audio (MIDI adaptation currently provisional, Nokia ringtone may differ).
- [ ] Verify repeated pause/resume, exit/relaunch, touch cancel, concurrent input, persistence and device performance.
- [ ] Publish verified noncommercial APK with corresponding source, original license notices and documented changes.

The original reference engine includes systems omitted from the optimized 64 KB variant. Preserve the 96×65 virtual screen and 17 Hz timing until reference parity is demonstrated. Do not add levels, HD assets or new mechanics in this phase.

Build locally with JDK 17, Android SDK 35, Gradle 8.9 and Python 3:
```sh
git clone https://github.com/stefandee/lethalmetal.git .upstream
git -C .upstream checkout e0483c7ef81c8a95fff1822264e0d335c79ab365
gradle :app:assembleDebug :app:lintDebug
```

Current limitations: the first bridge is unverified; sound uses upstream MIDI as a provisional adaptation; original single-key behavior remains; no device smoke test has run. The original source is materialized during build from the pinned upstream, not copied into the initial repository. Before APK distribution, publish a complete corresponding-source bundle including upstream sources, patches, scripts and licenses.

## CI signing
Trusted main-branch builds and manual runs on main build and verify a release APK using KEYSTORE_BASE64, KEYSTORE_PASSWORD, KEY_ALIAS and KEY_PASSWORD. Secrets are scoped to signing only; pull requests run unsigned-by-user debug checks. The workflow uploads signed APK, SHA-256 and corresponding source as artifacts, not a public GitHub Release. Signature and compilation remain subject to CI verification.
