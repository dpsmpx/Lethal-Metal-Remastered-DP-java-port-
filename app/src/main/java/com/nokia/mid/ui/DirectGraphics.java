package com.nokia.mid.ui;
import javax.microedition.lcdui.*;
import android.graphics.Paint;
public final class DirectGraphics {
    public static final int FLIP_HORIZONTAL=0x2000,FLIP_VERTICAL=0x4000,ROTATE_90=90,ROTATE_180=180,ROTATE_270=270,TYPE_USHORT_4444_ARGB=4444;
    private final Graphics g;
    private static final ThreadLocal<int[]> buffer=new ThreadLocal<int[]>() { @Override protected int[] initialValue(){return new int[256];} };
    public DirectGraphics(Graphics g){this.g=g;}
    private void transform(int x,int y,int w,int h,int manipulation){
        int angle=manipulation&0x1fff;
        g.canvas.translate(x,y);
        switch(angle){case 90:g.canvas.translate(0,w);g.canvas.rotate(-90);break;case 180:g.canvas.translate(w,h);g.canvas.rotate(180);break;case 270:g.canvas.translate(h,0);g.canvas.rotate(90);break;default:break;}
        if((manipulation&FLIP_HORIZONTAL)!=0){g.canvas.translate(w,0);g.canvas.scale(-1,1);}
        if((manipulation&FLIP_VERTICAL)!=0){g.canvas.translate(0,h);g.canvas.scale(1,-1);}
    }
    public void drawPixels(short[] pixels,boolean transparent,int offset,int scan,int x,int y,int w,int h,int manipulation,int format){
        if(w<=0||h<=0)return;
        if(format!=TYPE_USHORT_4444_ARGB)throw new IllegalArgumentException("Pixel format "+format);
        int[] dst=buffer.get();if(dst.length<w*h){dst=new int[w*h];buffer.set(dst);}
        for(int row=0;row<h;row++)for(int col=0;col<w;col++){int v=pixels[offset+row*scan+col]&65535;int a=transparent?(v>>>12)*17:255;dst[row*w+col]=(a<<24)|(((v>>>8)&15)*17<<16)|(((v>>>4)&15)*17<<8)|((v&15)*17);}
        int save=g.canvas.save();transform(x,y,w,h,manipulation);g.canvas.drawBitmap(dst,0,w,0,0,w,h,true,null);g.canvas.restoreToCount(save);
    }
    public void drawImage(Image image,int x,int y,int anchor,int manipulation){
        int save=g.canvas.save();transform(x,y,image.getWidth(),image.getHeight(),manipulation);g.drawImage(image,0,0,anchor);g.canvas.restoreToCount(save);
    }
    public void getPixels(short[] dst,int offset,int scan,int x,int y,int w,int h,int format){
        throw new UnsupportedOperationException("Offline tile conversion is not part of runtime");
    }
}
