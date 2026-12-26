package com.peachice.whitedragon;
import android.view.View;
import android.view.WindowManager;
import javax.swing.SwingUtilities;
import static com.peachice.whitedragon.DesktopNavigationTest.*;

/** Production map/casino hotspot, real layout and back path. Uses isolated preferences in verify-menu. */
public final class DesktopPokerEntryTest {
    static void run()throws Exception{
        PetService p=new PetService();p.onCreate();p.onStartCommand(new android.content.Intent(p,PetService.class),0,0);
        try{
            CareModel c=(CareModel)field(p,"care");c.coins=200000;CasinoModel m=(CasinoModel)field(p,"casino");
            for(int scale:new int[]{80,110,145}){
                // Fresh isolated button state ensures the player acts first at every tested scale.
                m.restore(new CasinoModel(new java.util.Random(1)).save());
                p.getSharedPreferences(MainActivity.PREFS,0).edit().putInt("desktop_ui_scale",scale).commit();
                DistrictSceneTest.enter(p,"showCasino","poker");View shell=WindowManager.lastView;
                if(scale==110){shell.setSize(800,550);shell.doLayout();}
                PokerSceneView v=PokerSceneUiTest.find(shell);check(v!=null&&v.assetsReady(),"poker actual scene");
                if(scale==110){float[] pt=v.actionPoint(PokerSceneView.DEAL);java.awt.Rectangle vr=v.getVisibleRect();check(vr.contains(Math.round(pt[0]),Math.round(pt[1])),"deal outside real viewport "+vr);WindowsSmoke.render(shell,"poker-town-800-idle");}
                PokerSceneUiTest.tap(v,PokerSceneView.DEAL);
                if(m.mode()==CasinoModel.POKER){
                    check(java.util.Arrays.equals(v.visibleOpponent(),new int[]{-1,-1}),"hidden opponent");
                    if(scale==110)WindowsSmoke.render(shell,"poker-town-800-active");
                    PokerSceneUiTest.tap(v,PokerSceneView.FOLD);
                }
                check(v.resultOpen()&&m.mode()==CasinoModel.NONE,"actual poker settlement modal");
                if(scale==110)WindowsSmoke.render(shell,"poker-town-800-result");
                PokerSceneUiTest.tap(v,PokerSceneView.CLOSE);check(!v.resultOpen(),"modal close");
                click(control(shell,"返回上一页"));check(all(shell,DistrictSceneView.class).size()==1,"back casino");
                click(control(shell,"返回上一页"));check(all(shell,DesktopTownMap.class).size()==1,"back map");
            }
        }finally{p.onDestroy();}
        System.out.println("PASS native town poker route/settlement/back at 80/110/145 scales.");
    }
    public static void main(String[] args)throws Exception{SwingUtilities.invokeAndWait(()->{try{run();}catch(Throwable t){t.printStackTrace();System.exit(1);}});System.exit(0);}
}