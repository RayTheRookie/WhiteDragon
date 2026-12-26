package com.peachice.whitedragon;
import android.content.Context;
import android.graphics.RectF;
import java.awt.Graphics2D;
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;
import java.io.File;
import javax.imageio.ImageIO;
import javax.swing.SwingUtilities;
import java.util.*;
import java.util.concurrent.atomic.*;
final class LotterySceneUiTest {
    static void ok(boolean b,String m){if(!b)throw new AssertionError(m);}
    static BufferedImage draw(LotteryView v){v.syncSizeHook();BufferedImage b=new BufferedImage(v.getWidth(),v.getHeight(),BufferedImage.TYPE_INT_ARGB);Graphics2D g=b.createGraphics();v.paint(g);g.dispose();return b;}
    static void event(LotteryView v,int ev,int x,int y){v.dispatchEvent(new MouseEvent(v,ev,System.currentTimeMillis(),ev==MouseEvent.MOUSE_DRAGGED?MouseEvent.BUTTON1_DOWN_MASK:0,x,y,1,false,ev==MouseEvent.MOUSE_DRAGGED?MouseEvent.NOBUTTON:MouseEvent.BUTTON1));}
    static void tap(LotteryView v,int id){RectF r=v.controlBounds(id);ok(r!=null,"control "+id);int x=Math.round(r.centerX()),y=Math.round(r.centerY());event(v,MouseEvent.MOUSE_PRESSED,x,y);event(v,MouseEvent.MOUSE_RELEASED,x,y);draw(v);}
    static void scratch(LotteryView v){RectF r=v.scratchBounds();ok(r!=null,"foil bounds");for(int i=0;i<12;i++){int y=Math.round(r.top+(r.bottom-r.top)*(i+.5f)/12);event(v,MouseEvent.MOUSE_PRESSED,Math.round(r.left+1),y);event(v,MouseEvent.MOUSE_DRAGGED,Math.round(r.right-1),y);event(v,MouseEvent.MOUSE_RELEASED,Math.round(r.right-1),y);}draw(v);}
    static void capture(LotteryView v,String dir,String name)throws Exception{if(dir==null)return;File d=new File(dir);d.mkdirs();ImageIO.write(draw(v),"PNG",new File(d,name+".png"));}
    static void run(String path,boolean requireAssets)throws Exception{
        for(int[] wh:new int[][]{{320,625},{360,625},{800,610},{960,640}}){
            CareModel c=new CareModel();c.coins=50000;LotteryModel m=new LotteryModel(827);AtomicLong wall=new AtomicLong(1800000000000L);AtomicInteger writes=new AtomicInteger();List<ActivityResult> records=new ArrayList<>();
            LotteryView v=new LotteryView(new Context(),c,new WorkshopEconomy(),m,writes::incrementAndGet,records::add,wall::get);
            v.openSceneMode(false);v.setSize(wh[0],wh[1]);v.doLayout();draw(v);
            if(requireAssets)ok(v.assetsReady(),"actual lottery art incomplete");capture(v,path,"double-"+wh[0]);
            tap(v,LotteryView.BUY);ok(writes.get()==0,"empty not paid");tap(v,LotteryView.INFO);ok(v.controlBounds(LotteryView.BUY)==null,"rule modal isolates");capture(v,path,"double-info-"+wh[0]);tap(v,LotteryView.CLOSE);
            for(int x:new int[]{1,2,3,4,5,16})tap(v,x);tap(v,9);ok(v.selection().blue()==0,"red-only disabled when blue");tap(v,8);ok(v.selection().complete(),"typed ticket");capture(v,path,"double-selected-"+wh[0]);tap(v,LotteryView.BUY);ok(writes.get()==1&&m.ticketCount()==1&&c.coins==49800&&records.size()==1,"paper issue atomic");
            tap(v,LotteryView.BUY);ok(writes.get()==1,"repeat without selection rejected");
            LotteryModel.Ticket t=m.tickets().get(0);ok(t.rule==LotteryModel.TOWN&&t.selection.blue==8,"new rules ticket");
            tap(v,LotteryView.CLERK);ok(m.ticketCount()==1&&writes.get()==1,"no early claim");
            wall.set(t.drawAt);draw(v);tap(v,LotteryView.HISTORY);capture(v,path,"double-history-"+wh[0]);tap(v,LotteryView.CLOSE);tap(v,LotteryView.CLERK);ok(writes.get()==2&&m.ticketCount()==0&&records.size()==2,"clerk pays once");capture(v,path,"double-result-"+wh[0]);tap(v,LotteryView.CLOSE);
            v.openSceneMode(true);draw(v);capture(v,path,"scratch-idle-"+wh[0]);tap(v,LotteryView.BUY);ok(writes.get()==3&&!v.revealed()&&records.size()==3,"scratch settled");capture(v,path,"scratch-paper-"+wh[0]);tap(v,LotteryView.BUY);ok(writes.get()==3,"unrevealed prevents repeat");scratch(v);ok(v.revealed()&&v.scratchCoverage()==ScratchGrid.TOTAL&&writes.get()==3,"drag reveal is visual only");capture(v,path,"scratch-reward-"+wh[0]);tap(v,LotteryView.INFO);capture(v,path,"scratch-info-"+wh[0]);tap(v,LotteryView.CLOSE);
        }
        System.out.println("PASS native LotterySceneUi: four sizes, real number presses, 16/8 ticket and claim once, history, rule modal, drag-to-scratch and no duplicate settlement");
    }
    public static void main(String[] args)throws Exception{SwingUtilities.invokeAndWait(()->{try{run(args.length==0?null:args[0],args.length>0);}catch(Throwable t){t.printStackTrace();System.exit(1);}});System.exit(0);}
}
