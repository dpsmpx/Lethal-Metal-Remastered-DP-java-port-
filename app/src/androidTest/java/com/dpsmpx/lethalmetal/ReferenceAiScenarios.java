package com.dpsmpx.lethalmetal;

import java.io.File;
import java.io.PrintWriter;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;
import java.util.HashSet;

final class ReferenceAiScenarios {
    private static void check(boolean ok,String name){if(!ok)throw new AssertionError(name);}
    private static List<Object> enemies(java.util.Vector objects){
        List<Object> result=new ArrayList<>();
        for(Object o:objects)if(o.getClass().getSimpleName().equals("CObjAIShooter")||o.getClass().getSimpleName().equals("CObjAISlasher"))result.add(o);
        return result;
    }
    private static void setInt(Object o,String field,int value)throws Exception{
        ReferenceObjectScenarios.field(o,field).setInt(o,value);
    }
    private static int constant(Object o,String name)throws Exception{
        Field f=ReferenceObjectScenarios.field(o,name);return ((Number)f.get(null)).intValue();
    }
    private static void pose(Object p,Object enemy,int tick)throws Exception{
        // Matching test fixtures: stationary distant/near player, standing/crouching/firing.
        int x=((Number)ReferenceObjectScenarios.get(enemy,"mRealX")).intValue();
        int y=((Number)ReferenceObjectScenarios.get(enemy,"mRealY")).intValue();
        int offset=tick<64?100:tick<192?40:-40;
        setInt(p,"mRealX",x-offset);setInt(p,"mRealY",y);
        String action=tick<64?"A_STOP_RIGHT":tick<128?"A_CROUCH_RIGHT":tick<192?"A_FIRE_RIGHT":"A_STOP_LEFT";
        p.getClass().getMethod("SetA",int.class).invoke(p,constant(p,action));
        p.getClass().getMethod("GetBB").invoke(p);
    }
    private static String snapshot(Object enemy,java.util.Vector bullets)throws Exception{
        String state=ReferenceObjectScenarios.state(enemy);
        if(enemy.getClass().getSimpleName().equals("CObjAIShooter"))
            state+=":"+ReferenceObjectScenarios.get(enemy,"mTimeReload")+":"+ReferenceObjectScenarios.get(enemy,"mLastPlayerDistance");
        else state+=":"+ReferenceObjectScenarios.get(enemy,"mArmsAnimFrame")+":"+ReferenceObjectScenarios.get(enemy,"mArmsUpdate");
        return state+":"+ReferenceObjectScenarios.roster(bullets);
    }
    static void run(File dir)throws Exception{
        settings.OptionsStore.getInstance().saveGameOptions(new settings.Options(0,0,(byte)1,true,(byte)0));
        reference.settings.OptionsStore.getInstance().saveGameOptions(new reference.settings.Options(0,0,(byte)1,true,(byte)0));
        engine.CLevel p=new engine.CLevel(96,65);
        reference.engine.CLevel r=new reference.engine.CLevel(96,65);
        try(PrintWriter out=new PrintWriter(new File(dir,"reference-ai.csv"),"UTF-8")){
            out.println("enemy,tick,clock,port,reference");
            for(int index=0;index<5;index++){
                p.ReadMap();r.ReadMap();
                List<Object> pe=enemies(p.mObjectManager.mObjects),re=enemies(r.mObjectManager.mObjects);
                check(pe.size()==5&&re.size()==5,"five original enemies");
                Object a=pe.get(index),b=re.get(index);
                check(a.getClass().getSimpleName().equals(b.getClass().getSimpleName()),"enemy order");
                HashSet<Object> states=new HashSet<>();
                for(int tick=0;tick<256;tick++){
                    pose(p.mPlayer,a,tick);pose(r.mPlayer,b,tick);
                    // 59 is coprime to 64: every remainder occurs once per 64 samples.
                    long time=1000000L+59L*tick;
                    LegacyAiClock.setForTest(time);
                    try{
                        a.getClass().getMethod("Update").invoke(a);
                        b.getClass().getMethod("Update").invoke(b);
                    }finally{LegacyAiClock.clearForTest();}
                    String ps=snapshot(a,p.mObjectManager.mBullets),rs=snapshot(b,r.mObjectManager.mBullets);
                    out.println(index+","+tick+","+time+","+ps+","+rs);out.flush();
                    check(ps.equals(rs),"AI divergence enemy "+index+" tick "+tick);
                    states.add(ReferenceObjectScenarios.get(a,"mCurrentAction"));
                }
                check(states.size()>1,"enemy action coverage "+index);
            }
            check(!out.checkError(),"AI report");
            System.out.println("PASS: 1280 paired enemy updates with synchronized original clock residues");
        }finally{LegacyAiClock.clearForTest();}
    }
}
