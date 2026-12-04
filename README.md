# Lethal Metal Remastered — DP Java Port

Unofficial, noncommercial native Android restoration of Lethal Metal (Cyber Ninja), originally released as open source in 2005.

## Phase 1 — playable modern restoration
The original Nokia 3510i reference uses a 96 × 65 logical screen and a 17 Hz game loop. The Android adaptation now targets 30 simulation ticks/s, with all original animation/collision steps retained, and a short jump/fire input buffer. Original maps and assets remain intact. Manual gameplay feedback takes priority over exact old timing; automated route search is disabled. Pickups are automatic when inventory is not full; key 0 also collects nearby items, activates terminals, and calls/rides lifts in both directions. Key 5 still fires or uses a terminal when the original state allows.

Upstream: https://github.com/stefandee/lethalmetal (commit `e0483c7ef81c8a95fff1822264e0d335c79ab365`).
Original authors: Stefan Dicu (engine/tools), Bogdan Hodorog (build/programming), Andrei Fantana (game/level design), Iulian Agapie (art).

Code: GPL-3.0; original graphics and audio: CC BY-NC-SA 4.0, per upstream README. No commercial distribution of original assets. Preserve authorship, notices, license texts and corresponding source. This is not an official release by the original authors.

Status: initial restoration, not yet a playable verified Android release.

## Physical-device QA
Before release, run the [manual Android device checklist](docs/PHYSICAL_QA.md). The optional ADB evidence tool records observations locally without resetting saves or installing APKs.

The portrait keypad supports sliding between actions without lifting a finger; the viewport and control panel adapt to the available display height while preserving the original aspect ratio.

Key 0 displays context-sensitive interaction feedback, including full health/ammo and lift state; quick repeated presses are distinguished from a continuous hold.

Grounded movement responds immediately to direction changes and jump input from running/braking, without removing the original jump preparation or damage recovery animations.

Grounded movement can enter the original draw/crouch/roll animations directly. In live play, ammunition is charged on actual fire rather than at the start of drawing a weapon; interrupted draws no longer waste rounds.

Short jump/fire taps are buffered for at most eight ticks (about 267 ms), rolls for five ticks; competing input, transitions and invalid pending actions cancel the buffer. Reload duration and airborne collision rules remain unchanged.

### External controls
The keypad changes its action labels with the current screen. External keyboards support WASD, Q/E (jump left/right), Z/C (roll left/right), F or Space (fire), R (use), Escape (pause). Digital controllers: D-pad, A (fire/select), Y/B (jump left/right), X (use), L1/R1 (roll left/right), Start (pause). Numeric keypad mappings remain. Left analog stick (X/Y) and hat axes support dominant-direction navigation with dead-zone hysteresis. Disconnect and focus changes clear held input.
