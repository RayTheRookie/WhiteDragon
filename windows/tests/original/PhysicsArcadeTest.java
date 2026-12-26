package com.peachice.whitedragon;
public final class PhysicsArcadeTest {
    public static void main(String[] args){
        long landings=0; int unique=0;
        for(int seed=0;seed<100;seed++){
            PhysicsArcadeEngine.Jump j=new PhysicsArcadeEngine.Jump(seed);
            for(int round=0;round<120;round++){
                float hold=(j.target-j.current-54)/176;
                if(hold<0||hold>PhysicsArcadeEngine.Jump.MAX_HOLD)throw new AssertionError("unreachable platform");
                j.begin();j.advance(hold);j.release();
                for(int i=0;i<50;i++)j.advance(.016f);
                if(j.finished||j.actions!=round+1)throw new AssertionError("valid jump failed");
                landings++;
            }
            j.begin();j.release();for(int i=0;i<50;i++)j.advance(.016f);
            if(!j.finished||j.collisions!=1)throw new AssertionError("short jump did not fail");
        }
        for(int seed=0;seed<100;seed++){
            PhysicsArcadeEngine.Merge m=new PhysicsArcadeEngine.Merge(seed);
            m.balls.add(new PhysicsArcadeEngine.Merge.Ball(180,400,0));
            m.balls.add(new PhysicsArcadeEngine.Merge.Ball(180,420,0));m.advance(.016f);
            if(m.mergeSerial!=1||m.mergeLevel!=1||!Float.isFinite(m.mergeX)||!Float.isFinite(m.mergeY)||m.balls.size()!=1||m.balls.get(0).level!=1||m.score!=10)throw new AssertionError("merge failed");
            for(int i=0;i<180&&!m.finished;i++){
                m.aim(20+Math.floorMod(i*73+seed*11,320));m.drop();
                for(int k=0;k<50;k++)m.advance(.016f);
                for(PhysicsArcadeEngine.Merge.Ball b:m.balls){
                    if(!Float.isFinite(b.x)||!Float.isFinite(b.y)||b.x-b.r()<19.99f||b.x+b.r()>340.01f||b.y+b.r()>558.01f)throw new AssertionError("bad bounds");
                }
            }
            if(m.actions<5||m.largest<1)throw new AssertionError("no gameplay");
            if(m.finished)unique++;
        }
        int stacked=0;
        for(int seed=0;seed<20;seed++){
            PhysicsArcadeEngine.Merge m=new PhysicsArcadeEngine.Merge(seed);
            for(int i=0;i<200&&!m.finished;i++){
                m.aim(180);m.drop();
                for(int k=0;k<50;k++)m.advance(.016f);
            }
            if(m.finished)stacked++;
        }
        if(stacked<15)throw new AssertionError("stacked games fail to detect overflow: "+stacked);
        PhysicsArcadeEngine.Merge full=new PhysicsArcadeEngine.Merge(12);
        for(int i=0;i<101;i++)full.balls.add(new PhysicsArcadeEngine.Merge.Ball(180,200,9));
        full.advance(.016f);if(!full.finished)throw new AssertionError("full container does not end");
        System.out.println("PhysicsArcadeTest OK: "+landings+" valid landings, 100 miss cases, 100 spread merge runs, "+unique+" spread overflow exits, "+stacked+" stacked overflow exits");
    }
}
