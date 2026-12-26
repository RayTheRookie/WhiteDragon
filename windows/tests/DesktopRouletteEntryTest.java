package com.peachice.whitedragon;
import android.view.View;
import android.view.WindowManager;
import javax.swing.SwingUtilities;
import java.nio.file.Path;
import java.util.Arrays;
import static com.peachice.whitedragon.DesktopNavigationTest.*;

/** Real town → star casino → wheel: uses the production page tree and mouse callbacks. */
public final class DesktopRouletteEntryTest {
    static void run() throws Exception {
        PetService p=new PetService();p.onCreate();p.onStartCommand(new android.content.Intent(p,PetService.class),0,0);
        try{
            CareModel c=(CareModel)field(p,"care");c.coins=200000;
            for(int scale:new int[]{80,110,145}){
                p.getSharedPreferences(MainActivity.PREFS,0).edit().putInt("desktop_ui_scale",scale).commit();
                DistrictSceneTest.enter(p,"showCasino","roulette");
                View shell=WindowManager.lastView;RouletteSceneView scene=RouletteSceneTest.find(shell);
                check(scene!=null&&scene.assetsReady(),"wheel artwork missing");
                check(scene.getWidth()>200&&scene.getHeight()>200,"scene layout collapsed");
                RouletteSceneTest.tap(scene,scene.modePoint(0));
                RouletteSceneTest.tap(scene,scene.pocketPoint(17));
                check(scene.selection.ready()&&scene.selection.bet().wins(17),"actual town selection");
                if(scale==110)WindowsSmoke.render(shell,"roulette-town-selected");
                RouletteSceneTest.tap(scene,scene.startPoint());
                check(scene.spinning(),"actual town wheel animation did not start");
                scene.advanceAnimation(System.nanoTime()+4000000000L);
                check(!scene.spinning(),"round did not finish");
                if(scale==110)WindowsSmoke.render(shell,"roulette-town-result");
                check(scene.resultOpen(),"settlement dialog missing");RouletteSceneTest.tap(scene,scene.resultClosePoint());check(!scene.resultOpen(),"settlement close failed");
                click(control(shell,"返回上一页"));
                check(all(shell,DistrictSceneView.class).size()==1,"back to actual casino scene");
                click(control(shell,"返回上一页"));
                check(all(shell,DesktopTownMap.class).size()==1,"back to town map");
            }
        }finally{p.onDestroy();}
        System.out.println("PASS actual town-to-casino roulette selection, spin and hierarchical back at 80/110/145% (isolated save).");
    }
    public static void main(String[] args)throws Exception{SwingUtilities.invokeAndWait(()->{try{run();}catch(Throwable t){t.printStackTrace();System.exit(1);}});System.exit(0);}
}
