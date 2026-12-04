package com.dpsmpx.lethalmetal;

import android.app.Activity;
import android.app.Instrumentation;
import android.os.SystemClock;
import android.view.MotionEvent;
import java.io.File;
import java.io.PrintWriter;
import ui.GameScreen;

/** Bounded navigation experiment. All game changes happen through the real keypad. */
final class RouteProbe {
    private static void check(boolean ok,String name){if(!ok)throw new AssertionError(name);}
    private static int x(GameScreen game){return (int)(game.getPublishedPosition()>>32);}
    private static int y(GameScreen game){return (int)game.getPublishedPosition();}
    private static void hold(Instrumentation ins,Activity activity,GameScreen game,int key,int ticks){
        long down=SystemClock.uptimeMillis();
        SessionReplay.event(ins,activity,key,MotionEvent.ACTION_DOWN,down);
        try{SessionReplay.frames(game,ticks);}
        finally{SessionReplay.event(ins,activity,key,MotionEvent.ACTION_UP,down);}
        SessionReplay.frames(game,2);
    }
    private static void tap(Instrumentation ins,Activity activity,GameScreen game,int key){
        hold(ins,activity,game,key,1);
    }
    private static boolean normalize(Instrumentation ins,Activity activity,GameScreen game){
        if(game.getPublishedScreen()==GameScreen.GS_TEXT)tap(ins,activity,game,53);
        return game.getPublishedScreen()==GameScreen.GS_GAME;
    }
    private static void freshGame(Instrumentation ins,Activity activity,GameScreen game){
        // Start a new game through the actual pause/menu UI. No checkpoint or position writes.
        if(game.getPublishedScreen()==GameScreen.GS_TEXT)tap(ins,activity,game,53);
        if(game.getPublishedScreen()==GameScreen.GS_ENDGAME_DEATH||game.getPublishedScreen()==GameScreen.GS_ENDLEVEL)
            tap(ins,activity,game,53);
        check(game.getPublishedScreen()==GameScreen.GS_GAME,"route precondition");
        tap(ins,activity,game,-7);
        check(game.getPublishedScreen()==GameScreen.GS_PAUSE_MENU,"route pause");
        tap(ins,activity,game,56);tap(ins,activity,game,56);tap(ins,activity,game,53);
        check(game.getPublishedScreen()==GameScreen.GS_MAIN_MENU,"route main menu");
        tap(ins,activity,game,53);
        check(game.getPublishedScreen()==GameScreen.GS_GAME,"route new game");
        SessionReplay.frames(game,5);
        check(game.getPublishedPosition()!=Long.MIN_VALUE,"route position");
        check(x(game)<80&&y(game)>300,"route begins in original lower corridor");
        check((game.getPublishedStats()>>16)==3&&(game.getPublishedStats()&65535)==5,"fresh health and ammunition");
    }
    static void run(Instrumentation ins,Activity activity,GameScreen game)throws Exception{
        File dir=new File(ins.getTargetContext().getFilesDir(),"qa-session");
        check(dir.isDirectory()||dir.mkdirs(),"route QA directory");
        freshGame(ins,activity,game);
        KeypadRouteReplay.run(ins,activity,game,dir);
        freshGame(ins,activity,game);
        int startX=x(game),maxX=startX,minY=y(game),stage=0,stalls=0;
        int obstacleAttempts=0;boolean obstaclePassed=false,everCrossed=false;
        int aliveCrossings=0;
        boolean moved=false,finished=false;
        String status="budget_exhausted";
        try(PrintWriter out=new PrintWriter(new File(dir,"route.csv"),"UTF-8");
            PrintWriter summary=new PrintWriter(new File(dir,"route-summary.txt"),"UTF-8");
            PrintWriter attempts=new PrintWriter(new File(dir,"route-attempts.csv"),"UTF-8")){
            out.println("elapsed_ms,stage,key,frame,screen,x,y,hp,ammo,action");
            attempts.println("attempt,goal_x,fire_before,crossed,alive,max_x,end_x,end_y,hp,ammo,screen");
            SessionReplay.record(out,game,"spawn",0);
            SessionReplay.shot(ins,dir,"route-start.png");
            // The previous run stopped at x=184 before the tile at x=192,y=352.
            int[] launchX={176,168,176,168};
            for(int attempt=0;attempt<launchX.length&&!obstaclePassed;attempt++){
                if(attempt>0)freshGame(ins,activity,game);
                SessionReplay.record(out,game,"spawn_"+attempt,0);
                if(!normalize(ins,activity,game))break;
                int attemptMax=x(game);
                boolean crossed=false,fireBefore=attempt>=2;
                int goal=launchX[attempt];
                for(int n=0;n<20&&normalize(ins,activity,game)&&Math.abs(x(game)-goal)>8;n++){
                    hold(ins,activity,game,x(game)<goal?54:52,Math.min(8,Math.max(2,Math.abs(x(game)-goal)/5)));
                    SessionReplay.record(out,game,"approach_"+attempt,0);
                    maxX=Math.max(maxX,x(game));minY=Math.min(minY,y(game));
                    attemptMax=Math.max(attemptMax,x(game));
                    if(x(game)>207){crossed=true;break;}
                }
                if(crossed||!normalize(ins,activity,game)){
                    everCrossed|=crossed;
                    obstaclePassed=crossed&&game.getPublishedScreen()==GameScreen.GS_GAME&&(game.getPublishedStats()>>16)>0;
                    if(obstaclePassed)aliveCrossings++;
                    attempts.println(attempt+","+goal+","+fireBefore+","+crossed+","+obstaclePassed+","+attemptMax+","+x(game)+","+y(game)+","+(game.getPublishedStats()>>16)+","+(game.getPublishedStats()&65535)+","+game.getPublishedScreen());
                    attempts.flush();continue;
                }
                SessionReplay.frames(game,12);
                SessionReplay.record(out,game,"settled_"+attempt,0);
                if(!normalize(ins,activity,game))break;
                obstacleAttempts++;
                // Face right and ready the weapon before exposing the player to the shooter.
                // The original weapon state machine handles drawing/reload/ammo.
                if((game.getPublishedAction()==1||game.getPublishedAction()==77)&&x(game)<192)
                    hold(ins,activity,game,54,1);
                if(fireBefore&&normalize(ins,activity,game)&&x(game)>=145&&x(game)<=192){
                    hold(ins,activity,game,53,8);
                    SessionReplay.record(out,game,"cover_fire_"+attempt,53);
                    SessionReplay.frames(game,6);
                }
                if(!normalize(ins,activity,game))break;
                long down=SystemClock.uptimeMillis();
                SessionReplay.event(ins,activity,51,MotionEvent.ACTION_DOWN,down);
                try{
                    for(int j=0;j<8;j++){
                        SessionReplay.frames(game,4);
                        SessionReplay.record(out,game,"jump_"+attempt,51);
                        maxX=Math.max(maxX,x(game));minY=Math.min(minY,y(game));
                        attemptMax=Math.max(attemptMax,x(game));
                        if(x(game)>207){crossed=true;break;}
                        if(game.getPublishedScreen()!=GameScreen.GS_GAME)break;
                    }
                }finally{SessionReplay.event(ins,activity,51,MotionEvent.ACTION_UP,down);}
                // Do not immediately rush into the enemy on the far side.
                SessionReplay.frames(game,2);
                if(crossed&&normalize(ins,activity,game)){
                    hold(ins,activity,game,53,12);
                    SessionReplay.record(out,game,"after_jump_fire_"+attempt,53);
                }
                if(normalize(ins,activity,game)&&!crossed){
                    hold(ins,activity,game,54,18);
                    SessionReplay.record(out,game,"edge_climb_"+attempt,54);
                    maxX=Math.max(maxX,x(game));minY=Math.min(minY,y(game));
                    crossed=x(game)>207;
                }
                // Include terminal/death coordinates: the previous summary missed the final sample.
                attemptMax=Math.max(attemptMax,x(game));
                maxX=Math.max(maxX,x(game));minY=Math.min(minY,y(game));
                crossed|=attemptMax>207;
                everCrossed|=crossed;
                obstaclePassed=crossed&&normalize(ins,activity,game)&&(game.getPublishedStats()>>16)>0;
                if(obstaclePassed)aliveCrossings++;
                SessionReplay.record(out,game,"attempt_end_"+attempt,0);
                attempts.println(attempt+","+goal+","+fireBefore+","+crossed+","+obstaclePassed+","+attemptMax+","+x(game)+","+y(game)+","+(game.getPublishedStats()>>16)+","+(game.getPublishedStats()&65535)+","+game.getPublishedScreen());
                attempts.flush();
                SessionReplay.shot(ins,dir,"route-jump-"+attempt+".png");
            }
            moved=maxX>=startX+8;
            if(obstaclePassed)stage=1;
            // First terminal at (349,340), lift 2 at (304,271).
            // Subsequent waypoints are explicitly exploratory, not a proven walkthrough.
            int[][] targets={{130,340},{285,340},{349,340},{316,340},{316,270},{354,240},{354,190},{298,129},{335,32}};
            for(int step=0;step<32&&obstaclePassed;step++){
                if(game.getPublishedScreen()==GameScreen.GS_ENDLEVEL){finished=true;status="finish";break;}
                if(!normalize(ins,activity,game)){status="screen_"+game.getPublishedScreen();break;}
                int px=x(game),py=y(game);
                maxX=Math.max(maxX,px);minY=Math.min(minY,py);
                if(stage<targets.length&&Math.abs(px-targets[stage][0])<=19&&Math.abs(py-targets[stage][1])<=32){
                    SessionReplay.record(out,game,"waypoint_"+stage,0);
                    stage++;stalls=0;
                    if(stage>=targets.length){status="waypoints_reached_without_finish";break;}
                }
                int tx=targets[stage][0],ty=targets[stage][1];
                int key,ticks;
                if(stage==1&&px>=208&&px<252&&((game.getPublishedStats()&65535)>0)&&step%3==0){key=53;ticks=10;}
                else if(stage==3&&stalls==0){key=53;ticks=2;}
                else if(stage==4&&Math.abs(px-tx)<=24){key=50;ticks=12;}
                else if(Math.abs(px-tx)<=12&&py>ty+16){key=50;ticks=10;}
                else if(stalls>=3){key=px<=tx?51:49;ticks=10;}
                else if(stalls==2){key=53;ticks=5;}
                else{key=px<tx?54:52;ticks=8;}
                hold(ins,activity,game,key,ticks);
                int nx=x(game),ny=y(game);
                SessionReplay.record(out,game,"target_"+stage,key);
                if(Math.abs(nx-px)+Math.abs(ny-py)<3)stalls++;
                else{stalls=0;moved=true;}
                maxX=Math.max(maxX,nx);minY=Math.min(minY,ny);
                if(step%12==11)SessionReplay.shot(ins,dir,"route-step-"+(step+1)+".png");
            }
            if(game.getPublishedScreen()==GameScreen.GS_ENDLEVEL){finished=true;status="finish";}
            else if(!obstaclePassed)status=everCrossed?"crossed_but_not_alive":"first_obstacle_not_cleared";
            else if(game.getPublishedScreen()==GameScreen.GS_ENDGAME_DEATH)status="death_after_obstacle";
            maxX=Math.max(maxX,x(game));minY=Math.min(minY,y(game));
            SessionReplay.record(out,game,"end",0);
            SessionReplay.shot(ins,dir,"route-end.png");
            summary.println("status="+status);
            summary.println("waypoints_reached="+stage+"/"+targets.length);
            summary.println("max_x="+maxX);
            summary.println("min_y="+minY);
            summary.println("obstacle_attempts="+obstacleAttempts);
            summary.println("obstacle_passed="+obstaclePassed);
            summary.println("ever_crossed="+everCrossed);
            summary.println("alive_crossings="+aliveCrossings);
            summary.println("end_hp="+(game.getPublishedStats()>>16));
            summary.println("end_ammo="+(game.getPublishedStats()&65535));
            summary.println("finish="+finished);
            summary.println("movement="+moved);
            out.flush();summary.flush();
            check(!out.checkError()&&!summary.checkError()&&!attempts.checkError(),"route reports");
            check(game.isRunning(),"route worker alive");
            check(moved&&maxX>=startX+8,"route must make real forward progress");
            System.out.println("QA route: "+status+", waypoints="+stage+", max_x="+maxX+", min_y="+minY+", finish="+finished);
        }
    }
}
