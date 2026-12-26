package com.peachice.whitedragon;

import android.content.Context;
import android.graphics.Paint;
import android.graphics.RectF;
import android.os.SystemClock;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;
import java.lang.reflect.Field;
import java.util.concurrent.atomic.AtomicLong;
import java.io.File;
import javax.imageio.ImageIO;
import javax.swing.SwingUtilities;

/** Real lottery renderer: clean frame and repeated clipped repaints must agree.
 * No art tint can escape from key presses, modal or dealer poses into the stage. */
public final class LotteryColorStabilityTest{
    static void check(boolean yes,String msg){if(!yes)throw new AssertionError(msg);}
    static void opened(LotteryView v,long elapsed)throws Exception{Field f=LotteryView.class.getDeclaredField("opened");f.setAccessible(true);f.setLong(v,SystemClock.uptimeMillis()-elapsed);}
    static void poison(LotteryView v,String field)throws Exception{
        Field f=LotteryView.class.getDeclaredField(field);f.setAccessible(true);
        Paint p=(Paint)f.get(v);p.setColor(0x02ee0022);p.setAlpha(3);p.setStyle(Paint.Style.STROKE);
    }
    static int pixel(BufferedImage a,LotteryStageGeometry g,float x,float y){return a.getRGB(Math.round(g.ox+x*g.scale),Math.round(g.oy+y*g.scale));}
    static void compareSamples(BufferedImage a,BufferedImage b,LotteryStageGeometry g,String why){
        for(float y:new float[]{50,170,290,410,500})for(float x:new float[]{2,g.lw-3}){
            check(pixel(a,g,x,y)==pixel(b,g,x,y),why+" @ "+x+"/"+y);
        }
    }
    static void compareImages(BufferedImage a,BufferedImage b,String why){
        check(a.getWidth()==b.getWidth()&&a.getHeight()==b.getHeight(),"dimensions");
        for(int y=0;y<a.getHeight();y++)for(int x=0;x<a.getWidth();x++)check(a.getRGB(x,y)==b.getRGB(x,y),why+" @ "+x+"/"+y);
    }
    static void renderClip(LotteryView view,BufferedImage target,Rectangle clip){Graphics2D g=target.createGraphics();try{g.setClip(clip);view.paint(g);}finally{g.dispose();}}
    static void save(BufferedImage image,String dir,String name)throws Exception{if(dir==null)return;File d=new File(dir);d.mkdirs();ImageIO.write(image,"PNG",new File(d,name+".png"));}
    static void run(String dir)throws Exception{
        for(int[] size:new int[][]{{380,740},{900,550},{1047,792}}){
            CareModel care=new CareModel();care.coins=50000;AtomicLong wall=new AtomicLong(1800000000000L);
            LotteryView v=new LotteryView(new Context(),care,new WorkshopEconomy(),new LotteryModel(42),()->{},result->{},wall::get);
            v.openSceneMode(false);v.setSize(size[0],size[1]);v.doLayout();
            check(v.isOpaque(),"opaque stage, not a translucent repaint child");
            LotteryStageGeometry g=new LotteryStageGeometry(size[0],size[1],v.wide(size[0]),false);
            opened(v,0);BufferedImage normal=LotterySceneUiTest.draw(v);
            check(v.assetsReady(),"actual real scene art");save(normal,dir,"normal-"+size[0]);
            poison(v,"p");poison(v,"bitmapPaint");opened(v,0);
            compareImages(normal,LotterySceneUiTest.draw(v),"paint state restored");
            // Simulate native repeated dirty clips over a previously rendered surface.
            for(int i=0;i<12;i++){opened(v,0);renderClip(v,normal,new Rectangle(size[0]/4,size[1]/3,size[0]/2,size[1]/2));}
            opened(v,0);compareImages(normal,LotterySceneUiTest.draw(v),"dirty repaint never accumulates color");
            // Only actor/speech pixels may differ when changing the idle expression.
            opened(v,4500);BufferedImage pose=LotterySceneUiTest.draw(v);
            compareSamples(normal,pose,g,"idle pose cannot recolor stage border");
            int changed=0;for(int y=0;y<size[1];y++)for(int x=0;x<size[0];x++)if(normal.getRGB(x,y)!=pose.getRGB(x,y)){changed++;float lx=(x-g.ox)/g.scale,ly=(y-g.oy)/g.scale;check(g.clerk.child(.465f,.34f,.285f,.197f).contains(lx,ly),"idle color changed outside face: "+lx+"/"+ly);}
            check(changed>20,"expression genuinely changes");save(pose,dir,"pose-"+size[0]);
            RectF key=v.controlBounds(1);LotterySceneUiTest.event(v,MouseEvent.MOUSE_PRESSED,Math.round(key.centerX()),Math.round(key.centerY()));
            opened(v,0);BufferedImage pressed=LotterySceneUiTest.draw(v);compareSamples(normal,pressed,g,"pressed key cannot shrink/recolor stage");
            LotterySceneUiTest.event(v,MouseEvent.MOUSE_RELEASED,Math.round(key.centerX()),Math.round(key.centerY()));opened(v,0);BufferedImage selection=LotterySceneUiTest.draw(v);compareSamples(normal,selection,g,"selection changes only controls");
            LotterySceneUiTest.tap(v,LotteryView.INFO);opened(v,0);BufferedImage modal=LotterySceneUiTest.draw(v);save(modal,dir,"modal-"+size[0]);
            // Outside the board the overlay is a neutral black scrim, never a purple/color tint.
            int base=pixel(selection,g,2,290),dim=pixel(modal,g,2,290);
            for(int shift:new int[]{0,8,16}){int channel=(base>>shift)&255,actual=(dim>>shift)&255;check(Math.abs(actual-Math.round(channel*(255-0x38)/255f))<=2,"neutral modal scrim channel "+shift);}
            LotterySceneUiTest.tap(v,LotteryView.CLOSE);opened(v,0);compareImages(selection,LotterySceneUiTest.draw(v),"modal close restores exact scene");
        }
        System.out.println("PASS lottery color: 3 actual raster layouts, paint-state reset, 36 dirty clip repaints, idle poses, press, selection, neutral modal and pixel-identical close.");
    }
    public static void main(String[] args)throws Exception{SwingUtilities.invokeAndWait(()->{try{run(args.length>0?args[0]:null);}catch(Throwable t){t.printStackTrace();System.exit(1);}});System.exit(0);}
}
