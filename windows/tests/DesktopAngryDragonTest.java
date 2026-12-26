package com.peachice.whitedragon;
import android.view.View;
import android.view.WindowManager;
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;
import java.awt.Graphics2D;
import javax.swing.*;
import javax.imageio.ImageIO;
import java.io.File;
import java.lang.reflect.*;
/** Actual mode-6 entry, drag/skill/restart/close with portrait and landscape viewport. */
public final class DesktopAngryDragonTest {
 static void check(boolean ok,String m){if(!ok)throw new AssertionError(m);}
 static Object field(Object o,String s)throws Exception{Field f=o.getClass().getDeclaredField(s);f.setAccessible(true);return f.get(o);}
 static void call(Object o,String s,Class<?>[] c,Object...a)throws Exception{Method m=o.getClass().getDeclaredMethod(s,c);m.setAccessible(true);m.invoke(o,a);}
 static void send(ActionArcadeView v,int kind,float x,float y){
  AngryDragonScene a=v.angry;int xx=Math.round(a.ox+x*a.viewScale),yy=Math.round(a.oy+y*a.viewScale);
  v.dispatchEvent(new MouseEvent(v,kind,System.currentTimeMillis(),kind==MouseEvent.MOUSE_DRAGGED?MouseEvent.BUTTON1_DOWN_MASK:0,xx,yy,1,false,kind==MouseEvent.MOUSE_DRAGGED?MouseEvent.NOBUTTON:MouseEvent.BUTTON1));
 }
 static void click(ActionArcadeView v,float x,float y){send(v,MouseEvent.MOUSE_PRESSED,x,y);send(v,MouseEvent.MOUSE_RELEASED,x,y);}
 static void render(ActionArcadeView v,String name)throws Exception{
  BufferedImage b=new BufferedImage(v.getWidth(),v.getHeight(),BufferedImage.TYPE_INT_ARGB_PRE);Graphics2D g=b.createGraphics();try{v.paint(g);}finally{g.dispose();}
  check(b.getRGB(0,0)>>>24==255&&b.getRGB(b.getWidth()-1,b.getHeight()-1)>>>24==255,"alpha margin");
  File output=new File("previews");output.mkdirs();ImageIO.write(b,"png",new File(output,name+".png"));
 }
 static void run()throws Exception{
  PetService svc=new PetService();svc.onCreate();svc.onStartCommand(new android.content.Intent(svc,PetService.class),0,0);
  try{
   CareModel care=(CareModel)field(svc,"care");care.tier=3;care.fullness=care.energy=care.health=100;
   call(svc,"startGame",new Class[]{int.class},6);
   ActionArcadeView v=(ActionArcadeView)field(svc,"game");
   check(v!=null&&v.angry!=null,"real entry uses new rigid-body game");
   AngryDragonScene a=v.angry;v.setSize(460,820);call(v,"onSizeChanged",new Class[]{int.class,int.class,int.class,int.class},460,820,0,0);
   click(v,a.W*.5f,a.startTop()+22);check(a.started,"start button");
   render(v,"angry-portrait-overview");
   check(a.worldScale>1.0f,"readable target close-up"); float startX=148,startY=716;
   send(v,MouseEvent.MOUSE_PRESSED,startX,startY);send(v,MouseEvent.MOUSE_DRAGGED,startX-41,startY+23);
   check(a.dragging&&a.game.aimVX()>100,"native drag drives sling");
   render(v,"angry-portrait-aim");
   send(v,MouseEvent.MOUSE_RELEASED,startX-41,startY+23);
   check(a.game.flying&&a.game.actions==1,"one launch");
   click(v,230,740);check(a.game.powerUsed,"touch skill");
   click(v,230,740);check(a.game.actions==1,"no additional launch from skill");
   for(int i=0;i<100;i++)a.game.advance(AngryDragonEngine.STEP);
   render(v,"angry-portrait-flight");
   v.setSize(1040,640);call(v,"onSizeChanged",new Class[]{int.class,int.class,int.class,int.class},1040,640,460,820);
   check(a.wide&&a.arenaW>900,"responsive wide layout");
   render(v,"angry-landscape-flight");
   a.game.finished=true;render(v,"angry-landscape-result");
   click(v,a.W/2,a.startBottom()+18);
   check(field(svc,"game")==null,"terminal result back closes native game");
   care.fullness=care.energy=care.health=100;call(svc,"startGame",new Class[]{int.class},6);v=(ActionArcadeView)field(svc,"game");a=v.angry;
   AngryDragonEngine featured=null;for(int seed=0;seed<50;seed++){AngryDragonEngine candidate=new AngryDragonEngine(seed);candidate.stage=3;candidate.buildLevel();if(candidate.bodies.stream().filter(b->b.type==AngryDragonEngine.BLOCK).count()>=9){featured=candidate;break;}}
   check(featured!=null,"two-storey procedural fixture");a.game=featured;a.started=true;v.setSize(460,820);call(v,"onSizeChanged",new Class[]{int.class,int.class,int.class,int.class},460,820,1040,640);render(v,"angry-portrait-fort");
   for(AngryDragonEngine.Body b:featured.bodies)if(b.type==AngryDragonEngine.ENEMY)check(a.screenX(b.x-b.r)>a.arenaX&&a.screenX(b.x+b.r)<a.arenaX+a.arenaW,"enemy close-up fully in view");
   v.setSize(1040,640);call(v,"onSizeChanged",new Class[]{int.class,int.class,int.class,int.class},1040,640,460,820);render(v,"angry-landscape-fort");
  }finally{svc.onDestroy();}
  System.out.println("PASS actual mode6 entry, native drag/skill, portrait-wide render, terminal result back");
 }
 public static void main(String...args)throws Exception{SwingUtilities.invokeAndWait(()->{try{run();}catch(Exception e){throw new RuntimeException(e);}});System.exit(0);}
}