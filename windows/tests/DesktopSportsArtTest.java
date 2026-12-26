package com.peachice.whitedragon;
import android.view.View;
import java.awt.*;
import java.awt.event.*;
import java.awt.image.BufferedImage;
import java.lang.reflect.*;
import java.nio.file.*;
import javax.imageio.ImageIO;
import javax.swing.*;
/** Actual service game entry, resized native view, input and painted result; isolated save. */
public final class DesktopSportsArtTest {
 static Object field(Object o,String n)throws Exception{Field f=o.getClass().getDeclaredField(n);f.setAccessible(true);return f.get(o);}
 static Object call(Object o,String n,Class<?>[] ts,Object... args)throws Exception{Method m=o.getClass().getDeclaredMethod(n,ts);m.setAccessible(true);return m.invoke(o,args);}
 static void check(boolean b,String m){if(!b)throw new AssertionError(m);}
 static void pointer(View v,int event,float x,float y,int b){
  float s=Math.min(v.getWidth()/360f,v.getHeight()/640f);
  int xx=Math.round((v.getWidth()-360*s)/2+x*s),yy=Math.round((v.getHeight()-640*s)/2+y*s);
  v.dispatchEvent(new MouseEvent(v,event,System.currentTimeMillis(),0,xx,yy,1,false,b));
 }
 static void tap(View v,float x,float y){pointer(v,MouseEvent.MOUSE_PRESSED,x,y,MouseEvent.BUTTON1);pointer(v,MouseEvent.MOUSE_RELEASED,x,y,MouseEvent.BUTTON1);}
 static void paint(View v,Path out)throws Exception{
  BufferedImage image=new BufferedImage(v.getWidth(),v.getHeight(),BufferedImage.TYPE_INT_ARGB_PRE);
  Graphics2D g=image.createGraphics();try{v.paint(g);}finally{g.dispose();}
  check((image.getRGB(0,0)>>>24)==255,"opaque game frame");if(out!=null)ImageIO.write(image,"png",out.toFile());
 }
 static void run(Path out)throws Exception{
  Files.createDirectories(out);
  PetService svc=new PetService();svc.onCreate();svc.onStartCommand(new android.content.Intent(svc,PetService.class),0,0);
  CareModel care=(CareModel)field(svc,"care");
  try{
   for(int mode=0;mode<4;mode++)for(int[] size:new int[][]{{360,640},{900,550}}){
    care.tier=3;care.fullness=100;care.energy=100;care.health=100;
    long start=System.nanoTime();
    call(svc,"startGame",new Class[]{int.class},mode);
    View v=(View)field(svc,"game");check(v instanceof GameView,"actual service game");
    v.setSize(size[0],size[1]);call(v,"onSizeChanged",new Class[]{int.class,int.class,int.class,int.class},size[0],size[1],0,0);
    paint(v,out.resolve(mode+"-"+size[0]+"-entry.png"));
    long first=(System.nanoTime()-start)/1000000;
    check(field(v,"sportsBackground")!=null,"background not loaded "+mode);
    for(String art:new String[]{"sportsCharacter","sportsCharacterSmall","sportsCharacterTiny","sportsHead","sportsHeadSmall"})check(field(v,art)!=null,"new character atlas not loaded "+art);
    check((field(v,"ropeCharacter")!=null)==(mode==1),"rope-only artwork scope");
    Object[] props=(Object[])field(v,"sportsProps");int count=0;for(Object p:props)if(p!=null)count++;check(count==(mode==0?3:mode==1?2:mode==2?4:6),"prop count "+mode);
    tap(v,180,386);check((boolean)field(v,"started"),"start never accepted");
    GameEngine e=(GameEngine)field(v,"game");
    if(mode==2){pointer(v,MouseEvent.MOUSE_MOVED,94,491,MouseEvent.NOBUTTON);check(Math.abs(e.playerTargetX-94)<2,"hover input");}
    else if(mode==0){e.advance(.1);if(!e.balls.isEmpty()){GameEngine.Ball b=e.balls.get(0);tap(v,b.x,b.y);}}
    else if(mode==1){tap(v,180,420);check(e.jumpVelocity>0||e.jumpHeight>0,"rope jump");}
    else{tap(v,102,e.flapY);check(e.flapVY<0,"flap input");}
    e.advance(.05);
    paint(v,out.resolve(mode+"-"+size[0]+"-play.png"));
    // Exercise paint-only positive feedback using the same score field increased by live gameplay.
    e.score+=2;paint(v,out.resolve(mode+"-"+size[0]+"-feedback.png"));check((int)field(v,"scoreBurst")==2,"score burst feedback");
    call(svc,"closeActiveGame",new Class[]{});check(field(svc,"game")==null,"exit");
    System.out.println("PASS mode="+mode+" size="+size[0]+"x"+size[1]+" art="+count+" first-frame+entry+PNG ms="+first);
   }
  }finally{svc.onDestroy();}
 }
 public static void main(String[] args)throws Exception{
  try{SwingUtilities.invokeAndWait(()->{try{run(Path.of(args.length>0?args[0]:"previews/sports-art-test") );}catch(Exception ex){throw new RuntimeException(ex);}});System.exit(0);}
  catch(Throwable e){e.printStackTrace();System.exit(1);}
 }
}
