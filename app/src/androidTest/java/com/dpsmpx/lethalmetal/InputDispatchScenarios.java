package com.dpsmpx.lethalmetal;

import java.util.ArrayList;
import java.util.List;
import javax.microedition.lcdui.Canvas;
import javax.microedition.lcdui.Graphics;

/** Exercise the Android Canvas input bridge directly; no gameplay traversal. */
final class InputDispatchScenarios {
    private static void check(boolean ok,String name){if(!ok)throw new AssertionError(name);}
    private static final class Probe extends Canvas {
        final List<Integer> presses=new ArrayList<>();
        int held;
        @Override protected void paint(Graphics g){}
        @Override protected void keyPressed(int key){presses.add(key);held=key;}
        @Override protected void keyReleased(int key){if(held==key)held=0;}
        @Override protected void clearInputState(){held=0;}
        void tick(boolean gameplay){dispatchKeys(gameplay);}
        void screen(){discardPendingInput();clearInputState();}
        void tap(int key){enqueueKey(key,true);enqueueKey(key,false);}
    }
    static void run(){
        Probe p=new Probe();
        p.enqueueKey(52,true);p.tick(true);
        check(p.held==52,"initial direction");
        p.enqueueKey(52,false);p.tap(54);p.tap(55);p.enqueueKey(57,true);
        p.tick(true);
        check(p.held==57&&p.presses.size()==2,"latest movement on first tick");
        p.enqueueKey(57,false);p.tick(true);check(p.held==0,"released");
        p.tap(53);p.tap(48);p.tap(51);
        p.tick(true);check(p.held==53,"fire not dropped");
        p.tick(true);check(p.held==48,"use not dropped");
        p.tick(true);check(p.held==51,"jump not dropped");
        p.tap(54);p.screen();p.tick(true);check(p.held==0,"old screen queue discarded");
        p.tap(50);p.tap(56);
        p.tick(false);check(p.held==50,"menu first");
        p.tick(false);check(p.held==56,"menu second");
        p.resetInput();p.tick(false);check(p.held==0,"focus reset");
        System.out.println("PASS: Android Canvas latest movement, distinct actions, menu FIFO and transition reset");
    }
}
