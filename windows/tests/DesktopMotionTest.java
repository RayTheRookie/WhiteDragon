package com.peachice.whitedragon;

import com.peachice.whitedragon.desktop.WindowsDesktop;
import com.peachice.whitedragon.desktop.WindowsDesktop.*;
import java.awt.event.*;
import java.lang.reflect.*;
import java.util.List;
import javax.swing.SwingUtilities;

public final class DesktopMotionTest {
    private static void ok(boolean yes,String label){if(!yes)throw new AssertionError(label);}
    private static void eq(float a,float b,String label){ok(Math.abs(a-b)<.02f,label+": "+a+" != "+b);}
    private static Snapshot snap(List<Window> w,List<DesktopIcon> i){
        Rect r=new Rect(0,0,1280,720);
        return new Snapshot(r,List.of(new Monitor("test",r,r,true)),w,i,"",0,-1,false,System.currentTimeMillis(),true);
    }
    private static void geometry(){
        Window diagonal=new Window(1,"a","app",new Rect(260,300,100,300));
        var s=snap(List.of(diagonal),List.of());
        // At y300, the body is x300, not either endpoint. Continuous sweep detects it.
        var hit=s.sweptLedge(100,500,20,10,100,500,0,720,true,true).orElseThrow();
        ok(hit.window().id()==1&&Math.abs(hit.center()-300)<1e-6&&Math.abs(hit.time()-.5)<1e-6,"diagonal sweep");
        ok(s.sweptLedge(300,700,14,10,100,500,0,720,true,false).isEmpty(),"old x must not cause phantom contact");
        ok(s.sweptLedge(300,300,14,10,400,100,0,720,true,false).isEmpty(),"upward no contact");
        var icon=new DesktopIcon("test icon",new Rect(280,230,40,44));
        s=snap(List.of(diagonal),List.of(icon));
        ok(s.sweptLedge(300,300,20,10,100,500,0,720,true,true).orElseThrow().icon()==icon,"earliest icon wins");
        var cover=new Window(3,"cover","front",new Rect(270,150,50,160));
        s=snap(List.of(cover,diagonal),List.of(icon));
        ok(!s.iconLedgeExposed(icon,300,10,false),"covered icon excluded");
        ok(!s.windowLedgeExposed(1,300,12,false),"covered window ledge excluded");
        ok(s.windowLedgeExposed(1,340,12,false),"partly exposed ledge survives");
        s=snap(List.of(diagonal),List.of());
        ok(!s.windowLedgeExposed(1,370,10,false)&&s.windowLedgeExposed(1,370,10,true),"ledge retention hysteresis");
        // Behind the higher window but outside it, the rear window remains eligible.
        Window front=new Window(4,"front","p",new Rect(0,200,110,130));
        Window back=new Window(5,"back","p",new Rect(100,250,350,230));
        s=snap(List.of(front,back),List.of());
        ok(s.sweptLedge(240,240,15,10,50,350,0,720,true,false).orElseThrow().window().id()==5,"rear exposed window");
    }
    private static void shaking(){
        DragShakeDetector d=new DragShakeDetector();
        d.begin(0,0,1000);long t=1000;double x=0;int hits=0;
        for(int leg=0;leg<5;leg++)for(int i=0;i<6;i++){x+=(leg%2==0?1:-1)*12;t+=12;if(d.sample(x,0,t)>0)hits++;}
        ok(hits==1,"violent alternating strokes trigger once");
        d.begin(0,0,1000); t=1000;x=0;
        for(int i=0;i<100;i++){x+=10;t+=12;ok(d.sample(x,0,t)==0,"fast straight drag not shake");}
        d.begin(0,0,1000);t=1000;x=0;
        for(int leg=0;leg<8;leg++)for(int i=0;i<8;i++){x+=(leg%2==0?1:-1)*10;t+=85;ok(d.sample(x,0,t)==0,"slow moves not shake");}
        d.begin(0,0,1000);t=1000;x=0;
        for(int i=0;i<80;i++){x+=(i%2==0?1:-1)*4;t+=8;ok(d.sample(x,0,t)==0,"tiny jitter not shake");}
        d.begin(0,0,1000);t=1000;x=0;double y=0;
        for(int leg=0;leg<12;leg++)for(int i=0;i<6;i++){
            if(leg%4==0)x+=12;else if(leg%4==1)y+=12;else if(leg%4==2)x-=12;else y-=12;
            t+=15;ok(d.sample(x,y,t)==0,"ordinary right-angle path not shake");
        }
        DragonPhysics p=new DragonPhysics(1);
        p.start(300,480);p.lift(300,140,1000,500);
        ok(p.dragShake(.85f)&&p.state==DragonPhysics.DIZZY,"lift enters existing dizzy episode");
        p.moveDuringEscape(350,200,1000,500);eq(p.x,350,"dizzy drag moves");eq(p.y,200,"dizzy y moves");
        float timer=p.dizzyTime;p.step(.025f,1000,500,0,0,0,false,true);
        eq(p.dizzyTime,timer,"held dizziness timer paused");
        p.interruptEscape(350,200,1000,500);
        ok(p.state==DragonPhysics.DIZZY,"released dizzy persists");
        p.landOnDesktopSurface(300);eq(p.y,300,"dizzy ledge");ok(p.state==DragonPhysics.DIZZY,"landing keeps dizzy state");
        p.loseDesktopSurface();ok(p.state==DragonPhysics.DIZZY,"support loss keeps dizzy state");
    }
    private static Field field(Class<?> c,String name)throws Exception{Field f=c.getDeclaredField(name);f.setAccessible(true);return f;}
    private static Object get(Object o,String n)throws Exception{return field(o.getClass(),n).get(o);}
    private static void set(Object o,String n,Object v)throws Exception{field(o.getClass(),n).set(o,v);}
    private static void method(Object o,String n,Class<?>[] types,Object... args)throws Exception{Method m=o.getClass().getDeclaredMethod(n,types);m.setAccessible(true);m.invoke(o,args);}
    private static void cache(Snapshot s)throws Exception{field(WindowsDesktop.class,"cache").set(DesktopMain.desktop,s);}
    private static void sample(PetService p,long time)throws Exception{method(p,"desktopPhysics",new Class<?>[]{long.class,float.class},time,.016f);}
    private static void mousePress(PetView pet,long at,int x,int y){var e=new MouseEvent(pet,MouseEvent.MOUSE_PRESSED,at,0,40,80,x,y,1,false,MouseEvent.BUTTON1);for(MouseListener l:pet.getMouseListeners())l.mousePressed(e);}
    private static void mouseMove(PetView pet,long at,int x,int y){var e=new MouseEvent(pet,MouseEvent.MOUSE_DRAGGED,at,MouseEvent.BUTTON1_DOWN_MASK,40,80,x,y,0,false,MouseEvent.NOBUTTON);for(MouseMotionListener l:pet.getMouseMotionListeners())l.mouseDragged(e);}
    private static void mouseRelease(PetView pet,long at,int x,int y){var e=new MouseEvent(pet,MouseEvent.MOUSE_RELEASED,at,0,40,80,x,y,1,false,MouseEvent.BUTTON1);for(MouseListener l:pet.getMouseListeners())l.mouseReleased(e);}
    private static void integration()throws Exception {
        PetService p=new PetService();p.onCreate();p.onStartCommand(new android.content.Intent(p,PetService.class),0,0);
        try{
            DragonPhysics physics=(DragonPhysics)get(p,"physics");PetView pet=(PetView)get(p,"pet");
            int baseH=(Integer)get(p,"baseH");
            Window w=new Window(7,"test ledge","test",new Rect(140,410,500,250));
            cache(snap(List.of(w),List.of()));sample(p,1000);
            physics.start(200,30);physics.state=DragonPhysics.FALL;physics.y=430;
            method(p,"desktopAfterStep",new Class<?>[]{long.class,float.class,float.class,boolean.class},1000L,200f,30f,false);
            ok((Long)get(p,"surfaceId")==7L&&physics.state==DragonPhysics.LAND,"real host swept landing");
            eq(physics.y,410-baseH,"host floor exact");
            float oldX=physics.x,oldY=physics.y;
            Window moved=new Window(7,"test ledge","test",new Rect(180,455,500,220));
            cache(snap(List.of(moved),List.of()));set(p,"touching",true);sample(p,1100);
            eq(physics.x,oldX+40,"follow moving window x while tapped");eq(physics.y,oldY+45,"follow y while tapped");
            sample(p,1150);eq(physics.x,oldX+40,"same snapshot no repeated translation");
            ok((Long)get(p,"surfaceId")==7L,"tap retained support");
            set(p,"touching",false);
            cache(snap(List.of(),List.of()));sample(p,1200);sample(p,1300);
            ok((Long)get(p,"surfaceId")==7L,"single sample loss grace");
            sample(p,1390);ok((Long)get(p,"surfaceId")==0L&&physics.state==DragonPhysics.FALL,"closed window falls");
            // Exercise actual Swing adapter's mouse events and existing recovery state.
            physics.start(350,250);long t=5000;int x=500,y=330;
            mousePress(pet,t,x,y);
            for(int leg=0;leg<5;leg++)for(int i=0;i<6;i++){x+=(leg%2==0?1:-1)*12;t+=12;mouseMove(pet,t,x,y);}
            ok((Boolean)get(p,"dragShaken")&&physics.state==DragonPhysics.DIZZY,"actual mouse drag triggers dizziness");
            mouseRelease(pet,t+20,x,y);
            ok(physics.state==DragonPhysics.DIZZY&&!(Boolean)get(p,"dragged"),"actual release keeps dizzy");
            physics.start(350,250);
            mousePress(pet,7000,500,330);mouseMove(pet,7045,560,360);mouseRelease(pet,7100,560,360);
            ok(physics.state==DragonPhysics.FALL,"normal drag falls normally");
            physics.start(350,250);
            mousePress(pet,8000,500,330);mouseMove(pet,8120,10,330);mouseRelease(pet,8200,10,330);
            ok(physics.state==DragonPhysics.PEEK_APPROACH,"side release hides");
            // Single short click on the falling sprite is immediate batting,
            // not the delayed pat/double-click action or an OS mouse gesture.
            physics.start(350,250);physics.lift(350,170,1000,500);physics.release(1000,500,14);
            mousePress(pet,9000,500,330);mouseRelease(pet,9050,500,330);
            ok(physics.desktopBall()&&physics.vy<0,"actual falling mouse click bats ball");
            // Nearby visible window uses already-authored pushing pose.
            method(p,"clearPanel",new Class<?>[0]);pet.cancelAction();
            physics.start(350,550);
            int baseW=(Integer)get(p,"baseW"),spriteW=(Integer)get(p,"spriteW"),spriteH=(Integer)get(p,"spriteH");
            double cx=350+baseW*.5, bottom=550+baseH*.88;
            Window push=new Window(88,"sample","test",new Rect((int)(cx+spriteW*.34+5),(int)(bottom-spriteH*.6),90,(int)(spriteH*.7)));
            cache(snap(List.of(push),List.of()));sample(p,20000);
            set(p,"lastInteraction",0L);set(p,"nextPush",0L);
            method(p,"maybeDesktopPush",new Class<?>[]{long.class,boolean.class},20000L,true);
            ok(pet.sceneActive(),"nearby window triggered an original push animation");
            ok(push.bounds().x()==(int)(cx+spriteW*.34+5),"window coordinates unchanged");

        }finally{p.onDestroy();}
    }
    public static void main(String[] args)throws Exception{
        geometry();shaking();Throwable[] failure={null};
        SwingUtilities.invokeAndWait(()->{try{integration();}catch(Throwable t){t.printStackTrace();failure[0]=t;}});
        if(failure[0]!=null){System.exit(1);}
        System.out.println("PASS desktop: continuous moving-body ledge sweeps, precedence/visibility/hysteresis, native support follow/loss, click retention, real Swing mouse shake/release, slow/jitter/straight anti-false-positive, normal fall and side peek");
        System.exit(0);
    }
}
