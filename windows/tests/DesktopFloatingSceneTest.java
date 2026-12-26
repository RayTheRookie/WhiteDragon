package com.peachice.whitedragon;
import android.view.View;
import android.view.WindowManager;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.File;
import javax.imageio.ImageIO;
import javax.swing.SwingUtilities;
import static com.peachice.whitedragon.DesktopNavigationTest.*;

/** Actual pages: artwork fills body; individual HUD areas do not block authored hotspot centres. */
public final class DesktopFloatingSceneTest {
 static void shot(View root,File out,String name)throws Exception{
  BufferedImage b=new BufferedImage(root.getWidth(),root.getHeight(),BufferedImage.TYPE_INT_ARGB_PRE);
  Graphics2D g=b.createGraphics();root.paint(g);g.dispose();ImageIO.write(b,"png",new File(out,name+".png"));
 }
 static boolean routeHit(View scene,float[] q){
  Container body=scene.getParent();
  Component actual=SwingUtilities.getDeepestComponentAt(body,Math.round(q[0])+scene.getX(),Math.round(q[1])+scene.getY());
  return actual==scene;
 }
 static void run(File out)throws Exception{
  out.mkdirs();PetService p=new PetService();p.onCreate();p.onStartCommand(new android.content.Intent(p,PetService.class),0,0);
  try {
   CareModel c=(CareModel)field(p,"care");c.health=c.energy=100;c.coins=19560;c.affection=32;c.fullness=50;
   for(int[] size:new int[][]{{1047,792},{900,550},{380,740}})for(String name:new String[]{"showBank","showLottery","showCasino","showTemple","showHome","showPlayground","showShop"}){
    call(p,name);View root=WindowManager.lastView;root.setSize(size[0],size[1]);root.doLayout();
    View scene=name.equals("showShop")?all(root,ShopSceneView.class).get(0):all(root,DistrictSceneView.class).get(0);
    check(scene.getX()==0&&scene.getY()==0&&scene.getWidth()==scene.getParent().getWidth()&&scene.getHeight()==scene.getParent().getHeight(),"scene not full "+name);
    shot(root,out,name+"-"+size[0]+"x"+size[1]);
    if(scene instanceof DistrictSceneView d){
     for(int k=0;k<=d.data.targets.length;k++){float[] q=d.point(k);check(d.hit(q[0],q[1])==k&&routeHit(scene,q),"blocked district "+name+" target "+k+" "+size[0]);}
    }else if(scene instanceof ShopSceneView s){
     for(int k=0;k<=ShopSceneGeometry.CLERK;k++){float[] q=s.point(k);check(s.hit(q[0],q[1])==k&&routeHit(scene,q),"blocked shelf "+k+" "+size[0]);}
    }
    java.util.List<TownHudStatus> hs=all(root,TownHudStatus.class);
    TownHudStatus compact=hs.stream().filter(v->!v.detailed).findFirst().get(),detail=hs.stream().filter(v->v.detailed).findFirst().get();
    check(compact.getParent()==scene.getParent()&&compact.getX()+compact.getWidth()<=scene.getWidth(),"compact not floating/fits");
    click(compact);check(detail.getVisibility()==View.VISIBLE,"expand failed");
    int width=scene.getWidth(),height=scene.getHeight();
    root.doLayout();check(scene.getWidth()==width&&scene.getHeight()==height,"HUD expanded changed scene bounds");
    if(name.equals("showBank"))shot(root,out,"expanded-"+size[0]+"x"+size[1]);
    click(compact);check(detail.getVisibility()==View.GONE,"collapse failed");
   }
   System.out.println("PASS all 7 scene routes × 3 desktop viewports, full body, real hotspot passthrough and floating expandable HUD.");
  }finally{p.onDestroy();}
 }
 public static void main(String[] args)throws Exception{
  try{SwingUtilities.invokeAndWait(()->{try{run(new File(args.length>0?args[0]:"previews/town-floating"));}catch(Exception e){throw new RuntimeException(e);}});System.exit(0);}
  catch(Throwable t){t.printStackTrace();System.exit(1);}
 }
}
