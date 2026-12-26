package com.peachice.whitedragon;

public final class GameEngineTest {
    static void require(boolean b,String what){if(!b)throw new AssertionError(what);}
    static void near(float actual,float expected,float tolerance,String what){require(Math.abs(actual-expected)<=tolerance,what+": "+actual+" vs "+expected);}
    public static void main(String[] args){
        basket();
        rope();
        pingpong();
        hockeyDifficulty();
        hockeyCornerRecovery();
        flappy();
        flapPowerups();
        clock();
        fuzz();
        System.out.println("PASS: all four games, flappy swept circle/rounded-corner collision, pipe score, playable gap sequences, swept hoop crossing, rim/side boundaries, tap cooldown, ballistic rope clearance & streak milestones, air hockey bounded drag, swept collision, AI, wall/goal scoring, fixed timestep & input fuzz");
    }
    static void basket(){
        require(GameEngine.scoredHoop(54,249,54,251,300,250,300)==-1,"left hoop descent");
        require(GameEngine.scoredHoop(306,299,306,301,300,250,300)==1,"right hoop descent");
        require(GameEngine.scoredHoop(54,251,54,249,-300,250,300)==0,"upward not counted");
        require(GameEngine.scoredHoop(81,249,80,251,300,250,300)==0,"rim edge not counted");
        require(GameEngine.scoredHoop(42,245,67,255,300,250,300)==-1,"swept diagonal crossing");
        GameEngine a=new GameEngine(GameEngine.BASKETBALL,27);
        GameEngine.Ball b=a.balls.get(0);
        float old=b.vy;
        require(a.tap(b.x,b.y+10),"valid tap");
        require(b.vy<0&&b.vy<=old*.16f-300,"upward contact impulse");
        require(!a.tap(b.x,b.y),"debounce");
        require(!a.tap(-100,-100),"invalid tap no score");
        require(a.actions==1,"exactly one hit");
        a.advance(.17);
        require(a.tap(b.x,b.y),"cooldown cleared");
        // Exercise actual simulation, rather than just the mathematical predicate.
        a.balls.clear();a.leftRimY=250;
        a.balls.add(new GameEngine.Ball(54,248,0,300));
        a.advance(1d/120);
        require(a.score==2&&a.baskets==1&&a.balls.isEmpty(),"one swept goal awarded");
        a.advance(.7);
        require(!a.balls.isEmpty(),"new throw after goal");
        b=a.balls.get(0);b.x=60;b.y=GameEngine.FLOOR-12;b.vx=0;b.vy=300;
        a.advance(1d/120);
        require(a.lives==2,"miss costs one life");
        // Two side wall collision checks.
        a.balls.clear();b=new GameEngine.Ball(GameEngine.LEFT+GameEngine.BALL_R+1,400,-220,0);a.balls.add(b);a.advance(1d/120);
        require(b.x>=GameEngine.LEFT+GameEngine.BALL_R&&b.vx>0,"left wall reflects");
        b.x=GameEngine.RIGHT-GameEngine.BALL_R-1;b.vx=220;a.advance(1d/120);
        require(b.x<=GameEngine.RIGHT-GameEngine.BALL_R&&b.vx<0,"right wall reflects");
        // Three missed balls must end a round, never continue scoring.
        GameEngine miss=new GameEngine(GameEngine.BASKETBALL,99);miss.advance(44);
        require(miss.finished&&miss.lives==0&&miss.score==0,"missed throws end");
        long frozen=miss.activeMs();miss.advance(10);require(miss.activeMs()==frozen,"finished game frozen");
    }
    static void rope(){
        GameEngine g=new GameEngine(GameEngine.ROPE,44);
        for(int i=0;i<120*60&&g.streak<20&&!g.finished;i++){
            float until=(1-g.ropePhase)*g.ropePeriod();
            if(until<=.35f&&g.jumpHeight==0&&g.jumpVelocity==0) require(g.tap(180,480),"ground jump");
            g.advance(1d/120);
        }
        require(g.streak==20&&!g.finished,"20 timed jumps");
        require(g.actions==20,"only over-rope jumps rewarded");
        // 5,10,15,20 milestones +2,+5,+2,+10.
        require(g.score==39,"streak milestone rewards: "+g.score);
        require(g.ropePeriod()<1.49,"progressive speed");
        GameEngine bad=new GameEngine(GameEngine.ROPE,2);bad.advance(2);
        require(bad.finished&&bad.score==0,"failed to clear rope, round ends");
        GameEngine airborne=new GameEngine(GameEngine.ROPE,2);
        require(!airborne.tap(10,30),"not character region");
        require(airborne.tap(180,480),"jump allowed grounded");
        airborne.advance(.12);require(airborne.jumpHeight>0,"ballistic rise");
        require(!airborne.tap(180,480),"no midair extra jumps");
    }
    static void pingpong(){
        GameEngine g=new GameEngine(GameEngine.PINGPONG,15);
        require(g.drag(334,530),"valid drag");
        require(g.playerX==180,"input does not teleport mallet");
        g.advance(1d/120);
        require(g.playerX>180&&g.playerX-180<=GameEngine.PLAYER_SPEED/120+.01f,"bounded mallet movement");
        require(!g.drag(Float.NaN,250),"invalid drag");
        g.drag(-500,-500);g.advance(1);
        require(g.playerX>=GameEngine.LEFT+GameEngine.MALLET_R&&g.playerY>=GameEngine.HOCKEY_MID+GameEngine.MALLET_R,"player half bounded");
        require(g.aiY<=GameEngine.HOCKEY_MID-GameEngine.MALLET_R,"AI half bounded");
        GameEngine goal=new GameEngine(GameEngine.PINGPONG,2);
        goal.serveUntil=0;goal.aiY=215;goal.aiX=80;goal.puckX=180;goal.puckY=GameEngine.HOCKEY_TOP+1;goal.puckVX=0;goal.puckVY=-400;
        goal.advance(1d/120);require(goal.score==1&&goal.aiScore==0,"swept player goal");
        goal.serveUntil=0;goal.playerX=60;goal.playerY=GameEngine.HOCKEY_BOTTOM-40;goal.puckX=180;goal.puckY=GameEngine.HOCKEY_BOTTOM-1;goal.puckVX=0;goal.puckVY=400;
        goal.advance(1d/120);require(goal.score==1&&goal.aiScore==1,"swept opponent goal");
        GameEngine wall=new GameEngine(GameEngine.PINGPONG,3);
        wall.serveUntil=0;wall.puckX=GameEngine.LEFT+GameEngine.PUCK_R+1;wall.puckY=300;wall.puckVX=-500;wall.puckVY=0;
        wall.advance(1d/120);require(wall.puckVX>0&&wall.puckX>=GameEngine.LEFT+GameEngine.PUCK_R,"side wall bounce");
        wall.puckX=45;wall.puckY=GameEngine.HOCKEY_TOP+GameEngine.PUCK_R+1;wall.puckVX=0;wall.puckVY=-400;
        wall.advance(1d/120);require(wall.puckVY>0&&wall.score==0,"goal-side wall bounce");
        GameEngine struck=new GameEngine(GameEngine.PINGPONG,5);struck.serveUntil=0;
        struck.playerX=struck.playerTargetX=180;struck.playerY=struck.playerTargetY=485;
        struck.puckX=180;struck.puckY=450;struck.puckVX=0;struck.puckVY=720;
        struck.advance(1d/120);require(struck.actions==1&&struck.puckVY<0,"swept high speed player collision");
        require(struck.puckY<struck.playerY-GameEngine.MALLET_R,"collision exits mallet");
        float aiBefore=struck.aiX;struck.puckX=300;struck.puckY=250;struck.puckVX=0;struck.puckVY=-200;struck.nextAiDecision=0;
        struck.advance(1d/120);require(struck.aiX>aiBefore&&struck.aiX-aiBefore<=GameEngine.AI_SPEED/120+.01f,"real bounded AI movement");
        require(Float.isFinite(GameEngine.sweptContact(-100,0,10000,0,31,.1f)),"swept contact at extreme speed");
        require(!Float.isFinite(GameEngine.sweptContact(-100,40,10000,0,31,.1f)),"swept near miss rejected");
        goal.score=GameEngine.HOCKEY_WIN-1;goal.serveUntil=0;goal.puckX=180;goal.puckY=GameEngine.HOCKEY_TOP+1;goal.puckVX=0;goal.puckVY=-400;
        goal.advance(1d/120);require(goal.finished&&goal.score==GameEngine.HOCKEY_WIN,"first five wins");
        GameEngine time=new GameEngine(GameEngine.PINGPONG,10);time.advance(91);require(time.finished,"round ends at score or clock");
    }
    static void hockeyDifficulty(){
        require(new GameEngine(GameEngine.PINGPONG,0).difficulty==GameEngine.EASY,"default beginner mode");
        float[] travel=new float[3];int[] goals=new int[3];
        for(int d=0;d<3;d++){
            for(int k=0;k<24;k++){
                GameEngine g=new GameEngine(GameEngine.PINGPONG,k,d);
                // A realistic open-side fast shot on goal while AI is out of position.
                g.serveUntil=0;g.nextAiDecision=0;
                g.aiX=g.aiTargetX=k%2==0?85:275;
                g.aiY=g.aiTargetY=GameEngine.HOCKEY_TOP+42;
                g.puckX=k%2==0?202:158;g.puckY=330;g.puckVX=0;g.puckVY=-(k%3==0?260:k%3==1?375:480);
                float oldX=g.aiX;g.advance(.10);
                travel[d]+=Math.abs(g.aiX-oldX);
                float firstDecision=g.nextAiDecision;
                require(firstDecision>g.elapsed||d==GameEngine.HARD,"reaction clock");
                g.advance(.65);
                if(g.score>0)goals[d]++;
            }
        }
        require(travel[0]<travel[1]*.60&&travel[1]<travel[2]*.85,"distinct bounded movement speeds");
        require(goals[0]>=20,"beginner AI regularly leaves a shot open: "+goals[0]);
        require(goals[1]<goals[0]&&goals[1]>goals[2],"normal is intermediate: "+goals[1]);
        require(goals[2]<goals[0]/2,"hard AI intercepts measurably more than easy: "+goals[2]);
        System.out.println("Hockey open-shot goals easy/normal/hard "+goals[0]+"/"+goals[1]+"/"+goals[2]+" of 24 each");
    }
    static int corner(GameEngine g){
        int side=g.puckX<=GameEngine.LEFT+GameEngine.PUCK_R+30?1:g.puckX>=GameEngine.RIGHT-GameEngine.PUCK_R-30?2:0;
        if(side==0)return 0;
        if(g.puckY<=GameEngine.HOCKEY_TOP+GameEngine.PUCK_R+30)return side;
        if(g.puckY>=GameEngine.HOCKEY_BOTTOM-GameEngine.PUCK_R-30)return side+2;
        return 0;
    }
    static void hockeyCornerRecovery(){
        // Exact old reproducible bug: the puck chattered forever at a nonzero
        // nominal velocity; the speed-only stillTime timer never expired.
        java.util.Random r=new java.util.Random(7);
        float x=0,y=0,vx=0,vy=0,ax=0,ay=0;
        for(int k=0;k<=80;k++){
            x=31+r.nextFloat()*25;y=161+r.nextFloat()*30;
            vx=-200-r.nextFloat()*440;vy=-200-r.nextFloat()*440;
            ax=44+r.nextFloat()*35;ay=174+r.nextFloat()*35;
        }
        GameEngine bug=new GameEngine(GameEngine.PINGPONG,80,GameEngine.EASY);
        bug.serveUntil=0;bug.puckX=x;bug.puckY=y;bug.puckVX=vx;bug.puckVY=vy;
        bug.aiX=bug.aiTargetX=ax;bug.aiY=bug.aiTargetY=ay;
        for(int i=0;i<240&&corner(bug)!=0;i++)bug.advance(1d/120);
        require(corner(bug)==0,"reproduced nonzero-speed corner trap escaped within 2s");
        require(bug.score==0&&bug.aiScore==0,"corner recovery cannot award goals");
        int encounters=0,deadballs=0;
        for(int d=0;d<3;d++)for(int c=1;c<=4;c++)for(int seed=0;seed<24;seed++){
            GameEngine g=new GameEngine(GameEngine.PINGPONG,seed,d);
            boolean left=c==1||c==3,top=c<=2;
            float edgeX=left?GameEngine.LEFT+GameEngine.PUCK_R:GameEngine.RIGHT-GameEngine.PUCK_R;
            float edgeY=top?GameEngine.HOCKEY_TOP+GameEngine.PUCK_R:GameEngine.HOCKEY_BOTTOM-GameEngine.PUCK_R;
            float sx=left?1:-1,sy=top?1:-1;
            g.serveUntil=0;g.puckX=edgeX+sx*(seed%4);g.puckY=edgeY+sy*(seed%6);
            g.puckVX=seed%3==0?0:-sx*(70+seed*21);g.puckVY=seed%3==0?0:-sy*(50+seed*16);
            if(top){g.aiX=g.aiTargetX=edgeX+sx*(GameEngine.MALLET_R-GameEngine.PUCK_R);g.aiY=g.aiTargetY=edgeY+sy*(GameEngine.MALLET_R-GameEngine.PUCK_R);}
            else{
                g.playerX=edgeX+sx*(GameEngine.MALLET_R-GameEngine.PUCK_R);g.playerY=edgeY+sy*(GameEngine.MALLET_R-GameEngine.PUCK_R);
                require(g.drag(edgeX,edgeY),"corner input still accepted");
            }
            int stay=0,maxStay=0,lastCorner=0;
            boolean released=false;
            float aiStart=g.aiX;
            for(int i=0;i<240;i++){
                float oldX=g.aiX,oldY=g.aiY;
                g.advance(1d/120);
                require(Math.hypot(g.aiX-oldX,g.aiY-oldY)<=GameEngine.HOCKEY_AI_SPEEDS[d]/120+.02,"recovery obeys AI speed");
                require(Math.hypot(g.puckVX,g.puckVY)<=GameEngine.MAX_PUCK_SPEED+.1,"puck speed cap");
                int now=corner(g);
                if(now==lastCorner&&now!=0)stay++;else stay=0;
                lastCorner=now;maxStay=Math.max(stay,maxStay);
                if(now==0){released=true;break;}
                if(top&&seed==0&&i==108)require(Math.abs(g.aiX-aiStart)>15,"AI physically retreats from stationary trapped puck");
            }
            require(released,"corner unresolved d"+d+" c"+c+" seed"+seed+" duration "+maxStay);
            require(g.score==0&&g.aiScore==0,"corner release has no phantom goals");
            if(g.event.contains("死球")){deadballs++;require(g.serveUntil>g.elapsed&&g.puckX==180&&g.puckY==GameEngine.HOCKEY_MID,"announced neutral faceoff");}
            encounters++;
        }
        require(deadballs>0&&deadballs<encounters,"true dead balls restart; ordinary shots escape physically");
        System.out.println("Hockey corner recovery: reproduced old high-speed jam, "+encounters+" four-corner/difficulty trajectories, "+deadballs+" neutral faceoffs, ordinary speed bounds");
    }
    static void flappy(){
        GameEngine g=new GameEngine(GameEngine.FLAPPY,9);
        require(g.pipes.size()==2&&g.score==0&&g.actions==0,"flappy fresh round");
        require(!g.tap(5,5),"invalid flap outside court");
        require(g.tap(180,320)&&g.flapVY==GameEngine.FLAP_UP&&g.flapCount==1,"tap flaps");
        require(!g.tap(180,320)&&g.actions==0,"no spam reward");
        float oldY=g.flapY;g.advance(.12);
        require(g.flapY<oldY&&g.flapVY>GameEngine.FLAP_UP,"gravity and upward impulse");
        require(g.tap(180,320)&&g.flapCount==2&&g.actions==0,"cooldown releases; no flap farming");
        require(GameEngine.sweptCircleRect(-50,5,100,5,0,0,40,40,10),"swept circle crossing");
        require(!GameEngine.sweptCircleRect(-8,-8,-8,-8,0,0,40,40,10),"rounded corner near miss");
        require(GameEngine.sweptCircleRect(-6,-8,-6,-8,0,0,40,40,10),"exact tangent contact");
        require(!GameEngine.sweptCircleRect(-50,-12,100,-12,0,0,40,40,10),"parallel edge graze stays fair");
        require(GameEngine.sweptCircleRect(-50,-10,100,-10,0,0,40,40,10),"parallel tangent contact");
        GameEngine hit=new GameEngine(GameEngine.FLAPPY,1);hit.pipes.clear();
        hit.flapY=220;hit.flapVY=0;hit.pipes.add(new GameEngine.Pipe(GameEngine.FLAP_X+14,340,140));
        hit.advance(.05);require(hit.finished&&hit.score==0&&hit.actions==0,"pipe collision, no score");
        GameEngine pass=new GameEngine(GameEngine.FLAPPY,1);pass.pipes.clear();
        pass.flapY=340;pass.flapVY=0;pass.pipes.add(new GameEngine.Pipe(GameEngine.FLAP_X-GameEngine.FLAP_R-GameEngine.PIPE_W+.5f,340,140));
        pass.advance(1d/120);require(pass.score==1&&pass.actions==1&&!pass.finished,"one passed gap");
        pass.advance(.05);require(pass.score==1&&pass.actions==1,"same cloud column not scored twice");
        GameEngine fall=new GameEngine(GameEngine.FLAPPY,2);fall.advance(6);require(fall.finished&&fall.score==0,"ground crash");
        GameEngine roof=new GameEngine(GameEngine.FLAPPY,2);roof.flapY=GameEngine.FLAP_TOP+GameEngine.FLAP_R+1;
        roof.tap(180,180);roof.advance(.03);require(roof.finished,"ceiling chatters do not evade collision");
        long frozen=roof.activeMs();roof.advance(10);require(roof.activeMs()==frozen&&!roof.tap(180,320),"finished round cannot continue");
        // Actual tap-only controller demonstrates many procedurally generated
        // sequences are reachable, including higher-speed narrower openings.
        int lateRuns=0,maxDifficultyRuns=0;
        for(int seed=0;seed<20;seed++){
            GameEngine bot=new GameEngine(GameEngine.FLAPPY,seed);
            for(int i=0;i<120*125&&bot.actions<150&&!bot.finished;i++){
                GameEngine.Pipe target=null;
                for(GameEngine.Pipe pipe:bot.pipes)if(!pipe.passed){target=pipe;break;}
                float aim=target==null?340:target.gapCenter;
                // Tap below the center while descending: this keeps each
                // ballistic arc inside the attainable gap. No direct state writes.
                if(bot.flapCooldown<=0&&bot.flapY>aim+30&&bot.flapVY>5)
                    bot.tap(180,320);
                bot.advance(1d/120);
            }
            require(bot.actions>=45,"tap-only pilot passed 45 gaps seed "+seed+" got "+bot.actions+" "+bot.event);
            if(bot.elapsed>=80)lateRuns++;
            if(bot.elapsed>=95)maxDifficultyRuns++;
            System.out.println("Flappy pilot "+seed+": "+bot.actions+" gaps, "+bot.elapsed+"s, "+bot.pickups+" pickups");
        }
        require(lateRuns>=16,"late high-difficulty reaches 80s in at least sixteen seeds: "+lateRuns);
        require(maxDifficultyRuns>=10,"maximum difficulty reached in ten seeds: "+maxDifficultyRuns);
    }
    static GameEngine pickupFixture(int kind){
        GameEngine g=new GameEngine(GameEngine.FLAPPY,3);
        g.pipes.clear();g.flapY=340;g.flapVY=0;
        GameEngine.Pipe p=new GameEngine.Pipe(GameEngine.FLAP_X-GameEngine.PIPE_W/2,340,140);
        p.pickupKind=kind;p.pickupY=340;g.pipes.add(p);g.advance(1d/120);return g;
    }
    static void flapPowerups(){
        GameEngine g=pickupFixture(GameEngine.SHIELD);
        require(g.shield&&g.pickups==1&&g.score==0&&g.actions==0,"collect shield");
        g.advance(.05);require(g.pickups==1,"one pickup per item");
        g.flapY=230;g.flapVY=0;g.advance(1d/120);
        require(!g.shield&&!g.finished&&g.collisions==0&&g.pipes.get(0).shieldBypassed,"shield absorbs one real obstacle");
        g.advance(.10);require(!g.finished&&g.collisions==0,"same obstacle does not double-hit");
        g.pipes.clear();g.pipes.add(new GameEngine.Pipe(GameEngine.FLAP_X-GameEngine.PIPE_W/2,340,140));g.advance(1d/120);
        require(g.finished&&g.collisions==1,"second collision ends round");
        g.advance(5);require(g.collisions==1,"one fatal collision only");
        GameEngine edge=pickupFixture(GameEngine.SHIELD);edge.pipes.clear();
        edge.flapY=GameEngine.FLAP_BOTTOM-GameEngine.FLAP_R-.1f;edge.flapVY=300;edge.advance(1d/120);
        require(!edge.finished&&!edge.shield&&edge.flapVY<0&&edge.collisions==0,"shield bounces off floor");
        edge.advance(.05);require(!edge.finished,"no repeated floor collision");
        GameEngine star=pickupFixture(GameEngine.STAR);
        require(star.score==3&&star.actions==0&&star.pickups==1,"bonus score without phantom gap actions");
        star.advance(.08);require(star.score==3&&star.pickups==1,"star consumed only once");
        GameEngine slow=pickupFixture(GameEngine.SLOW);
        require(slow.slowUntil>slow.elapsed+4.9f&&slow.flapScrollSpeed()<slow.flapBaseSpeed()*.7f,"slow pickup and duration");
        float time=slow.elapsed,deadline=slow.slowUntil;
        slow.advance(0);require(slow.elapsed==time&&slow.slowUntil==deadline,"paused active clock");
        // A fixture allows a safe 5-second active flight with no obstacles.
        for(int i=0;i<120*6&&!slow.finished;i++){
            slow.pipes.clear();
            if(slow.flapCooldown<=0&&slow.flapY>370&&slow.flapVY>0)slow.tap(180,320);
            slow.advance(1d/120);
        }
        require(!slow.finished&&slow.elapsed>deadline&&slow.flapScrollSpeed()==slow.flapBaseSpeed(),"slow effect expires on active time");
        GameEngine ramp=new GameEngine(GameEngine.FLAPPY,0);
        float base=ramp.flapBaseSpeed(),width=ramp.flapGapHeight();
        ramp.score=200;require(ramp.flapBaseSpeed()==base&&ramp.flapGapHeight()==width,"stars cannot ramp difficulty");
        ramp.elapsed=90;require(ramp.flapBaseSpeed()>1.95f*base&&ramp.flapGapHeight()<width*.72f,"real time-based difficulty growth");
        // Identical seed and tap schedule must remain deterministic even with pickups.
        GameEngine a=new GameEngine(GameEngine.FLAPPY,13),b=new GameEngine(GameEngine.FLAPPY,13);
        for(int i=0;i<120*45&&!a.finished;i++){
            GameEngine.Pipe next=null;for(GameEngine.Pipe p:a.pipes)if(!p.passed){next=p;break;}
            if(a.flapCooldown<=0&&a.flapY>(next==null?340:next.gapCenter)+30&&a.flapVY>5){a.tap(180,320);b.tap(180,320);}
            a.advance(1d/120);b.advance(1d/120);
            require(a.score==b.score&&a.pickups==b.pickups&&a.flapY==b.flapY&&a.shield==b.shield&&a.slowUntil==b.slowUntil&&a.finished==b.finished,"seeded replay identical");
            for(GameEngine.Pipe p:a.pipes)if(p.pickupKind!=0)require(p.pickupY-GameEngine.PICKUP_R>p.gapTop()&&p.pickupY+GameEngine.PICKUP_R<p.gapBottom(),"pickup placed inside safe opening");
        }
        require(a.pickups>1,"actual flight collects generated pickups");
    }
    static void clock(){
        GameEngine a=new GameEngine(GameEngine.BASKETBALL,1),b=new GameEngine(GameEngine.BASKETBALL,1);
        for(int i=0;i<60;i++)a.advance(1d/60);
        for(int i=0;i<30;i++)b.advance(1d/30);
        require(a.activeMs()==1000&&b.activeMs()==1000,"fixed sim clock one second");
        near(a.balls.get(0).x,b.balls.get(0).x,.001f,"frame-independent x");
        near(a.balls.get(0).y,b.balls.get(0).y,.001f,"frame-independent y");
        a.advance(-3);a.advance(Double.NaN);require(a.activeMs()==1000,"invalid delta ignored");
    }
    static void fuzz(){
        java.util.Random r=new java.util.Random(123);
        for(int mode=0;mode<4;mode++)for(int run=0;run<40;run++){
            GameEngine g=new GameEngine(mode,run);
            for(int i=0;i<2000&&!g.finished;i++){
                if(r.nextInt(4)==0)g.tap(r.nextFloat()*360,r.nextFloat()*640);
                g.advance(r.nextDouble()*.033);
                for(GameEngine.Ball b:g.balls){
                    require(Float.isFinite(b.x)&&Float.isFinite(b.y)&&Float.isFinite(b.vx)&&Float.isFinite(b.vy),"finite basketball");
                    require(b.x>=GameEngine.LEFT+GameEngine.BALL_R-.2f&&b.x<=GameEngine.RIGHT-GameEngine.BALL_R+.2f,"ball wall bounds");
                }
                if(mode==GameEngine.PINGPONG){
                    require(Float.isFinite(g.puckX)&&Float.isFinite(g.puckY)&&Float.isFinite(g.puckVX)&&Float.isFinite(g.puckVY),"finite puck");
                    require(g.puckX>=GameEngine.LEFT-1&&g.puckX<=GameEngine.RIGHT+1,"puck horizontal bounds");
                    require(g.puckY>=GameEngine.HOCKEY_TOP-1&&g.puckY<=GameEngine.HOCKEY_BOTTOM+1,"puck vertical bounds");
                    require(g.playerY>=GameEngine.HOCKEY_MID+GameEngine.MALLET_R-.1f&&g.aiY<=GameEngine.HOCKEY_MID-GameEngine.MALLET_R+.1f,"mallet halves");
                }
                if(mode==GameEngine.FLAPPY){
                    require(Float.isFinite(g.flapY)&&Float.isFinite(g.flapVY),"finite flappy coordinates");
                    require(g.flapY>=GameEngine.FLAP_TOP+GameEngine.FLAP_R-.1f&&g.flapY<=GameEngine.FLAP_BOTTOM-GameEngine.FLAP_R+.1f,"flappy world bounded");
                    for(GameEngine.Pipe pipe:g.pipes)require(pipe.gapTop()>=GameEngine.FLAP_TOP&&pipe.gapBottom()<=GameEngine.FLAP_BOTTOM,"reachable gap bounds");
                }
                require(g.jumpHeight>=0&&Float.isFinite(g.jumpHeight),"finite jump");
                require(g.score>=0&&g.actions>=0,"nonnegative result");
            }
        }
    }
}
