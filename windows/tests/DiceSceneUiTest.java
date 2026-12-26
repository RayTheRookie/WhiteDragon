package com.peachice.whitedragon;
import android.content.Context;
import android.graphics.RectF;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.awt.event.MouseEvent;
import java.io.File;
import javax.imageio.ImageIO;
import javax.swing.SwingUtilities;
import java.util.*;
/** Real CasinoPanel game selection, AWT press/release, UI paint, and existing economy model. */
public final class DiceSceneUiTest {
    static void check(boolean b,String msg){if(!b)throw new AssertionError(msg);}
    static final int[] ALL_IDS={DiceSceneView.TYPE,DiceSceneView.TYPE+7,DiceSceneView.PREV5,DiceSceneView.PREV,DiceSceneView.NEXT,DiceSceneView.NEXT5,DiceSceneView.MINUS1000,DiceSceneView.MINUS100,DiceSceneView.PLUS100,DiceSceneView.PLUS1000,DiceSceneView.MINIMUM,DiceSceneView.MAXIMUM,DiceSceneView.SHAKE};
    static void layout(DiceSceneView v,int w,int h){v.setSize(w,h);v.doLayout();v.syncSizeHook();}
    static BufferedImage draw(DiceSceneView v){BufferedImage b=new BufferedImage(v.getWidth(),v.getHeight(),BufferedImage.TYPE_INT_ARGB_PRE);Graphics2D g=b.createGraphics();try{v.paint(g);}finally{g.dispose();}return b;}
    static void click(DiceSceneView v,int id){
        RectF r=v.controlBounds(id);check(r!=null,"missing control "+id);
        int x=Math.round(r.centerX()),y=Math.round(r.centerY());
        v.dispatchEvent(new MouseEvent(v,MouseEvent.MOUSE_PRESSED,System.currentTimeMillis(),0,x,y,1,false,MouseEvent.BUTTON1));
        v.dispatchEvent(new MouseEvent(v,MouseEvent.MOUSE_RELEASED,System.currentTimeMillis(),0,x,y,1,false,MouseEvent.BUTTON1));
        draw(v);
    }
    static void capture(DiceSceneView v,String dir,String name)throws Exception{if(dir!=null){File d=new File(dir);d.mkdirs();ImageIO.write(draw(v),"PNG",new File(d,name+".png"));}}
    static void run(String dir)throws Exception{
        for(int[] size:new int[][]{{360,740},{800,550},{960,640},{330,678}}){
            final int seed=22;
            CareModel care=new CareModel();care.coins=50000;
            CasinoModel model=new CasinoModel(new Random(seed));int[] saves={0},events={0};
            CasinoPanel panel=new CasinoPanel(new Context(),care,model,()->saves[0]++,result->events[0]++);
            panel.openSceneMode(CasinoPanel.DICE);
            check(panel.getComponentCount()==1&&panel.getComponent(0) instanceof DiceSceneView,"dedicated scene entry");
            DiceSceneView v=(DiceSceneView)panel.getComponent(0);
            layout(v,size[0],size[1]);draw(v);check(v.assetsReady(),"generated art missing");
            for(int id:ALL_IDS){RectF r=v.controlBounds(id);check(r!=null&&r.left>=0&&r.top>=0&&r.right<=v.getWidth()+.1&&r.bottom<=v.getHeight()+.1,"offscreen control "+id+" at "+Arrays.toString(size));}
            capture(v,dir,"idle-"+size[0]);
            // Leave a pending press and release outside. A cancelled press must not place a wager.
            RectF b=v.controlBounds(DiceSceneView.SHAKE);int bx=Math.round(b.centerX()),by=Math.round(b.centerY());
            v.dispatchEvent(new MouseEvent(v,MouseEvent.MOUSE_PRESSED,1,0,bx,by,1,false,MouseEvent.BUTTON1));
            v.dispatchEvent(new MouseEvent(v,MouseEvent.MOUSE_RELEASED,2,0,1,1,1,false,MouseEvent.BUTTON1));
            check(saves[0]==0&&!v.shaking(),"cancelled press placed a bet");
            // Fixed seed and original default big wager at stake 1000.
            Random expect=new Random(seed);int[] expected={1+expect.nextInt(6),1+expect.nextInt(6),1+expect.nextInt(6)};
            int gross=CasinoModel.diceBets(0).get(0).grossMultiple(expected[0],expected[1],expected[2]);
            int before=care.coins;click(v,DiceSceneView.SHAKE);
            check(v.shaking()&&v.revealedFaces()==null&&saves[0]==1&&events[0]==1,"commit once before animation");
            check(care.coins==before-1000+gross*1000,"original payout");
            check(v.poseFor(v.shakeStart())==1&&v.poseFor(v.shakeStart()+240)==2,"visible shake poses");capture(v,dir,"shake-"+size[0]);
            click(v,DiceSceneView.TYPE+7);check(v.shaking()&&saves[0]==1,"controls locked while shaking");
            click(v,DiceSceneView.STOP);
            check(v.resultVisible()&&Arrays.equals(expected,v.revealedFaces())&&saves[0]==1&&events[0]==1,"stop reveals exact settled dice");
            check(v.controlBounds(DiceSceneView.SHAKE)==null&&v.controlBounds(DiceSceneView.DISMISS)!=null,"modal exclusively captures controls");
            capture(v,dir,"result-"+size[0]);
            click(v,DiceSceneView.DISMISS);check(!v.resultVisible()&&saves[0]==1,"dismiss no mutation");
            // Each category and every indexed selection is reachable through next, with no bet.
            for(int type=0;type<8;type++){click(v,DiceSceneView.TYPE+type);for(int i=1;i<CasinoModel.diceBets(type).size();i++)click(v,DiceSceneView.NEXT);}
            check(saves[0]==1,"selection changes economy");
            if(size[0]==800){click(v,DiceSceneView.SHAKE);check(v.shaking()&&saves[0]==2&&events[0]==2,"second committed round");CasinoPanel reopened=new CasinoPanel(new Context(),care,model,()->saves[0]++,result->events[0]++);reopened.openSceneMode(CasinoPanel.DICE);DiceSceneView fresh=(DiceSceneView)reopened.getComponent(0);layout(fresh,800,550);draw(fresh);check(!fresh.shaking()&&!fresh.resultVisible()&&model.consumeSettlement()==null&&saves[0]==2,"reopening cannot replay settlement");click(v,DiceSceneView.STOP);check(v.resultVisible()&&saves[0]==2&&events[0]==2,"old presentation stop cannot settle again");}
            System.out.println("PASS native scene "+size[0]+"x"+size[1]+": press/release, selection, one settlement, reveal "+Arrays.toString(expected));
        }
    }
    public static void main(String[] args)throws Exception{
        try{SwingUtilities.invokeAndWait(()->{try{run(args.length>0?args[0]:null);}catch(Exception ex){throw new RuntimeException(ex);}});System.exit(0);}
        catch(Throwable ex){ex.printStackTrace();System.exit(1);}
    }
}
