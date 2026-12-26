package com.peachice.whitedragon;
import android.view.*;
import java.awt.image.BufferedImage;
import javax.swing.SwingUtilities;
public final class DesktopGameMenuEntryProbe{
 public static void main(String[] b)throws Exception{SwingUtilities.invokeAndWait(()->{PetService svc=null;try{
  svc=new PetService();svc.onCreate();svc.onStartCommand(new android.content.Intent(svc,PetService.class),0,0);
  CareModel care=(CareModel)DesktopGameLatencyTest.field(svc,"care");care.tier=3;care.fullness=100;care.energy=100;
  for(String zone:new String[]{"free","go","plus","pro"}){
   DistrictSceneTest.enter(svc,"showPlayground",zone);
   for(DistrictArtCard card:DesktopNavigationTest.all(WindowManager.lastView,DistrictArtCard.class)){
    if(!card.isEnabled())continue;
    DesktopNavigationTest.click(card);
    View game=(View)DesktopGameLatencyTest.field(svc,"game");if(game==null)throw new AssertionError("no game from "+card.getToolTipText());
    DesktopGameLatencyTest.call(game,"onSizeChanged",new Class[]{int.class,int.class,int.class,int.class},game.getWidth(),game.getHeight(),0,0);
    BufferedImage img=new BufferedImage(game.getWidth(),game.getHeight(),BufferedImage.TYPE_INT_ARGB_PRE);DesktopGameLatencyTest.draw(game,img);
    for(int x:new int[]{0,img.getWidth()-1})for(int y:new int[]{0,img.getHeight()-1})if(img.getRGB(x,y)>>>24!=255)throw new AssertionError("transparent corner "+card.getToolTipText());
    DesktopGameLatencyTest.click(game,320,33);
    if(DesktopGameLatencyTest.field(svc,"game")!=null)throw new AssertionError("exit failed "+card.getToolTipText());
    System.out.println("PASS menu tile, opaque full-canvas corners, exit: "+card.getToolTipText());
    // Menu is intentionally dismissed by startGame; reopen it for the next tile.
    break;
   }
  }
 }catch(Throwable ex){ex.printStackTrace();System.exit(1);}finally{if(svc!=null)svc.onDestroy();}});System.exit(0);}
}
