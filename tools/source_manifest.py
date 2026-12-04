#!/usr/bin/env python3
"""Create the integrity manifest for a corresponding-source export."""
import hashlib
import json
import pathlib
import sys
root = pathlib.Path(sys.argv[1])
src = root / ".upstream"
files = {p.relative_to(src).as_posix(): hashlib.sha256(p.read_bytes()).hexdigest()
         for p in src.rglob("*") if p.is_file()}
(root / "upstream-source-manifest.json").write_text(
    json.dumps({"revision": sys.argv[2], "files": files}, sort_keys=True, indent=2) + "\n",
    encoding="utf-8")
