package javax.microedition.midlet;
import com.dpsmpx.lethalmetal.RuntimeBridge;
public abstract class MIDlet {
    protected abstract void startApp() throws MIDletStateChangeException;
    protected abstract void pauseApp();
    protected abstract void destroyApp(boolean unconditional) throws MIDletStateChangeException;
    public final void launch() throws MIDletStateChangeException { startApp(); }
    public final void notifyDestroyed() {
        javax.microedition.lcdui.Canvas oldScreen=RuntimeBridge.screen;
        com.dpsmpx.lethalmetal.MainActivity owner=RuntimeBridge.activity;
        if(oldScreen instanceof ui.GameScreen)((ui.GameScreen)oldScreen).setRunning(false);
        RuntimeBridge.wakeWorker();
        if(owner!=null)owner.runOnUiThread(()->{
            if(RuntimeBridge.activity==owner&&RuntimeBridge.screen==oldScreen)owner.finish();
        });
    }
}
