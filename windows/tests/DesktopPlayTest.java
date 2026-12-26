package com.peachice.whitedragon;

import com.peachice.whitedragon.desktop.WindowsDesktop.*;
import java.util.List;

public final class DesktopPlayTest {
    static void ok(boolean b,String label){if(!b)throw new AssertionError(label);}
    static Snapshot s(List<Window> w,List<DesktopIcon> i){Rect r=new Rect(0,0,1280,720);return new Snapshot(r,List.of(),w,i,"",0,-1,false,0,true);}
    static void proximity(){
        Window a=new Window(1,"target","",new Rect(210,120,300,400));
        DesktopPlay.Push p=DesktopPlay.nearby(s(List.of(a),List.of()),170,200,300,35,true,true);
        ok(p!=null&&p.direction()==1&&!p.icon(),"window on right");
        p=DesktopPlay.nearby(s(List.of(a),List.of()),548,200,300,35,true,true);
        ok(p!=null&&p.direction()==-1,"window on left");
        ok(DesktopPlay.nearby(s(List.of(a),List.of()),100,200,300,35,true,true)==null,"too far");
        ok(DesktopPlay.nearby(s(List.of(a),List.of()),310,200,300,35,true,true)==null,"inside window");
        ok(DesktopPlay.nearby(s(List.of(a),List.of()),170,530,650,35,true,true)==null,"wrong vertical height");
        ok(DesktopPlay.nearby(s(List.of(a),List.of()),170,200,300,35,false,true)==null,"windows disabled");
        Window cover=new Window(2,"cover","",new Rect(90,100,200,420));
        ok(DesktopPlay.nearby(s(List.of(cover,a),List.of()),170,200,300,35,true,true)==null,"covered edge, not a phantom window");
        DesktopIcon icon=new DesktopIcon("sample",new Rect(130,280,28,40));
        p=DesktopPlay.nearby(s(List.of(),List.of(icon)),195,200,300,35,true,true);
        ok(p!=null&&p.direction()==-1&&p.icon(),"icon on left");
        ok(DesktopPlay.nearby(s(List.of(),List.of(icon)),195,200,300,35,true,false)==null,"icons disabled");
        ok(DesktopPlay.nearby(s(List.of(cover),List.of(icon)),195,200,300,35,true,true)==null,"covered icon");
    }
    static void ball(){
        for(float step:new float[]{.008f,.016f,.025f,.04f})for(int seed=0;seed<16;seed++){
            DragonPhysics p=new DragonPhysics(seed);p.start(250,550);
            ok(!p.desktopBat(1,1000,550),"standing cannot bat");
            p.lift(250,150,1000,550);p.release(1000,550,14);p.step(step,1000,550,0,0,0,false,false);
            ok(p.state==DragonPhysics.FALL&&p.desktopBat(-.9f,1000,550),"falling can bat");
            ok(p.desktopBall()&&p.vy<0&&p.vx<0,"ball launched away from strike");
            ok(!p.desktopBat(1,1000,550),"ascending cannot be struck");
            boolean secondHit=false,wallBounce=false,rolled=false,floorBounce=false;float prevY=p.y,prevV=p.vx;
            int count=(int)(11/step);
            for(int i=0;i<count;i++){
                p.step(step,1000,550,0,0,0,false,false);
                ok(Float.isFinite(p.x+p.y+p.vx+p.vy+p.angle)&&p.x>=0&&p.x<=1000&&p.y>=0&&p.y<=550,"bounded trajectory");
                rolled|=p.desktopBall()&&Math.abs(p.angle)>1;
                wallBounce|=prevV<0&&p.vx>0;
                floorBounce|=p.y==550&&p.vy<0;
                if(!secondHit&&i>10&&p.canDesktopBat()&&p.y<500){
                    ok(p.desktopBat(-1,1000,550),"repeat hit");secondHit=true;
                }
                prevY=p.y;prevV=p.vx;
            }
            ok(rolled&&secondHit&&wallBounce&&floorBounce,"roll, repeat hit, collision response");
            ok(p.state==DragonPhysics.IDLE&&p.y==550&&!p.desktopBall(),"settles automatically");
            p.lift(300,150,1000,550);p.release(1000,550,14);p.desktopBat(1,1000,550);
            for(int i=0;i<100&&p.vy<220;i++)p.step(.016f,1000,550,0,0,0,false,false);
            ok(p.desktopBallBounce(p.y)&&p.vy<0,"real ledge is a ball bumper");
            p.lift(350,170,1000,550);ok(p.state==DragonPhysics.LIFT&&!p.desktopBall(),"drag cancels ball");
            p.rest(18);ok(!p.desktopBat(0,1000,550),"no interruption of dizzy state");
        }
    }
    public static void main(String[] args){proximity();ball();System.out.println("PASS desktop play: visible directional push targets, occlusion, settings, four frame rates x16 seeds, rolling bat, repeated downward hits, wall/floor/ledge bounce, settle, drag and recovery.");}
}
