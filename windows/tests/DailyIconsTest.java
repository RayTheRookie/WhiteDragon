package com.peachice.whitedragon;
import android.graphics.Bitmap;
import android.view.View;
import android.view.WindowManager;
import java.util.HashSet;
import javax.swing.SwingUtilities;

public final class DailyIconsTest {
 public static void main(String[] args)throws Exception{
  Throwable[] error={null};
  SwingUtilities.invokeAndWait(()->{PetService p=null;try{
   p=new PetService();p.onCreate();p.onStartCommand(new android.content.Intent(p,PetService.class),0,0);
   TownAssets art=new TownAssets(p);HashSet<Long> unique=new HashSet<>();
   for(int i=0;i<6;i++){
    Bitmap b=art.daily(i);DesktopNavigationTest.check(b!=null&&b.getWidth()==256&&b.getHeight()==256,"daily illustration "+i);
    unique.add(DistrictModeArtTest.signature(b));
   }
   DesktopNavigationTest.check(unique.size()==6&&art.daily(6)==null,"unique icon crops");
   DesktopNavigationTest.call(p,"showDaily");
   View root=WindowManager.lastView;root.doLayout();
   DesktopArtCardTest.validate(root,6,true);
   for(String name:new String[]{"摸摸头","学习","散步","锻炼","睡个好觉","边缘探头"})DesktopArtCardTest.find(root,name);
   DesktopArtCardTest.render(root,"Daily");
   System.out.println("PASS six daily illustrated buttons, distinct art, full-bleed square sizing and captions");
  }catch(Throwable e){error[0]=e;e.printStackTrace();}finally{if(p!=null)p.onDestroy();}});
  System.exit(error[0]==null?0:1);
 }
}
