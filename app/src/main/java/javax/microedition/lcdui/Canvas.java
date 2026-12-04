package javax.microedition.lcdui;
import android.graphics.Bitmap;
import android.graphics.RectF;
import android.graphics.Paint;
import com.dpsmpx.lethalmetal.RuntimeBridge;
import java.util.concurrent.ConcurrentLinkedQueue;
public abstract class Canvas extends Displayable {
    private final Bitmap frame=Bitmap.createBitmap(96,65,Bitmap.Config.ARGB_8888);
    private final Graphics graphics=new Graphics(new android.graphics.Canvas(frame));
    private final ConcurrentLinkedQueue<Integer> keys=new ConcurrentLinkedQueue<>();
    public int getWidth(){return 96;}
    public int getHeight(){return 65;}
    protected abstract void paint(Graphics g);
    protected void keyPressed(int key){}
    protected void keyReleased(int key){}
    protected void keyRepeated(int key){}
    public final void enqueueKey(int key,boolean down){keys.add(down?key+1000:key-1000);}
    protected final void dispatchKeys(){Integer event;while((event=keys.poll())!=null){if(event>0)keyPressed(event-1000);else keyReleased(event+1000);}}
    public void repaint(){}
    public void serviceRepaints(){synchronized(frame){paint(graphics);}RuntimeBridge.invalidate();}
    public void render(android.graphics.Canvas canvas,RectF dst,Paint paint){synchronized(frame){canvas.drawBitmap(frame,null,dst,paint);}}
}
