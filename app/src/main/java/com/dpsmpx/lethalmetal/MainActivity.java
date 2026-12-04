package com.dpsmpx.lethalmetal;

import android.app.Activity;
import android.os.Bundle;
import android.hardware.input.InputManager;
import java.util.HashMap;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.StateListDrawable;
import android.view.*;
import android.widget.*;
import java.util.ArrayList;
import javax.microedition.lcdui.Canvas;

public final class MainActivity extends Activity {
    private GameView view;
    private TouchKeypad keypad;
    private GameLayout gameLayout;
    private int keypadPercent=KeypadLayout.DEFAULT_PERCENT;
    private main.MainMIDlet midlet;
    private final ArrayList<PhoneKey> keys=new ArrayList<>();
    private PhoneKey activeKey;
    private final HashMap<Integer,AnalogDirection> sticks=new HashMap<>();
    private InputManager inputManager;
    private final InputManager.InputDeviceListener deviceListener=new InputManager.InputDeviceListener(){
        @Override public void onInputDeviceAdded(int id){}
        @Override public void onInputDeviceChanged(int id){releaseDevice(id);}
        @Override public void onInputDeviceRemoved(int id){releaseDevice(id);}
    };
    private int shownScreen=Integer.MIN_VALUE;
    private boolean shownTestMode;
    private UseHint shownUseHint=UseHint.NONE;
    private final SingleKeyInput input=new SingleKeyInput(this::send);
    private static final int PANEL=0xff171b21, KEY=0xff303842, TEXT=0xfff0f3f6, ACCENT=0xffb1d5b5;
    @Override public void onCreate(Bundle state){
        super.onCreate(state);RuntimeBridge.context=getApplicationContext();RuntimeBridge.activity=this;
        immersive();
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        setVolumeControlStream(android.media.AudioManager.STREAM_MUSIC);
        keypadPercent=Math.max(40,Math.min(100,getPreferences(MODE_PRIVATE).getInt("keypad_percent",KeypadLayout.DEFAULT_PERCENT)));
        GameLayout layout=gameLayout=new GameLayout();
        layout.setOrientation(LinearLayout.VERTICAL);layout.setBackgroundColor(PANEL);
        layout.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
        layout.setPadding(dp(6),dp(6),dp(6),dp(8));
        // Respect display cutouts and system bars even when target SDK enforces edge-to-edge.
        layout.setOnApplyWindowInsetsListener((v,insets)->{
            int l=insets.getSystemWindowInsetLeft(),t=insets.getSystemWindowInsetTop();
            int r=insets.getSystemWindowInsetRight(),b=insets.getSystemWindowInsetBottom();
            if(android.os.Build.VERSION.SDK_INT>=28&&insets.getDisplayCutout()!=null){
                android.view.DisplayCutout c=insets.getDisplayCutout();
                l=Math.max(l,c.getSafeInsetLeft());t=Math.max(t,c.getSafeInsetTop());
                r=Math.max(r,c.getSafeInsetRight());b=Math.max(b,c.getSafeInsetBottom());
            }
            v.setPadding(dp(6)+l,dp(6)+t,dp(6)+r,dp(8)+b);
            return insets;
        });
        view=new GameView();view.setTag("game-window");
        layout.addView(view,new LinearLayout.LayoutParams(-1,0,44));
        FrameLayout panel=new FrameLayout(this);
        panel.setTag("control-spacer");
        panel.addView(new IndustrialPanel(),new FrameLayout.LayoutParams(-1,-1));
        Button adjust=new Button(this);adjust.setText("KEYPAD SIZE");adjust.setTextSize(12);
        adjust.setTag("keypad-size");adjust.setContentDescription("Adjust keypad size");
        FrameLayout.LayoutParams adjustParams=new FrameLayout.LayoutParams(-2,-2,Gravity.BOTTOM|Gravity.CENTER_HORIZONTAL);
        panel.addView(adjust,adjustParams);adjust.setOnClickListener(v->showKeypadSize());
        layout.addView(panel,new LinearLayout.LayoutParams(-1,0));
        keypad=new TouchKeypad();keypad.setTag("phone-keypad");
        keypad.setOrientation(LinearLayout.VERTICAL);
        layout.addView(keypad,new LinearLayout.LayoutParams(-1,0,56));
        LinearLayout soft=row(keypad,0.8f);
        addKey(soft,"—","LEFT SOFT",-6,1);
        addKey(soft,"MENU","PAUSE / OK",-7,1);
        row3(keypad, "1","JUMP ◀",49, "2","UP / COVER",50, "3","JUMP ▶",51);
        row3(keypad, "4","◀ LEFT",52, "5","FIRE / OK",53, "6","RIGHT ▶",54);
        row3(keypad, "7","ROLL ◀",55, "8","DOWN / CROUCH",56, "9","ROLL ▶",57);
        row3(keypad, "*","",42, "0","USE / PICKUP",48, "#","",35);
        setContentView(layout);layout.requestApplyInsets();
        inputManager=(InputManager)getSystemService(INPUT_SERVICE);
        if(inputManager!=null)inputManager.registerInputDeviceListener(deviceListener,new android.os.Handler(getMainLooper()));
        if (!(RuntimeBridge.screen instanceof ui.GameScreen) || !((ui.GameScreen)RuntimeBridge.screen).isRunning()) {
            midlet=new main.MainMIDlet();
            try{midlet.launch();}catch(Exception e){throw new IllegalStateException("Original MIDlet failed",e);}
        }
    }
    private void immersive(){getWindow().getDecorView().setSystemUiVisibility(5894);}
    void setKeypadPercent(int percent){
        keypadPercent=Math.max(40,Math.min(100,percent));
        getPreferences(MODE_PRIVATE).edit().putInt("keypad_percent",keypadPercent).apply();
        resetInput();gameLayout.requestLayout();
    }
    private void showKeypadSize(){
        LinearLayout content=new LinearLayout(this);content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(dp(20),dp(12),dp(20),dp(12));
        TextView value=new TextView(this);value.setText("Keypad size: "+keypadPercent+"%");
        SeekBar slider=new SeekBar(this);slider.setMax(60);slider.setProgress(keypadPercent-40);
        content.addView(value);content.addView(slider);
        slider.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){
            public void onProgressChanged(SeekBar s,int progress,boolean user){value.setText("Keypad size: "+(40+progress)+"%");}
            public void onStartTrackingTouch(SeekBar s){}
            public void onStopTrackingTouch(SeekBar s){}
        });
        new android.app.AlertDialog.Builder(this).setTitle("Touch controls").setView(content)
            .setPositiveButton("Apply",(d,w)->setKeypadPercent(40+slider.getProgress()))
            .setNeutralButton("Default",(d,w)->setKeypadPercent(KeypadLayout.DEFAULT_PERCENT))
            .setNegativeButton("Cancel",null).show();
    }
    private final class IndustrialPanel extends View {
        private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
        IndustrialPanel(){super(MainActivity.this);setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);}
        @Override protected void onDraw(android.graphics.Canvas c){
            float w=getWidth(),h=getHeight();c.drawColor(0xff171b21);
            p.setColor(0xff222a33);p.setStrokeWidth(dp(1));
            for(float x=-h;x<w;x+=dp(22))c.drawLine(x,0,x+h,h,p);
            if(h>=dp(96)){
                p.setTextAlign(Paint.Align.CENTER);p.setTypeface(Typeface.MONOSPACE);
                p.setColor(ACCENT);p.setTextSize(dp(14));c.drawText("LETHAL METAL",w/2,h/2-dp(10),p);
                p.setColor(0xff8c9ca8);p.setTextSize(dp(10));c.drawText("CYBER NINJA  //  DP REMASTER",w/2,h/2+dp(8),p);
            }
        }
    }
    private int dp(int n){return Math.round(n*getResources().getDisplayMetrics().density);}
    private LinearLayout row(LinearLayout parent,float weight){
        LinearLayout r=new LinearLayout(this);r.setOrientation(LinearLayout.HORIZONTAL);r.setMotionEventSplittingEnabled(true);
        parent.addView(r,new LinearLayout.LayoutParams(-1,0,weight));return r;
    }
    private void row3(LinearLayout parent,String a,String aa,int ka,String b,String bb,int kb,String c,String cc,int kc){
        LinearLayout r=row(parent,1);addKey(r,a,aa,ka,1);addKey(r,b,bb,kb,1);addKey(r,c,cc,kc,1);
    }
    private GradientDrawable shape(int color,int border){
        GradientDrawable d=new GradientDrawable();d.setColor(color);d.setCornerRadius(dp(10));d.setStroke(dp(1),border);return d;
    }
    private void addKey(LinearLayout row,String number,String hint,int code,float weight){
        PhoneKey key=new PhoneKey(number,hint,code);
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,-1,weight);
        lp.setMargins(dp(3),dp(3),dp(3),dp(3));row.addView(key,lp);keys.add(key);
    }
    private void send(int key,boolean down){Canvas screen=RuntimeBridge.screen;if(screen!=null&&RuntimeBridge.isActive())screen.enqueueKey(key,down);}
    private void press(PhoneKey key){
        if(activeKey==key)return;
        clearTouchVisual();
        activeKey=key;key.setPressed(true);input.press(key,key.code);
    }
    private void release(PhoneKey key){
        input.release(key);
        if(activeKey==key)activeKey=null;
        key.setPressed(false);key.pointer=-1;
    }
    private void clearTouchVisual(){
        if(activeKey!=null){activeKey.setPressed(false);activeKey.pointer=-1;activeKey=null;}
    }
    private void resetInput(){
        if(keypad!=null)keypad.forgetPointer();
        input.clear();
        sticks.clear();
        activeKey=null;for(PhoneKey key:keys){key.pointer=-1;key.setPressed(false);}
        Canvas screen=RuntimeBridge.screen;if(screen!=null)screen.resetInput();
    }
    @Override public void onWindowFocusChanged(boolean focused){super.onWindowFocusChanged(focused);if(!focused)resetInput();else immersive();}
    public void refresh(){if(view!=null)view.postInvalidateOnAnimation();}
    @Override protected void onResume(){super.onResume();RuntimeBridge.setActive(true);immersive();}
    @Override protected void onPause(){RuntimeBridge.setActive(false);resetInput();GameAudio.stop();com.nokia.mid.sound.Sound.stopAll();super.onPause();}
    @Override public void onTrimMemory(int level){
        super.onTrimMemory(level);
        // Derived sprite bitmaps can be regenerated from immutable original assets.
        // Do not recycle live images or invalidate the legacy game/session.
        if(level>=android.content.ComponentCallbacks2.TRIM_MEMORY_UI_HIDDEN)
            com.nokia.mid.ui.SpriteRasterCache.evict();
    }
    @Override public void onLowMemory(){
        super.onLowMemory();
        com.nokia.mid.ui.SpriteRasterCache.evict();
    }
    @Override protected void onDestroy(){
        if(inputManager!=null)inputManager.unregisterInputDeviceListener(deviceListener);
        if(RuntimeBridge.activity==this){
            if(isFinishing()&&RuntimeBridge.screen instanceof ui.GameScreen){
                ((ui.GameScreen)RuntimeBridge.screen).shutdown();RuntimeBridge.screen=null;
                com.nokia.mid.ui.SpriteRasterCache.evict();
            }
            RuntimeBridge.activity=null;
        }
        super.onDestroy();
    }
    // Intercept mapped hardware keys before focused keypad children consume DPAD/ENTER.
    // Device and physical key code together identify the press; aliases are not owners.
    @Override public boolean dispatchKeyEvent(KeyEvent e){
        int mapped=map(e.getKeyCode());
        if(mapped==0)return super.dispatchKeyEvent(e);
        Long owner=((long)e.getDeviceId()<<32)|(e.getKeyCode()&0xffffffffL);
        if(e.getAction()==KeyEvent.ACTION_DOWN){
            if(e.getRepeatCount()==0&&RuntimeBridge.isActive()){
                if(keypad!=null)keypad.forgetPointer();
                clearTouchVisual();
                input.press(owner,mapped);
            }
            return true;
        }
        if(e.getAction()==KeyEvent.ACTION_UP){input.release(owner);return true;}
        return true;
    }
    private void releaseDevice(int id){
        AnalogDirection stick=sticks.remove(id);
        if(stick!=null)input.release(stick);
        input.releaseHardwareDevice(id);
    }
    private static float axis(MotionEvent e,int axis){
        float value=e.getAxisValue(axis);
        InputDevice device=e.getDevice();
        InputDevice.MotionRange range=device==null?null:device.getMotionRange(axis,e.getSource());
        if(range!=null&&Math.abs(value)<=range.getFlat())return 0;
        return value;
    }
    @Override public boolean dispatchGenericMotionEvent(MotionEvent e){
        if((e.getSource()&InputDevice.SOURCE_JOYSTICK)!=InputDevice.SOURCE_JOYSTICK
                ||e.getActionMasked()!=MotionEvent.ACTION_MOVE)
            return super.dispatchGenericMotionEvent(e);
        if(!RuntimeBridge.isActive())return true;
        int id=e.getDeviceId();
        AnalogDirection stick=sticks.get(id);
        if(stick==null){stick=new AnalogDirection();sticks.put(id,stick);}
        int old=stick.key();
        int next=stick.update(axis(e,MotionEvent.AXIS_X),axis(e,MotionEvent.AXIS_Y),
                axis(e,MotionEvent.AXIS_HAT_X),axis(e,MotionEvent.AXIS_HAT_Y));
        // Repeated samples must not steal ownership from a newer button/touch.
        if(old!=next){
            if(next==0)input.release(stick);
            else{
                if(keypad!=null)keypad.forgetPointer();
                clearTouchVisual();
                input.press(stick,next);
            }
        }
        return true;
    }
    static int map(int key){
        if(key>=KeyEvent.KEYCODE_0&&key<=KeyEvent.KEYCODE_9)return 48+key-KeyEvent.KEYCODE_0;
        if(key>=KeyEvent.KEYCODE_NUMPAD_0&&key<=KeyEvent.KEYCODE_NUMPAD_9)return 48+key-KeyEvent.KEYCODE_NUMPAD_0;
        switch(key){
            case KeyEvent.KEYCODE_STAR:return 42;
            case KeyEvent.KEYCODE_POUND:return 35;
            case KeyEvent.KEYCODE_DPAD_LEFT:case KeyEvent.KEYCODE_A:return 52;
            case KeyEvent.KEYCODE_DPAD_RIGHT:case KeyEvent.KEYCODE_D:return 54;
            case KeyEvent.KEYCODE_DPAD_UP:case KeyEvent.KEYCODE_W:return 50;
            case KeyEvent.KEYCODE_DPAD_DOWN:case KeyEvent.KEYCODE_S:return 56;
            case KeyEvent.KEYCODE_ENTER:case KeyEvent.KEYCODE_DPAD_CENTER:case KeyEvent.KEYCODE_BUTTON_A:
            case KeyEvent.KEYCODE_SPACE:case KeyEvent.KEYCODE_F:return 53;
            case KeyEvent.KEYCODE_BUTTON_B:case KeyEvent.KEYCODE_E:return 51;
            case KeyEvent.KEYCODE_BUTTON_Y:case KeyEvent.KEYCODE_Q:return 49;
            case KeyEvent.KEYCODE_BUTTON_X:case KeyEvent.KEYCODE_R:return 48;
            case KeyEvent.KEYCODE_BUTTON_L1:case KeyEvent.KEYCODE_Z:return 55;
            case KeyEvent.KEYCODE_BUTTON_R1:case KeyEvent.KEYCODE_C:return 57;
            case KeyEvent.KEYCODE_BUTTON_START:case KeyEvent.KEYCODE_BACK:case KeyEvent.KEYCODE_ESCAPE:return -7;
            default:return 0;
        }
    }
    /** Fit the original aspect ratio to available width, reserving usable rows on
     * short displays. Tall displays give the remaining height to touch controls. */
    private final class GameLayout extends LinearLayout {
        GameLayout(){super(MainActivity.this);}
        @Override protected void onMeasure(int widthSpec,int heightSpec){
            if(getChildCount()==3&&MeasureSpec.getMode(widthSpec)==MeasureSpec.EXACTLY
                &&MeasureSpec.getMode(heightSpec)==MeasureSpec.EXACTLY){
                int width=Math.max(0,MeasureSpec.getSize(widthSpec)-getPaddingLeft()-getPaddingRight());
                int height=Math.max(0,MeasureSpec.getSize(heightSpec)-getPaddingTop()-getPaddingBottom());
                int gameHeight=KeypadLayout.gameHeight(width,height,dp(270));
                LinearLayout.LayoutParams gameParams=(LinearLayout.LayoutParams)getChildAt(0).getLayoutParams();
                LinearLayout.LayoutParams spacerParams=(LinearLayout.LayoutParams)getChildAt(1).getLayoutParams();
                LinearLayout.LayoutParams padParams=(LinearLayout.LayoutParams)getChildAt(2).getLayoutParams();
                int remaining=height-gameHeight;
                int padHeight=KeypadLayout.keypadHeight(remaining,dp(180),dp(48),keypadPercent);
                gameParams.height=gameHeight;gameParams.weight=0;
                spacerParams.height=remaining-padHeight;spacerParams.weight=0;
                padParams.height=padHeight;padParams.weight=0;
            }
            super.onMeasure(widthSpec,heightSpec);
        }
    }
    /** One gesture owner across the entire keypad. Sliding across gaps releases
     * the previous key, then entering another key presses it without a new tap. */
    private final class TouchKeypad extends LinearLayout {
        private int pointer=-1;
        private final Rect hit=new Rect();
        TouchKeypad(){super(MainActivity.this);}
        void forgetPointer(){pointer=-1;}
        private PhoneKey at(float x,float y){
            for(PhoneKey key:keys){
                if(!key.isShown())continue;
                hit.set(0,0,key.getWidth(),key.getHeight());
                offsetDescendantRectToMyCoords(key,hit);
                if(x>=hit.left&&x<hit.right&&y>=hit.top&&y<hit.bottom)return key;
            }
            return null;
        }
        private void moveTo(float x,float y){
            PhoneKey next=at(x,y);
            if(next==activeKey)return;
            if(next==null){if(activeKey!=null)release(activeKey);}
            else press(next);
        }
        private void end(boolean click){
            PhoneKey last=activeKey;
            if(last!=null){
                release(last);
                if(click){
                    last.touchClick=true;
                    try{last.performClick();}finally{last.touchClick=false;}
                }
            }
            forgetPointer();
        }
        @Override public boolean dispatchTouchEvent(MotionEvent event){
            int action=event.getActionMasked(),index=event.getActionIndex();
            if(action==MotionEvent.ACTION_DOWN||action==MotionEvent.ACTION_POINTER_DOWN){
                if(!RuntimeBridge.isActive()){end(false);return true;}
                pointer=event.getPointerId(index);
                moveTo(event.getX(index),event.getY(index));
                return true;
            }
            if(action==MotionEvent.ACTION_CANCEL){if(pointer!=-1)end(false);return true;}
            if(pointer==-1)return true; // hardware/focus reset invalidated this gesture
            if(action==MotionEvent.ACTION_MOVE){
                int i=event.findPointerIndex(pointer);
                if(i<0)end(false);
                else moveTo(event.getX(i),event.getY(i));
                return true;
            }
            if((action==MotionEvent.ACTION_UP||action==MotionEvent.ACTION_POINTER_UP)
                &&event.getPointerId(index)==pointer)end(true);
            return true;
        }
    }
    private final class PhoneKey extends LinearLayout {
        final int code;int pointer=-1;
        final String number,gameHint;
        private boolean touchClick;
        private TextView hintView;
        PhoneKey(String number,String hint,int code){
            super(MainActivity.this);this.code=code;this.number=number;this.gameHint=hint;setTag("key:"+code);
            setOrientation(VERTICAL);setGravity(Gravity.CENTER);setClickable(true);
            setContentDescription(number+(hint.isEmpty()?"":" "+hint));setFocusable(true);
            StateListDrawable bg=new StateListDrawable();
            bg.addState(new int[]{android.R.attr.state_pressed},shape(0xff42624c,0xffa4d3ae));
            bg.addState(new int[]{android.R.attr.state_focused},shape(KEY,ACCENT));
            bg.addState(new int[]{},shape(KEY,0xff58616b));setBackground(bg);
            TextView big=new TextView(MainActivity.this);big.setText(number);big.setTextColor(TEXT);big.setTextSize(number.length()>2?19:27);big.setTypeface(Typeface.DEFAULT,Typeface.BOLD);big.setGravity(Gravity.CENTER);
            big.setIncludeFontPadding(false);addView(big,new LinearLayout.LayoutParams(-1,-2));
            if(!hint.isEmpty()){
                TextView small=new TextView(MainActivity.this);hintView=small;small.setText(hint);small.setTextColor(ACCENT);small.setTextSize(10);small.setGravity(Gravity.CENTER);small.setMaxLines(2);small.setIncludeFontPadding(false);
                addView(small,new LinearLayout.LayoutParams(-1,-2));
            }
        }
        void showHint(String hint){
            if(hintView!=null&&!hint.contentEquals(hintView.getText()))hintView.setText(hint);
            String description=number+(hint.isEmpty()?"":" "+hint);
            if(!description.contentEquals(getContentDescription()))setContentDescription(description);
        }
        @Override public boolean onTouchEvent(android.view.MotionEvent e){
            int action=e.getActionMasked(),index=e.getActionIndex();
            if(action==MotionEvent.ACTION_DOWN){
                pointer=e.getPointerId(index);press(this);return true;
            }
            if(action==MotionEvent.ACTION_CANCEL){release(this);return true;}
            if(action==MotionEvent.ACTION_MOVE&&pointer!=-1){
                int i=e.findPointerIndex(pointer);
                if(i<0||e.getX(i)<0||e.getY(i)<0||e.getX(i)>=getWidth()||e.getY(i)>=getHeight())release(this);
                return true;
            }
            if((action==MotionEvent.ACTION_UP||action==MotionEvent.ACTION_POINTER_UP)&&e.getPointerId(index)==pointer){
                release(this);touchClick=true;performClick();touchClick=false;
            }
            return true;
        }
        @Override public boolean performClick(){
            super.performClick();
            if(!touchClick){press(this);release(this);}
            return true;
        }
        @Override public CharSequence getAccessibilityClassName(){return Button.class.getName();}
    }
    /** Screen-specific labels are UI hints only; key codes, bounds and the
     * original single-key dispatch remain unchanged. */
    private void updateHints(){
        for(PhoneKey key:keys){
            String hint=key.gameHint;
            int screen=shownScreen;
            if(screen==ui.GameScreen.GS_GAME){
                if(key.code==48)hint=shownUseHint.label;
                else if(key.code==53)hint="FIRE";
                else if(key.code==-7)hint="PAUSE";
                if(shownTestMode){
                    if(key.code==50)hint="HOLD: FLY UP";
                    if(key.code==52)hint="HOLD: FLY LEFT";
                    if(key.code==54)hint="HOLD: FLY RIGHT";
                    if(key.code==56)hint="HOLD: FLY DOWN";
                }
            }else{
                hint="";
                boolean menu=screen==ui.GameScreen.GS_MAIN_MENU||screen==ui.GameScreen.GS_OPTIONS_MENU
                    ||screen==ui.GameScreen.GS_PAUSE_MENU;
                if(menu&&key.code==50)hint="MENU UP";
                if(menu&&key.code==56)hint="MENU DOWN";
                if(key.code==53||key.code==-7){
                    if(menu)hint="SELECT";
                    else if(screen==ui.GameScreen.GS_ENDGAME_DEATH)hint="RETRY";
                    else if(screen==ui.GameScreen.GS_HELP||screen==ui.GameScreen.GS_CREDITS
                            ||screen==ui.GameScreen.GS_ENDGAME_VICTORY)hint="RETURN";
                    else if(screen!=ui.GameScreen.GS_LOADING)hint="CONTINUE";
                }
            }
            key.showHint(hint);
        }
    }

    private final class GameView extends View {
        private final Paint p=new Paint();private final RectF dst=new RectF();
        GameView(){super(MainActivity.this);p.setFilterBitmap(false);setContentDescription("Game display");}
        @Override protected void onDraw(android.graphics.Canvas c){
            c.drawColor(Color.BLACK);Canvas screen=RuntimeBridge.screen;if(screen==null)return;
            float scale=Math.min(getWidth()/96f,getHeight()/65f);
            float w=96*scale,h=65*scale;
            dst.set((getWidth()-w)/2,(getHeight()-h)/2,(getWidth()+w)/2,(getHeight()+h)/2);
            screen.render(c,dst,p);
            if(screen instanceof ui.GameScreen){
                ui.GameScreen game=(ui.GameScreen)screen;
                int next=game.getPublishedScreen();
                UseHint hint=game.getPublishedUseHint();
                boolean test=game.isPublishedTestMode();
                if(next==ui.GameScreen.GS_GAME){
                    p.setColor(test?0xffe6c46a:0xffb1d5b5);p.setTextSize(dp(11));p.setTypeface(Typeface.DEFAULT_BOLD);
                    c.drawText((test?"TEST  ":"")+"L "+game.getPublishedLevel()+"/"+Campaign.COUNT,dst.left+dp(4),dst.bottom-dp(4),p);
                    p.setColor(Color.WHITE);
                }
                if(next!=shownScreen||hint!=shownUseHint||test!=shownTestMode){
                    shownScreen=next;shownUseHint=hint;shownTestMode=test;
                    // Update layout outside onDraw and only on changed state.
                    post(MainActivity.this::updateHints);
                }
            }
        }
    }
}
