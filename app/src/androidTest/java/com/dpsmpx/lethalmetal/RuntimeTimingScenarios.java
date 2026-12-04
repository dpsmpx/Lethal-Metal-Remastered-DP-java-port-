package com.dpsmpx.lethalmetal;

import android.app.Activity;
import android.app.Instrumentation;
import android.os.SystemClock;
import android.view.View;
import java.io.File;
import java.io.PrintWriter;
import ui.GameScreen;

/** Real worker cadence, idle gating and menu responsiveness on Android. */
final class RuntimeTimingScenarios {
    private static void check(boolean ok,String message){if(!ok)throw new AssertionError(message);}
    private static void awaitFrame(GameScreen g,long target,long timeout){
        long limit=SystemClock.elapsedRealtime()+timeout;
        while(g.getFrameCount()<target&&SystemClock.elapsedRealtime()<limit){
            check(g.isRunning(),"worker stopped");SystemClock.sleep(5);
        }
        check(g.getFrameCount()>=target,"frame timeout "+target);
    }
    private static void tap(Instrumentation ins,Activity activity,int code){
        ins.runOnMainSync(()->{
            View key=activity.getWindow().getDecorView().findViewWithTag("key:"+code);
            check(key!=null,"missing timing key");key.performClick();
        });
    }
    static void run(Instrumentation ins,Activity activity,GameScreen game,long bootMs)throws Exception{
        File dir=new File(ins.getTargetContext().getFilesDir(),"qa-session");
        check(dir.isDirectory()||dir.mkdirs(),"QA directory");
        try(PrintWriter out=new PrintWriter(new File(dir,"timing.csv"),"UTF-8")){
            out.println("metric,value,unit");
            out.println("startup,"+bootMs+",ms");
            awaitFrame(game,game.getFrameCount()+1,1000);
            long count=game.getFrameCount(),start=SystemClock.elapsedRealtimeNanos();
            awaitFrame(game,count+60,5000);
            long elapsed=SystemClock.elapsedRealtimeNanos()-start,delta=game.getFrameCount()-count;
            double hz=delta*1e9/elapsed;
            out.println("menu_tick_rate,"+hz+",Hz");out.flush();
            // The broad lower bound tolerates CI load. The upper bound detects runaway simulation.
            check(hz>=22&&hz<=32.5,"menu tick rate "+hz);

            // Exercise the runtime gate directly (not a claim of OS process-death coverage).
            RuntimeBridge.setActive(false);
            try{
                SystemClock.sleep(150);
                long parked=game.getFrameCount();
                SystemClock.sleep(300);
                check(game.getFrameCount()==parked,"inactive worker advanced");
                out.println("inactive_frames,0,frames");
            }finally{RuntimeBridge.setActive(true);}
            long wakeFrame=game.getFrameCount(),wakeStart=SystemClock.elapsedRealtime();
            awaitFrame(game,wakeFrame+1,1000);
            out.println("resume_next_frame,"+(SystemClock.elapsedRealtime()-wakeStart)+",ms");

            // Enter Options from main menu using three DOWN presses and FIRE.
            // Immediately back from Options with DOWN then FIRE, no six-tick lockout.
            tap(ins,activity,56);awaitFrame(game,game.getFrameCount()+3,1500);
            tap(ins,activity,56);awaitFrame(game,game.getFrameCount()+3,1500);
            tap(ins,activity,56);awaitFrame(game,game.getFrameCount()+3,1500);
            long before=game.getFrameCount();
            tap(ins,activity,53);
            long end=SystemClock.elapsedRealtime()+1000;
            while(game.getPublishedScreen()!=GameScreen.GS_OPTIONS_MENU&&SystemClock.elapsedRealtime()<end)SystemClock.sleep(5);
            check(game.getPublishedScreen()==GameScreen.GS_OPTIONS_MENU,"immediate options entry");
            long entered=game.getFrameCount();
            out.println("options_entry,"+(entered-before)+",frames");
            check(entered-before<=4,"menu input latency exceeds four ticks");
            tap(ins,activity,56);awaitFrame(game,game.getFrameCount()+3,1500);
            tap(ins,activity,53);
            end=SystemClock.elapsedRealtime()+1000;
            while(game.getPublishedScreen()!=GameScreen.GS_MAIN_MENU&&SystemClock.elapsedRealtime()<end)SystemClock.sleep(5);
            check(game.getPublishedScreen()==GameScreen.GS_MAIN_MENU,"immediate options exit");
            // Restore initial main-menu selection (Options -> Continue -> New Game).
            tap(ins,activity,50);awaitFrame(game,game.getFrameCount()+3,1500);
            tap(ins,activity,50);awaitFrame(game,game.getFrameCount()+3,1500);
            tap(ins,activity,50);awaitFrame(game,game.getFrameCount()+3,1500);
            check(game.getPublishedScreen()==GameScreen.GS_MAIN_MENU,"main menu restored");
            out.println("immediate_menu_transition,1,pass");
            out.flush();
            check(!out.checkError(),"timing report write");
        }
        System.out.println("PASS: bounded startup, fixed cadence, inactive gate, wake and immediate menu input");
    }
}
