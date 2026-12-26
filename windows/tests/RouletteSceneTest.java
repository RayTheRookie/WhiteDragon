package com.peachice.whitedragon;
import android.content.Context;
import android.view.View;
import java.awt.*;
import java.awt.event.*;
import java.awt.image.BufferedImage;
import javax.swing.SwingUtilities;
import javax.imageio.ImageIO;
import java.nio.file.*;
import java.util.Random;
import java.util.concurrent.atomic.AtomicInteger;

public final class RouletteSceneTest{
    static RouletteSceneView find(Component x){
        if(x instanceof RouletteSceneView)return (RouletteSceneView)x;
        if(x instanceof Container)for(Component child:((Container)x).getComponents()){RouletteSceneView v=find(child);if(v!=null)return v;}
        return null;
    }
    static void tap(RouletteSceneView scene,float[] point){
        int x=Math.round(point[0]),y=Math.round(point[1]);
        MouseEvent d=new MouseEvent(scene,MouseEvent.MOUSE_PRESSED,100,0,x,y,x+10,y+10,1,false,MouseEvent.BUTTON1);
        MouseEvent u=new MouseEvent(scene,MouseEvent.MOUSE_RELEASED,120,0,x,y,x+10,y+10,1,false,MouseEvent.BUTTON1);
        for(MouseListener l:scene.getMouseListeners())l.mousePressed(d);
        for(MouseListener l:scene.getMouseListeners())l.mouseReleased(u);
    }
    static void render(CasinoPanel panel,int width,String name)throws Exception{
        panel.setSize(width,panel.measureFor(width).height);panel.doLayout();
        BufferedImage bi=new BufferedImage(width,panel.getHeight(),BufferedImage.TYPE_INT_ARGB);
        Graphics2D g=bi.createGraphics();panel.paint(g);g.dispose();
        Path folder=Paths.get("previews");Files.createDirectories(folder);ImageIO.write(bi,"PNG",folder.resolve(name+".png").toFile());
    }
    public static void main(String[] args)throws Exception{
        final Throwable[] error={null};
        SwingUtilities.invokeAndWait(()->{try{
            for(int width:new int[]{320,760,890}){
                CareModel care=new CareModel();care.coins=200000;CasinoModel model=new CasinoModel(new Random(42));AtomicInteger saved=new AtomicInteger();
                CasinoPanel panel=new CasinoPanel(new Context(),care,model,saved::incrementAndGet);panel.openSceneMode(CasinoPanel.ROULETTE);
                render(panel,width,"roulette-"+width+"-unselected");RouletteSceneView scene=find(panel);
                if(scene==null||!scene.assetsReady())throw new AssertionError("scene assets");
                tap(scene,scene.startPoint());if(saved.get()!=0)throw new AssertionError("no premature spin");
                tap(scene,scene.modePoint(1));tap(scene,scene.pocketPoint(2));if(scene.selection.candidates.size()<2||scene.selection.ready())throw new AssertionError("ambiguous split");
                tap(scene,scene.candidatePoint(1));if(!scene.selection.ready()||!scene.selection.bet().wins(2))throw new AssertionError("candidate selection");
                render(panel,width,"roulette-"+width+"-selected");
                tap(scene,scene.startPoint());if(saved.get()!=1||!scene.spinning())throw new AssertionError("spin not committed");
                tap(scene,scene.startPoint());if(saved.get()!=1)throw new AssertionError("duplicate spin");
                scene.advanceAnimation(System.nanoTime()+4000000000L);
                if(scene.spinning()||scene.chosenPocket()!=Integer.parseInt(model.result().split(" ")[1]))throw new AssertionError("wrong landing: "+model.result()+" pointer "+scene.chosenPocket());
                render(panel,width,"roulette-"+width+"-result");
                if(!scene.resultOpen())throw new AssertionError("missing settled dialog");
                int oldCoins=care.coins;int previousType=scene.selection.type;
                tap(scene,scene.startPoint());tap(scene,scene.pocketPoint(36));
                if(!scene.resultOpen()||saved.get()!=1||care.coins!=oldCoins||scene.selection.type!=previousType)throw new AssertionError("dialog input leaked");
                tap(scene,scene.resultClosePoint());if(scene.resultOpen()||scene.selection.ready())throw new AssertionError("dialog close must require a new selection");
                tap(scene,scene.modePoint(0));tap(scene,scene.pocketPoint(17));if(!scene.selection.ready()||!scene.selection.bet().wins(17))throw new AssertionError("cannot select after close");
            }
            for(int width:new int[]{320,890})for(int mode:new int[]{0,7})for(boolean win:new boolean[]{true,false}){
                CareModel care=new CareModel();care.coins=200000;
                int target=win?2:1;
                CasinoModel model=new CasinoModel(new Random(){@Override public int nextInt(int bound){return target;}});
                CasinoPanel panel=new CasinoPanel(new Context(),care,model,()->{});panel.openSceneMode(CasinoPanel.ROULETTE);
                render(panel,width,"roulette-"+width+"-layout-final");
                RouletteSceneView scene=find(panel);
                tap(scene,scene.modePoint(mode));tap(scene,scene.pocketPoint(2));
                if(!scene.selection.ready())throw new AssertionError("selection for celebration");
                tap(scene,scene.startPoint());
                java.lang.reflect.Field began=RouletteSceneView.class.getDeclaredField("spinAt"),level=RouletteSceneView.class.getDeclaredField("celebrationLevel");
                began.setAccessible(true);level.setAccessible(true);
                if(level.getInt(scene)!=0||!scene.spinning())throw new AssertionError("premature celebration");
                began.setLong(scene,System.nanoTime()-3600000000L);
                scene.advanceAnimation(System.nanoTime());
                int expected=win?(mode==0?2:1):0;
                if(level.getInt(scene)!=expected||scene.chosenPocket()!=target)throw new AssertionError("settled celebration mismatch "+expected);
                render(panel,width,"roulette-"+width+"-settled-"+mode+"-"+win);
                scene.advanceAnimation(System.nanoTime()+3000000000L);
                if(level.getInt(scene)!=0||!scene.resultOpen())throw new AssertionError("celebration not expired or persistent modal lost");
                tap(scene,scene.resultClosePoint());if(scene.resultOpen())throw new AssertionError("cannot close settlement");
            }
            System.out.println("PASS RouletteScene: all assets and real mouse selection, ambiguous split, one settlement and exact animation result at narrow and wide sizes.");
        }catch(Throwable e){error[0]=e;e.printStackTrace();}});
        System.exit(error[0]==null?0:1);
    }
}
