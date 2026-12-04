# Physical Android device release QA

The API 30 CI emulator runs with audio disabled. Its success is not proof of actual sound quality, touch ergonomics, long-session behavior or complete level playability. The following checklist is a manual release gate.

## Preparation

- Use a dedicated test device or preserve existing saves yourself. Do not clear application data merely to run this checklist.
- Obtain the signed APK and SHA256SUMS.txt from a successful main-branch CI run. Verify the checksum and APK signature before installing. The supplied tool does not install or uninstall anything.
- Install the intended candidate, connect an authorized ADB device and keep the game accessible. Use Python 3 and Android platform tools on the host. A device/emulator must already be connected; physical tests must actually be performed on hardware.
- Record the originating commit and CI run when sharing the report. An optional local APK hash is not proof of installed binary identity.

```sh
python3 tools/physical_qa.py --output physical-qa-run1 --apk lethal-metal-release.apk
```

Add `--serial DEVICE_SERIAL` if several devices are connected. Add `--screenshots` to opt in to individual local screenshots after each case. Confirm that only the game is visible before accepting each capture. Device serial, full system logs and account data are not collected. Notes and screenshots can still contain private information: inspect locally before sharing.

## Required observations

| Case | Expected result |
|---|---|
| Boot | Original splash/menu appear without crash or retained hardware-era pauses. |
| Layout | Portrait original aspect ratio and every numeric/soft key are usable. |
| Menus | Help, credits, settings, pause, exit and relaunch work. |
| Input | Held keys, rapid taps, drag-out release, jumps, rolls and fire remain responsive; no stuck key. |
| Sound | Original author WAV is audible when enabled, silent when disabled or after leaving. Actual Nokia synthesizer timbre is not asserted. |
| Lifecycle | Ten background/resume cycles during gameplay; no stuck input, duplicate worker or lost responsiveness. |
| Persistence | Reach an actual checkpoint, exit/relaunch and Continue; verify position and sound setting. |
| Pickups | With health/ammo below maximum, approach an item and collect automatically or with 0; full inventory must preserve the item. |
| Lifts | Call, board, depart with 0, exit and recall from both endpoints; pay particular attention to the third lift. |
| Finish | Original finish screen reached without injected state or altered assets. |
| Performance | At least ten minutes of actual play, no unexpected freezes, crashes, artifacts or abnormal heat. |

Mark pass only for a directly observed successful result. A failed or skipped item does not meet the release gate. Only human play on the actual device verifies full-level playability; no automatic walkthrough is required. Provide precise reproduction steps for failures.

The tool saves a local JSON report after each answer; interruption preserves completed cases. Exit codes: 0 all cases passed, 1 at least one failure, 2 incomplete. It does not certify the physical nature of a device or automatically determine gameplay success.

Offline tests: `python3 tools/tests/test_physical_qa.py`.

No physical results are claimed until reports from actual devices are reviewed.

For audio, also start the original theme while another media app is playing, and interrupt it with another app requesting audio focus. Verify the short theme stops and does not automatically restart on regaining focus. Do not change the saved sound preference merely because focus was lost.

### Navigation investigation
The synchronous route documented in Phase 1 reaches the real checkpoint, calls three original lifts and arrives at the upper-left ledge. This is not yet a full real-time keypad walkthrough. For manual testing, key 5 fires or activates terminals when the original player is in a suitable standing action; firing while falling/recovering is ignored by the original state machine. Do not infer a defect solely from the absence of a shot in those states.

## Modern controls (supersedes historical walkthrough notes)
Key 0 is now explicit USE. Health/ammunition collect automatically when not full, or by pressing 0 near an item. Call lifts with 0 near the terminal or near the opposite stop; step onto a stationary platform and press 0 to depart in either direction. A held key does not repeat departure. Manually test all four original lifts, especially the third, at both ends. Test quick jump/fire taps and responsiveness at 30 Hz. No automatic playthrough required.

For modern touch layout, slide a finger directly between adjacent keys and across the gaps without lifting it; verify the new action starts, the old one releases, and leaving/re-entering the keypad does not leave a stuck key. Try a second finger and a physical key while touching, then release the older touch. Check compact and tall portrait screens: no clipped keys and no overlap with the game.

Rapidly slide left/right and roll between simulation ticks; the latest direction should take effect rather than playing a backlog of obsolete movement commands. Confirm distinct fire, jump and USE taps are not lost. Press pause while touching a movement key, then resume; stale input must not affect the new screen.

Check the 0-key context label while near an item (including full health/ammo), a call terminal and a lift before/during a ride. Verify a quick release/repress registers as a fresh action, but keeping the key held does not trigger repeated lift departures.

When a needed pickup and a usable terminal overlap, the USE label prioritizes the pickup (unless already riding a lift). After collecting, the next distinct press can call the lift. A full item does not block another available interaction.

Test quick left/right reversals while walking or running, restart movement while braking, and press directional jump directly from a run. The original jump preparation and recovery animations must still play; airborne and damage recovery cannot be bypassed by repeated direction taps.

Test fire directly from walking/running, crouch and roll while moving, and fire from an already drawn weapon. Confirm an interrupted draw does not remove a round, a completed shot removes exactly one, cooldown prevents repeated instant shots, and hit recovery remains intact.

Tap jump shortly before landing, fire shortly before cooldown ends, and roll shortly before another action finishes. Verify the buffered action starts when available, but expires quickly, is canceled by another command, and never fires after death or an empty-ammo tap.

Verify key labels change between main menu, gameplay, pause and story/help screens without shifting the keypad. If using a keyboard, test WASD, Q/E jump, Z/C roll, F fire, R use and Escape pause. On a digital gamepad check D-pad, A fire, B/Y directional jumps, X use, L1/R1 roll and Start pause. Analog sticks and hat axes now map to the dominant direction. Test drift near center, diagonal stability, reversal, digital button takeover, neutral release, and disconnect while held.

## 0.2.1-dev — manual feedback follow-up (supersedes earlier manual lift instructions)
Use 5 beside the original terminal, then board the called lift; departure is automatic. Key 0 is only optional pickup; walking over items still works. Check all four lifts without automated traversal. Enable SOUND in original options; listen for the original title cue, new looping gameplay music and shot, pickup, hit and lift effects. Test pause/resume, sound off and leaving the app. Use KEYPAD SIZE between viewport and keys: compare 40%, 65%, 100%, ensure viewport unchanged and setting survives restart.

## Tester mode
Select TEST under NEW GAME. Hold 2/4/6/8 to fly up/left/right/down, release to restore gravity/collisions. Fire repeatedly and take damage; health/ammo remain full. Exit via pause main menu and Continue; verify normal save remains intact and normal physics/damage return. Do not automate traversal.

## 0.3.0-dev campaign manual QA
Confirm all ten levels have distinct playable geometry and normal transitions, checkpoints persist the current level across process restart, Continue/retry restores the correct level, and the final exit shows victory. In TEST, short direction taps perform their ordinary action, a continuous 300 ms hold activates noclip; release/new press restores normal physics and resets timer. Test level transitions are independent of normal save. Test ladders, recoverable pits, elevated routes, optional terminals/lifts, enemy balance, ammo and health. No automated playthrough.
