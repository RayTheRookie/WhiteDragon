package com.peachice.whitedragon;

import android.content.Context;
import android.graphics.Bitmap;
import android.view.View;
import android.view.ViewGroup;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.nio.file.*;
import java.util.*;
import javax.imageio.ImageIO;
import javax.swing.SwingUtilities;

/** Verify packaged mode sheets decode to unique crops; render both real lobbies at narrow/normal sizes. */
public final class DistrictModeArtTest {
    static void check(boolean b,String why){if(!b)throw new AssertionError(why);}
    static long signature(Bitmap b){
        long hash=0xcbf29ce484222325L;
        for(int y=0;y<b.getHeight();y+=3)for(int x=0;x<b.getWidth();x+=3){hash^=b.getPixel(x,y);hash*=0x100000001b3L;}
        return hash;
    }
    static void cards(View root,List<DistrictArtCard> found){
        if(root instanceof DistrictArtCard)found.add((DistrictArtCard)root);
        if(root instanceof ViewGroup){ViewGroup g=(ViewGroup)root;for(int i=0;i<g.getChildCount();i++)cards(g.getChildAt(i),found);}
    }
    static void render(View v,int width,int expected,Path out)throws Exception{
        int h=v.measureFor(width).height;v.setSize(width,h);v.doLayout();
        List<DistrictArtCard> mode=new ArrayList<>();cards(v,mode);
        check(mode.size()==expected,"lobby card count "+mode.size());
        for(DistrictArtCard c:mode){
            check(c.getWidth()>=80&&c.getHeight()>=80,"card visible "+c.title());
            check(c.picture.getWidth()>=c.getWidth()-10,"art fills card width "+c.title());
            check(Math.abs(c.picture.getWidth()/(float)c.picture.getHeight()-1.5f)<.09f,"art retains original 3:2 ratio "+c.title());
            java.awt.Point labelTop=SwingUtilities.convertPoint(c.titleLabel,0,0,c.artBody);
            check(labelTop.y>=c.picture.getY()+c.picture.getHeight(),"caption overlaps artwork "+c.title());
            check(c.titleLabel.getWidth()>0&&c.titleLabel.getHeight()>0,"caption visible "+c.title());
            check(c.titleLabel.getText().toString().equals(c.title()),"caption content "+c.title());
        }
        BufferedImage shot=new BufferedImage(width,Math.max(1,h),BufferedImage.TYPE_INT_ARGB);
        Graphics2D graphics=shot.createGraphics();graphics.setColor(new Color(0xfff8f5fa,true));graphics.fillRect(0,0,width,h);v.paint(graphics);graphics.dispose();
        if(out!=null){ImageIO.write(shot,"PNG",out.toFile());}
        System.out.println("PASS rendered mode cards "+expected+" at "+width+"x"+h);
    }
    public static void main(String[] args)throws Exception{
        final Throwable[] error={null};
        SwingUtilities.invokeAndWait(()->{try{
            Context c=new Context();DistrictModeArt art=new DistrictModeArt(c);Set<Long> temple=new HashSet<>(),casino=new HashSet<>();
            for(int i=0;i<6;i++){Bitmap t=art.temple(i),s=art.casino(i);check(t!=null&&s!=null,"missing mode atlas");check(t.getWidth()*2==t.getHeight()*3&&s.getWidth()*2==s.getHeight()*3,"mode crop 3:2, not duplicated panorama");temple.add(signature(t));casino.add(signature(s));}
            check(temple.size()==6&&casino.size()==6,"mode cells genuinely distinct");
            Path out=args.length==0?null:Paths.get(args[0]);if(out!=null)Files.createDirectories(out);
            for(int width:new int[]{300,620}){
                render(new TempleView(c),width,6,out==null?null:out.resolve("temple-"+width+".png"));
                CareModel care=new CareModel();care.coins=200000;
                render(new CasinoPanel(c,care,new CasinoModel(new Random(42)),()->{}),width,5,out==null?null:out.resolve("casino-"+width+".png"));
            }
            System.out.println("PASS 12 unique illustrated mode crops from local art atlases and actual two-column lobbies");
        }catch(Throwable e){error[0]=e;e.printStackTrace();}});
        System.exit(error[0]==null?0:1);
    }
}
