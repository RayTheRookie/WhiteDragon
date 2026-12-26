package com.peachice.whitedragon;

import android.content.Context;
import java.awt.*;
import java.awt.event.*;
import java.awt.image.BufferedImage;
import java.nio.file.*;
import javax.imageio.ImageIO;
import javax.swing.SwingUtilities;
import java.util.Random;
import java.util.concurrent.atomic.AtomicInteger;

/** Actual native mouse dispatch, wager then deal; presentation delay never changes model. */
public final class BlackjackLayoutInputTest {
    static void ok(boolean value,String msg){if(!value)throw new AssertionError(msg);}
    static void send(BlackjackSceneView v,int action,float[] p){int x=Math.round(p[0]),y=Math.round(p[1]);MouseEvent e=new MouseEvent(v,action,System.currentTimeMillis(),0,x,y,x+1,y+1,1,false,MouseEvent.BUTTON1);v.dispatchEvent(e);}
    static void raw(BlackjackSceneView v,int id){float[] p=v.actionPoint(id);send(v,MouseEvent.MOUSE_PRESSED,p);send(v,MouseEvent.MOUSE_RELEASED,p);}
    static void paint(CasinoPanel p,int w,int h,String name)throws Exception{p.setSize(w,h);p.doLayout();BufferedImage bi=new BufferedImage(w,h,BufferedImage.TYPE_INT_ARGB);Graphics2D g=bi.createGraphics();p.paint(g);g.dispose();ImageIO.write(bi,"PNG",Paths.get("previews",name+".png").toFile());}
    static int naturalSeed(){for(int seed=0;seed<1000;seed++){CareModel c=new CareModel();c.coins=200000;CasinoModel m=new CasinoModel(new Random(seed));m.startBlackjack(c,2000);if(m.mode()==CasinoModel.NONE)return seed;}throw new AssertionError("no natural");}
    static void verifyInitialModel(){
        int naturallyDone=0,wins=0,losses=0,pushes=0;
        for(int seed=0;seed<6000;seed++){CareModel c=new CareModel();c.coins=200000;CasinoModel m=new CasinoModel(new Random(seed));
            ok(m.startBlackjack(c,2000),"model deal");CasinoModel.Settlement s=m.consumeSettlement();
            if(m.mode()==CasinoModel.NONE){naturallyDone++;ok(s!=null&&(s.publicNumbers[0]==21||s.publicNumbers[1]==21),"non-natural settled at initial deal");if(s.received>s.spent)wins++;else if(s.received<s.spent)losses++;else pushes++;}
            else {ok(s==null&&m.blackjack().hands.get(0).cards.size()==2&&m.blackjack().dealer.size()==2&&c.coins==198000,"initial normal deal not active");}
        }ok(naturallyDone>0&&wins>0&&losses>0&&pushes>0,"natural outcomes");System.out.println("Natural-only initial settlement across 6000 seeds: "+naturallyDone+"; win/loss/push "+wins+"/"+losses+"/"+pushes);
    }
    public static void main(String[] args)throws Exception{Throwable[] fail={null};SwingUtilities.invokeAndWait(()->{try{
        verifyInitialModel();
        for(int[] size:new int[][]{{320,400},{800,550},{890,550}}){
            int w=size[0],h=size[1];
            CareModel c=new CareModel();c.coins=200000;CasinoModel m=new CasinoModel(new Random(BlackjackSceneTest.seedFor(4)));AtomicInteger saves=new AtomicInteger();
            CasinoPanel p=new CasinoPanel(new Context(),c,m,saves::incrementAndGet);p.openSceneMode(CasinoPanel.BJ);
            paint(p,w,h,"blackjack491-"+w+"-idle");BlackjackSceneView v=BlackjackSceneTest.find(p);
            ok(v.assetsReady(),"assets");
            float[] deal=v.actionPoint(BlackjackSceneView.DEAL),plus=v.actionPoint(BlackjackSceneView.STAKE+5);
            ok(deal[1]>=0&&deal[1]+v.getY()<h&&plus[1]+v.getY()<h,"visible control center");
            raw(v,BlackjackSceneView.STAKE+5);ok(saves.get()==0&&m.mode()==CasinoModel.NONE,"wager changed model");
            raw(v,BlackjackSceneView.DEAL);ok(m.mode()==CasinoModel.BLACKJACK&&v.dealing()&&saves.get()==1&&c.coins==198000,"non-natural deal not active");
            send(v,MouseEvent.MOUSE_RELEASED,deal);raw(v,BlackjackSceneView.HIT);ok(saves.get()==1&&m.blackjack().current().cards.size()==2,"dealing permits phantom action");
            // A held press from the old phase cannot turn into an action at release.
            float[] hit=v.actionPoint(BlackjackSceneView.HIT);send(v,MouseEvent.MOUSE_PRESSED,hit);
            v.advanceAnimation(System.nanoTime()+1500000000L);send(v,MouseEvent.MOUSE_RELEASED,hit);
            ok(saves.get()==1&&!v.dealing()&&m.mode()==CasinoModel.BLACKJACK&&v.visibleDealerCount()==1,"release crossed phase");
            paint(p,w,h,"blackjack491-"+w+"-active");raw(v,BlackjackSceneView.DEAL);ok(saves.get()==1,"old deal zone overlaps active controls");
            raw(v,BlackjackSceneView.STAND);ok(v.resultOpen()&&saves.get()==2,"explicit stand settles");
            paint(p,w,h,"blackjack491-"+w+"-result");raw(v,BlackjackSceneView.CLOSE);ok(!v.resultOpen()&&v.visibleDealerCount()==0,"stale board after close");
        }
        CareModel c=new CareModel();c.coins=200000;CasinoModel m=new CasinoModel(new Random(naturalSeed()));AtomicInteger saves=new AtomicInteger();CasinoPanel p=new CasinoPanel(new Context(),c,m,saves::incrementAndGet);p.openSceneMode(CasinoPanel.BJ);paint(p,800,550,"blackjack491-natural-before");BlackjackSceneView v=BlackjackSceneTest.find(p);raw(v,BlackjackSceneView.DEAL);
        ok(m.mode()==CasinoModel.NONE&&saves.get()==1&&v.dealing()&&!v.resultOpen(),"natural must visibly deal before result");
        paint(p,800,550,"blackjack491-natural-dealing");v.advanceAnimation(System.nanoTime()+2000000000L);ok(v.resultOpen()&&saves.get()==1,"natural result once");
        paint(p,800,550,"blackjack491-natural-result");System.out.println("PASS native mouse 320/800x550/890; wager then deal, no stale press, no accidental action, natural display and result once.");
    }catch(Throwable t){fail[0]=t;t.printStackTrace();}});System.exit(fail[0]==null?0:1);}
}
