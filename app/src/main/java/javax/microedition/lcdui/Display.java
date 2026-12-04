package javax.microedition.lcdui;
import com.dpsmpx.lethalmetal.RuntimeBridge;
import javax.microedition.midlet.MIDlet;
public final class Display {
    private static final Display INSTANCE=new Display();
    private Displayable current;
    public static Display getDisplay(MIDlet m){return INSTANCE;}
    public Displayable getCurrent(){return current;}
    public void setCurrent(Displayable value){current=value;RuntimeBridge.screen=(Canvas)value;RuntimeBridge.invalidate();}
}
