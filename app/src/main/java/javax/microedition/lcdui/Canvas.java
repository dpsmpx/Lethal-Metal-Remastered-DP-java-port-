package javax.microedition.lcdui;
import android.graphics.Bitmap;
import android.graphics.RectF;
import android.graphics.Paint;
import com.dpsmpx.lethalmetal.RuntimeBridge;
import com.dpsmpx.lethalmetal.InputBuffer;
public abstract class Canvas extends Displayable {
    private final Object presentationLock=new Object();
    private Bitmap front=Bitmap.createBitmap(96,65,Bitmap.Config.ARGB_8888);
    private Bitmap back=Bitmap.createBitmap(96,65,Bitmap.Config.ARGB_8888);
    private final Graphics graphics=new Graphics(new android.graphics.Canvas(back));
    private final Paint copyPaint=new Paint();
    private final android.graphics.Rect frameRect=new android.graphics.Rect(0,0,96,65);
    private volatile long lastPaintNanos;
    public final long getLastPaintNanos(){return lastPaintNanos;}
    {
        front.setDensity(Bitmap.DENSITY_NONE);back.setDensity(Bitmap.DENSITY_NONE);
        copyPaint.setXfermode(new android.graphics.PorterDuffXfermode(android.graphics.PorterDuff.Mode.SRC));
    }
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
    // Only the game worker writes buffers. The UI reads the last completed
    // frame while simulation/painting proceed on the other bitmap.
    public synchronized void serviceRepaints(){
        long start=System.nanoTime();
        graphics.canvas.setBitmap(back);
        // Preserve legacy partial-paint semantics (including transparent pixels).
        graphics.canvas.drawBitmap(front,null,frameRect,copyPaint);
        paint(graphics);
        synchronized(presentationLock){
            Bitmap old=front;front=back;back=old;
            lastPaintNanos=System.nanoTime()-start;
            frameCount++;
        }
        RuntimeBridge.invalidate();
    }
    public void render(android.graphics.Canvas canvas,RectF dst,Paint paint){
        synchronized(presentationLock){canvas.drawBitmap(front,null,dst,paint);}
    }
}
