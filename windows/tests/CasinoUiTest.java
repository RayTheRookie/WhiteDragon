package com.peachice.whitedragon;
import android.content.Context;
import android.view.View;
import android.widget.*;
import java.awt.*;
import java.awt.event.*;
import java.awt.image.BufferedImage;
import javax.swing.SwingUtilities;
import java.util.Random;
import java.util.ArrayList;
import java.util.concurrent.atomic.AtomicInteger;

/** Uses the real shared widget tree and mouse callbacks through the Swing adapter. */
public final class CasinoUiTest{
    static View find(Component c,String text,boolean exact){
        if(c instanceof DistrictArtCard){String s=((DistrictArtCard)c).title();if(s!=null&&(exact?s.equals(text):s.startsWith(text)))return (View)c;}
        if(c instanceof TextView){String s=((TextView)c).getText().toString();if(exact?s.equals(text):s.startsWith(text))return (View)c;}
        if(c instanceof Container)for(Component k:((Container)c).getComponents()){View v=find(k,text,exact);if(v!=null)return v;}
        return null;
    }
    static void click(CasinoPanel p,String label,boolean exact){
        p.setSize(460,p.measureFor(460).height);p.doLayout();View v=find(p,label,exact);
        if(v==null)throw new AssertionError("missing "+label);
        if(p.page==CasinoPanel.HOME&&!label.startsWith("‹")){if(!(v instanceof DistrictArtCard)||v.getWidth()<80||v.getHeight()<80)throw new AssertionError("illustrated clickable card geometry "+label);}
        // Actual child surface matches native mouse routing (picture or caption), not only card parent.
        if(v instanceof DistrictArtCard){DistrictArtCard c=(DistrictArtCard)v;if(c.picture.getWidth()<c.getWidth()-10||Math.abs(c.picture.getWidth()/(float)c.picture.getHeight()-1.5f)>.09f||SwingUtilities.convertPoint(c.titleLabel,0,0,c.artBody).y<c.picture.getY()+c.picture.getHeight())throw new AssertionError("image not full-width or caption overlapped "+label);v=label.startsWith("三轮")?c.titleLabel:c.picture;}
        int x=v.getWidth()/2,y=v.getHeight()/2;
        MouseEvent d=new MouseEvent(v,MouseEvent.MOUSE_PRESSED,100,0,x,y,x+10,y+10,1,false,MouseEvent.BUTTON1),u=new MouseEvent(v,MouseEvent.MOUSE_RELEASED,120,0,x,y,x+10,y+10,1,false,MouseEvent.BUTTON1);
        for(MouseListener l:v.getMouseListeners())l.mousePressed(d);
        for(MouseListener l:v.getMouseListeners())l.mouseReleased(u);
        p.setSize(460,p.measureFor(460).height);p.doLayout();
        BufferedImage surface=new BufferedImage(460,Math.max(1,p.getHeight()),BufferedImage.TYPE_INT_ARGB);
        Graphics2D graphics=surface.createGraphics();p.paint(graphics);graphics.dispose();
    }
    public static void main(String[] args)throws Exception{
        SwingUtilities.invokeAndWait(()->{
            CareModel care=new CareModel();care.coins=200000;CasinoModel model=new CasinoModel(new Random(1));AtomicInteger saves=new AtomicInteger();
            ArrayList<ActivityResult> ledger=new ArrayList<>();
            CasinoPanel p=new CasinoPanel(new Context(),care,model,saves::incrementAndGet,ledger::add);
            click(p,"欧洲轮盘",false);
            RouletteSceneView roulette=RouletteSceneTest.find(p);
            if(roulette==null||!roulette.assetsReady())throw new AssertionError("roulette art scene");
            RouletteSceneTest.tap(roulette,roulette.modePoint(7));
            RouletteSceneTest.tap(roulette,roulette.pocketPoint(7));
            if(!roulette.selection.ready()||!roulette.selection.bet().wins(7))throw new AssertionError("roulette red coverage");
            RouletteSceneTest.tap(roulette,roulette.startPoint());
            if(saves.get()!=1||model.result().isEmpty()||!roulette.spinning())throw new AssertionError("roulette click");
            RouletteSceneTest.tap(roulette,roulette.startPoint());
            if(saves.get()!=1)throw new AssertionError("roulette double spin");
            roulette.advanceAnimation(System.nanoTime()+4000000000L);
            if(roulette.chosenPocket()!=Integer.parseInt(model.result().split(" ")[1]))throw new AssertionError("roulette displayed result");
            if(!roulette.resultOpen())throw new AssertionError("result dialog missing");
            RouletteSceneTest.tap(roulette,roulette.resultClosePoint());
            if(roulette.resultOpen())throw new AssertionError("result dialog not closed");
            RouletteSceneTest.tap(roulette,roulette.backPoint());click(p,"三骰骰宝",false);DiceSceneView dice=(DiceSceneView)p.getComponent(0);DiceSceneUiTest.draw(dice);DiceSceneUiTest.click(dice,DiceSceneView.TYPE+4);DiceSceneUiTest.click(dice,DiceSceneView.SHAKE);DiceSceneUiTest.click(dice,DiceSceneView.STOP);DiceSceneUiTest.click(dice,DiceSceneView.DISMISS);
            if(saves.get()!=2)throw new AssertionError("dice click");
            DiceSceneUiTest.click(dice,DiceSceneView.BACK);click(p,"三轮老虎机",false);SlotSceneView slot=(SlotSceneView)p.getComponent(0);SlotSceneUiTest.draw(slot);SlotSceneUiTest.tap(slot,SlotSceneView.LEVER);
            if(saves.get()!=3)throw new AssertionError("slot click");
            slot.started=android.os.SystemClock.uptimeMillis()-SlotSceneView.RESULT_AT-1;SlotSceneUiTest.draw(slot);SlotSceneUiTest.tap(slot,SlotSceneView.CLOSE);SlotSceneUiTest.tap(slot,SlotSceneView.BACK);click(p,"二十一点",false);BlackjackSceneView bj=BlackjackSceneTest.find(p);
            BlackjackSceneTest.tap(bj,BlackjackSceneView.DEAL);
            if(saves.get()!=4)throw new AssertionError("blackjack click");
            if(model.mode()==CasinoModel.BLACKJACK){
                CasinoPanel reopened=new CasinoPanel(new Context(),care,model,saves::incrementAndGet,ledger::add);
                BlackjackSceneTest.layout(reopened,460);bj=BlackjackSceneTest.find(reopened);
                BlackjackSceneTest.tap(bj,BlackjackSceneView.STAND);p=reopened;
                if(model.mode()!=0||saves.get()!=5)throw new AssertionError("blackjack resume");
            }
            if(!bj.resultOpen())throw new AssertionError("blackjack result missing");
            BlackjackSceneTest.tap(bj,BlackjackSceneView.CLOSE);BlackjackSceneTest.tap(bj,BlackjackSceneView.BACK);click(p,"德州扑克",false);PokerSceneView poker=PokerSceneUiTest.find(p);PokerSceneUiTest.tap(poker,PokerSceneView.DEAL);
            if(model.mode()==CasinoModel.POKER){CasinoPanel reopened=new CasinoPanel(new Context(),care,model,saves::incrementAndGet,ledger::add);PokerSceneUiTest.layout(reopened,460);poker=PokerSceneUiTest.find(reopened);PokerSceneUiTest.tap(poker,PokerSceneView.FOLD);}
            if(model.mode()!=0||care.coins<0)throw new AssertionError("poker close");
            if(ledger.size()!=5)throw new AssertionError("exactly once public UI settlements "+ledger.size());
            System.out.println("PASS CasinoUi: real mouse clicks on all five tables, wallet persistence callback and resumed active rounds.");
        });System.exit(0);
    }
}
