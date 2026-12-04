package engine;

import settings.Options;
import settings.OptionsStore;
import java.io.File;
import java.io.PrintWriter;
import com.dpsmpx.lethalmetal.RuntimeBridge;
import com.dpsmpx.lethalmetal.UseHint;

/** Isolated local fixtures, never a route or an automatic walkthrough. */
public final class ModernGameplayScenarios {
    private static void check(boolean ok,String name){if(!ok)throw new AssertionError(name);}
    private static CLevel fresh(){
        OptionsStore.getInstance().saveGameOptions(new Options(0,0,(byte)1,true,(byte)0));
        CLevel l=new CLevel(96,65);l.ReadMap();return l;
    }
    private static CObjPowerUp pickup(CLevel l,int type){
        for(Object o:l.mObjectManager.mObjects)
            if(o instanceof CObjPowerUp&&((CObjPowerUp)o).GetType()==type)return (CObjPowerUp)o;
        throw new AssertionError("pickup");
    }
    private static void retain(CLevel l,CObjBase... objects){
        l.mObjectManager.mObjects.removeAllElements();
        for(CObjBase o:objects)l.mObjectManager.mObjects.addElement(o);
    }
    private static CObjButton terminal(CLevel l,int id){
        for(Object o:l.mObjectManager.mObjects)
            if(o instanceof CObjButton&&((CObjButton)o).getLinkedElevatorId()==id)return (CObjButton)o;
        throw new AssertionError("linked terminal "+id);
    }
    private static void hint(CObjPlayer p,UseHint expected,String message){
        UseHint actual=p.getUseHint();
        check(actual==expected,message+" expected="+expected+" actual="+actual);
    }
    private static void feet(CObjPlayer p,int x,int y){
        p.SetA(CObjPlayer.A_STOP_RIGHT);
        p.mRealX=x;p.mRealY=y-p.GetHeight();p.GetBB();
    }
    private static void beside(CObjPlayer p,CObjBase item,int gap){
        feet(p,item.mBB.mLeft-p.GetWidth()-gap,item.mBB.mBottom);
    }
    private static void use(CObjPlayer p){p.ComputeAction(0);p.ComputeAction(1024);}
    private static int arrive(CObjTouchElevator lift,int action,CObjPlayer passenger){
        for(int t=1;t<=90;t++){
            lift.Update();
            if(passenger!=null){
                lift.ManageObjCollision(passenger);
                check(Math.abs(passenger.mBB.mBottom-lift.mBB.mTop)<=2,"passenger stays supported");
            }
            if(lift.Does(action))return t;
        }
        throw new AssertionError("lift did not arrive "+lift.GetId());
    }
    private static void actualMapRide(int id)throws Exception{
        CLevel l=fresh();CObjPlayer p=l.mPlayer;
        CObjTouchElevator lift=l.mObjectManager.GetElevator(id);
        // Keep real geometry, physics and original lift; exclude unrelated actors in this local fixture.
        l.mObjectManager.mObjects.removeAllElements();
        l.mObjectManager.mObjects.addElement(p);l.mObjectManager.mObjects.addElement(lift);
        feet(p,lift.GetMidX()-p.GetWidth()/2,lift.mBB.mTop+1);
        javax.microedition.lcdui.Image frame=javax.microedition.lcdui.Image.createImage(96,65);
        feet(p,30,340);lift.Activate();
        for(int t=0;t<90&&!lift.Does(CObjElevator.A_WAIT_IN2);t++)l.Paint(frame.getGraphics());
        check(lift.Does(CObjElevator.A_WAIT_IN2),"called lift arrival "+id);
        feet(p,lift.GetMidX()-p.GetWidth()/2,lift.mBB.mTop+1);
        for(int t=0;t<90&&!lift.Does(CObjElevator.A_WAIT_IN1);t++){
            l.Paint(frame.getGraphics());p.ComputeAction(0);
            check(Math.abs(p.mBB.mBottom-lift.mBB.mTop)<=2&&p.GetHP()==3,"real map lift support "+id);
        }
        check(lift.Does(CObjElevator.A_WAIT_IN1),"automatic return arrival "+id);
    }
    private static void responsiveGroundTransitions(){
        CLevel l=fresh();CObjPlayer p=l.mPlayer;
        retain(l,p);
        int[][] cases={
            {CObjPlayer.A_STOP_LEFT,32,CObjPlayer.A_MOVE_RIGHT},
            {CObjPlayer.A_STOP_RIGHT,16,CObjPlayer.A_MOVE_LEFT},
            {CObjPlayer.A_RUN_LEFT,32,CObjPlayer.A_MOVE_RIGHT},
            {CObjPlayer.A_RUN_RIGHT,16,CObjPlayer.A_MOVE_LEFT},
            {CObjPlayer.A_RUN_STOP_LEFT,16,CObjPlayer.A_MOVE_LEFT},
            {CObjPlayer.A_RUN_STOP_RIGHT,32,CObjPlayer.A_MOVE_RIGHT},
            {CObjPlayer.A_MOVE_LEFT,16384,CObjPlayer.A_PREPARE_JUMP_RIGHT},
            {CObjPlayer.A_RUN_RIGHT,8192,CObjPlayer.A_PREPARE_JUMP_LEFT}
        };
        for(int[] c:cases){
            p.SetA(c[0]);p.mRealX=100;p.mRealY=330;p.GetBB();
            p.mCollisionCount=1;
            int center=p.GetMidX(),bottom=p.mBB.mBottom;
            p.ComputeResponsiveAction(c[1]);
            check(p.Does(c[2]),"immediate ground transition "+c[0]+"->"+c[2]);
            check(Math.abs(p.GetMidX()-center)<=1&&p.mBB.mBottom==bottom,"ground transition preserves anchor");
            check(p.mAnimFrame==p.mActions.GetAnimFrameStart(c[2]),"original destination animation start");
        }
        p.SetA(CObjPlayer.A_RUN_RIGHT);p.mCollisionCount=0;
        p.ComputeResponsiveAction(8192);
        check(p.Does(CObjPlayer.A_RUN_RIGHT),"no ground shortcut without support");
        p.SetA(CObjPlayer.A_RECOVERY_RIGHT);p.mCollisionCount=1;
        p.ComputeResponsiveAction(16);
        check(p.Does(CObjPlayer.A_RECOVERY_RIGHT),"hit recovery not interrupted");
        p.SetA(CObjPlayer.A_JUMP_RIGHT);p.mCollisionCount=0;
        p.ComputeResponsiveAction(16);
        check(p.Does(CObjPlayer.A_JUMP_RIGHT),"airborne action not interrupted");
        // Exercise the actual map collision and movement loop near spawn only.
        l=fresh();p=l.mPlayer;retain(l,p);
        javax.microedition.lcdui.Image frame=javax.microedition.lcdui.Image.createImage(96,65);
        for(int i=0;i<12;i++){p.ComputeResponsiveAction(0);l.Paint(frame.getGraphics());}
        check(p.mCollisionCount>0,"spawn supported on original map");
        for(int i=0;i<8;i++){p.ComputeResponsiveAction(32);l.Paint(frame.getGraphics());}
        check(p.mCollisionCount>0,"short right move supported");
        p.ComputeResponsiveAction(16);
        check(p.Does(CObjPlayer.A_MOVE_LEFT),"live map reversal accepted immediately");
        l.Paint(frame.getGraphics());
        check(p.GetHP()==3,"local reversal preserves health");
    }
    private static void responsiveCombat(){
        CLevel l=fresh();CObjPlayer p=l.mPlayer;retain(l,p);
        int[][] draws={
            {CObjPlayer.A_RUN_RIGHT,CObjPlayer.A_DRAW_WEAPON_RIGHT,CObjPlayer.A_FIRE_RIGHT},
            {CObjPlayer.A_MOVE_LEFT,CObjPlayer.A_DRAW_WEAPON_LEFT,CObjPlayer.A_FIRE_LEFT},
            {CObjPlayer.A_CROUCH_RIGHT,CObjPlayer.A_CROUCH_DRAW_WEAPON_RIGHT,CObjPlayer.A_CROUCH_FIRE_RIGHT},
            {CObjPlayer.A_CROUCH_LEFT,CObjPlayer.A_CROUCH_DRAW_WEAPON_LEFT,CObjPlayer.A_CROUCH_FIRE_LEFT}
        };
        for(int[] c:draws){
            l=fresh();p=l.mPlayer;retain(l,p);
            p.SetA(c[0]);p.mRealX=80;p.mRealY=325;p.GetBB();
            p.mCollisionCount=1;
            int center=p.GetMidX(),bottom=p.mBB.mBottom;
            p.ComputeResponsiveAction(256);
            check(p.Does(c[1])&&p.mAmmo==5,"draw starts without charging "+c[0]);
            check(Math.abs(p.GetMidX()-center)<=1&&p.mBB.mBottom==bottom,"draw preserves anchor");
            check(p.mAnimFrame==p.mActions.GetAnimFrameStart(c[1]),"draw starts at original frame");
            int elapsed=0;
            while(p.Does(c[1])&&elapsed++<120){
                p.ComputeResponsiveAction(0);
                p.Update();
            }
            check(p.Does(c[2])&&p.mAmmo==4&&p.mTimeReload==0,"one charge on completed draw "+c[0]);
            p.ComputeResponsiveAction(256);
            check(p.mAmmo==4,"fire animation not retriggered");
        }
        l=fresh();p=l.mPlayer;retain(l,p);
        feet(p,80,350);p.mCollisionCount=1;
        p.ComputeResponsiveAction(256);
        check(p.Does(CObjPlayer.A_DRAW_WEAPON_RIGHT)&&p.mAmmo==5,"first fire ready");
        // Simulate an interruption only in this fixture; no ammunition was fired.
        p.SetA(CObjPlayer.A_RECOVERY_RIGHT);
        p.ComputeResponsiveAction(0);
        check(p.mAmmo==5&&!p.mDirectFire,"interrupted draw does not spend ammo");
        p.SetA(CObjPlayer.A_STOP_RIGHT);p.mTimeReload=0;p.mCollisionCount=1;
        p.ComputeResponsiveAction(256);
        check(p.Does(CObjPlayer.A_STOP_RIGHT)&&p.mAmmo==5,"reload cannot be bypassed");
        p.mTimeReload=p.mTimeReloadMax;p.mAmmo=0;
        p.ComputeResponsiveAction(256);
        check(p.Does(CObjPlayer.A_STOP_RIGHT)&&p.mAmmo==0,"empty magazine");
        p.mAmmo=5;p.SetA(CObjPlayer.A_WEAPON_IDLE_RIGHT);
        p.ComputeResponsiveAction(256);
        check(p.Does(CObjPlayer.A_FIRE_RIGHT)&&p.mAmmo==4,"ready idle fires immediately");
        int[][] movement={
            {CObjPlayer.A_RUN_RIGHT,512,CObjPlayer.A_CROUCH_RIGHT},
            {CObjPlayer.A_MOVE_LEFT,512,CObjPlayer.A_CROUCH_LEFT},
            {CObjPlayer.A_RUN_LEFT,128,CObjPlayer.A_CROUCH_WALK_RIGHT},
            {CObjPlayer.A_RUN_RIGHT,64,CObjPlayer.A_CROUCH_WALK_LEFT}
        };
        for(int[] c:movement){
            p.SetA(c[0]);p.mRealX=100;p.mRealY=330;p.GetBB();p.mCollisionCount=1;
            p.ComputeResponsiveAction(c[1]);
            check(p.Does(c[2]),"ground crouch/roll accepted");
        }
        p.SetA(CObjPlayer.A_RECOVERY_RIGHT);p.mCollisionCount=1;
        p.ComputeResponsiveAction(256);
        check(p.Does(CObjPlayer.A_RECOVERY_RIGHT)&&p.mAmmo==4,"hit recovery still blocks firing");
    }
    private static void bufferedActionWindows(){
        CLevel l=fresh();CObjPlayer p=l.mPlayer;retain(l,p);
        com.dpsmpx.lethalmetal.ActionBuffer b=new com.dpsmpx.lethalmetal.ActionBuffer();
        feet(p,80,350);p.mCollisionCount=1;
        p.ComputeResponsiveAction(0);
        p.SetA(CObjPlayer.A_TARGETING_RIGHT);
        p.mTimeReload=p.mTimeReloadMax-6;
        for(int i=0;i<=6;i++){
            int mask=b.select(i==0?256:0);
            int prev=p.getDiagnosticAction(),ammo=p.mAmmo;
            p.ComputeResponsiveAction(mask);
            b.observe(prev!=p.getDiagnosticAction()||ammo!=p.mAmmo);
            if(i<6){
                check(p.mAmmo==5&&p.Does(CObjPlayer.A_TARGETING_RIGHT),"no early shot "+i);
                p.mTimeReload++;
            }
        }
        check(p.mAmmo==4&&p.Does(CObjPlayer.A_FIRE_RIGHT),"buffered shot at reload completion");
        check(b.select(0)==0,"shot consumes intent");
        // No unsupported draw or ammunition charge on the legacy fallback path.
        p.SetA(CObjPlayer.A_STOP_RIGHT);p.mCollisionCount=0;p.mTimeReload=p.mTimeReloadMax;
        p.ComputeResponsiveAction(256);
        check(p.Does(CObjPlayer.A_STOP_RIGHT)&&p.mAmmo==4,"unsupported fire cannot charge");
        // A short jump pressed while falling can be accepted just after landing.
        b.clear();p.SetA(CObjPlayer.A_FALL_RIGHT);p.mCollisionCount=0;
        for(int i=0;i<6;i++){
            int mask=b.select(i==0?8192:0);
            int prev=p.getDiagnosticAction();
            p.ComputeResponsiveAction(mask);
            b.observe(prev!=p.getDiagnosticAction());
            check(p.Does(CObjPlayer.A_FALL_RIGHT),"no airborne double jump");
        }
        p.SetA(CObjPlayer.A_STOP_RIGHT);p.mCollisionCount=1;
        int mask=b.select(0),prev=p.getDiagnosticAction();
        p.ComputeResponsiveAction(mask);b.observe(prev!=p.getDiagnosticAction());
        check(p.Does(CObjPlayer.A_PREPARE_JUMP_LEFT)&&b.select(0)==0,"buffered jump after landing");
        // Expiration and a competing movement input must never start a stale action.
        b.clear();p.SetA(CObjPlayer.A_TARGETING_RIGHT);p.mTimeReload=0;
        for(int i=0;i<8;i++)p.ComputeResponsiveAction(b.select(i==0?256:0));
        p.mTimeReload=p.mTimeReloadMax;
        p.ComputeResponsiveAction(b.select(0));
        check(p.mAmmo==4,"expired shot not replayed");
        b.clear();b.select(256);b.select(32);check(b.select(0)==0,"movement cancels shot");
        p.mAmmo=0;
        check(!p.canBufferAction(256),"empty inventory cancels fire");
        p.SetHP(0);
        check(!p.canBufferAction(8192)&&!p.canBufferAction(64),"dead player cancels pending action");
    }
    private static void testerMode(){
        CLevel l=fresh();
        OptionsStore.getInstance().saveGameOptions(new Options(298,129,(byte)1,false,(byte)0));
        l.setTestMode(true);l.ReadMap();
        CObjPlayer p=l.mPlayer;retain(l,p);
        check(Math.abs(p.GetMidX()-298)>32,"Test ignores ordinary checkpoint");
        CObjTriggerSave trigger=new CObjTriggerSave(p.mBB.mLeft,p.mBB.mTop,1);
        trigger.ManageObjCollision(p);
        Options after=OptionsStore.getInstance().loadGameOptions();
        check(after.getX()==298&&after.getY()==129&&!after.isNewLevel(),"Test checkpoint does not overwrite save");
        check(p.isTestMode(),"test session flag");
        p.SetHP(-100);check(p.GetHP()==3&&!p.GetTerminated(),"infinite health");
        p.mCollisionCount=1;
        p.ComputeResponsiveAction(32,0);
        check(!p.isNoclip()&&p.Does(CObjPlayer.A_MOVE_RIGHT),"short right is normal movement");
        p.ComputeResponsiveAction(32,299_000_000L);
        check(!p.isNoclip(),"under 300 ms is normal");
        int x=p.GetMidX();
        p.ComputeResponsiveAction(32,300_000_000L);
        check(p.isNoclip()&&Math.abs(p.GetMidX()-x-3)<=1,"held right activates at 300 ms");
        int px=p.GetMidX(),py=p.GetMidY();
        p.Update();p.ManageTileCollision();p.EndCollision();
        check(p.GetMidX()==px&&p.GetMidY()==py,"noclip suppresses physics while held");
        p.ComputeResponsiveAction(32,333_000_000L);
        check(p.GetMidX()==px+3,"continued held movement");
        p.ComputeResponsiveAction(0,350_000_000L);
        check(!p.isNoclip(),"release restores physics");
        check(p.Does(CObjPlayer.A_FALL_LEFT)||p.Does(CObjPlayer.A_FALL_RIGHT),"release restores falling state");
        int[][] directions={{16,-3,0},{4096,0,-3},{512,0,3}};
        long now=1_000_000_000L;
        for(int[] d:directions){
            feet(p,80,350);p.mCollisionCount=1;
            p.ComputeResponsiveAction(d[0],now);
            check(!p.isNoclip(),"fresh direction not noclip");
            p.ComputeResponsiveAction(d[0],now+299_000_000L);
            check(!p.isNoclip(),"each direction has its own delay");
            int cx=p.GetMidX(),cy=p.GetMidY();
            p.ComputeResponsiveAction(d[0],now+300_000_000L);
            check(p.isNoclip(),"held direction activated "+d[0]);
            check(Math.abs(p.GetMidX()-cx-d[1])<=1,"noclip horizontal delta "+d[0]);
            // Sprite height can change when entering standing flight pose.
            check(Math.abs(p.GetMidY()-cy-d[2])<=8,"noclip vertical delta "+d[0]);
            int fx=p.GetMidX(),fy=p.GetMidY();
            p.ComputeResponsiveAction(d[0],now+333_000_000L);
            check(p.GetMidX()==fx+d[1]&&p.GetMidY()==fy+d[2],"steady flight direction "+d[0]);
            p.endTestFlight(); // explicit release edge, including same-tick repress
            p.ComputeResponsiveAction(d[0],now+340_000_000L);
            check(!p.isNoclip(),"release/repress resets hold");
            p.ComputeResponsiveAction(0,now+350_000_000L);
            now+=1_000_000_000L;
        }
        feet(p,80,350);p.mCollisionCount=1;p.mTimeReload=p.mTimeReloadMax;
        p.ComputeResponsiveAction(256);
        for(int i=0;i<120&&p.Does(CObjPlayer.A_DRAW_WEAPON_RIGHT);i++)p.Update();
        check(p.Does(CObjPlayer.A_FIRE_RIGHT)&&p.mAmmo==5,"infinite ammo on completed shot");
        l.setTestMode(false);p.SetHP(2);check(p.GetHP()==2,"normal damage restored");
    }
    private static void campaign(PrintWriter out){
        OptionsStore store=OptionsStore.getInstance();
        CLevel l=new CLevel(96,65);
        javax.microedition.lcdui.Image frame=javax.microedition.lcdui.Image.createImage(96,65);
        for(int number=1;number<=com.dpsmpx.lethalmetal.Campaign.COUNT;number++){
            store.saveGameOptions(new Options(0,0,(byte)number,true,(byte)0));
            l.ReadMap();
            check(l.getCurrentLevel()==number&&l.mPlayer!=null,"native level load "+number);
            int spawn=0,exit=0,save=0,hp=0,ammo=0,enemies=0;
            CObjTriggerEnd finish=null;
            for(Object object:l.mObjectManager.mObjects){
                if(object instanceof CObjPlayer)spawn++;
                if(object instanceof CObjTriggerEnd){exit++;finish=(CObjTriggerEnd)object;}
                if(object instanceof CObjTriggerSave)save++;
                if(object instanceof CObjPowerUp){
                    if(((CObjPowerUp)object).GetType()==CObjPowerUp.POWER_HEALTH)hp++;
                    if(((CObjPowerUp)object).GetType()==CObjPowerUp.POWER_AMMO)ammo++;
                }
                if(object instanceof CObjAIShooter||object instanceof CObjAISlasher)enemies++;
            }
            check(spawn==1&&exit==1&&save==1&&hp>0&&ammo>0&&enemies>0,"complete object roster "+number+" spawn="+spawn+" exit="+exit+" save="+save+" health="+hp+" ammo="+ammo+" enemies="+enemies);
            check(finish.mNextLevel==(number<10?number+1:127),"next link "+number);
            int width=l.mEnvManager.GetWidth(),height=l.mEnvManager.GetHeight();
            check(com.dpsmpx.lethalmetal.Campaign.validCheckpoint(number,width*16-1,height*16-1),"per-level save bounds "+number);
            check(!com.dpsmpx.lethalmetal.Campaign.validCheckpoint(number,width*16,0),"reject out of bounds "+number);
            // Load and render one actual local tick at spawn, not a playthrough.
            l.Paint(frame.getGraphics());
            check(l.mPlayer.GetHP()>0,"spawn survives one actual tick "+number);
            out.println("campaign_map_"+number+"=pass,width="+width+",height="+height+",objects="+l.mObjectManager.GetCount());
        }
        check(!com.dpsmpx.lethalmetal.Campaign.validCheckpoint(11,0,0),"reject invalid level");
        store.saveGameOptions(new Options(298,129,(byte)1,false,(byte)0));
        l.setTestMode(true);l.advanceTestLevel(4);l.ReadMap();
        check(l.getCurrentLevel()==4&&l.mPlayer.isTestMode(),"test mode advances independently");
        Options after=store.loadGameOptions();
        check(after.getLevelNo()==1&&after.getX()==298&&after.getY()==129&&!after.isNewLevel(),"test mode leaves normal progress");
        l.setTestMode(false);l.ReadMap();
        check(l.getCurrentLevel()==1&&!l.mPlayer.isTestMode(),"normal checkpoint restored");
        l.Clean();
    }
    public static void run()throws Exception{
        Options saved=OptionsStore.getInstance().loadGameOptions();
        File dir=new File(RuntimeBridge.context.getFilesDir(),"qa-session");
        check(dir.isDirectory()||dir.mkdirs(),"modern QA directory");
        try(PrintWriter out=new PrintWriter(new File(dir,"modern-gameplay.txt"),"UTF-8")){
            CLevel l=fresh();CObjPlayer p=l.mPlayer;
            CObjPowerUp hp=pickup(l,CObjPowerUp.POWER_HEALTH);
            CObjPowerUp ammo=pickup(l,CObjPowerUp.POWER_AMMO);
            retain(l,p,hp);
            beside(p,hp,2);
            hint(p,UseHint.HEALTH_FULL,"full health feedback");
            p.ManageObjCollision(hp);
            check(!hp.GetTerminated()&&p.GetHP()==3,"full health preserves item");
            p.SetHP(2);hint(p,UseHint.HEALTH,"available health feedback");
            p.ManageObjCollision(hp);
            check(hp.GetTerminated()&&p.GetHP()==3,"automatic nearby health");
            retain(l,p,ammo);
            beside(p,ammo,5);hint(p,UseHint.AMMO_FULL,"full ammo feedback");
            p.mAmmo=1;beside(p,ammo,30);hint(p,UseHint.NONE,"no remote hint");use(p);
            check(!ammo.GetTerminated()&&p.mAmmo==1,"no remote pickup");
            beside(p,ammo,5);
            hint(p,UseHint.AMMO,"available ammo feedback");
            use(p);
            check(ammo.GetTerminated()&&p.mAmmo==Math.min(5,1+ammo.GetPower()),"USE nearby ammo");
            p.ManageObjCollision(ammo);check(p.mAmmo==Math.min(5,1+ammo.GetPower()),"cannot collect twice");
            hint(p,UseHint.NONE,"consumed pickup no longer advertised");
            out.println("pickup_auto_and_use=pass");out.flush();
            for(int id=2;id<=5;id++){
                l=fresh();p=l.mPlayer;
                CObjTouchElevator lift=l.mObjectManager.GetElevator(id);
                int x1=lift.mBB.mLeft,y1=lift.mBB.mTop;
                CObjButton button=terminal(l,id);
                retain(l,p,lift,button);
                beside(p,button,2);
                use(p);
                check(lift.Does(CObjElevator.A_WAIT_IN1),"0 must not call lift");
                // The original terminal requires box contact, not the former
                // key-0 proximity radius. Center the player on the actual button.
                feet(p,button.GetMidX()-p.GetWidth()/2,button.mBB.mBottom);
                check(p.BBCollision(button.mBB),"terminal contact fixture "+id);
                p.ManageObjCollision(button);
                check(p.mCanPushButton,"original terminal contact "+id);
                p.ComputeAction(256);
                check(p.Does(CObjPlayer.A_USING_RIGHT),"original use animation "+id);
                check(p.BBCollision(button.mBB),"use animation retains contact "+id);
                p.ManageObjCollision(button);
                check(lift.Does(CObjElevator.A_MOVE_TO2),"original 5 terminal activation "+id);
                int outward=arrive(lift,CObjElevator.A_WAIT_IN2,null);
                feet(p,lift.mBB.mLeft,lift.mBB.mTop+1);
                lift.ManageObjCollision(p);
                check(lift.Does(CObjElevator.A_MOVE_TO1),"original auto return on boarding "+id);
                int back=arrive(lift,CObjElevator.A_WAIT_IN1,p);
                check(lift.mBB.mLeft==x1&&lift.mBB.mTop==y1,"original endpoint restored");
                use(p);
                check(lift.Does(CObjElevator.A_WAIT_IN1),"0 must not dispatch boarded lift");
                actualMapRide(id);
                out.println("lift_"+id+"=pass,out_ticks="+outward+",return_ticks="+back+",original_auto_return=pass");out.flush();
            }
            responsiveGroundTransitions();
            out.println("ground_direction_and_running_jump=pass");
            responsiveCombat();
            out.println("responsive_combat_and_ammo_accounting=pass");
            bufferedActionWindows();
            out.println("buffered_reload_landing_and_roll=pass");
            out.println("contextual_use_and_release_repress=pass");
            testerMode();
            out.println("tester_mode_300ms_flight_health_ammo=pass");
            campaign(out);
            out.println("result=pass");check(!out.checkError(),"modern QA report");
        }finally{OptionsStore.getInstance().saveGameOptions(saved);}
    }
}
