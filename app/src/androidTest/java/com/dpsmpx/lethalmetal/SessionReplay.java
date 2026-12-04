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

/** Shared short input and frame-observation helpers for local functional QA. */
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
}
