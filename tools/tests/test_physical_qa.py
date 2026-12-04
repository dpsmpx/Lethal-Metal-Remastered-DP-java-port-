"""Offline unit tests; no device or adb connection required."""
import hashlib
import importlib.util
import tempfile
import unittest
from pathlib import Path

spec = importlib.util.spec_from_file_location("physical_qa", Path(__file__).resolve().parents[1] / "physical_qa.py")
qa = importlib.util.module_from_spec(spec)
spec.loader.exec_module(qa)

class PhysicalQaTest(unittest.TestCase):
    def test_version(self):
        self.assertEqual(qa.parse_version("  versionCode=12 minSdk=24\n  versionName=1.2\n"),
                         {"version_name": "1.2", "version_code": 12})
        self.assertEqual(qa.parse_version("missing"), {"version_name": None, "version_code": None})

    def test_outcome(self):
        self.assertEqual(qa.outcome([]), "incomplete")
        self.assertEqual(qa.outcome([{"status": "pass"}]), "incomplete")
        self.assertEqual(qa.outcome([{"status": "fail"}]), "fail")
        rows = [{"id": key, "status": "pass"} for key, _ in qa.CASES]
        self.assertEqual(qa.outcome(rows), "pass")
        duplicate = [dict(rows[0]) for _ in qa.CASES]
        self.assertEqual(qa.outcome(duplicate), "incomplete")
        rows[-1]["status"] = "skip"
        self.assertEqual(qa.outcome(rows), "incomplete")

    def test_digest(self):
        with tempfile.TemporaryDirectory() as root:
            file = Path(root) / "apk"
            file.write_bytes(b"candidate")
            self.assertEqual(qa.digest(file), hashlib.sha256(b"candidate").hexdigest())

if __name__ == "__main__":
    unittest.main()
