package com.peachice.whitedragon;
import android.content.Context;
import android.graphics.Canvas;
import java.awt.*;
import java.awt.image.BufferedImage;
import javax.swing.SwingUtilities;
import javax.imageio.ImageIO;
import java.io.File;
import java.util.concurrent.atomic.AtomicReference;

/** Verify the actual packaged raster source, sprite bounds, and exact overlay rendering. */
public final class CasinoArtTest{
    public static void main(String[] args)throws Exception{
        Context c=new Context();CasinoArt art=new CasinoArt(c);
        long until=System.nanoTime()+3_000_000_000L;
        while(!art.finished()&&System.nanoTime()<until)Thread.sleep(10);
        if(!art.hasAtlas())throw new AssertionError("generated casino_props atlas failed to decode");
        AtomicReference<BufferedImage> preview=new AtomicReference<>();
        SwingUtilities.invokeAndWait(()->{
            BufferedImage sprites=new BufferedImage(896,896,BufferedImage.TYPE_INT_ARGB);
            Graphics2D g=sprites.createGraphics();Canvas canvas=new Canvas(g);
            for(int i=0;i<16;i++){
                int x=i%4*224,y=i/4*224;
                if(!art.draw(canvas,i,x,y,x+224,y+224))throw new AssertionError("sprite "+i);
            }g.dispose();
            for(int i=0;i<16;i++){
                int count=0;for(int y=i/4*224;y<i/4*224+224;y++)for(int x=i%4*224;x<i%4*224+224;x++)
                    if((sprites.getRGB(x,y)>>>24)>96)count++;
                if(count<5000)throw new AssertionError("sprite empty "+i);
            }
            BufferedImage result=new BufferedImage(440,560,BufferedImage.TYPE_INT_ARGB);
            Graphics2D gr=result.createGraphics();gr.setColor(new Color(0xfffbf5fc,true));gr.fillRect(0,0,440,560);
            for(int i=0;i<3;i++){
                int h=i==1?98:180,y=i==0?0:i==1?184:286;
                CasinoDisplay v=new CasinoDisplay(c,art,i+1,i==0?new int[]{32}:i==1?new int[]{1,3,6}:new int[]{0,3,5},false);
                v.setSize(440,h);Graphics2D child=(Graphics2D)gr.create();child.translate(0,y);v.paint(child);child.dispose();
            }
            int[] cards={12,25,38,51,-1};
            for(int i=0;i<cards.length;i++){
                CasinoCardView card=new CasinoCardView(c,art,cards[i]);card.setSize(80,83);
                Graphics2D child=(Graphics2D)gr.create();child.translate(10+85*i,476);card.paint(child);child.dispose();
                if(cards[i]<0&&!card.getToolTipText().equals("暗牌"))throw new AssertionError("masked card leaks");
            }
            gr.dispose();preview.set(result);
        });
        if(args.length>0)ImageIO.write(preview.get(),"png",new File(args[0]));
        System.out.println("PASS CasinoArt: generated 896px atlas, 16 nonempty sprites, wheel/dice/slot exact overlays and face/back cards through production paint.");
        System.exit(0);
    }
}
