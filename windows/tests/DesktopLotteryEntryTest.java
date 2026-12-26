package com.peachice.whitedragon;
import android.view.View;
import android.view.WindowManager;
import javax.swing.SwingUtilities;
import static com.peachice.whitedragon.DesktopNavigationTest.*;
final class DesktopLotteryEntryTest {
    static void utility(PetService p,String tooltip)throws Exception{View shell=WindowManager.lastView;View icon=all(shell,View.class).stream().filter(x->tooltip.equals(x.getToolTipText())).findFirst().orElseThrow(()->new AssertionError("missing "+tooltip));int x=icon.getWidth()/2,y=icon.getHeight()/2;icon.dispatchEvent(new java.awt.event.MouseEvent(icon,java.awt.event.MouseEvent.MOUSE_PRESSED,1,0,x,y,1,false,java.awt.event.MouseEvent.BUTTON1));icon.dispatchEvent(new java.awt.event.MouseEvent(icon,java.awt.event.MouseEvent.MOUSE_RELEASED,2,0,x,y,1,false,java.awt.event.MouseEvent.BUTTON1));}
    public static void main(String[] args)throws Exception{SwingUtilities.invokeAndWait(()->{PetService p=null;try{
        p=new PetService();p.onCreate();p.onStartCommand(new android.content.Intent(p,PetService.class),0,0);
        CareModel care=(CareModel)field(p,"care");care.coins=100000;
        for(int[] dimensions:new int[][]{{800,550},{380,740}})for(String mode:new String[]{"ssq","scratch"}){
            DistrictSceneTest.enter(p,"showLottery",mode);
            View shell=WindowManager.lastView;shell.setSize(dimensions[0],dimensions[1]);shell.doLayout();
            LotteryView v=all(shell,LotteryView.class).get(0);SceneFullBleedTest.width(v);LotterySceneUiTest.draw(v);
            check(v.assetsReady(),"lottery art incomplete");
            android.graphics.RectF b=v.controlBounds(LotteryView.BUY);
            check(v.getVisibleRect().contains((int)b.centerX(),(int)b.centerY()),"buy clipped in town");
            android.graphics.RectF wallet=v.walletBounds();check(v.getVisibleRect().contains((int)wallet.centerX(),(int)wallet.bottom-2),"wallet clipped in town");WindowsSmoke.render(shell,"lottery-town-"+mode+"-"+dimensions[0]);
            if(mode.equals("ssq")){for(int n:new int[]{1,2,3})LotterySceneUiTest.tap(v,n);utility(p,"打开背包");utility(p,"打开背包");check(all(WindowManager.lastView,LotteryView.class).get(0)==v&&v.selection().count()==3,"bag returns exact partly entered ticket");LotterySceneUiTest.draw(v);for(int n:new int[]{4,5,6,8})LotterySceneUiTest.tap(v,n);LotterySceneUiTest.tap(v,LotteryView.BUY);}
            else {LotterySceneUiTest.tap(v,LotteryView.BUY);android.graphics.RectF r=v.scratchBounds();int y=(int)r.centerY();LotterySceneUiTest.event(v,java.awt.event.MouseEvent.MOUSE_PRESSED,(int)r.left+1,y);LotterySceneUiTest.event(v,java.awt.event.MouseEvent.MOUSE_DRAGGED,(int)r.right-1,y);LotterySceneUiTest.event(v,java.awt.event.MouseEvent.MOUSE_RELEASED,(int)r.right-1,y);int coverage=v.scratchCoverage();check(coverage>0&&!v.revealed(),"partial scratch");utility(p,"打开设置");utility(p,"打开设置");check(all(WindowManager.lastView,LotteryView.class).get(0)==v&&v.scratchCoverage()==coverage,"settings returns exact partially scratched card");LotterySceneUiTest.draw(v);LotterySceneUiTest.scratch(v);check(v.revealed(),"actual scratch");}
            call(p,"showLottery");check(all(WindowManager.lastView,DistrictSceneView.class).size()==1,"back lottery district");
        }
        System.out.println("PASS actual town lottery dual modes, portrait/wide, visible keys and continuous scratch.");
    }catch(Throwable t){t.printStackTrace();System.exit(1);}finally{if(p!=null)p.onDestroy();}});System.exit(0);}
}
