package com.peachice.whitedragon;

import android.content.Context;
import android.view.View;
import android.view.WindowManager;
import android.graphics.PixelFormat;
import java.awt.Graphics2D;
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;
import java.nio.file.*;
import javax.imageio.ImageIO;
import javax.swing.SwingUtilities;

/** Real pointer handlers + actual rendered candidate, with an isolated callback instead of a user save. */
public final class DesktopRescueDragonUiTest {
    static void check(boolean ok,String why){if(!ok)throw new AssertionError(why);}
    static final class Events implements GameView.Listener {
        int results,closes,mode,actions,collisions,score;
        boolean finished,allow=true;
        public void onResult(int m,int s,int a,long ms,boolean f){onResult(m,s,a,ms,f,0);}
        public void onResult(int m,int s,int a,long ms,boolean f,int c){results++;mode=m;score=s;actions=a;finished=f;collisions=c;}
        public void onClose(){closes++;}
        public boolean canRestart(){return allow;}
    }
    static void pointer(View v,int type,float x,float y){
        float s=Math.min(v.getWidth()/360f,v.getHeight()/640f);
        int px=Math.round((v.getWidth()-360*s)/2+x*s),py=Math.round((v.getHeight()-640*s)/2+y*s);
        int buttons=type==MouseEvent.MOUSE_DRAGGED?MouseEvent.BUTTON1_DOWN_MASK:0;
        int button=type==MouseEvent.MOUSE_DRAGGED?MouseEvent.NOBUTTON:MouseEvent.BUTTON1;
        v.dispatchEvent(new MouseEvent(v,type,System.currentTimeMillis(),buttons,px,py,1,false,button));
    }
    static void click(View v,float x,float y){pointer(v,MouseEvent.MOUSE_PRESSED,x,y);pointer(v,MouseEvent.MOUSE_RELEASED,x,y);}
    static void screen(View v,Path f)throws Exception{
        BufferedImage b=new BufferedImage(v.getWidth(),v.getHeight(),BufferedImage.TYPE_INT_ARGB_PRE);
        Graphics2D g=b.createGraphics();try{v.paint(g);}finally{g.dispose();}
        check((b.getRGB(0,0)>>>24)==255&&(b.getRGB(b.getWidth()-1,b.getHeight()-1)>>>24)==255,"opaque corners");
        ImageIO.write(b,"png",f.toFile());
    }
    static RescueDragonView open(Context c,WindowManager wm,Events ev,int w,int h){
        RescueDragonView v=new RescueDragonView(c,12,ev);v.setGameSurface(true);
        WindowManager.LayoutParams lp=new WindowManager.LayoutParams(w,h,WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,PixelFormat.TRANSLUCENT);
        wm.addView(v,lp);v.setSize(w,h);v.onSizeChanged(w,h,0,0);return v;
    }
    static void ward(RescueDragonView v){
        float cx=v.engine.hero.x,cy=v.engine.hero.y,r=35;
        pointer(v,MouseEvent.MOUSE_PRESSED,cx+r,cy);
        for(int i=1;i<=48;i++){double a=2*Math.PI*i/48;pointer(v,MouseEvent.MOUSE_DRAGGED,cx+r*(float)Math.cos(a),cy+r*(float)Math.sin(a));}
        pointer(v,MouseEvent.MOUSE_RELEASED,cx+r,cy);check(v.engine.segments.size()>=35,"touch draw");
    }
    static void simulate(RescueDragonView v){for(int i=0;i<400&&!v.engine.finished();i++)v.engine.advance(.1f);}
    static void run(Path dir)throws Exception{
        Files.createDirectories(dir);Context c=new Context();WindowManager wm=new WindowManager();
        for(int[] sz:new int[][]{{380,740},{900,550}}){
            Events ev=new Events();RescueDragonView v=open(c,wm,ev,sz[0],sz[1]);
            try{
                for(var b:v.backgrounds)check(b!=null,"missing scene art");
                for(var b:v.heroes)check(b!=null,"missing hero art");for(var b:v.smallHeroes)check(b!=null,"missing prefiltered hero art");
                for(var b:v.claudes)check(b!=null,"missing Claude art");for(var b:v.smallClaudes)check(b!=null,"missing prefiltered Claude art");
                check(v.platform!=null&&v.pen!=null&&v.burst!=null,"missing stage art");
                if(sz[0]>sz[1])check(v.wide!=null,"missing wide art");
                v.engine=new RescueDragonEngine(919,1);
                String n=Integer.toString(sz[0]);
                screen(v,dir.resolve("rescue-"+n+"-planning.png"));
                // A real drag through the dragon is rejected.
                pointer(v,MouseEvent.MOUSE_PRESSED,v.engine.hero.x,v.engine.hero.y);
                pointer(v,MouseEvent.MOUSE_DRAGGED,v.engine.hero.x+55,v.engine.hero.y);
                pointer(v,MouseEvent.MOUSE_RELEASED,v.engine.hero.x+55,v.engine.hero.y);
                check(v.engine.segments.isEmpty(),"cannot start a stroke in dragon");
                ward(v);click(v,80,600);check(v.engine.segments.isEmpty()&&v.engine.ink==v.engine.maxInk,"clear plan button");
                ward(v);screen(v,dir.resolve("rescue-"+n+"-ward.png"));
                click(v,270,600);check(v.engine.state==RescueDragonEngine.PLAY,"start button");
                for(int i=0;i<40&&v.engine.blockSerial==0;i++)v.engine.advance(.1f);
                check(v.engine.blockSerial>0,"visible enemy hit");
                screen(v,dir.resolve("rescue-"+n+"-blocked.png"));
                float elapsed=v.engine.elapsed;
                click(v,263,33);check(v.paused,"pause");
                screen(v,dir.resolve("rescue-"+n+"-paused.png"));
                check(v.engine.elapsed==elapsed,"paused time unchanged");
                click(v,240,410);check(!v.paused,"continue");
                v.suspend(true);float suspendedAt=v.engine.elapsed;screen(v,dir.resolve("rescue-"+n+"-suspended.png"));check(v.engine.elapsed==suspendedAt,"suspended time frozen");v.suspend(false);
                simulate(v);check(v.engine.state==RescueDragonEngine.WIN,"ward protects");
                screen(v,dir.resolve("rescue-"+n+"-win.png"));screen(v,dir.resolve("rescue-"+n+"-win2.png"));
                check(ev.results==1&&ev.finished&&ev.collisions==0&&ev.actions>=1&&ev.mode==12,"once win callback");
                ev.allow=false;click(v,240,410);check(v.engine.stage==1,"restart gated");
                ev.allow=true;click(v,240,410);check(v.engine.stage==2&&v.engine.state==RescueDragonEngine.READY,"next stage");
                click(v,315,33);v.close();check(ev.closes==1&&ev.results==1,"exit idempotent; unstarted next level not reported");
            }finally{wm.removeViewImmediate(v);}
            check(ev.closes==1&&ev.results==1,"detach no duplicate result");
        }
        for(boolean pit:new boolean[]{false,true}){
            Events ev=new Events();RescueDragonView v=open(c,wm,ev,380,740);
            try{
                long seed=0;do{v.engine=new RescueDragonEngine(seed++,pit?2:1);}while(pit&&v.engine.levelKind!=1);
                long levelSeed=v.engine.seed;int stage=v.engine.stage;
                click(v,270,600);simulate(v);
                check(v.engine.state==RescueDragonEngine.LOSS&&v.engine.reason==(pit?RescueDragonEngine.VOID:RescueDragonEngine.TOUCH),"independent loss path");
                screen(v,dir.resolve(pit?"rescue-void.png":"rescue-touch.png"));
                check(ev.results==1&&ev.collisions==1&&ev.finished,"loss callback");
                click(v,240,410);check(v.engine.seed==levelSeed&&v.engine.stage==stage&&v.engine.state==RescueDragonEngine.READY,"retry same layout");
                click(v,315,33);check(ev.results==1&&ev.closes==1,"loss retry exit");
            }finally{wm.removeViewImmediate(v);}
        }
        System.out.println("PASS rescue actual pointer draw, clear/start, block, pause/suspend, win/next, touch/void losses, same-layout retry and idempotent exit in portrait/wide.");
    }
    public static void main(String[] args)throws Exception{
        Path dir=Path.of(args.length==0?"previews/rescue4140":args[0]);
        try{SwingUtilities.invokeAndWait(()->{try{run(dir);}catch(Exception e){throw new RuntimeException(e);}});System.exit(0);}
        catch(Throwable e){e.printStackTrace();System.exit(1);}
    }
}
