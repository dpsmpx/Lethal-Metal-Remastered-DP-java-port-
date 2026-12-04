package com.dpsmpx.lethalmetal;

import android.app.Activity;
import android.app.Instrumentation;
import android.content.Intent;
import android.os.SystemClock;
import settings.Options;
import settings.OptionsStore;
import ui.GameScreen;

/** Real original engine through its public menu/input path, on a fresh test installation. */
final class GameplaySmoke {
    private static void check(boolean ok,String message){if(!ok)throw new AssertionError(message);}
    private static void waitFrames(GameScreen g,int count){
        long target=g.getFrameCount()+count, deadline=SystemClock.elapsedRealtime()+10000;
        while(g.getFrameCount()<target && SystemClock.elapsedRealtime()<deadline){
            check(g.isRunning(),"worker stopped");SystemClock.sleep(25);
        }
        check(g.getFrameCount()>=target,"frame timeout");
    }
    private static void screen(GameScreen g,int expected){
        long deadline=SystemClock.elapsedRealtime()+18000;
        while(g.getPublishedScreen()!=expected && SystemClock.elapsedRealtime()<deadline){
            check(g.isRunning(),"worker stopped waiting for screen "+expected);SystemClock.sleep(25);
        }
        check(g.getPublishedScreen()==expected,"expected screen "+expected+" got "+g.getPublishedScreen());
    }
    private static void tap(Instrumentation ins,Activity activity,GameScreen g,int key){
        ins.runOnMainSync(()->{
            android.view.View v=activity.getWindow().getDecorView().findViewWithTag("key:"+key);
            check(v!=null,"missing touch key "+key);
            long now=SystemClock.uptimeMillis();
            android.view.MotionEvent down=android.view.MotionEvent.obtain(now,now,0,v.getWidth()/2f,v.getHeight()/2f,0);
            android.view.MotionEvent up=android.view.MotionEvent.obtain(now,now+20,1,v.getWidth()/2f,v.getHeight()/2f,0);
            try{check(v.dispatchTouchEvent(down),"touch down");check(v.dispatchTouchEvent(up),"touch up");}
            finally{down.recycle();up.recycle();}
        });
        waitFrames(g,9);
    }
    private static void verifyLayout(Instrumentation ins,Activity activity){
        ins.runOnMainSync(()->{
            android.view.View decor=activity.getWindow().getDecorView();
            android.view.View game=decor.findViewWithTag("game-window"),pad=decor.findViewWithTag("phone-keypad");
            check(activity.getRequestedOrientation()==android.content.pm.ActivityInfo.SCREEN_ORIENTATION_PORTRAIT,"portrait lock");
            check(game!=null&&pad!=null&&game.getHeight()>0&&pad.getHeight()>0,"layout measured");
            int[] g=new int[2],p=new int[2];game.getLocationOnScreen(g);pad.getLocationOnScreen(p);
            check(g[1]+game.getHeight()<=p[1],"keypad must be below game");
            int reserve=Math.round(270*activity.getResources().getDisplayMetrics().density);
            android.view.View spacer=decor.findViewWithTag("control-spacer");
            int expected=KeypadLayout.gameHeight(game.getWidth(),game.getHeight()+pad.getHeight()+spacer.getHeight(),reserve);
            check(game.getHeight()==expected,"adaptive game/keypad split");
            check(game.getHeight()<=(game.getWidth()*65+95)/96,"no unnecessary vertical letterbox");
            for(int code:new int[]{49,50,51,52,53,54,55,56,57,42,48,35,-6,-7}){
                android.view.View key=decor.findViewWithTag("key:"+code);
                check(key!=null&&key.getWidth()>0&&key.getHeight()>0,"visible key "+code);
            }
            for(int r=0;r<3;r++){
                android.view.View a=decor.findViewWithTag("key:"+(49+r*3));
                android.view.View b=decor.findViewWithTag("key:"+(50+r*3));
                android.view.View c=decor.findViewWithTag("key:"+(51+r*3));
                int[] x=new int[2],y=new int[2],z=new int[2];a.getLocationOnScreen(x);b.getLocationOnScreen(y);c.getLocationOnScreen(z);
                check(x[0]<y[0]&&y[0]<z[0]&&x[1]==y[1]&&y[1]==z[1],"numeric keypad order");
            }
        });
    }
    private static void verifyHint(Instrumentation ins,Activity activity,int key,String label){
        ins.runOnMainSync(()->{
            android.view.View v=activity.getWindow().getDecorView().findViewWithTag("key:"+key);
            check(v!=null&&v.getContentDescription().toString().contains(label),
                "key hint "+key+" expected "+label+" actual "+(v==null?"missing":v.getContentDescription()));
        });
    }
    private static void verifyHardwareMap(){
        int[][] cases={
            {android.view.KeyEvent.KEYCODE_W,50},{android.view.KeyEvent.KEYCODE_S,56},
            {android.view.KeyEvent.KEYCODE_A,52},{android.view.KeyEvent.KEYCODE_D,54},
            {android.view.KeyEvent.KEYCODE_Q,49},{android.view.KeyEvent.KEYCODE_E,51},
            {android.view.KeyEvent.KEYCODE_F,53},{android.view.KeyEvent.KEYCODE_R,48},
            {android.view.KeyEvent.KEYCODE_Z,55},{android.view.KeyEvent.KEYCODE_C,57},
            {android.view.KeyEvent.KEYCODE_BUTTON_X,48},{android.view.KeyEvent.KEYCODE_BUTTON_Y,49},
            {android.view.KeyEvent.KEYCODE_BUTTON_B,51},{android.view.KeyEvent.KEYCODE_BUTTON_A,53},
            {android.view.KeyEvent.KEYCODE_BUTTON_L1,55},{android.view.KeyEvent.KEYCODE_BUTTON_R1,57},
            {android.view.KeyEvent.KEYCODE_BUTTON_START,-7},{android.view.KeyEvent.KEYCODE_ESCAPE,-7},
            {android.view.KeyEvent.KEYCODE_VOLUME_UP,0}
        };
        for(int[] c:cases)check(MainActivity.map(c[0])==c[1],"hardware alias "+c[0]);
    }
    private static void checkpoint(){
        OptionsStore s=OptionsStore.getInstance();
        Options old=s.loadGameOptions();
        try{
            s.saveGameOptions(new Options(298,129,(byte)1,false,(byte)1));
            Options actual=s.loadGameOptions();
            check(actual.getX()==298&&actual.getY()==129&&!actual.isNewLevel()&&actual.getSound()==1,"checkpoint roundtrip");
            s.saveGameOptions(new Options(0,0,(byte)1,true,(byte)0));
            actual=s.loadGameOptions();
            check(actual.isNewLevel()&&actual.getX()==0&&actual.getSound()==0,"new-game roundtrip");
        }finally{s.saveGameOptions(old);}
    }
    static void run(Instrumentation instrumentation)throws Exception{
        checkpoint();
        Intent intent=new Intent(Intent.ACTION_MAIN).setClassName(instrumentation.getTargetContext(),"com.dpsmpx.lethalmetal.MainActivity");
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        long bootStart=SystemClock.elapsedRealtime();
        Activity activity=instrumentation.startActivitySync(intent);
        try{
            check(RuntimeBridge.screen instanceof GameScreen,"legacy screen not attached");
            GameScreen game=(GameScreen)RuntimeBridge.screen;
            screen(game,GameScreen.GS_MAIN_MENU);
            long bootMs=SystemClock.elapsedRealtime()-bootStart;
            check(bootMs<6000,"startup must not retain old splash delays: "+bootMs+"ms");
            System.out.println("QA startup_ms="+bootMs);
            waitFrames(game,8);
            verifyLayout(instrumentation,activity);
            final int[] dimensions=new int[2];
            instrumentation.runOnMainSync(()->{
                android.view.View decor=activity.getWindow().getDecorView();
                dimensions[0]=decor.findViewWithTag("game-window").getHeight();
                ((MainActivity)activity).setKeypadPercent(100);
            });
            waitFrames(game,5);
            instrumentation.runOnMainSync(()->{
                android.view.View decor=activity.getWindow().getDecorView();
                check(decor.findViewWithTag("game-window").getHeight()==dimensions[0],"large keypad viewport unchanged");
                dimensions[1]=decor.findViewWithTag("phone-keypad").getHeight();
                ((MainActivity)activity).setKeypadPercent(40);
            });
            waitFrames(game,5);
            instrumentation.runOnMainSync(()->{
                android.view.View decor=activity.getWindow().getDecorView();
                check(decor.findViewWithTag("game-window").getHeight()==dimensions[0],"small keypad viewport unchanged");
                check(decor.findViewWithTag("phone-keypad").getHeight()<=dimensions[1],"keypad never grows when reduced");
                ((MainActivity)activity).setKeypadPercent(KeypadLayout.DEFAULT_PERCENT);
            });
            waitFrames(game,5);
            verifyHardwareMap();
            verifyHint(instrumentation,activity,50,"MENU UP");
            verifyHint(instrumentation,activity,56,"MENU DOWN");
            verifyHint(instrumentation,activity,53,"SELECT");
            AudioFocusScenarios.run(instrumentation);
            RuntimeTimingScenarios.run(instrumentation,activity,game,bootMs);
            RootTouchScenarios.run(instrumentation,activity,game);
            // Verify Test entry and exit without playing through the map.
            Options savedBeforeTest=OptionsStore.getInstance().loadGameOptions();
            tap(instrumentation,activity,game,56);
            tap(instrumentation,activity,game,53);screen(game,GameScreen.GS_GAME);
            check(game.isPublishedTestMode(),"Test directly after New Game");
            verifyHint(instrumentation,activity,50,"FLY UP");
            verifyHint(instrumentation,activity,54,"FLY RIGHT");
            tap(instrumentation,activity,game,-7);screen(game,GameScreen.GS_PAUSE_MENU);
            tap(instrumentation,activity,game,56);tap(instrumentation,activity,game,56);
            tap(instrumentation,activity,game,53);screen(game,GameScreen.GS_MAIN_MENU);
            check(!game.isPublishedTestMode(),"Test mode ends on main menu");
            Options afterTest=OptionsStore.getInstance().loadGameOptions();
            check(savedBeforeTest.getX()==afterTest.getX()&&savedBeforeTest.getY()==afterTest.getY()
                &&savedBeforeTest.isNewLevel()==afterTest.isNewLevel()
                &&savedBeforeTest.getLevelNo()==afterTest.getLevelNo(),"Test does not overwrite ordinary save");
            tap(instrumentation,activity,game,50); // return cursor to New Game
            // Options, help and credits via the original menu state machine.
            tap(instrumentation,activity,game,56);tap(instrumentation,activity,game,56);tap(instrumentation,activity,game,56);tap(instrumentation,activity,game,53);screen(game,GameScreen.GS_OPTIONS_MENU);
            tap(instrumentation,activity,game,56);tap(instrumentation,activity,game,53);screen(game,GameScreen.GS_MAIN_MENU);
            tap(instrumentation,activity,game,56);tap(instrumentation,activity,game,53);screen(game,GameScreen.GS_HELP);
            tap(instrumentation,activity,game,53);screen(game,GameScreen.GS_MAIN_MENU);
            tap(instrumentation,activity,game,56);tap(instrumentation,activity,game,53);screen(game,GameScreen.GS_CREDITS);
            tap(instrumentation,activity,game,53);screen(game,GameScreen.GS_MAIN_MENU);
            tap(instrumentation,activity,game,56);tap(instrumentation,activity,game,56);tap(instrumentation,activity,game,53);screen(game,GameScreen.GS_GAME);
            check(game.hasLoadedPlayer(),"map did not initialize player");
            waitFrames(game,4);
            verifyHint(instrumentation,activity,53,"FIRE");
            verifyHint(instrumentation,activity,-7,"PAUSE");
            FrameTimingScenarios.run(game);
            MemoryPressureScenarios.run(instrumentation,activity,game);
            tap(instrumentation,activity,game,-7);screen(game,GameScreen.GS_PAUSE_MENU);
            verifyHint(instrumentation,activity,53,"SELECT");
            verifyHint(instrumentation,activity,56,"MENU DOWN");
            tap(instrumentation,activity,game,53);screen(game,GameScreen.GS_GAME);
            // Exercise real map triggers while the game worker is quiescent.
            StoryScenarios.run(instrumentation,activity,game);
            // Brief local input smoke only: no route search or automated playthrough.
            long startPosition=game.getPublishedPosition();
            long down=SystemClock.uptimeMillis();
            SessionReplay.event(instrumentation,activity,54,android.view.MotionEvent.ACTION_DOWN,down);
            try{waitFrames(game,8);}
            finally{SessionReplay.event(instrumentation,activity,54,android.view.MotionEvent.ACTION_UP,down);}
            check(game.getPublishedPosition()!=startPosition,"short local movement");
            check(game.isRunning(),"game stopped on input");
            System.out.println("PASS: checkpoint, boot, options, help, credits, new game, pause/resume and input");
        }finally{
            instrumentation.runOnMainSync(activity::finish);
        }
    }
}
