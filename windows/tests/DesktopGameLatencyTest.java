package com.peachice.whitedragon;
import android.view.View;
import java.awt.Graphics2D;
import java.awt.event.*;
import java.awt.image.BufferedImage;
import java.lang.reflect.*;
import java.util.*;
import javax.swing.SwingUtilities;
/** Isolated headless benchmark invoking actual service game entry and event handlers. */
public final class DesktopGameLatencyTest {
 static Object field(Object o,String n)throws Exception{Field f=o.getClass().getDeclaredField(n);f.setAccessible(true);return f.get(o);}
 static Object call(Object o,String n,Class<?>[] types,Object... args)throws Exception{Method m=o.getClass().getDeclaredMethod(n,types);m.setAccessible(true);return m.invoke(o,args);}
 static void draw(View v,BufferedImage b){Graphics2D g=b.createGraphics();try{v.paint(g);}finally{g.dispose();}}
 static void click(View v,float x,float y){
  float scale=Math.min(v.getWidth()/360f,v.getHeight()/640f);
  int xx=Math.round((v.getWidth()-360*scale)/2+x*scale),yy=Math.round((v.getHeight()-640*scale)/2+y*scale);
  v.dispatchEvent(new MouseEvent(v,MouseEvent.MOUSE_PRESSED,System.currentTimeMillis(),0,xx,yy,1,false,MouseEvent.BUTTON1));
  v.dispatchEvent(new MouseEvent(v,MouseEvent.MOUSE_RELEASED,System.currentTimeMillis(),0,xx,yy,1,false,MouseEvent.BUTTON1));
 }
 static double percentile(long[] a,double p){Arrays.sort(a);return a[(int)Math.ceil(a.length*p)-1]/1e6;}
 static void run()throws Exception{
  PetService svc=new PetService();svc.onCreate();svc.onStartCommand(new android.content.Intent(svc,PetService.class),0,0);
  CareModel care=(CareModel)field(svc,"care");
  try{
   for(int round=0;round<2;round++)for(int mode=0;mode<CareModel.GAME_COUNT;mode++){
    care.tier=3;care.fullness=100;care.energy=100;care.health=100;
    long t=System.nanoTime();call(svc,"startGame",new Class[]{int.class},mode);
    View v=(View)field(svc,"game");if(v==null)throw new AssertionError("game unavailable "+mode);
    call(v,"onSizeChanged",new Class[]{int.class,int.class,int.class,int.class},v.getWidth(),v.getHeight(),0,0);
    BufferedImage b=new BufferedImage(v.getWidth(),v.getHeight(),BufferedImage.TYPE_INT_ARGB_PRE);
    draw(v,b);double startup=(System.nanoTime()-t)/1e6;
    click(v,mode==CareModel.RESCUE_GAME?272:180,mode==CareModel.RESCUE_GAME?601:mode<=3?386:372);
    long[] frames=new long[60],inputs=new long[60];
    for(int i=0;i<60;i++){t=System.nanoTime();click(v,180,180+i%20);inputs[i]=System.nanoTime()-t;t=System.nanoTime();draw(v,b);frames[i]=System.nanoTime()-t;}
    System.out.printf(Locale.ROOT,"round=%d mode=%d startup=%.2f frameMedian=%.2f frameP95=%.2f inputP95=%.2f%n",round,mode,startup,percentile(frames,.5),percentile(frames,.95),percentile(inputs,.95));
    call(svc,"closeActiveGame",new Class[]{});if(field(svc,"game")!=null)throw new AssertionError("game not closed "+mode);
   }
  }finally{svc.onDestroy();}
 }
 public static void main(String[] args)throws Exception{try{SwingUtilities.invokeAndWait(()->{try{run();}catch(Exception e){throw new RuntimeException(e);}});System.exit(0);}catch(Throwable e){e.printStackTrace();System.exit(1);}}
}
