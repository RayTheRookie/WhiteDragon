package com.peachice.whitedragon;

import java.util.ArrayList;
import java.util.Random;

/** Local deterministic physics. The same segments are painted and collide; render code owns no game rules. */
final class RescueDragonEngine {
    static final int MODE=12, MAX_SEGMENTS=180, MAX_ENEMIES=8;
    static final float W=360,H=640,LEFT=12,RIGHT=348,TOP=125,BOTTOM=558;
    static final float HERO_R=16, ENEMY_R=14, STROKE_R=3, STEP=1f/120f;
    static final int READY=0, PLAY=1, WIN=2, LOSS=3;
    static final int NONE=0, TOUCH=1, VOID=2;
    static final class Body {
        float x,y,vx,vy;
        final float radius;
        Body(float x,float y,float radius){this.x=x;this.y=y;this.radius=radius;}
    }
    static final class Enemy extends BodyBase {
        Enemy(float x,float y,float speed,float delay,int kind){super(x,y);this.speed=speed;this.delay=delay;this.kind=kind;}
        final float speed,delay;final int kind;
        float stun;boolean blocked;
    }
    // Separate enemy wrapper keeps the public body positions simple for views.
    static class BodyBase {
        final Body body;
        BodyBase(float x,float y){body=new Body(x,y,ENEMY_R);}
    }
    static final class Segment {
        final float ax,ay,bx,by,length;
        Segment(float ax,float ay,float bx,float by){this.ax=ax;this.ay=ay;this.bx=bx;this.by=by;this.length=(float)Math.hypot(bx-ax,by-ay);}
    }
    static final class Platform {
        final float x,y,w;
        Platform(float x,float y,float w){this.x=x;this.y=y;this.w=w;}
    }
    final long seed; final int stage,theme,levelKind;
    final float duration,maxInk;
    final Body hero;
    final ArrayList<Enemy> enemies=new ArrayList<>();
    final ArrayList<Platform> platforms=new ArrayList<>();
    final ArrayList<Segment> segments=new ArrayList<>();
    int state=READY,reason=NONE,blocks,blockSerial,score,collisions;
    float elapsed,ink,accumulator,penX,penY,lastBlockX,lastBlockY;
    boolean drawing;
    RescueDragonEngine(long seed,int stage){
        this.seed=seed;this.stage=Math.max(1,stage);
        Random rng=new Random(seed);
        theme=rng.nextInt(3);
        levelKind=this.stage==1?0:rng.nextInt(3);
        int depth=Math.min(12,this.stage-1);
        duration=13+Math.min(9,depth)+rng.nextInt(3);
        maxInk=340-Math.min(104,depth*10);
        ink=maxInk;
        float hx=108+rng.nextInt(145), hy=245+rng.nextInt(106);
        hero=new Body(hx,hy,HERO_R);
        // Wide safety slab, split abyss, or narrow ledge. Collision top is the art's top edge.
        if(levelKind==0){
            float w=116+rng.nextInt(69);
            platforms.add(new Platform(hx-w/2,hy+HERO_R,w));
        }else if(levelKind==1){
            float gap=88+rng.nextInt(28);
            float y=hy+72+rng.nextInt(35);
            float end=hx-gap/2, start=hx+gap/2;
            if(end-LEFT>=42)platforms.add(new Platform(LEFT,y,end-LEFT));
            if(RIGHT-start>=42)platforms.add(new Platform(start,y,RIGHT-start));
        }else{
            float w=45+rng.nextInt(31);
            platforms.add(new Platform(hx-w/2,hy+HERO_R,w));
            float y=hy+82+rng.nextInt(40);
            if(hx>170)platforms.add(new Platform(LEFT+8,y,80+rng.nextInt(30)));
            else platforms.add(new Platform(RIGHT-110,y,100));
        }
        int count=3+Math.min(5,depth/2)+(this.stage>1?rng.nextInt(2):0);
        count=Math.min(MAX_ENEMIES,count);
        for(int i=0;i<count;i++){
            // Alternating directions, staggered activation; safe spawn is always outside the fallback circle.
            float ex=0,ey=0;
            boolean valid=false;
            for(int attempt=0;attempt<32&&!valid;attempt++){
                int side=(i+attempt)%3;
                if(side==0){ex=LEFT+ENEMY_R+rng.nextInt(16);ey=TOP+ENEMY_R+rng.nextInt(330);}
                else if(side==1){ex=RIGHT-ENEMY_R-rng.nextInt(16);ey=TOP+ENEMY_R+rng.nextInt(330);}
                else{ex=LEFT+ENEMY_R+rng.nextInt((int)(RIGHT-LEFT-2*ENEMY_R));ey=TOP+ENEMY_R+rng.nextInt(17);}
                valid=distance(ex,ey,hx,hy)>90;
                for(Enemy old:enemies)if(distance(ex,ey,old.body.x,old.body.y)<2*ENEMY_R+5)valid=false;
            }
            if(!valid){ // deterministic spaced fallback high above or far to the sides
                ex=(i%2==0?LEFT+ENEMY_R:RIGHT-ENEMY_R);ey=TOP+ENEMY_R+42*(i/2);
            }
            float speed=66+depth*3.5f+rng.nextInt(18);
            enemies.add(new Enemy(ex,ey,speed,1.05f+i*(.62f+rng.nextFloat()*.15f),i%2));
        }
    }
    boolean finished(){return state==WIN||state==LOSS;}
    void start(){if(state==READY){endStroke();state=PLAY;}}
    void beginStroke(float x,float y){
        endStroke();
        if(finished()||ink<2||segments.size()>=MAX_SEGMENTS||!inside(x,y)||!clearPoint(x,y))return;
        penX=x;penY=y;drawing=true;
    }
    void drawTo(float x,float y){
        if(!drawing||finished()||!Float.isFinite(x)||!Float.isFinite(y))return;
        x=clamp(x,LEFT,RIGHT);y=clamp(y,TOP,BOTTOM);
        float dx=x-penX,dy=y-penY,len=(float)Math.hypot(dx,dy);
        if(len<2)return;
        // Sample along the actual gesture, not a line drawn after the player lifts.
        // Bounded segments prevent huge pointer leaps and ensure collision tests stay local.
        int n=Math.max(1,(int)Math.ceil(len/10));float sx=dx/n,sy=dy/n;
        for(int i=0;i<n&&drawing;i++){
            float nx=penX+sx,ny=penY+sy,part=distance(penX,penY,nx,ny);
            if(part>ink){float f=ink/part;nx=penX+(nx-penX)*f;ny=penY+(ny-penY)*f;part=ink;}
            if(part<.6f||segments.size()>=MAX_SEGMENTS||!clearSegment(penX,penY,nx,ny)){endStroke();break;}
            Segment seg=new Segment(penX,penY,nx,ny);
            segments.add(seg);ink=Math.max(0,ink-seg.length);penX=nx;penY=ny;
            if(ink<.6f)endStroke();
        }
    }
    void endStroke(){drawing=false;}
    void clearPlan(){
        // Only before starting. During active play lines persist and ink is finite.
        if(state==READY){endStroke();segments.clear();ink=maxInk;}
    }
    private boolean inside(float x,float y){return Float.isFinite(x)&&Float.isFinite(y)&&x>=LEFT&&x<=RIGHT&&y>=TOP&&y<=BOTTOM;}
    private boolean clearPoint(float x,float y){
        if(distance(x,y,hero.x,hero.y)<hero.radius+STROKE_R+2)return false;
        for(Enemy e:enemies)if(distance(x,y,e.body.x,e.body.y)<ENEMY_R+STROKE_R+2)return false;
        return true;
    }
    private boolean clearSegment(float ax,float ay,float bx,float by){
        if(distanceSegment(hero.x,hero.y,ax,ay,bx,by)<hero.radius+STROKE_R+2)return false;
        for(Enemy e:enemies)if(distanceSegment(e.body.x,e.body.y,ax,ay,bx,by)<ENEMY_R+STROKE_R+2)return false;
        return true;
    }
    void advance(float dt){
        if(state!=PLAY||!Float.isFinite(dt)||dt<0)return;
        accumulator+=Math.min(.10f,dt);
        int count=0;
        while(accumulator+1e-6f>=STEP&&state==PLAY&&count<13){accumulator-=STEP;tick();count++;}
        if(accumulator<0)accumulator=0;
    }
    private void tick(){
        elapsed+=STEP;
        float oldY=hero.y;
        hero.vy=Math.min(185,hero.vy+410*STEP);
        hero.vx*=.997f;
        hero.x+=hero.vx*STEP;hero.y+=hero.vy*STEP;
        for(int pass=0;pass<3;pass++){
            for(Platform p:platforms){
                if(hero.vy>=0&&oldY+HERO_R<=p.y+2&&hero.y+HERO_R>=p.y&&hero.x>=p.x&&hero.x<=p.x+p.w){
                    hero.y=p.y-HERO_R;hero.vy=0;
                }
            }
            for(Segment s:segments)resolve(hero,s,false);
        }
        if(hero.y-HERO_R>BOTTOM||hero.x+HERO_R<LEFT||hero.x-HERO_R>RIGHT){lose(VOID);return;}
        for(Enemy e:enemies){
            if(elapsed<e.delay)continue;
            Body b=e.body;
            float dx=hero.x-b.x,dy=hero.y-b.y,d=(float)Math.hypot(dx,dy);
            if(e.stun>0){e.stun=Math.max(0,e.stun-STEP);b.vx*=.992f;b.vy*=.992f;}
            else if(d>.1f){float k=Math.min(1,STEP*5.3f);
                b.vx+=(e.speed*dx/d-b.vx)*k;b.vy+=(e.speed*dy/d-b.vy)*k;}
            b.x+=b.vx*STEP;b.y+=b.vy*STEP;
            for(int pass=0;pass<2;pass++)for(Segment s:segments){
                if(resolve(b,s,true)&&e.stun<=0){
                    e.stun=.46f;blockSerial++;lastBlockX=b.x;lastBlockY=b.y;
                    if(!e.blocked){e.blocked=true;blocks++;}
                }
            }
            // Enemies are flying creatures; keep them in the lane so a deflected attacker can retry.
            if(b.x<LEFT+ENEMY_R){b.x=LEFT+ENEMY_R;b.vx=Math.abs(b.vx);}
            if(b.x>RIGHT-ENEMY_R){b.x=RIGHT-ENEMY_R;b.vx=-Math.abs(b.vx);}
            if(b.y<TOP+ENEMY_R){b.y=TOP+ENEMY_R;b.vy=Math.abs(b.vy);}
            if(b.y>BOTTOM-ENEMY_R){b.y=BOTTOM-ENEMY_R;b.vy=-Math.abs(b.vy);}
            if(distance(hero.x,hero.y,b.x,b.y)<HERO_R+ENEMY_R-.5f){lose(TOUCH);return;}
        }
        score=(int)Math.floor(elapsed*2)+blocks*6;
        if(elapsed>=duration){state=WIN;score+=25;endStroke();}
    }
    private void lose(int why){state=LOSS;reason=why;collisions=1;score=(int)Math.floor(elapsed*2)+blocks*6;endStroke();}
    /**
     * Circle–capsule collision: find nearest point, separate only by the penetration
     * depth, and remove/bounce inward normal velocity. At 120 Hz max displacement
     * is <2 px versus a combined diameter >=34 px, so thin stroke tunnelling is excluded.
     */
    static boolean resolve(Body b,Segment s,boolean bounce){
        float sx=s.bx-s.ax,sy=s.by-s.ay,len2=sx*sx+sy*sy;
        float t=len2>0?clamp(((b.x-s.ax)*sx+(b.y-s.ay)*sy)/len2,0,1):0;
        float qx=s.ax+t*sx,qy=s.ay+t*sy,dx=b.x-qx,dy=b.y-qy,need=b.radius+STROKE_R;
        float d2=dx*dx+dy*dy;
        if(d2>=need*need)return false;
        float d=(float)Math.sqrt(d2),nx,ny;
        if(d>.00001f){nx=dx/d;ny=dy/d;}
        else if(len2>.00001f){
            float l=(float)Math.sqrt(len2);nx=-sy/l;ny=sx/l;
            if(b.vx*nx+b.vy*ny>0){nx=-nx;ny=-ny;}
        }else{nx=0;ny=-1;}
        float pen=need-d+.005f;b.x+=nx*pen;b.y+=ny*pen;
        float normal=b.vx*nx+b.vy*ny;
        if(normal<0){
            float impulse=bounce?Math.max(58,-normal*1.36f):-normal;
            b.vx+=impulse*nx;b.vy+=impulse*ny;
        }
        return true;
    }
    static float distanceSegment(float px,float py,float ax,float ay,float bx,float by){
        float dx=bx-ax,dy=by-ay,l2=dx*dx+dy*dy;
        float t=l2>0?clamp(((px-ax)*dx+(py-ay)*dy)/l2,0,1):0;
        return distance(px,py,ax+t*dx,ay+t*dy);
    }
    static float distance(float ax,float ay,float bx,float by){return (float)Math.hypot(ax-bx,ay-by);}
    static float clamp(float x,float l,float r){return Math.max(l,Math.min(r,x));}
}
