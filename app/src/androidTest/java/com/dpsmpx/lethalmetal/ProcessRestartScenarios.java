package com.dpsmpx.lethalmetal;

import android.app.Activity;
import android.app.Instrumentation;
import android.content.Intent;
import android.os.Process;
import android.os.SystemClock;
import android.view.View;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.PrintWriter;
import java.util.Properties;
import settings.Options;
import settings.OptionsStore;
import ui.GameScreen;

/** CI-only explicit two-process test. Host force-stops the target between stages.
 * Seed uses the original checkpoint record format, not a played checkpoint.
 */
final class ProcessRestartScenarios {
    private static void check(boolean ok,String name){if(!ok)throw new AssertionError(name);}
    private static void await(java.util.concurrent.Callable<Boolean> condition,String name)throws Exception{
        long deadline=SystemClock.elapsedRealtime()+8000;
        while(!condition.call()&&SystemClock.elapsedRealtime()<deadline)SystemClock.sleep(15);
        check(condition.call(),name);
    }
    private static void tap(Instrumentation ins,Activity activity,int code){
        ins.runOnMainSync(()->{
            View key=activity.getWindow().getDecorView().findViewWithTag("key:"+code);
            check(key!=null,"restart menu key");key.performClick();
        });
    }
    private static int value(Properties p,String key){return Integer.parseInt(p.getProperty(key));}
    static void run(Instrumentation ins,String mode)throws Exception{
        File dir=new File(ins.getTargetContext().getFilesDir(),"qa-session");
        check(dir.isDirectory()||dir.mkdirs(),"restart QA directory");
        File marker=new File(dir,"restart-fixture.properties");
        OptionsStore store=OptionsStore.getInstance();
        if("restart-seed".equals(mode)){
            Options old=store.loadGameOptions();
            Properties p=new Properties();
            p.setProperty("pid",String.valueOf(Process.myPid()));
            p.setProperty("x",String.valueOf(old.getX()));
            p.setProperty("y",String.valueOf(old.getY()));
            p.setProperty("level",String.valueOf(old.getLevelNo()));
            p.setProperty("fresh",String.valueOf(old.getNewLevel()));
            p.setProperty("sound",String.valueOf(old.getSound()));
            try(FileOutputStream file=new FileOutputStream(marker)){p.store(file,"CI fixture backup");file.getFD().sync();}
            store.saveGameOptions(new Options(298,129,(byte)1,false,(byte)1));
            Options actual=store.loadGameOptions();
            check(actual.getX()==298&&actual.getY()==129&&!actual.isNewLevel()&&actual.getSound()==1,"checkpoint seed");
            return;
        }
        check(marker.isFile(),"missing seed stage");
        Properties p=new Properties();
        try(FileInputStream file=new FileInputStream(marker)){p.load(file);}
        Activity activity=null;
        try(PrintWriter out=new PrintWriter(new File(dir,"process-restart.txt"),"UTF-8")){
            int seedPid=value(p,"pid");
            check(Process.myPid()!=seedPid,"must restart in another process");
            out.println("seed_pid="+seedPid);out.println("verify_pid="+Process.myPid());out.flush();
            Options actual=store.loadGameOptions();
            check(actual.getX()==298&&actual.getY()==129&&actual.getLevelNo()==1&&!actual.isNewLevel()&&actual.getSound()==1,
                  "checkpoint and sound survive process restart");
            out.println("persisted_checkpoint=true");out.flush();
            Intent intent=new Intent(Intent.ACTION_MAIN).setClassName(ins.getTargetContext(),"com.dpsmpx.lethalmetal.MainActivity");
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            activity=ins.startActivitySync(intent);
            GameScreen game=(GameScreen)RuntimeBridge.screen;
            await(()->game.getPublishedScreen()==GameScreen.GS_MAIN_MENU,"restart menu");
            check(engine.CFeedback.getInstance().getSoundState(),"sound restored to live engine");
            tap(ins,activity,56);
            SessionReplay.frames(game,3);
            tap(ins,activity,56);
            SessionReplay.frames(game,3);
            tap(ins,activity,53);
            await(()->game.getPublishedScreen()==GameScreen.GS_GAME&&game.getPublishedPosition()!=Long.MIN_VALUE,"Continue loads original map");
            long position=game.getPublishedPosition();
            int x=(int)(position>>32),y=(int)position;
            out.println("continue_x="+x);out.println("continue_y="+y);out.flush();
            // The original record stores a sprite anchor, published position is its
            // bounding-box center and physics may have advanced a few ticks.
            check(Math.abs(x-298)<=32&&Math.abs(y-129)<=32,"Continue spawns at checkpoint, not initial spawn");
            out.println("continue_checkpoint=true");out.println("sound_restored=true");out.println("result=pass");
            check(!out.checkError(),"restart report");
        }finally{
            try{
                if(activity!=null){Activity finished=activity;ins.runOnMainSync(finished::finish);
                    await(()->RuntimeBridge.activity==null,"restart fixture activity teardown");}
            }finally{
                store.saveGameOptions(new Options(value(p,"x"),value(p,"y"),(byte)value(p,"level"),
                    value(p,"fresh")!=0,(byte)value(p,"sound")));
                check(marker.delete(),"remove fixture backup");
            }
        }
    }
}
