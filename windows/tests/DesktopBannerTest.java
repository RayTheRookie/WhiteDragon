package com.peachice.whitedragon;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.util.Random;
/** A high-contrast synthetic image proves the original pixels are not masked. */
public final class DesktopBannerTest {
    static void check(boolean ok,String text){if(!ok)throw new AssertionError(text);}
    public static void main(String[] args){
        BufferedImage src=new BufferedImage(360,108,BufferedImage.TYPE_INT_ARGB);
        Random r=new Random(19);
        for(int y=0;y<108;y++)for(int x=0;x<360;x++)src.setRGB(x,y,0xff000000|r.nextInt(0x1000000));
        for(int[] size:new int[][]{{310,125},{600,141},{757,175},{1100,220},{450,190},{650,130}}){
            int w=size[0],h=size[1],radius=18;
            Rectangle a=DesktopBanner.artworkBounds(w,h,radius,src);
            check(a.x>0&&a.y>=0&&a.x+a.width<=w&&a.y+a.height<=h,"art bounds");
            check(Math.abs(a.width/(double)a.height-src.getWidth()/(double)src.getHeight())<.09,"aspect ratio");
            BufferedImage expected=DesktopBanner.fitArtwork(src,a.width,a.height),actual=DesktopBanner.renderBackdrop(src,w,h,0xfff8f4ff,radius);
            for(int y=0;y<a.height;y++)for(int x=0;x<a.width;x++)check(actual.getRGB(a.x+x,a.y+y)==expected.getRGB(x,y),"original blurred, faded or cropped at "+x+","+y);
            int y=a.y+a.height/2;
            int first=actual.getRGB(a.x-1,y),edge=actual.getRGB(a.x,y);check(channelDiff(first,edge)<15,"visible seam "+first+"/"+edge);
            int left=actual.getRGB(Math.max(24,a.x/3),h/2);check(left!=0xfff8f4ff,"no extracted palette at text side");
        }
        // Casino-specific stacked mode preserves source aspect at full width
        // and joins the tint just below the untouched image.
        for(int w:new int[]{285,390,421,560,900}){
            int radius=18,artH=(int)Math.round(w*108.0/360),h=artH+96;
            BufferedImage actual=DesktopBanner.renderStackedBackdrop(src,w,h,0xfff7efff,radius);
            BufferedImage expected=DesktopBanner.fitArtwork(src,w,artH);
            for(int y=radius+2;y<artH;y++)for(int x=2;x<w-2;x++)check(actual.getRGB(x,y)==expected.getRGB(x,y),"stacked cropped or blurred original");
            for(int y=radius+2;y<h-radius-2;y++)check((actual.getRGB(1,y)>>>24)>220&&(actual.getRGB(w-2,y)>>>24)>220,"stacked side inset");
            check(channelDiff(actual.getRGB(w/2,artH-1),actual.getRGB(w/2,artH))<=2,"stacked bottom seam");
        }
        BufferedImage impulse=new BufferedImage(35,35,BufferedImage.TYPE_INT_ARGB);
        Graphics2D g=impulse.createGraphics();g.setColor(Color.BLACK);g.fillRect(0,0,35,35);g.dispose();impulse.setRGB(17,17,0xffffffff);
        BufferedImage blur=DesktopBanner.gaussian(impulse,2);
        int c=blur.getRGB(17,17)&255;check(c>0&&c<255&&(blur.getRGB(18,17)&255)==(blur.getRGB(17,18)&255),"Gaussian impulse");
        System.out.println("PASS: six aspect ratios, every original fitted pixel untouched, edge joins continuous, extracted color field, real Gaussian kernel.");
    }
    static int channelDiff(int a,int b){return Math.max(Math.abs((a&255)-(b&255)),Math.max(Math.abs(((a>>8)&255)-((b>>8)&255)),Math.abs(((a>>16)&255)-((b>>16)&255))));}
}
