package com.peachice.whitedragon;
import android.view.View;
import android.view.WindowManager;
import android.widget.TextView;
import java.awt.*;
import java.awt.event.*;
import java.lang.reflect.*;
import javax.swing.*;
public final class DesktopWorkshopTest {
    static void check(boolean b,String s){if(!b)throw new AssertionError(s);}
    static void call(PetService p,String n)throws Exception{Method m=PetService.class.getDeclaredMethod(n);m.setAccessible(true);m.invoke(p);}
    static Object field(PetService p,String n)throws Exception{Field f=PetService.class.getDeclaredField(n);f.setAccessible(true);return f.get(p);}
    static View find(Component c,java.util.function.Predicate<View> predicate){
        if(c instanceof View v&&predicate.test(v))return v;
        if(c instanceof Container cont)for(Component child:cont.getComponents()){View found=find(child,predicate);if(found!=null)return found;}
        return null;
    }
    static View tooltip(String label){return find(WindowManager.lastView,v->label.equals(v.getToolTipText()));}
    static View text(String label){return find(WindowManager.lastView,v->v instanceof TextView t&&label.equals(t.getText().toString()));}
    static void click(View v){
        check(v!=null,"missing UI control");int x=Math.max(1,v.getWidth()/2),y=Math.max(1,v.getHeight()/2);
        for(MouseListener l:v.getMouseListeners()){
            l.mousePressed(new MouseEvent(v,MouseEvent.MOUSE_PRESSED,100,0,x,y,x,y,1,false,MouseEvent.BUTTON1));
            l.mouseReleased(new MouseEvent(v,MouseEvent.MOUSE_RELEASED,120,0,x,y,x,y,1,false,MouseEvent.BUTTON1));
        }
    }
    public static void main(String[] args)throws Exception{
        Throwable[] error={null};SwingUtilities.invokeAndWait(()->{PetService p=null;try{
            p=new PetService();p.onCreate();p.onStartCommand(new android.content.Intent(p,PetService.class),0,0);
            CareModel care=(CareModel)field(p,"care");WorkshopEconomy w=(WorkshopEconomy)field(p,"workshop");
            care.tier=3;care.fullness=100;care.fitness=100;w.rawBag[0]=w.rawBag[2]=w.rawBag[1]=3;w.toolBag[0]=1;
            call(p,"showWorkshop");
            Object signPage=field(p,"currentTownPage");View signShell=WindowManager.lastView;int signingWallet=care.coins;
            View claim=text("领取");check(claim!=null,"workshop sign-in control");
            click(claim);check(care.coins==signingWallet+WorkshopEconomy.SIGN_IN_REWARD,"workshop sign-in actual reward");
            check(field(p,"currentTownPage")==signPage&&WindowManager.lastView==signShell&&text("已签到")!=null,"sign-in updates locally without page replacement");
            View a=tooltip("材料 A，未选择"),b=tooltip("材料 B，未选择"),c=tooltip("材料 C，未选择"),tool=tooltip("可复用工具，未选择");
            check(a!=null&&b!=null&&c!=null&&tool!=null,"all four workbench slots exist");
            check(tool.getWidth()>a.getWidth()&&tool.getWidth()>b.getWidth(),"central tool larger");
            click(a);click(tooltip("面粉"));check(tooltip("材料 A，面粉")!=null,"material slot selected via icon");
            click(tooltip("材料 B，未选择"));click(tooltip("面粉"));check(tooltip("材料 B，面粉")!=null,"same material selected into second slot");
            Method forecast=PetService.class.getDeclaredMethod("craftForecast");forecast.setAccessible(true);
            check(forecast.invoke(p).toString().contains("面粉 ×2（库存 3）"),"two same slots require two items");
            // Batch count three requires six; shortage must stay visible even with two occupied slots.
            Field qty=PetService.class.getDeclaredField("craftQty");qty.setAccessible(true);qty.setInt(p,3);
            check(forecast.invoke(p).toString().contains("面粉 ×6（库存 3 · 缺 3）"),"batch preview reports exact duplicate shortage");
            qty.setInt(p,1);
            // Third remains explicitly empty, tool deliberately none. Missing tool MUST create garbage.
            click(text("开始加工 · 探索组合"));
            check(w.busy()&&w.jobKind()==WorkshopEconomy.TRASH&&w.jobTool()==-1,"actual UI starts workshop with wrong/no tool");
            check(w.rawBag[0]==1&&w.rawBag[2]==3&&care.fullness==98&&care.fitness==99,"UI starts real stat deduction");
            call(p,"showWorkshop");
            ((DragonPhysics)field(p,"physics")).state=DragonPhysics.PEEK; // deterministic fixture after edge arrival
            Object busyPage=field(p,"currentTownPage");View busyShell=WindowManager.lastView;check(field(p,"workshopProgress")!=null,"busy progress mounted");
            Method update=PetService.class.getDeclaredMethod("updateWorkshop",long.class,long.class,boolean.class);update.setAccessible(true);
            int before=w.trashBag;int steps=0;while(w.busy()&&steps++<2000)update.invoke(p,System.currentTimeMillis(),1000L,true);
            check(!w.busy()&&w.trashBag==before+1,"actual timer completion credits inventory exactly once");
            check(field(p,"currentTownPage")==busyPage&&WindowManager.lastView==busyShell&&field(p,"workshopProgress")==null,"completed content swaps in same mounted page/window");
            // Verify bag details expose the odd item use button and its actual economy effect.
            w.oddBag[0]=1;care.fullness=40;care.mood=60;call(p,"showBag");
            click(tooltip(WorkshopEconomy.TRASH_NAMES[1]));click(text("使用一次"));
            check(w.oddBag[0]==0&&care.fullness==48&&care.mood==57,"actual odd consumption from backpack");
            System.out.println("DesktopWorkshopTest: four slots with larger central tool, mouse selects icons, no-tool start creates garbage with stats charged, backpack odd item click-use succeeds.");
        }catch(Throwable x){error[0]=x;x.printStackTrace();}finally{if(p!=null)p.onDestroy();}});
        System.exit(error[0]==null?0:1);
    }
}
