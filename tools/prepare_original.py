#!/usr/bin/env python3
"""Materialize the pinned, unmodified game plus explicit Android adaptations."""
import pathlib, shutil, subprocess, sys
root = pathlib.Path(__file__).resolve().parents[1]
src = root / ".upstream"
revision = "e0483c7ef81c8a95fff1822264e0d335c79ab365"
if not src.exists():
    raise SystemExit("Run: git clone https://github.com/stefandee/lethalmetal.git .upstream && git -C .upstream checkout " + revision)
if subprocess.check_output(["git", "-C", str(src), "rev-parse", "HEAD"], text=True).strip() != revision:
    raise SystemExit("Unexpected upstream revision")
if subprocess.check_output(["git", "-C", str(src), "status", "--porcelain"], text=True).strip():
    raise SystemExit("Upstream must be clean")
out = pathlib.Path(sys.argv[1])
if out.exists():
    shutil.rmtree(out)
java = out / "java"
assets = out / "assets"
shutil.copytree(src / "src/java/Nokia3510i_ref", java, ignore=shutil.ignore_patterns("cn.txt"))
shutil.copytree(src / "res/Nokia3510i_ref/jar", assets)
for name in ("01.data", "02.data", "03.data", "04.data", "map1.map", "tid4.dat16"):
    assert (assets / name).stat().st_size > 0, name
for name in ("LICENSE-GPL3", "LICENSE-CC-BY-NC-SA.txt", "README.md"):
    shutil.copyfile(src / name, assets / ("UPSTREAM-" + name))
shutil.copyfile(src / "data/Nokia3510i/sounds/theme1.mid", assets / "theme1.mid")
for p in java.rglob("*.java"):
    s = p.read_bytes().decode("latin-1")
    s = s.replace("getClass().getResourceAsStream(", "com.dpsmpx.lethalmetal.RuntimeBridge.open(")
    if p.name == "GameScreen.java":
        # Start only after initialization; keep the original simulation at 17 ticks/s.
        assert "jbInit();" in s and "mScreenHeight = getHeight();" in s
        s = s.replace("      jbInit();", "")
        s = s.replace("mScreenHeight = getHeight();", "mScreenHeight = getHeight();\n      jbInit();")
        s = s.replace("private boolean mRunning;", "private volatile boolean mRunning;")
        s = s.replace("      Thread.yield();", "      com.dpsmpx.lethalmetal.RuntimeBridge.sleep(1);")
        s = s.replace("      mOldTime = System.currentTimeMillis();", "      com.dpsmpx.lethalmetal.RuntimeBridge.awaitActive();\n      if (!isRunning()) break;\n      dispatchKeys();\n      mOldTime = System.currentTimeMillis();")
        # The first matching line is inside the constructor catch; later ones are commented-out catches.
        s = s.replace("      //e.printStackTrace();", "      e.printStackTrace();", 1)
    p.write_text(s, encoding="utf-8")
print("Prepared", len(list(java.rglob("*.java"))), "original Java files and", len(list(assets.iterdir())), "assets")
