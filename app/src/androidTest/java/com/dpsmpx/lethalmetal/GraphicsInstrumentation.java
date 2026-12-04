package com.dpsmpx.lethalmetal;
import android.app.Instrumentation;
import android.app.Activity;
import android.os.Bundle;
import android.graphics.Bitmap;
import com.nokia.mid.ui.DirectGraphics;
import javax.microedition.lcdui.Graphics;
import javax.microedition.lcdui.Image;

/** Device-side test, using actual Android software Canvas. Run via adb am instrument. */
public final class GraphicsInstrumentation extends Instrumentation {
    private String mode;
    @Override public void onCreate(Bundle args){super.onCreate(args);mode=args==null?"full":args.getString("qa_mode","full");start();}
    @Override public void onStart(){
        Bundle result=new Bundle();
        try{
            RuntimeBridge.context=getTargetContext().getApplicationContext();
            if("restart-seed".equals(mode)||"restart-verify".equals(mode)){
                ProcessRestartScenarios.run(this,mode);
                result.putString("stream","PASS: "+mode+"\n");
                finish(Activity.RESULT_OK,result);return;
            }
            if(!"full".equals(mode))throw new AssertionError("unknown QA mode");
            Image img=Image.createImage(12,12);
            Graphics g=img.getGraphics();
            g.setColor(0x123456);g.fillRect(0,0,12,12);
            DirectGraphics d=new DirectGraphics(g);
            short[] src={(short)0xff00,0,(short)0xf0f0,(short)0xf00f};
            d.drawPixels(src,true,0,2,1,1,2,2,0,DirectGraphics.TYPE_USHORT_4444_ARGB);
            pixel(img.bitmap,1,1,0xffff0000);pixel(img.bitmap,2,1,0xff123456);
            pixel(img.bitmap,1,2,0xff00ff00);pixel(img.bitmap,2,2,0xff0000ff);
            d.drawPixelsScaled(src,true,0,2,4,4,2,2,DirectGraphics.FLIP_HORIZONTAL,DirectGraphics.TYPE_USHORT_4444_ARGB,2);
            pixel(img.bitmap,4,4,0xff123456);pixel(img.bitmap,7,5,0xffff0000);pixel(img.bitmap,4,7,0xff0000ff);
            d.drawPixels(src,true,0,2,-1,9,2,2,0,DirectGraphics.TYPE_USHORT_4444_ARGB);
            pixel(img.bitmap,0,9,0xff123456);pixel(img.bitmap,0,10,0xff0000ff);
            // Real game sprite, palette and font resource decoding; not an emulator golden comparison.
            Image frame=Image.createImage(96,65);Graphics fg=frame.getGraphics();
            engine.CXSprite cursor=new engine.CXSprite("CURS",true);
            if(cursor.CellsCount()<1)throw new AssertionError("cursor");
            cursor.Paint(fg,0,0,0,0,0,1);
            new engine.CFont("FONT").drawString(fg,0,10,engine.CFont.F_ALIGN_LEFT,"NEW GAME");
            int[] pixels=new int[96*65];frame.bitmap.getPixels(pixels,0,96,0,0,96,65);
            boolean nonempty=false;for(int p:pixels)if((p>>>24)!=0){nonempty=true;break;}
            if(!nonempty)throw new AssertionError("original assets did not draw");
            SpriteCacheScenarios.run();
            FramePublicationScenarios.run();
            InputDispatchScenarios.run();
            verifyResourceCache();
            AudioScenarios.run();
            engine.EngineScenarios.run();
            SaveRecoveryScenarios.run();
            ReferenceParityScenarios.run();
            ReferenceMenuScenarios.run();
            engine.ModernGameplayScenarios.run();
            GameplaySmoke.run(this);
            LifecycleScenarios.run(this);
            result.putString("stream","PASS: software Canvas, clipping, alpha, scaling, original sprite and font; engine scenarios; RMS checkpoint; real Activity boot, menus, original map and pause/resume\n");
            finish(Activity.RESULT_OK,result);
        }catch(Throwable e){result.putString("stream","FAIL: "+android.util.Log.getStackTraceString(e));finish(Activity.RESULT_CANCELED,result);}
    }
    private static void verifyResourceCache()throws Exception{
        engine.CDataFile index=engine.CDataFile.getInstance();
        int reads=RuntimeBridge.resourceLoads();
        for(int i=0;i<10;i++){
            try(java.io.InputStream stream=index.openEntry("PLAY")){
                int size=0;while(stream.read()!=-1)size++;
                if(size!=index.GetSize("PLAY"))throw new AssertionError("chunk size");
            }
            new engine.CXSprite("CURS",true);
        }
        if(RuntimeBridge.resourceLoads()!=reads)throw new AssertionError("archive reread");
        if(engine.CDataFile.BuildInt(0x78,0x56,0x34,0x12)!=0x12345678)throw new AssertionError("32-bit decode");
        if(RuntimeBridge.resourceCacheBytes()>ResourceBytes.MAX_BYTES)throw new AssertionError("resource budget");
        System.out.println("PASS: resource cache reuse and 32-bit decoding");
    }
    private static void pixel(Bitmap b,int x,int y,int expected){
        int actual=b.getPixel(x,y);if(actual!=expected)throw new AssertionError(x+","+y+" expected "+Integer.toHexString(expected)+" got "+Integer.toHexString(actual));
    }
}
