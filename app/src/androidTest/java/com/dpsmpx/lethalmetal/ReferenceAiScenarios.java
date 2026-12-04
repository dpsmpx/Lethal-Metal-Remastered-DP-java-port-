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
    private static int number(Object o,String field)throws Exception{
        return ((Number)ReferenceObjectScenarios.get(o,field)).intValue();
    }
    private static int midpoint(Object o,String method)throws Exception{
        return ((Number)o.getClass().getMethod(method).invoke(o)).intValue();
    }
    private static void action(Object o,String name)throws Exception{
        o.getClass().getMethod("SetA",int.class).invoke(o,constant(o,name));
    }
    private static boolean shooter(Object enemy){
        return enemy.getClass().getSimpleName().equals("CObjAIShooter");
    }
    private static void pose(Object p,Object enemy,int tick)throws Exception{
        // RealX/Y are sprite anchors, not centers; standing, crouching and mirrored
        // sprites have different anchors. Align the actual collision-box midpoints.
        int offset=tick<64?100:tick<192?24:-24;
        String stance=tick<64?"A_STOP_RIGHT":tick<128?"A_CROUCH_RIGHT":tick<192?"A_FIRE_RIGHT":"A_STOP_LEFT";
        action(p,stance);
        enemy.getClass().getMethod("GetBB").invoke(enemy);
        int targetX=midpoint(enemy,"GetMidX")-offset;
        int targetY=midpoint(enemy,"GetMidY");
        setInt(p,"mRealX",number(p,"mRealX")+targetX-midpoint(p,"GetMidX"));
        setInt(p,"mRealY",number(p,"mRealY")+targetY-midpoint(p,"GetMidY"));
        p.getClass().getMethod("GetBB").invoke(p);
        check(midpoint(p,"GetMidX")==targetX&&midpoint(p,"GetMidY")==targetY,"AI fixture center alignment");
    }
    private static String patrolBoundary(Object enemy,int tick)throws Exception{
        if(shooter(enemy)|| (tick!=192&&tick!=224))return null;
        // Test both original patrol reversals independently of map patrol length.
        boolean left=tick==192;
        action(enemy,left?"A_MOVE_LEFT":"A_MOVE_RIGHT");
        int boundary=number(enemy,left?"mMinExtentX":"mMaxExtentX");
        setInt(enemy,"mRealX",boundary+(left?-16:16));
        enemy.getClass().getMethod("GetBB").invoke(enemy);
        return left?"A_MOVE_RIGHT":"A_MOVE_LEFT";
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
        try(PrintWriter out=new PrintWriter(new File(dir,"reference-ai.csv"),"UTF-8")){
            out.println("enemy,tick,clock,port,reference");
            for(int index=0;index<5;index++){
                // Fresh engines also isolate reference bullets (legacy Clean retains them).
                engine.CLevel p=new engine.CLevel(96,65);
                reference.engine.CLevel r=new reference.engine.CLevel(96,65);
                p.ReadMap();r.ReadMap();
                List<Object> pe=enemies(p.mObjectManager.mObjects),re=enemies(r.mObjectManager.mObjects);
                check(pe.size()==5&&re.size()==5,"five original enemies");
                Object a=pe.get(index),b=re.get(index);
                check(a.getClass().getSimpleName().equals(b.getClass().getSimpleName()),"enemy order");
                HashSet<Object> states=new HashSet<>();
                HashSet<Object> arms=new HashSet<>();
                int reversals=0;
                for(int tick=0;tick<256;tick++){
                    String turn=patrolBoundary(a,tick);
                    String refTurn=patrolBoundary(b,tick);
                    check(java.util.Objects.equals(turn,refTurn),"paired patrol fixture");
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
                    if(!shooter(a)){
                        arms.add(ReferenceObjectScenarios.get(a,"mArmsAnimFrame"));
                        if(turn!=null){
                            check(number(a,"mCurrentAction")==constant(a,turn),"slasher patrol reversal "+index+" tick "+tick);
                            reversals++;
                        }
                    }
                }
                if(shooter(a)){
                    check(states.size()>1,"shooter action coverage "+index+" states="+states);
                }else{
                    check(arms.size()==4&&reversals==2,"slasher animation and boundary coverage "+index);
                }
            }
            check(!out.checkError(),"AI report");
            System.out.println("PASS: 1280 paired enemy updates with synchronized original clock residues and slasher patrol boundaries");
        }finally{LegacyAiClock.clearForTest();}
    }
}
