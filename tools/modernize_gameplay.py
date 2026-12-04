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

  // Explicit USE is independent of the legacy shooting/animation state.
  // Prefer a ridden platform, then a nearby terminal, then recall or pickup.
  private void useNearby() {
    java.util.Vector objects = mLevel.mObjectManager.mObjects;
    for (int i=0; i<objects.size(); i++) {
      CObjBase o = (CObjBase)objects.elementAt(i);
      if (o instanceof CObjTouchElevator && !o.GetTerminated()
          && ((CObjTouchElevator)o).rideFrom(this)) return;
    }
    for (int i=0; i<objects.size(); i++) {
      CObjBase o = (CObjBase)objects.elementAt(i);
      if (o instanceof CObjButton && !o.GetTerminated() && near(o.mBB, 6)) {
        ((CObjButton)o).Activate(); return;
      }
    }
    for (int i=0; i<objects.size(); i++) {
      CObjBase o = (CObjBase)objects.elementAt(i);
      if (o instanceof CObjTouchElevator && !o.GetTerminated()
          && ((CObjTouchElevator)o).recallFrom(this)) return;
    }
    for (int i=0; i<objects.size(); i++) {
      CObjBase o = (CObjBase)objects.elementAt(i);
      if (o instanceof CObjPowerUp && near(o.mBB, 8)
          && collect((CObjPowerUp)o)) return;
    }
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
          mLevel.mPlayer.ComputeAction(actionMask);
          bufferedAction.observe(previousAction != mLevel.mPlayer.getDiagnosticAction()
              || previousAmmo != mLevel.mPlayer.mAmmo);""")
        s = patch(s, "    _keyCurrent = _keyOff = _key = _keyReleased = _keyPressed = 0;",
                  "    _keyCurrent = _keyOff = _key = _keyReleased = _keyPressed = 0;\n    bufferedAction.clear();\n    if (mLevel != null && mLevel.mPlayer != null) mLevel.mPlayer.clearUseLatch();")
        # Replace the one original lift hint in the displayed text, not the map asset.
        s = patch(s, '    String[] lines = normalized.split(', '    if ("Press 5\\nto call the elevator".equals(normalized)) normalized = "0 CALLS LIFT\\n0 RIDES LIFT";\n    String[] lines = normalized.split(')
        # Keep reading time and brand visibility approximately constant at the faster tick rate.
        s = s.replace("if (mFrames >= 50)", "if (mFrames >= 88)")
        s = s.replace("if (mFrames >= 12)", "if (mFrames >= 21)")
    return s
