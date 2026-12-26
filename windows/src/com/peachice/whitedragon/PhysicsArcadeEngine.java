package com.peachice.whitedragon;
import java.util.ArrayList;
import java.util.Random;

/** Pure Java simulation, logical pixels at 360 x 640. */
final class PhysicsArcadeEngine {
    static final class Jump {
        static final float MAX_HOLD=1.35f, FLIGHT=.68f;
        final Random random;
        float current=0, target, width, currentWidth=72, x=0, height=0, camera=0;
        float hold, flight, destination;
        boolean charging, jumping, finished, perfect;
        int score, actions, collisions, streak;
        double elapsed;
        Jump(long seed){random=new Random(seed);next();}
        private void next(){
            target=current+96+random.nextInt(111)+Math.min(22,actions);
            width=Math.max(26,60-Math.min(26,actions/2)-random.nextInt(9));
        }
        void begin(){if(!finished&&!jumping&&!charging){hold=0;charging=true;}}
        void cancel(){charging=false;hold=0;}
        static float distance(float seconds){return 54+Math.min(MAX_HOLD,Math.max(0,seconds))*176;}
        void release(){
            if(!charging||finished)return;
            charging=false;jumping=true;flight=0;destination=current+distance(hold);perfect=false;
        }
        void advance(float dt){
            if(finished)return;
            elapsed+=dt;
            if(charging)hold=Math.min(MAX_HOLD,hold+dt);
            if(jumping){
                flight+=dt;
                float t=Math.min(1,flight/FLIGHT);
                x=current+(destination-current)*t;
                height=4*110*t*(1-t);
                if(t==1){
                    jumping=false;
                    if(Math.abs(x-target)>width*.46f){
                        finished=true;collisions++;height=-35;
                    }else{
                        perfect=Math.abs(x-target)<width*.14f;
                        streak=perfect?streak+1:0;
                        score+=perfect?2+Math.min(5,streak):1;
                        actions++;current=target;currentWidth=width;x=current;next();
                    }
                }
            }
            float goal=current;
            camera+=(goal-camera)*Math.min(1,dt*7);
        }
    }
    static final class Merge {
        static final float LEFT=20,RIGHT=340,FLOOR=558,TOP=160;
        static final int MAX=9;
        static final float[] RAD={13,17,21,26,32,39,47,56,66,77};
        static final class Ball {
            float x,y,vx,vy; int level; float age;
            Ball(float x,float y,int level){this.x=x;this.y=y;this.level=level;}
            float r(){return RAD[level];}
        }
        final Random random;
        final ArrayList<Ball> balls=new ArrayList<>();
        int next,nextAfter,score,actions,collisions,largest;
        // Render-only snapshots; no RNG, collision, or reward changes.
        int mergeSerial,mergeLevel; float mergeX,mergeY;
        float dropX=180, cooldown, overflow;
        boolean finished;
        double elapsed;
        Merge(long seed){random=new Random(seed);next=roll();nextAfter=roll();}
        int roll(){int n=random.nextInt(100);return n<55?0:n<82?1:n<96?2:3;}
        void aim(float x){dropX=clamp(x,LEFT+RAD[next],RIGHT-RAD[next]);}
        void drop(){
            if(finished||cooldown>0)return;
            aim(dropX);
            Ball b=new Ball(dropX,TOP-RAD[next]-6,next);
            balls.add(b);actions++;largest=Math.max(largest,next);next=nextAfter;nextAfter=roll();cooldown=.65f;
        }
        void advance(float dt){
            if(finished)return;
            elapsed+=dt;
            cooldown=Math.max(0,cooldown-dt);
            int steps=Math.max(1,(int)Math.ceil(dt*120));float step=dt/steps;
            for(int s=0;s<steps;s++)physics(step);
            boolean over=false;
            for(Ball b:balls)if(b.age>2.0f&&b.y-b.r()<TOP)over=true;
            overflow=over?overflow+dt:Math.max(0,overflow-dt*2);
            if(overflow>=1.25f||balls.size()>100){finished=true;collisions=1;}
        }
        private void physics(float dt){
            for(Ball b:balls){
                b.age+=dt;b.vy+=550*dt;b.vx*=.999f;
                b.x+=b.vx*dt;b.y+=b.vy*dt;bounds(b);
            }
            for(int k=0;k<5;k++){
                for(int i=0;i<balls.size();i++){
                    Ball a=balls.get(i);
                    for(int j=i+1;j<balls.size();j++){
                        Ball b=balls.get(j);float dx=b.x-a.x,dy=b.y-a.y,d=(float)Math.sqrt(dx*dx+dy*dy),rs=a.r()+b.r();
                        if(d>rs)continue;
                        if(a.level==b.level&&a.level<MAX){
                            Ball n=new Ball((a.x+b.x)/2,(a.y+b.y)/2,a.level+1);
                            n.vx=(a.vx+b.vx)*.22f;n.vy=Math.min(0,(a.vy+b.vy)*.25f);
                            n.age=Math.min(a.age,b.age);balls.set(i,n);balls.remove(j);score+=5*(1<<n.level);largest=Math.max(largest,n.level);
                            bounds(n);mergeSerial++;mergeLevel=n.level;mergeX=n.x;mergeY=n.y;a=n;j--;continue;
                        }
                        float nx=d<.001f?0:dx/d,ny=d<.001f?1:dy/d;
                        float pen=rs-d;float ma=a.r()*a.r(),mb=b.r()*b.r(),wa=mb/(ma+mb),wb=1-wa;
                        a.x-=nx*pen*wa;a.y-=ny*pen*wa;b.x+=nx*pen*wb;b.y+=ny*pen*wb;
                        float rel=(b.vx-a.vx)*nx+(b.vy-a.vy)*ny;
                        if(rel<0){float impulse=-rel*1.08f;a.vx-=nx*impulse*wa;a.vy-=ny*impulse*wa;b.vx+=nx*impulse*wb;b.vy+=ny*impulse*wb;}
                    }
                }
                for(Ball b:balls)bounds(b);
            }
        }
        private void bounds(Ball b){
            float r=b.r();if(b.x-r<LEFT){b.x=LEFT+r;if(b.vx<0)b.vx*=-.22f;}
            if(b.x+r>RIGHT){b.x=RIGHT-r;if(b.vx>0)b.vx*=-.22f;}
            if(b.y+r>FLOOR){b.y=FLOOR-r;if(b.vy>0)b.vy*=-.12f;b.vx*=.85f;}
        }
        static float clamp(float a,float l,float r){return Math.max(l,Math.min(r,a));}
    }
}
