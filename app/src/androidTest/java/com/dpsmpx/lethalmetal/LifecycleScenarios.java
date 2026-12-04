package com.dpsmpx.lethalmetal;

import android.app.Activity;
import android.app.Instrumentation;
import android.content.Intent;
import android.os.SystemClock;
import android.view.View;
import ui.GameScreen;

/** Real Activity recreation and exit/relaunch after the route probe. */
final class LifecycleScenarios {
    private static void check(boolean ok,String name){if(!ok)throw new AssertionError(name);}
    private static void await(java.util.concurrent.Callable<Boolean> condition,String name)throws Exception{
        long end=SystemClock.elapsedRealtime()+8000;
        while(!condition.call()&&SystemClock.elapsedRealtime()<end)SystemClock.sleep(25);
        check(condition.call(),name);
    }
    private static Activity launch(Instrumentation ins){
        Intent i=new Intent(Intent.ACTION_MAIN).setClassName(ins.getTargetContext(),"com.dpsmpx.lethalmetal.MainActivity");
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        return ins.startActivitySync(i);
    }
    private static void tap(Instrumentation ins,Activity a,int code,GameScreen game){
        ins.runOnMainSync(()->{
            View v=a.getWindow().getDecorView().findViewWithTag("key:"+code);
            check(v!=null,"lifecycle key");v.performClick();
        });
        SessionReplay.frames(game,4);
    }
    static void run(Instrumentation ins)throws Exception{
        await(()->RuntimeBridge.screen==null&&RuntimeBridge.activity==null,"prior activity shutdown");
        Activity first=launch(ins);
        GameScreen game=(GameScreen)RuntimeBridge.screen;
        try{
            await(()->game.getPublishedScreen()==GameScreen.GS_MAIN_MENU,"relaunch menu");
            long before=game.getFrameCount();
            ins.runOnMainSync(first::recreate);
            await(()->RuntimeBridge.activity!=null&&RuntimeBridge.activity!=first&&RuntimeBridge.isActive(),"activity recreated");
            Activity replacement=RuntimeBridge.activity;
            check(RuntimeBridge.screen==game,"recreation must retain original worker");
            SessionReplay.frames(game,5);
            check(game.getFrameCount()>before&&game.getPublishedScreen()==GameScreen.GS_MAIN_MENU,"session survives recreation");
            // Exit via original menu (UP wraps from New Game to Exit).
            tap(ins,replacement,50,game);
            ins.runOnMainSync(()->{
                View v=replacement.getWindow().getDecorView().findViewWithTag("key:53");
                check(v!=null,"exit key");v.performClick();
            });
            await(()->!game.isRunning()&&RuntimeBridge.screen==null&&RuntimeBridge.activity==null,"menu exit releases worker");
            Activity second=launch(ins);
            try{
                GameScreen next=(GameScreen)RuntimeBridge.screen;
                check(next!=game,"relaunch uses fresh worker");
                await(()->next.getPublishedScreen()==GameScreen.GS_MAIN_MENU,"second launch menu");
                SessionReplay.frames(next,5);
            }finally{ins.runOnMainSync(second::finish);}
            await(()->RuntimeBridge.screen==null&&RuntimeBridge.activity==null,"second exit releases worker");
        }finally{
            Activity a=RuntimeBridge.activity;
            if(a!=null)ins.runOnMainSync(a::finish);
        }
        System.out.println("PASS: real Activity recreation, original menu exit and fresh worker relaunch");
    }
}
