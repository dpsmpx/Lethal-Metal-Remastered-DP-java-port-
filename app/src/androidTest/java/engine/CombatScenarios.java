package engine;

/** Exercises original combat/action entry points with deterministic fixtures. */
final class CombatScenarios {
    private static void check(boolean ok,String name){if(!ok)throw new AssertionError(name);}
    private static <T extends CObjBase> T first(CLevel level,Class<T> cls){
        for(Object o:level.mObjectManager.mObjects)if(cls.isInstance(o))return cls.cast(o);
        throw new AssertionError("Missing "+cls.getSimpleName());
    }
    private static CObjBullet hit(CLevel level,CObjBase owner,CObjBase target,int damage){
        CObjBullet b=new CObjBullet(owner,level.mSpriteManager.AddSprite("BULL"),30,340,0,damage,100);
        b.mBB.mLeft=target.mBB.mLeft;b.mBB.mRight=target.mBB.mRight;
        b.mBB.mTop=target.mBB.mTop;b.mBB.mBottom=target.mBB.mBottom;
        return b;
    }
    static void run(CLevel level){
        level.ReadMap();
        CObjPlayer p=level.mPlayer;
        p.SetA(CObjPlayer.A_STOP_RIGHT);
        p.ComputeAction(32);
        check(p.mCurrentAction==CObjPlayer.A_MOVE_RIGHT,"walk right");
        p.SetA(CObjPlayer.A_STOP_LEFT);
        p.ComputeAction(16);
        check(p.mCurrentAction==CObjPlayer.A_MOVE_LEFT,"walk left");
        p.SetA(CObjPlayer.A_STOP_RIGHT);
        p.mCanDescendLadderDown=false;p.mCanGrabLadderDown=false;
        p.ComputeAction(512);
        check(p.mCurrentAction==CObjPlayer.A_CROUCH_RIGHT,"crouch");
        p.ComputeAction(4096);
        check(p.mCurrentAction==CObjPlayer.A_STOP_RIGHT,"stand");
        p.mCanPushButton=false;p.mAmmo=5;
        p.ComputeAction(256);
        check(p.mAmmo==4&&p.mCurrentAction==CObjPlayer.A_DRAW_WEAPON_RIGHT,"draw weapon consumes ammo");
        p.SetA(CObjPlayer.A_STOP_RIGHT);p.mAmmo=0;
        p.ComputeAction(256);
        check(p.mAmmo==0&&p.mCurrentAction==CObjPlayer.A_STOP_RIGHT,"no ammo prevents firing");

        CObjAIShooter shooter=first(level,CObjAIShooter.class);
        shooter.SetA(CObjAIShooter.A_STOP_LEFT);
        int hp=shooter.GetHP();
        CObjBullet shot=hit(level,p,shooter,1);
        shooter.ManageObjCollision(shot);
        check(shot.GetTerminated()&&shooter.GetHP()==hp-1,"shooter takes projectile damage");
        CObjAISlasher slasher=first(level,CObjAISlasher.class);
        int robotHP=slasher.GetHP();
        shot.mBB.mLeft=slasher.mBB.mLeft;shot.mBB.mRight=slasher.mBB.mRight;
        shot.mBB.mTop=slasher.mBB.mTop;shot.mBB.mBottom=slasher.mBB.mBottom;
        slasher.ManageObjCollision(shot);
        check(slasher.GetHP()==robotHP,"consumed projectile cannot damage second target");
        CObjBullet robotShot=hit(level,p,slasher,robotHP);
        slasher.ManageObjCollision(robotShot);
        check(slasher.IsDead()&&robotShot.GetTerminated(),"slasher killed by projectile");
        slasher.Update();
        check(slasher.GetTerminated(),"dead slasher removed");

        p.SetA(CObjPlayer.A_STOP_RIGHT);p.SetHP(3);
        CObjBullet own=hit(level,p,p,1);
        p.ManageObjCollision(own);
        check(p.GetHP()==3,"player ignores own projectile");
        CObjBullet hostile=hit(level,shooter,p,1);
        p.ManageObjCollision(hostile);
        check(p.GetHP()==2&&hostile.GetTerminated(),"enemy projectile hits player");
        p.SetA(CObjPlayer.A_STOP_RIGHT);
        p.ManageObjCollision(hostile);
        check(p.GetHP()==2,"consumed projectile cannot hit player twice");
        System.out.println("PASS: original movement/crouch/fire states, shooter damage, slasher death, player damage and projectile consumption");
    }
}
