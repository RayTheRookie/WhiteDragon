package com.peachice.whitedragon;
import android.view.View;
import android.view.WindowManager;
import android.widget.ScrollView;
import javax.swing.SwingUtilities;
import java.awt.Component;
import java.awt.image.BufferedImage;
import static com.peachice.whitedragon.DesktopNavigationTest.*;

/** Verify production pages, not a stand-alone scene fixture. */
public final class SceneFullBleedTest {
    static ScrollView scroller(View v) {
        for(Component p=v.getParent();p!=null;p=p.getParent()) if(p instanceof ScrollView) return (ScrollView)p;
        throw new AssertionError("no scroll viewport");
    }
    static void width(View scene) {
        Component scroll=(scene instanceof DistrictSceneView||scene instanceof ShopSceneView)?scene.getParent():scroller(scene);
        check(scene.getWidth()==scroll.getWidth(),"left/right gutters "+scene.getWidth()+" vs "+scroll.getWidth());
        check(scene.getX()==0,"scene x inset "+scene.getX());
        check(scene.getHeight()>100,"scene collapsed");
        BufferedImage img=new BufferedImage(scene.getWidth(),scene.getHeight(),BufferedImage.TYPE_INT_ARGB);
        scene.paint(img.getGraphics());
        for(int x:new int[]{1,img.getWidth()-2})for(int y:new int[]{2,img.getHeight()/2,img.getHeight()-2})
            check((img.getRGB(x,y)>>>24)==255,"transparent scene edge "+x+","+y);
    }
    public static void main(String[] args)throws Exception {
        SwingUtilities.invokeAndWait(()->{PetService p=null;try{
            p=new PetService(); p.onCreate();p.onStartCommand(new android.content.Intent(p,PetService.class),0,0);
            for(int scale:new int[]{80,110,145})for(boolean roomy:new boolean[]{false,true}){
                p.getSharedPreferences(MainActivity.PREFS,0).edit().putInt("desktop_ui_scale",scale).putBoolean("desktop_roomy_menu",roomy).commit();
                for(String route:new String[]{"showHome","showBank","showPlayground","showCasino","showTemple","showLottery"}){
                    call(p,route);View root=WindowManager.lastView;DistrictSceneView v=DistrictSceneTest.scene(root);
                    width(v);
                    for(int i=0;i<=v.data.targets.length;i++){float[] pt=v.point(i);check(v.hit(pt[0],pt[1])==i,"misaligned hotspot "+route+" "+i);}
                }
                call(p,"showShop");ShopSceneView s=all(WindowManager.lastView,ShopSceneView.class).get(0);
                width(s);for(int i=0;i<=ShopSceneGeometry.CLERK;i++){float[] pt=s.point(i);check(s.hit(pt[0],pt[1])==i,"shop hotspot "+i);}
                for(String mode:new String[]{"roulette","dice","blackjack","poker","slots"}){
                    DistrictSceneTest.enter(p,"showCasino",mode);CasinoPanel c=all(WindowManager.lastView,CasinoPanel.class).get(0);
                    check(c.getX()==0&&c.getWidth()==scroller(c).getWidth(),"casino scene gutter "+mode);
                }
                call(p,"showBank");DistrictSceneView d=DistrictSceneTest.scene(WindowManager.lastView);DistrictSceneTest.tap(d,0);
                check(all(WindowManager.lastView,DistrictSceneView.class).isEmpty(),"route failed");
            }
            java.nio.file.Files.createDirectories(java.nio.file.Path.of("previews"));
            for(int[] size:new int[][]{{800,550},{380,740}}){
                DistrictSceneTest.enter(p,"showCasino","blackjack");
                View shell=WindowManager.lastView;shell.setSize(size[0],size[1]);shell.doLayout();
                CasinoPanel c=all(shell,CasinoPanel.class).get(0);
                check(c.getWidth()==scroller(c).getWidth(),"resized casino width");
                WindowsSmoke.render(shell,"full-bleed-blackjack-"+size[0]+"x"+size[1]);
                call(p,"showCasino");shell=WindowManager.lastView;shell.setSize(size[0],size[1]);shell.doLayout();
                width(DistrictSceneTest.scene(shell));WindowsSmoke.render(shell,"full-bleed-district-"+size[0]+"x"+size[1]);
            }
            System.out.println("PASS: 42 real illustrated district/shop views, 30 casino subpages, three UI scales, two shell widths, no gutters; all hotspot centres remained aligned and reachable.");
        }catch(Throwable t){t.printStackTrace();System.exit(1);}finally{if(p!=null)p.onDestroy();}});System.exit(0);
    }
}