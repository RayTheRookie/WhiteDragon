package com.peachice.whitedragon;
import android.content.Context;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import javax.swing.SwingUtilities;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.util.concurrent.atomic.AtomicInteger;
public final class LotteryTempleUiTest{
    static void check(boolean b,String m){if(!b)throw new AssertionError(m);}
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
    static void layout(View root,int width){int h=Math.max(200,root.measureFor(width).height);root.setSize(width,h);root.doLayout();BufferedImage im=new BufferedImage(width,h,BufferedImage.TYPE_INT_ARGB);Graphics2D g=im.createGraphics();root.paint(g);g.dispose();}
    static void click(View root,String text){TextView t=find(root,text);check(t!=null,"button "+text);check(t.getWidth()>0&&t.getHeight()>0,"visible "+text);t.performClick();}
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
        SwingUtilities.invokeAndWait(()->{
            Context ctx=new Context();CareModel care=new CareModel();care.coins=50000;WorkshopEconomy workshop=new WorkshopEconomy();AtomicInteger writes=new AtomicInteger();
            LotteryModel lottery=new LotteryModel(22);java.util.concurrent.atomic.AtomicLong clock=new java.util.concurrent.atomic.AtomicLong(1800000000000L);
            LotteryView lot=new LotteryView(ctx,care,workshop,lottery,writes::incrementAndGet,r->{},clock::get);
            lot.openSceneMode(false);lot.setSize(285,625);lot.doLayout();LotterySceneUiTest.draw(lot);
            LotterySceneUiTest.tap(lot,LotteryView.BUY);check(writes.get()==0,"invalid no spend");
            for(int n:new int[]{1,2,3,4,5,16,8})LotterySceneUiTest.tap(lot,n);
            LotterySceneUiTest.tap(lot,LotteryView.BUY);
            check(writes.get()==1&&lottery.ticketCount()==1&&care.coins==49800,"actual physical key paper issue");
            LotteryModel.Ticket t=lottery.tickets().get(0);long id=t.id;long due=t.drawAt;
            LotteryTicketPouch bag=new LotteryTicketPouch(ctx,care,workshop,lottery,writes::incrementAndGet,r->{},()->{},clock::get);
            layout(bag,285);check(has(bag,t.selection.format()),"backpack contains selected ticket");
            clock.set(due);LotterySceneUiTest.draw(lot);LotterySceneUiTest.tap(lot,LotteryView.CLERK);
            check(writes.get()==2&&lottery.ticketCount()==0&&!lottery.claim(care,workshop,id,due).accepted,"clerk claims once");
            LotterySceneUiTest.tap(lot,LotteryView.CLOSE);lot.openSceneMode(true);LotterySceneUiTest.draw(lot);LotterySceneUiTest.tap(lot,LotteryView.BUY);check(writes.get()==3,"scratch purchased");
            LotterySceneUiTest.tap(lot,LotteryView.BUY);check(writes.get()==3,"unrevealed rejects duplicate");
            LotterySceneUiTest.scratch(lot);check(lot.revealed()&&writes.get()==3,"drag reveals once");
            TempleView temple=new TempleView(ctx);openTemple(temple,"今日运势",285);TempleRitualUiTest.completeLocal(temple);check(has(temple,"今日主题 · 学习"),"daily");
            openTemple(temple,"灵签",285);TempleRitualUiTest.completeLocal(temple);check(has(temple,"第 ")&&has(temple," 签 · ")&&find(temple,"给小白龙看看")!=null&&!has(temple,"签文仅作"),"actual compact slip result");
            openTemple(temple,"四柱八字",285);TempleRitualUiTest.completeLocal(temple);check(has(temple,"年柱"),"four pillars");
            openTemple(temple,"西方占星",285);TempleRitualUiTest.completeLocal(temple);check(has(temple,"太阳"),"star card");
            openTemple(temple,"奇门九宫",285);TempleRitualUiTest.completeLocal(temple);layout(temple,285);check(has(temple,"坎1")&&has(temple,"离9"),"nine board");
            openTemple(temple,"塔罗三牌",670);TempleRitualUiTest.completeLocal(temple);layout(temple,670);check(has(temple,"回顾 ·")&&has(temple,"下一步 ·"),"tarot reveal");
            System.out.println("PASS desktop headless render/input: 285 & 670 px, actual lottery GUI controls and all six temple sections; no repeated payout.");
        });System.exit(0);
    }
}
