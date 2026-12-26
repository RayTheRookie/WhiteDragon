package com.peachice.whitedragon;

import java.util.ArrayList;
import java.util.ArrayDeque;
import java.util.Iterator;
import java.util.List;
import java.util.Random;

/** Fixed-step downhill slalom. Obstacles approach from below; skier faces downhill. */
final class SkiEngine {
    static final int TREE=0,ROCK=1,STAR=2,GATE=3;
    static final float LEFT=32,RIGHT=328,PLAYER_Y=236,START_SPEED=108,MAX_SPEED=226;
    static final float[] LANES={52,116,180,244,308};
    static final double STEP=1.0/120;
    static final float COURSE_LENGTH=5100;
    static final float PLAYER_CENTER_Y=375, ENTRY_DISTANCE=260, TRAIL_STEP=6, TRAIL_LENGTH=190;
    final Random random;
    final List<Marker> markers=new ArrayList<>();
    final ArrayDeque<TrackPoint> trail=new ArrayDeque<>();
    private float nextTrackAt=TRAIL_STEP;
    float distance,elapsed,speed=START_SPEED,x=180,targetX=180,vx,shield,flash;
    float nextRow=340;
    int safeLane=2, score, actions, collisions, lives=3, stars, gates;
    boolean finished;
    String notice="带我往两边滑，去捡亮晶晶的星星！";
    float noticeUntil=3;
    private double accumulator;
    private long ticks;
    static final class Marker {
        final int kind,lane; final float x,at;
        boolean used;
        Marker(int kind,int lane,float at){this.kind=kind;this.lane=lane;this.x=LANES[lane];this.at=at;}
    }
    static final class TrackPoint {
        final float x,at;
        TrackPoint(float x,float at){this.x=x;this.at=at;}
    }
    SkiEngine(long seed){random=new Random(seed);trail.add(new TrackPoint(x,distance));fillCourse();}
    long activeMs(){return Math.round(ticks*1000.0/120);}
    // Rise from the start position into the center without ever advancing
    // faster than world travel. Every physical contact uses the same camera.
    float playerY(){
        float u=Math.max(0,Math.min(1,distance/ENTRY_DISTANCE));
        return PLAYER_Y+(PLAYER_CENTER_Y-PLAYER_Y)*u*u*(3-2*u);
    }
    float cameraDistance(){return distance-(playerY()-PLAYER_Y);}
    float worldScreenY(float at){return playerY()+(at-distance);}
    float screenY(Marker m){return worldScreenY(m.at);}
    private void recordTrail(float oldDistance,float oldX){
        // Fixed-distance samples interpolate the actual swept trajectory.
        // Rendering never mutates this history; pause and restart are exact.
        float travel=distance-oldDistance;
        while(travel>0&&nextTrackAt<=distance){
            float t=clamp((nextTrackAt-oldDistance)/travel,0,1);
            trail.addLast(new TrackPoint(oldX+(x-oldX)*t,nextTrackAt));
            nextTrackAt+=TRAIL_STEP;
        }
        while(trail.size()>1&&trail.peekFirst().at<distance-TRAIL_LENGTH)trail.removeFirst();
    }
    private static float clamp(float x,float lo,float hi){return Math.max(lo,Math.min(hi,x));}
    void steer(float value){
        if(finished||!Float.isFinite(value))return;
        float n=clamp(value,LEFT,RIGHT);
        if(Math.abs(n-targetX)>=8){actions++;targetX=n;}
    }
    void advance(double dt){
        if(finished||!Double.isFinite(dt)||dt<=0)return;
        accumulator+=dt;
        while(accumulator+1e-9>=STEP&&!finished){
            accumulator-=STEP;ticks++;elapsed=(float)(ticks*STEP);step((float)STEP);
        }
    }
    void fillCourse(){
        while(nextRow<COURSE_LENGTH-70&&nextRow<distance+620){
            int next=clampLane(safeLane+random.nextInt(3)-1);
            if(random.nextFloat()<.20f)next=clampLane(next+(random.nextBoolean()?1:-1));
            safeLane=next;
            // A guaranteed free reward lane, at least two unobstructed lanes in each row.
            int reward=random.nextInt(4)==0?GATE:STAR;
            markers.add(new Marker(reward,safeLane,nextRow));
            int forbidden=-1;
            for(int i=0;i<5;i++)if(i!=safeLane&&Math.abs(i-safeLane)>1){forbidden=i;break;}
            if(forbidden<0)forbidden=(safeLane+2)%5;
            int obstacles=distance<800?1:distance<2300?2:3;
            int[] order={0,1,2,3,4};
            for(int i=4;i>0;i--){int j=random.nextInt(i+1),t=order[i];order[i]=order[j];order[j]=t;}
            for(int lane:order){
                if(lane==safeLane||lane==forbidden||obstacles==0)continue;
                markers.add(new Marker(random.nextBoolean()?TREE:ROCK,lane,nextRow));obstacles--;
            }
            nextRow+=142+random.nextInt(31);
        }
    }
    private static int clampLane(int lane){return Math.max(0,Math.min(4,lane));}
    private void step(float dt){
        shield=Math.max(0,shield-dt);flash=Math.max(0,flash-dt);
        speed=Math.min(MAX_SPEED,START_SPEED+distance*.023f);
        float oldDistance=distance,oldX=x;
        float desired=clamp((targetX-x)*7.5f,-345,345);
        vx+=clamp((desired-vx)*dt*9,-1200*dt,1200*dt);
        x=clamp(x+vx*dt,LEFT,RIGHT);
        if((x==LEFT&&vx<0)||(x==RIGHT&&vx>0))vx=0;
        distance=Math.min(COURSE_LENGTH,distance+speed*dt);
        recordTrail(oldDistance,oldX);
        for(Marker m:markers){
            if(m.used)continue;
            // swept road intersection; maximum longitudinal hit window 17 units, no frame skipping.
            float r=m.kind==GATE?21:m.kind==STAR?17:20;
            if(oldDistance<=m.at+r&&distance>=m.at-r){
                float travel=distance-oldDistance;
                float t=travel>0?clamp((m.at-oldDistance)/travel,0,1):0;
                float cx=oldX+(x-oldX)*t;
                if(Math.abs(cx-m.x)<r){
                    m.used=true;
                    if(m.kind==STAR){stars++;score+=10;say("嘿嘿，捡到小星星了！");}
                    else if(m.kind==GATE){gates++;score+=20;say("刚刚从旗子中间穿过去啦！");}
                    else if(shield<=0){lives--;collisions++;shield=1.65f;flash=.5f;say("哎呀！撞到障碍了");}
                }
            }
        }
        for(Iterator<Marker> it=markers.iterator();it.hasNext();)if(it.next().at<distance-330)it.remove();
        fillCourse();
        if(lives<=0){finished=true;say("呜，今天先滑到这里吧。");}
        else if(distance>=COURSE_LENGTH){finished=true;score+=50;say("呼，终于滑到山脚啦！");}
    }
    int totalScore(){return score+(int)(distance/100);}
    private void say(String s){notice=s;noticeUntil=elapsed+1.5f;}
}
