package com.dpsmpx.lethalmetal;
import android.app.Activity;
import android.os.Bundle;
import android.graphics.*;
import android.view.*;
import android.widget.*;
import javax.microedition.lcdui.Canvas;

public final class MainActivity extends Activity {
    private GameView view;
    private main.MainMIDlet midlet;
    @Override public void onCreate(Bundle state){
        super.onCreate(state);RuntimeBridge.context=getApplicationContext();RuntimeBridge.activity=this;
        getWindow().getDecorView().setSystemUiVisibility(5894);
        LinearLayout layout=new LinearLayout(this);layout.setOrientation(LinearLayout.HORIZONTAL);layout.setBackgroundColor(Color.BLACK);
        LinearLayout left=column(),right=column();
        layout.addView(left,new LinearLayout.LayoutParams(dp(105),-1));
        view=new GameView();layout.addView(view,new LinearLayout.LayoutParams(0,-1,1));
        layout.addView(right,new LinearLayout.LayoutParams(dp(105),-1));
        button(left,"UP / COVER",50);button(left,"LEFT",52);button(left,"RIGHT",54);button(left,"CROUCH",56);button(left,"USE",48);
        button(right,"JUMP ←",49);button(right,"JUMP →",51);button(right,"FIRE / OK",53);button(right,"ROLL ←",55);button(right,"ROLL →",57);button(right,"MENU", -7);
        setContentView(layout);
        if (!(RuntimeBridge.screen instanceof ui.GameScreen) || !((ui.GameScreen)RuntimeBridge.screen).isRunning()) {
            midlet=new main.MainMIDlet();
            try{midlet.launch();}catch(Exception e){throw new IllegalStateException("Original MIDlet failed",e);}
        }
    }
    private int dp(int n){return Math.round(n*getResources().getDisplayMetrics().density);}
    private LinearLayout column(){LinearLayout l=new LinearLayout(this);l.setOrientation(LinearLayout.VERTICAL);return l;}
    private void button(LinearLayout parent,String name,int code){
        Button b=new Button(this);b.setText(name);b.setTextSize(11);b.setAllCaps(false);
        parent.addView(b,new LinearLayout.LayoutParams(-1,0,1));
        b.setOnTouchListener((v,e)->{int a=e.getActionMasked();if(a==MotionEvent.ACTION_DOWN){send(code,true);return true;}if(a==MotionEvent.ACTION_UP||a==MotionEvent.ACTION_CANCEL){send(code,false);if(a==MotionEvent.ACTION_UP)v.performClick();return true;}return true;});
    }
    private void send(int key,boolean down){Canvas screen=RuntimeBridge.screen;if(screen!=null && RuntimeBridge.isActive())screen.enqueueKey(key,down);}
    private void resetInput(){Canvas screen=RuntimeBridge.screen;if(screen!=null)screen.resetInput();}
    @Override public void onWindowFocusChanged(boolean focused){super.onWindowFocusChanged(focused);if(!focused)resetInput();}
    public void refresh(){if(view!=null)view.postInvalidateOnAnimation();}
    @Override protected void onResume(){super.onResume();RuntimeBridge.setActive(true);}
    @Override protected void onPause(){RuntimeBridge.setActive(false);resetInput();com.nokia.mid.sound.Sound.stopAll();super.onPause();}
    @Override protected void onDestroy(){
        if(RuntimeBridge.activity==this){
            if(isFinishing() && RuntimeBridge.screen instanceof ui.GameScreen){
                ((ui.GameScreen)RuntimeBridge.screen).shutdown();
                RuntimeBridge.screen=null;
            }
            RuntimeBridge.activity=null;
        }
        super.onDestroy();
    }
    @Override public boolean onKeyDown(int key,KeyEvent e){int mapped=map(key);if(mapped!=0){if(e.getRepeatCount()==0)send(mapped,true);return true;}return super.onKeyDown(key,e);}
    @Override public boolean onKeyUp(int key,KeyEvent e){int mapped=map(key);if(mapped!=0){send(mapped,false);return true;}return super.onKeyUp(key,e);}
    private int map(int key){switch(key){case KeyEvent.KEYCODE_DPAD_LEFT:return 52;case KeyEvent.KEYCODE_DPAD_RIGHT:return 54;case KeyEvent.KEYCODE_DPAD_UP:return 50;case KeyEvent.KEYCODE_DPAD_DOWN:return 56;case KeyEvent.KEYCODE_DPAD_CENTER:case KeyEvent.KEYCODE_BUTTON_A:case KeyEvent.KEYCODE_SPACE:return 53;case KeyEvent.KEYCODE_BUTTON_B:return 51;case KeyEvent.KEYCODE_BUTTON_START:case KeyEvent.KEYCODE_BACK:return -7;default:return 0;}}
    private final class GameView extends View {
        private final Paint p=new Paint();private final RectF dst=new RectF();
        GameView(){super(MainActivity.this);p.setFilterBitmap(false);}
        @Override protected void onDraw(android.graphics.Canvas c){c.drawColor(Color.BLACK);Canvas screen=RuntimeBridge.screen;if(screen==null)return;float scale=Math.min(getWidth()/96f,getHeight()/65f);if(scale>=1)scale=(float)Math.floor(scale);float w=96*scale,h=65*scale;dst.set((getWidth()-w)/2,(getHeight()-h)/2,(getWidth()+w)/2,(getHeight()+h)/2);screen.render(c,dst,p);}
    }
}
