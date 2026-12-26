package com.peachice.whitedragon;
import android.view.WindowManager;
import java.awt.image.BufferedImage;
import java.awt.event.MouseEvent;
import java.io.File;
import javax.imageio.ImageIO;
import javax.swing.SwingUtilities;
import java.lang.reflect.*;
import java.awt.*;

public final class DesktopPlatformAdventureTest {
 static void check(boolean v,String s){if(!v)throw new AssertionError(s);}
 static Object field(Object o,String n)throws Exception{Field f=o.getClass().getDeclaredField(n);f.setAccessible(true);return f.get(o);}
 static void call(Object o,String n,Class<?>[] t,Object...args)throws Exception{Method m=o.getClass().getDeclaredMethod(n,t);m.setAccessible(true);m.invoke(o,args);}
 static void collect(Component c,java.util.List<DistrictArtCard> out){if(c instanceof DistrictArtCard)out.add((DistrictArtCard)c);if(c instanceof Container)for(Component ch:((Container)c).getComponents())collect(ch,out);}
 static void click(Component c,int x,int y){c.dispatchEvent(new MouseEvent(c,MouseEvent.MOUSE_PRESSED,System.currentTimeMillis(),0,x,y,1,false,MouseEvent.BUTTON1));c.dispatchEvent(new MouseEvent(c,MouseEvent.MOUSE_RELEASED,System.currentTimeMillis(),0,x,y,1,false,MouseEvent.BUTTON1));}
 static void size(ActionArcadeView v,int w,int h)throws Exception{v.setSize(w,h);call(v,"onSizeChanged",new Class[]{int.class,int.class,int.class,int.class},w,h,0,0);}
 static void paint(ActionArcadeView v,File dir,String name)throws Exception{BufferedImage im=new BufferedImage(v.getWidth(),v.getHeight(),BufferedImage.TYPE_INT_ARGB_PRE);Graphics2D g=im.createGraphics();try{v.paint(g);}finally{g.dispose();}check((im.getRGB(0,0)>>>24)==255,"opaque canvas");ImageIO.write(im,"png",new File(dir,name+".png"));}
 static void tap(ActionArcadeView v,int x,int y){click(v,Math.round(v.ox+x*v.scale),Math.round(v.oy+y*v.scale));}
 static void run(File dir)throws Exception{
  dir.mkdirs();PetService svc=new PetService();
  svc.onCreate();svc.onStartCommand(new android.content.Intent(svc,PetService.class),0,0);
  try{
   CareModel care=(CareModel)field(svc,"care");care.tier=3;care.fullness=100;care.energy=100;
   int tier=CareModel.gameTier(7);
   call(svc,"showPlaygroundZone",new Class[]{int.class},tier);
   java.util.List<DistrictArtCard> cards=new java.util.ArrayList<>();collect(WindowManager.lastView,cards);
   DistrictArtCard card=cards.get(TownCatalog.games(tier).indexOf(7));
   click(card,Math.max(1,card.getWidth()/2),Math.max(1,card.getHeight()/2));
   ActionArcadeView v=(ActionArcadeView)field(svc,"game");
   check(v!=null&&v.mode==7,"actual playground entry");
   for(String n:PlatformAdventureArt.NAMES)check(v.art.get(n)!=null,"missing asset "+n);
   for(int i=0;i<PlatformAdventureArt.MIP_LEVELS.length;i++){
    int level=PlatformAdventureArt.MIP_LEVELS[i];
    check(v.art.mipmaps[i]!=null&&v.art.mipmaps[i].getWidth()==7*level&&v.art.mipmaps[i].getHeight()==level,"bad mip atlas "+level);
    check(v.art.powerMipmaps[i]!=null&&v.art.powerMipmaps[i].getWidth()==PlatformAdventureArt.POWER_MIP_NAMES.length*level&&v.art.powerMipmaps[i].getHeight()==level,"bad powered mip atlas "+level);
   }
   android.graphics.Rect crop=new android.graphics.Rect();
   check(v.art.getDraw("idle",60,crop)==v.art.mipmaps[8],"portrait physical mip selection");
   check(v.art.getDraw("jump",52,crop)==v.art.mipmaps[7],"wide physical mip selection");
   check(v.art.getDraw("idle",32,crop)==v.art.mipmaps[3],"avatar physical mip selection");
   size(v,380,740);paint(v,dir,"portrait-entry");tap(v,180,372);check(v.started,"real start button");
   int bx=Math.round(v.ox+120*v.scale),by=Math.round(v.oy+590*v.scale);
   v.dispatchEvent(new MouseEvent(v,MouseEvent.MOUSE_PRESSED,System.currentTimeMillis(),0,bx,by,1,false,MouseEvent.BUTTON1));
   check(v.game.move==1,"actual direction control");
   v.dispatchEvent(new MouseEvent(v,MouseEvent.MOUSE_RELEASED,System.currentTimeMillis(),0,bx,by,1,false,MouseEvent.BUTTON1));
   check(v.game.move==0,"direction released");
   tap(v,290,590);check(v.game.actions==1&&!v.game.ground,"actual jump control");
   // Exercise real pickup collision on deterministic near-item fixtures, not direct tier mutation.
   v.game=new ActionArcadeEngine(7,1);v.collected=new boolean[v.game.prizes.size()];
   ActionArcadeEngine powers=v.game;
   for(int power:new int[]{ActionArcadeEngine.PLUS,ActionArcadeEngine.PRO}){
    ActionArcadeEngine.Prize item=powers.prizes.stream().filter(q->q.type==power&&!q.used).findFirst().orElseThrow();
    powers.x=item.x-52;powers.y=item.y+45;powers.vx=powers.vy=0;powers.camera=Math.max(0,item.x-160);
    paint(v,dir,power==1?"portrait-plus-pickup":"portrait-pro-pickup");
    powers.x=item.x;powers.y=item.y;powers.advance(1f/120);v.watchFeedback();
    check(item.used&&powers.powerTier==(power==1?1:2),"power pickup through engine");
    paint(v,dir,power==1?"portrait-plus":"portrait-pro");size(v,800,550);
    paint(v,dir,power==1?"wide-plus":"wide-pro");size(v,380,740);
    if(power==1){tap(v,201,590);check(powers.bolts.isEmpty(),"plus fire absent");}
   }
   tap(v,201,590);check(powers.bolts.size()==1,"mobile-style fire button input");
   paint(v,dir,"portrait-pro-fire");size(v,800,550);paint(v,dir,"wide-pro-fire");
   for(int i=0;i<49;i++)powers.advance(1f/120);tap(v,201,590);check(powers.bolts.size()==2&&powers.bolts.get(0).color!=powers.bolts.get(1).color,"two distinct seeded random-color bolts");
   paint(v,dir,"wide-multicolor-fire");size(v,380,740);
   ActionArcadeEngine.Prize trap=powers.prizes.stream().filter(q->q.type==2&&q.enemyKind==3).findFirst().orElseThrow();
   powers.x=trap.x-80;powers.y=trap.y-7;powers.camera=trap.x-225;
   for(int i=0;i<400&&!powers.trapWarning(trap);i++)powers.elapsed+=1f/120;
   check(powers.trapWarning(trap),"trap warning pose");paint(v,dir,"portrait-trap-warning");
   // Reset actual view, then run a fixed-seed complete player journey.
   v.reset();tap(v,180,372);check(v.started,"restart normal");
   // Fixed seed for a reproducible direct-engine pilot after exercising the actual entry/start.
   v.game=new ActionArcadeEngine(7,1);v.collected=new boolean[v.game.prizes.size()];
   ActionArcadeEngine game=v.game;
   check(game.score==0,"starting score");
   // Use real simulation seeded by start. Pilot moves, hops before gaps or stationary enemy,
   // and captures actual feedback at the first successful coin.
   game.move(1);boolean coin=false, jump=false;
   for(int i=0;i<12000&&!game.finished;i++){
     if(game.ground)for(ActionArcadeEngine.Platform q:game.platforms)if(game.x>=q.x-10&&game.x<q.x+q.w+10){
       if(game.x>q.x+q.w-50)game.jump();
       for(ActionArcadeEngine.Prize p:game.prizes)if(p.type==2&&!p.used&&p.x>game.x&&p.x-game.x<35)game.jump();
     }
     game.advance(1f/120);v.watchFeedback();
     if(!jump&&!game.ground){jump=true;paint(v,dir,"portrait-jump");}
     if(!coin&&game.score>=25){coin=true;paint(v,dir,"portrait-collect");size(v,800,550);paint(v,dir,"wide-collect");size(v,380,740);}
   }
   check(coin,"collected real coin");check(jump,"jumped");check(game.won,"reached real destination");
   paint(v,dir,"portrait-win");size(v,800,550);paint(v,dir,"wide-win");
   tap(v,313,33);check(field(svc,"game")==null,"real close");
   System.out.println("PASS actual playground entry and press/start, coin, jump, goal, portrait/wide screenshots, close; score "+game.score);
  }finally{svc.onDestroy();}
 }
 public static void main(String[] args)throws Exception{
  try{SwingUtilities.invokeAndWait(()->{try{run(new File(args.length>0?args[0]:"previews/platform-adventure-test"));}catch(Exception e){throw new RuntimeException(e);}});System.exit(0);}
  catch(Throwable e){e.printStackTrace();System.exit(1);}
 }
}
