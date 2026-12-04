#!/usr/bin/env python3
"""Compare synchronous engine route and real keypad observations without assuming frame alignment."""
import argparse
import csv
import json
from pathlib import Path

FIELDS = ("screen", "x", "y", "hp", "ammo")
MASKS = {0:0,16:52,32:54,64:55,128:57,256:53,512:56,1024:48,4096:50,8192:49,16384:51}

def load_csv(path):
    with path.open(newline="", encoding="utf-8") as file:
        return list(csv.DictReader(file))

def integer(row, name):
    return int(row[name])

def analyze(expected, actual):
    if not expected or not actual:
        raise ValueError("Both routes must contain observations")
    if len(actual) > len(expected):
        raise ValueError("More keypad observations than planned ticks")
    for i, row in enumerate(expected, 1):
        if integer(row, "tick") != i:
            raise ValueError("Invalid planned tick sequence")
        if integer(row, "key_mask") not in MASKS:
            raise ValueError("Unsupported input mask")
    first = None
    mismatch_counts = dict.fromkeys(FIELDS, 0)
    matching = 0
    previous_frame = 0
    gaps = []
    repeated = []
    errors = []
    groups = []
    for i, row in enumerate(actual, 1):
        plan = expected[i-1]
        if integer(row, "expected_tick") != i:
            raise ValueError("Invalid keypad tick sequence")
        mask = integer(plan, "key_mask")
        if integer(row, "mask") != mask or integer(row, "key") != MASKS[mask]:
            raise ValueError("Keypad input does not match planned route")
        frame = integer(row, "actual_frame_offset")
        delta = frame - previous_frame
        if delta < 0:
            raise ValueError("Nonmonotonic actual frame offsets")
        if delta > 1:
            gaps.append({"tick": i, "extra_frames": delta-1})
        elif delta == 0:
            repeated.append(i)
        previous_frame = frame
        differences = {}
        for field in FIELDS:
            e = integer(plan, field)
            if integer(row, "expected_"+field) != e:
                raise ValueError("Embedded expected state does not match route")
            v = integer(row, "actual_"+field)
            if v != e:
                differences[field] = {"expected": e, "actual": v}
                mismatch_counts[field] += 1
        declared = row["match"]
        if declared not in ("true", "false") or (declared=="true") != (not differences):
            raise ValueError("Incorrect per-sample match flag")
        if not differences:
            matching += 1
        elif first is None:
            first = {"tick": i, "frame_offset": frame, "mask": mask, "differences": differences}
        distance = abs(integer(row,"actual_x")-integer(plan,"x")) + abs(integer(row,"actual_y")-integer(plan,"y"))
        errors.append(distance)
        if not groups or groups[-1]["mask"] != mask:
            groups.append({"mask":mask,"key":MASKS[mask],"start_tick":i,"end_tick":i,"samples":0,"matches":0,"max_position_error":0})
        group = groups[-1]
        group["end_tick"] = i
        group["samples"] += 1
        group["matches"] += int(not differences)
        group["max_position_error"] = max(group["max_position_error"],distance)
    def observed(rows, prefix):
        live = [integer(row,prefix+"x") for row in rows if integer(row,prefix+"hp")>0]
        return {"alive_max_x": max(live) if live else None,
                "alive_crossing_observed": any(x>207 for x in live),
                "finish_observed": any(integer(row,prefix+"screen")==7 for row in rows)}
    return {"schema":1,"planned_ticks":len(expected),"observed_ticks":len(actual),
            "complete_observation":len(expected)==len(actual),"matching_samples":matching,
            "first_divergence":first,"mismatch_counts":mismatch_counts,
            "max_manhattan_position_error":max(errors),
            "frame_offset_gaps":gaps,"repeated_frame_samples":repeated,"segments":groups,
            "planned":observed(expected,""),"keypad":observed(actual,"actual_"),
            "interpretation":"Different wall-clock phase, input queue and sampling may all contribute; this report cannot determine causality."}

def main():
    parser=argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--expected",type=Path,required=True)
    parser.add_argument("--actual",type=Path,required=True)
    parser.add_argument("--output",type=Path,required=True)
    args=parser.parse_args()
    report=analyze(load_csv(args.expected),load_csv(args.actual))
    args.output.parent.mkdir(parents=True,exist_ok=True)
    args.output.write_text(json.dumps(report,indent=2)+"\n",encoding="utf-8")
    print("Route comparison:",report["matching_samples"],"/",report["observed_ticks"],"matching observations;",
          "first divergence:",report["first_divergence"])
    print("Frame gaps:",len(report["frame_offset_gaps"]),"; repeated samples:",len(report["repeated_frame_samples"]))
    print("Keypad:",report["keypad"])

if __name__=="__main__":
    main()
