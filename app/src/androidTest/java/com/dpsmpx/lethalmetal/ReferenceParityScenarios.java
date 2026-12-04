package com.dpsmpx.lethalmetal;

import java.io.File;
import java.io.PrintWriter;
import java.lang.reflect.Field;
import java.util.Vector;
import javax.microedition.lcdui.Image;

/** Differential test against separately compiled pinned reference Java.
 * Isolated fixtures remove other objects to avoid time-dependent AI and triggers.
 * Both engines still run their actual animation, collision, camera and level tick.
 */
final class ReferenceParityScenarios {
    private static void check(boolean ok,String name){if(!ok)throw new AssertionError(name);}
    private static Object field(Object owner,String name)throws Exception{
        Class<?> type=owner.getClass();
        while(type!=null){
            try{Field f=type.getDeclaredField(name);f.setAccessible(true);return f.get(owner);}
            catch(NoSuchFieldException e){type=type.getSuperclass();}
        }
        throw new NoSuchFieldException(name);
    }
    private static String snapshot(Object player,int x,int y,int hp,int ammo,int vx,int vy)throws Exception{
        Object box=field(player,"mBB");
        return x+","+y+","+hp+","+ammo+","+field(player,"mCurrentAction")+","+field(player,"mAnimFrame")
            +","+field(player,"mRealX")+","+field(player,"mRealY")+","+field(box,"mLeft")+","+field(box,"mTop")
            +","+field(box,"mRight")+","+field(box,"mBottom")+","+vx+","+vy;
    }
    static void run()throws Exception{
        settings.OptionsStore store=settings.OptionsStore.getInstance();
        settings.Options saved=store.loadGameOptions();
        reference.settings.OptionsStore oldStore=reference.settings.OptionsStore.getInstance();
        File dir=new File(RuntimeBridge.context.getFilesDir(),"qa-session");
        check(dir.isDirectory()||dir.mkdirs(),"reference report directory");
        try(PrintWriter out=new PrintWriter(new File(dir,"reference-parity.csv"),"UTF-8");
            PrintWriter pixels=new PrintWriter(new File(dir,"reference-frames.csv"),"UTF-8")){
            store.saveGameOptions(new settings.Options(0,0,(byte)1,true,(byte)0));
            oldStore.saveGameOptions(new reference.settings.Options(0,0,(byte)1,true,(byte)0));
            engine.CLevel port=new engine.CLevel(96,65);
            reference.engine.CLevel original=new reference.engine.CLevel(96,65);
            port.ReadMap();original.ReadMap();
            check(port.mPlayer!=null&&original.mPlayer!=null,"reference and port loaded player");
            check(port.mObjectManager.GetCount()==original.mObjectManager.GetCount(),"map roster parity");
            for(int x=-1;x<=25;x++)for(int y=0;y<25;y++)
                check(port.mEnvManager.GetCollisionMap(x,y)==original.mEnvManager.GetCollisionMap(x,y),"collision map "+x+","+y);
            // Isolated fixture only: retain actual map geometry, remove AI/triggers and dynamic objects.
            port.mObjectManager.mObjects.removeAllElements();port.mObjectManager.mObjects.addElement(port.mPlayer);
            original.mObjectManager.mObjects.removeAllElements();original.mObjectManager.mObjects.addElement(original.mPlayer);
            Image portFrame=Image.createImage(96,65),refFrame=Image.createImage(96,65);
            int[][] script={{0,5},{32,10},{0,5},{16,8},{0,8},{16384,12},{0,18},{512,4},{4096,3},{256,8},{0,10}};
            int tick=0;
            ReferenceFrameScenarios frames=new ReferenceFrameScenarios(dir);
            pixels.println("tick,port_crc32,reference_crc32,mismatches");
            out.println("tick,key,variant,x,y,hp,ammo,action,animation,real_x,real_y,left,top,right,bottom,view_x,view_y");
            for(int[] segment:script)for(int n=0;n<segment[1];n++){
                port.mPlayer.ComputeAction(segment[0]);original.mPlayer.ComputeAction(segment[0]);
                port.Paint(portFrame.getGraphics());original.Paint(refFrame.getGraphics());
                String p=snapshot(port.mPlayer,port.mPlayer.GetMidX(),port.mPlayer.GetMidY(),port.mPlayer.GetHP(),port.mPlayer.mAmmo,port.GetViewX(),port.GetViewY());
                String r=snapshot(original.mPlayer,original.mPlayer.GetMidX(),original.mPlayer.GetMidY(),original.mPlayer.GetHP(),original.mPlayer.mAmmo,original.GetViewX(),original.GetViewY());
                out.println(tick+","+segment[0]+",port,"+p);
                out.println(tick+","+segment[0]+",reference,"+r);out.flush();
                check(p.equals(r),"reference divergence at tick "+tick+" port="+p+" reference="+r);
                check(port.mPlayer.GetHP()>0,"isolated player alive");
                frames.compare(pixels,tick,portFrame,refFrame);
                tick++;
            }
            check(!out.checkError(),"reference parity report write");
            System.out.println("PASS: original collision grid and "+tick+" differential player ticks");
            check(!pixels.checkError(),"frame report");
            ReferenceObjectScenarios.run(dir);
            ReferenceAiScenarios.run(dir);
        }finally{
            store.saveGameOptions(saved);
            javax.microedition.rms.RecordStore.deleteRecordStore(reference.settings.OptionsStore.class.getName()+"game");
        }
    }
}
