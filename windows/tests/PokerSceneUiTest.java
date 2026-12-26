package com.peachice.whitedragon;
import android.content.Context;
import java.awt.*;
import java.awt.event.*;
import java.awt.image.BufferedImage;
import javax.imageio.ImageIO;
import javax.swing.SwingUtilities;
import java.nio.file.*;
import java.util.*;

public final class PokerSceneUiTest {
    static void check(boolean b,String msg){if(!b)throw new AssertionError(msg);}
    static PokerSceneView find(Component c){if(c instanceof PokerSceneView)return (PokerSceneView)c;if(c instanceof Container)for(Component k:((Container)c).getComponents()){PokerSceneView v=find(k);if(v!=null)return v;}return null;}
    static void layout(CasinoPanel p,int width){p.setSize(width,p.measureFor(width).height);p.doLayout();}
    static BufferedImage paint(PokerSceneView v){BufferedImage b=new BufferedImage(v.getWidth(),v.getHeight(),BufferedImage.TYPE_INT_ARGB);Graphics2D g=b.createGraphics();v.paint(g);g.dispose();return b;}
    static void click(PokerSceneView v,float[] xy){int x=Math.round(xy[0]),y=Math.round(xy[1]);v.dispatchEvent(new MouseEvent(v,MouseEvent.MOUSE_PRESSED,1,0,x,y,1,false,MouseEvent.BUTTON1));v.dispatchEvent(new MouseEvent(v,MouseEvent.MOUSE_RELEASED,2,0,x,y,1,false,MouseEvent.BUTTON1));}
    static void tap(PokerSceneView v,int id){click(v,v.actionPoint(id));v.advanceAnimation(System.nanoTime()+2000000000L);paint(v);}
    static void snapshot(PokerSceneView v,String name)throws Exception{ImageIO.write(paint(v),"PNG",Paths.get("previews",name+".png").toFile());}
    static void onScreen(PokerSceneView v,int id){float[] p=v.actionPoint(id);check(p[0]>=0&&p[1]>=0&&p[0]<v.getWidth()&&p[1]<v.getHeight(),"control clipped "+id);}
    static void test(int width,int height,int seed,int mode,boolean art)throws Exception{
        CareModel c=new CareModel();c.coins=200000;CasinoModel m=new CasinoModel(new Random(seed));int[] saves={0};ArrayList<ActivityResult> ledger=new ArrayList<>();
        CasinoPanel panel=new CasinoPanel(new Context(),c,m,()->saves[0]++,ledger::add);panel.openSceneMode(CasinoPanel.POKER);
        PokerSceneView v=find(panel);check(v!=null&&panel.getComponentCount()==1,"dedicated poker entry");v.setSize(width,height);v.syncSizeHook();paint(v);
        if(art)check(v.assetsReady(),"actual assets");for(int i=0;i<6;i++)onScreen(v,PokerSceneView.STAKE+i);onScreen(v,PokerSceneView.DEAL);onScreen(v,PokerSceneView.RULES);
        if(art&&mode==0)snapshot(v,"Poker-"+width+"-idle");
        tap(v,PokerSceneView.RULES);check(v.rulesOpen(),"info");check(!v.actionEnabled(PokerSceneView.DEAL),"rules modal locked");tap(v,PokerSceneView.CLOSE);check(!v.rulesOpen()&&saves[0]==0,"rule popup no mutation");
        float[] deal=v.actionPoint(PokerSceneView.DEAL);int x=Math.round(deal[0]),y=Math.round(deal[1]);v.dispatchEvent(new MouseEvent(v,MouseEvent.MOUSE_PRESSED,1,0,x,y,1,false,MouseEvent.BUTTON1));v.dispatchEvent(new MouseEvent(v,MouseEvent.MOUSE_RELEASED,2,0,1,1,1,false,MouseEvent.BUTTON1));check(saves[0]==0,"cancelled deal");
        click(v,deal);check(v.dealing()&&saves[0]==1&&m.mode()==CasinoModel.POKER&&c.coins==199000&&ledger.isEmpty(),"debit and save before deal");
        click(v,deal);check(saves[0]==1,"input locked on deal");check(Arrays.equals(v.visibleOpponent(),new int[]{-1,-1}),"animated opponent concealed");
        v.advanceAnimation(System.nanoTime()+2000000000L);paint(v);check(!v.dealing(),"deal complete");
        if(art&&mode==0)snapshot(v,"Poker-"+width+"-active");
        // Re-load actual public/persisted play state; no initial settlement replay.
        String saved=m.save();CasinoModel restored=new CasinoModel(new Random(seed+21));restored.restore(saved);check(restored.mode()==CasinoModel.POKER&&restored.save().equals(saved),"serialized escrow exact");m=restored;
        panel=new CasinoPanel(new Context(),c,m,()->saves[0]++,ledger::add);v=find(panel);check(v!=null,"automatic resume");v.setSize(width,height);v.syncSizeHook();paint(v);check(Arrays.equals(v.visibleOpponent(),new int[]{-1,-1})&&ledger.isEmpty()&&saves[0]==1,"resume concealed");
        tap(v,PokerSceneView.HISTORY);check(v.historyOpen()&&!v.actionEnabled(PokerSceneView.CALL),"public action history modal");tap(v,PokerSceneView.CLOSE);check(!v.historyOpen()&&saves[0]==1,"history no mutation");int[] realOpponent=CasinoModel.listArray(m.poker().opponent);int rounds=0;
        while(m.mode()==CasinoModel.POKER){
            check(++rounds<35,"bounded gameplay");check(Arrays.equals(v.visibleOpponent(),new int[]{-1,-1}),"active opponent concealed");
            onScreen(v,PokerSceneView.CALL);onScreen(v,PokerSceneView.FOLD);
            if(mode==1){tap(v,PokerSceneView.FOLD);break;}
            if(mode==2&&rounds==1&&m.poker().canRaise(0)){
                for(int i=0;i<8;i++)onScreen(v,PokerSceneView.ADJUST+i);tap(v,PokerSceneView.ADJUST+4);check(v.raiseAmount()==m.poker().maxTo(0),"exact all-in cap");int prior=saves[0];tap(v,PokerSceneView.RAISE);check(saves[0]==prior+1,"raise persisted");
            }else tap(v,PokerSceneView.CALL);
        }
        check(v.resultOpen()&&ledger.size()==1&&m.consumeSettlement()==null,"one result modal and ledger");
        CasinoModel.PokerResult r=m.lastPokerResult();check(r!=null&&r.seats==2,"structured heads-up result");if(!r.folded[1]&&r.ranks[1]>=0)check(Arrays.equals(v.visibleOpponent(),realOpponent),"actual showdown cards");else check(Arrays.equals(v.visibleOpponent(),new int[]{-1,-1}),"fold private");
        check(c.coins==199000+r.playerGross&&r.playerGross>=0&&r.playerGross<=2500,"exact bounded virtual payout including deeper NPC");
        int old=saves[0];click(v,deal);check(saves[0]==old&&v.resultOpen(),"no click through");
        if(art&&mode==0)snapshot(v,"Poker-"+width+"-result");
        tap(v,PokerSceneView.CLOSE);check(!v.resultOpen()&&v.actionEnabled(PokerSceneView.DEAL)&&saves[0]==old,"dismiss does not mutate");
        tap(v,PokerSceneView.DEAL);check(saves[0]==old+1,"explicit next hand only");
    }
    public static void main(String[] args)throws Exception{
        Throwable[] failure={null};boolean art=args.length==0;
        SwingUtilities.invokeAndWait(()->{try{for(int[] size:new int[][]{{330,678},{360,740},{800,550},{960,640}})for(int mode=0;mode<3;mode++)test(size[0],size[1],1,mode,art);
            System.out.println("PASS Poker native route: 4 viewport sizes, rule modal, cancellation, deal lock, persisted resume, call/check, fold, all-in, showdown, one ledger, no click-through.");
        }catch(Throwable t){failure[0]=t;t.printStackTrace();}});System.exit(failure[0]==null?0:1);
    }
}