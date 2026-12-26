package com.peachice.whitedragon;
import android.view.View;
import android.view.WindowManager;
import java.awt.*;
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;
import java.lang.reflect.*;
import java.util.ArrayList;
import java.util.List;
import javax.swing.SwingUtilities;

/** Windows real menu/button events, result fixtures and lifecycle suppression, using a disposable LOCALAPPDATA. */
public final class DesktopMiniGameBackTest {
    static Object field(Object o,String n)throws Exception{Field f=o.getClass().getDeclaredField(n);f.setAccessible(true);return f.get(o);}
    static void set(Object o,String n,Object value)throws Exception{Field f=o.getClass().getDeclaredField(n);f.setAccessible(true);f.set(o,value);}
    static void call(PetService p,String n,Class<?>[] args,Object... a)throws Exception{Method m=p.getClass().getDeclaredMethod(n,args);m.setAccessible(true);m.invoke(p,a);}
    static void check(boolean ok,String msg){if(!ok)throw new AssertionError(msg);}
    static <T> void collect(Component c,Class<T> type,List<T> out){if(type.isInstance(c))out.add(type.cast(c));if(c instanceof Container)for(Component child:((Container)c).getComponents())collect(child,type,out);}
    static <T> List<T> all(Component c,Class<T> type){List<T> out=new ArrayList<>();collect(c,type,out);return out;}
    static void click(View v,int x,int y){
        v.dispatchEvent(new MouseEvent(v,MouseEvent.MOUSE_PRESSED,System.currentTimeMillis(),0,x,y,1,false,MouseEvent.BUTTON1));
        v.dispatchEvent(new MouseEvent(v,MouseEvent.MOUSE_RELEASED,System.currentTimeMillis(),0,x,y,1,false,MouseEvent.BUTTON1));
    }
    static void logical(View v,int x,int y){
        float scale=Math.min(v.getWidth()/360f,v.getHeight()/640f);
        click(v,Math.round((v.getWidth()-360*scale)/2+x*scale),Math.round((v.getHeight()-640*scale)/2+y*scale));
    }
    static void draw(View v){
        BufferedImage b=new BufferedImage(v.getWidth(),v.getHeight(),BufferedImage.TYPE_INT_ARGB_PRE);
        Graphics2D g=b.createGraphics();try{v.paint(g);}finally{g.dispose();}
    }
    static View launch(PetService p,int mode)throws Exception{
        CareModel care=(CareModel)field(p,"care");care.fullness=100;care.energy=100;
        int tier=CareModel.gameTier(mode);
        call(p,"showPlaygroundZone",new Class[]{int.class},tier);
        List<DistrictArtCard> cards=all(WindowManager.lastView,DistrictArtCard.class);
        DistrictArtCard tile=cards.get(TownCatalog.games(tier).indexOf(mode));
        click(tile,Math.max(1,tile.getWidth()/2),Math.max(1,tile.getHeight()/2));
        View game=(View)field(p,"game");check(game!=null&&field(p,"panel")==null,"tile failed mode "+mode);
        return game;
    }
    static void finished(View v,int mode)throws Exception{
        // Deterministic end states avoid playing long rounds; paint uses real result rendering/report code.
        if(mode==6){AngryDragonScene a=((ActionArcadeView)v).angry;a.started=true;a.game.finished=true;} else if(mode==4){set(field(v,"game"),"result",GomokuEngine.BLACK);}
        else{
            int startY=mode<=3?386:mode>=10?372:372;
            logical(v,180,startY);
            Object engine=field(v,mode==8?"jump":mode==9?"merge":mode>=10?"engine":"game");
            set(engine,"finished",true);
        }
        draw(v);
    }
    static void checkTierPage(PetService p,int tier)throws Exception{
        View panel=(View)field(p,"panel");
        check(field(p,"game")==null&&panel!=null&&(boolean)field(p,"menu"),"result must reopen parent panel");
        check(panel==WindowManager.lastView,"parent is actual current window");
        List<DistrictArtCard> cards=all(panel,DistrictArtCard.class);
        check(cards.size()==TownCatalog.games(tier).size(),"wrong tier card count "+tier);
        String[] names=(String[])field(p,"ALL_GAME_NAMES");
        for(int i=0;i<cards.size();i++)check(cards.get(i).getToolTipText().startsWith(names[TownCatalog.games(tier).get(i)]),"wrong tier title "+tier);
        check(((View)field(p,"root")).getVisibility()==View.VISIBLE,"pet not restored");
        check(field(p,"gameReturn")==null,"stale return route retained");
    }
    static void run()throws Exception{
        PetService p=new PetService();p.onCreate();p.onStartCommand(new android.content.Intent(p,PetService.class),0,0);
        try{
            CareModel care=(CareModel)field(p,"care");care.tier=3;
            for(int mode=0;mode<CareModel.GAME_COUNT;mode++){
                View v=launch(p,mode);
                if(mode!=CareModel.RESCUE_GAME)finished(v,mode);
                // GameView has a distinct result button. Other modes use the header exit beside retry.
                if(mode==6){AngryDragonScene a=((ActionArcadeView)v).angry;click(v,Math.round(a.ox+a.W*.5f*a.viewScale),Math.round(a.oy+(a.startBottom()+18)*a.viewScale));}else if(mode<=3)logical(v,mode==3?245:180,389);else logical(v,315,33);
                checkTierPage(p,CareModel.gameTier(mode));
                check(care.tier==3,"disposable tier changed");
                check(mode==6?((ActionArcadeView)v).angry.closed:(boolean)field(v,"closed"),"result did not close old view");
                // Back one further level returns to the arcade map; use the actual desktop back control.
                List<DesktopWindowControl> controls=all((View)field(p,"panel"),DesktopWindowControl.class);
                DesktopWindowControl back=controls.stream().filter(c->"返回上一页".equals(c.getToolTipText())).findFirst().orElseThrow();
                click(back,Math.max(1,back.getWidth()/2),Math.max(1,back.getHeight()/2));
                check(!all((View)field(p,"panel"),DistrictSceneView.class).isEmpty(),"wrong parent of tier page");
                System.out.println("PASS game "+mode+(mode==CareModel.RESCUE_GAME?" manual exit":" result/back")+" → exact tier "+CareModel.gameTier(mode)+" → arcade map");
            }
            // Manual exit before a result must also preserve the list; retry/back shouldn't leave stale routes.
            View interrupted=launch(p,7);logical(interrupted,315,33);checkTierPage(p,CareModel.gameTier(7));
            // Direct launch without a tier source returns to arcade landing.
            care.fullness=100;care.energy=100;call(p,"startGame",new Class[]{int.class},0);
            View direct=(View)field(p,"game");logical(direct,315,33);
            check(field(p,"game")==null&&!all((View)field(p,"panel"),DistrictSceneView.class).isEmpty(),"direct launch lost default arcade landing");
            // Lifecycle close is not a user back action and must not reopen the menu.
            launch(p,3);call(p,"closeActiveGame",new Class[]{});
            check(field(p,"game")==null&&field(p,"panel")==null&&field(p,"gameReturn")==null,"lifecycle close reopened menu");
            launch(p,4);call(p,"setVisible",new Class[]{boolean.class},false);
            check(field(p,"game")==null&&field(p,"panel")==null&&field(p,"gameReturn")==null,"hide reopened game parent");
            call(p,"setVisible",new Class[]{boolean.class},true);
            System.out.println("PASS direct/default route, interruption, shutdown/hide suppression");
        }finally{p.onDestroy();}
    }
    public static void main(String[] args)throws Exception{
        try{SwingUtilities.invokeAndWait(()->{try{run();}catch(Exception e){throw new RuntimeException(e);}});System.exit(0);}
        catch(Throwable ex){ex.printStackTrace();System.exit(1);}
    }
}
