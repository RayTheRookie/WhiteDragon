package com.peachice.whitedragon;
import java.util.*;
public final class SkiTest {
    static void check(boolean b,String m){if(!b)throw new AssertionError(m);}
    static SkiEngine sandbox(long seed){SkiEngine s=new SkiEngine(seed);s.markers.clear();s.nextRow=SkiEngine.COURSE_LENGTH;return s;}
    public static void main(String[] args){
        SkiEngine a=new SkiEngine(42),b=new SkiEngine(42);
        a.steer(310);b.steer(310);a.advance(2);for(int n=0;n<120;n++)b.advance(1d/60);
        check(a.distance==b.distance&&a.x==b.x&&a.score==b.score,"deterministic timestep");
        check(a.x>290&&a.actions==1&&a.speed>SkiEngine.START_SPEED,"steer, progress");
        a.steer(-99);a.advance(2);check(a.x>=SkiEngine.LEFT&&a.x<50,"bounded left steering");
        SkiEngine s=sandbox(5);
        s.markers.add(new SkiEngine.Marker(SkiEngine.TREE,2,35));
        s.markers.add(new SkiEngine.Marker(SkiEngine.ROCK,2,55));
        s.advance(.65);check(s.lives==2&&s.collisions==1,"single unshielded collision");
        s.markers.add(new SkiEngine.Marker(SkiEngine.TREE,2,300));s.advance(2.4);
        check(s.lives==1&&s.collisions==2,"shield expires");
        s.markers.add(new SkiEngine.Marker(SkiEngine.ROCK,2,s.distance+240));s.advance(3);
        check(s.finished&&s.lives==0&&s.collisions==3,"third crash finishes");
        s=sandbox(6);s.markers.add(new SkiEngine.Marker(SkiEngine.STAR,2,35));
        s.markers.add(new SkiEngine.Marker(SkiEngine.GATE,2,90));
        s.advance(1.3);check(s.score==30&&s.stars==1&&s.gates==1,"collect once");
        s.advance(70);check(s.finished&&s.distance==SkiEngine.COURSE_LENGTH&&s.score==80,"course finish");
        s=sandbox(9);s.steer(Float.NaN);s.steer(180);check(s.actions==0,"idle not counted");
        for(int seed=0;seed<80;seed++){
            SkiEngine f=new SkiEngine(seed);
            Map<Float,List<SkiEngine.Marker>> rows=new TreeMap<>();
            // Directly inspect first + later generated rows without crashing test skier.
            for(int d=0;d<5100;d+=220){f.distance=d;f.fillCourse();}
            for(SkiEngine.Marker m:f.markers)rows.computeIfAbsent(m.at,k->new ArrayList<>()).add(m);
            int lastLane=2;float lastAt=190;
            for(Map.Entry<Float,List<SkiEngine.Marker>> en:rows.entrySet()){
                int reward=-1,obstacles=0;Set<Integer> occ=new HashSet<>();
                for(SkiEngine.Marker m:en.getValue()){
                    check(occ.add(m.lane),"no overlap");
                    if(m.kind==SkiEngine.GATE||m.kind==SkiEngine.STAR){check(reward<0,"one reward");reward=m.lane;}else obstacles++;
                }
                check(reward>=0&&obstacles<=3,"safe row");
                check(Math.abs(lastLane-reward)<=2&&en.getKey()-lastAt>=140,"reachable route");
                lastLane=reward;lastAt=en.getKey();
            }
        }
        // Distance-based visual phase moves in marker direction, wraps once
        // without wall-clock drift, and pauses exactly with the engine.
        SkiEngine flow=sandbox(123);
        SkiEngine.Marker sample=new SkiEngine.Marker(SkiEngine.TREE,2,500);
        float previous=SkiFlow.wrap(200,flow.cameraDistance(),280),markerY=flow.screenY(sample);
        float minBob=0,maxBob=0,minLean=0,maxLean=0;
        float py=flow.playerY();
        int accents=0;
        for(int n=0;n<1600;n++){
            flow.advance(1d/120);
            float phase=SkiFlow.wrap(200,flow.cameraDistance(),280),my=flow.screenY(sample);
            float move=phase-previous;
            if(move>140)move-=280;
            check(Math.abs(move-(my-markerY))<.001f&&move<=0,"same camera direction and speed");
            check(flow.playerY()>=py&&flow.playerY()<=SkiEngine.PLAYER_CENTER_Y,"monotonic center arrival");
            py=flow.playerY();
            check(flow.screenY(new SkiEngine.Marker(SkiEngine.TREE,2,flow.distance))==py,"draw contact at physical rider coordinate");
            float bob=SkiFlow.rideBob(flow.distance),lean=SkiFlow.rideLean(flow.distance);
            minBob=Math.min(minBob,bob);maxBob=Math.max(maxBob,bob);
            minLean=Math.min(minLean,lean);maxLean=Math.max(maxLean,lean);
            if(SkiFlow.rideAccent(flow.distance))accents++;
            check(phase>=0&&phase<280,"bounded phase");
            check(SkiFlow.rideBob(flow.distance)==bob&&SkiFlow.rideLean(flow.distance)==lean,"paused phase stable");
            previous=phase;markerY=my;
        }
        check(maxBob-minBob>4.9&&maxLean-minLean>6.5&&accents>50&&accents<1000,"continuous riding pose and occasional expression");
        check(SkiFlow.wrap(200,0,280)==200&&SkiFlow.wrap(200,560,280)==200,"restart/wrap origin");
        check(flow.playerY()==SkiEngine.PLAYER_CENTER_Y&&flow.trail.size()<=33,"center and bounded actual trail");
        SkiEngine curve=sandbox(71);
        curve.steer(310);
        float oldDist=curve.distance;
        float oldX=curve.x;
        int observed=0;
        for(int n=0;n<720;n++){
            if(n==120)curve.steer(52);
            if(n==300)curve.steer(244);
            oldDist=curve.distance;oldX=curve.x;
            curve.advance(1d/120);
            for(SkiEngine.TrackPoint q:curve.trail)if(q.at>oldDist&&q.at<=curve.distance){
                float t=(q.at-oldDist)/(curve.distance-oldDist);
                check(Math.abs(q.x-(oldX+(curve.x-oldX)*t))<.0002f,"actual swept steering path sample");
                observed++;
            }
            float prior=-1;
            for(SkiEngine.TrackPoint q:curve.trail){
                check(q.at>prior&&q.at<=curve.distance&&q.at>=curve.distance-SkiEngine.TRAIL_LENGTH,"ordered bounded trail");
                check(q.x>=SkiEngine.LEFT&&q.x<=SkiEngine.RIGHT,"track lane bounds");
                check(curve.worldScreenY(q.at)<=curve.playerY()+.0001f,"track lies behind skier");
                if(prior>=0)check(q.at-prior==SkiEngine.TRAIL_STEP,"uniform distance samples");
                prior=q.at;
            }
        }
        check(observed>90&&curve.trail.size()>=30&&curve.trail.size()<=33,"bounded long curved track");
        float pauseY=curve.playerY(),pauseCamera=curve.cameraDistance();
        SkiEngine.TrackPoint last=curve.trail.peekLast();
        curve.advance(0);
        check(curve.playerY()==pauseY&&curve.cameraDistance()==pauseCamera&&curve.trail.peekLast()==last,"pause zero time preserves trail");
        SkiEngine restart=sandbox(71);
        check(restart.playerY()==SkiEngine.PLAYER_Y&&restart.cameraDistance()==0&&restart.trail.size()==1,"restart clears track");
        System.out.println("PASS: Ski fixed-step determinism, inertia/bounds, genuine collisions and shield, pickups, finish, idle input, 80 seeded safe courses, monotonic center arrival and camera, bounded actual swept paired-track history.");
    }
}
