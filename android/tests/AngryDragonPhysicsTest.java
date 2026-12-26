package com.peachice.whitedragon;
import java.util.*;
public final class AngryDragonPhysicsTest {
 static void check(boolean ok,String why){if(!ok)throw new AssertionError(why);}
 static void step(AngryDragonEngine g,int ticks){for(int i=0;i<ticks;i++){g.elapsed+=AngryDragonEngine.STEP;g.simulate();}}
 static String signature(AngryDragonEngine g){
  StringBuilder s=new StringBuilder().append(g.stage).append('/').append(g.theme);
  for(AngryDragonEngine.Body b:g.bodies)s.append('/').append(b.type).append(',').append(b.kind).append(',').append(b.x).append(',').append(b.y).append(',').append(b.w).append(',').append(b.h).append(',').append(b.hp);
  return s.toString();
 }
 static void finite(AngryDragonEngine g){
  for(AngryDragonEngine.Body b:g.bodies)check(Float.isFinite(b.x)&&Float.isFinite(b.y)&&Float.isFinite(b.vx)&&Float.isFinite(b.vy)&&Float.isFinite(b.angle)&&Float.isFinite(b.av),"nonfinite body");
 }
 static AngryDragonEngine fixture(){AngryDragonEngine g=new AngryDragonEngine(1);g.bodies.clear();g.terrain(420,AngryDragonEngine.FLOOR,1040,100);return g;}
 static void contacts(){
  AngryDragonEngine g=fixture();
  AngryDragonEngine.Body wood=g.block(AngryDragonEngine.WOOD,300,395,34,74);
  AngryDragonEngine.Body stone=g.block(AngryDragonEngine.STONE,460,395,34,74);
  AngryDragonEngine.Body glass=g.block(AngryDragonEngine.GLASS,620,395,34,74);
  check(stone.mass>wood.mass&&wood.mass>glass.mass&&stone.maxHp>wood.maxHp&&wood.maxHp>glass.maxHp,"physical material distinctions");
  g.projectile(AngryDragonEngine.NORMAL,180,369,19,340,0);
  float maximum=0;
  for(int i=0;i<240*3;i++){step(g,1);maximum=Math.max(maximum,Math.abs(wood.angle));}
  finite(g);
  check(maximum>.08f||!wood.alive,"off-center contact produced angular motion or fracture");
  check(g.collisions>0,"real contact detected");
  g=fixture();
  AngryDragonEngine.Body block=g.block(AngryDragonEngine.STONE,475,360,85,30);
  AngryDragonEngine.Body enemy=g.enemy(0,475,410);
  enemy.y=AngryDragonEngine.FLOOR-enemy.r;block.y=180;
  step(g,240*3);finite(g);
  check(enemy.hp<enemy.maxHp||!enemy.alive,"falling rigid block damages target");
  check(block.y>180,"gravity");
  // Rotated-box contact: actual manifold rather than axis aligned approximation.
  g=fixture();AngryDragonEngine.Body a=g.block(0,300,300,60,22),b=g.block(1,320,300,60,22);
  a.angle=.38f;b.angle=-.24f;
  List<AngryDragonEngine.Contact> c=new ArrayList<>();AngryDragonEngine.collide(a,b,c);
  check(!c.isEmpty()&&c.size()<=2,"rotated SAT manifold");
  check(Math.abs(c.get(0).depth)>0,"penetration depth");
  a.x=-1000;c.clear();AngryDragonEngine.collide(a,b,c);check(c.isEmpty(),"separating axis");
 }
 static void skills(){
  for(int k=0;k<4;k++){
   AngryDragonEngine g=new AngryDragonEngine(27);int stock=g.stock[k],shots=g.shots;
   check(g.select(k),"select");g.aim(-999,999);
   check(Math.hypot(g.aimX-AngryDragonEngine.ANCHOR_X,g.aimY-AngryDragonEngine.ANCHOR_Y)<=AngryDragonEngine.MAX_PULL+.01f,"pull clamp");
   g.cancelAim();check(!g.launch()&&g.stock[k]==stock&&g.shots==shots,"cancel cannot spend");
   g.aim(40,410);check(g.launch()&&g.actions==1&&g.stock[k]==stock-1&&g.shots==shots-1,"consume only valid launch");
   check(!g.select((k+1)%4),"cannot change in flight");
   float speed=g.primary.speed();
   if(k==3){g.primary.x=500;g.primary.y=355;}
   check(g.power()&&!g.power(),"one skill per projectile shot");
   if(k==1)check(g.primary.speed()>speed,"dash accelerates");
   if(k==2)check(g.bodies.stream().filter(x->x.type==AngryDragonEngine.PROJECTILE).count()==3,"split creates exactly three bodies");
   if(k==3)check(g.pulseTime>0,"heavy pulse");
   int tick=0;while(g.flying&&tick++<2200){g.advance(AngryDragonEngine.STEP);finite(g);}
   check(!g.flying,"bounded settle");
  }
 }
 static AngryDragonEngine copy(AngryDragonEngine a){
  AngryDragonEngine g=new AngryDragonEngine(a.seed);g.stage=a.stage;g.theme=a.theme;g.score=a.score;g.actions=a.actions;g.collisions=a.collisions;g.kind=a.kind;g.shots=a.shots;g.elapsed=a.elapsed;g.enemyKills=a.enemyKills;g.blocksBroken=a.blocksBroken;g.nextId=a.nextId;System.arraycopy(a.stock,0,g.stock,0,4);g.bodies.clear();
  for(AngryDragonEngine.Body b:a.bodies){AngryDragonEngine.Body n=new AngryDragonEngine.Body(b.id,b.type,b.kind,b.circle,b.fixed,b.x,b.y,b.w,b.h,b.mass,b.maxHp);n.angle=b.angle;n.vx=b.vx;n.vy=b.vy;n.av=b.av;n.hp=b.hp;n.alive=b.alive;g.bodies.add(n);}
  return g;
 }
 static void shoot(AngryDragonEngine g,int k,float dx,float dy,int power){
  if(!g.select(k))return;g.aim(AngryDragonEngine.ANCHOR_X-dx,AngryDragonEngine.ANCHOR_Y+dy);if(!g.launch())return;
  int i=0;while(g.flying&&i<2000&&!g.finished){if(i>=power&&!g.powerUsed&&power>=0)g.power();g.advance(AngryDragonEngine.STEP);i++;}
 }
 static class Aim{int k,p;float dx,dy,miss;Aim(int k,float dx,float dy,int p,float miss){this.k=k;this.dx=dx;this.dy=dy;this.p=p;this.miss=miss;}}
 static List<Aim> candidates(AngryDragonEngine g){
  List<Aim> list=new ArrayList<>();
  for(AngryDragonEngine.Body target:g.bodies)if(target.type==AngryDragonEngine.ENEMY&&target.alive){
   List<Aim> local=new ArrayList<>();
   for(int k=0;k<4;k++)if(g.stock[k]>0)for(float dx=55;dx<=90;dx+=7)for(float dy=-10;dy<=85;dy+=3){
    float n=(float)Math.hypot(dx,dy),px=dx,py=dy;if(n>AngryDragonEngine.MAX_PULL){px*=AngryDragonEngine.MAX_PULL/n;py*=AngryDragonEngine.MAX_PULL/n;}
    float vx=px*AngryDragonEngine.LAUNCH_SCALE,vy=-py*AngryDragonEngine.LAUNCH_SCALE,time=(target.x-(AngryDragonEngine.ANCHOR_X-px))/vx;
    if(time<0||time>2.1)continue;
    float yy=AngryDragonEngine.ANCHOR_Y+py+vy*time+.5f*AngryDragonEngine.GRAVITY*time*time;
    float miss=Math.abs(target.y-yy)+(90-dx)*.20f;
    int p=k==3?(int)Math.max(0,(time-.08f)/AngryDragonEngine.STEP):k==2?(int)Math.max(0,(time-.12f)/AngryDragonEngine.STEP):-1;
    local.add(new Aim(k,dx,dy,p,miss));
   }
   local.sort(Comparator.comparingDouble(q->q.miss));
   for(int k=0;k<4;k++){int count=0;for(Aim v:local)if(v.k==k&&count++<2)list.add(v);}
  }
  return list;
 }
 static int pilot(int count){
  int wins=0;
  for(int n=0;n<count;n++){
   AngryDragonEngine g=new AngryDragonEngine(n);
   while(!g.finished){
    Aim best=null;float value=-Float.MAX_VALUE;
    for(Aim a:candidates(g)){
     AngryDragonEngine q=copy(g);shoot(q,a.k,a.dx,a.dy,a.p);
     float v=(q.enemyKills-g.enemyKills)*300+(q.score-g.score)+(q.stage-g.stage)*600;
     for(AngryDragonEngine.Body b:q.bodies)if(b.type==AngryDragonEngine.ENEMY&&b.alive)v-=b.hp*.04f;
     if(v>value){value=v;best=a;}
    }
    check(best!=null,"no legal aim");
    shoot(g,best.k,best.dx,best.dy,best.p);
    check(!g.flying,"finite flight");
   }
   if(g.won)wins++;
   System.out.printf("Angry seed %d won=%b stage=%d score=%d shots=%d%n",n,g.won,g.stage,g.score,g.actions);
  }
  return wins;
 }
 public static void main(String[] args){
  Set<Integer> themes=new HashSet<>();Set<String> layouts=new HashSet<>();
  for(int seed=0;seed<30;seed++){
   AngryDragonEngine a=new AngryDragonEngine(seed),b=new AngryDragonEngine(seed);check(signature(a).equals(signature(b)),"seed determinism");themes.add(a.theme);layouts.add(signature(a));
   for(int stage=1;stage<=3;stage++){a.stage=stage;a.buildLevel();int count=a.enemyLeft();step(a,240*2);finite(a);check(a.enemyLeft()==count&&a.score==0,"stable generated initial tower seed "+seed+" stage "+stage); }
  }
  check(themes.size()==3&&layouts.size()>=25,"terrain and layout variety");
  contacts();skills();
  AngryDragonEngine lost=new AngryDragonEngine(0);Arrays.fill(lost.stock,0);lost.shots=0;lost.flightOver();check(lost.finished&&!lost.won&&!lost.launch()&&!lost.power(),"loss and no terminal actions");
  int score=lost.score;lost.advance(1);check(lost.score==score,"terminal score immutable");
  int win=pilot(6);check(win>=5,"procedural levels playable "+win+"/6");
  System.out.println("PASS AngryDragonPhysicsTest: fixed-step contact, falling/rotation, material mass/health, one-use skills, 30 stable seeded layouts, loss, "+win+"/6 pilot wins");
 }
}