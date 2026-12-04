package com.nokia.mid.ui;
import javax.microedition.lcdui.*;
public final class DirectUtils {
    public static DirectGraphics getDirectGraphics(Graphics g){return new DirectGraphics(g);}
    public static Image createImage(int w,int h,int argb){Image image=Image.createImage(w,h);image.bitmap.eraseColor(argb);return image;}
}
