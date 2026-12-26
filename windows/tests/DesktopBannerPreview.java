package com.peachice.whitedragon;
import android.view.WindowManager;
import javax.swing.SwingUtilities;
import java.awt.*;
import java.awt.image.BufferedImage;
import javax.imageio.ImageIO;
import java.io.File;
/** Draw real menu components at the default zoom. */
public final class DesktopBannerPreview{
 public static void main(String[] args)throws Exception{
  SwingUtilities.invokeAndWait(()->{try{
   PetService p=new PetService();p.onCreate();p.onStartCommand(new android.content.Intent(p,PetService.class),0,0);
   int y=14; BufferedImage out=new BufferedImage(638,570,BufferedImage.TYPE_INT_RGB);
   Graphics2D g=out.createGraphics();g.setColor(new Color(0xf8f7fa));g.fillRect(0,0,638,570);
   for(String name:new String[]{"showPlayground","showBank","showWorkshop"}){
    DesktopNavigationTest.call(p,name);
    DesktopBanner banner=DesktopNavigationTest.all(WindowManager.lastView,DesktopBanner.class).get(0);
    Graphics2D b=(Graphics2D)g.create(16,y,banner.getWidth(),banner.getHeight());
    banner.paint(b);b.dispose();y+=banner.getHeight()+14;
   }
   g.dispose();ImageIO.write(out.getSubimage(0,0,638,y),"png",new File(args[0]));p.onDestroy();
  }catch(Exception e){e.printStackTrace();System.exit(1);}});System.exit(0);
 }
}
