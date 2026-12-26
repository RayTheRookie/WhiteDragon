package com.peachice.whitedragon;
import android.view.View;
import android.view.WindowManager;
import android.widget.TextView;
import java.awt.*;
import java.awt.event.*;
import java.lang.reflect.*;
import java.util.*;
import javax.swing.*;
public final class DesktopNavigationTest {
 static void check(boolean yes,String why){if(!yes)throw new AssertionError(why);}
 static void call(PetService p,String n)throws Exception{Method m=PetService.class.getDeclaredMethod(n);m.setAccessible(true);m.invoke(p);}
 static Object field(PetService p,String n)throws Exception{Field f=PetService.class.getDeclaredField(n);f.setAccessible(true);return f.get(p);}
 static <T> java.util.List<T> all(Component c,Class<T> type){java.util.List<T> a=new ArrayList<>();if(type.isInstance(c))a.add(type.cast(c));if(c instanceof Container cont)for(Component d:cont.getComponents())a.addAll(all(d,type));return a;}
 static View nav(Component c,String label){for(View v:all(c,View.class))if(v.getToolTipText()!=null&&v.getToolTipText().equals(label)&&!(v instanceof TextView))return v;throw new AssertionError("missing "+label);}
 static void visit(PetService p,String label)throws Exception{
    int idx=java.util.Arrays.asList((String[])field(p,"NAV_LABELS")).indexOf(label);
    check(idx>=0,label);Method m=PetService.class.getDeclaredMethod("navAction",int.class);m.setAccessible(true);
    ((Runnable)m.invoke(p,idx)).run();
 }
 static void click(View v){int x=Math.max(1,v.getWidth()/2),y=Math.max(1,v.getHeight()/2);for(MouseListener l:v.getMouseListeners()){l.mousePressed(new MouseEvent(v,MouseEvent.MOUSE_PRESSED,100,0,x,y,x,y,1,false,MouseEvent.BUTTON1));l.mouseReleased(new MouseEvent(v,MouseEvent.MOUSE_RELEASED,120,0,x,y,x,y,1,false,MouseEvent.BUTTON1));}}
 static View control(View v,String label){return all(v,DesktopWindowControl.class).stream().filter(c->label.equals(c.getToolTipText())).findFirst().orElseThrow();}
 public static void main(String[] a)throws Exception{
  Throwable[] failed={null};SwingUtilities.invokeAndWait(()->{PetService p=null;try{
   p=new PetService();p.onCreate();p.onStartCommand(new android.content.Intent(p,PetService.class),0,0);call(p,"showMenu");
   View root=WindowManager.lastView;Window peer=SwingUtilities.getWindowAncestor(root);Dimension size=root.getSize();WindowManager.LayoutParams original=(WindowManager.LayoutParams)field(p,"panelLayout");int x=original.x,y=original.y;check(root instanceof DesktopShell,"desktop shell");
   String[] tabs={"百货超市","背包","游乐场","日常","手作工坊","小龙银行","设置","彩票屋","游艺赌场","祈愿寺","小龙之家","小镇地图"};long[] timings=new long[tabs.length*3];int n=0;
   for(int k=0;k<3;k++)for(String tab:tabs){
    long start=System.nanoTime();visit(p,tab);timings[n++]=(System.nanoTime()-start)/1000000;
    check(field(p,"panel")==root&&WindowManager.lastView==root,"native shell replaced on "+tab);
    check(all(root,DesktopNavGlyph.class).isEmpty()&&all(root,DesktopMark.class).size()==1,"unexpected chrome");
    check(root.getSize().equals(size)&&original.x==x&&original.y==y&&field(p,"panelLayout")==original,"menu moved on "+tab);
    if(peer!=null)check(peer==SwingUtilities.getWindowAncestor(root)&&peer.isVisible(),"native window hidden/replaced");
    long visibleBack=all(root,DesktopWindowControl.class).stream().filter(v->v.isVisible()&&"返回上一页".equals(v.getToolTipText())).count();
    check(visibleBack==(tab.equals("小镇地图")?0:1),"root must have no back; descendants exactly one: "+tab);
    if(tab.equals("百货超市"))check(all(root,ShopSceneView.class).size()==1,"shop scene absent");
    else if(java.util.Set.of("小龙之家","小龙银行","游乐场","彩票屋","游艺赌场","祈愿寺").contains(tab))check(all(root,DistrictSceneView.class).size()==1,"district scene absent: "+tab);
    else if(!tab.equals("小镇地图"))check(!all(root,DesktopBanner.class).isEmpty(),"no gradient hero: "+tab);
   }
   visit(p,"小龙银行");click(control(root,"最小化菜单（保留小龙）"));check(field(p,"panel")==null,"minimize should hide menu");call(p,"openTownMenu");View restored=WindowManager.lastView;
   check(all(restored,DistrictSceneView.class).size()==1,"minimize restores prior bank page");
   click(control(restored,"关闭菜单"));check(field(p,"panel")==null,"close should hide menu");call(p,"openTownMenu");
   check(all(WindowManager.lastView,DesktopTownMap.class).size()==1,"close should reset to map");
   root=WindowManager.lastView;
   check(all(root,DesktopWindowControl.class).stream().noneMatch(v->v.isVisible()&&"返回上一页".equals(v.getToolTipText())),"map must not have visible back control");
   visit(p,"小龙银行");DesktopWindowControl back=(DesktopWindowControl)control(root,"返回上一页");check(back.isVisible(),"child back missing");
   click(back);check(all(root,DesktopTownMap.class).size()==1&&field(p,"panel")==root,"child back must return to map, not close");
   check(all(root,DesktopWindowControl.class).stream().noneMatch(v->v.isVisible()&&"返回上一页".equals(v.getToolTipText())),"map back reappeared");
   click(control(root,"关闭菜单"));check(field(p,"panel")==null,"map close remains available");
   Arrays.sort(timings);System.out.println("PASS: 36 Swing page changes; fixed shell bounds, native peer (where available), gradient banners, minimize restores bank, close resets map. Median "+timings[timings.length/2]+" ms, max "+timings[timings.length-1]+" ms.");
  }catch(Throwable e){e.printStackTrace();failed[0]=e;}finally{if(p!=null)p.onDestroy();}});System.exit(failed[0]==null?0:1);
 }
}
