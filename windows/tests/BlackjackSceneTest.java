package com.peachice.whitedragon;
import android.content.Context;
import java.awt.*;
import java.awt.event.*;
import java.awt.image.BufferedImage;
import java.nio.file.*;
import javax.imageio.ImageIO;
import javax.swing.SwingUtilities;
import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;

public final class BlackjackSceneTest {
    static BlackjackSceneView find(Component c){if(c instanceof BlackjackSceneView)return (BlackjackSceneView)c;if(c instanceof Container)for(Component k:((Container)c).getComponents()){BlackjackSceneView v=find(k);if(v!=null)return v;}return null;}
    static void layout(CasinoPanel p,int width){p.setSize(width,p.measureFor(width).height);p.doLayout();}
    static void tap(BlackjackSceneView scene,int id){
        float[] point=scene.actionPoint(id);int x=Math.round(point[0]),y=Math.round(point[1]);
        MouseEvent d=new MouseEvent(scene,MouseEvent.MOUSE_PRESSED,10,0,x,y,x+1,y+1,1,false,MouseEvent.BUTTON1);
        MouseEvent u=new MouseEvent(scene,MouseEvent.MOUSE_RELEASED,20,0,x,y,x+1,y+1,1,false,MouseEvent.BUTTON1);
        for(MouseListener l:scene.getMouseListeners())l.mousePressed(d);for(MouseListener l:scene.getMouseListeners())l.mouseReleased(u);if(id==BlackjackSceneView.DEAL)scene.advanceAnimation(System.nanoTime()+2000000000L);
    }
    static void render(CasinoPanel p,int width,String name)throws Exception{layout(p,width);BufferedImage bi=new BufferedImage(width,p.getHeight(),BufferedImage.TYPE_INT_ARGB);Graphics2D g=bi.createGraphics();p.paint(g);g.dispose();ImageIO.write(bi,"PNG",Paths.get("previews",name+".png").toFile());}
    static void check(boolean condition,String msg){if(!condition)throw new AssertionError(msg);}
    static int seedFor(int kind){
        for(int seed=0;seed<5000;seed++){CareModel c=new CareModel();c.coins=200000;CasinoModel m=new CasinoModel(new Random(seed));m.startBlackjack(c,1000);
            if(kind==0&&m.mode()==CasinoModel.BLACKJACK&&m.canSplit(c))return seed;
            if(kind==1&&m.mode()==CasinoModel.BLACKJACK&&m.canDouble(c))return seed;
            if(kind==4&&m.mode()==CasinoModel.BLACKJACK)return seed;
            if(kind>=2){boolean active=m.mode()==CasinoModel.BLACKJACK;if(!active)continue;m.stand(c);CasinoModel.Settlement r=m.consumeSettlement();if(r!=null&&(kind==2?r.received>r.spent:r.received<r.spent))return seed;}
        }throw new AssertionError("seed");
    }
    public static void main(String[] args)throws Exception{Throwable[] failure={null};SwingUtilities.invokeAndWait(()->{try{
        for(int width:new int[]{320,890})for(int kind=0;kind<5;kind++){
            CareModel c=new CareModel();c.coins=200000;CasinoModel m=new CasinoModel(new Random(seedFor(kind)));AtomicInteger saves=new AtomicInteger();ArrayList<ActivityResult> ledger=new ArrayList<>();
            CasinoPanel p=new CasinoPanel(new Context(),c,m,saves::incrementAndGet,ledger::add);p.openSceneMode(CasinoPanel.BJ);
            render(p,width,"blackjack-"+width+"-idle");BlackjackSceneView v=find(p);check(v!=null&&v.assetsReady(),"assets or entry");tap(v,BlackjackSceneView.DEAL);
            check(saves.get()==1&&m.mode()==CasinoModel.BLACKJACK&&v.visibleDealerCount()==1,"deal or hidden card");render(p,width,"blackjack-"+width+"-active");
            if(kind==0){check(v.actionEnabled(BlackjackSceneView.SPLIT),"split not available");tap(v,BlackjackSceneView.SPLIT);}
            else if(kind==1){check(v.actionEnabled(BlackjackSceneView.DOUBLE),"double not available");tap(v,BlackjackSceneView.DOUBLE);}
            else if(kind==4)tap(v,BlackjackSceneView.HIT);else tap(v,BlackjackSceneView.STAND);
            if(m.mode()==CasinoModel.BLACKJACK){p=new CasinoPanel(new Context(),c,m,saves::incrementAndGet,ledger::add);layout(p,width);v=find(p);check(v.visibleDealerCount()==1,"resume hidden hole card");render(p,width,"blackjack-"+width+"-resume");while(m.mode()==CasinoModel.BLACKJACK)tap(v,BlackjackSceneView.STAND);}
            check(v.resultOpen()&&ledger.size()==1,"single modal settlement");check(v.visibleDealerCount()>=2&&v.visibleFinalHandCount()>=1,"actual public final cards");
            int oldSaves=saves.get(),oldCoins=c.coins;tap(v,BlackjackSceneView.DEAL);tap(v,BlackjackSceneView.HIT);check(v.resultOpen()&&saves.get()==oldSaves&&c.coins==oldCoins,"click through modal");
            render(p,width,"blackjack-"+width+"-result-"+kind);tap(v,BlackjackSceneView.CLOSE);check(!v.resultOpen()&&v.actionEnabled(BlackjackSceneView.DEAL),"close and new deal");tap(v,BlackjackSceneView.DEAL);check(saves.get()==oldSaves+1,"second explicit deal");
        }
        System.out.println("PASS blackjack real scene: 320/890, split/double/hit/stand, active resume, no hole disclosure, settlement once, modal and new round.");
    }catch(Throwable e){failure[0]=e;e.printStackTrace();}});System.exit(failure[0]==null?0:1);}
}
