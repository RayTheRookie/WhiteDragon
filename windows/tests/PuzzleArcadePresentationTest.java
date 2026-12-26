package com.peachice.whitedragon;

import android.content.Context;
import android.view.*;
import android.graphics.PixelFormat;
import java.awt.*;
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;
import java.lang.reflect.Field;
import java.nio.file.*;
import javax.imageio.ImageIO;
import javax.swing.*;

public final class PuzzleArcadePresentationTest {
    static void check(boolean pass,String why){if(!pass)throw new AssertionError(why);}
    static Object field(Object o,String name)throws Exception {Field f=o.getClass().getDeclaredField(name);f.setAccessible(true);return f.get(o);}
    static void field(Object o,String name,long value)throws Exception {Field f=o.getClass().getDeclaredField(name);f.setAccessible(true);f.setLong(o,value);}
    static void click(View v,float x,float y){
        float s=Math.min(v.getWidth()/360f,v.getHeight()/640f);
        int X=Math.round((v.getWidth()-360*s)/2+x*s),Y=Math.round((v.getHeight()-640*s)/2+y*s);
        v.dispatchEvent(new MouseEvent(v,MouseEvent.MOUSE_PRESSED,System.currentTimeMillis(),MouseEvent.BUTTON1_DOWN_MASK,X,Y,1,false,MouseEvent.BUTTON1));
        v.dispatchEvent(new MouseEvent(v,MouseEvent.MOUSE_RELEASED,System.currentTimeMillis(),0,X,Y,1,false,MouseEvent.BUTTON1));
    }
    static void screenshot(View v,Path path)throws Exception{
        BufferedImage b=new BufferedImage(v.getWidth(),v.getHeight(),BufferedImage.TYPE_INT_ARGB_PRE);
        Graphics2D g=b.createGraphics();v.paint(g);g.dispose();
        check((b.getRGB(v.getWidth()-1,v.getHeight()-1)>>>24)==255,"outer background");
        ImageIO.write(b,"PNG",path.toFile());
    }
    static boolean valid(PuzzleArcadeEngine e,int x,int y,int u,int v){
        if(u>=7||v>=7)return false;
        int t=e.board[y][x];e.board[y][x]=e.board[v][u];e.board[v][u]=t;boolean ok=e.matches()>0;
        t=e.board[y][x];e.board[y][x]=e.board[v][u];e.board[v][u]=t;return ok;
    }
    static void run(Path out,int width,int height,int mode)throws Exception{
        Context c=new Context();WindowManager wm=new WindowManager();
        GameView.Listener listener=new GameView.Listener(){public void onResult(int k,int s,int a,long m,boolean f){}public void onClose(){}};
        PuzzleArcadeView v=new PuzzleArcadeView(c,mode,listener);v.setGameSurface(true);
        WindowManager.LayoutParams lp=new WindowManager.LayoutParams(width,height,WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,PixelFormat.TRANSLUCENT);
        Rectangle area=WindowManager.workArea();lp.x=area.x+area.width+10000;lp.y=area.y+area.height+10000;
        try{
            wm.addView(v,lp);
            check(SwingUtilities.getWindowAncestor(v) instanceof JWindow,"actual native surface");
            check(field(v,"tileArt")!=null&&field(v,"roomArt")!=null&&field(v,"peekArt")!=null,"art loaded");
            click(v,180,368);check((Boolean)field(v,"started"),"start entry");
            PuzzleArcadeEngine e=(PuzzleArcadeEngine)field(v,"engine");
            screenshot(v,out.resolve("puzzle-"+mode+"-"+width+"-board.png"));
            if(mode==10){
                boolean found=false;outer:for(int y=0;y<7;y++)for(int x=0;x<7;x++)for(int[] d:new int[][]{{1,0},{0,1}}){
                    int u=x+d[0],w=y+d[1];if(!valid(e,x,y,u,w))continue;
                    click(v,43+x*45,162+y*45);click(v,43+u*45,162+w*45);found=true;break outer;
                }
                check(found&&e.score>=3&&e.clearFrames.size()==e.combos,"legal match enters through pointer");
                long now=android.os.SystemClock.uptimeMillis();
                field(v,"fxAt",now-160);screenshot(v,out.resolve("puzzle-"+mode+"-"+width+"-clear.png"));
                field(v,"fxAt",now-270);screenshot(v,out.resolve("puzzle-"+mode+"-"+width+"-fall.png"));
            }else{
                for(int i=0;i<3;i++){PuzzleArcadeEngine.Tile t=e.solution.get(i);
                    check(e.open(t),"seeded legal exposure");click(v,t.x+21,t.y+21);check(t.removed,"real click removed tile");
                    if(i<2)field(v,"fxAt",0);
                }
                check(e.score==3&&e.lastCount==3&&e.tray.isEmpty(),"tray triple");
                field(v,"fxAt",android.os.SystemClock.uptimeMillis()-240);
                screenshot(v,out.resolve("puzzle-"+mode+"-"+width+"-clear.png"));
            }
            field(v,"fxAt",0);screenshot(v,out.resolve("puzzle-"+mode+"-"+width+"-after.png"));
            System.out.println("PASS native puzzle mode "+mode+" at "+width+"x"+height+" score "+e.score);
        }finally{wm.removeViewImmediate(v);}
    }
    public static void main(String[] args)throws Exception{
        Path out=Paths.get(args.length>0?args[0]:"previews/puzzle-presentation-test");Files.createDirectories(out);
        try{SwingUtilities.invokeAndWait(()->{try{for(int mode=10;mode<=11;mode++){run(out,461,820,mode);run(out,800,550,mode);}}catch(Exception e){throw new RuntimeException(e);}});System.exit(0);}
        catch(Throwable e){e.printStackTrace();System.exit(1);}
    }
}

