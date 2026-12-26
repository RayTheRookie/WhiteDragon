package com.peachice.whitedragon;

import android.view.View;
import android.view.WindowManager;
import android.widget.FrameLayout;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.lang.reflect.Field;
import java.nio.file.*;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;
import javax.imageio.ImageIO;
import javax.swing.*;

/** Exercise actual routes and incremental Swing paints on offscreen real
 * native peers. No desktop screenshot or interaction with external windows. */
public final class DesktopTertiaryHudPaintTest {
    static void ck(boolean b,String why){if(!b)throw new AssertionError(why);}
    // Real peers, but never show on the user's screen or take keyboard focus.
    static final class OffscreenWindows extends WindowManager{
        void off(LayoutParams p){p.x=-10000;p.y=-10000;p.flags|=LayoutParams.FLAG_NOT_FOCUSABLE;}
        @Override public void addView(View v,LayoutParams p){off(p);super.addView(v,p);}
        @Override public void addDismissibleView(View v,LayoutParams p,BooleanSupplier protect,Runnable dismiss){off(p);super.addDismissibleView(v,p,protect,dismiss);}
        @Override public void updateViewLayout(View v,LayoutParams p){off(p);super.updateViewLayout(v,p);}
        @Override public void relayoutView(View v,LayoutParams p){off(p);super.relayoutView(v,p);}
    }
    static Object get(Object o,String field)throws Exception{Field f=o.getClass().getDeclaredField(field);f.setAccessible(true);return f.get(o);}
    static void set(Object o,String field,Object v)throws Exception{Field f=o.getClass().getDeclaredField(field);f.setAccessible(true);f.set(o,v);}
    static void save(View root,Path out,String id)throws Exception{
        BufferedImage b=new BufferedImage(root.getWidth(),root.getHeight(),BufferedImage.TYPE_INT_ARGB_PRE);
        Graphics2D g=b.createGraphics();try{root.paint(g);}finally{g.dispose();}
        ImageIO.write(b,"png",out.resolve(id+".png").toFile());
    }
    static void route(PetService p,String page,String id)throws Exception{
        if(page.equals("showShop")){
            DesktopNavigationTest.call(p,page);ShopSceneView v=DesktopNavigationTest.all(WindowManager.lastView,ShopSceneView.class).get(0);
            ShopSceneTest.tap(v,Integer.parseInt(id));return;
        }
        DistrictSceneTest.enter(p,page,id);
    }
    @SuppressWarnings("unchecked")
    static void audit(PetService p,String label,Path out,boolean expectFixed)throws Exception{
        Object chrome=get(p,"townChrome"),page=get(p,"currentTownPage");
        FrameLayout content=(FrameLayout)get(chrome,"content");View card=(View)get(page,"card");
        View root=DesktopPersistentHudTest.panel(p);
        TownHudStatus compact=(TownHudStatus)get(chrome,"compact"),details=(TownHudStatus)get(chrome,"details");
        View gear=(View)get(chrome,"settingIcon"),bag=(View)get(chrome,"bagIcon");
        java.awt.Window peer=SwingUtilities.getWindowAncestor(root);
        ck(peer!=null&&peer.isShowing()&&peer.getX()<=-9000&&!peer.getFocusableWindowState(),"safe native offscreen peer");
        ck(content.getWidth()>100&&content.getHeight()>100&&card.getParent()!=null,"real tertiary scroll content");
        ck(compact.isVisible()&&gear.isVisible()&&bag.isVisible(),"visible actual overlays");
        Supplier<MapHudState> orig=(Supplier<MapHudState>)get(compact,"supplier");
        AtomicInteger count=new AtomicInteger();set(compact,"supplier",(Supplier<MapHudState>)()->{count.incrementAndGet();return orig.get();});
        try{
            // Actual full paint verifies the HUD is paintable and the counting
            // witness is active before testing Swing's clipped dirty paint path.
            save(root,out,label+"-full");ck(count.get()>0,"full paint reached actual HUD");
            Rectangle dirty=SwingUtilities.convertRectangle(content,new Rectangle(compact.getX(),compact.getY(),compact.getWidth(),compact.getHeight()),card);
            ck(dirty.y>=0&&dirty.x>=0&&dirty.x+dirty.width<=card.getWidth(),"dirty intersects underlay and HUD");
            int began=count.get();
            for(int i=0;i<8;i++){card.paintImmediately(dirty);if(expectFixed)ck(count.get()>began+i,"dirty repaint omitted HUD "+label+" #"+i);}
            int got=count.get()-began;
            System.out.println("DIRTY_PAINT "+label+" compact="+got+"/8 optimized="+content.isOptimizedDrawingEnabled());
            if(expectFixed)ck(got>=8&&!content.isOptimizedDrawingEnabled(),"all incremental paints composite top siblings");
            DesktopPersistentHudTest.click(compact);root.doLayout();ck(details.isVisible(),"status expands");
            Supplier<MapHudState> origDetails=(Supplier<MapHudState>)get(details,"supplier");AtomicInteger detailCount=new AtomicInteger();
            set(details,"supplier",(Supplier<MapHudState>)()->{detailCount.incrementAndGet();return origDetails.get();});
            try{
                save(root,out,label+"-expanded");ck(detailCount.get()>0,"expanded full paint");
                Rectangle detailRect=SwingUtilities.convertRectangle(content,details.getBounds(),card);int n=detailCount.get();
                card.paintImmediately(detailRect);
                if(expectFixed)ck(detailCount.get()>n,"dirty repaint omitted expanded status "+label);
            }finally{set(details,"supplier",origDetails);}
            DesktopPersistentHudTest.click(compact);root.doLayout();ck(!details.isVisible(),"status closes");
            // Overlay hit regions must remain the actual sibling controls, not
            // a formerly opaque full viewport or the scrolling scene behind.
            for(View icon:new View[]{gear,bag}){
                Point at=SwingUtilities.convertPoint(icon,icon.getWidth()/2,icon.getHeight()/2,content);
                Component z=SwingUtilities.getDeepestComponentAt(content,at.x,at.y);
                ck(z==icon,"actual floating control receives click "+label);
                                Rectangle r=SwingUtilities.convertRectangle(content,icon.getBounds(),card);
                // Non-opaque paint witness occupying the same z layer and
                // rectangle as each real icon. It draws nothing and is removed
                // before input tests; verifies Swing actually recomposes the
                // corner, not merely that icon visibility metadata stays true.
                AtomicInteger cornerPaints=new AtomicInteger();
                View witness=new View(p){@Override protected void onDraw(android.graphics.Canvas canvas){cornerPaints.incrementAndGet();}};
                witness.setOpaque(false);content.addView(witness,new FrameLayout.LayoutParams(icon.getWidth(),icon.getHeight()));
                content.setComponentZOrder(witness,0);witness.setBounds(icon.getBounds());
                int beforeHud=count.get();
                try{
                    for(int i=0;i<8;i++)card.paintImmediately(r);
                    System.out.println("CORNER_PAINT "+label+" "+(icon==gear?"settings":"bag")+" "+cornerPaints.get()+"/8");
                    if(expectFixed)ck(cornerPaints.get()>=8,"dirty paint omitted corner layer "+label);
                    if(expectFixed)ck(count.get()==beforeHud,"corner-sized dirty repaint unnecessarily painted distant status "+label);
                }finally{content.removeView(witness);}
                ck(icon.isVisible(),"floating icon remains visible");
            }
            if(expectFixed){
                Object origin=get(p,"currentTownPage");
                DesktopPersistentHudTest.click(bag);DesktopPersistentHudTest.click((View)get(get(p,"townChrome"),"bagIcon"));
                ck(get(p,"currentTownPage")==origin,"bag returns to exact origin");
                DesktopPersistentHudTest.click((View)get(get(p,"townChrome"),"settingIcon"));DesktopPersistentHudTest.click((View)get(get(p,"townChrome"),"settingIcon"));
                ck(get(p,"currentTownPage")==origin,"settings returns to exact origin");
            }
        }finally{set(compact,"supplier",orig);}
    }
    public static void main(String[] args)throws Exception{
        ck(!GraphicsEnvironment.isHeadless(),"requires native Swing repaint path");
        Path profile=Path.of(System.getenv("LOCALAPPDATA")).toAbsolutePath().normalize();
        String pp=profile.toString().toLowerCase(java.util.Locale.ROOT);ck(pp.contains("whitedragon")&&pp.contains("previews")&&pp.contains("isolated"),"isolated profile mandatory");
        Path out=args.length>0?Path.of(args[0]):Path.of("previews","tertiary-hud");Files.createDirectories(out);
        boolean expected=args.length<2||!args[1].equals("baseline");
        Throwable[] err={null};
        SwingUtilities.invokeAndWait(()->{
            PetService p=new PetService();
            try{p.onCreate();set(p,"wm",new OffscreenWindows());p.onStartCommand(new android.content.Intent(p,PetService.class),0,0);
                CareModel c=(CareModel)get(p,"care");c.tier=3;c.coins=100000;c.fullness=c.energy=c.health=100;
                for(String[] r:new String[][]{{"showShop","0"},{"showLottery","ssq"},{"showLottery","scratch"},{"showTemple","tarot"},{"showBank","products"},{"showBank","loans"},{"showPlayground","free"},{"showHome","daily"}}){
                    route(p,r[0],r[1]);audit(p,r[0]+"-"+r[1],out,expected);
                }
                System.out.println("PASS tertiary Swing incremental HUD repaint check");
            }catch(Throwable t){t.printStackTrace();err[0]=t;}finally{p.onDestroy();}
        });
        if(err[0]!=null)System.exit(1);System.exit(0);
    }
}
