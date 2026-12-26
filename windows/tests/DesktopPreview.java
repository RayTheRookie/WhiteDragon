package com.peachice.whitedragon;
import android.view.WindowManager;
import java.awt.*;
import java.awt.image.BufferedImage;
import javax.imageio.ImageIO;
import java.io.File;
import javax.swing.SwingUtilities;
public class DesktopPreview{
 public static void main(String[] args)throws Exception{
  SwingUtilities.invokeAndWait(()->{
   PetService p=new PetService();
   try{
    p.onCreate();p.onStartCommand(new android.content.Intent(p,PetService.class),0,0);
    p.getSharedPreferences(MainActivity.PREFS,0).edit().putInt("desktop_ui_scale",args.length<1?110:Integer.parseInt(args[0])).commit();
    new File("previews").mkdirs();
    for(String page:new String[]{"Menu","Attributes","Lottery","Home","Shop","Playground","Settings","Bank","Casino","Temple"}){
     if(page.equals("Attributes")){
       DesktopTownMap m=DesktopNavigationTest.all(WindowManager.lastView,DesktopTownMap.class).get(0);
       DesktopTownMapTest.at(m,m.hudPoint());Thread.sleep(450);
       if(m.hudProgress()<.99f)throw new AssertionError("HUD not open");
     }else DesktopNavigationTest.call(p,"show"+page);
     var root=WindowManager.lastView;root.doLayout();
     BufferedImage frame=new BufferedImage(root.getWidth(),root.getHeight(),BufferedImage.TYPE_INT_ARGB);
     Graphics2D g=frame.createGraphics();root.paint(g);g.dispose();
     ImageIO.write(frame,"png",new File("previews/WhiteDragon-"+page+".png"));
    }
   }catch(Exception e){throw new RuntimeException(e);}finally{p.onDestroy();}
  });System.exit(0);
 }
}
