package com.dpsmpx.lethalmetal;

import android.app.Activity;
import android.app.Instrumentation;
import android.graphics.Bitmap;
import android.os.SystemClock;
import android.view.MotionEvent;
import android.view.View;
import java.io.File;
import java.io.FileOutputStream;
import java.io.PrintWriter;
import ui.GameScreen;

/** Input-only bounded gameplay trace. Never changes the player or game model. */
final class SessionReplay {
    private static void check(boolean ok,String name){if(!ok)throw new AssertionError(name);}
    static void frames(GameScreen g,int count){
        long goal=g.getFrameCount()+count,limit=SystemClock.elapsedRealtime()+10000;
        while(g.getFrameCount()<goal&&SystemClock.elapsedRealtime()<limit){
            check(g.isRunning(),"replay worker stopped");SystemClock.sleep(20);
        }
        check(g.getFrameCount()>=goal,"replay frame timeout");
    }
    static void event(Instrumentation ins,Activity activity,int key,int action,long downTime){
        ins.runOnMainSync(()->{
            View v=activity.getWindow().getDecorView().findViewWithTag("key:"+key);
            check(v!=null,"missing replay key "+key);
            MotionEvent e=MotionEvent.obtain(downTime,SystemClock.uptimeMillis(),action,v.getWidth()/2f,v.getHeight()/2f,0);
            try{check(v.dispatchTouchEvent(e),"replay event "+key);}finally{e.recycle();}
        });
    }
    static void shot(Instrumentation ins,File directory,String name)throws Exception{
        Bitmap image=ins.getUiAutomation().takeScreenshot();
        check(image!=null,"screenshot "+name);
        try(FileOutputStream stream=new FileOutputStream(new File(directory,name))){
            check(image.compress(Bitmap.CompressFormat.PNG,100,stream),"encode screenshot");
        }finally{image.recycle();}
    }
    static void record(PrintWriter out,GameScreen g,String stage,int key){
        long pos=g.getPublishedPosition();
        int stats=g.getPublishedStats();
        out.println(SystemClock.elapsedRealtime()+","+stage+","+key+","+g.getFrameCount()+","+g.getPublishedScreen()+","+(int)(pos>>32)+","+(int)pos+","+(stats>>16)+","+(stats&65535)+","+g.getPublishedAction());
        out.flush();
    }
    static void run(Instrumentation ins,Activity activity,GameScreen game)throws Exception{
        File dir=new File(ins.getTargetContext().getFilesDir(),"qa-session");
        check(dir.isDirectory()||dir.mkdirs(),"QA directory");
        try(PrintWriter out=new PrintWriter(new File(dir,"replay.csv"),"UTF-8")){
            out.println("elapsed_ms,stage,key,frame,screen,x,y,hp,ammo,action");
            frames(game,9);
            check(game.getPublishedScreen()==GameScreen.GS_GAME,"replay start");
            long first=game.getPublishedPosition();
            check(first!=Long.MIN_VALUE,"player position available");
            record(out,game,"start",0);shot(ins,dir,"start.png");
            boolean moved=false;
            int[] keys={54,52,54,51,53,56,50,49,57,55,48,54,53,51};
            int[] holds={16,8,16,14,12,8,8,14,10,10,6,16,12,14};
            for(int i=0;i<keys.length;i++){
                if(game.getPublishedScreen()==GameScreen.GS_TEXT)frames(game,55);
                if(game.getPublishedScreen()!=GameScreen.GS_GAME){
                    record(out,game,"transition",0);break;
                }
                long down=SystemClock.uptimeMillis();
                event(ins,activity,keys[i],MotionEvent.ACTION_DOWN,down);
                try{
                    for(int j=0;j<holds[i];j+=4){
                        frames(game,Math.min(4,holds[i]-j));
                        record(out,game,"hold",keys[i]);
                        moved|=game.getPublishedPosition()!=first&&game.getPublishedPosition()!=Long.MIN_VALUE;
                        if(game.getPublishedScreen()!=GameScreen.GS_GAME)break;
                    }
                }finally{event(ins,activity,keys[i],MotionEvent.ACTION_UP,down);}
                frames(game,3);record(out,game,"release",keys[i]);
                if(i==2)shot(ins,dir,"movement.png");
            }
            check(moved,"input-only replay must change actual player coordinates");
            check(game.isRunning(),"replay worker alive");
            shot(ins,dir,"end.png");record(out,game,"end",0);
            // Recover only through the original UI if the route ended at death or text.
            if(game.getPublishedScreen()==GameScreen.GS_TEXT)frames(game,55);
            if(game.getPublishedScreen()==GameScreen.GS_ENDGAME_DEATH||game.getPublishedScreen()==GameScreen.GS_ENDLEVEL){
                frames(game,8);
                long down=SystemClock.uptimeMillis();
                event(ins,activity,53,MotionEvent.ACTION_DOWN,down);
                event(ins,activity,53,MotionEvent.ACTION_UP,down);
                frames(game,9);
            }
            System.out.println("PASS: input-only replay changed player coordinates; CSV and screenshots captured");
        }
    }
}
