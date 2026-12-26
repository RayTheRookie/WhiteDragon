package com.peachice.whitedragon;
import android.view.View;
import android.view.WindowManager;
import android.content.Context;
import java.awt.image.BufferedImage;
import java.awt.Graphics2D;
import java.lang.reflect.Method;
import java.nio.file.Path;
import javax.imageio.ImageIO;
import javax.swing.SwingUtilities;
public class WindowsSmoke{
 static void invoke(PetService p,String n)throws Exception{Method m=PetService.class.getDeclaredMethod(n);m.setAccessible(true);m.invoke(p);}
 static void render(View v,String name)throws Exception{if(v==null)throw new AssertionError(name);if(v.getWidth()<1||v.getHeight()<1)v.setSize(330,570);v.doLayout();BufferedImage b=new BufferedImage(v.getWidth(),v.getHeight(),BufferedImage.TYPE_INT_ARGB);Graphics2D g=b.createGraphics();v.paint(g);g.dispose();long n=0;for(int y=0;y<b.getHeight();y++)for(int x=0;x<b.getWidth();x++)if((b.getRGB(x,y)>>>24)>0)n++;if(n<100)throw new AssertionError("blank "+name);ImageIO.write(b,"PNG",Path.of("previews",name+".png").toFile());System.out.println(name+": "+b.getWidth()+"x"+b.getHeight()+", "+n+" visible pixels");}
 public static void main(String[] args)throws Exception{
  final Throwable[] err={null};SwingUtilities.invokeAndWait(()->{try{
   PetService p=new PetService();p.onCreate();p.onStartCommand(new android.content.Intent(p,PetService.class),0,0);render(WindowManager.lastView,"Pet");
   for(String page:new String[]{"showMenu","showHome","showShop","showBag","showDaily","showWorkshop","showBank","showPlayground","showSettings","showLottery","showCasino","showTemple","showChat"}){invoke(p,page);render(WindowManager.lastView,page);}
   Context ctx=p;GameView.Listener listener=new GameView.Listener(){public void onClose(){}public void onResult(int k,int s,int a,long m,boolean f){}public boolean canRestart(){return true;}};
   for(int i=0;i<CareModel.GAME_COUNT;i++){View v=i==4?new GomokuView(ctx,i,listener):i==5?new SkiView(ctx,i,listener):i<=5?new GameView(ctx,i,listener):i<=7?new ActionArcadeView(ctx,i,listener):i<=9?new PhysicsArcadeView(ctx,i,listener):i==CareModel.RESCUE_GAME?new RescueDragonView(ctx,i,listener):new PuzzleArcadeView(ctx,i,listener);v.setSize(360,640);Method m=v.getClass().getDeclaredMethod("onSizeChanged",int.class,int.class,int.class,int.class);m.setAccessible(true);m.invoke(v,360,640,0,0);render(v,"game-"+i);}
   p.onDestroy();
  }catch(Throwable e){err[0]=e;e.printStackTrace();}});if(err[0]!=null)System.exit(1);System.exit(0);
 }
}
