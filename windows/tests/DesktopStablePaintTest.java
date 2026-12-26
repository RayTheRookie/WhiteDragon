package com.peachice.whitedragon;

import android.content.Context;
import android.graphics.drawable.GradientDrawable;
import android.view.View;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import java.awt.*;
import java.awt.event.MouseEvent;
import java.awt.event.MouseMotionListener;
import java.awt.image.BufferedImage;
import javax.swing.*;
import static com.peachice.whitedragon.DesktopNavigationTest.*;

/** Regressions for screenshot-reported flat glyphs and animated page color changes. */
public final class DesktopStablePaintTest {
    private static BufferedImage paint(View v){
        BufferedImage b=new BufferedImage(v.getWidth(),v.getHeight(),BufferedImage.TYPE_INT_ARGB);
        Graphics2D g=b.createGraphics();v.paint(g);g.dispose();return b;
    }
    private static Rectangle ink(BufferedImage im,int argb){
        int x=im.getWidth(),y=im.getHeight(),r=-1,b=-1;
        for(int j=0;j<im.getHeight();j++)for(int i=0;i<im.getWidth();i++)if(im.getRGB(i,j)==argb){x=Math.min(x,i);r=Math.max(r,i);y=Math.min(y,j);b=Math.max(b,j);}
        check(r>=x&&b>=y,"could not locate test ink");return new Rectangle(x,y,r-x+1,b-y+1);
    }
    private static void typography(Context c){
        // Same production rounded View+TextView as the emergency-food row.
        for(int zoom:new int[]{80,110,145}){
            FrameLayout parent=new FrameLayout(c);
            LinearLayout row=new LinearLayout(c);
            int w=Math.round(740*zoom/100f),h=Math.round(51*zoom/100f);
            parent.addView(row,new FrameLayout.LayoutParams(w,h));
            parent.setSize(w,h);row.setPadding(Math.round(14*zoom/100f),Math.round(9*zoom/100f),9,9);
            GradientDrawable bg=new GradientDrawable();bg.setColor(0xffffffff);bg.setCornerRadius(12);
            row.setBackground(bg);row.setOnClickListener(v->{});
            TextView t=new TextView(c);
            t.setTypeface(PetFonts.cute(c));t.setText("小龙应急餐 MM 123");t.setTextSize(16*zoom/100f);t.setTextColor(0xff123456);
            row.addView(t,new LinearLayout.LayoutParams(-2,-2));parent.doLayout();
            row.setStableSurface(true);
            Rectangle expected=ink(paint(row),0xff123456);
            row.setStableSurface(false);
            BufferedImage raised=paint(row);
            Rectangle actual=ink(raised,0xff123456);
            check(expected.equals(actual),"raised row changed glyph size/position: "+expected+" vs "+actual+" @"+zoom);
            check((raised.getRGB(0,0)>>>24)==0,"shadow leaks to upper-left");
        }
    }
    private static void sceneFrames(PetService p)throws Exception{
        for(String name:new String[]{"小龙之家","小龙银行","百货超市","游乐场","彩票屋","游艺赌场","祈愿寺"}){
            visit(p,name);View root=WindowManager.lastView;
            check(all(root,ScrollView.class).isEmpty(),"illustrated district must not reserve a scroll viewport "+name);
            View scene=name.equals("百货超市")?all(root,ShopSceneView.class).get(0):all(root,DistrictSceneView.class).get(0);
            Container body=scene.getParent();
            check(scene.getX()==0&&scene.getY()==0&&scene.getWidth()==body.getWidth()&&scene.getHeight()==body.getHeight(),"illustrated body not filled "+name);
            float[] target=name.equals("百货超市")?((ShopSceneView)scene).point(0):((DistrictSceneView)scene).point(0);
            check(SwingUtilities.getDeepestComponentAt(body,Math.round(target[0]),Math.round(target[1]))==scene,"scene input blocked "+name);
            BufferedImage a=paint(scene);
            float[] pt=name.equals("百货超市")?((ShopSceneView)scene).point(0):((DistrictSceneView)scene).point(0);
            MouseEvent e=new MouseEvent(scene,MouseEvent.MOUSE_MOVED,System.currentTimeMillis(),0,Math.round(pt[0]),Math.round(pt[1]),0,false);
            for(MouseMotionListener l:scene.getMouseMotionListeners())l.mouseMoved(e);
            BufferedImage b=paint(scene);
            // Two expression/hover frames must leave background corners unchanged.
            int w=a.getWidth(),h=a.getHeight();
            for(int y:new int[]{h/10,h*9/10})for(int x:new int[]{w/10,w*9/10})
                check(a.getRGB(x,y)==b.getRGB(x,y),"unrelated scene pixel changed "+name);
            BufferedImage full=paint(root);
            Rectangle r=SwingUtilities.convertRectangle(body,new Rectangle(2,2,Math.max(1,body.getWidth()-4),Math.max(1,body.getHeight()-4)),root);
            for(int y=r.y;y<r.y+r.height;y+=9)for(int x=r.x;x<r.x+r.width;x+=9)
                if(root.windowShape(root.getWidth(),root.getHeight()).contains(x-2,y-2,4,4))check((full.getRGB(x,y)>>>24)==255,"viewport transparent pixel "+name+" at "+x+","+y+" alpha "+(full.getRGB(x,y)>>>24)+" area "+r);
        }
    }
    private static void stableScrollPages(PetService p)throws Exception{
        for(String name:new String[]{"设置","背包","日常","手作工坊"}){
            visit(p,name);View root=WindowManager.lastView;
            ScrollView sc=all(root,ScrollView.class).get(0);JScrollPane pane=all(sc,JScrollPane.class).get(0);JViewport vp=pane.getViewport();
            check(vp.isOpaque()&&vp.getView().isOpaque(),"scroll viewport needs opaque backing "+name);
            check(vp.getScrollMode()==JViewport.SIMPLE_SCROLL_MODE,"must not blit custom painted content");
            check(vp.getBackground().equals(vp.getView().getBackground()),"native fallback theme disagrees "+name);
            BufferedImage full=paint(root);Rectangle r=SwingUtilities.convertRectangle(vp,new Rectangle(2,2,Math.max(1,vp.getWidth()-4),Math.max(1,vp.getHeight()-4)),root);
            for(int y=r.y;y<r.y+r.height;y+=9)for(int x=r.x;x<r.x+r.width;x+=9)
                if(root.windowShape(root.getWidth(),root.getHeight()).contains(x-2,y-2,4,4))check((full.getRGB(x,y)>>>24)==255,"scroll viewport transparent pixel "+name);
        }
    }
    public static void main(String[] args)throws Exception{
        SwingUtilities.invokeAndWait(()->{PetService p=new PetService();try{
            p.onCreate();p.onStartCommand(new android.content.Intent(p,PetService.class),0,0);
            typography(p);sceneFrames(p);stableScrollPages(p);
            ((CareModel)field(p,"care")).fullness=4;visit(p,"百货超市");View root=WindowManager.lastView;
            check(all(root,ScrollView.class).isEmpty(),"shop ration is floating, not a scroll footer");check(all(root,TextView.class).stream().anyMatch(t->t.isVisible()&&t.getText().toString().startsWith("应急小餐")),"emergency ration missing");
            WindowsSmoke.render(root,"shop-ration-natural-type");
            System.out.println("PASS natural glyph pixels 80/110/145%, opaque matching themed viewport, seven stable animated scene backgrounds; native compositor not exercised in headless mode.");
        }catch(Throwable e){e.printStackTrace();System.exit(1);}finally{p.onDestroy();}});System.exit(0);
    }
}
