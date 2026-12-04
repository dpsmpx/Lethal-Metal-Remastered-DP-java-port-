"""Explicit gameplay adaptations; upstream source and reference test copy stay untouched."""

def patch(source, old, new):
    assert old in source, old
    return source.replace(old, new, 1)


def modernize(name, s):
    if name == "CLevel.java":
        s = patch(s, "  public CObjPlayer mPlayer = null;", """  public CObjPlayer mPlayer = null;
  private boolean testMode;
  private int testLevel = 1, currentLevel = 1;
  public void setTestMode(boolean value) { testMode = value; testLevel = 1; }
  public boolean isTestMode() { return testMode; }
  public int getCurrentLevel() { return currentLevel; }
  public void advanceTestLevel(int next) {
    if (testMode && next >= 1 && next <= com.dpsmpx.lethalmetal.Campaign.COUNT) testLevel = next;
  }""")
        s = patch(s, "boolean lIsNewLevel = options.isNewLevel();", "boolean lIsNewLevel = testMode || options.isNewLevel();")
        s = patch(s, "lOptionsLevel = 1;", "lOptionsLevel = testMode ? testLevel : lOptionsLevel;\n      currentLevel = lOptionsLevel;")
        # Other actors must not push, damage or carry a flying player.
        s = patch(s, "       lObj.ManageObjCollision(mPlayer);", "       if (!mPlayer.isNoclip()) lObj.ManageObjCollision(mPlayer);")
    if name == "CObjTriggerSave.java":
        s = patch(s, "      // perform save game state", """      if (((CObjPlayer)_obj).isTestMode()) { mTerminated = true; return; }
      // perform save game state""")
    if name == "CObjTriggerEnd.java":
        s = patch(s, "        OptionsStore.getInstance().saveGameOptions(options);", "        if (!((CObjPlayer)_obj).isTestMode()) OptionsStore.getInstance().saveGameOptions(options);\n        else ((CObjPlayer)_obj).mLevel.advanceTestLevel(mNextLevel);")
    if name == "CObjBase.java":
        s = patch(s, "  public final void SetHP(int _v)\n  {", """  public final void SetHP(int _v)
  {
    if (this instanceof CObjPlayer && ((CObjPlayer)this).isTestMode()) {
      mHP = mMaxHP; return;
    }""")
    if name == "CObjPlayer.java":
        s = patch(s, "  boolean mCanPushButton;", """  boolean mCanPushButton;
  private boolean mUseHeld;
  private boolean noclip, flightLeft;
  private int testHoldKey;
  private long testHoldStart;
  private static final long NOCLIP_HOLD_NS = 300_000_000L;
  public final boolean isTestMode() { return mLevel != null && mLevel.isTestMode(); }
  public final boolean isNoclip() { return noclip; }

  // Free movement only while the original directional key is down.
  private boolean testFlight(int key, long now) {
    if (!isTestMode()) return false;
    int dx = key == 16 ? -3 : key == 32 ? 3 : 0;
    int dy = key == 4096 ? -3 : key == 512 ? 3 : 0;
    if (dx == 0 && dy == 0) {
      endTestFlight();
      return false;
    }
    // A fresh direction is a regular game action for the first 300 ms.
    // Releasing/repressing or changing direction resets the hold timer.
    if (testHoldKey != key) {
      endTestFlight();
      testHoldKey = key;
      testHoldStart = now;
      return false;
    }
    if (now - testHoldStart < NOCLIP_HOLD_NS) return false;
    if (!noclip) flightLeft = Does(A_STOP_LEFT) || Does(A_MOVE_LEFT) || Does(A_RUN_LEFT) || Does(A_FALL_LEFT);
    if (dx != 0) flightLeft = dx < 0;
    int stand = flightLeft ? A_STOP_LEFT : A_STOP_RIGHT;
    if (!Does(stand)) startGroundAction(stand);
    noclip = true;
    responsiveDraw = false;
    mDirectFire = false;
    mRealX += dx; mRealY += dy; GetBB();
    int maxX = (mLevel.mEnvManager.GetWidth() << 4) - 1;
    int maxY = (mLevel.mEnvManager.GetHeight() << 4) - 17;
    mRealX += Math.max(0, -mBB.mLeft) - Math.max(0, mBB.mRight - maxX);
    mRealY += Math.max(0, -mBB.mTop) - Math.max(0, mBB.mBottom - maxY);
    GetBB();
    return true;
  }
  public final void endTestFlight() {
    testHoldKey = 0;
    testHoldStart = 0;
    if (!noclip) return;
    noclip = false;
    startGroundAction(flightLeft ? A_FALL_LEFT : A_FALL_RIGHT);
    BeginCollision();
  }
  public final void clearUseLatch() { mUseHeld = false; }

  private boolean near(CBox b, int margin) {
    return mBB.mRight + margin >= b.mLeft && mBB.mLeft - margin <= b.mRight
        && mBB.mBottom + margin >= b.mTop && mBB.mTop - margin <= b.mBottom;
  }

  private boolean collect(CObjPowerUp item) {
    if (mHP <= 0 || item.GetTerminated()) return false;
    if (item.GetType() == CObjPowerUp.POWER_AMMO && mAmmo < 5) {
      mAmmo = Math.min(5, mAmmo + item.GetPower());
    } else if (item.GetType() == CObjPowerUp.POWER_HEALTH && mHP < 3) {
      SetHP(Math.min(3, mHP + item.GetPower()));
    } else return false;
    item.mTerminated = true;
    com.dpsmpx.lethalmetal.GameAudio.effect("pickup");
    return true;
  }

  // Query and execution use the same priorities and range checks.
  private CObjBase useTarget() {
    java.util.Vector objects = mLevel.mObjectManager.mObjects;
    for (int i=0; i<objects.size(); i++) {
      CObjBase o = (CObjBase)objects.elementAt(i);
      if (o instanceof CObjPowerUp && !o.GetTerminated() && near(o.mBB, 8)) {
        int type = ((CObjPowerUp)o).GetType();
        if ((type == CObjPowerUp.POWER_AMMO && mAmmo < 5)
            || (type == CObjPowerUp.POWER_HEALTH && mHP < 3)) return o;
      }
    }
    return null;
  }

  public final com.dpsmpx.lethalmetal.UseHint getUseHint() {
    if (mHP <= 0) return com.dpsmpx.lethalmetal.UseHint.NONE;
    CObjBase target = useTarget();
    if (target instanceof CObjPowerUp)
      return ((CObjPowerUp)target).GetType() == CObjPowerUp.POWER_HEALTH
          ? com.dpsmpx.lethalmetal.UseHint.HEALTH : com.dpsmpx.lethalmetal.UseHint.AMMO;
    java.util.Vector objects = mLevel.mObjectManager.mObjects;
    for (int i=0; i<objects.size(); i++) {
      CObjBase o = (CObjBase)objects.elementAt(i);
      if (o instanceof CObjPowerUp && !o.GetTerminated() && near(o.mBB, 8)) {
        int type = ((CObjPowerUp)o).GetType();
        if (type == CObjPowerUp.POWER_HEALTH && mHP >= 3) return com.dpsmpx.lethalmetal.UseHint.HEALTH_FULL;
        if (type == CObjPowerUp.POWER_AMMO && mAmmo >= 5) return com.dpsmpx.lethalmetal.UseHint.AMMO_FULL;
      }
    }
    return com.dpsmpx.lethalmetal.UseHint.NONE;
  }

  private void useNearby() {
    CObjBase target = useTarget();
    if (target instanceof CObjPowerUp) collect((CObjPowerUp)target);
  }""")
        s = patch(s, """    // 0
    if ((_key & 1024) != 0)
    {
    }""", """    // 0: a press, not a held repeat, requests a local interaction.
    if ((_key & 1024) != 0) {
      if (!mUseHeld && mHP > 0) useNearby();
      mUseHeld = true;
      return;
    }
    mUseHeld = false;""")
        # Runtime-only responsiveness adaptation. Keep ComputeAction available
        # for original per-tick differential fixtures, not the live worker.
        s = patch(s, "  public void ComputeAction(int _key)", """  private void startGroundAction(int action) {
    int center = GetMidX();
    int bottom = mBB.mBottom;
    SetA(action);
    int width = GetWidth(), height = GetHeight();
    mRealX = (mActions.GetAlign(action) & javax.microedition.lcdui.Graphics.RIGHT) != 0
        ? center + (width + 1) / 2 : center - width / 2;
    mRealY = (mActions.GetAlign(action) & javax.microedition.lcdui.Graphics.BOTTOM) != 0
        ? bottom : bottom - height;
    GetBB();
    mIdle = 0;
  }

  private boolean responsiveCombatReady, responsiveDraw;

  private boolean isDrawingWeapon() {
    return Does(A_DRAW_WEAPON_LEFT) || Does(A_DRAW_WEAPON_RIGHT)
        || Does(A_CROUCH_DRAW_WEAPON_LEFT) || Does(A_CROUCH_DRAW_WEAPON_RIGHT);
  }

  // Only modern draws defer the ammunition charge. Original reference-style
  // ComputeAction fixtures still retain their original accounting.
  private boolean completeDraw() {
    if (!responsiveDraw) return mDirectFire && !Reloading();
    responsiveDraw = false;
    boolean fire = mDirectFire && mHP > 0 && mAmmo > 0 && !Reloading();
    mDirectFire = false;
    if (fire) mAmmo--;
    return fire;
  }

  private void beginResponsiveDraw(int action) {
    startGroundAction(action);
    responsiveDraw = true;
    mDirectFire = true;
  }

  /** Respond to a new grounded direction/jump without waiting for a walk/run
   * or braking animation to finish. The destination's original frames,
   * speed table and preparation are unchanged. No airborne/hit overrides. */
  public final boolean canBufferAction(int key) {
    if (mHP <= 0) return false;
    if (key == 256 && mAmmo <= 0) {
      // A stationary legacy terminal press does not require ammunition.
      return mCanPushButton && (Does(A_STOP_LEFT) || Does(A_STOP_RIGHT)
          || Does(A_IDLE_LEFT) || Does(A_IDLE_RIGHT));
    }
    return true;
  }

  public final void ComputeResponsiveAction(int key) {
    ComputeResponsiveAction(key, System.nanoTime());
  }
  // Deterministic clock injection for isolated engine fixtures.
  final void ComputeResponsiveAction(int key, long now) {
    if (!responsiveCombatReady) {
      responsiveCombatReady = true;
      // A new player has not fired yet: no initial artificial reload delay.
      mTimeReload = mTimeReloadMax;
    }
    if (testFlight(key, now)) return;
    if (responsiveDraw && !isDrawingWeapon()) {
      responsiveDraw = false;
      mDirectFire = false;
    }
    // Never let the legacy fallback charge ammunition during an unsupported
    // draw or change aim on a blocked shot before the buffer can retry.
    if (key == 256 && (mHP <= 0 || mCollisionCount == 0)) return;
    if (mHP > 0 && mCollisionCount > 0) {
      boolean left = Does(A_MOVE_LEFT) || Does(A_RUN_LEFT) || Does(A_RUN_STOP_LEFT);
      boolean right = Does(A_MOVE_RIGHT) || Does(A_RUN_RIGHT) || Does(A_RUN_STOP_RIGHT);
      if (key == 32 && (left || Does(A_STOP_LEFT) || Does(A_IDLE_LEFT) || Does(A_RUN_STOP_RIGHT))) {
        startGroundAction(A_MOVE_RIGHT); return;
      }
      if (key == 16 && (right || Does(A_STOP_RIGHT) || Does(A_IDLE_RIGHT) || Does(A_RUN_STOP_LEFT))) {
        startGroundAction(A_MOVE_LEFT); return;
      }
      if ((left || right) && (key == 8192 || key == 16384)) {
        startGroundAction(key == 8192 ? A_PREPARE_JUMP_LEFT : A_PREPARE_JUMP_RIGHT); return;
      }
      if ((left || right) && key == 512) {
        startGroundAction(left ? A_CROUCH_LEFT : A_CROUCH_RIGHT); return;
      }
      if ((left || right) && (key == 64 || key == 128)) {
        startGroundAction(key == 64 ? A_CROUCH_WALK_LEFT : A_CROUCH_WALK_RIGHT); return;
      }
      if (key == 256) {
        boolean standLeft = Does(A_STOP_LEFT) || Does(A_IDLE_LEFT);
        boolean standRight = Does(A_STOP_RIGHT) || Does(A_IDLE_RIGHT);
        // Preserve the old stationary terminal shortcut (0 is preferred).
        if (mCanPushButton && (standLeft || standRight)) {
          ComputeAction(key); return;
        }
        if (mAmmo <= 0 || Reloading()) return;
        int draw = -1;
        if (left || standLeft || Does(A_HIDE_LEFT)) draw = A_DRAW_WEAPON_LEFT;
        if (right || standRight || Does(A_HIDE_RIGHT)) draw = A_DRAW_WEAPON_RIGHT;
        if (Does(A_CROUCH_LEFT)) draw = A_CROUCH_DRAW_WEAPON_LEFT;
        if (Does(A_CROUCH_RIGHT)) draw = A_CROUCH_DRAW_WEAPON_RIGHT;
        if (draw != -1) {
          if (mAmmo > 0 && !Reloading()) beginResponsiveDraw(draw);
          return;
        }
        // The original weapon-idle state adds another aiming tick.
        if (!Reloading() && mAmmo > 0) {
          if (Does(A_WEAPON_IDLE_LEFT)) startGroundAction(A_TARGETING_LEFT);
          else if (Does(A_WEAPON_IDLE_RIGHT)) startGroundAction(A_TARGETING_RIGHT);
        }
      }
    }
    ComputeAction(key);
  }

  public void ComputeAction(int _key)""")
        s = patch(s, "    mTimeReload = 0;\n  }", """    mTimeReload = 0;
    com.dpsmpx.lethalmetal.GameAudio.effect("fire");
  }""")
        s = patch(s, "  private final void SetRecoveryAction(int _flag, int _hitBy)\n  {", """  private final void SetRecoveryAction(int _flag, int _hitBy)
  {
    com.dpsmpx.lethalmetal.GameAudio.effect("hit");""")
        # Keep health/ammo at ordinary HUD maxima; do not inflate draw loops.
        s = s.replace("mAmmo--;", "if (!isTestMode()) mAmmo--;")
        s = patch(s, "  public final void Update()\n  {", """  public final void Update()
  {
    if (noclip) return;""")
        s = patch(s, "  public final void ManageTileCollision()\n  {", """  public final void ManageTileCollision()
  {
    if (noclip) return;""")
        s = patch(s, "  public final void EndCollision()\n  {", """  public final void EndCollision()
  {
    if (noclip) return;""")
        s = patch(s, "  private final void CheckFallDeath()\n  {", """  private final void CheckFallDeath()
  {
    if (isTestMode() && mBB.mBottom >= (mLevel.mEnvManager.GetHeight() << 4) - 16) {
      mRealY -= mBB.mBottom - ((mLevel.mEnvManager.GetHeight() << 4) - 17);
      GetBB();
      return;
    }""")
        # All four original draw completion branches use the same charge rule.
        assert s.count("if (mDirectFire && !Reloading())") == 4
        s = s.replace("if (mDirectFire && !Reloading())", "if (completeDraw())")
        # Give pickups a small automatic contact tolerance, not unlimited range.
        start = s.index("  public final void ManageObjCollision(CObjBase _obj)")
        prefix, body = s[:start], s[start:]
        body = patch(body, "    CBox lBox = _obj.mBB;", """    if (_obj instanceof CObjPowerUp) {
      if (near(_obj.mBB, 3)) collect((CObjPowerUp)_obj);
      return;
    }
    CBox lBox = _obj.mBB;""")
        body = patch(body, "    if (_obj == null || _obj.mTerminated || mTerminated) return;", "    if (noclip || _obj == null || _obj.mTerminated || mTerminated) return;")
        start_pickup = body.index("    if (_obj instanceof CObjPowerUp)", body.index("    CBox lBox"))
        end_pickup = body.index("    if (_obj instanceof CObjBullet)", start_pickup)
        s = prefix + body[:start_pickup] + body[end_pickup:]
    if name == "CObjButton.java":
        s = patch(s, "  public final void Activate()", """  public final int getLinkedElevatorId() { return mElevatorId; }

  public final void Activate()""")
    if name == "CObjTouchElevator.java":
        # Restore original terminal call / automatic return; retain faster travel.
        s = patch(s, "    SetA(A_WAIT_IN1);", """    mActions.SetUpdateMax(A_MOVE_TO1, 1);
    mActions.SetUpdateMax(A_MOVE_TO2, 1);
    SetA(A_WAIT_IN1);""")
        s = patch(s, "    SetA(A_MOVE_TO2);", """    SetA(A_MOVE_TO2);
    com.dpsmpx.lethalmetal.GameAudio.effect("lift");""")
        s = patch(s, "          SetA(A_MOVE_TO1);", """          SetA(A_MOVE_TO1);
          com.dpsmpx.lethalmetal.GameAudio.effect("lift");""")
    if name == "GameScreen.java":
        s = patch(s, "mMaxMainMenuOption = 5", "mMaxMainMenuOption = 6")
        # Main menu grows by one row; all original actions keep their order.
        for old, new in [(48,56),(40,48),(32,40),(24,32),(16,24)]:
            label = {48:"EXIT",40:"CREDITS",32:"HELP",24:"OPTIONS",16:"CONTINUE"}[old]
            s = patch(s, 'mFont.drawString(g, 52, '+str(old)+', CFont.F_ALIGN_LEFT, "'+label+'");',
                      'mFont.drawString(g, 52, '+str(new)+', CFont.F_ALIGN_LEFT, "'+label+'");')
        s = patch(s, 'mFont.drawString(g, 52, 24, CFont.F_ALIGN_LEFT, "CONTINUE");',
                  'mFont.drawString(g, 52, 16, CFont.F_ALIGN_LEFT, "TEST");\n        mFont.drawString(g, 52, 24, CFont.F_ALIGN_LEFT, "CONTINUE");')
        s = patch(s, "case 5: // exit the application", "case 6: // exit the application")
        s = patch(s, "case 4: // show credits", "case 5: // show credits")
        s = patch(s, "case 3: // show help", "case 4: // show help")
        s = patch(s, "case 2: // show options", "case 3: // show options")
        s = patch(s, "case 1: // continue the game, the level is responsible to read the options stored", """case 1: // isolated tester session
              mLevel.setTestMode(true);
              SetScreen(GS_GAME);
              break;

            case 2: // continue the game, the level is responsible to read the options stored
              mLevel.setTestMode(false);""")
        s = patch(s, "case 0: // new game - start from the first level", "case 0: // new game - start from the first level\n              mLevel.setTestMode(false);")
        s = patch(s, "      case GS_MAIN_MENU:\n        if (lOldScreen == GS_LOADING)", "      case GS_MAIN_MENU:\n        if (mLevel != null) mLevel.setTestMode(false);\n        if (lOldScreen == GS_LOADING)")
        s = patch(s, "  private volatile int publishedScreen = -1;", """  private volatile boolean publishedTestMode;
  private volatile int publishedLevel = 1;
  public int getPublishedLevel() { return publishedLevel; }
  public boolean isPublishedTestMode() { return publishedTestMode; }
  private volatile int publishedScreen = -1;""")
        s = patch(s, "      publishedScreen = mCurrentScreen;", "      publishedTestMode = mLevel != null && mLevel.isTestMode();\n      if (mLevel != null) publishedLevel = mLevel.getCurrentLevel();\n      publishedScreen = mCurrentScreen;")
        s = patch(s, 'worker = new Thread(this, "LethalMetal-17Hz")', 'worker = new Thread(this, "LethalMetal-30Hz")')
        s = patch(s, "  private Thread worker;", """  private Thread worker;
  private final com.dpsmpx.lethalmetal.ActionBuffer bufferedAction =
      new com.dpsmpx.lethalmetal.ActionBuffer();""")
        s = patch(s, "          mLevel.mPlayer.ComputeAction(_keyCurrent);", """          int actionMask = bufferedAction.select(_keyCurrent);
          int previousAction = mLevel.mPlayer.getDiagnosticAction();
          int previousAmmo = mLevel.mPlayer.mAmmo;
          mLevel.mPlayer.ComputeResponsiveAction(actionMask);
          bufferedAction.observe(previousAction != mLevel.mPlayer.getDiagnosticAction()
              || previousAmmo != mLevel.mPlayer.mAmmo);
          if (!mLevel.mPlayer.canBufferAction(actionMask)) bufferedAction.cancelPending();""")
        s = patch(s, "    _keyCurrent = _keyOff = _key = _keyReleased = _keyPressed = 0;",
                  "    _keyCurrent = _keyOff = _key = _keyReleased = _keyPressed = 0;\n    bufferedAction.clear();\n    if (mLevel != null && mLevel.mPlayer != null) { mLevel.mPlayer.clearUseLatch(); mLevel.mPlayer.endTestFlight(); }")
        # Release+press of the same key may arrive within one dispatch batch.
        # Explicit release edges must reset the USE latch and action-buffer edge.
        s = patch(s, "    _keyCurrent &= ~getKeyMask(keyCode);", """    bufferedAction.released(getKeyMask(keyCode));
    if (mLevel != null && mLevel.mPlayer != null) {
      if (keyCode == 48) mLevel.mPlayer.clearUseLatch();
      if (keyCode == 50 || keyCode == 52 || keyCode == 54 || keyCode == 56) mLevel.mPlayer.endTestFlight();
    }
    _keyCurrent &= ~getKeyMask(keyCode);""")
        s = patch(s, "  private volatile int publishedScreen = -1;", """  private volatile int publishedScreen = -1;
  private volatile com.dpsmpx.lethalmetal.UseHint publishedUseHint = com.dpsmpx.lethalmetal.UseHint.NONE;
  public com.dpsmpx.lethalmetal.UseHint getPublishedUseHint() { return publishedUseHint; }""")
        s = patch(s, "      publishedScreen = mCurrentScreen;", """      publishedUseHint = mCurrentScreen == GS_GAME && mLevel != null && mLevel.mPlayer != null
          ? mLevel.mPlayer.getUseHint() : com.dpsmpx.lethalmetal.UseHint.NONE;
      publishedScreen = mCurrentScreen;
      com.dpsmpx.lethalmetal.GameAudio.sync(engine.CFeedback.getInstance().getSoundState(),
          mCurrentScreen == GS_GAME || mCurrentScreen == GS_TEXT);""")
        # Keep reading time and brand visibility approximately constant at the faster tick rate.
        s = s.replace("if (mFrames >= 50)", "if (mFrames >= 88)")
        s = s.replace("if (mFrames >= 12)", "if (mFrames >= 21)")
    return s
