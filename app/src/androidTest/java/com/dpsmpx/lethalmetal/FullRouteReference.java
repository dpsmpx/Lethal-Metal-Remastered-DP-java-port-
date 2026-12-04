package com.dpsmpx.lethalmetal;

import java.io.PrintWriter;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.List;
import javax.microedition.lcdui.Graphics;
import javax.microedition.lcdui.Image;

/** Diagnostic comparison on the complete original map, including enemies and bullets.
 * Both drivers start fresh and use the same key sequence and AI clock.
 * Differences are recorded rather than hidden or treated automatically as regressions:
 * the port has documented collision/projectile fixes absent from the pinned original.
 */
final class FullRouteReference {
    private static void check(boolean ok,String name){if(!ok)throw new AssertionError(name);}
    private static Method method(String name,Class<?> parameter)throws Exception{
        Method m=reference.ui.GameScreen.class.getDeclaredMethod(name,parameter);m.setAccessible(true);return m;
    }
    private static int field(Object owner,String name)throws Exception{
        return ((Number)ReferenceObjectScenarios.get(owner,name)).intValue();
    }
    static void header(PrintWriter out){
        out.println("case,tick,mask,variant,screen,x,y,hp,ammo,action,objects,bullets,view_x,view_y,shooter_hp,shooter_x,shooter_y,match");
    }
    private static String referenceState(reference.engine.CLevel level,reference.ui.GameScreen screen)throws Exception{
        reference.engine.CObjPlayer p=level.mPlayer;
        int hp=0,x=0,y=0;
        for(Object obj:level.mObjectManager.mObjects){
            if(obj instanceof reference.engine.CObjAIShooter&&field(obj,"mStartX")==238){
                reference.engine.CObjAIShooter shooter=(reference.engine.CObjAIShooter)obj;
                hp=Math.max(0,shooter.GetHP());x=shooter.GetMidX();y=shooter.GetMidY();
            }
        }
        return field(screen,"mCurrentScreen")+","+p.GetMidX()+","+p.GetMidY()+","+p.GetHP()+","+p.mAmmo+
            ","+field(p,"mCurrentAction")+","+level.mObjectManager.GetCount()+","+level.mObjectManager.mBullets.size()+
            ","+level.GetViewX()+","+level.GetViewY()+","+hp+","+x+","+y;
    }
    private static String portState(String row){
        String[] c=row.split(",",-1);
        check(c.length==17,"combat trace schema");
        return String.join(",",java.util.Arrays.copyOfRange(c,2,12))+","+c[14]+","+c[15]+","+c[16];
    }
    static int[] run(String label,List<Integer> keys,List<String> expected,PrintWriter out)throws Exception{
        check(!keys.isEmpty()&&keys.size()==expected.size(),"full reference input length");
        Field singleton=reference.ui.GameScreen.class.getDeclaredField("mInstance");singleton.setAccessible(true);
        Object previous=singleton.get(null);
        reference.engine.CFeedback feedback=reference.engine.CFeedback.getInstance();
        Field sound=ReferenceObjectScenarios.field(feedback,"mSoundState");
        boolean before=sound.getBoolean(feedback);
        int compared=0,mismatches=0;
        try{
            sound.setBoolean(feedback,false);
            reference.settings.OptionsStore.getInstance().saveGameOptions(new reference.settings.Options(0,0,(byte)1,true,(byte)0));
            Constructor<reference.ui.GameScreen> c=reference.ui.GameScreen.class.getDeclaredConstructor();c.setAccessible(true);
            reference.ui.GameScreen game=c.newInstance();
            singleton.set(null,game);
            Method set=method("SetScreen",byte.class),menu=method("ComputeMenuAction",int.class),paint=method("paint",Graphics.class);
            set.invoke(game,reference.ui.GameScreen.GS_LOADING);
            set.invoke(game,reference.ui.GameScreen.GS_MAIN_MENU);
            set.invoke(game,reference.ui.GameScreen.GS_GAME);
            reference.engine.CLevel level=(reference.engine.CLevel)ReferenceObjectScenarios.get(game,"mLevel");
            check(level!=null&&level.mPlayer!=null&&level.mObjectManager.GetCount()==27,"full original reference roster");
            check(level.mPlayer.GetHP()==3&&level.mPlayer.mAmmo==5,"full original reference inventory");
            Image image=Image.createImage(96,65);
            for(int i=0;i<keys.size();i++){
                int screen=field(game,"mCurrentScreen");
                if(screen!=reference.ui.GameScreen.GS_GAME&&screen!=reference.ui.GameScreen.GS_TEXT)break;
                int key=keys.get(i);
                LegacyAiClock.setForTest(1000000L+59L*i);
                try{
                    if(screen==reference.ui.GameScreen.GS_GAME)level.mPlayer.ComputeAction(key);
                    else menu.invoke(game,key);
                    paint.invoke(game,image.getGraphics());
                }finally{LegacyAiClock.clearForTest();}
                String p=portState(expected.get(i)),r=referenceState(level,game);
                boolean same=p.equals(r);
                compared++;if(!same)mismatches++;
                out.println(label+","+(i+1)+","+key+",port,"+p+","+same);
                out.println(label+","+(i+1)+","+key+",reference,"+r+","+same);out.flush();
            }
            check(compared>0,"full original reference ran");
            return new int[]{compared,mismatches};
        }finally{
            LegacyAiClock.clearForTest();
            singleton.set(null,previous);sound.setBoolean(feedback,before);
            javax.microedition.rms.RecordStore.deleteRecordStore(reference.settings.OptionsStore.class.getName()+"game");
        }
    }
}
