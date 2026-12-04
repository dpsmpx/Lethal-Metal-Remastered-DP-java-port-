package com.dpsmpx.lethalmetal;

/** Preserve original wall-clock AI decisions in normal play.
 * Package-scoped override is used by paired instrumentation on its own thread only.
 */
public final class LegacyAiClock {
    private static final ThreadLocal<Long> fixed=new ThreadLocal<>();
    private LegacyAiClock(){}
    public static long now(){Long t=fixed.get();return t==null?System.currentTimeMillis():t;}
    static void setForTest(long time){fixed.set(time);}
    static void clearForTest(){fixed.remove();}
}
