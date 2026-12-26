package com.peachice.whitedragon;
import android.view.View;
import android.view.WindowManager;
import android.widget.ScrollView;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.util.*;
import javax.swing.*;
/** Run on the EDT with isolated LOCALAPPDATA. Includes layout and off-screen first paint. */
public final class DesktopMenuBenchmark {
    private static final String[] tabs={"百货超市","背包","游乐场","日常","手作工坊","小龙银行","设置","小龙之家"};
    static void report(String what,long[] ns){
        Arrays.sort(ns);
        System.out.printf(Locale.ROOT,"%s  n=%d median=%.2f ms p95=%.2f ms max=%.2f ms%n",
            what,ns.length,ns[ns.length/2]/1e6,ns[(int)Math.ceil(.95*ns.length)-1]/1e6,ns[ns.length-1]/1e6);
    }
    static void paint(View root,BufferedImage frame){
        Graphics2D g=frame.createGraphics();
        try{root.paint(g);}finally{g.dispose();}
    }
    static void run()throws Exception {
        PetService p=new PetService();p.onCreate();p.onStartCommand(new android.content.Intent(p,PetService.class),0,0);
        DesktopNavigationTest.call(p,"showMenu");
        View root=WindowManager.lastView;
        BufferedImage frame=new BufferedImage(root.getWidth(),root.getHeight(),BufferedImage.TYPE_INT_ARGB_PRE);
        paint(root,frame);
        long[] first=new long[8],nav=new long[40],scroll=new long[96];
        for(int i=0;i<48;i++){
            
            long t=System.nanoTime();
            DesktopNavigationTest.visit(p,tabs[i%8]);
            paint(root,frame);
            long time=System.nanoTime()-t;
            if(i<8){first[i]=time;System.out.printf(Locale.ROOT,"%s %.1f ",tabs[i],time/1e6);}
            else nav[i-8]=time;
        }
        System.out.println();
        DesktopNavigationTest.visit(p,tabs[0]);
        ShopSceneTest.tap(DesktopNavigationTest.all(root,ShopSceneView.class).get(0),ShopSceneGeometry.FOOD);
        var views=DesktopNavigationTest.all(root,ScrollView.class);
        ScrollView main=views.get(views.size()-1);paint(root,frame);
        for(int i=0;i<scroll.length;i++){
            int y=main.getScrollY();
            long t=System.nanoTime();
            main.scrollWheel(i%10<5?1:-1);
            paint(root,frame);
            scroll[i]=System.nanoTime()-t;
            if(y==main.getScrollY())throw new AssertionError("scroll did not move at "+i);
        }
        report("cold nav",first);report("warm nav",nav);report("scroll with full shell paint",scroll);
        p.onDestroy();
    }
    public static void main(String[] args)throws Exception {
        SwingUtilities.invokeAndWait(()->{try{run();}catch(Exception e){throw new RuntimeException(e);}});
        System.exit(0);
    }
}
