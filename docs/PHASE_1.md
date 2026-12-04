# Phase 1: original-game parity

- [x] Pin upstream revision and identify original author notices and resource bundle.
- [x] Implement first native Android compatibility layer and reproducible import.
- [x] Verify first Android compilation and fix missing compatibility methods (CI 47313250970: success, signed APK artifact present).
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

Current limitations: the bridge compiles but gameplay parity remains unverified; sound uses upstream MIDI as a provisional adaptation; original single-key behavior remains; Android emulator smoke tests have passed, but physical-device testing remains open. The original source is materialized during build from the pinned upstream, not copied into the initial repository. Before APK distribution, publish a complete corresponding-source bundle including upstream sources, patches, scripts and licenses.

## CI signing
Trusted main-branch builds and manual runs on main build and verify a release APK using KEYSTORE_BASE64, KEYSTORE_PASSWORD, KEY_ALIAS and KEY_PASSWORD. Secrets are scoped to signing only; pull requests run unsigned-by-user debug checks. The workflow uploads signed APK, SHA-256 and corresponding source as artifacts, not a public GitHub Release. CI 47313250970 confirmed compilation, lint, signing and artifact generation.

## Lifecycle and resource QA
Added host tests for quick taps, repeated key events and input reset, and structural checks for all four resource containers, tile set and the only original map. The original 17 Hz cadence is preserved using a monotonic clock and a single sleep. Retain the session across Activity recreation, clear input on pause/focus loss, stop the worker on exit, and re-create it after termination. The missing STIT audio chunk is mapped to the author's MIDI; actual sound parity is not claimed. New checks and lifecycle changes require CI and device verification.

## Rendering QA
CI 47315771880 passed the lifecycle/resource/input block. The rendering adapter now uses integer transforms, a reusable raster buffer, density-independent image drawing and a complete 2x sprite raster (correcting the upstream dropped final column). Host tests cover all 65,536 ARGB4444 values, 16 transform combinations, scaling and stride/bounds. Device instrumentation is compiled in CI and included in the debug artifact; to execute it install app-debug.apk and app-debug-androidTest.apk on a test device, then run `adb shell am instrument -w com.dpsmpx.lethalmetal.test/com.dpsmpx.lethalmetal.GraphicsInstrumentation`. This verifies actual Canvas clipping, alpha, scaling, and original sprite/font decoding. Reference-emulator screenshot comparison and HUD/gameplay parity remain open. No gameplay timing or mechanics changes in this block.

## Android runtime QA
CI 47318856183 passed host rendering tests and built the instrumentation APK. The new main-branch CI now also executes the actual Android instrumentation on an API 30 emulator in the same workflow, before signing. It tests original resources, Canvas, checkpoint roundtrip, boot, options/help/credits, new game, loaded player, pause/resume and basic input. Test logs are uploaded even on failure. Atomic RMS saves retain the existing record format, and sound preference is restored at initialization. This does not yet verify all interactions or compare with a reference Nokia emulator. Run instrumentation only on a fresh test installation; the gameplay smoke starts a new game. No public release until runtime QA passes.

## Engine scenario QA
CI 47319652703 completed real Android instrumentation and signed APK verification. Added isolated tests using the original 25x25 map: object roster, initial stats, health/ammo limits, mine damage, terminal/elevator link, bullet registration/bottom boundary, level reload cleanup, checkpoint collision and a real level tick. Corrected stale bullet references on reload, a lower map edge off-by-one, and duplicate initialization after GS_ENDLEVEL. The reference map's end trigger points back to level 1; retain that original behavior for now rather than silently replacing it with a new victory condition. These tests are not a full playthrough or reference-emulator parity check. New CI must verify them.

## Combat scenario QA
Added deterministic checks for walk/turn input, crouch/stand, weapon drawing and ammunition exhaustion, shooter damage, slasher death, own-projectile immunity and hostile projectile damage. The original collision loop can pass already consumed objects to more than one target in one tick; collision handlers now reject terminated objects. Projectile tile lookup also guards the horizontal extent of the collision array. The original timing and AI decisions are unchanged. These tests are isolated scenarios, not a complete playthrough or a proof of parity with the original J2ME runtime.

## Portrait phone keypad (user-requested)
Replaced landscape side controls with a portrait-only layout: original 96x65 aspect-ratio game window above a 3x4 numeric keypad (1–9, *, 0, #) and two soft keys. Action captions follow the upstream help screen; unused keys retain their original key codes, without inventing gameplay functions. Touch down/up, hold, cancellation, single-key handoff, hardware numeric keys and accessibility clicks are supported. The Android emulator smoke test now checks layout and sends real touch events through the on-screen buttons rather than injecting directly into the game queue. CI 47321240768 passed the preceding engine scenario block. Combat QA branch is included in this commit; CI 47322304419 passed portrait and combat tests. Physical-device ergonomics remain to be verified.

## Story and session QA
Added test-APK-only original-map trigger fixtures for story text, timed dismissal, original finish-to-level-1 loop and death/retry. Single-use trigger guards reject consumed objects and dead players. Screen changes clear legacy input state and reset the pause selection; bounded text parsing avoids array overflow. The portrait keypad releases when the finger leaves its bounds and explicitly supports split touch dispatch. This is not a continuous end-to-end playthrough. New CI must verify the combined changes. The original loop and 17 Hz simulation remain unchanged.

## Input-only session replay
The story integration tests in CI 47323111593 passed on Android. Added a bounded, real touch-only replay with held movement, jumps, fire, crouch, roll and use. Read-only frame telemetry records player coordinates, health and ammo; the test asserts actual movement and continued worker activity, and saves CSV plus portrait screenshots in the existing runtime QA artifact. The replay may end in death or a screen transition; it is deliberately not called a complete playthrough. No player position is assigned during this replay, and the original map is unchanged. Full navigation to the finish remains an open milestone.

## Modern hardware latency optimization (user-requested)
Audit of all 35 reference Java files: remove 23 explicit GC calls, remove the extra per-tick yield/sleep, replace background polling with condition-based waiting, remove six-tick input blackout and permit immediate story dismissal. The two splash screens are reduced from 100 ticks each to 12 ticks each (branding retained); story auto-dismiss remains 50 ticks. A monotonic nanosecond pacer preserves 17 simulation ticks/s, subtracts work time and avoids catch-up bursts after a slow frame. Physics, animation counters, reload, elevator timings and AI behavior are unchanged. The old MIDlet Thread.sleep calls are inside commented-out code and are not executable. Added a host pacing test and startup time regression assertion. Physical-device latency and full playthrough remain unverified. No public release yet.

## Latency verification
CI 47323814743 succeeded and produced the signed release, debug and runtime QA artifacts. Integrate the latency branch with real Android assertions for total Activity startup below 6 s, measured 34-tick cadence (12–18.5 Hz tolerance for the loaded CI emulator), no frame advancement while inactive, resumed worker and immediate post-transition keypad response. Timing CSV is included in the QA artifact, and replay samples now include monotonic elapsed milliseconds. The inactivity test exercises the runtime gate directly, not OS process death. Full reference parity and physical hardware measurements remain open.

## Raster cache and corresponding-source QA
CI 47324664419 passed latency regression tests. Original sprite cells now use a bounded 4 MiB LRU cache of decoded ARGB bitmaps, indexed by sprite identity, cell, transform and scale. The cache is not used for mutable DirectGraphics inputs. A device test compares all 32 transform/scale combinations pixel-for-pixel against the existing raster implementation, including clipping and transparency. No physics or source assets change. Exported source archives now carry a revision and SHA-256 file manifest, and CI regenerates the adapted sources from the archive without Git metadata and compares every file against the build output. The manifest checks consistency, not independent publisher authenticity. Building the APK still requires the Android SDK, Gradle and dependency availability. Actual performance gains and full reference parity remain to be measured.

## Resource loading QA
CI 47325879823 passed sprite cache and source export checks. Original archives, map and tile data now use a bounded 256 KiB immutable byte cache with independent stream cursors; sprites and action decoders receive only the exact resource chunk. A validated little-endian archive index replaces the old sparse array and fixes 32-bit decoding. Invalid lengths, offsets, duplicate IDs and missing entries fail explicitly. Host tests use the original four archives; Android tests verify repeated sprite decoding does not reread archives. Game resources and simulation are unchanged. Cache budget is a design limit, not a measured total process-memory figure. No complete playthrough or physical device performance measurement yet.

## Original audio restoration
CI 47326690990 passed resource cache and archive validation. The upstream `sound.nokia` is byte-identical to `data/Nokia3510i/sounds/theme1.nokia`; the authors supply the matching `theme1.wav` (PCM stereo, 11025 Hz, 16-bit, about 1.95 seconds) as well as MIDI and RTTTL. Use the original WAV instead of the temporary MIDI renderer, and validate the Nokia bytes in the compatibility adapter. The reference source has no active playback call (the fire-key call is commented out); as an explicit Android adaptation, play the theme once on the title screen when sound is enabled and preview it when enabling sound. No invented firing or enemy effects. Turning sound off and leaving the Activity stop playback. Host QA verifies original ringtone identity and WAV structure; Android QA verifies PCM extraction and preference persistence. Emulator audio output is disabled, so audible fidelity and real-device playback still require listening tests. The original Nokia synthesizer timbre is not claimed to be reproduced exactly.

## Original map navigation QA
CI 47328027489 passed original audio resource tests. Added a read-only column-major map decoder and SVG/JSON diagnostic export, with original collision flags, 27 objects and terminal/lift pairs 2–5. The route probe starts a fresh game using the actual pause/main menu, holds physical touch keys, records waypoint progress and position, and overlays the measured trace on the map in the runtime QA artifact. It is bounded to 48 actions. It asserts genuine forward movement and worker health, not finish success; the report explicitly records whether the original finish screen was reached. The exploratory later waypoints are not a proven walkthrough. No coordinates or original assets are modified. Full playthrough remains open until the report confirms finish=true.

The route artifact collection must precede SVG rendering; the follow-up fixes this ordering and requires nonempty route CSV and summary after a successful instrumentation run. Failure paths still collect logs and attempt to render available diagnostics.

## First obstacle diagnostic iteration
CI 47330156127 completed successfully; the retrieved runtime artifact reports start x=39, maximum x=184, minimum y=354, 1/9 exploratory waypoints and finish=false. Timing: startup 1535 ms, menu tick rate 16.9464 Hz, zero inactive frames, next frame after wake 5 ms. Test four different launch positions, a 12-tick settling interval, up to 32 ticks of jump input and a forward edge-climb attempt. Capture the original action ID alongside each position sample. Preserve the exploratory route only if the obstacle is cleared; report obstacle_passed separately from finish. Include actual trace overlay and print the summary in CI logs. This is diagnostic test code only; no physics, enemy, map or timing adjustments. New CI must verify the result.

## Persistence and Android session recovery
Independent of the obstacle probe, harden the original five-record RMS schema: malformed Base64 or record types are treated as record corruption; missing or invalid checkpoint fields recover to the original spawn while retaining a valid sound preference, and invalid sound alone does not erase a valid checkpoint. Original map bounds are 400x400, and the sole level is 1. Add test-only fixtures covering bad coordinates, level, flags, record types, Base64 and missing records. The MIDlet exit callback captures its original Activity and screen rather than accidentally finishing a replacement Activity, and wakes a parked worker. Additional Android instrumentation exercises real Activity recreation, exit via the original menu and relaunch with a fresh worker. These are not OS process-death tests. New CI must confirm the combined changes.
