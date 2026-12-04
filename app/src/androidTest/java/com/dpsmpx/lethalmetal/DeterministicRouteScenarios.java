package com.dpsmpx.lethalmetal;

import java.io.File;
import java.io.FileOutputStream;
import java.io.PrintWriter;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import android.graphics.Bitmap;
import javax.microedition.lcdui.Graphics;
import javax.microedition.lcdui.Image;
import engine.CLevel;
import engine.CObjPlayer;
import settings.Options;
import settings.OptionsStore;
import ui.GameScreen;

/** Input-only, fixed-clock search of the unmodified original map.
 * The detached worker is parked; each step executes the real menu/player and paint path.
 * No object removal, player teleport, HP change or collision override is used.
 */
final class DeterministicRouteScenarios {
    private static final int RIGHT=32,LEFT=16,JUMP=16384,FIRE=256,UP=4096,ROLL=128;
    private static final int LIMIT=220, EXTENDED_LIMIT=400;
    private static void check(boolean ok,String name){if(!ok)throw new AssertionError(name);}
    private static Method method(String name,Class<?> arg)throws Exception{
        Method m=GameScreen.class.getDeclaredMethod(name,arg);m.setAccessible(true);return m;
    }
    private static final class Run {
        final List<Integer> keys=new ArrayList<>();
        final List<String> rows=new ArrayList<>();
        final List<String> combatRows=new ArrayList<>();
        int maxX,minY=400,launchX,aliveMaxX,finishX,finishHp,finishAmmo,finishScreen;
        boolean crossed,aliveCrossed,finish,firstShooterDefeated,firstLiftActivated;
        int firstCrossTick=-1,finishY,finishAction,shooterHp,initialShooterHp,shooterX,shooterY;
        int combatScore(){
            return (finish?1000000:0)+(finishHp>0?100000:0)+(firstLiftActivated?30000:0)
                +(firstShooterDefeated?15000:0)+(aliveCrossed?3000:0)
                +Math.max(0,initialShooterHp-shooterHp)*2200+finishX*12+aliveMaxX*2
                +finishHp*550+finishAmmo*20-Math.abs(finishY-332)*2;
        }
        int continuationScore(){
            return (finish?1000000:0)+(finishHp>0?100000:0)+(firstLiftActivated?30000:0)
                +(firstShooterDefeated?10000:0)+(aliveCrossed?5000:0)
                +finishX*12+aliveMaxX*3+finishHp*450+finishAmmo*15
                -Math.abs(finishY-340)*2;
        }
        int score(){
            return (finish?1000000:0)+(aliveCrossed?100000:0)+aliveMaxX*100+
                (finishHp>0?1000:0)+finishHp*10+finishAmmo;
        }
    }
    private static final class Driver {
        final GameScreen game;
        final Method set=method("SetScreen",byte.class),menu=method("ComputeMenuAction",int.class),
            paint=method("paint",Graphics.class);
        final Field current,level;
        final Image image=Image.createImage(96,65);
        CLevel map;
        Run run;
        int budget=LIMIT;
        Driver(GameScreen game)throws Exception{
            this.game=game;
            current=ReferenceObjectScenarios.field(game,"mCurrentScreen");
            level=ReferenceObjectScenarios.field(game,"mLevel");
        }
        int screen()throws Exception{return ((Number)current.get(game)).intValue();}
        CObjPlayer p(){return map.mPlayer;}
        int x(){return p().GetMidX();}
        int y(){return p().GetMidY();}
        boolean live()throws Exception{
            int s=screen();
            return p().GetHP()>0&&(s==GameScreen.GS_GAME||s==GameScreen.GS_TEXT);
        }
        void reset()throws Exception{
            OptionsStore.getInstance().saveGameOptions(new Options(0,0,(byte)1,true,(byte)0));
            set.invoke(game,GameScreen.GS_LOADING);
            set.invoke(game,GameScreen.GS_MAIN_MENU);
            set.invoke(game,GameScreen.GS_GAME);
            map=(CLevel)level.get(game);
            run=new Run();
            budget=LIMIT;
            check(map!=null&&map.mPlayer!=null&&map.mObjectManager.GetCount()==27,"fresh complete map");
            check(x()<80&&y()>300&&p().GetHP()==3&&p().mAmmo==5,"original spawn and inventory");
            sample();
        }
        void sample()throws Exception{
            int s=screen(),x=x(),y=y(),hp=p().GetHP();
            run.maxX=Math.max(run.maxX,x);run.minY=Math.min(run.minY,y);
            if(hp>0&&(s==GameScreen.GS_GAME||s==GameScreen.GS_TEXT||s==GameScreen.GS_ENDLEVEL)){
                run.aliveMaxX=Math.max(run.aliveMaxX,x);
                if(x>207){
                    run.aliveCrossed=true;
                    if(run.firstCrossTick<0)run.firstCrossTick=run.keys.size();
                }
            }
            run.crossed|=x>207;
            run.finish|=s==GameScreen.GS_ENDLEVEL;
            run.finishX=x;run.finishY=y;run.finishHp=hp;run.finishAmmo=p().mAmmo;run.finishScreen=s;
            run.finishAction=p().getDiagnosticAction();
            // The first shooter is the original object whose patrol origin is x=238.
            boolean shooterAlive=false;
            run.shooterHp=0;
            for(Object object:map.mObjectManager.mObjects){
                if(object instanceof engine.CObjAIShooter &&
                    ((Number)ReferenceObjectScenarios.get(object,"mStartX")).intValue()==238){
                    engine.CObjAIShooter shooter=(engine.CObjAIShooter)object;
                    run.shooterHp=Math.max(0,shooter.GetHP());
                    run.shooterX=shooter.GetMidX();run.shooterY=shooter.GetMidY();
                    shooterAlive=run.shooterHp>0&&!shooter.GetTerminated();
                }
            }
            if(run.keys.isEmpty()){
                check(shooterAlive,"original first shooter identified");
                run.initialShooterHp=run.shooterHp;
            }
            run.firstShooterDefeated|=!shooterAlive;
            engine.CObjTouchElevator lift=map.mObjectManager.GetElevator(2);
            if(lift!=null && ((Number)ReferenceObjectScenarios.get(lift,"mCurrentAction")).intValue()!=2)
                run.firstLiftActivated=true;
        }
        void tick(int key)throws Exception{
            check(run.keys.size()<budget,"route tick budget");
            int s=screen();
            LegacyAiClock.setForTest(1000000L+59L*run.keys.size());
            try{
                if(s==GameScreen.GS_GAME)p().ComputeAction(key);
                else if(s==GameScreen.GS_TEXT)menu.invoke(game,key);
                else throw new AssertionError("cannot step terminal screen "+s);
                paint.invoke(game,image.getGraphics());
            }finally{LegacyAiClock.clearForTest();}
            run.keys.add(key);sample();
            run.rows.add(run.keys.size()+","+key+","+screen()+","+x()+","+y()+","+p().GetHP()+","+p().mAmmo+
                ","+p().getDiagnosticAction()+","+map.mObjectManager.GetCount()+","+map.mObjectManager.mBullets.size()+
                ","+map.GetViewX()+","+map.GetViewY()+","+run.firstShooterDefeated+","+run.firstLiftActivated);
            run.combatRows.add(run.rows.get(run.rows.size()-1)+","+run.shooterHp+","+run.shooterX+","+run.shooterY);
        }
        boolean canStep()throws Exception{return live()&&run.keys.size()<budget;}
        void input(int key,int count)throws Exception{
            for(int i=0;i<count&&canStep();i++)tick(screen()==GameScreen.GS_TEXT?FIRE:key);
        }
        boolean ready()throws Exception{
            int a=p().getDiagnosticAction();
            for(String name:new String[]{"A_STOP_LEFT","A_STOP_RIGHT","A_IDLE_LEFT","A_IDLE_RIGHT",
                    "A_HIDE_LEFT","A_HIDE_RIGHT","A_TARGETING_LEFT","A_TARGETING_RIGHT"}){
                if(a==((Number)ReferenceObjectScenarios.field(p(),name).get(null)).intValue())return true;
            }
            return false;
        }
        Run trial(int target,int approach,int follow)throws Exception{
            reset();
            // The approaches differ in inertia, not in map or starting state.
            for(int n=0;n<100&&x()<target&&canStep();n++){
                if(approach==0)input(RIGHT,1);
                else if(approach==1){input(RIGHT,2);input(0,4);}
                else if(x()<target-28)input(RIGHT,1);
                else {input(0,8);input(RIGHT,1);input(0,5);}
                if(run.keys.size()>=105)break;
            }
            for(int i=0;i<24&&canStep()&&!ready();i++)input(0,1);
            run.launchX=x();
            // Hold jump until a real crossing or the bounded flight interval ends.
            for(int i=0;i<38&&canStep()&&x()<=207;i++)input(JUMP,1);
            if(canStep())input(follow==0?UP:RIGHT,12);
            if(canStep()&&run.aliveCrossed){
                input(0,8);input(FIRE,20);
                // Continue toward the first terminal only after a live crossing.
                for(int i=0;i<20&&canStep()&&x()<340;i++){
                    int before=x();
                    input(RIGHT,3);
                    if(x()==before){input(0,5);input(JUMP,6);}
                }
            }
            return run;
        }
        void replayPrefix(Run expected,int length)throws Exception{
            reset();budget=Math.max(EXTENDED_LIMIT,length);
            check(length>=0&&length<=expected.keys.size(),"prefix length");
            for(int i=0;i<length;i++){
                tick(expected.keys.get(i));
                check(run.rows.get(i).equals(expected.rows.get(i)),"route replay divergence at tick "+i+
                    " expected="+expected.rows.get(i)+" actual="+run.rows.get(i));
                check(run.combatRows.get(i).equals(expected.combatRows.get(i)),"combat telemetry replay divergence at tick "+i);
            }
        }
        void replay(Run expected)throws Exception{
            replayPrefix(expected,expected.keys.size());
            check(run.maxX==expected.maxX&&run.aliveMaxX==expected.aliveMaxX&&run.finish==expected.finish
                &&run.firstShooterDefeated==expected.firstShooterDefeated&&run.firstLiftActivated==expected.firstLiftActivated,
                "route replay summary");
        }
        void shortCombat(int index)throws Exception{
            // Sample shorter action windows so the previous 22-tick fire/idle macros
            // do not hide intermediate states or force a vulnerable long hold.
            switch(index){
                case 0:input(0,4);break;
                case 1:input(0,8);break;
                case 2:input(FIRE,4);break;
                case 3:input(FIRE,8);break;
                case 4:input(512,4);break;
                case 5:input(UP,4);break;
                case 6:input(RIGHT,6);break;
                case 7:input(LEFT,6);break;
                case 8:input(JUMP,6);break;
                case 9:input(ROLL,6);break;
                default:throw new AssertionError("short combat maneuver");
            }
        }
        void maneuver(int index)throws Exception{
            switch(index){
                case 0:input(FIRE,22);break;
                case 1:input(0,8);input(FIRE,22);break;
                case 2:input(512,8);input(FIRE,24);break;
                case 3:input(UP,8);input(FIRE,22);break;
                case 4:input(RIGHT,14);break;
                case 5:input(ROLL,16);input(UP,8);break;
                case 6:input(JUMP,18);input(RIGHT,8);break;
                case 7:input(0,12);input(RIGHT,10);break;
                case 8:input(LEFT,4);input(0,8);input(FIRE,20);break;
                default:throw new AssertionError("unknown maneuver");
            }
        }
    }
    private static final int[][] VERIFIED_MILESTONE_ROUTE={
        {0,8},
        {32,20},
        {0,16},
        {16384,1},
        {0,15},
        {256,185},
        {16384,40},
        {32,33},
        {256,1},
        {32,12},
        {256,1},
        {32,3},
        {0,12},
        {256,20},
        {16,14},
        {0,80},
        {16,5},
        {0,320},
        {16384,1},
        {0,280},
        {16384,1},
        {0,30},
        {4096,80},
        {16,8},
        {0,20},
        {8192,1},
        {0,40},
        {4096,20},
        {0,20},
        {16,5},
        {0,20},
        {16384,1},
        {0,40},
        {4096,20},
        {32,1},
        {0,10},
        {256,15},
        {0,200},
        {16,12},
        {0,50},
        {8192,1},
        {0,260},
        {8192,1},
        {0,45},
        {16,5},
        {0,20},
        {8192,1},
        {0,45},
        {4096,20},
        {16,1},
        {0,10},
        {256,15},
        {8192,1},
        {0,45},
        {8192,1},
        {0,200}
    };
    private static void milestone(Driver driver,File dir,String header)throws Exception{
        driver.reset();driver.budget=2332;
        boolean shooter=false,lift2=false,lift3=false,lift4=false,checkpoint=false,health=false;
        try(PrintWriter trace=new PrintWriter(new File(dir,"milestone-route.csv"),"UTF-8");
            PrintWriter summary=new PrintWriter(new File(dir,"milestone-summary.txt"),"UTF-8")){
            trace.println(header+",first_shooter_hp,first_shooter_x,first_shooter_y");
            int ticks=0;
            for(int[] segment:VERIFIED_MILESTONE_ROUTE){
                for(int i=0;i<segment[1];i++){
                    check(driver.canStep(),"milestone route ended early at "+ticks);
                    driver.tick(segment[0]);ticks++;
                    Run run=driver.run;
                    trace.println(run.combatRows.get(ticks-1));trace.flush();
                    if(ticks==245){
                        check(run.firstShooterDefeated&&run.shooterHp==0&&run.finishHp==2,
                              "first shooter defeated through normal input");
                        shooter=true;
                    }
                    if(ticks==1067){
                        check(run.firstLiftActivated&&run.finishY<280&&run.finishHp>0,"first lift ride");
                        lift2=true;
                    }
                    if(ticks==1312){
                        Options saved=OptionsStore.getInstance().loadGameOptions();
                        check(!saved.isNewLevel()&&saved.getX()==319&&saved.getY()==133,
                              "natural original checkpoint persisted");
                        checkpoint=true;
                    }
                    if(ticks==1922){
                        check(run.finishY<120&&run.finishX>=260&&run.finishX<=295&&
                              ((Number)ReferenceObjectScenarios.get(driver.map.mObjectManager.GetElevator(3),"mCurrentAction")).intValue()==2,
                              "second lift ride");
                        lift3=true;
                    }
                    if(ticks==2085){
                        check(((Number)ReferenceObjectScenarios.get(driver.map.mObjectManager.GetElevator(4),"mCurrentAction")).intValue()!=2,
                              "third lift called by original terminal");
                        lift4=true;
                    }
                    if(ticks==2332){
                        check(run.finishHp==3&&run.finishX==124&&run.finishY==114,"original health pickup and upper-left ledge");
                        health=true;
                    }
                }
            }
            Run route=driver.run;
            check(shooter&&lift2&&lift3&&lift4&&checkpoint&&health&&ticks==2332,"all route milestones");
            driver.replay(route);
            Options saved=OptionsStore.getInstance().loadGameOptions();
            check(!saved.isNewLevel()&&saved.getX()==319&&saved.getY()==133,"checkpoint reproduced on replay");
            summary.println("milestone_ticks="+ticks);
            summary.println("milestone_shooter_defeated="+shooter);
            summary.println("milestone_lift2_ride="+lift2);
            summary.println("milestone_checkpoint="+checkpoint);
            summary.println("milestone_lift3_ride="+lift3);
            summary.println("milestone_lift4_called="+lift4);
            summary.println("milestone_health_pickup="+health);
            summary.println("milestone_end_x="+route.finishX);
            summary.println("milestone_end_y="+route.finishY);
            summary.println("milestone_end_hp="+route.finishHp);
            summary.println("milestone_end_ammo="+route.finishAmmo);
            summary.println("milestone_finish="+route.finish);
            summary.println("milestone_exact_replay=true");
            try(FileOutputStream file=new FileOutputStream(new File(dir,"milestone-end.png"))){
                check(driver.image.bitmap.compress(Bitmap.CompressFormat.PNG,100,file),"milestone PNG");
            }
            check(!trace.checkError()&&!summary.checkError(),"milestone reports");
        }
    }
    static void run()throws Exception{
        File dir=new File(RuntimeBridge.context.getFilesDir(),"qa-session");
        check(dir.isDirectory()||dir.mkdirs(),"deterministic route directory");
        OptionsStore store=OptionsStore.getInstance();Options saved=store.loadGameOptions();
        boolean active=RuntimeBridge.isActive();
        engine.CFeedback feedback=engine.CFeedback.getInstance();
        Field sound=ReferenceObjectScenarios.field(feedback,"mSoundState");
        boolean soundBefore=sound.getBoolean(feedback);
        Field singleton=GameScreen.class.getDeclaredField("mInstance");singleton.setAccessible(true);
        Object previous=singleton.get(null);
        GameScreen game=null;
        try(PrintWriter attempts=new PrintWriter(new File(dir,"deterministic-attempts.csv"),"UTF-8");
            PrintWriter trace=new PrintWriter(new File(dir,"deterministic-route.csv"),"UTF-8");
            PrintWriter summary=new PrintWriter(new File(dir,"deterministic-summary.txt"),"UTF-8");
            PrintWriter branches=new PrintWriter(new File(dir,"continuation-attempts.csv"),"UTF-8");
            PrintWriter extended=new PrintWriter(new File(dir,"continuation-route.csv"),"UTF-8");
            PrintWriter result=new PrintWriter(new File(dir,"continuation-summary.txt"),"UTF-8");
            PrintWriter combat=new PrintWriter(new File(dir,"combat-attempts.csv"),"UTF-8");
            PrintWriter combatTrace=new PrintWriter(new File(dir,"combat-route.csv"),"UTF-8");
            PrintWriter combatSummary=new PrintWriter(new File(dir,"combat-summary.txt"),"UTF-8")){
            RuntimeBridge.setActive(false);
            sound.setBoolean(feedback,false);
            Constructor<GameScreen> c=GameScreen.class.getDeclaredConstructor();c.setAccessible(true);
            game=c.newInstance();
            // Keep running=true so original trigger callbacks resolve the same parked screen.
            singleton.set(null,game);
            Driver driver=new Driver(game);
            attempts.println("trial,target_x,approach,follow,launch_x,ticks,max_x,alive_max_x,min_y,end_x,hp,ammo,screen,crossed,alive_crossed,finish");
            Run best=null;int trials=0,bestId=-1;
            List<Run> crossings=new ArrayList<>();
            for(int target:new int[]{136,144,152,160,168,176})
                for(int approach=0;approach<3;approach++)
                    for(int follow=0;follow<2;follow++){
                        Run t=driver.trial(target,approach,follow);
                        int id=trials++;
                        attempts.println(id+","+target+","+approach+","+follow+","+t.launchX+","+t.keys.size()+","+
                            t.maxX+","+t.aliveMaxX+","+t.minY+","+t.finishX+","+t.finishHp+","+t.finishAmmo+","+
                            t.finishScreen+","+t.crossed+","+t.aliveCrossed+","+t.finish);attempts.flush();
                        if(t.aliveCrossed)crossings.add(t);
                        if(best==null||t.score()>best.score()){best=t;bestId=id;}
                    }
            check(trials==36&&best!=null&&best.aliveMaxX>80,"bounded original-map search made progress");
            driver.replay(best);
            String header="tick,key_mask,screen,x,y,hp,ammo,action,objects,bullets,view_x,view_y,first_shooter_defeated,first_lift_activated";
            trace.println(header);
            for(String row:driver.run.rows)trace.println(row);
            summary.println("trials="+trials);
            summary.println("best_trial="+bestId);
            summary.println("best_launch_x="+best.launchX);
            summary.println("best_ticks="+best.keys.size());
            summary.println("max_x="+best.maxX);
            summary.println("alive_max_x="+best.aliveMaxX);
            summary.println("min_y="+best.minY);
            summary.println("end_hp="+best.finishHp);
            summary.println("end_ammo="+best.finishAmmo);
            summary.println("alive_crossing="+best.aliveCrossed);
            summary.println("finish="+best.finish);
            summary.println("exact_trace_replay=true");
            try(FileOutputStream file=new FileOutputStream(new File(dir,"deterministic-end.png"))){
                check(driver.image.bitmap.compress(Bitmap.CompressFormat.PNG,100,file),"route PNG");
            }

            // Preserve the proven baseline report; search independently from live crossing prefixes.
            // Every branch is regenerated from the original spawn, never a mutable engine snapshot.
            crossings.sort((l,r)->Integer.compare(r.score(),l.score()));
            List<Run> beam=new ArrayList<>();
            for(int i=0;i<Math.min(2,crossings.size());i++){
                Run seed=crossings.get(i);
                for(int offset:new int[]{0,8}){
                    driver.replayPrefix(seed,Math.max(1,seed.firstCrossTick-offset));
                    beam.add(driver.run);
                }
            }
            Run extendedBest=best;
            int branchCount=0;
            branches.println("branch,round,parent_ticks,maneuver,ticks,x,y,hp,ammo,alive_max_x,shooter_defeated,lift_activated,finish,score");
            for(int round=0;round<4&&!beam.isEmpty()&&!extendedBest.finish;round++){
                List<Run> candidates=new ArrayList<>();
                for(Run parent:beam){
                    if(parent.finishHp<=0||parent.finish||parent.keys.size()>=EXTENDED_LIMIT)continue;
                    for(int maneuver=0;maneuver<9;maneuver++){
                        driver.replay(parent);
                        driver.maneuver(maneuver);
                        Run candidate=driver.run;
                        branches.println((branchCount++)+","+round+","+parent.keys.size()+","+maneuver+","+candidate.keys.size()+","+
                            candidate.finishX+","+candidate.finishY+","+candidate.finishHp+","+candidate.finishAmmo+","+
                            candidate.aliveMaxX+","+candidate.firstShooterDefeated+","+candidate.firstLiftActivated+","+
                            candidate.finish+","+candidate.continuationScore());branches.flush();
                        if(candidate.continuationScore()>extendedBest.continuationScore())extendedBest=candidate;
                        if(candidate.finishHp>0&&!candidate.finish&&candidate.keys.size()<EXTENDED_LIMIT)candidates.add(candidate);
                    }
                }
                candidates.sort((l,r)->Integer.compare(r.continuationScore(),l.continuationScore()));
                beam=new ArrayList<>();
                java.util.Set<String> seen=new java.util.HashSet<>();
                for(Run candidate:candidates){
                    String signature=candidate.finishX+":"+candidate.finishY+":"+candidate.finishHp+":"+candidate.finishAmmo+":"+
                        candidate.finishAction+":"+candidate.firstShooterDefeated+":"+candidate.firstLiftActivated;
                    if(seen.add(signature))beam.add(candidate);
                    if(beam.size()==3)break;
                }
            }
            driver.replay(extendedBest);
            extended.println(header);
            for(String row:driver.run.rows)extended.println(row);
            result.println("seed_crossings="+crossings.size());
            result.println("branches="+branchCount);
            result.println("ticks="+extendedBest.keys.size());
            result.println("alive_max_x="+extendedBest.aliveMaxX);
            result.println("end_x="+extendedBest.finishX);
            result.println("end_y="+extendedBest.finishY);
            result.println("end_hp="+extendedBest.finishHp);
            result.println("end_ammo="+extendedBest.finishAmmo);
            result.println("first_shooter_defeated="+extendedBest.firstShooterDefeated);
            result.println("first_lift_activated="+extendedBest.firstLiftActivated);
            result.println("finish="+extendedBest.finish);
            result.println("exact_trace_replay=true");
            try(FileOutputStream file=new FileOutputStream(new File(dir,"continuation-end.png"))){
                check(driver.image.bitmap.compress(Bitmap.CompressFormat.PNG,100,file),"continuation PNG");
            }
            check(!branches.checkError()&&!extended.checkError()&&!result.checkError(),"continuation reports");

            // Preserve the known keypad control route; this independent search can
            // prefer damage to the first enemy even if it temporarily costs progress.
            Run combatBest=extendedBest;
            List<Run> frontier=new ArrayList<>();
            for(int offset:new int[]{0,6,12}){
                driver.replayPrefix(extendedBest,Math.max(1,extendedBest.keys.size()-offset));
                if(driver.run.finishHp>0&&!driver.run.finish)frontier.add(driver.run);
            }
            int combatBranches=0;
            combat.println("branch,round,parent_ticks,maneuver,ticks,x,y,hp,ammo,shooter_hp,shooter_x,shooter_y,shooter_defeated,lift_activated,finish,score");
            for(int round=0;round<4&&!frontier.isEmpty()&&!combatBest.finish;round++){
                List<Run> candidates=new ArrayList<>();
                for(Run seed:frontier){
                    if(seed.keys.size()>=EXTENDED_LIMIT)continue;
                    for(int action=0;action<10;action++){
                        driver.replay(seed);driver.shortCombat(action);
                        Run candidate=driver.run;
                        combat.println((combatBranches++)+","+round+","+seed.keys.size()+","+action+","+candidate.keys.size()+","+
                            candidate.finishX+","+candidate.finishY+","+candidate.finishHp+","+candidate.finishAmmo+","+
                            candidate.shooterHp+","+candidate.shooterX+","+candidate.shooterY+","+candidate.firstShooterDefeated+","+
                            candidate.firstLiftActivated+","+candidate.finish+","+candidate.combatScore());combat.flush();
                        if(candidate.combatScore()>combatBest.combatScore())combatBest=candidate;
                        if(candidate.finishHp>0&&!candidate.finish&&candidate.keys.size()<EXTENDED_LIMIT)candidates.add(candidate);
                    }
                }
                candidates.sort((l,r)->Integer.compare(r.combatScore(),l.combatScore()));
                frontier=new ArrayList<>();
                java.util.Set<String> seen=new java.util.HashSet<>();
                for(Run candidate:candidates){
                    String sig=candidate.finishX+":"+candidate.finishY+":"+candidate.finishHp+":"+candidate.finishAmmo+":"+
                        candidate.finishAction+":"+candidate.shooterHp+":"+candidate.shooterX+":"+candidate.shooterY+":"+
                        candidate.keys.size()+":"+candidate.firstLiftActivated;
                    if(seen.add(sig))frontier.add(candidate);
                    if(frontier.size()==3)break;
                }
            }
            driver.replay(combatBest);
            combatTrace.println(header+",first_shooter_hp,first_shooter_x,first_shooter_y");
            for(String row:driver.run.combatRows)combatTrace.println(row);
            combatSummary.println("combat_branches="+combatBranches);
            combatSummary.println("combat_ticks="+combatBest.keys.size());
            combatSummary.println("combat_initial_shooter_hp="+combatBest.initialShooterHp);
            combatSummary.println("combat_end_shooter_hp="+combatBest.shooterHp);
            combatSummary.println("combat_end_player_hp="+combatBest.finishHp);
            combatSummary.println("combat_end_player_ammo="+combatBest.finishAmmo);
            combatSummary.println("combat_alive_max_x="+combatBest.aliveMaxX);
            combatSummary.println("combat_end_x="+combatBest.finishX);
            combatSummary.println("combat_end_y="+combatBest.finishY);
            combatSummary.println("combat_shooter_defeated="+combatBest.firstShooterDefeated);
            combatSummary.println("combat_lift_activated="+combatBest.firstLiftActivated);
            combatSummary.println("combat_finish="+combatBest.finish);
            combatSummary.println("combat_exact_trace_replay=true");
            check(!combat.checkError()&&!combatTrace.checkError()&&!combatSummary.checkError(),"combat reports");

            // Probe weapon-state transitions in the full original scene instead of
            // expanding the same heuristic search. Reference replay is independent.
            try(PrintWriter full=new PrintWriter(new File(dir,"reference-full-route.csv"),"UTF-8");
                PrintWriter probes=new PrintWriter(new File(dir,"weapon-route-probes.csv"),"UTF-8")){
                FullRouteReference.header(full);
                probes.println("case,ticks,end_x,end_y,hp,ammo,action,shooter_hp,first_ammo_spent_tick,reference_compared,reference_mismatches");
                for(int variant=0;variant<4;variant++){
                    driver.replay(combatBest);
                    if(variant==1){driver.input(0,24);driver.input(FIRE,32);}
                    if(variant==2){driver.input(FIRE,48);}
                    if(variant==3){driver.input(0,12);driver.input(512,8);driver.input(FIRE,32);}
                    Run probe=driver.run;
                    int firstSpent=-1;
                    for(int i=0;i<probe.rows.size();i++){
                        if(Integer.parseInt(probe.rows.get(i).split(",")[6])<5){firstSpent=i+1;break;}
                    }
                    String label=new String[]{"control","settle-fire","hold-fire","crouch-fire"}[variant];
                    int[] comparison=FullRouteReference.run(label,probe.keys,probe.combatRows,full);
                    probes.println(label+","+probe.keys.size()+","+probe.finishX+","+probe.finishY+","+
                        probe.finishHp+","+probe.finishAmmo+","+probe.finishAction+","+probe.shooterHp+","+
                        firstSpent+","+comparison[0]+","+comparison[1]);probes.flush();
                }
                check(!full.checkError()&&!probes.checkError(),"full route reference reports");
            }
            milestone(driver,dir,header);
            check(game.getFrameCount()==0,"detached background worker must not advance");
            check(!attempts.checkError()&&!trace.checkError()&&!summary.checkError(),"deterministic reports");
        }finally{
            LegacyAiClock.clearForTest();
            if(game!=null)game.shutdown();
            singleton.set(null,previous);
            store.saveGameOptions(saved);sound.setBoolean(feedback,soundBefore);
            RuntimeBridge.setActive(active);
        }
    }
}
