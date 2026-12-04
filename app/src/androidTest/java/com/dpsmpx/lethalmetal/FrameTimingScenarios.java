package com.dpsmpx.lethalmetal;

import android.os.SystemClock;
import java.io.File;
import java.io.PrintWriter;
import java.util.Arrays;
import ui.GameScreen;

/** Measure a brief stationary gameplay interval, no route or injected input. */
final class FrameTimingScenarios {
    static void run(GameScreen game)throws Exception{
        File dir=new File(RuntimeBridge.context.getFilesDir(),"qa-session");
        if(!dir.isDirectory()&&!dir.mkdirs())throw new AssertionError("frame report directory");
        long[] work=new long[60];long first=game.getFrameCount(),previous=first;
        long start=SystemClock.elapsedRealtimeNanos();
        int n=0,missed=0;
        while(n<work.length&&SystemClock.elapsedRealtimeNanos()-start<6_000_000_000L){
            long frame=game.getFrameCount();
            if(frame!=previous){
                missed+=(int)Math.max(0,frame-previous-1);
                work[n++]=game.getLastPaintNanos();previous=frame;
            }else SystemClock.sleep(2);
            if(!game.isRunning())throw new AssertionError("worker stopped");
        }
        long elapsed=SystemClock.elapsedRealtimeNanos()-start;
        if(n!=work.length)throw new AssertionError("insufficient frame samples");
        Arrays.sort(work);
        try(PrintWriter out=new PrintWriter(new File(dir,"frame-timing.csv"),"UTF-8")){
            out.println("metric,value,unit");
            out.println("observed_frames,"+n+",frames");
            out.println("observer_missed_frames,"+missed+",frames");
            out.println("tick_rate,"+((previous-first)*1e9/elapsed)+",Hz");
            out.println("paint_p50,"+work[29]/1e6+",ms");
            out.println("paint_p95,"+work[56]/1e6+",ms");
            out.println("paint_max,"+work[59]/1e6+",ms");
            int late=0;for(long t:work)if(t>TickPacer.PERIOD_NS)late++;
            out.println("paint_over_budget,"+late+",frames");
            if(out.checkError())throw new AssertionError("frame report write");
        }
    }
}
