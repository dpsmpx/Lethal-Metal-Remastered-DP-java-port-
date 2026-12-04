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
    private static final int LIMIT=220;
    private static void check(boolean ok,String name){if(!ok)throw new AssertionError(name);}
    private static Method method(String name,Class<?> arg)throws Exception{
        Method m=GameScreen.class.getDeclaredMethod(name,arg);m.setAccessible(true);return m;
    }
    private static final class Run {
        final List<Integer> keys=new ArrayList<>();
        final List<String> rows=new ArrayList<>();
        int maxX,minY=400,launchX,aliveMaxX,finishX,finishHp,finishAmmo,finishScreen;
        boolean crossed,aliveCrossed,finish;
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
            check(map!=null&&map.mPlayer!=null&&map.mObjectManager.GetCount()==27,"fresh complete map");
            check(x()<80&&y()>300&&p().GetHP()==3&&p().mAmmo==5,"original spawn and inventory");
            sample();
        }
        void sample()throws Exception{
            int s=screen(),x=x(),y=y(),hp=p().GetHP();
            run.maxX=Math.max(run.maxX,x);run.minY=Math.min(run.minY,y);
            if(hp>0&&(s==GameScreen.GS_GAME||s==GameScreen.GS_TEXT||s==GameScreen.GS_ENDLEVEL)){
                run.aliveMaxX=Math.max(run.aliveMaxX,x);
                if(x>207)run.aliveCrossed=true;
            }
            run.crossed|=x>207;
            run.finish|=s==GameScreen.GS_ENDLEVEL;
            run.finishX=x;run.finishHp=hp;run.finishAmmo=p().mAmmo;run.finishScreen=s;
        }
        void tick(int key)throws Exception{
            check(run.keys.size()<LIMIT,"route tick budget");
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
                ","+map.GetViewX()+","+map.GetViewY());
        }
        boolean canStep()throws Exception{return live()&&run.keys.size()<LIMIT;}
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
        void replay(Run expected)throws Exception{
            reset();
            for(int i=0;i<expected.keys.size();i++){
                tick(expected.keys.get(i));
                check(run.rows.get(i).equals(expected.rows.get(i)),"route replay divergence at tick "+i+
                    " expected="+expected.rows.get(i)+" actual="+run.rows.get(i));
            }
            check(run.maxX==expected.maxX&&run.aliveMaxX==expected.aliveMaxX&&run.finish==expected.finish,
                "route replay summary");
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
            PrintWriter summary=new PrintWriter(new File(dir,"deterministic-summary.txt"),"UTF-8")){
            RuntimeBridge.setActive(false);
            sound.setBoolean(feedback,false);
            Constructor<GameScreen> c=GameScreen.class.getDeclaredConstructor();c.setAccessible(true);
            game=c.newInstance();
            // Keep running=true so original trigger callbacks resolve the same parked screen.
            singleton.set(null,game);
            Driver driver=new Driver(game);
            attempts.println("trial,target_x,approach,follow,launch_x,ticks,max_x,alive_max_x,min_y,end_x,hp,ammo,screen,crossed,alive_crossed,finish");
            Run best=null;int trials=0,bestId=-1;
            for(int target:new int[]{136,144,152,160,168,176})
                for(int approach=0;approach<3;approach++)
                    for(int follow=0;follow<2;follow++){
                        Run t=driver.trial(target,approach,follow);
                        int id=trials++;
                        attempts.println(id+","+target+","+approach+","+follow+","+t.launchX+","+t.keys.size()+","+
                            t.maxX+","+t.aliveMaxX+","+t.minY+","+t.finishX+","+t.finishHp+","+t.finishAmmo+","+
                            t.finishScreen+","+t.crossed+","+t.aliveCrossed+","+t.finish);attempts.flush();
                        if(best==null||t.score()>best.score()){best=t;bestId=id;}
                    }
            check(trials==36&&best!=null&&best.aliveMaxX>80,"bounded original-map search made progress");
            driver.replay(best);
            trace.println("tick,key_mask,screen,x,y,hp,ammo,action,objects,bullets,view_x,view_y");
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
