package com.peachice.whitedragon;
import android.content.Context;
import android.view.View;
import android.view.WindowManager;
import android.graphics.PixelFormat;
import java.awt.*;
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;
import java.lang.reflect.Field;
import java.nio.file.Path;
import javax.imageio.ImageIO;
import javax.swing.SwingUtilities;

public final class DesktopSkiGomokuArtTest {
    static void check(boolean ok,String msg){if(!ok)throw new AssertionError(msg);}
    static Object field(Object obj,String name)throws Exception{
        Field f=obj.getClass().getDeclaredField(name);f.setAccessible(true);return f.get(obj);
    }
    static void tap(View v,int x,int y){float s=Math.min(v.getWidth()/360f,v.getHeight()/640f);int sx=Math.round((v.getWidth()-360*s)/2+x*s),sy=Math.round((v.getHeight()-640*s)/2+y*s);
        v.dispatchEvent(new MouseEvent(v,MouseEvent.MOUSE_PRESSED,System.currentTimeMillis(),0,sx,sy,1,false,MouseEvent.BUTTON1));
        v.dispatchEvent(new MouseEvent(v,MouseEvent.MOUSE_RELEASED,System.currentTimeMillis(),0,sx,sy,1,false,MouseEvent.BUTTON1));}
    static void save(View v,String path)throws Exception{
        BufferedImage image=new BufferedImage(v.getWidth(),v.getHeight(),BufferedImage.TYPE_INT_ARGB_PRE);
        Graphics2D g=image.createGraphics();try{v.paint(g);}finally{g.dispose();}
        check((image.getRGB(v.getWidth()-1,v.getHeight()-1)>>>24)==255,"canvas not filled");
        ImageIO.write(image,"png",Path.of(path).toFile());
    }
    static void run(String path)throws Exception{
        Context c=new Context();WindowManager wm=new WindowManager();
        GameView.Listener listener=new GameView.Listener(){public void onClose(){}public void onResult(int m,int s,int a,long t,boolean f){}};
        for(int[] size:new int[][]{{380,740},{800,550}})for(int mode:new int[]{4,5}){
            View v=mode==4?new GomokuView(c,mode,listener):new SkiView(c,mode,listener);
            v.setGameSurface(true);WindowManager.LayoutParams lp=new WindowManager.LayoutParams(size[0],size[1],WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,PixelFormat.TRANSLUCENT);
            Rectangle area=WindowManager.workArea();lp.x=area.x+area.width+10000;lp.y=area.y+area.height+10000;
            try{
              wm.addView(v,lp);check(v.getWidth()==size[0]&&v.getHeight()==size[1],"cold native geometry");
              if(mode==4){
                check(field(v,"blackArt")!=null&&field(v,"whiteArt")!=null&&field(v,"boardArt")!=null&&field(v,"headMip46")!=null&&field(v,"headMip56")!=null,"missing art or HUD mip");
                save(v,path+"/gomoku-cold-"+size[0]+".png");
                tap(v,180,324);GomokuEngine e=(GomokuEngine)field(v,"game");check(e.humanMoves==1&&e.at(7,7)==GomokuEngine.BLACK,"human move");
                e.aiMove();check(e.moves==2&&e.turn==GomokuEngine.BLACK,"legal reply");
                save(v,path+"/gomoku-play-"+size[0]+".png");
              }else{
                check(field(v,"course")!=null,"missing course");
                for(Object a:(Object[])field(v,"markers"))check(a!=null,"missing marker");
                save(v,path+"/ski-cold-"+size[0]+".png");
                tap(v,180,372);check((boolean)field(v,"started"),"start ski");
                SkiEngine e=(SkiEngine)field(v,"game");tap(v,116,350);check(e.actions>0&&e.targetX<180,"steer");
                SkiEngine.Marker reward=e.markers.stream().filter(m->m.kind==SkiEngine.STAR||m.kind==SkiEngine.GATE).findFirst().get();
                e.steer(reward.x);for(int n=0;n<900&&!reward.used;n++)e.advance(1d/120);
                check(reward.used&&e.score>0,"actual collect marker");
                save(v,path+"/ski-play-"+size[0]+".png");
              }
            }finally{wm.removeViewImmediate(v);}
        }
        System.out.println("PASS real cold native entries, both layouts, illustrated assets, legal move and AI reply, ski steer and collect, rendered screenshots");}
    public static void main(String[] args)throws Exception{try{SwingUtilities.invokeAndWait(()->{try{run(args.length>0?args[0]:"previews/ski-gomoku-art-test");}catch(Exception e){throw new RuntimeException(e);}});System.exit(0);}catch(Throwable t){t.printStackTrace();System.exit(1);}}
}
