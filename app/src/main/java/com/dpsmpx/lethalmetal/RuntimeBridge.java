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
    private static final Object lifecycleLock = new Object();
    public static void setActive(boolean value) {
        synchronized(lifecycleLock){active=value;lifecycleLock.notifyAll();}
    }
    public static void wakeWorker(){synchronized(lifecycleLock){lifecycleLock.notifyAll();}}
    public static boolean awaitActive(java.util.concurrent.Callable<Boolean> running){
        synchronized(lifecycleLock){
            try{
                while(!active&&running.call())lifecycleLock.wait();
                return running.call();
            }catch(InterruptedException e){Thread.currentThread().interrupt();return false;}
            catch(Exception e){throw new IllegalStateException(e);}
        }
    }
    public static boolean isActive() { return active; }
    public static void sleep(long ms) { if (ms <= 0) return; try { Thread.sleep(ms); } catch (InterruptedException e) { Thread.currentThread().interrupt(); } }
    public static InputStream open(String path) {
        try { return context.getAssets().open(path.startsWith("/") ? path.substring(1) : path); }
        catch (IOException e) { throw new IllegalStateException("Missing original asset " + path, e); }
    }
    public static void invalidate() { MainActivity a = activity; if (a != null) a.refresh(); }
}
