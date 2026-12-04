package com.dpsmpx.lethalmetal;

import android.app.Activity;
import android.app.Instrumentation;
import android.content.Intent;
import android.os.SystemClock;
import settings.Options;
import settings.OptionsStore;
import ui.GameScreen;

/** Real original engine through its public menu/input path, on a fresh test installation. */
final class GameplaySmoke {
    private static void check(boolean ok,String message){if(!ok)throw new AssertionError(message);}
    private static void waitFrames(GameScreen g,int count){
        long target=g.getFrameCount()+count, deadline=SystemClock.elapsedRealtime()+10000;
        while(g.getFrameCount()<target && SystemClock.elapsedRealtime()<deadline){
            check(g.isRunning(),"worker stopped");SystemClock.sleep(25);
        }
        check(g.getFrameCount()>=target,"frame timeout");
    }
    private static void screen(GameScreen g,int expected){
        long deadline=SystemClock.elapsedRealtime()+18000;
        while(g.getPublishedScreen()!=expected && SystemClock.elapsedRealtime()<deadline){
            check(g.isRunning(),"worker stopped waiting for screen "+expected);SystemClock.sleep(25);
        }
        check(g.getPublishedScreen()==expected,"expected screen "+expected+" got "+g.getPublishedScreen());
    }
    private static void tap(GameScreen g,int key){
        g.enqueueKey(key,true);g.enqueueKey(key,false);waitFrames(g,9);
    }
    private static void checkpoint(){
        OptionsStore s=OptionsStore.getInstance();
        Options old=s.loadGameOptions();
        try{
            s.saveGameOptions(new Options(298,129,(byte)1,false,(byte)1));
            Options actual=s.loadGameOptions();
            check(actual.getX()==298&&actual.getY()==129&&!actual.isNewLevel()&&actual.getSound()==1,"checkpoint roundtrip");
            s.saveGameOptions(new Options(0,0,(byte)1,true,(byte)0));
            actual=s.loadGameOptions();
            check(actual.isNewLevel()&&actual.getX()==0&&actual.getSound()==0,"new-game roundtrip");
        }finally{s.saveGameOptions(old);}
    }
    static void run(Instrumentation instrumentation){
        checkpoint();
        Intent intent=new Intent(Intent.ACTION_MAIN).setClassName(instrumentation.getTargetContext(),"com.dpsmpx.lethalmetal.MainActivity");
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        Activity activity=instrumentation.startActivitySync(intent);
        try{
            check(RuntimeBridge.screen instanceof GameScreen,"legacy screen not attached");
            GameScreen game=(GameScreen)RuntimeBridge.screen;
            screen(game,GameScreen.GS_MAIN_MENU);waitFrames(game,8);
            // Options, help and credits via the original menu state machine.
            tap(game,56);tap(game,56);tap(game,53);screen(game,GameScreen.GS_OPTIONS_MENU);
            tap(game,56);tap(game,53);screen(game,GameScreen.GS_MAIN_MENU);
            tap(game,56);tap(game,53);screen(game,GameScreen.GS_HELP);
            tap(game,53);screen(game,GameScreen.GS_MAIN_MENU);
            tap(game,56);tap(game,53);screen(game,GameScreen.GS_CREDITS);
            tap(game,53);screen(game,GameScreen.GS_MAIN_MENU);
            tap(game,56);tap(game,56);tap(game,53);screen(game,GameScreen.GS_GAME);
            check(game.hasLoadedPlayer(),"map did not initialize player");
            tap(game,-7);screen(game,GameScreen.GS_PAUSE_MENU);
            tap(game,53);screen(game,GameScreen.GS_GAME);
            // Exercise original input and frame updates; no claim of exhaustive physics parity.
            tap(game,54);tap(game,49);tap(game,53);tap(game,48);
            check(game.isRunning(),"game stopped on input");
            waitFrames(game,5);
            System.out.println("PASS: checkpoint, boot, options, help, credits, new game, pause/resume and input");
        }finally{
            instrumentation.runOnMainSync(activity::finish);
        }
    }
}
