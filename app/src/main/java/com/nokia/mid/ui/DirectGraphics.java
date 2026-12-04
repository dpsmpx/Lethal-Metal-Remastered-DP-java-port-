package com.nokia.mid.ui;
import javax.microedition.lcdui.*;
import android.graphics.Paint;
import android.graphics.Rect;
public final class DirectGraphics {
    public static final int FLIP_HORIZONTAL=PixelRaster.FLIP_HORIZONTAL,FLIP_VERTICAL=PixelRaster.FLIP_VERTICAL,ROTATE_90=90,ROTATE_180=180,ROTATE_270=270,TYPE_USHORT_4444_ARGB=4444;
    private final Graphics g;
    private static final ThreadLocal<int[]> buffer=new ThreadLocal<int[]>() { @Override protected int[] initialValue(){return new int[256];} };
    private static final ThreadLocal<Paint> pixelPaint=new ThreadLocal<Paint>() {
        @Override protected Paint initialValue(){Paint p=new Paint();p.setFilterBitmap(false);p.setAntiAlias(false);p.setDither(false);return p;}
    };
    public DirectGraphics(Graphics g){this.g=g;}
    public void drawPixels(short[] pixels,boolean transparent,int offset,int scan,int x,int y,int w,int h,int manipulation,int format){
        drawPixelsScaled(pixels,transparent,offset,scan,x,y,w,h,manipulation,format,1);
    }
    public void drawPixelsScaled(short[] pixels,boolean transparent,int offset,int scan,int x,int y,int w,int h,int manipulation,int format,int scale){
        if(w<=0||h<=0)return;
        if(format!=TYPE_USHORT_4444_ARGB||scale<1||scale>2)throw new IllegalArgumentException("Unsupported pixel format or scale");
        int dw=PixelRaster.width(w,h,manipulation)*scale,dh=PixelRaster.height(w,h,manipulation)*scale;
        int[] dst=buffer.get();if(dst.length<dw*dh){dst=new int[dw*dh];buffer.set(dst);}
        PixelRaster.convert(pixels,offset,scan,w,h,transparent,manipulation,scale,dst);
        g.canvas.drawBitmap(dst,0,dw,x,y,dw,dh,true,pixelPaint.get());
    }
    public void drawImage(Image image,int x,int y,int anchor,int manipulation){
        int w=image.getWidth(),h=image.getHeight();
        int dw=PixelRaster.width(w,h,manipulation),dh=PixelRaster.height(w,h,manipulation);
        if((anchor&Graphics.RIGHT)!=0)x-=dw;else if((anchor&Graphics.HCENTER)!=0)x-=dw/2;
        if((anchor&Graphics.BOTTOM)!=0)y-=dh;else if((anchor&Graphics.VCENTER)!=0)y-=dh/2;
        int save=g.canvas.save();
        try{
            g.canvas.translate(x,y);
            switch(PixelRaster.angle(manipulation)){
                case 90:g.canvas.translate(0,w);g.canvas.rotate(-90);break;
                case 180:g.canvas.translate(w,h);g.canvas.rotate(180);break;
                case 270:g.canvas.translate(h,0);g.canvas.rotate(90);break;
            }
            if((manipulation&FLIP_HORIZONTAL)!=0){g.canvas.translate(w,0);g.canvas.scale(-1,1);}
            if((manipulation&FLIP_VERTICAL)!=0){g.canvas.translate(0,h);g.canvas.scale(1,-1);}
            g.canvas.drawBitmap(image.bitmap,null,new Rect(0,0,w,h),pixelPaint.get());
        }finally{g.canvas.restoreToCount(save);}
    }
    public void getPixels(short[] dst,int offset,int scan,int x,int y,int w,int h,int format){
        throw new UnsupportedOperationException("Offline tile conversion is not part of runtime");
    }
}
