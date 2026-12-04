#!/usr/bin/env python3
"""Materialize the pinned, unmodified game plus explicit Android adaptations."""
import pathlib, shutil, subprocess, sys, re, hashlib, json
from modernize_gameplay import modernize
from generate_audio import generate_audio
from generate_campaign import generate_campaign
root = pathlib.Path(__file__).resolve().parents[1]
src = root / ".upstream"
revision = "e0483c7ef81c8a95fff1822264e0d335c79ab365"
if not src.exists():
    raise SystemExit("Run: git clone https://github.com/stefandee/lethalmetal.git .upstream && git -C .upstream checkout " + revision)
if (src / ".git").exists():
    if subprocess.check_output(["git", "-C", str(src), "rev-parse", "HEAD"], text=True).strip() != revision:
        raise SystemExit("Unexpected upstream revision")
    if subprocess.check_output(["git", "-C", str(src), "status", "--porcelain"], text=True).strip():
        raise SystemExit("Upstream must be clean")
else:
    # Exported corresponding-source archive: validate its declared revision and all files.
    manifest = json.loads((root / "upstream-source-manifest.json").read_text(encoding="utf-8"))
    if manifest["revision"] != revision:
        raise SystemExit("Unexpected exported revision")
    actual = {p.relative_to(src).as_posix(): hashlib.sha256(p.read_bytes()).hexdigest()
              for p in src.rglob("*") if p.is_file()}
    if actual != manifest["files"]:
        raise SystemExit("Exported upstream files missing or changed")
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
shutil.copyfile(src / "data/Nokia3510i/sounds/theme1.wav", assets / "theme1.wav")
generate_audio(assets)
generate_campaign(assets, src)
removed_gc = 0
for p in java.rglob("*.java"):
    s = p.read_bytes().decode("latin-1")
    s = s.replace("getClass().getResourceAsStream(", "com.dpsmpx.lethalmetal.RuntimeBridge.open(")
    # Explicit garbage collection was a memory workaround on Nokia 3510i.
    s, count = re.subn(r"(?m)^[ \t]*System\.gc\(\);[ \t]*\r?\n", "", s)
    removed_gc += count
    if p.name == "CObjAIShooter.java":
        # Preserve the original time-modulo behavior; permit paired tests on one thread.
        assert s.count("System.currentTimeMillis()") == 7
        s = s.replace("System.currentTimeMillis()", "com.dpsmpx.lethalmetal.LegacyAiClock.now()")
    if p.name == "CDataFile.java":
        # Preserve the legacy API, but use validated immutable archive indexes.
        start = s.index("public class CDataFile")
        s = s[:start] + """public class CDataFile
{
  private static CDataFile instance;
  private final com.dpsmpx.lethalmetal.ResourceIndex index =
      new com.dpsmpx.lethalmetal.ResourceIndex();

  public CDataFile() {
    for (int i = 1; i <= 4; i++) {
      String name = "/0" + i + ".data";
      try (InputStream stream = com.dpsmpx.lethalmetal.RuntimeBridge.open(name)) {
        index.addArchive(name, stream);
      } catch (IOException e) {
        throw new IllegalStateException("Cannot index " + name, e);
      }
    }
  }

  public static synchronized CDataFile getInstance() {
    if (instance == null) instance = new CDataFile();
    return instance;
  }

  public String getFileName(String id) { return index.entry(id).file; }
  public int GetLocation(String id) { return index.entry(id).offset; }
  public int GetSize(String id) { return index.entry(id).size; }
  public InputStream openEntry(String id) {
    com.dpsmpx.lethalmetal.ResourceIndex.Entry e = index.entry(id);
    return com.dpsmpx.lethalmetal.RuntimeBridge.openSlice(e.file, e.offset, e.size);
  }

  public static short BuildShort(int lsb, int msb) {
    return (short)(lsb | (msb << 8));
  }

  public static int BuildInt(int a, int b, int c, int d) {
    return a | (b << 8) | (c << 16) | (d << 24);
  }
}
"""
    if p.name in ("CXSprite.java", "CObjectManager.java"):
        # Limit the decoder to its own chunk, never the following archive entry.
        s, n = re.subn(r"com\.dpsmpx\.lethalmetal\.RuntimeBridge\.open\(CDataFile\.getInstance\(\)\.getFileName\((_\w+)\)\);\s*lIs\.skip\(CDataFile\.getInstance\(\)\.GetLocation\(\1\)\);", r"CDataFile.getInstance().openEntry(\1);", s)
        assert n == 1, p.name
    if p.name == "CObjBase.java":
        old = "  protected int mCurrentAction;"
        assert old in s
        s = s.replace(old, old + "\n  public final int getDiagnosticAction() { return mCurrentAction; }")
    if p.name == "GameScreen.java":
        # Start only after initialization; keep the original simulation at 17 ticks/s.
        assert "jbInit();" in s and "mScreenHeight = getHeight();" in s
        s = s.replace("      jbInit();", "")
        s = s.replace("mScreenHeight = getHeight();", "mScreenHeight = getHeight();\n      jbInit();")
        s = s.replace("private boolean mRunning;", "private volatile boolean mRunning;")
        s = s.replace("      Thread.yield();", "      com.dpsmpx.lethalmetal.RuntimeBridge.sleep(1);")
        s = s.replace("      mOldTime = System.currentTimeMillis();", "      if (!com.dpsmpx.lethalmetal.RuntimeBridge.awaitActive(this::isRunning)) break;\n      long tickStart = System.nanoTime();\n      dispatchKeys(mCurrentScreen == GS_GAME);")
        old_wait = "while ((System.currentTimeMillis() - mOldTime) < 1000 / 17)\n      {\n        com.dpsmpx.lethalmetal.RuntimeBridge.sleep(1);\n      }"
        assert old_wait in s
        s = s.replace(old_wait, "com.dpsmpx.lethalmetal.TickPacer.finishTick(tickStart);")
        s = s.replace("      com.dpsmpx.lethalmetal.RuntimeBridge.sleep(1);\n", "")
        # Play the authors' theme once when the game title appears, if enabled.
        old = '        mImageTitle = new CXSprite("DTIT", true);'
        assert old in s
        s = s.replace(old, old + "\n        engine.CFeedback.getInstance().playSound(0);")
        # Short brand screens, no hardware-era input blackout; retain story reading time.
        assert s.count("if (mFrames >= 100)") == 2
        s = s.replace("if (mFrames >= 100)", "if (mFrames >= 12)")
        s = s.replace("_flush = 6;", "_flush = 0;")
        s = s.replace("if (lEnter && mFrames > 10)", "if (lEnter)")
        s = s.replace("private volatile boolean mRunning;", "private volatile boolean mRunning;\n  private Thread worker;")
        s = s.replace("new Thread(this).start();", 'worker = new Thread(this, "LethalMetal-17Hz"); worker.start();')
        s = s.replace("    if (mInstance == null)", "    if (mInstance != null && !mInstance.isRunning()) { if (!mInstance.shutdown()) throw new IllegalStateException(\"Previous game worker still stopping\"); mInstance = null; }\n    if (mInstance == null)", 1)
        s = s.replace("  public void setText(String _text)", """  public boolean shutdown() {
    setRunning(false);
    com.dpsmpx.lethalmetal.RuntimeBridge.wakeWorker();
    if (worker != null && worker != Thread.currentThread()) {
      try { worker.join(750); } catch (InterruptedException e) { Thread.currentThread().interrupt(); }
    }
    return worker == null || !worker.isAlive();
  }

  @Override protected void clearInputState() {
    _keyCurrent = _keyOff = _key = _keyReleased = _keyPressed = 0;
  }

  public void setText(String _text)""")
        s = s.replace("private Thread worker;", """private Thread worker;
  private volatile int publishedScreen = -1;
  public int getPublishedScreen() { return publishedScreen; }
  public boolean hasLoadedPlayer() { return mLevel != null && mLevel.mPlayer != null; }""")
        s = s.replace("  public int getPublishedScreen() { return publishedScreen; }", """  private volatile long publishedPosition = Long.MIN_VALUE;
  private volatile int publishedStats = -1;
  private volatile int publishedAction = -1;
  public int getPublishedAction() { return publishedAction; }
  public long getPublishedPosition() { return publishedPosition; }
  public int getPublishedStats() { return publishedStats; }
  public int getPublishedScreen() { return publishedScreen; }""")
        s = s.replace("      serviceRepaints();", """      serviceRepaints();
      if (mLevel != null && mLevel.mPlayer != null) {
        publishedPosition = ((long)mLevel.mPlayer.GetMidX() << 32) | (mLevel.mPlayer.GetMidY() & 0xffffffffL);
        publishedStats = (mLevel.mPlayer.GetHP() << 16) | (mLevel.mPlayer.mAmmo & 0xffff);
        publishedAction = mLevel.mPlayer.getDiagnosticAction();
      } else {
        publishedPosition = Long.MIN_VALUE;
        publishedStats = -1;
        publishedAction = -1;
      }
      publishedScreen = mCurrentScreen;""")
        # The Android queue guarantees one tick per press. A stale release must not
        # clear a newer key, and a release followed by a press must not leave _keyOff set.
        start_release = s.index("  protected void keyReleased(int keyCode)")
        end_release = s.index("  protected void keyRepeated(int keyCode)", start_release)
        s = s[:start_release] + """  protected void keyReleased(int keyCode)
  {
    _keyCurrent &= ~getKeyMask(keyCode);
    _keyOff = 0;
  }

""" + s[end_release:]
        # Screen changes must not inherit held keys (notably FIRE into an end screen).
        old = "    mCurrentScreen = _v;"
        assert old in s
        s = s.replace(old, old + "\n    discardPendingInput();\n    clearInputState();")
        # Reset pause selection on every entry, matching the options menu.
        old = "      case GS_PAUSE_MENU:\n        break;\n\n      case GS_OPTIONS_MENU:"
        assert old in s
        s = s.replace(old, "      case GS_PAUSE_MENU:\n        mCurrentPauseOption = 0;\n        break;\n\n      case GS_OPTIONS_MENU:")
        # Bound text parsing to the existing five-line display; preserve literal backslash-n separators.
        start = s.index("  public void setText(String _text)")
        end = s.index("  protected void keyPressed", start)
        s = s[:start] + r'''  public void setText(String _text)
  {
    String normalized = _text == null ? "" : _text.replace("\\n", "\n");
    String[] lines = normalized.split("\n", -1);
    mTextLinesSize = Math.min(lines.length, mText.length);
    for (int i = 0; i < mText.length; i++) mText[i] = i < mTextLinesSize ? lines[i] : "";
  }

''' + s[end:]
        # SetScreen(GS_GAME) does the level initialization for GS_ENDLEVEL.
        old = "      case GS_ENDLEVEL:\n        if (lEnter)\n        {\n          initLevel();\n          SetScreen(GS_GAME);"
        assert old in s
        s = s.replace(old, "      case GS_ENDLEVEL:\n        if (lEnter)\n        {\n          SetScreen(GS_GAME);")
        # The first matching line is inside the constructor catch; later ones are commented-out catches.
        s = s.replace("      //e.printStackTrace();", "      e.printStackTrace();", 1)
    if p.name in ("CObjPlayer.java", "CObjAIShooter.java", "CObjAISlasher.java"):
        # A consumed projectile or object cannot interact again in the same tick.
        import re
        s, n = re.subn(r"(void ManageObjCollision\(CObjBase _obj\)\s*\{)", r"\1\n    if (_obj == null || _obj.mTerminated || mTerminated) return;", s, count=1)
        assert n == 1, p.name
    if p.name in ("CObjTriggerText.java", "CObjTriggerSave.java", "CObjTriggerEnd.java"):
        # A single-use trigger may be called more than once in the same tick.
        old = "  public void ManageObjCollision(CObjBase _obj)\n  {"
        assert old in s
        s = s.replace(old, old + "\n    if (mTerminated || _obj == null || _obj.GetTerminated() || _obj.IsDead()) return;")
    if p.name == "CObjectManager.java":
        # A restarted level must not retain bullets owned by objects from the old map.
        old = "    mObjects.removeAllElements();\n    mPlayer = null;"
        assert old in s
        s = s.replace(old, "    mObjects.removeAllElements();\n    mBullets.removeAllElements();\n    mPlayer = null;")
    if p.name == "CObjBullet.java":
        # A coordinate at the bottom edge is already outside the tile array.
        old = "mRealY > (mLevel.mEnvManager.GetHeight() << 4)"
        assert old in s
        s = s.replace(old, "mRealY >= (mLevel.mEnvManager.GetHeight() << 4)")
        old = "int lColData = mLevel.mEnvManager.GetCollisionMap(GetMidX() >> 4, mRealY >> 4);"
        assert old in s
        s = s.replace(old, """int tileX = GetMidX() >> 4;
    if (tileX < -1 || tileX > mLevel.mEnvManager.GetWidth()) { mTerminated = true; return; }
    int lColData = mLevel.mEnvManager.GetCollisionMap(tileX, mRealY >> 4);""")
    if p.name == "CXSprite.java":
        # The packed source and palette are immutable after Init. Cache decoded, transformed cells.
        start = s.index("     if (mLastCell != _cell)")
        end = s.index("\n   //}", start)
        s = s[:start] + """     com.nokia.mid.ui.SpriteRasterCache.draw(g, this, _cell, mPixels, mPallete,
         mOffset[_cell], lW, lH, _x, _y, _effect, _zoom == 1 ? 1 : 2);
""" + s[end:]
    if p.name == "CFeedback.java":
        # STIT is absent; the authors supplied the identical Nokia ringtone and its WAV rendering.
        start = s.index("    // load the sounds from disk", s.index("public void addSound"))
        end = s.index("  public void playSound", start)
        s = s[:start] + """    if ("STIT".equals(_audioFile) && mSounds.isEmpty()) {
      try (InputStream stream = com.dpsmpx.lethalmetal.RuntimeBridge.open("/sound.nokia")) {
        byte[] data = com.dpsmpx.lethalmetal.ResourceBytes.read(stream, 4096);
        Sound sound = new Sound(data, 1);
        sound.setGain(255);
        mSounds.addElement(sound);
      } catch (IOException e) {
        throw new IllegalStateException("Cannot load original ringtone", e);
      }
    }
  }

""" + s[end:]
        s = s.replace("if (!mSoundState)", "if (!mSoundState || _index < 0 || _index >= mSounds.size())")
        s = s.replace("mSounds = new Vector(6);", "mSounds = new Vector(6);\n    mSoundState = OptionsStore.getInstance().loadGameOptions().getSound() != 0;")
        old = "    saveToOptions(_v);"
        assert old in s
        s = s.replace(old, old + "\n    if (!_v) { com.dpsmpx.lethalmetal.GameAudio.stop(); Sound.stopAll(); }\n    else playSound(0);")
    if p.name == "OptionsStore.java":
        # Preserve the five original RMS record IDs, but commit them in one transaction.
        start = s.index("  public void saveGameOptions(")
        end = s.index("\n  /*", s.index("  public Options loadGameOptions()", start))
        s = s[:start] + """  public synchronized void saveGameOptions(Options options) {
    try {
      RecordStore.replaceRecords(mGameOptionsName, new byte[][] {
        String.valueOf(options.getX()).getBytes(java.nio.charset.StandardCharsets.UTF_8),
        String.valueOf(options.getY()).getBytes(java.nio.charset.StandardCharsets.UTF_8),
        String.valueOf(options.getLevelNo()).getBytes(java.nio.charset.StandardCharsets.UTF_8),
        String.valueOf(options.getNewLevel()).getBytes(java.nio.charset.StandardCharsets.UTF_8),
        String.valueOf(options.getSound()).getBytes(java.nio.charset.StandardCharsets.UTF_8)
      });
    } catch (RecordStoreException e) {
      throw new IllegalStateException("Cannot save game", e);
    }
  }

  private int readOption(RecordStore r, int id) {
    try {
      return Integer.parseInt(new String(r.getRecord(id), java.nio.charset.StandardCharsets.UTF_8));
    } catch (RecordStoreException | NumberFormatException e) {
      return Integer.MIN_VALUE;
    }
  }

  public synchronized Options loadGameOptions() {
    int x = Integer.MIN_VALUE, y = Integer.MIN_VALUE, level = Integer.MIN_VALUE;
    int fresh = Integer.MIN_VALUE, sound = Integer.MIN_VALUE;
    try {
      RecordStore r = RecordStore.openRecordStore(mGameOptionsName, false);
      x = readOption(r, xId);
      y = readOption(r, yId);
      level = readOption(r, levelNoID);
      fresh = readOption(r, isNewLevelID);
      sound = readOption(r, isSoundID);
      r.closeRecordStore();
    } catch (RecordStoreException e) {
      // Missing or damaged store is repaired below.
    }
    boolean validSound = sound == 0 || sound == 1;
    boolean validCheckpoint = (fresh == 0 || fresh == 1)
        && com.dpsmpx.lethalmetal.Campaign.validCheckpoint(level,x,y);
    Options result = validCheckpoint
        ? new Options(x,y,(byte)level,fresh != 0,(byte)(validSound ? sound : 0))
        : new Options(0,0,(byte)1,true,(byte)(validSound ? sound : 0));
    if (!validCheckpoint || !validSound) saveGameOptions(result);
    return result;
  }
""" + s[end:]
    s = modernize(p.name, s)
    p.write_text(s, encoding="utf-8")
assert removed_gc == 23, f"Unexpected upstream GC count: {removed_gc}"
print("Removed", removed_gc, "explicit GC calls")
print("Prepared", len(list(java.rglob("*.java"))), "original Java files and", len(list(assets.iterdir())), "assets")

# Differential engine tests: original source in a disjoint namespace, test APK only.
# Do not apply production fixes, rendering cache or timing edits to this copy.
reference = out / "reference-java"
for original in (src / "src/java/Nokia3510i_ref").rglob("*.java"):
    source = original.read_bytes().decode("latin-1")
    source = re.sub(r"(?m)^(package\s+)(engine|settings|ui|main)(;)", r"\1reference.\2\3", source)
    source = re.sub(r"(?<![\w.])(engine|settings|ui|main)\.", r"reference.\1.", source)
    source = source.replace("getClass().getResourceAsStream(", "com.dpsmpx.lethalmetal.RuntimeBridge.open(")
    if original.name == "CObjAIShooter.java":
        assert source.count("System.currentTimeMillis()") == 7
        source = source.replace("System.currentTimeMillis()", "com.dpsmpx.lethalmetal.LegacyAiClock.now()")
    if original.name == "GameScreen.java":
        # Reference screen is driven synchronously by the test APK, not a second
        # background MIDlet loop. No changes to its paint or menu action methods.
        assert source.count("new Thread(this).start();") == 1
        source = source.replace("new Thread(this).start();", "/* test-owned screen stepping */")
    target = reference / "reference" / original.relative_to(src / "src/java/Nokia3510i_ref")
    target.parent.mkdir(parents=True, exist_ok=True)
    target.write_text(source, encoding="utf-8")
assert len(list(reference.rglob("*.java"))) == 35
