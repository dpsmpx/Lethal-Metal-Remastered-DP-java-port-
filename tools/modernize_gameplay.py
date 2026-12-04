"""Explicit gameplay adaptations; upstream source and reference test copy stay untouched."""

def patch(source, old, new):
    assert old in source, old
    return source.replace(old, new, 1)


def modernize(name, s):
    if name == "CObjPlayer.java":
        s = patch(s, "  boolean mCanPushButton;", """  boolean mCanPushButton;
  private boolean mUseHeld;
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
    return true;
  }

  // Query and execution use the same priorities and range checks.
  private CObjBase useTarget() {
    java.util.Vector objects = mLevel.mObjectManager.mObjects;
    for (int i=0; i<objects.size(); i++) {
      CObjBase o = (CObjBase)objects.elementAt(i);
      if (o instanceof CObjTouchElevator && !o.GetTerminated()
          && ((CObjTouchElevator)o).OverPlatform(mBB)) return o;
    }
    for (int i=0; i<objects.size(); i++) {
      CObjBase o = (CObjBase)objects.elementAt(i);
      if (o instanceof CObjPowerUp && !o.GetTerminated() && near(o.mBB, 8)) {
        int type = ((CObjPowerUp)o).GetType();
        if ((type == CObjPowerUp.POWER_AMMO && mAmmo < 5)
            || (type == CObjPowerUp.POWER_HEALTH && mHP < 3)) return o;
      }
    }
    for (int i=0; i<objects.size(); i++) {
      CObjBase o = (CObjBase)objects.elementAt(i);
      if (o instanceof CObjButton && !o.GetTerminated() && near(o.mBB, 6)) {
        CObjTouchElevator lift = mLevel.mObjectManager.GetElevator(((CObjButton)o).getLinkedElevatorId());
        if (lift != null && lift.Does(CObjElevator.A_WAIT_IN1)) return o;
      }
    }
    for (int i=0; i<objects.size(); i++) {
      CObjBase o = (CObjBase)objects.elementAt(i);
      if (o instanceof CObjTouchElevator && !o.GetTerminated()
          && ((CObjTouchElevator)o).canRecallFrom(this)) return o;
    }
    return null;
  }

  public final com.dpsmpx.lethalmetal.UseHint getUseHint() {
    if (mHP <= 0) return com.dpsmpx.lethalmetal.UseHint.NONE;
    CObjBase target = useTarget();
    if (target instanceof CObjTouchElevator) {
      CObjTouchElevator lift = (CObjTouchElevator)target;
      if (!lift.OverPlatform(mBB)) return com.dpsmpx.lethalmetal.UseHint.CALL;
      if (lift.Does(CObjElevator.A_WAIT_IN1) || lift.Does(CObjElevator.A_WAIT_IN2))
        return com.dpsmpx.lethalmetal.UseHint.RIDE;
      return com.dpsmpx.lethalmetal.UseHint.MOVING;
    }
    if (target instanceof CObjButton) return com.dpsmpx.lethalmetal.UseHint.CALL;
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
    if (target instanceof CObjTouchElevator) {
      CObjTouchElevator lift = (CObjTouchElevator)target;
      if (!lift.rideFrom(this)) lift.recallFrom(this);
    } else if (target instanceof CObjButton) ((CObjButton)target).Activate();
    else if (target instanceof CObjPowerUp) collect((CObjPowerUp)target);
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
    if (!responsiveCombatReady) {
      responsiveCombatReady = true;
      // A new player has not fired yet: no initial artificial reload delay.
      mTimeReload = mTimeReloadMax;
    }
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
        start_pickup = body.index("    if (_obj instanceof CObjPowerUp)", body.index("    CBox lBox"))
        end_pickup = body.index("    if (_obj instanceof CObjBullet)", start_pickup)
        s = prefix + body[:start_pickup] + body[end_pickup:]
    if name == "CObjButton.java":
        s = patch(s, "  public final void Activate()", """  public final int getLinkedElevatorId() { return mElevatorId; }

  public final void Activate()""")
    if name == "CObjElevator.java":
        s = patch(s, "  public final boolean OverPlatform(CBox _bb)", """  // Only touch elevators expose these explicit endpoint controls.
  final boolean rideFrom(CObjPlayer player) {
    if (!OverPlatform(player.mBB)) return false;
    if (Does(A_WAIT_IN1)) SetA(A_MOVE_TO2);
    else if (Does(A_WAIT_IN2)) SetA(A_MOVE_TO1);
    // An in-flight ride is already in progress: never reverse in mid-air.
    return true;
  }

  private boolean nearEndpoint(CObjPlayer p, CPoint destination) {
    int width = mBB.mRight - mBB.mLeft;
    return Math.abs(p.mBB.mBottom - destination.y) <= 8
        && p.mBB.mRight >= destination.x - 6
        && p.mBB.mLeft <= destination.x + width + 6;
  }

  final boolean canRecallFrom(CObjPlayer player) {
    return (Does(A_WAIT_IN1) && nearEndpoint(player, mDestination2))
        || (Does(A_WAIT_IN2) && nearEndpoint(player, mDestination1));
  }

  final boolean recallFrom(CObjPlayer player) {
    if (Does(A_WAIT_IN1) && nearEndpoint(player, mDestination2)) {
      SetA(A_MOVE_TO2); return true;
    }
    if (Does(A_WAIT_IN2) && nearEndpoint(player, mDestination1)) {
      SetA(A_MOVE_TO1); return true;
    }
    return false;
  }

  public final boolean OverPlatform(CBox _bb)""")
    if name == "CObjTouchElevator.java":
        s = patch(s, "0, 50000, (byte)1", "0, Integer.MAX_VALUE, (byte)1")
        s = patch(s, "    SetA(A_WAIT_IN1);", """    mActions.SetUpdateMax(A_MOVE_TO1, 1);
    mActions.SetUpdateMax(A_MOVE_TO2, 1);
    SetA(A_WAIT_IN1);""")
        start = s.index("  public final void ManageObjCollision")
        s = s[:start] + """  public final void ManageObjCollision(CObjBase _obj)
  {
    // Landing on the lift must not unexpectedly carry the player away.
    // The rider chooses departure with USE, at either endpoint.
    super.ManageObjCollision(_obj);
  }
}
"""
    if name == "GameScreen.java":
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
                  "    _keyCurrent = _keyOff = _key = _keyReleased = _keyPressed = 0;\n    bufferedAction.clear();\n    if (mLevel != null && mLevel.mPlayer != null) mLevel.mPlayer.clearUseLatch();")
        # Release+press of the same key may arrive within one dispatch batch.
        # Explicit release edges must reset the USE latch and action-buffer edge.
        s = patch(s, "    _keyCurrent &= ~getKeyMask(keyCode);", """    bufferedAction.released(getKeyMask(keyCode));
    if (keyCode == 48 && mLevel != null && mLevel.mPlayer != null) mLevel.mPlayer.clearUseLatch();
    _keyCurrent &= ~getKeyMask(keyCode);""")
        s = patch(s, "  private volatile int publishedScreen = -1;", """  private volatile int publishedScreen = -1;
  private volatile com.dpsmpx.lethalmetal.UseHint publishedUseHint = com.dpsmpx.lethalmetal.UseHint.NONE;
  public com.dpsmpx.lethalmetal.UseHint getPublishedUseHint() { return publishedUseHint; }""")
        s = patch(s, "      publishedScreen = mCurrentScreen;", """      publishedUseHint = mCurrentScreen == GS_GAME && mLevel != null && mLevel.mPlayer != null
          ? mLevel.mPlayer.getUseHint() : com.dpsmpx.lethalmetal.UseHint.NONE;
      publishedScreen = mCurrentScreen;""")
        # Replace the one original lift hint in the displayed text, not the map asset.
        s = patch(s, '    String[] lines = normalized.split(', '    if ("Press 5\\nto call the elevator".equals(normalized)) normalized = "0 CALLS LIFT\\n0 RIDES LIFT";\n    String[] lines = normalized.split(')
        # Keep reading time and brand visibility approximately constant at the faster tick rate.
        s = s.replace("if (mFrames >= 50)", "if (mFrames >= 88)")
        s = s.replace("if (mFrames >= 12)", "if (mFrames >= 21)")
    return s
