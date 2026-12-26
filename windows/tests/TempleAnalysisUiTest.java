package com.peachice.whitedragon;
import android.content.Context;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import javax.swing.SwingUtilities;
import org.json.JSONObject;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;

public final class TempleAnalysisUiTest {
    static void check(boolean ok,String msg){if(!ok)throw new AssertionError(msg);}
    static TextView find(java.awt.Component root,String text){
        if(root instanceof TextView&&((TextView)root).getText().toString().equals(text))return (TextView)root;
        if(root instanceof java.awt.Container){for(java.awt.Component c:((java.awt.Container)root).getComponents()){TextView t=find(c,text);if(t!=null)return t;}}
        return null;
    }
    static boolean has(java.awt.Component root,String text){
        if(root instanceof TextView&&((TextView)root).getText().toString().contains(text))return true;
        if(root instanceof java.awt.Container){for(java.awt.Component c:((java.awt.Container)root).getComponents())if(has(c,text))return true;}
        return false;
    }
    static void click(View v,String label){TextView t=find(v,label);check(t!=null&&t.isEnabled(),"enabled "+label);t.performClick();}
    static void layout(View v,int w){v.setSize(w,v.measureFor(w).height);v.doLayout();}
    static void flush()throws Exception{SwingUtilities.invokeAndWait(()->{});}
    static DistrictArtCard findCard(View root,String label){
        if(root instanceof DistrictArtCard&&label.equals(((DistrictArtCard)root).title()))return (DistrictArtCard)root;
        if(root instanceof ViewGroup){ViewGroup g=(ViewGroup)root;for(int i=0;i<g.getChildCount();i++){DistrictArtCard c=findCard(g.getChildAt(i),label);if(c!=null)return c;}}
        return null;
    }
    static void openTemple(TempleView v,String label,int width){
        layout(v,width);
        if(find(v,"关闭")!=null){click(v,"关闭");layout(v,width);}
        if(find(v,"‹ 返回祈愿寺")!=null){click(v,"‹ 返回祈愿寺");layout(v,width);}
        DistrictArtCard card=findCard(v,label);check(card!=null&&card.getWidth()>=80&&card.getHeight()>=80,"full-size illustrated card "+label);
        check(card.picture.getWidth()>=card.getWidth()-10&&Math.abs(card.picture.getWidth()/(float)card.picture.getHeight()-1.5f)<.09f&&SwingUtilities.convertPoint(card.titleLabel,0,0,card.artBody).y>=card.picture.getY()+card.picture.getHeight(),"mode art full-width and unobscured "+label);
        View target=label.equals("塔罗三牌")?card.titleLabel:card.picture;
        int x=target.getWidth()/2,y=target.getHeight()/2;
        java.awt.event.MouseEvent d=new java.awt.event.MouseEvent(target,java.awt.event.MouseEvent.MOUSE_PRESSED,100,0,x,y,x+10,y+10,1,false,java.awt.event.MouseEvent.BUTTON1);
        java.awt.event.MouseEvent u=new java.awt.event.MouseEvent(target,java.awt.event.MouseEvent.MOUSE_RELEASED,120,0,x,y,x+10,y+10,1,false,java.awt.event.MouseEvent.BUTTON1);
        for(java.awt.event.MouseListener l:target.getMouseListeners())l.mousePressed(d);
        for(java.awt.event.MouseListener l:target.getMouseListeners())l.mouseReleased(u);
        layout(v,width);check(find(v,"‹ 返回祈愿寺")!=null,"mode opened "+label);
    }
    public static void main(String[] args)throws Exception{
        AtomicReference<TempleView> active=new AtomicReference<>();AtomicInteger calls=new AtomicInteger();
        List<ActivityResult> records=new ArrayList<>();AtomicReference<JSONObject> last=new AtomicReference<>();CountDownLatch done=new CountDownLatch(1);
        ChatApi.Config cfg=new ChatApi.Config(ChatApi.OPENAI,"https://example.invalid/v1","mock-ui","key");
        SwingUtilities.invokeAndWait(()->{
            TempleView v=new TempleView(new Context(),()->cfg,records::add,(used,body)->{calls.incrementAndGet();last.set(body);done.countDown();return "单独文化解读样本。";});active.set(v);
            layout(v,310);check(records.isEmpty()&&calls.get()==0,"opening lobby logs nothing");
            v.openSceneMode(0);layout(v,310);check(records.isEmpty()&&calls.get()==0,"opening daily logs nothing");TempleRitualUiTest.completeLocal(v);
            check(records.size()==1&&records.get(0).activity.equals("daily"),"explicit daily record");
            v.openSceneMode(2);layout(v,310);check(find(v,"给小白龙看看")==null,"review unavailable without generated result");
            TempleRitualUiTest.completeLocal(v);layout(v,310);check(records.size()==2&&records.get(1).activity.equals("bazi")&&calls.get()==0,"local result only");
            click(v,"给小白龙看看");check(!find(v,"给小白龙看看").isEnabled(),"duplicate review blocked");
        });
        check(done.await(3,TimeUnit.SECONDS),"mock worker called");long until=System.nanoTime()+TimeUnit.SECONDS.toNanos(3);AtomicBoolean rendered=new AtomicBoolean();
        while(System.nanoTime()<until&&!rendered.get()){SwingUtilities.invokeAndWait(()->rendered.set(has(active.get(),"单独文化解读样本")));if(!rendered.get())Thread.sleep(20);}
        check(rendered.get()&&calls.get()==1,"async result appears");
        JSONObject body=last.get(),msg=new JSONObject(body.getJSONArray("messages").getJSONObject(1).getString("content"));
        check("bazi".equals(msg.getString("method"))&&!msg.toString().contains("2000-01-01"),"private input omitted");
        SwingUtilities.invokeAndWait(()->{
            TempleView v=active.get();check(records.size()==2,"AI reading not saved into ledger");
            TextView stale=find(v,"给小白龙看看");click(v,"关闭");click(v,"再来一次");layout(v,310);check(find(v,"给小白龙看看")==null&&!has(v,"单独文化解读样本"),"retry clears stale reading");
            v.openSceneMode(1);layout(v,610);TempleRitualUiTest.completeLocal(v);check(records.size()==3&&records.get(2).activity.equals("slip"),"slip record");stale.performClick();check(calls.get()==1,"stale prior result control cannot send new result");
            v.openSceneMode(4);layout(v,610);TempleRitualUiTest.completeLocal(v);layout(v,610);check(has(v,"坎1")&&has(v,"离9")&&records.size()==4,"Qimen nine cells");
            v.openSceneMode(5);layout(v,610);TempleRitualUiTest.completeLocal(v);check(records.size()==5&&records.get(4).json(1,1,1).contains("public_symbols"),"tarot result symbols");
            check(calls.get()==1,"no automatic model calls");
            CareModel c=new CareModel();c.coins=25000;AtomicInteger saved=new AtomicInteger();List<ActivityResult> lottery=new ArrayList<>();
            LotteryView lot=new LotteryView(new Context(),c,new WorkshopEconomy(),saved::incrementAndGet,lottery::add);
            lot.openSceneMode(false);lot.setSize(310,625);lot.doLayout();LotterySceneUiTest.draw(lot);for(int n:new int[]{1,2,3,4,5,16,8})LotterySceneUiTest.tap(lot,n);LotterySceneUiTest.tap(lot,LotteryView.BUY);
            check(lottery.size()==1&&saved.get()==1&&lottery.get(0).activity.equals("ssq")&&lottery.get(0).json(1,1,1).contains("selected_red_6_then_blue_1")&&lottery.get(0).outcome.equals("issued"),"paper ticket issuance ledger");
            lot.openSceneMode(true);LotterySceneUiTest.draw(lot);LotterySceneUiTest.tap(lot,LotteryView.BUY);check(lottery.size()==2&&saved.get()==2,"scratch settles once");
            LotterySceneUiTest.scratch(lot);check(lottery.size()==2&&saved.get()==2&&lot.revealed(),"scratch drag no repeated record or settlement");
        });
        System.out.println("PASS TempleAnalysisUi: guided local results, opt-in asynchronous isolated review, stale retry invalidation, public symbols and lottery records exactly once.");
        System.exit(0);
    }
}
