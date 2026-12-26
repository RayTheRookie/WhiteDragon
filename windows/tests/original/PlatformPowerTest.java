package com.peachice.whitedragon;
public final class PlatformPowerTest {
 static void check(boolean ok,String m){if(!ok)throw new AssertionError(m);}
 static ActionArcadeEngine.Prize find(ActionArcadeEngine g,int type){return g.prizes.stream().filter(q->q.type==type&&!q.used).findFirst().orElseThrow(()->new AssertionError("missing encounter"));}
 static void collect(ActionArcadeEngine g,ActionArcadeEngine.Prize p){g.x=p.x;g.y=p.y;g.vx=g.vy=0;g.move(0);g.advance(1f/120);check(p.used,"pickup");}
 static boolean pilot(int seed,int edge,int enemy,boolean fire){
  ActionArcadeEngine g=new ActionArcadeEngine(7,seed);
  for(int tick=0;tick<120*90&&!g.finished;tick++){
   g.move(1);
   if(fire&&g.powerTier==2)for(ActionArcadeEngine.Prize p:g.prizes)if(p.type==2&&!p.used&&p.enemyKind!=ActionArcadeEngine.TRAP&&g.enemyX(p)>g.x&&g.enemyX(p)-g.x<175)g.fire();
   if(g.ground)for(ActionArcadeEngine.Platform q:g.platforms)if(g.x>=q.x-10&&g.x<q.x+q.w+10){
    if(g.x>q.x+q.w-edge)g.jump();
    for(ActionArcadeEngine.Prize p:g.prizes)if(p.type==2&&!p.used&&g.enemyX(p)>g.x&&g.enemyX(p)-g.x<enemy)g.jump();
   }
   g.advance(1f/120);
  }
  return g.won;
 }
 public static void main(String[] args){
  ActionArcadeEngine g=new ActionArcadeEngine(7,42);
  check(!g.fire()&&g.powerTier==0&&g.playerRadius()==10&&g.playerHeight()==32,"ordinary no fire");
  int score=g.score;collect(g,find(g,ActionArcadeEngine.PLUS));check(g.powerTier==1&&g.playerRadius()>10&&g.playerHeight()>32&&g.score==score+75,"plus grow");
  check(!g.fire(),"plus cannot fire");
  collect(g,find(g,ActionArcadeEngine.PRO));check(g.powerTier==2&&g.boost&&g.score==score+150,"pro ability");
  collect(g,find(g,ActionArcadeEngine.PLUS));check(g.powerTier==2,"lower pickup cannot downgrade");
  ActionArcadeEngine.Prize enemy=find(g,ActionArcadeEngine.ENEMY);
  g.x=enemy.x-65;g.y=enemy.y+6;g.vx=g.vy=0;g.move(1);g.move(0);g.invincible=0;
  int actions=g.actions, pre=g.score;check(g.fire()&&!g.fire()&&g.bolts.size()==1,"fire rate cap");check(g.actions==actions,"no free activity points for firing");
  // Stationary Claude is first encounter. Launch real projectile from near its body.
  for(int tick=0;tick<60&&!enemy.used;tick++)g.advance(1f/120);
  check(enemy.used&&g.score==pre+30,"real bolt kill once");
  g.lose();check(g.powerTier==1&&g.lives==3,"pro down to plus");
  g.lose();check(g.powerTier==0&&!g.boost&&g.lives==3,"plus down to normal");
  g.lose();check(g.lives==2,"normal life loss");
  ActionArcadeEngine.Prize trap=g.prizes.stream().filter(p->p.enemyKind==ActionArcadeEngine.TRAP&&p.type==2).findFirst().orElseThrow(()->new AssertionError("missing encounter"));
  boolean warning=false,active=false,inactive=false;
  for(int i=0;i<400;i++){g.elapsed=i/120f;warning|=g.trapWarning(trap);active|=g.trapActive(trap);inactive|=!g.trapWarning(trap)&&!g.trapActive(trap);}
  check(warning&&active&&inactive,"telegraphed timed trap");
  ActionArcadeEngine hazard=new ActionArcadeEngine(7,9);
  ActionArcadeEngine.Prize h=hazard.prizes.stream().filter(p->p.enemyKind==ActionArcadeEngine.TRAP&&p.type==2).findFirst().orElseThrow(()->new AssertionError("missing encounter"));
  hazard.x=h.x;hazard.y=h.y-7;hazard.elapsed=2.6f-(h.x*.019f)%2.6f+.2f;
  hazard.advance(1f/120);check(hazard.lives==3&&!h.used,"safe phase traversable");
  hazard.elapsed=2.6f-(h.x*.019f)%2.6f+1.6f;
  hazard.advance(1f/120);check(hazard.lives==2&&!h.used,"active trap damages without farm score");
  // Cosmetic RNG must not consume seeded level/physics RNG and each bolt keeps its palette.
  ActionArcadeEngine colors=new ActionArcadeEngine(7,115),baseline=new ActionArcadeEngine(7,115);
  colors.setPowerTier(2);int seen=0;
  for(int i=0;i<50;i++){
   colors.elapsed=i*.41f;colors.bolts.clear();check(colors.fire(),"cosmetic sample");
   int hue=colors.bolts.get(0).color;check(hue>=0&&hue<5,"valid hue");seen|=1<<hue;
   colors.bolts.get(0).life-=.12f;check(colors.bolts.get(0).color==hue,"stable bolt color");
  }
  check(seen==31,"five independent random colors");
  check(colors.rng.nextLong()==baseline.rng.nextLong(),"visual RNG independent of level RNG");
  ActionArcadeEngine reset=new ActionArcadeEngine(7,9);
  check(reset.powerTier==0&&reset.bolts.isEmpty()&&reset.score==0,"new game resets form");
  for(int seed=0;seed<100;seed++){
   ActionArcadeEngine q=new ActionArcadeEngine(7,seed);float end=0,py=ActionArcadeEngine.FLOOR;
   for(ActionArcadeEngine.Platform p:q.platforms){
    check(p.x-end<=64&&p.w>=160&&Math.abs(py-p.y)<=30,"bounded gap/landing");
    end=p.x+p.w;py=p.y;
   }
   int kinds=0,powerups=0;
   for(ActionArcadeEngine.Prize p:q.prizes){
    if(p.type==2)kinds|=1<<p.enemyKind;
    if(p.type==1||p.type==3){
     powerups++;boolean reachable=false;
     for(ActionArcadeEngine.Platform platform:q.platforms)if(p.x>=platform.x+18&&p.x<=platform.x+platform.w-18&&platform.y-p.y<=105)reachable=true;
     check(reachable,"powerup within jump apex and safe landing");
    }
   }
   check(kinds==15&&powerups==4,"all three distinctive enemies/trap, powerup count preserved");
   boolean won=false;
   for(int gap:new int[]{42,50,58})for(int obstacle:new int[]{28,35,43,52})if(!won)won=pilot(seed,gap,obstacle,true);
   check(won,"seed reachable with alternate legitimate jump timings: "+seed);
  }
  System.out.println("PASS tiers, fire gating/cooldown/real hit, downgrade, trap phases, 100 deterministic reachable layouts with legal pilot");
 }
}
