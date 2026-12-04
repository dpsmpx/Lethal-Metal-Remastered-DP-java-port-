# Lethal Metal Remastered — DP Java Port

Unofficial, noncommercial native Android restoration of Lethal Metal (Cyber Ninja), originally released as open source in 2005.

## Phase 1 — faithful restoration
Preserve original Java gameplay, original levels, animations, enemies, collision and timing before adding new content. The reference Nokia 3510i build uses a 96 × 65 logical screen and a 17 Hz game loop. Android adaptations must not alter those semantics without a documented regression test.

Upstream: https://github.com/stefandee/lethalmetal (commit `e0483c7ef81c8a95fff1822264e0d335c79ab365`).
Original authors: Stefan Dicu (engine/tools), Bogdan Hodorog (build/programming), Andrei Fantana (game/level design), Iulian Agapie (art).

Code: GPL-3.0; original graphics and audio: CC BY-NC-SA 4.0, per upstream README. No commercial distribution of original assets. Preserve authorship, notices, license texts and corresponding source. This is not an official release by the original authors.

Status: initial restoration, not yet a playable verified Android release.

## Physical-device QA
Before release, run the [manual Android device checklist](docs/PHYSICAL_QA.md). The optional ADB evidence tool records observations locally without resetting saves or installing APKs.
