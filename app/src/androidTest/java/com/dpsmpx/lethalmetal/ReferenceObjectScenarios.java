package com.dpsmpx.lethalmetal;

import java.io.File;
import java.io.PrintWriter;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Compare actual original object constructors, lifts, pickups, combat and checkpoint behavior.
 * Collision fixtures only; do not claim parity of wall-clock-dependent enemy decisions.
 */
final class ReferenceObjectScenarios {
    private static void check(boolean ok,String name){if(!ok)throw new AssertionError(name);}
    private static Field field(Object owner,String name)throws Exception{
        for(Class<?> type=owner.getClass();type!=null;type=type.getSuperclass()){
            try{Field f=type.getDeclaredField(name);f.setAccessible(true);return f;}
            catch(NoSuchFieldException ignored){}
        }
        throw new NoSuchFieldException(name);
    }
    private static Object get(Object owner,String name)throws Exception{return field(owner,name).get(owner);}
    private static String state(Object o)throws Exception{
        Object box=get(o,"mBB");
        return o.getClass().getSimpleName()+":"+get(o,"mRealX")+":"+get(o,"mRealY")+":"+get(o,"mHP")+":"+get(o,"mCurrentAction")+":"+get(o,"mAnimFrame")+":"+get(o,"mTerminated")+":"+get(box,"mLeft")+":"+get(box,"mTop")+":"+get(box,"mRight")+":"+get(box,"mBottom");
    }
    private static void equal(PrintWriter out,String label,String p,String r){
        out.println(label+","+p+","+r);out.flush();
        check(p.equals(r),label+" port="+p+" reference="+r);
    }
    private static String roster(java.util.Vector objects)throws Exception{
        List<String> rows=new ArrayList<>();
        for(Object o:objects)rows.add(state(o));
        Collections.sort(rows);return String.join("|",rows);
    }
    private static Object find(java.util.Vector objects,String type,String key,int id)throws Exception{
        for(Object o:objects)if(o.getClass().getSimpleName().equals(type)&&(key==null||((Number)get(o,key)).intValue()==id))return o;
        throw new AssertionError("Missing "+type+" "+id);
    }
    private static void overlap(Object target,Object source)throws Exception{
        Object dst=get(target,"mBB"),src=get(source,"mBB");
        for(String key:new String[]{"mLeft","mTop","mRight","mBottom"})field(dst,key).setInt(dst,field(src,key).getInt(src));
    }
    private static void collide(Object target,Object other)throws Exception{
        Class<?> base=other.getClass();
        while(!base.getSimpleName().equals("CObjBase"))base=base.getSuperclass();
        target.getClass().getMethod("ManageObjCollision",base).invoke(target,other);
    }
    private static String player(Object p)throws Exception{return state(p)+":"+get(p,"mAmmo");}
    static void run(File dir)throws Exception{
        settings.OptionsStore store=settings.OptionsStore.getInstance();
        reference.settings.OptionsStore oldStore=reference.settings.OptionsStore.getInstance();
        store.saveGameOptions(new settings.Options(0,0,(byte)1,true,(byte)0));
        oldStore.saveGameOptions(new reference.settings.Options(0,0,(byte)1,true,(byte)0));
        engine.CLevel p=new engine.CLevel(96,65);
        reference.engine.CLevel r=new reference.engine.CLevel(96,65);
        p.ReadMap();r.ReadMap();
        try(PrintWriter out=new PrintWriter(new File(dir,"reference-objects.csv"),"UTF-8")){
            out.println("scenario,port,reference");
            equal(out,"initial_roster",roster(p.mObjectManager.mObjects),roster(r.mObjectManager.mObjects));
            check(p.mObjectManager.GetCount()==27,"27 original objects");
            for(int id=2;id<=5;id++){
                engine.CObjTouchElevator pl=p.mObjectManager.GetElevator(id);
                reference.engine.CObjTouchElevator rl=r.mObjectManager.GetElevator(id);
                engine.CObjButton pb=(engine.CObjButton)find(p.mObjectManager.mObjects,"CObjButton","mElevatorId",id);
                reference.engine.CObjButton rb=(reference.engine.CObjButton)find(r.mObjectManager.mObjects,"CObjButton","mElevatorId",id);
                pb.Activate();rb.Activate();
                equal(out,"lift_"+id+"_activation",state(pb)+":"+state(pl),state(rb)+":"+state(rl));
                boolean moved=false;
                int x=pl.GetMidX(),y=pl.GetMidY();
                for(int tick=0;tick<240;tick++){
                    pl.Update();rl.Update();pb.Update();rb.Update();
                    equal(out,"lift_"+id+"_tick_"+tick,state(pl)+":"+state(pb),state(rl)+":"+state(rb));
                    moved|=pl.GetMidX()!=x||pl.GetMidY()!=y;
                }
                check(moved,"lift "+id+" moved");
                pb.Activate();rb.Activate();
                for(int tick=0;tick<240;tick++){
                    pl.Update();rl.Update();pb.Update();rb.Update();
                    equal(out,"lift_"+id+"_return_"+tick,state(pl)+":"+state(pb),state(rl)+":"+state(rb));
                }
            }
            // Fresh fixture for collision interactions, no time-dependent decisions.
            p.ReadMap();r.ReadMap();
            engine.CObjPlayer pp=p.mPlayer;
            reference.engine.CObjPlayer rp=r.mPlayer;
            // Derive pickup type from the original constants rather than hard-coding IDs.
            Field healthField=engine.CObjPowerUp.class.getDeclaredField("POWER_HEALTH"),ammoField=engine.CObjPowerUp.class.getDeclaredField("POWER_AMMO");
            healthField.setAccessible(true);ammoField.setAccessible(true);
            int health=((Number)healthField.get(null)).intValue(),ammo=((Number)ammoField.get(null)).intValue();
            for(int type:new int[]{health,ammo}){
                Object po=find(p.mObjectManager.mObjects,"CObjPowerUp","mType",type);
                Object ro=find(r.mObjectManager.mObjects,"CObjPowerUp","mType",type);
                overlap(pp,po);overlap(rp,ro);
                collide(pp,po);collide(rp,ro);
                equal(out,"full_pickup_"+type,player(pp)+":"+state(po),player(rp)+":"+state(ro));
                if(type==health){pp.SetHP(2);rp.SetHP(2);}else{pp.mAmmo=1;rp.mAmmo=1;}
                collide(pp,po);collide(rp,ro);
                equal(out,"consume_pickup_"+type,player(pp)+":"+state(po),player(rp)+":"+state(ro));
            }
            Object pt=find(p.mObjectManager.mObjects,"CObjTrap",null,0),rt=find(r.mObjectManager.mObjects,"CObjTrap",null,0);
            overlap(pp,pt);overlap(rp,rt);collide(pp,pt);collide(rp,rt);
            equal(out,"mine_hit",player(pp)+":"+state(pt),player(rp)+":"+state(rt));
            p.ReadMap();r.ReadMap();pp=p.mPlayer;rp=r.mPlayer;
            for(String type:new String[]{"CObjAIShooter","CObjAISlasher"}){
                engine.CObjBase pe=(engine.CObjBase)find(p.mObjectManager.mObjects,type,null,0);
                reference.engine.CObjBase re=(reference.engine.CObjBase)find(r.mObjectManager.mObjects,type,null,0);
                engine.CObjBullet ps=new engine.CObjBullet(pp,p.mSpriteManager.AddSprite("BULL"),30,340,0,1,100);
                reference.engine.CObjBullet rs=new reference.engine.CObjBullet(rp,r.mSpriteManager.AddSprite("BULL"),30,340,0,1,100);
                overlap(ps,pe);overlap(rs,re);collide(pe,ps);collide(re,rs);
                equal(out,type+"_bullet_hit",state(pe)+":"+state(ps),state(re)+":"+state(rs));
            }
            p.ReadMap();r.ReadMap();pp=p.mPlayer;rp=r.mPlayer;
            engine.CObjBase pe=(engine.CObjBase)find(p.mObjectManager.mObjects,"CObjAIShooter",null,0);
            reference.engine.CObjBase re=(reference.engine.CObjBase)find(r.mObjectManager.mObjects,"CObjAIShooter",null,0);
            engine.CObjBullet ps=new engine.CObjBullet(pe,p.mSpriteManager.AddSprite("BULL"),30,340,0,1,100);
            reference.engine.CObjBullet rs=new reference.engine.CObjBullet(re,r.mSpriteManager.AddSprite("BULL"),30,340,0,1,100);
            overlap(ps,pp);overlap(rs,rp);collide(pp,ps);collide(rp,rs);
            equal(out,"hostile_bullet_hit",player(pp)+":"+state(ps),player(rp)+":"+state(rs));
            p.ReadMap();r.ReadMap();pp=p.mPlayer;rp=r.mPlayer;
            Object pc=find(p.mObjectManager.mObjects,"CObjTriggerSave",null,0),rc=find(r.mObjectManager.mObjects,"CObjTriggerSave",null,0);
            overlap(pp,pc);overlap(rp,rc);collide(pc,pp);collide(rc,rp);
            settings.Options po=store.loadGameOptions();
            reference.settings.Options ro=oldStore.loadGameOptions();
            equal(out,"checkpoint",po.getX()+":"+po.getY()+":"+po.getLevelNo()+":"+po.isNewLevel()+":"+po.getSound(),ro.getX()+":"+ro.getY()+":"+ro.getLevelNo()+":"+ro.isNewLevel()+":"+ro.getSound());
            p.ReadMap();r.ReadMap();
            equal(out,"checkpoint_reload",player(p.mPlayer),player(r.mPlayer));
            check(!out.checkError(),"object report write");
            System.out.println("PASS: original object roster, four paired lifts (1920 ticks), pickups, mine, bullets and checkpoint parity");
        }
    }
}
