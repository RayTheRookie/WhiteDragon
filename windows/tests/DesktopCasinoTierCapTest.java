package com.peachice.whitedragon;
import android.content.Context;
import android.view.View;
import android.graphics.RectF;
import java.awt.*;
import java.awt.event.*;
import java.awt.image.BufferedImage;
import java.lang.reflect.*;
import java.io.File;
import javax.imageio.ImageIO;
import javax.swing.SwingUtilities;

/** Native dedicated casino entry/controls with disposable in-memory model and wallet. */
public final class DesktopCasinoTierCapTest {
 static void check(boolean b,String s){if(!b)throw new AssertionError(s);}
 static Object get(Object o,String n)throws Exception{Field f=o.getClass().getDeclaredField(n);f.setAccessible(true);return f.get(o);}
 static Object call(Object o,String n,Class<?>[] t,Object... a)throws Exception{Method m=o.getClass().getDeclaredMethod(n,t);m.setAccessible(true);return m.invoke(o,a);}
 static View scene(Component o){
  if(o instanceof RouletteSceneView||o instanceof DiceSceneView||o instanceof BlackjackSceneView||o instanceof PokerSceneView||o instanceof SlotSceneView)return (View)o;
  if(o instanceof Container)for(Component c:((Container)o).getComponents()){View v=scene(c);if(v!=null)return v;}return null;
 }
 static void paint(View v,File out,String name)throws Exception{
  BufferedImage image=new BufferedImage(v.getWidth(),v.getHeight(),BufferedImage.TYPE_INT_ARGB_PRE);
  Graphics2D g=image.createGraphics();try{v.paint(g);}finally{g.dispose();}
  if(name!=null)ImageIO.write(image,"png",new File(out,name+".png"));
 }
 static float[] center(RectF r){check(r!=null,"missing control");return new float[]{r.centerX(),r.centerY()};}
 static float[] roulette(RouletteSceneView v,int k)throws Exception{
  Object l=call(v,"geometry",new Class[0]);Class<?> cls=l.getClass();
  float sx=(float)get(l,"stakeX"), sy=(float)get(l,"stakeY"),sw=(float)get(l,"stakeW");
  float scale=(float)call(v,"scale",new Class[]{cls},l),ox=(float)call(v,"ox",new Class[]{cls},l),oy=(float)call(v,"oy",new Class[]{cls},l);
  return new float[]{ox+scale*(sx+sw*(k+.5f)/6),oy+scale*(sy+15)};
 }
 static void click(View v,float[] pt){
  int x=Math.round(pt[0]),y=Math.round(pt[1]);
  check(x>=0&&y>=0&&x<v.getWidth()&&y<v.getHeight(),"visible control");
  v.dispatchEvent(new MouseEvent(v,MouseEvent.MOUSE_PRESSED,System.currentTimeMillis(),0,x,y,1,false,MouseEvent.BUTTON1));
  v.dispatchEvent(new MouseEvent(v,MouseEvent.MOUSE_RELEASED,System.currentTimeMillis(),0,x,y,1,false,MouseEvent.BUTTON1));
 }
 static float[] point(View v,int kind)throws Exception{
  // kind: minus 1000, plus 1000, maximum or info modal (slots).
  if(v instanceof RouletteSceneView)return roulette((RouletteSceneView)v,kind==0?0:kind==1?5:3);
  if(v instanceof BlackjackSceneView)return ((BlackjackSceneView)v).actionPoint(BlackjackSceneView.STAKE+(kind==0?0:kind==1?5:3));
  if(v instanceof PokerSceneView)return ((PokerSceneView)v).actionPoint(PokerSceneView.STAKE+(kind==0?0:kind==1?5:3));
  if(v instanceof DiceSceneView)return center(((DiceSceneView)v).controlBounds(kind==0?DiceSceneView.MINUS1000:kind==1?DiceSceneView.PLUS1000:DiceSceneView.MAXIMUM));
  return center(((SlotSceneView)v).controlBounds(kind==0?SlotSceneView.MINUS1000:kind==1?SlotSceneView.PLUS1000:SlotSceneView.INFO));
 }
 static void run(File out)throws Exception{
  out.mkdirs();int[] caps={10000,25000,50000,100000};
  for(int t=0;t<4;t++)for(int mode=1;mode<=5;mode++)for(int[] dim:new int[][]{{380,740},{800,550}}){
   CareModel c=new CareModel();c.coins=200000;c.tier=t;CasinoModel m=new CasinoModel(new java.util.Random(100),new java.util.Random(99));
   CasinoPanel p=new CasinoPanel(new Context(),c,m,()->{});p.bet=200000;p.openSceneMode(mode);
   View v=scene(p);check(v!=null,"dedicated casino scene");v.setSize(dim[0],dim[1]);v.doLayout();v.syncSizeHook();
   paint(v,out,null);check((int)get(v,"stake")==caps[t],"constructor clamp "+mode+"/"+t);
   click(v,point(v,1));paint(v,out,null);check((int)get(v,"stake")==caps[t],"plus cap");
   click(v,point(v,0));paint(v,out,null);check((int)get(v,"stake")==caps[t]-1000,"minus valid");
   click(v,point(v,1));paint(v,out,null);check((int)get(v,"stake")==caps[t],"plus returns cap");
   click(v,point(v,2));paint(v,out,(t==0||t==3)?"tier-"+t+"-game-"+mode+"-"+dim[0]:null);
   check((int)get(v,"stake")==caps[t],"max/info no change");
   check(c.coins==200000&&m.mode()==CasinoModel.NONE,"no stake committed during edits");
  }
  System.out.println("PASS 4 tiers x 5 actual dedicated casino scene entries x 2 layouts, native minus/plus/max controls, wallet/escrow untouched.");
 }
 public static void main(String[] args)throws Exception{
  try{SwingUtilities.invokeAndWait(()->{try{run(new File(args.length>0?args[0]:"previews/casino-tier-cap"));}catch(Exception e){throw new RuntimeException(e);}});System.exit(0);}
  catch(Throwable t){t.printStackTrace();System.exit(1);}
 }
}
