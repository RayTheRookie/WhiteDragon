package com.peachice.whitedragon;

import android.content.Context;
import java.util.*;
import java.nio.file.*;
import javax.swing.SwingUtilities;

/** Real scene route: all seat counts, no NPC cards before showdown, resume and one settlement. */
public final class PokerMultiSeatUiTest{
    static void check(boolean b,String msg){if(!b)throw new AssertionError(msg);}
    static void concealed(PokerSceneView v,int seats){int[][] hands=v.visibleHoles();check(hands.length==seats,"correct number of seats");for(int i=1;i<seats;i++)check(Arrays.equals(hands[i],new int[]{-1,-1}),"NPC leak seat "+i);}
    static PokerSceneView open(CareModel c,CasinoModel m,int[] saves,List<ActivityResult> ledger,int width,int height){
        CasinoPanel panel=new CasinoPanel(new Context(),c,m,()->saves[0]++,ledger::add);panel.openSceneMode(CasinoPanel.POKER);
        PokerSceneView view=PokerSceneUiTest.find(panel);check(view!=null,"native scene");view.setSize(width,height);view.syncSizeHook();PokerSceneUiTest.paint(view);return view;
    }
    static void staleTouch(){
        boolean exercised=false;
        for(int seed=0;seed<30&&!exercised;seed++){
            CareModel c=new CareModel();c.coins=200000;CasinoModel m=new CasinoModel(new Random(seed));int[] saves={0};ArrayList<ActivityResult> ledger=new ArrayList<>();
            PokerSceneView view=open(c,m,saves,ledger,800,550);PokerSceneUiTest.tap(view,PokerSceneView.DEAL);
            if(m.mode()!=CasinoModel.POKER)continue;
            float[] xy=view.actionPoint(PokerSceneView.CALL);int x=Math.round(xy[0]),y=Math.round(xy[1]);
            view.dispatchEvent(new java.awt.event.MouseEvent(view,java.awt.event.MouseEvent.MOUSE_PRESSED,1,0,x,y,1,false,java.awt.event.MouseEvent.BUTTON1));
            CasinoModel.Poker hand=m.poker();int old=hand.actionRevision;
            check(m.pokerAction(c,hand,old,CasinoModel.CALL,0),"advance hand between mouse events");
            if(m.mode()!=CasinoModel.POKER)continue;
            check(hand.actionRevision!=old,"different decision revision");
            String snapshot=m.save();long wallet=c.coins;int writes=saves[0];
            view.dispatchEvent(new java.awt.event.MouseEvent(view,java.awt.event.MouseEvent.MOUSE_RELEASED,2,0,x,y,1,false,java.awt.event.MouseEvent.BUTTON1));
            check(m.save().equals(snapshot)&&wallet==c.coins&&saves[0]==writes,"stale release rejected even during same active hand");
            exercised=true;
        }
        check(exercised,"stale touch fixture reached");
    }
    static void run()throws Exception{
        staleTouch();
        for(int[] size:new int[][]{{380,740},{800,550},{1047,792}})for(int count=2;count<=9;count++){
            CareModel c=new CareModel();c.coins=200000;CasinoModel m=new CasinoModel(new Random(5+count));int[] saves={0};ArrayList<ActivityResult> ledger=new ArrayList<>();
            PokerSceneView view=open(c,m,saves,ledger,size[0],size[1]);check(view.selectedSeats()==2&&view.assetsReady(),"default heads-up art");
            check(!view.actionEnabled(PokerSceneView.SEAT_MINUS),"min seat");
            for(int i=2;i<count;i++){PokerSceneUiTest.onScreen(view,PokerSceneView.SEAT_PLUS);PokerSceneUiTest.tap(view,PokerSceneView.SEAT_PLUS);}
            check(view.selectedSeats()==count&&saves[0]==0&&c.coins==200000,"seat selection no mutation");
            if(count==9){check(!view.actionEnabled(PokerSceneView.SEAT_PLUS),"max seat");PokerSceneUiTest.snapshot(view,"PokerMulti-"+size[0]+"-9-idle");}
            PokerSceneUiTest.onScreen(view,PokerSceneView.DEAL);PokerSceneUiTest.tap(view,PokerSceneView.DEAL);
            check(saves[0]==1,"deal persisted once");
            if(m.mode()==CasinoModel.POKER){
                check(m.poker().seats==count&&!view.actionEnabled(PokerSceneView.SEAT_PLUS),"active count fixed");concealed(view,count);
                if(count==9)PokerSceneUiTest.snapshot(view,"PokerMulti-"+size[0]+"-9-active");
                String saved=m.save();CasinoModel resumed=new CasinoModel(new Random(123));resumed.restore(saved);check(resumed.mode()==CasinoModel.POKER&&resumed.poker().seats==count,"active seat count restored");
                m=resumed;view=open(c,m,saves,ledger,size[0],size[1]);concealed(view,count);check(view.selectedSeats()==count,"selection reflects restored round");
                int steps=0;while(m.mode()==CasinoModel.POKER){check(++steps<=60,"hand bounded");concealed(view,count);PokerSceneUiTest.onScreen(view,PokerSceneView.CALL);PokerSceneUiTest.tap(view,PokerSceneView.CALL);}
            }
            check(view.resultOpen()&&ledger.size()==1&&m.consumeSettlement()==null,"single settlement");CasinoModel.PokerResult r=m.lastPokerResult();check(r!=null&&r.seats==count,"all final seats retained");
            int[][] visible=view.visibleHoles();check(visible.length==count,"result seats");for(int i=1;i<count;i++)if(r.folded[i]||r.ranks[i]<0)check(Arrays.equals(visible[i],new int[]{-1,-1}),"private folded/mucked cards");
            if(count==9){PokerSceneUiTest.snapshot(view,"PokerMulti-"+size[0]+"-9-result");PokerSceneUiTest.onScreen(view,PokerSceneView.POTS);PokerSceneUiTest.tap(view,PokerSceneView.POTS);PokerSceneUiTest.snapshot(view,"PokerMulti-"+size[0]+"-9-pots");PokerSceneUiTest.tap(view,PokerSceneView.POTS);}
            PokerSceneUiTest.tap(view,PokerSceneView.CLOSE);check(!view.resultOpen()&&view.selectedSeats()==count,"close preserves selection");
        }
        System.out.println("PASS native Multi-seat poker: 24 count×viewport journeys, concealed NPCs, persistence, controls, one settlement.");
    }
    public static void main(String[] args)throws Exception{Files.createDirectories(Paths.get("previews"));SwingUtilities.invokeAndWait(()->{try{run();}catch(Throwable x){x.printStackTrace();System.exit(1);}});System.exit(0);}
}