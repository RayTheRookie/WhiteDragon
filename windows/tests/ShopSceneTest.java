package com.peachice.whitedragon;
import android.view.View;
import android.view.WindowManager;
import android.widget.TextView;
import java.awt.event.*;
import java.awt.image.BufferedImage;
import javax.swing.*;
import java.nio.file.Path;
import javax.imageio.ImageIO;
import static com.peachice.whitedragon.DesktopNavigationTest.*;

/** Real desktop hit delivery, all eight regions, correct nesting and back behavior. */
public final class ShopSceneTest {
    static void tap(ShopSceneView v,int id){
        float[] pt=v.point(id);int x=Math.round(pt[0]),y=Math.round(pt[1]);
        check(v.hit(x,y)==id,"wrong region "+id);check(v.getWidth()>100&&v.getHeight()>100,"scene size");
        for(MouseListener l:v.getMouseListeners()){
            l.mousePressed(new MouseEvent(v,MouseEvent.MOUSE_PRESSED,100,0,x,y,x,y,1,false,MouseEvent.BUTTON1));
            l.mouseReleased(new MouseEvent(v,MouseEvent.MOUSE_RELEASED,180,0,x,y,x,y,1,false,MouseEvent.BUTTON1));
        }
    }
    static void run() throws Exception{
        PetService p=new PetService();p.onCreate();p.onStartCommand(new android.content.Intent(p,PetService.class),0,0);
        try{
            for(int scale:new int[]{80,110,145}){
                p.getSharedPreferences(MainActivity.PREFS,0).edit().putInt("desktop_ui_scale",scale).commit();
                call(p,"showShop");View root=WindowManager.lastView;
                ShopSceneView scene=all(root,ShopSceneView.class).get(0);
                if(scale==110)WindowsSmoke.render(root,"supermarket-scene");
                tap(scene,ShopSceneGeometry.CLERK);check(all(root,ShopSceneView.class).contains(scene),"clerking opened another page");
                for(int i=0;i<7;i++){
                    scene=all(root,ShopSceneView.class).get(0);tap(scene,i);
                    check(all(root,ShopSceneView.class).isEmpty(),"shelf failed to open "+i);
                    if(i<4){
                        var items=i<2?TownCatalog.food(i==1):TownCatalog.goods(i==2);
                        for(int id:items){String n=i<2?CareModel.NAME[id]:CareModel.STORE_NAME[id];check(all(root,TextView.class).stream().anyMatch(t->n.equals(t.getText().toString())),"missing product "+n);}
                        if(i==0&&scale==110)WindowsSmoke.render(root,"supermarket-food");
                    }
                    click(control(root,"返回上一页"));check(all(root,ShopSceneView.class).size()==1,"back did not return to shop");
                }
                click(control(root,"返回上一页"));check(all(root,DesktopTownMap.class).size()==1,"shop back did not return to town");
            }
        }finally{p.onDestroy();}
        System.out.println("PASS: all seven supermarket destinations plus cashier expression greeting, actual mouse input at 80/110/145%, correct shelf products, hierarchical back.");
    }
    public static void main(String[] args)throws Exception{SwingUtilities.invokeAndWait(()->{try{run();}catch(Throwable e){e.printStackTrace();System.exit(1);}});System.exit(0);}
}
