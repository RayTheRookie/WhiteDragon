package com.peachice.whitedragon;
import android.content.Context;
import android.graphics.RectF;
import java.awt.*;
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;
import java.io.File;
import javax.imageio.ImageIO;
import javax.swing.SwingUtilities;
import java.util.*;
public final class SlotSceneUiTest {
    static void check(boolean ok,String s){if(!ok)throw new AssertionError(s);}
    static BufferedImage draw(SlotSceneView v){BufferedImage b=new BufferedImage(v.getWidth(),v.getHeight(),BufferedImage.TYPE_INT_ARGB);Graphics2D g=b.createGraphics();v.paint(g);g.dispose();return b;}
    static void event(SlotSceneView v,int ev,int x,int y){v.dispatchEvent(new MouseEvent(v,ev,System.currentTimeMillis(),0,x,y,1,false,MouseEvent.BUTTON1));}
    static void tap(SlotSceneView v,int id){RectF r=v.controlBounds(id);check(r!=null,"no control "+id);int x=Math.round(r.centerX()),y=Math.round(r.centerY());event(v,MouseEvent.MOUSE_PRESSED,x,y);event(v,MouseEvent.MOUSE_RELEASED,x,y);draw(v);}
    static void capture(SlotSceneView v,String path,String name)throws Exception{if(path!=null){File d=new File(path);d.mkdirs();ImageIO.write(draw(v),"PNG",new File(d,name+".png"));}}
    static void run(String path)throws Exception{
        long all=0;for(int a:CasinoModel.REEL)for(int b:CasinoModel.REEL)for(int c:CasinoModel.REEL)all+=CasinoModel.slotGross(a,b,c);
        check(all==3852,"exact 4096-stop payout table "+all);
        int[] ids={SlotSceneView.MINUS100,SlotSceneView.MINUS1000,SlotSceneView.PLUS100,SlotSceneView.PLUS1000,SlotSceneView.LEVER,SlotSceneView.INFO};
        for(int[] size:new int[][]{{330,640},{360,625},{800,550},{960,640}}){
            CareModel c=new CareModel();c.coins=150000;int seed=22;CasinoModel m=new CasinoModel(new Random(seed));int[] calls={0,0};CasinoPanel panel=new CasinoPanel(new Context(),c,m,()->calls[0]++,e->calls[1]++);
            panel.openSceneMode(CasinoPanel.SLOTS);check(panel.getComponentCount()==1&&panel.getComponent(0) instanceof SlotSceneView,"native page route");SlotSceneView v=(SlotSceneView)panel.getComponent(0);
            v.setSize(size[0],size[1]);v.doLayout();v.syncSizeHook();draw(v);check(v.assetsReady(),"missing generated asset");
            for(int id:ids){RectF r=v.controlBounds(id);check(r!=null&&r.left>=0&&r.top>=0&&r.right<=v.getWidth()&&r.bottom<=v.getHeight(),"control clipped "+id);}
            capture(v,path,"idle-"+size[0]);v.opened=android.os.SystemClock.uptimeMillis()-10000;capture(v,path,"speech-"+size[0]);tap(v,SlotSceneView.INFO);check(v.information&&v.controlBounds(SlotSceneView.LEVER)==null,"info modal");capture(v,path,"info-"+size[0]);tap(v,SlotSceneView.CLOSE);
            tap(v,SlotSceneView.PLUS1000);check(v.stake==2000&&calls[0]==0,"stake no mutation");
            RectF pull=v.controlBounds(SlotSceneView.LEVER);event(v,MouseEvent.MOUSE_PRESSED,(int)pull.centerX(),(int)pull.centerY());event(v,MouseEvent.MOUSE_RELEASED,1,1);check(calls[0]==0,"cancelled pull");
            Random expected=new Random(seed);int[] symbols={CasinoModel.REEL[expected.nextInt(16)],CasinoModel.REEL[expected.nextInt(16)],CasinoModel.REEL[expected.nextInt(16)]};
            int before=c.coins;tap(v,SlotSceneView.LEVER);check(v.spinning()&&calls[0]==1&&calls[1]==1,"exactly one settlement saved first");check(Arrays.equals(v.round.symbols,symbols),"exact RNG");check(c.coins==before-2000+2000*CasinoModel.slotGross(symbols[0],symbols[1],symbols[2]),"original ledger");
            long start=v.started;check(v.stopped(start)==0&&v.stopped(start+850)==1&&v.stopped(start+1450)==2&&v.stopped(start+2050)==3,"successive reel stops");
            check(v.visibleSymbol(0,start+850)==symbols[0]&&v.visibleSymbol(1,start+850)==-1,"unrevealed symbols hidden");
            tap(v,SlotSceneView.LEVER);check(calls[0]==1,"double click cannot settle");capture(v,path,"moving-"+size[0]);
            v.started=android.os.SystemClock.uptimeMillis()-SlotSceneView.RESULT_AT-1;draw(v);check(v.result&&v.controlBounds(SlotSceneView.LEVER)==null,"modal exclusive");capture(v,path,"result-"+size[0]);tap(v,SlotSceneView.CLOSE);check(!v.result&&v.round==null&&calls[0]==1,"clear once");
            tap(v,SlotSceneView.LEVER);check(calls[0]==2&&calls[1]==2,"new intentional round");
            CasinoPanel fresh=new CasinoPanel(new Context(),c,m,()->calls[0]++,e->calls[1]++);fresh.openSceneMode(CasinoPanel.SLOTS);SlotSceneView reopened=(SlotSceneView)fresh.getComponent(0);check(!reopened.spinning()&&!reopened.result&&m.consumeSettlement()==null&&calls[0]==2,"reopen cannot replay");
        }
        System.out.println("PASS SlotSceneUiTest: four sizes, real press/release, info, pull cancellation, deterministic stops, 4096 exact payouts, modal, persistence and reopen.");
    }
    public static void main(String[] args)throws Exception{SwingUtilities.invokeAndWait(()->{try{run(args.length==0?null:args[0]);}catch(Throwable t){t.printStackTrace();System.exit(1);}});System.exit(0);}
}