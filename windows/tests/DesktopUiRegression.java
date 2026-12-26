package com.peachice.whitedragon;
import android.view.*;import android.widget.*;import android.content.SharedPreferences;
import java.awt.Component;import java.awt.Container;import java.lang.reflect.*;import java.util.*;import javax.swing.*;
public final class DesktopUiRegression{
 static void go(PetService p,String n)throws Exception{Method m=p.getClass().getDeclaredMethod(n);m.setAccessible(true);m.invoke(p);}
 static <T> List<T> all(Component c,Class<T> type){List<T> result=new ArrayList<>();if(type.isInstance(c))result.add(type.cast(c));if(c instanceof Container cont)for(Component child:cont.getComponents())result.addAll(all(child,type));return result;}
 static void require(boolean b,String msg){if(!b)throw new AssertionError(msg);}
 static TextView find(Component c,String value){for(TextView t:all(c,TextView.class))if(t.getText().toString().equals(value))return t;return null;}
 public static void main(String[] args)throws Exception{Throwable[] error={null};SwingUtilities.invokeAndWait(()->{try{
  PetService p=new PetService();p.onCreate();p.onStartCommand(new android.content.Intent(p,PetService.class),0,0);SharedPreferences prefs=p.getSharedPreferences(MainActivity.PREFS,0);
  for(int zoom:new int[]{80,110,145}){
   prefs.edit().putInt("desktop_ui_scale",zoom).commit();
   for(String page:new String[]{"showMenu","showHome","showShop","showBag","showDaily","showWorkshop","showBank","showPlayground","showSettings","showLottery","showCasino","showTemple"}){
    go(p,page);View v=WindowManager.lastView;require(v.getWidth()>460&&v.getHeight()>300, "bad frame "+page+" "+zoom);require(v.getWidth()<=1280&&v.getHeight()<=800,"offscreen");
    require(all(v,DesktopNavGlyph.class).isEmpty()&&all(v,DesktopWindowControl.class).stream().filter(c->c.isVisible()&&"返回上一页".equals(c.getToolTipText())).count()==(page.equals("showMenu")?0:1),"back control");
    List<ScrollView> scrolls=all(v,ScrollView.class);
    List<DistrictSceneView> districts=all(v,DistrictSceneView.class);List<ShopSceneView> shops=all(v,ShopSceneView.class);
    if(!districts.isEmpty()||!shops.isEmpty()){
      require(scrolls.isEmpty(),"illustrated district has reserved scroll "+page);
      View stage=!districts.isEmpty()?districts.get(0):shops.get(0);Container body=stage.getParent();
      require(stage.getX()==0&&stage.getY()==0&&stage.getWidth()==body.getWidth()&&stage.getHeight()==body.getHeight(),"scene does not fill body "+page);
      float[] pt=!districts.isEmpty()?districts.get(0).point(0):shops.get(0).point(0);
      require(SwingUtilities.getDeepestComponentAt(body,Math.round(pt[0]),Math.round(pt[1]))==stage,"scene hotspot obstructed "+page);
    }else{
      require(!scrolls.isEmpty(),"detail scroll region absent "+page);
      for(JScrollPane pane:all(v,JScrollPane.class))require(pane.getVerticalScrollBarPolicy()==ScrollPaneConstants.VERTICAL_SCROLLBAR_NEVER,"scrollbar not hidden");
      ScrollView main=scrolls.get(scrolls.size()-1);int before=main.getScrollY();main.scrollWheel(8);int after=main.getScrollY();
      if(page.equals("showSettings"))require(after>before,"scroll did not move "+page+" "+zoom);
      main.scrollTo(0,0);require(main.getScrollY()==0,"scroll reset");
    }
   }
  }
  prefs.edit().putInt("desktop_ui_scale",110).commit();go(p,"showSettings");View v=WindowManager.lastView;
  List<SeekBar> bars=all(v,SeekBar.class);require(!bars.isEmpty(),"scale slider");bars.get(0).setProgress(45);
  TextView apply=find(v,"应用缩放");require(apply!=null,"scale apply");apply.performClick();require(prefs.getInt("desktop_ui_scale",0)==125,"scale setting not persisted");
  DistrictSceneTest.enter(p,"showHome","progress");require(find(WindowManager.lastView,"小龙状态")!=null||find(WindowManager.lastView,"  小龙状态")!=null,"home action");
  p.onDestroy();System.out.println("PASS: 36 desktop page/zoom combinations, hidden scrollbars and actual scroll, persisted scale and home navigation");
 }catch(Throwable t){t.printStackTrace();error[0]=t;}});System.exit(error[0]==null?0:1);}
}
