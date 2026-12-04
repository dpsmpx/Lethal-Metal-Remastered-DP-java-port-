package com.dpsmpx.lethalmetal;

import android.app.Activity;
import android.app.Instrumentation;
import android.os.SystemClock;
import java.lang.reflect.Field;
import engine.CLevel;
import engine.CObjBase;
import engine.CObjPlayer;
import engine.CObjTriggerText;
import engine.CObjTriggerEnd;
import settings.OptionsStore;
import ui.GameScreen;

/** Original map trigger integration. Position fixtures exist only in the test APK. */
final class StoryScenarios {
    private static void check(boolean ok,String message){if(!ok)throw new AssertionError(message);}
    private static void awaitScreen(GameScreen g,int expected){
        long end=SystemClock.elapsedRealtime()+12000;
        while(g.getPublishedScreen()!=expected&&SystemClock.elapsedRealtime()<end){
            check(g.isRunning(),"story worker stopped");SystemClock.sleep(25);
        }
        check(g.getPublishedScreen()==expected,"story screen "+expected+" got "+g.getPublishedScreen());
    }
    private static Object field(Object o,Class<?> cls,String name){
        try{Field f=cls.getDeclaredField(name);f.setAccessible(true);return f.get(o);}
        catch(Exception e){throw new AssertionError(name,e);}
    }
    private static <T extends CObjBase> T first(CLevel level,Class<T> cls){
        for(Object o:level.mObjectManager.mObjects)if(cls.isInstance(o)&&!((CObjBase)o).GetTerminated())return cls.cast(o);
        throw new AssertionError("Missing "+cls.getSimpleName());
    }
    private static void freeze(GameScreen game){
        RuntimeBridge.setActive(false);
        long end=SystemClock.elapsedRealtime()+3000,last=game.getFrameCount();
        int stable=0;
        while(SystemClock.elapsedRealtime()<end){
            SystemClock.sleep(80);
            long now=game.getFrameCount();
            if(now==last){if(++stable>=3)return;}else stable=0;
            last=now;
        }
        throw new AssertionError("game worker did not pause");
    }
    private static void fireTrigger(GameScreen game,Class<? extends CObjBase> cls){
        freeze(game);
        try{
            CLevel level=(CLevel)field(game,GameScreen.class,"mLevel");
            CObjBase trigger=first(level,cls);
            CObjPlayer p=level.mPlayer;
            p.mBB.mLeft=trigger.mBB.mLeft;p.mBB.mRight=trigger.mBB.mRight;
            p.mBB.mTop=trigger.mBB.mTop;p.mBB.mBottom=trigger.mBB.mBottom;
            trigger.ManageObjCollision(p);
            check(trigger.GetTerminated(),"trigger consumed");
            trigger.ManageObjCollision(p); // idempotent
        }finally{RuntimeBridge.setActive(true);}
    }
    private static void tap(Instrumentation ins,Activity activity,int key){
        ins.runOnMainSync(()->{
            android.view.View v=activity.getWindow().getDecorView().findViewWithTag("key:"+key);
            check(v!=null,"missing key");v.performClick();
        });
    }
    static void run(Instrumentation ins,Activity activity,GameScreen game){
        fireTrigger(game,CObjTriggerText.class);
        awaitScreen(game,GameScreen.GS_TEXT);
        // Original text screen auto-dismisses after 50 ticks.
        awaitScreen(game,GameScreen.GS_GAME);
        fireTrigger(game,CObjTriggerEnd.class);
        awaitScreen(game,GameScreen.GS_ENDLEVEL);
        check(OptionsStore.getInstance().loadGameOptions().isNewLevel()
            &&OptionsStore.getInstance().loadGameOptions().getLevelNo()==2,"end trigger advances campaign");
        SystemClock.sleep(500);tap(ins,activity,53);
        awaitScreen(game,GameScreen.GS_GAME);
        check(game.hasLoadedPlayer()&&game.getPublishedLevel()==2,"next level initialized");
        // Confirm death/retry loads the current campaign level, not map 1.
        freeze(game);
        try{
            CLevel level=(CLevel)field(game,GameScreen.class,"mLevel");
            level.mPlayer.SetHP(0);
        }finally{RuntimeBridge.setActive(true);}
        awaitScreen(game,GameScreen.GS_ENDGAME_DEATH);
        SystemClock.sleep(500);tap(ins,activity,53);
        awaitScreen(game,GameScreen.GS_GAME);
        check(game.hasLoadedPlayer()&&game.getPublishedLevel()==2,"retry initialized current level");
        System.out.println("PASS: original story trigger, auto-dismiss, end level, checkpoint reset, death/retry");
    }
}
