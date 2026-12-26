package com.peachice.whitedragon;
import android.view.View;
import android.widget.TextView;
import java.awt.*;
import java.awt.event.MouseEvent;
import java.lang.reflect.*;
import java.util.*;
import javax.swing.SwingUtilities;
/** Isolated real desktop menu routes: purchase, bag, item use, settings, status and game exclusion. */
public final class DesktopPersistentHudTest {
 static Object field(Object o,String k)throws Exception{Field f=o.getClass().getDeclaredField(k);f.setAccessible(true);return f.get(o);}
 static void call(Object o,String m,Class<?>[] t,Object... a)throws Exception{Method f=o.getClass().getDeclaredMethod(m,t);f.setAccessible(true);f.invoke(o,a);}
 static void check(boolean v,String m){if(!v)throw new AssertionError(m);}
 static <T> void collect(Component c,Class<T> t,java.util.List<T> out){if(t.isInstance(c))out.add(t.cast(c));if(c instanceof Container)for(Component i:((Container)c).getComponents())collect(i,t,out);}
 static <T> java.util.List<T> all(Component c,Class<T> t){java.util.List<T> out=new ArrayList<>();collect(c,t,out);return out;}
 static void click(View v){int x=Math.max(1,v.getWidth()/2),y=Math.max(1,v.getHeight()/2);
  v.dispatchEvent(new MouseEvent(v,MouseEvent.MOUSE_PRESSED,System.currentTimeMillis(),0,x,y,1,false,MouseEvent.BUTTON1));
  v.dispatchEvent(new MouseEvent(v,MouseEvent.MOUSE_RELEASED,System.currentTimeMillis(),0,x,y,1,false,MouseEvent.BUTTON1));}
 static View panel(PetService p)throws Exception{return (View)field(p,"panel");}
 static View icon(PetService p,String description)throws Exception{return all(panel(p),View.class).stream().filter(v->description.equals(v.getToolTipText())).findFirst().orElseThrow(()->new AssertionError("missing "+description));}
 static TextView text(PetService p,String prefix)throws Exception{return all(panel(p),TextView.class).stream().filter(v->v.getText().toString().startsWith(prefix)).findFirst().orElseThrow(()->new AssertionError("missing text "+prefix));}
 static void controls(PetService p)throws Exception{
  check(icon(p,"打开设置").getVisibility()==View.VISIBLE,"settings visible");check(icon(p,"打开背包").getVisibility()==View.VISIBLE,"bag visible");
  java.util.List<TownHudStatus> h=all(panel(p),TownHudStatus.class);check(h.size()==2,"two HUD views");
  TownHudStatus compact=h.stream().filter(v->!v.detailed).findFirst().get(),detail=h.stream().filter(v->v.detailed).findFirst().get();
  check(compact.getVisibility()==View.VISIBLE,"compact visible");
  if(detail.getVisibility()!=View.VISIBLE)click(compact);check(detail.getVisibility()==View.VISIBLE&&detail.getHeight()>0,"all 8 stats expanded and laid out");click(compact);check(detail.getVisibility()==View.GONE,"expanded closes");
 }
 static void render(PetService p,String name)throws Exception{
  View v=panel(p);v.doLayout();java.awt.image.BufferedImage img=new java.awt.image.BufferedImage(v.getWidth(),v.getHeight(),java.awt.image.BufferedImage.TYPE_INT_ARGB_PRE);
  java.awt.Graphics2D g=img.createGraphics();try{v.paint(g);}finally{g.dispose();}
  java.io.File out=new java.io.File("previews");out.mkdirs();javax.imageio.ImageIO.write(img,"png",new java.io.File(out,name+".png"));
 }
 static boolean effectiveVisible(Component v){for(Component c=v;c!=null;c=c.getParent())if(!c.isVisible())return false;return true;}
 static void excluded(PetService p)throws Exception{
  check(!effectiveVisible(icon(p,"打开设置"))&&!effectiveVisible(icon(p,"打开背包")),"game interior hides corner icons");
  check(all(panel(p),TownHudStatus.class).stream().noneMatch(DesktopPersistentHudTest::effectiveVisible),"game interior hides all attributes");
 }
 static void run()throws Exception{
  PetService p=new PetService();p.onCreate();p.onStartCommand(new android.content.Intent(p,PetService.class),0,0);
  try{
   CareModel care=(CareModel)field(p,"care");care.tier=3;care.coins=100000;care.fullness=25;care.health=care.energy=100;
   Arrays.fill(care.foodBag,0);
   call(p,"showShopShelf",new Class[]{int.class,int.class},ShopSceneGeometry.FOOD,0);Object source=field(p,"currentTownPage");controls(p);
   int beforeCoins=care.coins;click(text(p,"购 "));check(care.coins<beforeCoins,"actual purchase debited tokens");
   int item=-1;for(int i=0;i<care.foodBag.length;i++)if(care.foodBag[i]>0){item=i;break;}check(item>=0,"food bought");
   render(p,"persistent-hud-shelf");click(icon(p,"打开背包"));check(field(p,"currentTownPage")!=source,"bag opens from shelf");controls(p);
   click(text(p,CareModel.NAME[item]));click(text(p,"喂给小龙"));
   check(care.foodBag[item]==0&&care.fullness>25,"actual item used");check(field(p,"currentTownPage")==source,"returns exact original purchased shelf instance");
   controls(p);render(p,"persistent-hud-return");click(icon(p,"打开设置"));controls(p);click(icon(p,"打开设置"));check(field(p,"currentTownPage")==source,"settings returns to same page");
   call(p,"showShop",new Class[]{});render(p,"persistent-hud-supermarket");TownHudStatus compact=all(panel(p),TownHudStatus.class).stream().filter(v->!v.detailed).findFirst().get();click(compact);render(p,"persistent-hud-expanded");click(compact);
   for(int width:new int[]{380,800}){View shell=panel(p);shell.setSize(width,width==380?740:550);shell.doLayout();controls(p);render(p,"persistent-hud-"+width);TownHudStatus h=all(shell,TownHudStatus.class).stream().filter(v->!v.detailed).findFirst().get();click(h);render(p,"persistent-hud-expanded-"+width);click(h);}
   for(String m:new String[]{"showHome","showBank","showShop","showPlayground","showLottery","showTemple","showCasino"}){call(p,m,new Class[]{});controls(p);Object origin=field(p,"currentTownPage");click(icon(p,"打开背包"));click(icon(p,"打开背包"));check(field(p,"currentTownPage")==origin,m+" preserves origin");}
   for(String mode:new String[]{"roulette","dice","blackjack","poker","slots"}){
    DistrictSceneTest.enter(p,"showCasino",mode);excluded(p);check(all(panel(p),CasinoPanel.class).size()==1,"actual casino play viewport "+mode);
    DesktopNavigationTest.click(DesktopNavigationTest.control(panel(p),"返回上一页"));controls(p);
   }
   for(String mode:new String[]{"ssq","scratch","tickets"}){call(p,"showLotteryMode",new Class[]{String.class},mode);controls(p);}
   call(p,"showTempleMode",new Class[]{String.class},"tarot");controls(p);
   care.fullness=care.energy=care.health=100;call(p,"startGame",new Class[]{int.class},0);check(field(p,"panel")==null,"actual minigame excludes town HUD");check(field(p,"game")!=null,"game created");
   System.out.println("PASS purchase->backpack->actual food use->same shelf, settings->same scene, 8 stats, 7 district routes, all 5 casino game interiors excluded, lottery and temple HUD kept, arcade minigame exclusion");
  }finally{p.onDestroy();}
 }
 public static void main(String[] args)throws Exception{try{SwingUtilities.invokeAndWait(()->{try{run();}catch(Exception e){throw new RuntimeException(e);}});System.exit(0);}catch(Throwable e){e.printStackTrace();System.exit(1);}}
}
