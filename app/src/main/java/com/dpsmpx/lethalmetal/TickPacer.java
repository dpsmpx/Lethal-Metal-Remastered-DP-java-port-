package com.dpsmpx.lethalmetal;

import java.util.concurrent.locks.LockSupport;

/** One gameplay tick per 1/30 s; never run a burst of catch-up ticks after a stall. */
public final class TickPacer {
    public static final long PERIOD_NS=1_000_000_000L/30;
    private TickPacer(){}
    public static long remaining(long start,long now){
        return Math.max(0L,PERIOD_NS-(now-start));
    }
    public static void finishTick(long start){
        long left;
        while(!Thread.currentThread().isInterrupted()&&(left=remaining(start,System.nanoTime()))>0){
            LockSupport.parkNanos(left);
        }
    }
}
