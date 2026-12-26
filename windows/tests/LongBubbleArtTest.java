package com.peachice.whitedragon;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.nio.file.Path;
import javax.imageio.ImageIO;

/** Actual Windows ChatLine drawing with long mixed Chinese/Latin text. */
public final class LongBubbleArtTest {
    static void check(boolean ok,String msg){if(!ok)throw new AssertionError(msg);}
    static final int W=236;
    static final String SHORT="\u7238\u7238\uff0c\u4eca\u5929\u4e5f\u5f88\u5f00\u5fc3\u5440\uff01";
    static final String SAMPLE="\u5c0f\u9f99\u5728\u8fd9\u91cc\u4e3a\u7238\u7238\u52a0\u6cb9\uff01AB-123 GPT \u4eca\u5929\u6709\u4ec0\u4e48\u6709\u8da3\u7684\u4e8b\u60c5\u5417\uff1f";
    static String repeat(int count){StringBuilder b=new StringBuilder();for(int i=0;i<count;i++)b.append(SAMPLE).append(' ');return b.toString();}
    static BufferedImage render(ComicBubble.ChatLine line,int w,int h){
        line.setSize(w,h);line.doLayout();
        BufferedImage out=new BufferedImage(w,h,BufferedImage.TYPE_INT_ARGB);
        Graphics2D g=out.createGraphics();line.paint(g);g.dispose();return out;
    }
    static BufferedImage art(Context c,int skin,int h)throws Exception{
        Bitmap b;try(java.io.InputStream i=c.getAssets().open("bubble_skin_"+skin+".webp")){b=BitmapFactory.decodeStream(i);}
        BufferedImage im=new BufferedImage(W,h,BufferedImage.TYPE_INT_ARGB);Graphics2D g=im.createGraphics();
        check(LongBubbleArt.draw(new Canvas(g),b,skin,new RectF(0,0,W,h),new Paint(Paint.ANTI_ALIAS_FLAG)),"actual long renderer");
        g.dispose();return im;
    }
    public static void main(String[] args)throws Exception{
        Path out=Path.of(args[0]);java.nio.file.Files.createDirectories(out);
        Context c=new Context();int tested=0;
        for(int skin:new int[]{1,3,4,5}){
            BufferedImage med=art(c,skin,180),tall=art(c,skin,600);
            int top=Math.round(LongBubbleArt.seam(skin)*W/640f),bottom=Math.round((256-LongBubbleArt.seam(skin)-2)*W/640f);
            for(int y=0;y<top-1;y++)for(int x=0;x<W;x++)check(med.getRGB(x,y)==tall.getRGB(x,y),"top art scaled or misplaced "+skin);
            for(int y=0;y<bottom-1;y++)for(int x=0;x<W;x++)check(med.getRGB(x,med.getHeight()-1-y)==tall.getRGB(x,tall.getHeight()-1-y),"bottom art scaled or misplaced "+skin);
            for(int font:new int[]{0,1,2,3,4,5})for(String text:new String[]{SHORT,repeat(2),repeat(8)}){
                ComicBubble.ChatLine line=new ComicBubble.ChatLine(c,skin);
                check(line.hasArt(),"missing art "+skin);line.setText(text);line.setTypeface(ComicBubble.font(c,font));line.setTextSize(14);line.setTextColor(ComicBubble.textColor(skin));
                line.prepareTextWidth(W);int measured=line.measureFor(W).height;
                int h=line.finishTextHeight(W,measured);
                check(line.measureFor(W).height<=h,"chat content clipped "+skin+"/"+font+" "+line.measureFor(W).height+">"+h);
                check(line.getText().toString().equals(text),"content modified");
                BufferedImage im=render(line,W,h);
                if(font==0)ImageIO.write(im,"png",out.resolve("skin"+skin+"-"+text.length()+".png").toFile());
                tested++;
            }
        }
        System.out.println("LongBubbleArtTest: "+tested+" actual ChatLine cases, all 4 artwork caps invariant to 180/600 heights");
    }
}
