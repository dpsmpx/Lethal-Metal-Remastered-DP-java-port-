package com.dpsmpx.lethalmetal;

import android.app.Activity;
import android.app.Instrumentation;
import android.os.SystemClock;
import android.view.MotionEvent;
import android.view.View;
import ui.GameScreen;

/** Exercise Android's actual view-tree dispatch, rather than calling a key view directly. */
final class RootTouchScenarios {
    private static void check(boolean ok,String name){if(!ok)throw new AssertionError(name);}
    private static void send(Instrumentation ins,Activity a,int code,int action,long down,boolean outside){
        ins.runOnMainSync(()->{
            View root=a.getWindow().getDecorView(),key=root.findViewWithTag("key:"+code);
            check(key!=null,"missing root key");
            int[] rp=new int[2],kp=new int[2];root.getLocationOnScreen(rp);key.getLocationOnScreen(kp);
            float x=kp[0]-rp[0]+key.getWidth()/2f,y=kp[1]-rp[1]+key.getHeight()/2f;
            if(outside){x=1;y=1;}
            MotionEvent event=MotionEvent.obtain(down,SystemClock.uptimeMillis(),action,x,y,0);
            try{check(root.dispatchTouchEvent(event),"root touch "+code+" action "+action);}
            finally{event.recycle();}
        });
    }
    private static void tap(Instrumentation ins,Activity a,GameScreen game,int code){
        long down=SystemClock.uptimeMillis();
        send(ins,a,code,MotionEvent.ACTION_DOWN,down,false);
        send(ins,a,code,MotionEvent.ACTION_UP,down,false);
        SessionReplay.frames(game,4);
    }
    private static void pressed(Instrumentation ins,Activity a,int code,boolean expected){
        ins.runOnMainSync(()->{
            View key=a.getWindow().getDecorView().findViewWithTag("key:"+code);
            check(key!=null&&key.isPressed()==expected,"key visual state "+code);
        });
    }
    private static void hardware(Instrumentation ins,Activity a,int code,int action){
        ins.runOnMainSync(()->{
            android.view.KeyEvent e=new android.view.KeyEvent(action,code);
            check(a.dispatchKeyEvent(e),"mapped hardware event "+code);
        });
    }
    private static void stick(Instrumentation ins,Activity a,float x,float y,float hatY){
        ins.runOnMainSync(()->{
            MotionEvent.PointerProperties prop=new MotionEvent.PointerProperties();
            prop.id=0;prop.toolType=MotionEvent.TOOL_TYPE_UNKNOWN;
            MotionEvent.PointerCoords coords=new MotionEvent.PointerCoords();
            coords.setAxisValue(MotionEvent.AXIS_X,x);coords.setAxisValue(MotionEvent.AXIS_Y,y);
            coords.setAxisValue(MotionEvent.AXIS_HAT_Y,hatY);
            long now=SystemClock.uptimeMillis();
            MotionEvent e=MotionEvent.obtain(now,now,MotionEvent.ACTION_MOVE,1,
                new MotionEvent.PointerProperties[]{prop},new MotionEvent.PointerCoords[]{coords},
                0,0,1,1,-1,0,android.view.InputDevice.SOURCE_JOYSTICK,0);
            try{check(a.dispatchGenericMotionEvent(e),"joystick dispatch");}finally{e.recycle();}
        });
    }
    private static void cursor(GameScreen game,int expected,String name){
        try{check(((Number)ReferenceObjectScenarios.get(game,"mCurrentMainMenuOption")).intValue()==expected,name);}
        catch(Exception e){throw new AssertionError(e);}
    }
    static void run(Instrumentation ins,Activity a,GameScreen game){
        check(game.getPublishedScreen()==GameScreen.GS_MAIN_MENU,"root test starts in main menu");
        long down=SystemClock.uptimeMillis();
        send(ins,a,56,MotionEvent.ACTION_DOWN,down,false);
        pressed(ins,a,56,true);
        SessionReplay.frames(game,3);
        send(ins,a,56,MotionEvent.ACTION_MOVE,down,true);
        pressed(ins,a,56,false);
        send(ins,a,56,MotionEvent.ACTION_UP,down,true);
        SessionReplay.frames(game,3);
        // First down was processed once; two more select Options.
        tap(ins,a,game,56);tap(ins,a,game,56);tap(ins,a,game,53);
        check(game.getPublishedScreen()==GameScreen.GS_OPTIONS_MENU,"root dispatch options entry");
        down=SystemClock.uptimeMillis();
        send(ins,a,56,MotionEvent.ACTION_DOWN,down,false);
        pressed(ins,a,56,true);
        SessionReplay.frames(game,3);
        send(ins,a,56,MotionEvent.ACTION_CANCEL,down,false);
        pressed(ins,a,56,false);
        SessionReplay.frames(game,3);
        tap(ins,a,game,53);
        check(game.getPublishedScreen()==GameScreen.GS_MAIN_MENU,"cancel must not latch down key");
        tap(ins,a,game,50);tap(ins,a,game,50);tap(ins,a,game,50);
        check(game.getPublishedScreen()==GameScreen.GS_MAIN_MENU,"main menu restored");
        // A hardware direction interrupts an actual touch hold even if a keypad view has focus.
        down=SystemClock.uptimeMillis();
        send(ins,a,56,MotionEvent.ACTION_DOWN,down,false);
        pressed(ins,a,56,true);SessionReplay.frames(game,3);
        hardware(ins,a,android.view.KeyEvent.KEYCODE_DPAD_UP,android.view.KeyEvent.ACTION_DOWN);
        pressed(ins,a,56,false);SessionReplay.frames(game,3);
        send(ins,a,56,MotionEvent.ACTION_UP,down,false);
        hardware(ins,a,android.view.KeyEvent.KEYCODE_DPAD_UP,android.view.KeyEvent.ACTION_UP);
        SessionReplay.frames(game,3);
        // Original main-menu cursor returned to New Game; stale release did not introduce another press.
        try{
            check(((Number)ReferenceObjectScenarios.get(game,"mCurrentMainMenuOption")).intValue()==0,"mixed input menu cursor");
        }catch(Exception e){throw new AssertionError(e);}
        // Slide from DOWN to UP without lifting a finger; one menu step each.
        down=SystemClock.uptimeMillis();
        send(ins,a,56,MotionEvent.ACTION_DOWN,down,false);
        SessionReplay.frames(game,3);pressed(ins,a,56,true);
        send(ins,a,50,MotionEvent.ACTION_MOVE,down,false);
        pressed(ins,a,56,false);pressed(ins,a,50,true);
        SessionReplay.frames(game,3);
        send(ins,a,50,MotionEvent.ACTION_UP,down,false);
        pressed(ins,a,50,false);
        SessionReplay.frames(game,3);
        try{
            check(((Number)ReferenceObjectScenarios.get(game,"mCurrentMainMenuOption")).intValue()==0,"slide down/up menu cursor");
        }catch(Exception e){throw new AssertionError(e);}
        // A gesture can leave the keypad and return without a second ACTION_DOWN.
        down=SystemClock.uptimeMillis();
        send(ins,a,56,MotionEvent.ACTION_DOWN,down,false);
        SessionReplay.frames(game,3);
        send(ins,a,56,MotionEvent.ACTION_MOVE,down,true);pressed(ins,a,56,false);
        send(ins,a,50,MotionEvent.ACTION_MOVE,down,false);pressed(ins,a,50,true);
        SessionReplay.frames(game,3);
        send(ins,a,50,MotionEvent.ACTION_CANCEL,down,false);pressed(ins,a,50,false);
        try{
            check(((Number)ReferenceObjectScenarios.get(game,"mCurrentMainMenuOption")).intValue()==0,"slide re-entry cursor");
        }catch(Exception e){throw new AssertionError(e);}
        stick(ins,a,0,.2f,0);SessionReplay.frames(game,3);cursor(game,0,"drift ignored");
        stick(ins,a,0,.9f,0);SessionReplay.frames(game,3);cursor(game,1,"analog down");
        stick(ins,a,0,.8f,0);SessionReplay.frames(game,3);cursor(game,1,"analog hold no repeat");
        hardware(ins,a,android.view.KeyEvent.KEYCODE_DPAD_UP,android.view.KeyEvent.ACTION_DOWN);
        SessionReplay.frames(game,3);cursor(game,0,"digital overrides stick");
        stick(ins,a,0,.9f,0);SessionReplay.frames(game,3);cursor(game,0,"unchanged stick cannot steal");
        stick(ins,a,0,0,0);
        hardware(ins,a,android.view.KeyEvent.KEYCODE_DPAD_UP,android.view.KeyEvent.ACTION_UP);
        stick(ins,a,0,0,1);SessionReplay.frames(game,3);cursor(game,1,"hat down");
        stick(ins,a,0,0,-1);SessionReplay.frames(game,3);cursor(game,0,"hat reversal");
        stick(ins,a,0,0,0);SessionReplay.frames(game,3);
        System.out.println("PASS: root touch, slide, cancel, digital and analog/hat menu navigation");
    }
}
