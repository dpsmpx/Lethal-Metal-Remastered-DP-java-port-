package com.dpsmpx.lethalmetal;
import java.util.ArrayDeque;
import java.util.HashSet;

/** Single-key legacy engine: keep a short tap alive for at least one simulation tick. */
public final class InputBuffer {
    public static final class Event {
        public final int key;
        public final boolean down, reset;
        Event(int key,boolean down,boolean reset){this.key=key;this.down=down;this.reset=reset;}
    }
    private final ArrayDeque<Event> pending = new ArrayDeque<>();
    private final HashSet<Integer> held = new HashSet<>();
    public synchronized void offer(int key, boolean down){
        if(pending.size()>=64) reset();
        if(down ? !held.add(key) : !held.remove(key)) return;
        pending.add(new Event(key,down,false));
    }
    public synchronized Event poll(){return pending.poll();}
    public synchronized void reset(){pending.clear();held.clear();pending.add(new Event(0,false,true));}
}
