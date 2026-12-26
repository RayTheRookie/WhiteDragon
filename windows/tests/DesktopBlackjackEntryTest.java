package com.peachice.whitedragon;
import android.view.View;
import android.view.WindowManager;
import javax.swing.SwingUtilities;
import static com.peachice.whitedragon.DesktopNavigationTest.*;

public final class DesktopBlackjackEntryTest {
    static void run() throws Exception {
        PetService p=new PetService();p.onCreate();p.onStartCommand(new android.content.Intent(p,PetService.class),0,0);
        try{
            CareModel c=(CareModel)field(p,"care");c.coins=200000;
            CasinoModel m=(CasinoModel)field(p,"casino");
            for(int scale:new int[]{80,110,145}){
                p.getSharedPreferences(MainActivity.PREFS,0).edit().putInt("desktop_ui_scale",scale).commit();
                DistrictSceneTest.enter(p,"showCasino","blackjack");
                View shell=WindowManager.lastView;if(scale==110){shell.setSize(800,550);shell.doLayout();}BlackjackSceneView scene=BlackjackSceneTest.find(shell);
                check(scene!=null&&scene.assetsReady(),"blackjack art missing");
                if(scale==110){float[] dp=scene.actionPoint(BlackjackSceneView.DEAL);java.awt.Point rootPoint=SwingUtilities.convertPoint(scene,Math.round(dp[0]),Math.round(dp[1]),shell);check(rootPoint.y+20<shell.getHeight(),"deal clipped at 800x550: "+rootPoint);java.awt.Rectangle vr=scene.getVisibleRect();check(vr.contains(Math.round(dp[0]),Math.round(dp[1])+15),"deal outside scroll viewport: "+vr);WindowsSmoke.render(shell,"blackjack491-town-800-idle");}
                BlackjackSceneTest.tap(scene,BlackjackSceneView.DEAL);
                if(m.mode()==CasinoModel.BLACKJACK){check(scene.visibleDealerCount()==1,"hole card exposed");if(scale==110)WindowsSmoke.render(shell,"blackjack-town-active");BlackjackSceneTest.tap(scene,BlackjackSceneView.STAND);}
                check(scene.resultOpen()&&m.mode()==CasinoModel.NONE,"actual settlement modal missing");
                if(scale==110)WindowsSmoke.render(shell,"blackjack-town-result");
                BlackjackSceneTest.tap(scene,BlackjackSceneView.CLOSE);check(!scene.resultOpen(),"close dialog");
                click(control(shell,"返回上一页"));check(all(shell,DistrictSceneView.class).size()==1,"back to casino");
                click(control(shell,"返回上一页"));check(all(shell,DesktopTownMap.class).size()==1,"back to town");
            }
        }finally{p.onDestroy();}
        System.out.println("PASS real town blackjack entry, settlement and hierarchical back at desktop scales 80/110/145%.");
    }
    public static void main(String[] args)throws Exception{SwingUtilities.invokeAndWait(()->{try{run();}catch(Throwable e){e.printStackTrace();System.exit(1);}});System.exit(0);}
}
