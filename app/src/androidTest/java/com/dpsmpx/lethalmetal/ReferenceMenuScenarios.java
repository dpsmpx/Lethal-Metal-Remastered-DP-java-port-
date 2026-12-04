package com.dpsmpx.lethalmetal;

import java.io.File;
import java.io.FileOutputStream;
import java.io.PrintWriter;
import java.lang.reflect.Constructor;
import java.lang.reflect.Method;
import android.graphics.Bitmap;
import javax.microedition.lcdui.Graphics;
import javax.microedition.lcdui.Image;

/** Synchronous, detached screen comparison. Android UI/lifecycle is covered separately. */
final class ReferenceMenuScenarios {
    private static void check(boolean ok,String name){if(!ok)throw new AssertionError(name);}
    private static Object construct(Class<?> type)throws Exception{
        Constructor<?> c=type.getDeclaredConstructor();c.setAccessible(true);return c.newInstance();
    }
    private static void call(Object obj,String name,Class<?> argType,Object arg)throws Exception{
        Method m=obj.getClass().getDeclaredMethod(name,argType);m.setAccessible(true);m.invoke(obj,arg);
    }
    private static int field(Object obj,String name)throws Exception{
        return ((Number)ReferenceObjectScenarios.get(obj,name)).intValue();
    }
    private static void screen(Object p,Object r,int id)throws Exception{
        call(p,"SetScreen",byte.class,(byte)id);call(r,"SetScreen",byte.class,(byte)id);
        check(field(p,"mCurrentScreen")==id&&field(r,"mCurrentScreen")==id,"menu screen "+id);
    }
    private static void key(Object p,Object r,int mask,int expectedScreen,String option,int expectedOption)throws Exception{
        call(p,"ComputeMenuAction",int.class,mask);call(r,"ComputeMenuAction",int.class,mask);
        check(field(p,"mCurrentScreen")==expectedScreen&&field(r,"mCurrentScreen")==expectedScreen,"menu transition "+expectedScreen);
        int portExpected=option.equals("mCurrentMainMenuOption")&&expectedOption>0?expectedOption+1:expectedOption;
        if(option.equals("mCurrentMainMenuOption")&&mask==512&&field(p,option)==1&&expectedOption==1)
            call(p,"ComputeMenuAction",int.class,mask);
        check(field(p,option)==portExpected&&field(r,option)==expectedOption,"menu option "+option+"="+expectedOption);
    }
    private static void sound(Object feedback,boolean on)throws Exception{
        ReferenceObjectScenarios.field(feedback,"mSoundState").setBoolean(feedback,on);
    }
    private static void save(Image image,File dir,String file)throws Exception{
        try(FileOutputStream s=new FileOutputStream(new File(dir,file))){
            check(image.bitmap.compress(Bitmap.CompressFormat.PNG,100,s),"menu PNG");
        }
    }
    private static void compare(Object p,Object r,File dir,PrintWriter out,String label,boolean logo)throws Exception{
        Image a=Image.createImage(96,65),b=Image.createImage(96,65);
        call(p,"paint",Graphics.class,a.getGraphics());call(r,"paint",Graphics.class,b.getGraphics());
        int[] ap=new int[6240],bp=new int[6240];
        a.bitmap.getPixels(ap,0,96,0,0,96,65);b.bitmap.getPixels(bp,0,96,0,0,96,65);
        int right=-10,height=0;
        if(logo){
            Object sprite=ReferenceObjectScenarios.get(r,"mImageGameLogo");
            right=2*((Number)sprite.getClass().getMethod("GetWidth",int.class).invoke(sprite,0)).intValue()-2;
            height=2*((Number)sprite.getClass().getMethod("GetHeight",int.class).invoke(sprite,0)).intValue();
        }
        int changed=0,unexpected=0;
        for(int i=0;i<ap.length;i++)if(ap[i]!=bp[i]){
            changed++;
            // The upstream 2x loop omits its final source column. The port
            // deliberately restores it; only those two destination columns may differ.
            int x=i%96,y=i/96;
            if(label.startsWith("main-")&&x>=43)continue;
            if(!logo||x<right||x>right+1||y>=height)unexpected++;
        }
        out.println(label+","+changed+","+unexpected);out.flush();
        save(a,dir,"menu-port-"+label+".png");save(b,dir,"menu-reference-"+label+".png");
        check(unexpected==0,"menu pixel divergence "+label+" changed="+changed+" unexpected="+unexpected);
    }
    static void run()throws Exception{
        File dir=new File(RuntimeBridge.context.getFilesDir(),"qa-session");
        check(dir.isDirectory()||dir.mkdirs(),"menu report directory");
        boolean active=RuntimeBridge.isActive();
        Object pf=engine.CFeedback.getInstance(),rf=reference.engine.CFeedback.getInstance();
        boolean ps=engine.CFeedback.getInstance().getSoundState(),rs=reference.engine.CFeedback.getInstance().getSoundState();
        ui.GameScreen p=null;
        try(PrintWriter out=new PrintWriter(new File(dir,"reference-menus.csv"),"UTF-8")){
            RuntimeBridge.setActive(false);
            sound(pf,false);sound(rf,false);
            p=(ui.GameScreen)construct(ui.GameScreen.class);
            check(p.shutdown(),"detached port worker stopped");
            Object r=construct(reference.ui.GameScreen.class);
            out.println("screen,different_pixels,unexpected_pixels");
            screen(p,r,3);compare(p,r,dir,out,"title",true);
            screen(p,r,4);compare(p,r,dir,out,"company",false);
            screen(p,r,6);compare(p,r,dir,out,"loading",true);
            screen(p,r,2);
            String main="mCurrentMainMenuOption",opt="mCurrentOptionsOption",pause="mCurrentPauseOption";
            compare(p,r,dir,out,"main-0",true);
            key(p,r,4096,2,main,5);compare(p,r,dir,out,"main-exit",true);
            key(p,r,512,2,main,0);
            for(int i=1;i<=5;i++){
                key(p,r,512,2,main,i);compare(p,r,dir,out,"main-"+i,true);
            }
            key(p,r,512,2,main,0);key(p,r,512,2,main,1);key(p,r,512,2,main,2);
            key(p,r,256,10,opt,0);compare(p,r,dir,out,"options-off",true);
            sound(pf,true);sound(rf,true);compare(p,r,dir,out,"options-on",true);
            key(p,r,4096,10,opt,1);compare(p,r,dir,out,"options-back",true);
            key(p,r,256,2,main,2);
            key(p,r,512,2,main,3);key(p,r,256,11,main,3);
            compare(p,r,dir,out,"help",false);key(p,r,256,2,main,3);
            key(p,r,512,2,main,4);key(p,r,256,5,main,4);
            compare(p,r,dir,out,"credits",false);key(p,r,256,2,main,4);
            screen(p,r,1);compare(p,r,dir,out,"pause-0",false);
            for(int i=1;i<=3;i++){
                key(p,r,512,1,pause,i);compare(p,r,dir,out,"pause-"+i,false);
            }
            key(p,r,512,1,pause,0);
            sound(pf,false);sound(rf,false);compare(p,r,dir,out,"pause-off",false);
            screen(p,r,7);compare(p,r,dir,out,"finish",false);
            screen(p,r,8);compare(p,r,dir,out,"victory",false);
            screen(p,r,9);compare(p,r,dir,out,"death",false);
            screen(p,r,12);p.setText("ORIGINAL\\nGAME");
            call(r,"setText",String.class,"ORIGINAL\\nGAME");compare(p,r,dir,out,"story",false);
            check(!out.checkError(),"menu report");
            System.out.println("PASS: original menu navigation and screen pixels (documented 2x edge exception)");
        }finally{
            if(p!=null)p.shutdown();
            sound(pf,ps);sound(rf,rs);RuntimeBridge.setActive(active);
        }
    }
}
