package com.dpsmpx.lethalmetal;

import android.app.Activity;
import android.app.Instrumentation;
import android.content.ComponentCallbacks2;
import android.os.Debug;
import android.os.SystemClock;
import android.view.View;
import com.nokia.mid.ui.SpriteRasterCache;
import java.io.File;
import java.io.PrintWriter;
import ui.GameScreen;

/** Bounded emulator stress, not a physical thermal or ten-minute endurance test. */
final class MemoryPressureScenarios {
    private static void check(boolean ok,String name){if(!ok)throw new AssertionError(name);}
    private static void record(PrintWriter out,String stage,GameScreen game){
        Runtime rt=Runtime.getRuntime();
        out.println(stage+","+game.getFrameCount()+","+SpriteRasterCache.bytes()+","+
            RuntimeBridge.resourceCacheBytes()+","+SpriteRasterCache.hits()+","+SpriteRasterCache.misses()+","+
            (rt.totalMemory()-rt.freeMemory())+","+Debug.getNativeHeapAllocatedSize());
        out.flush();
    }
    static void run(Instrumentation ins,Activity activity,GameScreen game)throws Exception{
        File dir=new File(ins.getTargetContext().getFilesDir(),"qa-session");
        check(dir.isDirectory()||dir.mkdirs(),"memory report directory");
        try(PrintWriter out=new PrintWriter(new File(dir,"memory-pressure.csv"),"UTF-8")){
            out.println("stage,frame,sprite_bytes,resource_bytes,sprite_hits,sprite_misses,java_used_bytes,native_allocated_bytes");
            check(game.getPublishedScreen()==GameScreen.GS_GAME,"memory probe starts in game");
            record(out,"start",game);
            // Pause through the actual UI to keep the player away from unrelated damage.
            ins.runOnMainSync(()->{
                View key=activity.getWindow().getDecorView().findViewWithTag("key:-7");
                check(key!=null,"pause key");key.performClick();
            });
            SessionReplay.frames(game,4);
            check(game.getPublishedScreen()==GameScreen.GS_PAUSE_MENU,"memory probe pause");
            for(int i=0;i<5;i++){
                // Explicit gate prevents concurrent cache repopulation during the assertion.
                RuntimeBridge.setActive(false);
                try{
                    SystemClock.sleep(150);
                    long parked=game.getFrameCount();
                    SystemClock.sleep(80);
                    check(game.getFrameCount()==parked,"memory probe worker parked");
                    record(out,"before_"+i,game);
                    final int cycle=i;
                    ins.runOnMainSync(()->{
                        if(cycle%2==0)activity.onTrimMemory(ComponentCallbacks2.TRIM_MEMORY_UI_HIDDEN);
                        else activity.onLowMemory();
                    });
                    check(SpriteRasterCache.bytes()==0,"derived cache evicted");
                    check(RuntimeBridge.resourceCacheBytes()<=ResourceBytes.MAX_BYTES,"immutable resource bound");
                    record(out,"evicted_"+i,game);
                }finally{RuntimeBridge.setActive(true);}
                long misses=SpriteRasterCache.misses();
                SessionReplay.frames(game,6);
                check(RuntimeBridge.screen==game&&game.isRunning(),"same worker after memory callback");
                check(game.getPublishedScreen()==GameScreen.GS_PAUSE_MENU,"pause state preserved");
                check(SpriteRasterCache.bytes()>0&&SpriteRasterCache.bytes()<=4*1024*1024,"cache rebuilt within budget");
                check(SpriteRasterCache.misses()>misses,"derived cache regenerated");
                record(out,"rebuilt_"+i,game);
            }
            ins.runOnMainSync(()->{
                View key=activity.getWindow().getDecorView().findViewWithTag("key:53");
                check(key!=null,"resume key");key.performClick();
            });
            SessionReplay.frames(game,4);
            check(game.getPublishedScreen()==GameScreen.GS_GAME,"memory probe resumes game");
            record(out,"end",game);
            check(!out.checkError(),"memory report write");
        }
        System.out.println("PASS: five memory callback cycles, cache regeneration and same-session resume");
    }
}
