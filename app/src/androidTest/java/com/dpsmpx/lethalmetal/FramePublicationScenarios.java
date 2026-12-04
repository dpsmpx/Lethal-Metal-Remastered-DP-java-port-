package com.dpsmpx.lethalmetal;

import android.graphics.Bitmap;
import android.graphics.Paint;
import android.graphics.RectF;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import javax.microedition.lcdui.Canvas;
import javax.microedition.lcdui.Graphics;

/** Test only partial drawing and frame publication; no game navigation. */
final class FramePublicationScenarios {
    private static void check(boolean ok,String name){if(!ok)throw new AssertionError(name);}
    private static final class Probe extends Canvas {
        int step;
        final CountDownLatch painting=new CountDownLatch(1),resume=new CountDownLatch(1);
        @Override protected void paint(Graphics g){
            if(step++==0){g.setColor(0xff0000);g.fillRect(0,0,96,65);}
            else{
                g.setColor(0x00ff00);g.fillRect(0,0,1,1);
                painting.countDown();
                try{check(resume.await(5,TimeUnit.SECONDS),"release paused paint");}
                catch(InterruptedException e){throw new AssertionError(e);}
            }
        }
    }
    private static Bitmap draw(Probe p){
        Bitmap b=Bitmap.createBitmap(96,65,Bitmap.Config.ARGB_8888);
        p.render(new android.graphics.Canvas(b),new RectF(0,0,96,65),new Paint());
        return b;
    }
    static void run()throws Exception{
        Probe p=new Probe();p.serviceRepaints();
        AtomicReference<Throwable> error=new AtomicReference<>();
        Thread worker=new Thread(()->{try{p.serviceRepaints();}catch(Throwable t){error.set(t);}});
        worker.start();
        try{
            check(p.painting.await(3,TimeUnit.SECONDS),"second paint started");
            AtomicReference<Bitmap> observed=new AtomicReference<>();
            Thread reader=new Thread(()->observed.set(draw(p)));
            reader.start();reader.join(1000);
            check(!reader.isAlive(),"reader blocked by unfinished paint");
            Bitmap old=observed.get();
            check(old!=null&&old.getPixel(0,0)==0xffff0000,"last completed frame remains visible");
            old.recycle();check(p.getFrameCount()==1,"no premature frame publication");
        }finally{p.resume.countDown();worker.join(3000);}
        check(!worker.isAlive()&&error.get()==null&&p.getFrameCount()==2,"frame published");
        Bitmap next=draw(p);
        check(next.getPixel(0,0)==0xff00ff00&&next.getPixel(95,64)==0xffff0000,"partial paint preserved");
        next.recycle();
        check(p.getLastPaintNanos()>0,"paint timing");
        System.out.println("PASS: independent frame rendering, atomic publication and partial paint preservation");
    }
}
