package com.dpsmpx.lethalmetal;

import android.app.Activity;
import android.app.Instrumentation;
import android.os.SystemClock;
import android.view.MotionEvent;
import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.InputStreamReader;
import java.io.PrintWriter;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import ui.GameScreen;

/** Replay the selected fixed-clock route through real Android touch buttons.
 * This intentionally retains the production wall clock and asynchronous worker.
 * Divergence from the synchronous route is diagnostic, not silently hidden.
 */
final class KeypadRouteReplay {
    private static void check(boolean ok,String message){if(!ok)throw new AssertionError(message);}
    private static int key(int mask){
        switch(mask){
            case 0:return 0;
            case 16:return 52;
            case 32:return 54;
            case 64:return 55;
            case 128:return 57;
            case 256:return 53;
            case 512:return 56;
            case 1024:return 48;
            case 4096:return 50;
            case 8192:return 49;
            case 16384:return 51;
            default:throw new AssertionError("unsupported route mask "+mask);
        }
    }
    private static final class Step {
        final int tick,mask,x,y,hp,ammo,screen;
        Step(String line){
            String[] c=line.split(",",-1);
            check(c.length>=12,"route columns");
            tick=Integer.parseInt(c[0]);mask=Integer.parseInt(c[1]);screen=Integer.parseInt(c[2]);
            x=Integer.parseInt(c[3]);y=Integer.parseInt(c[4]);hp=Integer.parseInt(c[5]);ammo=Integer.parseInt(c[6]);
        }
    }
    static void run(Instrumentation ins,Activity activity,GameScreen game,File dir)throws Exception{
        List<Step> steps=new ArrayList<>();
        try(BufferedReader in=new BufferedReader(new InputStreamReader(new FileInputStream(
                new File(dir,"continuation-route.csv")),StandardCharsets.UTF_8))){
            check("tick,key_mask,screen,x,y,hp,ammo,action,objects,bullets,view_x,view_y,first_shooter_defeated,first_lift_activated".equals(in.readLine()),
                "continuation route schema");
            for(String line;(line=in.readLine())!=null;){
                Step s=new Step(line);check(s.tick==steps.size()+1,"route tick sequence");key(s.mask);steps.add(s);
            }
        }
        check(!steps.isEmpty()&&steps.size()<=400,"bounded replay input");
        long spawn=game.getPublishedPosition();
        int maxX=(int)(spawn>>32),aliveMaxX=maxX,segments=0,executed=0,matched=0;
        int held=0;long down=0;
        boolean finish=false;
        try(PrintWriter out=new PrintWriter(new File(dir,"keypad-route.csv"),"UTF-8");
            PrintWriter summary=new PrintWriter(new File(dir,"keypad-summary.txt"),"UTF-8")){
            out.println("expected_tick,actual_frame_offset,mask,key,expected_screen,actual_screen,expected_x,actual_x,expected_y,actual_y,expected_hp,actual_hp,expected_ammo,actual_ammo,match");
            long firstFrame=game.getFrameCount();
            try{
                for(int i=0;i<steps.size();){
                    int screen=game.getPublishedScreen();
                    if(screen==GameScreen.GS_ENDLEVEL){finish=true;break;}
                    if(screen!=GameScreen.GS_GAME&&screen!=GameScreen.GS_TEXT)break;
                    int end=i+1,mask=steps.get(i).mask,next=key(mask);
                    while(end<steps.size()&&steps.get(end).mask==mask)end++;
                    if(held!=0){
                        SessionReplay.event(ins,activity,held,MotionEvent.ACTION_UP,down);held=0;
                    }
                    if(next!=0){
                        down=SystemClock.uptimeMillis();
                        SessionReplay.event(ins,activity,next,MotionEvent.ACTION_DOWN,down);held=next;
                    }
                    // No unconditional release gap between segments. Observe each real frame;
                    // scheduler and input-queue latency remain part of the production behavior.
                    long target=game.getFrameCount();
                    segments++;
                    for(int j=i;j<end;j++){
                        target++;
                        long deadline=SystemClock.elapsedRealtime()+5000;
                        while(game.getFrameCount()<target&&SystemClock.elapsedRealtime()<deadline){
                            check(game.isRunning(),"keypad replay worker stopped");SystemClock.sleep(5);
                        }
                        check(game.getFrameCount()>=target,"keypad replay frame timeout");
                        Step expected=steps.get(j);
                        long pos=game.getPublishedPosition();int stats=game.getPublishedStats();
                        int px=(int)(pos>>32),py=(int)pos,hp=stats>>16,ammo=stats&65535,actual=game.getPublishedScreen();
                        boolean same=px==expected.x&&py==expected.y&&hp==expected.hp&&ammo==expected.ammo&&actual==expected.screen;
                        if(same)matched++;
                        executed++;
                        maxX=Math.max(maxX,px);if(hp>0)aliveMaxX=Math.max(aliveMaxX,px);
                        out.println(expected.tick+","+(game.getFrameCount()-firstFrame)+","+mask+","+next+","+
                            expected.screen+","+actual+","+expected.x+","+px+","+expected.y+","+py+","+
                            expected.hp+","+hp+","+expected.ammo+","+ammo+","+same);
                        out.flush();
                        if(actual==GameScreen.GS_ENDLEVEL){finish=true;break;}
                        if(actual!=GameScreen.GS_GAME&&actual!=GameScreen.GS_TEXT)break;
                    }
                    i=end;
                }
            }finally{
                if(held!=0)SessionReplay.event(ins,activity,held,MotionEvent.ACTION_UP,down);
            }
            SessionReplay.frames(game,2);
            long last=game.getPublishedPosition();int hp=game.getPublishedStats()>>16;
            maxX=Math.max(maxX,(int)(last>>32));if(hp>0)aliveMaxX=Math.max(aliveMaxX,(int)(last>>32));
            finish|=game.getPublishedScreen()==GameScreen.GS_ENDLEVEL;
            summary.println("planned_ticks="+steps.size());
            summary.println("executed_ticks="+executed);
            summary.println("segments="+segments);
            summary.println("matching_samples="+matched);
            summary.println("max_x="+maxX);
            summary.println("alive_max_x="+aliveMaxX);
            summary.println("alive_crossing="+(aliveMaxX>207));
            summary.println("end_hp="+hp);
            summary.println("finish="+finish);
            summary.println("end_screen="+game.getPublishedScreen());
            SessionReplay.shot(ins,dir,"keypad-end.png");
            check(executed>0&&segments>0&&game.isRunning(),"keypad replay executed");
            check(!out.checkError()&&!summary.checkError(),"keypad reports");
        }
    }
}
