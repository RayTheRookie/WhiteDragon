package com.peachice.whitedragon;
import android.view.View;
import android.view.WindowManager;
import java.awt.Component;
import java.awt.Container;
import java.awt.event.MouseEvent;
import java.lang.reflect.*;
import javax.swing.SwingUtilities;
/** Headless, disposable save: actual production gates, Pro entries, backward score-key persistence. */
public final class DesktopMiniGameQaTest{
 static Object field(Object o,String n)throws Exception{Field f=o.getClass().getDeclaredField(n);f.setAccessible(true);return f.get(o);}
 static void call(PetService p,String n,Class<?>[] args,Object... a)throws Exception{Method m=p.getClass().getDeclaredMethod(n,args);m.setAccessible(true);m.invoke(p,a);}
 static void cards(Component c,java.util.List<DistrictArtCard> found){if(c instanceof DistrictArtCard)found.add((DistrictArtCard)c);if(c instanceof Container)for(Component child:((Container)c).getComponents())cards(child,found);}
 static void run()throws Exception{
  PetService p=new PetService();p.onCreate();p.onStartCommand(new android.content.Intent(p,PetService.class),0,0);
  try{
   CareModel care=(CareModel)field(p,"care");care.tier=0;int locked=0;
   // Simulate pre-4.14 preferences: all old keys populated, appended ID absent.
   android.content.SharedPreferences prefs=(android.content.SharedPreferences)field(p,"prefs");
   android.content.SharedPreferences.Editor legacy=prefs.edit().remove("best_game_12");
   for(int i=0;i<12;i++)legacy.putInt("best_game_"+i,100+i);legacy.commit();
   call(p,"loadCare",new Class[]{});
   for(int i=0;i<12;i++)if(care.bestScores[i]!=100+i)throw new AssertionError("old score moved "+i);
   if(care.bestScores[12]!=0)throw new AssertionError("new score default");
   care.bestScores[12]=42;call(p,"saveCare",new Class[]{});care.bestScores[12]=0;
   call(p,"loadCare",new Class[]{});if(care.bestScores[12]!=42)throw new AssertionError("new score persists");
   for(int i=0;i<12;i++)if(care.bestScores[i]!=100+i)throw new AssertionError("old score broken "+i);
   System.out.println("PASS legacy 12 score keys; new mode score defaults to zero and persists separately");
   for(int mode=0;mode<CareModel.GAME_COUNT;mode++){
    care.fullness=100;care.energy=100;
    care.tier=0;int required=CareModel.gameTier(mode);
    if(required>0){
        locked++;care.tier=required-1;call(p,"startGame",new Class[]{int.class},mode);
        if(field(p,"game")!=null)throw new AssertionError("locked direct route "+mode);
        call(p,"showPlaygroundZone",new Class[]{int.class},required);
        java.util.List<DistrictArtCard> hidden=new java.util.ArrayList<>();cards(WindowManager.lastView,hidden);
        DistrictArtCard lock=hidden.get(TownCatalog.games(required).indexOf(mode));
        if(lock.available)throw new AssertionError("locked tile marked available "+mode);
        int lx=Math.max(1,lock.getWidth()/2),ly=Math.max(1,lock.getHeight()/2);
        lock.dispatchEvent(new MouseEvent(lock,MouseEvent.MOUSE_PRESSED,System.currentTimeMillis(),0,lx,ly,1,false,MouseEvent.BUTTON1));
        lock.dispatchEvent(new MouseEvent(lock,MouseEvent.MOUSE_RELEASED,System.currentTimeMillis(),0,lx,ly,1,false,MouseEvent.BUTTON1));
        if(field(p,"game")!=null)throw new AssertionError("clicked locked route "+mode);
    }
    care.tier=3;
    int tier=CareModel.gameTier(mode);call(p,"showPlaygroundZone",new Class[]{int.class},tier);
    java.util.List<DistrictArtCard> tiles=new java.util.ArrayList<>();cards(WindowManager.lastView,tiles);
    DistrictArtCard tile=tiles.get(TownCatalog.games(tier).indexOf(mode));int x=Math.max(1,tile.getWidth()/2),y=Math.max(1,tile.getHeight()/2);
    tile.dispatchEvent(new MouseEvent(tile,MouseEvent.MOUSE_PRESSED,System.currentTimeMillis(),0,x,y,1,false,MouseEvent.BUTTON1));
    tile.dispatchEvent(new MouseEvent(tile,MouseEvent.MOUSE_RELEASED,System.currentTimeMillis(),0,x,y,1,false,MouseEvent.BUTTON1));
    View game=(View)field(p,"game");if(game==null||care.tier!=3)throw new AssertionError("QA entry or tier failure mode "+mode);
    call(p,"closeActiveGame",new Class[]{});
    if(field(p,"game")!=null||care.tier!=3)throw new AssertionError("QA close/tier mode "+mode);
   }
   if(locked!=7)throw new AssertionError("Free must lock exactly seven games");
   System.out.println("PASS all 13 game entries at Pro; "+locked+" remain locked by normal model tier rules; tier unchanged");
  }finally{p.onDestroy();}
 }
 public static void main(String[] a)throws Exception{try{SwingUtilities.invokeAndWait(()->{try{run();}catch(Exception e){throw new RuntimeException(e);}});System.exit(0);}catch(Throwable e){e.printStackTrace();System.exit(1);}}
}
