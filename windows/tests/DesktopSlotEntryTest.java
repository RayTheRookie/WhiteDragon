package com.peachice.whitedragon;
import android.view.View;
import android.view.WindowManager;
import javax.swing.SwingUtilities;
import static com.peachice.whitedragon.DesktopNavigationTest.*;
/** Actual town entry and shell resizing, with isolated test prefs. */
public final class DesktopSlotEntryTest {
    public static void main(String[] args)throws Exception{SwingUtilities.invokeAndWait(()->{PetService p=null;try{
        p=new PetService();p.onCreate();p.onStartCommand(new android.content.Intent(p,PetService.class),0,0);
        CareModel care=(CareModel)field(p,"care");care.coins=100000;
        for(int[] dimensions:new int[][]{{800,550},{380,740}}){
            DistrictSceneTest.enter(p,"showCasino","slots");
            View shell=WindowManager.lastView;shell.setSize(dimensions[0],dimensions[1]);shell.doLayout();
            SlotSceneView v=all(shell,SlotSceneView.class).get(0);SceneFullBleedTest.width(v);SlotSceneUiTest.draw(v);
            check(v.assetsReady(),"slot art incomplete");
            android.graphics.RectF r=v.controlBounds(SlotSceneView.LEVER);
            check(v.getVisibleRect().contains((int)r.centerX(),(int)r.centerY()),"lever clipped in real shell");
            WindowsSmoke.render(shell,"slots-town-"+dimensions[0]);
            SlotSceneUiTest.tap(v,SlotSceneView.LEVER);check(v.spinning(),"actual slot start");
            v.started=android.os.SystemClock.uptimeMillis()-SlotSceneView.RESULT_AT-1;SlotSceneUiTest.draw(v);check(v.result,"real settlement");
            WindowsSmoke.render(shell,"slots-town-result-"+dimensions[0]);
            SlotSceneUiTest.tap(v,SlotSceneView.CLOSE);call(p,"showCasino");check(all(WindowManager.lastView,DistrictSceneView.class).size()==1,"back district");
        }
        System.out.println("PASS: full-bleed actual town slots entry 800 and 380, lever visible, modal/back.");
    }catch(Throwable t){t.printStackTrace();System.exit(1);}finally{if(p!=null)p.onDestroy();}});System.exit(0);}
}