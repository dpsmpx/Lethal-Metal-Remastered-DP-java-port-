package javax.microedition.lcdui;
import android.graphics.Paint;
import android.graphics.Rect;
public final class Graphics {
    public static final int HCENTER=1,VCENTER=2,LEFT=4,RIGHT=8,TOP=16,BOTTOM=32,BASELINE=64;
    public final android.graphics.Canvas canvas;
    public final Paint paint=new Paint();
    public Graphics(android.graphics.Canvas c){canvas=c;paint.setColor(0xff000000);paint.setFilterBitmap(false);}
    public void setColor(int rgb){paint.setColor(0xff000000|rgb);}
    public void setColor(int r,int g,int b){setColor((r<<16)|(g<<8)|b);}
    public void fillRect(int x,int y,int w,int h){paint.setStyle(Paint.Style.FILL);canvas.drawRect(x,y,x+w,y+h,paint);}
    public void drawRect(int x,int y,int w,int h){paint.setStyle(Paint.Style.STROKE);canvas.drawRect(x,y,x+w,y+h,paint);paint.setStyle(Paint.Style.FILL);}
    public void drawLine(int x,int y,int a,int b){canvas.drawLine(x,y,a,b,paint);}
    public void drawImage(Image image,int x,int y,int anchor){
        if((anchor&RIGHT)!=0)x-=image.getWidth();else if((anchor&HCENTER)!=0)x-=image.getWidth()/2;
        if((anchor&BOTTOM)!=0)y-=image.getHeight();else if((anchor&VCENTER)!=0)y-=image.getHeight()/2;
        canvas.drawBitmap(image.bitmap,null,new Rect(x,y,x+image.getWidth(),y+image.getHeight()),paint);
    }
}
