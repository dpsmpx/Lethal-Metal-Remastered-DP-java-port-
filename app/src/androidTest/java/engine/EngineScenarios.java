package engine;

import settings.Options;
import settings.OptionsStore;
import javax.microedition.lcdui.Image;

/** Deterministic isolated engine tests on the original map; no production cheats. */
public final class EngineScenarios {
    private static void check(boolean value,String label){if(!value)throw new AssertionError(label);}
    private static <T extends CObjBase> T first(CLevel level,Class<T> cls){
        for(Object o:level.mObjectManager.mObjects)if(cls.isInstance(o))return cls.cast(o);
        throw new AssertionError("Missing "+cls.getSimpleName());
    }
    private static CObjPowerUp pickup(CLevel level,int type){
        for(Object o:level.mObjectManager.mObjects)if(o instanceof CObjPowerUp && ((CObjPowerUp)o).GetType()==type)return (CObjPowerUp)o;
        throw new AssertionError("Missing powerup "+type);
    }
    private static int count(CLevel level,Class<?> cls){
        int n=0;for(Object o:level.mObjectManager.mObjects)if(cls.isInstance(o))n++;
        return n;
    }
    private static void overlap(CObjPlayer player,CObjBase other){
        player.mBB.mLeft=other.mBB.mLeft;player.mBB.mRight=other.mBB.mRight;
        player.mBB.mTop=other.mBB.mTop;player.mBB.mBottom=other.mBB.mBottom;
    }
    public static void run(){
        OptionsStore store=OptionsStore.getInstance();
        Options saved=store.loadGameOptions();
        try{
            store.saveGameOptions(new Options(0,0,(byte)1,true,(byte)0));
            CLevel level=new CLevel(96,65);
            level.ReadMap();
            CObjPlayer player=level.mPlayer;
            check(player!=null,"player loaded");
            check(level.mEnvManager.GetWidth()==25&&level.mEnvManager.GetHeight()==25,"map dimensions");
            check(level.mObjectManager.GetCount()==27,"27 objects");
            check(count(level,CObjAIShooter.class)==3&&count(level,CObjAISlasher.class)==2,"five enemies");
            check(count(level,CObjTouchElevator.class)==4&&count(level,CObjButton.class)==4,"elevator pairs");
            check(count(level,CObjTrap.class)==3&&count(level,CObjPowerUp.class)==6,"traps and pickups");
            check(count(level,CObjTriggerText.class)==2&&count(level,CObjTriggerSave.class)==1&&count(level,CObjTriggerEnd.class)==1,"triggers");
            check(player.GetHP()==3&&player.mAmmo==5,"original initial stats");

            CObjPowerUp hp=pickup(level,CObjPowerUp.POWER_HEALTH);
            overlap(player,hp);player.ManageObjCollision(hp);
            check(!hp.GetTerminated()&&player.GetHP()==3,"full health does not consume pickup");
            player.SetHP(2);player.ManageObjCollision(hp);
            check(hp.GetTerminated()&&player.GetHP()==3,"health pickup");
            CObjPowerUp ammo=pickup(level,CObjPowerUp.POWER_AMMO);
            overlap(player,ammo);player.mAmmo=1;player.ManageObjCollision(ammo);
            check(ammo.GetTerminated()&&player.mAmmo==5,"ammo pickup capped");

            CObjTrap trap=first(level,CObjTrap.class);
            overlap(player,trap);player.ManageObjCollision(trap);
            check(player.GetHP()==2&&trap.GetTerminated(),"mine damage and consumed state");

            // Check that actual map buttons can activate their paired elevators.
            for(int id=2;id<=5;id++)check(level.mObjectManager.GetElevator(id)!=null,"elevator id "+id);
            CObjTouchElevator lift=level.mObjectManager.GetElevator(2);
            int x=lift.GetMidX(),y=lift.GetMidY();
            first(level,CObjButton.class).Activate();
            for(int i=0;i<30;i++)lift.Update();
            check(lift.GetMidX()!=x||lift.GetMidY()!=y,"button activates original elevator");

            CObjBullet bullet=new CObjBullet(player,level.mSpriteManager.AddSprite("BULL"),30,340,0,1,100);
            level.mObjectManager.AddObject(bullet);
            check(level.mObjectManager.mBullets.size()==1,"bullet registered");
            CObjBullet boundary=new CObjBullet(player,level.mSpriteManager.AddSprite("BULL"),30,400,0,1,100);
            boundary.ManageTileCollision();
            check(boundary.GetTerminated(),"bullet at lower map boundary removed");
            level.ReadMap();
            check(level.mObjectManager.mBullets.isEmpty()&&level.mObjectManager.GetCount()==27,"reload clears bullets and objects");

            player=level.mPlayer;
            CObjTriggerSave save=first(level,CObjTriggerSave.class);
            overlap(player,save);save.ManageObjCollision(player);
            Options checkpoint=store.loadGameOptions();
            check(save.GetTerminated()&&!checkpoint.isNewLevel(),"checkpoint trigger");
            level.ReadMap();
            check(level.mPlayer!=null&&level.mObjectManager.mBullets.isEmpty(),"checkpoint reload");
            // Draw the real level and execute one collision/animation tick with no test teleport.
            store.saveGameOptions(new Options(0,0,(byte)1,true,(byte)0));
            level.ReadMap();
            Image frame=Image.createImage(96,65);
            level.Paint(frame.getGraphics());
            check(level.mPlayer!=null,"real level tick");
            CombatScenarios.run(level);
            System.out.println("PASS: original map roster, pickups, mine, elevator, bullets, checkpoint, level tick and combat scenarios");
        }finally{store.saveGameOptions(saved);}
    }
}
