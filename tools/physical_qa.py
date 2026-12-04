#!/usr/bin/env python3
"""Collect explicit, manual physical-device QA evidence. No install or data reset."""
import argparse
import datetime
import hashlib
import json
import re
import subprocess
from pathlib import Path

PACKAGE = "com.dpsmpx.lethalmetal"
CASES = (
    ("boot", "Cold launch from a stopped process: both brand screens, menu, no crash or long freeze."),
    ("layout", "Portrait game view and all keypad keys are visible and usable."),
    ("menus", "Navigate main menu, help, credits, options and pause; exit and relaunch."),
    ("input", "Test held movement, rapid taps, jump, crouch, roll, fire, and releasing/dragging out of keys."),
    ("sound", "With media volume audible, hear the title theme; toggle off/on, verify silence while disabled and after leaving; interrupt with another app taking audio focus, verify no automatic replay."),
    ("lifecycle", "During active play, background and resume ten times; check no stuck movement or duplicate simulation."),
    ("persistence", "Reach a real checkpoint, exit normally, reopen and Continue; verify checkpoint and sound preference."),
    ("pickups", "With health/ammo below maximum, test nearby automatic and 0-key pickups; full inventory preserves items."),
    ("lifts", "Call and ride all four lifts with 0; exit and recall from either stop, especially the third lift."),
    ("finish", "Complete the original level with real input and observe the finish screen."),
    ("performance", "Play for at least ten minutes; check responsiveness, visual artifacts, crashes and abnormal heating."),
)

def adb(prefix, *args, binary=False):
    return subprocess.check_output(prefix + list(args), timeout=30, stderr=subprocess.PIPE,
                                   text=not binary)

def parse_version(text):
    name = re.search(r"^\s*versionName=(.+)$", text, re.M)
    code = re.search(r"^\s*versionCode=(\d+)", text, re.M)
    return {"version_name": name.group(1).strip() if name else None,
            "version_code": int(code.group(1)) if code else None}

def digest(path):
    h = hashlib.sha256()
    with path.open("rb") as stream:
        for chunk in iter(lambda: stream.read(1024 * 1024), b""):
            h.update(chunk)
    return h.hexdigest()

def outcome(rows):
    if any(row["status"] == "fail" for row in rows):
        return "fail"
    if (len(rows) == len(CASES) and
            {row.get("id") for row in rows} == {key for key, _ in CASES} and
            all(row["status"] == "pass" for row in rows)):
        return "pass"
    return "incomplete"

def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--adb", default="adb")
    parser.add_argument("--serial", help="Select connected device; not recorded")
    parser.add_argument("--output", type=Path, required=True, help="New local report directory")
    parser.add_argument("--apk", type=Path, help="Optional local APK hash; does not prove installed APK identity")
    parser.add_argument("--screenshots", action="store_true", help="Offer optional local screenshots after each case")
    args = parser.parse_args()
    prefix = [args.adb] + (["-s", args.serial] if args.serial else [])
    if adb(prefix, "get-state").strip() != "device":
        parser.error("Connect and authorize one device")
    version = parse_version(adb(prefix, "shell", "dumpsys", "package", PACKAGE))
    if version["version_code"] is None:
        parser.error("Install the candidate APK before running this tool")
    metadata = {k: adb(prefix, "shell", "getprop", prop).strip() for k, prop in (
        ("model", "ro.product.model"), ("android", "ro.build.version.release"),
        ("api", "ro.build.version.sdk"), ("abi", "ro.product.cpu.abi"))}
    metadata.update(version)
    metadata["local_candidate_apk_sha256"] = digest(args.apk) if args.apk else None
    metadata["started_utc"] = datetime.datetime.now(datetime.timezone.utc).isoformat()
    report = {"schema": 1, "package": PACKAGE, "device": metadata, "cases": [], "result": "incomplete"}
    args.output.mkdir(parents=True, exist_ok=False)
    report_file = args.output / "physical-qa.json"

    def persist():
        report["result"] = outcome(report["cases"])
        tmp = report_file.with_suffix(".tmp")
        tmp.write_text(json.dumps(report, indent=2, ensure_ascii=False) + "\n", encoding="utf-8")
        tmp.replace(report_file)

    persist()
    print("Manual QA: use the game on the connected device. The script does not change saves or install apps.")
    print("Record pass only for directly observed behavior. Skip unavailable cases.")
    try:
        for key, prompt in CASES:
            print("\n" + key + ": " + prompt)
            while True:
                answer = input("[p]ass / [f]ail / [s]kip: ").strip().lower()
                if answer in ("p", "f", "s"):
                    break
            row = {"id": key, "status": {"p": "pass", "f": "fail", "s": "skip"}[answer],
                   "notes": input("Notes (avoid personal details): ").strip()}
            report["cases"].append(row)
            persist()
            if args.screenshots and input("Capture current game screen? [y/N]: ").strip().lower() == "y":
                if input("Confirm the screen shows only the game, no private content [y/N]: ").strip().lower() == "y":
                    try:
                        png = adb(prefix, "exec-out", "screencap", "-p", binary=True)
                        if not png.startswith(b"\x89PNG\r\n\x1a\n"):
                            raise ValueError("Invalid screenshot")
                        (args.output / (key + ".png")).write_bytes(png)
                        row["screenshot"] = key + ".png"
                    except (subprocess.SubprocessError, OSError, ValueError) as exc:
                        print("Screenshot not collected:", type(exc).__name__)
                    persist()
    except (KeyboardInterrupt, EOFError):
        print("\nInterrupted: partial observations preserved.")
    finally:
        persist()
    print("Result:", report["result"], "Report:", report_file)
    return {"pass": 0, "fail": 1, "incomplete": 2}[report["result"]]

if __name__ == "__main__":
    raise SystemExit(main())
