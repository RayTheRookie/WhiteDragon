package com.peachice.whitedragon;
import android.view.*;
import java.awt.Component;
import java.awt.Container;
import java.awt.Graphics2D;
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;
import java.lang.reflect.*;
import java.nio.file.*;
import javax.imageio.ImageIO;
import javax.swing.SwingUtilities;
public final class DesktopPhysicsArtJourneyTest {
 static void check(boolean ok,String why){if(!ok)throw new AssertionError(why);}
 static Object field(Object o,String n)throws Exception{Field f=o.getClass().getDeclaredField(n);f.setAccessible(true);return f.get(o);}
 static void call(Object o,String n,Class<?>[] types,Object... a)throws Exception{Method m=o.getClass().getDeclaredMethod(n,types);m.setAccessible(true);m.invoke(o,a);}
 static void cards(Component c,java.util.List<DistrictArtCard> found){if(c instanceof DistrictArtCard)found.add((DistrictArtCard)c);if(c instanceof Container)for(Component child:((Container)c).getComponents())cards(child,found);}
 static void pointer(View v,int type,float x,float y){
  float s=Math.min(v.getWidth()/360f,v.getHeight()/640f);
  int px=Math.round((v.getWidth()-360*s)/2+x*s),py=Math.round((v.getHeight()-640*s)/2+y*s);
  v.dispatchEvent(new MouseEvent(v,type,System.currentTimeMillis(),0,px,py,1,false,MouseEvent.BUTTON1));
 }
 static void click(View v,float x,float y){pointer(v,MouseEvent.MOUSE_PRESSED,x,y);pointer(v,MouseEvent.MOUSE_RELEASED,x,y);}
 static void capture(View v,Path out)throws Exception{
  BufferedImage b=new BufferedImage(v.getWidth(),v.getHeight(),BufferedImage.TYPE_INT_ARGB_PRE);
  Graphics2D g=b.createGraphics();try{v.paint(g);}finally{g.dispose();}
  check((b.getRGB(0,0)>>>24)==255 && (b.getRGB(v.getWidth()-1,v.getHeight()-1)>>>24)==255,"opaque corners");
  ImageIO.write(b,"png",out.toFile());
 }
 static void run(Path path)throws Exception{
  Files.createDirectories(path);
  PetService svc=new PetService();svc.onCreate();svc.onStartCommand(new android.content.Intent(svc,PetService.class),0,0);
  try{
   CareModel care=(CareModel)field(svc,"care");
   for(int mode=8;mode<=9;mode++) for(int[] wh:new int[][]{{380,740},{900,550}}){
    care.tier=3;care.fullness=100;care.energy=100;care.health=100;
    int tier=CareModel.gameTier(mode);call(svc,"showPlaygroundZone",new Class[]{int.class},tier);
    java.util.ArrayList<DistrictArtCard> list=new java.util.ArrayList<>();cards(WindowManager.lastView,list);
    DistrictArtCard tile=list.get(TownCatalog.games(tier).indexOf(mode));int x=Math.max(1,tile.getWidth()/2),y=Math.max(1,tile.getHeight()/2);
    tile.dispatchEvent(new MouseEvent(tile,MouseEvent.MOUSE_PRESSED,System.currentTimeMillis(),0,x,y,1,false,MouseEvent.BUTTON1));
    tile.dispatchEvent(new MouseEvent(tile,MouseEvent.MOUSE_RELEASED,System.currentTimeMillis(),0,x,y,1,false,MouseEvent.BUTTON1));
    PhysicsArcadeView v=(PhysicsArcadeView)field(svc,"game");check(v!=null,"entry");check(v.bg!=null&&v.burst!=null,"missing actual art");
    if(mode==9){for(var b:v.levels)check(b!=null,"missing level");for(var b:v.smallLevels)check(b!=null,"missing small level");for(var b:v.previewLevels)check(b!=null,"missing preview");}check(v.feedbackHead!=null&&v.jumpHero!=null,"head or hero missing");
    v.setSize(wh[0],wh[1]);v.onSizeChanged(wh[0],wh[1],0,0);
    String n=(mode==8?"jump":"merge")+"-"+wh[0];
    capture(v,path.resolve(n+"-entry.png"));
    click(v,180,372);check(v.started,"start");
    if(mode==8){
      check(v.platformA!=null&&v.platformB!=null&&v.jumpFlight!=null,"platforms");
      pointer(v,MouseEvent.MOUSE_PRESSED,160,300);
      float hold=(v.jump.target-v.jump.current-54)/176;
      v.jump.advance(hold);
      capture(v,path.resolve(n+"-charge.png"));
      pointer(v,MouseEvent.MOUSE_RELEASED,160,300);
      for(int i=0;i<18;i++)v.jump.advance(.016f);
      capture(v,path.resolve(n+"-airborne.png"));for(int i=18;i<50;i++)v.jump.advance(.016f);
      check(v.jump.actions==1&&v.jump.perfect,"perfect jump using real pointer down/up");
    }else{
      check(v.cabinet!=null,"cabinet");
      long seed=0;while(true){var m=new PhysicsArcadeEngine.Merge(seed++);if(m.next==m.nextAfter){v.merge=m;break;}}
      click(v,180,300);for(int i=0;i<120;i++)v.merge.advance(.016f);
      capture(v,path.resolve(n+"-drop.png"));
      click(v,180,300);for(int i=0;i<120&&v.merge.mergeSerial==0;i++)v.merge.advance(.016f);
      check(v.merge.actions==2&&v.merge.mergeSerial==1&&v.merge.score>0,"two drops merge");
    }
    capture(v,path.resolve(n+"-feedback.png"));check(v.fxAt!=0&&!v.feedback.isEmpty(),"feedback");
    click(v,320,33);check(field(svc,"game")==null,"exit");
    System.out.println("PASS actual town tier entry/inputs/feedback/exit "+n);
   }
  }finally{svc.onDestroy();}
 }
 public static void main(String[] args)throws Exception{
  try{SwingUtilities.invokeAndWait(()->{try{run(Path.of(args.length>0?args[0]:"previews/physics-art-journey-test"));}catch(Exception e){throw new RuntimeException(e);}});System.exit(0);}
  catch(Throwable e){e.printStackTrace();System.exit(1);}
 }
}
