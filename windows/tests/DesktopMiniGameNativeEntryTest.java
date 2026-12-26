package com.peachice.whitedragon;

import android.content.Context;
import android.view.View;
import android.view.WindowManager;
import android.graphics.PixelFormat;
import java.awt.*;
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;
import java.lang.reflect.*;
import javax.swing.*;

/** Run on Windows with a disposable LOCALAPPDATA; real off-screen non-focusable JWindows only. */
public final class DesktopMiniGameNativeEntryTest {
    static void check(boolean ok,String why){if(!ok)throw new AssertionError(why);}
    static Object field(Object o,Class<?> type,String name)throws Exception{
        Field f=type.getDeclaredField(name);f.setAccessible(true);return f.get(o);
    }
    static View game(Context c,int mode,GameView.Listener listener){
        return mode==4?new GomokuView(c,mode,listener):mode==5?new SkiView(c,mode,listener):
            mode<=3?new GameView(c,mode,listener):mode<=7?new ActionArcadeView(c,mode,listener):
            mode<=9?new PhysicsArcadeView(c,mode,listener):mode==CareModel.RESCUE_GAME?new RescueDragonView(c,mode,listener):new PuzzleArcadeView(c,mode,listener);
    }
    static void pointer(View v,int id,int lx,int ly,int button,int modifiers){
        int x=Math.round(lx*v.getWidth()/360f),y=Math.round(ly*v.getHeight()/640f);
        v.dispatchEvent(new MouseEvent(v,id,System.currentTimeMillis(),modifiers,x,y,1,false,button));
    }
    static void run()throws Exception{
        check(!GraphicsEnvironment.isHeadless(),"Require real window peer");
        Context c=new Context();WindowManager wm=new WindowManager();
        GameView.Listener lis=new GameView.Listener(){public void onResult(int k,int s,int a,long m,boolean f){}public void onClose(){}};
        for(int mode=0;mode<CareModel.GAME_COUNT;mode++){
            View v=game(c,mode,lis);v.setGameSurface(true);
            WindowManager.LayoutParams lp=new WindowManager.LayoutParams(461,820,WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,PixelFormat.TRANSLUCENT);
            Rectangle area=WindowManager.workArea();lp.x=area.x+area.width+10000;lp.y=area.y+area.height+10000;
            try{
                wm.addView(v,lp);
                Window peer=SwingUtilities.getWindowAncestor(v);
                check(peer instanceof JWindow&&peer.isShowing()&&!peer.getFocusableWindowState(),"offscreen native window mode "+mode);
                check(v.getWidth()==461&&v.getHeight()==820,"native geometry "+mode);
                // Do not flush event queue or manually invoke onSizeChanged: this is the exact first-visible interval.
                check((int)field(v,View.class,"oldW")==461&&(int)field(v,View.class,"oldH")==820,"first size hook not synchronous mode "+mode);
                BufferedImage img=new BufferedImage(461,820,BufferedImage.TYPE_INT_ARGB_PRE);
                Graphics2D g=img.createGraphics();try{v.paint(g);}finally{g.dispose();}
                check((img.getRGB(460,819)>>>24)==255,"unfilled canvas mode "+mode);
                if(mode==3)check((float)field(v,GameView.class,"sx")>1.27f,"Flappy scale still 1");
                if(mode==2){
                    pointer(v,MouseEvent.MOUSE_PRESSED,180,386,MouseEvent.BUTTON1,0);
                    pointer(v,MouseEvent.MOUSE_RELEASED,180,386,MouseEvent.BUTTON1,0);
                    check((boolean)field(v,GameView.class,"started"),"start hockey");
                    // Compare a no-button AWT move to the legacy drag's state mutation (same logical target).
                    GameEngine engine=(GameEngine)field(v,GameView.class,"game");
                    var before=snapshot(engine);
                    pointer(v,MouseEvent.MOUSE_MOVED,65,470,MouseEvent.NOBUTTON,0);
                    var hovered=snapshot(engine);
                    check(!before.equals(hovered)&&Math.abs(engine.playerTargetX-65)<1&&Math.abs(engine.playerTargetY-470)<1,"no-button move didn't control paddle");
                    pointer(v,MouseEvent.MOUSE_DRAGGED,295,500,MouseEvent.NOBUTTON,MouseEvent.BUTTON1_DOWN_MASK);
                    var dragged=snapshot(engine);
                    check(!hovered.equals(dragged)&&Math.abs(engine.playerTargetX-295)<1&&Math.abs(engine.playerTargetY-500)<1,"legacy drag no longer controls paddle");
                    GameEngine hockey=engine;hockey.advance(4d/120);check(Math.hypot(hockey.playerX-hockey.playerTargetX,hockey.playerY-hockey.playerTargetY)<1,"desktop paddle still trails the pointer");
                }
                System.out.println("PASS native first-show geometry, synchronous hook, full canvas mode "+mode);
            }finally{wm.removeViewImmediate(v);}
        }
    }
    static java.util.Map<String,Object> snapshot(Object o)throws Exception{
        var map=new java.util.TreeMap<String,Object>();
        for(Field f:o.getClass().getDeclaredFields())if(!Modifier.isStatic(f.getModifiers())&&f.getType().isPrimitive()){f.setAccessible(true);map.put(f.getName(),f.get(o));}
        return map;
    }
    public static void main(String[] args)throws Exception{
        try{SwingUtilities.invokeAndWait(()->{try{run();}catch(Exception e){throw new RuntimeException(e);}});System.exit(0);}
        catch(Throwable e){e.printStackTrace();System.exit(1);}
    }
}
