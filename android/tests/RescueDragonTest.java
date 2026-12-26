package com.peachice.whitedragon;

public final class RescueDragonTest {
    static void check(boolean ok,String why){if(!ok)throw new AssertionError(why);}
    static void shield(RescueDragonEngine e){
        float cx=e.hero.x,cy=e.hero.y,r=35;
        e.beginStroke(cx+r,cy);
        for(int i=1;i<=48;i++){
            double a=2*Math.PI*i/48;
            e.drawTo(cx+r*(float)Math.cos(a),cy+r*(float)Math.sin(a));
        }
        e.endStroke();
        check(e.segments.size()>=40&&e.ink>=0,"valid closed ward");
        for(RescueDragonEngine.Segment s:e.segments)check(RescueDragonEngine.distanceSegment(cx,cy,s.ax,s.ay,s.bx,s.by)>=RescueDragonEngine.HERO_R+RescueDragonEngine.STROKE_R+2,"no teleport/penetrating drawing");
    }
    static void finish(RescueDragonEngine e){
        e.start();
        for(int i=0;i<400&&!e.finished();i++)e.advance(.1f);
        check(e.finished(),"finite round");
    }
    public static void main(String[] args){
        int wins=0,touch=0,voids=0;
        int[] kinds=new int[3],themes=new int[3];
        for(int i=0;i<90;i++){
            long seed=12345L+i*7919L;int stage=1+i%18;
            RescueDragonEngine e=new RescueDragonEngine(seed,stage);kinds[e.levelKind]++;themes[e.theme]++;
            RescueDragonEngine same=new RescueDragonEngine(seed,stage);
            check(e.hero.x==same.hero.x&&e.hero.y==same.hero.y&&e.levelKind==same.levelKind&&e.enemies.size()==same.enemies.size()&&e.duration==same.duration,"seeded setup reproducible");
            shield(e);float ink=e.ink;e.clearPlan();check(e.segments.isEmpty()&&e.ink==e.maxInk,"clear only planning");
            shield(e);check(Math.abs(e.ink-ink)<.01,"same stroke consumes same ink");
            finish(e);
            check(e.state==RescueDragonEngine.WIN&&e.collisions==0&&e.blocks>0,"solvable protected seed "+seed+" stage "+stage+" result "+e.state+" reason "+e.reason+" at "+e.elapsed+" blocks "+e.blocks);
            check(e.blocks<=e.enemies.size()&&e.score>=25&&e.score<=125&&e.elapsed>=e.duration,"finite score");
            int size=e.segments.size();e.clearPlan();check(e.segments.size()==size,"no active free refill");
            int score=e.score;e.advance(.1f);check(e.score==score,"terminal state");
            finish(same);
            if(same.reason==RescueDragonEngine.TOUCH)touch++;else if(same.reason==RescueDragonEngine.VOID)voids++;
            check(same.state==RescueDragonEngine.LOSS&&same.collisions==1,"unprotected loses seed "+seed+" stage "+stage);
            wins++;
        }
        check(kinds[0]>0&&kinds[1]>0&&kinds[2]>0&&themes[0]>0&&themes[1]>0&&themes[2]>0&&touch>0&&voids>0,"diverse levels, both losses");
        RescueDragonEngine e=new RescueDragonEngine(19,1);
        e.beginStroke(e.hero.x,e.hero.y);e.drawTo(e.hero.x+50,e.hero.y);check(e.segments.isEmpty(),"cannot draw inside hero");
        e.beginStroke(e.hero.x-45,e.hero.y);e.drawTo(e.hero.x+45,e.hero.y);
        for(RescueDragonEngine.Segment s:e.segments)check(RescueDragonEngine.distanceSegment(e.hero.x,e.hero.y,s.ax,s.ay,s.bx,s.by)>=21,"cannot draw through hero");
        check(!e.drawing,"invalid stroke terminates rather than teleporting");
        e.clearPlan();
        RescueDragonEngine.Body enemy=e.enemies.get(0).body;e.beginStroke(enemy.x,enemy.y);e.drawTo(enemy.x,enemy.y+50);check(e.segments.isEmpty(),"cannot draw inside enemy");
        e.beginStroke(90,150);e.drawTo(Float.NaN,180);check(e.segments.isEmpty(),"invalid number ignored");e.endStroke();
        for(int i=0;i<300;i++){e.beginStroke(40,180);e.drawTo(330,180);e.endStroke();}
        check(e.segments.size()<=RescueDragonEngine.MAX_SEGMENTS&&e.ink>=0&&e.ink<1,"budget exhaustion finite");
        e.start();float remaining=e.ink;e.clearPlan();check(e.ink==remaining,"no active refill");
        long pitSeed=0;RescueDragonEngine pit;
        do{pit=new RescueDragonEngine(pitSeed++,2);}while(pit.levelKind!=1);
        float floor=pit.hero.y+42,heroX=pit.hero.x;
        pit.beginStroke(heroX-55,floor);pit.drawTo(heroX+55,floor);pit.endStroke();pit.start();
        for(int i=0;i<105;i++)pit.advance(RescueDragonEngine.STEP);
        check(pit.state==RescueDragonEngine.PLAY&&Math.abs(pit.hero.y-(floor-RescueDragonEngine.HERO_R-RescueDragonEngine.STROKE_R))<.08,"drawn floor physically supports falling dragon");
        RescueDragonEngine a=new RescueDragonEngine(432,8);RescueDragonEngine b=new RescueDragonEngine(432,8);shield(a);shield(b);a.start();b.start();
        for(int i=0;i<110;i++){a.advance(.1f);for(int k=0;k<12;k++)b.advance(RescueDragonEngine.STEP);}
        check(a.state==b.state&&a.score==b.score&&Math.abs(a.hero.x-b.hero.x)<.05&&Math.abs(a.hero.y-b.hero.y)<.05,"fixed timestep partition invariance");
        // Direct collision with a thin vertical line at max flight velocity remains outside capsule.
        RescueDragonEngine.Body body=new RescueDragonEngine.Body(100,300,14);body.vx=160;
        RescueDragonEngine.Segment line=new RescueDragonEngine.Segment(120,200,120,400);
        for(int i=0;i<30;i++){body.x+=body.vx*RescueDragonEngine.STEP;RescueDragonEngine.resolve(body,line,true);check(body.x<120,"capsule tunnelling");}
        System.out.println("PASS RescueDragonTest "+wins+" solvable seeded levels, "+touch+" touch losses, "+voids+" void losses; budget, no penetration/teleport, deterministic fixed tick.");
    }
}
