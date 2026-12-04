package javax.microedition.midlet;
import com.dpsmpx.lethalmetal.RuntimeBridge;
public abstract class MIDlet {
    protected abstract void startApp() throws MIDletStateChangeException;
    protected abstract void pauseApp();
    protected abstract void destroyApp(boolean unconditional) throws MIDletStateChangeException;
    public final void launch() throws MIDletStateChangeException { startApp(); }
    public final void notifyDestroyed() {
        if (RuntimeBridge.screen instanceof ui.GameScreen) ((ui.GameScreen)RuntimeBridge.screen).setRunning(false);
        if (RuntimeBridge.activity != null) RuntimeBridge.activity.runOnUiThread(() -> { if(RuntimeBridge.activity!=null) RuntimeBridge.activity.finish(); });
    }
}
