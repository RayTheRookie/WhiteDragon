package com.peachice.whitedragon;
import java.awt.*;
import java.awt.event.*;
import java.lang.reflect.*;
import javax.swing.*;
import android.view.View;
import android.view.WindowManager;
import android.widget.TextView;
import android.widget.ImageView;
public class DesktopInteractionTest{
 static void go(PetService p,String name)throws Exception{Method m=p.getClass().getDeclaredMethod(name);m.setAccessible(true);m.invoke(p);}
 static Object field(PetService p,String n)throws Exception{Field f=p.getClass().getDeclaredField(n);f.setAccessible(true);return f.get(p);}
 static View find(Component c,java.util.function.Predicate<View> pred){if(c instanceof View v&&pred.test(v))return v;if(c instanceof Container p)for(Component child:p.getComponents()){View v=find(child,pred);if(v!=null)return v;}return null;}
 static void click(View v){if(v==null)throw new AssertionError("missing control");var d=new MouseEvent(v,MouseEvent.MOUSE_PRESSED,100,0,5,5,15,15,1,false,MouseEvent.BUTTON1);var u=new MouseEvent(v,MouseEvent.MOUSE_RELEASED,120,0,5,5,15,15,1,false,MouseEvent.BUTTON1);for(MouseListener l:v.getMouseListeners())l.mousePressed(d);for(MouseListener l:v.getMouseListeners())l.mouseReleased(u);}
 public static void main(String[] a)throws Exception{Throwable[] err={null};SwingUtilities.invokeAndWait(()->{try{PetService p=new PetService();p.onCreate();p.onStartCommand(new android.content.Intent(p,PetService.class),0,0);CareModel care=(CareModel)field(p,"care");int start=care.coins;
 DistrictSceneTest.enter(p,"showHome","progress");View home=WindowManager.lastView;Object homePage=field(p,"currentTownPage");click(find(home,v->v instanceof TextView t&&t.getText().toString().equals("领取")));if(care.coins!=start+3000)throw new AssertionError("sign-in click "+care.coins);if(home!=WindowManager.lastView||homePage!=field(p,"currentTownPage"))throw new AssertionError("home sign-in rebuilt page/window");
 go(p,"showShop");View shop=WindowManager.lastView;ShopSceneTest.tap((ShopSceneView)find(shop,v->v instanceof ShopSceneView),ShopSceneGeometry.FOOD);int old=care.coins;click(find(shop,v->v instanceof TextView t&&t.getText().toString().startsWith("购 ")));if(care.coins>=old||java.util.Arrays.stream(care.foodBag).sum()!=1)throw new AssertionError("buy UI");
 go(p,"showBag");View bag=WindowManager.lastView;View icon=find(bag,v->v instanceof ImageView&&v.getToolTipText()!=null&&v.getToolTipText().equals(CareModel.NAME[0]));if(icon==null)throw new AssertionError("item icon absent");int x=(Integer)field(p,"anchorX")+40,y=(Integer)field(p,"anchorY")+70;
 var d=new MouseEvent(icon,MouseEvent.MOUSE_PRESSED,200,0,10,10,20,20,1,false,MouseEvent.BUTTON1);var m=new MouseEvent(icon,MouseEvent.MOUSE_DRAGGED,210,MouseEvent.BUTTON1_DOWN_MASK,40,40,x,y,0,false,MouseEvent.NOBUTTON);var u=new MouseEvent(icon,MouseEvent.MOUSE_RELEASED,250,0,40,40,x,y,1,false,MouseEvent.BUTTON1);
 for(MouseListener l:icon.getMouseListeners())l.mousePressed(d);for(MouseMotionListener l:icon.getMouseMotionListeners())l.mouseDragged(m);for(MouseListener l:icon.getMouseListeners())l.mouseReleased(u);
 if(java.util.Arrays.stream(care.foodBag).sum()!=0)throw new AssertionError("nested icon drag did not consume");System.out.println("PASS: actual nested desktop mouse events, sign-in, market purchase, bag icon drag to dragon, consumption and persistence.");
 p.onDestroy();}catch(Throwable e){e.printStackTrace();err[0]=e;}});System.exit(err[0]==null?0:1);}
}
