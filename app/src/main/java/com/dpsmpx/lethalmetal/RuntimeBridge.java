package com.dpsmpx.lethalmetal;
import android.content.Context;
import java.io.InputStream;
import java.io.IOException;
import javax.microedition.lcdui.Canvas;

public final class RuntimeBridge {
    public static volatile MainActivity activity;
    public static volatile Context context;
    public static volatile Canvas screen;
    private static volatile boolean active;
    public static void setActive(boolean value) { active = value; }
    public static void awaitActive() { while (!active && activity != null) sleep(20); }
    public static void sleep(long ms) { try { Thread.sleep(ms); } catch (InterruptedException e) { Thread.currentThread().interrupt(); } }
    public static InputStream open(String path) {
        try { return context.getAssets().open(path.startsWith("/") ? path.substring(1) : path); }
        catch (IOException e) { throw new IllegalStateException("Missing original asset " + path, e); }
    }
    public static void invalidate() { MainActivity a = activity; if (a != null) a.refresh(); }
}
