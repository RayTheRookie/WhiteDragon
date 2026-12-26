package com.peachice.whitedragon;
import android.view.View;
import android.view.WindowManager;
import android.widget.ScrollView;
import java.awt.*;
import java.awt.event.MouseWheelEvent;
import java.awt.image.BufferedImage;
import javax.swing.*;
import static com.peachice.whitedragon.DesktopNavigationTest.*;

/** Wheel deltas are delivered through the actual Swing listener, including precision and reversals. */
public class DesktopScrollInputTest {
    static void wheel(JScrollPane pane,double units){
        MouseWheelEvent e=new MouseWheelEvent(pane,MouseWheelEvent.MOUSE_WHEEL,1,0,15,15,15,15,0,false,
            MouseWheelEvent.WHEEL_UNIT_SCROLL,3,(int)units,units);
        pane.dispatchEvent(e);
        check(e.isConsumed(),"wheel ignored");
    }
    static void run()throws Exception{
        PetService p=new PetService();p.onCreate();p.onStartCommand(new android.content.Intent(p,PetService.class),0,0);
        for(int zoom:new int[]{80,110,145}){
            p.getSharedPreferences(MainActivity.PREFS,0).edit().putInt("desktop_ui_scale",zoom).commit();
            call(p,"showShop");View root=WindowManager.lastView;check(all(root,ScrollView.class).isEmpty(),"shop scene unexpectedly scrolls");ShopSceneTest.tap(all(root,ShopSceneView.class).get(0),ShopSceneGeometry.FOOD);
            var scrolls=all(root,ScrollView.class);ScrollView scroll=scrolls.get(scrolls.size()-1);
            JScrollPane pane=all(scroll,JScrollPane.class).get(0);
            JViewport vp=pane.getViewport();vp.doLayout();
            check(vp.getView().getWidth()==vp.getExtentSize().width,"viewport changed width");
            for(int i=0;i<100;i++)wheel(pane,.01);
            check(scroll.getScrollY()==78,"high resolution touchpad lost distance: "+scroll.getScrollY());
            wheel(pane,-1);check(scroll.getScrollY()==0,"direction reversal");
            wheel(pane,1e6);check(scroll.getScrollY()==vp.getViewSize().height-vp.getExtentSize().height,"end clamp");
            wheel(pane,-1e6);check(scroll.getScrollY()==0,"start clamp");
            for(int i=0;i<9;i++)wheel(pane,1);
            visit(p,"游乐场");
            check(all(root,ScrollView.class).isEmpty(),"playground scene must not inherit scroll");visit(p,"设置");scrolls=all(root,ScrollView.class);check(!scrolls.isEmpty()&&scrolls.get(scrolls.size()-1).getScrollY()==0,"scroll leaked into next detail tab");
            Rectangle shape=root.windowShape(root.getWidth(),root.getHeight()).getBounds();
            check(shape.contains(SwingUtilities.convertPoint(control(root,"返回上一页"),2,2,root)),"unreachable back");
            for(String name:new String[]{"小龙银行","手作工坊","游乐场","设置","日常","背包","百货超市","彩票屋","游艺赌场","祈愿寺"}){
                visit(p,name);
                if(name.equals("百货超市")){check(all(root,ShopSceneView.class).size()==1,"scene missing");continue;}
                if(java.util.Set.of("小龙银行","游乐场","彩票屋","游艺赌场","祈愿寺").contains(name)){check(all(root,DistrictSceneView.class).size()==1,"district scene missing");continue;}
                DesktopBanner b=all(root,DesktopBanner.class).get(0);
                BufferedImage image=new BufferedImage(b.getWidth(),b.getHeight(),BufferedImage.TYPE_INT_ARGB);
                Graphics2D g=image.createGraphics();b.paint(g);g.dispose();
                Component copy=b.getComponent(0);
                check(copy.getY()+copy.getHeight()<=b.getHeight(),"caption overflow");
                for(Component label:((Container)copy).getComponents())
                    check(label.getY()+label.getHeight()<=copy.getHeight(),"text clipped "+name+" "+zoom);
            }
        }
        p.onDestroy();System.out.println("PASS: precise wheel, reversals, both clamps, mid-scroll tab input and caption layout at 80, 110, 145 percent.");
    }
    public static void main(String[] args)throws Exception{
        SwingUtilities.invokeAndWait(()->{try{run();}catch(Throwable ex){ex.printStackTrace();System.exit(1);}});System.exit(0);
    }
}
