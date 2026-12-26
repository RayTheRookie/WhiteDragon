package com.peachice.whitedragon;
import android.view.View;import android.view.WindowManager;import android.widget.TextView;
import java.awt.event.*;import javax.swing.*;
import static com.peachice.whitedragon.DesktopNavigationTest.*;

public final class DistrictSceneTest{
    static DistrictSceneView scene(View root){return all(root,DistrictSceneView.class).get(0);}
    static void tap(DistrictSceneView v,int i){float[] pt=v.point(i);int x=Math.round(pt[0]),y=Math.round(pt[1]);check(v.hit(x,y)==i,"hit "+i);
        for(MouseListener m:v.getMouseListeners()){m.mousePressed(new MouseEvent(v,MouseEvent.MOUSE_PRESSED,100,0,x,y,x,y,1,false,MouseEvent.BUTTON1));m.mouseReleased(new MouseEvent(v,MouseEvent.MOUSE_RELEASED,180,0,x,y,x,y,1,false,MouseEvent.BUTTON1));}}
    static void enter(PetService p,String page,String id)throws Exception{
        call(p,page);DistrictSceneView v=scene(WindowManager.lastView);
        for(int i=0;i<v.data.targets.length;i++)if(v.data.targets[i].id.equals(id)){tap(v,i);return;}throw new AssertionError("missing target "+page+" "+id);
    }
    static void run()throws Exception{
        PetService p=new PetService();p.onCreate();p.onStartCommand(new android.content.Intent(p,PetService.class),0,0);
        String[] pages={"showHome","showBank","showPlayground","showCasino","showTemple","showLottery"};int[] count={5,3,4,5,6,3};
        try{
            for(int scale:new int[]{80,110,145}){
                p.getSharedPreferences(MainActivity.PREFS,0).edit().putInt("desktop_ui_scale",scale).commit();
                for(int j=0;j<pages.length;j++){
                    call(p,pages[j]);View root=WindowManager.lastView;DistrictSceneView v=scene(root);check(v.data.targets.length==count[j],"target count "+pages[j]);
                    if(scale==110)WindowsSmoke.render(root,"scene-"+pages[j]);
                    tap(v,v.data.targets.length);check(scene(root)==v,"clerk must not navigate");
                    for(int i=0;i<count[j];i++){
                        v=scene(root);String id=v.data.targets[i].id;tap(v,i);
                        check(all(root,DistrictSceneView.class).isEmpty(),"destination didn't open "+id);
                        if(j==2)check(all(root,DistrictArtCard.class).size()==TownCatalog.games(java.util.Arrays.asList("free","go","plus","pro").indexOf(id)).size(),"wrong game list");
                        if(j==3)check(all(root,CasinoPanel.class).size()==1,"casino action missing");
                        if(j==4)check(all(root,TempleView.class).size()==1,"temple action missing");
                        if(j==5)check(id.equals("tickets")?all(root,LotteryTicketPouch.class).size()==1:all(root,LotteryView.class).size()==1,"lottery action missing");
                        click(control(root,"返回上一页"));check(all(root,DistrictSceneView.class).size()==1,"back from "+pages[j]+"/"+id);
                    }
                    click(control(root,"返回上一页"));check(all(root,DesktopTownMap.class).size()==1,"map back "+pages[j]);
                }
            }
        }finally{p.onDestroy();}
        System.out.println("PASS six illustrated districts, 26 real clickable doors, six clerk interactions, all actual child/back routes at 80/110/145%.");
    }
    public static void main(String[]args)throws Exception{SwingUtilities.invokeAndWait(()->{try{run();}catch(Throwable e){e.printStackTrace();System.exit(1);}});System.exit(0);}
}
