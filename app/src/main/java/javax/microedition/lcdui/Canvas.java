package javax.microedition.lcdui;
import android.graphics.Bitmap;
import android.graphics.RectF;
import android.graphics.Paint;
import com.dpsmpx.lethalmetal.RuntimeBridge;
import com.dpsmpx.lethalmetal.InputBuffer;
public abstract class Canvas extends Displayable {
    private final Bitmap frame=Bitmap.createBitmap(96,65,Bitmap.Config.ARGB_8888);
    private final Graphics graphics=new Graphics(new android.graphics.Canvas(frame));
    private final InputBuffer keys = new InputBuffer();
    private volatile long frameCount;
    public final long getFrameCount(){return frameCount;}
    public int getWidth(){return 96;}
    public int getHeight(){return 65;}
    protected abstract void paint(Graphics g);
    protected void keyPressed(int key){}
    protected void keyReleased(int key){}
    protected void keyRepeated(int key){}
    public final void enqueueKey(int key,boolean down){keys.offer(key,down);}
    public final void resetInput(){keys.reset();}
    protected void clearInputState(){}
    protected final void discardPendingInput(){keys.discard();}
    protected final void dispatchKeys(boolean latestMovement){
        for(InputBuffer.Event event:keys.pollTick(latestMovement)){
            if(event.reset)clearInputState();
            else if(event.down)keyPressed(event.key);
            else keyReleased(event.key);
        }
    }
    public void repaint(){}
    public void serviceRepaints(){synchronized(frame){paint(graphics);frameCount++;}RuntimeBridge.invalidate();}
    public void render(android.graphics.Canvas canvas,RectF dst,Paint paint){synchronized(frame){canvas.drawBitmap(frame,null,dst,paint);}}
}
