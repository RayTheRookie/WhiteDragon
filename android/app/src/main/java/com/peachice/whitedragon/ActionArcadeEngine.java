package com.peachice.whitedragon;
import java.util.*;
/** Deterministic, fixed-timestep local action games; no network or external assets. */
final class ActionArcadeEngine {
 static final int SLING=6, PLATFORM=7;
 static final float FLOOR=525f, ANCHOR_X=74,ANCHOR_Y=462, GRAVITY=340;
 static final float STEP=1f/120;
 final int mode;
 final Random rng,visualRng;
 float elapsed,accum;
 int score,actions,collisions,lives=3,stage=1,shots=6,kind;
 boolean finished,won,flying,powerUsed;
 float x=ANCHOR_X,y=ANCHOR_Y,vx,vy,flightTime,aimX=ANCHOR_X,aimY=ANCHOR_Y;
 static final class Target {
  float x,y,w,h; int hp; boolean enemy;
  Target(float x,float y,float w,float h,int hp,boolean enemy){this.x=x;this.y=y;this.w=w;this.h=h;this.hp=hp;this.enemy=enemy;}
 }
 final List<Target> targets=new ArrayList<>();
 static final class Platform {
  final float x,w,y;
  Platform(float x,float w,float y){this.x=x;this.w=w;this.y=y;}
 }
 static final class Prize {
  final float x,y; final int type,enemyKind; boolean used;
  Prize(float x,float y,int type){this(x,y,type,0);}
  Prize(float x,float y,int type,int enemyKind){this.x=x;this.y=y;this.type=type;this.enemyKind=enemyKind;}
 }
 final List<Platform> platforms=new ArrayList<>();
 final List<Prize> prizes=new ArrayList<>();
 float camera,goal,checkpointX,checkpointY,invincible;
 boolean ground,boost;
 int move,facing=1,powerTier=0;
 float transformAt=-99,fireAt=-99;
 static final int COIN=0,PLUS=1,ENEMY=2,PRO=3;
 static final int CLAUDE=0,GEMINI=1,DEEPSEEK=2,TRAP=3;
 static final class Bolt {
  float x,y,life=1.15f;final int dir,color;
  Bolt(float x,float y,int dir,int color){this.x=x;this.y=y;this.dir=dir;this.color=color;}
 }
 final List<Bolt> bolts=new ArrayList<>();
 float enemyX(Prize p){if(p.type!=ENEMY)return p.x;
  if(p.enemyKind==GEMINI)return p.x+4*(float)Math.sin(elapsed*1.3+p.x*.01);
  if(p.enemyKind==DEEPSEEK)return p.x+3*(float)Math.sin(elapsed*.9+p.x*.02);
  return p.x;
 }
 float enemyY(Prize p){return p.enemyKind==DEEPSEEK&&p.type==ENEMY?p.y-3*(.5f+.5f*(float)Math.sin(elapsed*2.1+p.x*.02)):p.y;}
 float trapPhase(Prize p){return (elapsed+(p.x*.019f)%2.6f)%2.6f;}
 boolean trapActive(Prize p){float a=trapPhase(p);return a>=1.45f&&a<2.05f;}
 boolean trapWarning(Prize p){float a=trapPhase(p);return a>=.98f&&a<1.45f;}
 float playerRadius(){return powerTier==0?10:14;}
 float playerHeight(){return powerTier==0?32:44;}
 void setPowerTier(int tier){
  tier=Math.max(0,Math.min(2,tier));
  if(tier!=powerTier){powerTier=tier;boost=tier>0;transformAt=elapsed;}
 }
 boolean fire(){
  if(mode!=PLATFORM||powerTier<2||finished||elapsed-fireAt<.38f||bolts.size()>=4)return false;
  fireAt=elapsed;bolts.add(new Bolt(x+facing*(playerRadius()+4),y+16-playerHeight()*.50f,facing,visualRng.nextInt(5)));return true;
 }
 ActionArcadeEngine(int mode,long seed) {
  this.mode=mode;rng=new Random(seed);visualRng=new Random(seed^0x6a09e667f3bcc909L);
  if(mode==SLING)buildSling();else buildPlatform();
 }
 void buildSling() {
  targets.clear();
  int count=stage+2;
  // Distinct open targets on randomly spaced shelves; no invulnerable blockers.
  for(int i=0;i<count;i++){
   float tx=202+i*(125f/Math.max(1,count-1))+rng.nextInt(11)-5;
   float ty=FLOOR-24-rng.nextInt(3)*48;
   targets.add(new Target(tx,ty,23,23,1,true));
   if(ty<FLOOR-30)targets.add(new Target(tx-3,ty+23,27,FLOOR-ty-23,1,false));
  }
  shots=count+3; flying=false; powerUsed=false; kind=0;x=ANCHOR_X;y=ANCHOR_Y;aimX=x;aimY=y;
 }
 void aim(float ax,float ay){
  if(finished||flying)return;
  float dx=Math.min(0,ax-ANCHOR_X),dy=ay-ANCHOR_Y;
  float len=(float)Math.hypot(dx,dy);
  if(len>88){dx*=88/len;dy*=88/len;}
  aimX=ANCHOR_X+dx;aimY=ANCHOR_Y+dy;
 }
 boolean launch(){
  if(finished||flying||shots<=0)return false;
  float dx=ANCHOR_X-aimX,dy=ANCHOR_Y-aimY;
  if(Math.hypot(dx,dy)<9)return false;
  x=aimX;y=aimY;vx=dx*6.0f;vy=dy*6.0f;
  flying=true;powerUsed=false;flightTime=0;shots--;actions++;return true;
 }
 void power(){
  if(!flying||powerUsed||finished)return;
  powerUsed=true;
  if(kind==0){vx*=1.65f;vy*=.72f;}
  else if(kind==1){vy=-Math.max(175,Math.abs(vy)*.8f);vx*=1.15f;}
  else {for(Target t:targets)if(t.hp>0 && Math.hypot(x-(t.x+t.w/2),y-(t.y+t.h/2))<83)hit(t);vy*=.45f;vx*=.75f;}
 }
 void hit(Target t){if(t.hp<=0)return;t.hp--;if(t.hp==0){score+=t.enemy?100:15;}}
 int enemyLeft(){int n=0;for(Target t:targets)if(t.enemy&&t.hp>0)n++;return n;}
 void flightOver(){
  flying=false;x=ANCHOR_X;y=ANCHOR_Y;aimX=x;aimY=y;kind=(kind+1)%3;
  if(enemyLeft()==0){
   score+=shots*20+200;
   if(stage>=3){won=true;finished=true;}else{stage++;buildSling();}
  } else if(shots<=0){finished=true;}
 }
 void buildPlatform(){
  platforms.clear();prizes.clear();bolts.clear();powerTier=0;boost=false;transformAt=fireAt=-99;platforms.add(new Platform(0,280,FLOOR));
  float end=280;
  for(int i=0;i<12;i++){
   // Guaranteed landing zone: gap <=64, platform width >=160 and rise <=30.
   float gap=35+rng.nextInt(30);
   float w=160+rng.nextInt(70);
   float py=FLOOR-rng.nextInt(3)*15;
   Platform p=new Platform(end+gap,w,py);platforms.add(p);
   for(int j=0;j<3;j++)prizes.add(new Prize(p.x+25+j*29,p.y-47,0));
   if(i%3==1)prizes.add(new Prize(p.x+w*.5f,p.y-90,i%6==1?PLUS:PRO));
   // Four readable encounters, each on a safe wide shelf. Moving enemies stay
   // within seven pixels of their spawn, so jump distances remain feasible.
   if(i%3==2)prizes.add(new Prize(p.x+w*.72f,p.y-9,ENEMY,i/3));
   end=p.x+p.w;
  }
  platforms.add(new Platform(end+45,220,FLOOR));goal=end+210;
  x=60;y=FLOOR-16;checkpointX=x;checkpointY=y;ground=true;vx=vy=0;
 }
 void move(int dir){move=dir;if(mode==PLATFORM&&dir!=0)facing=dir>0?1:-1;}
 boolean jump(){
  if(mode!=PLATFORM||!ground||finished)return false;
  vy=boost?-380:-365;ground=false;actions++;return true;
 }
 void lose(){
  collisions++;
  if(powerTier>0){setPowerTier(powerTier-1);invincible=1.4f;return;}
  lives--;if(lives<=0){finished=true;return;}
  x=checkpointX;y=checkpointY;vy=vx=0;invincible=1.5f;ground=true;bolts.clear();
 }
 void advance(float dt){
  if(finished)return;
  accum+=Math.max(0,Math.min(dt,.15f));
  while(accum>=STEP&&!finished){
   accum-=STEP;elapsed+=STEP;
   if(mode==SLING)stepSling();else stepPlatform();
  }
 }
 void stepSling(){
  if(!flying)return;
  flightTime+=STEP;vx*=.9998f;vy+=GRAVITY*STEP;x+=vx*STEP;y+=vy*STEP;
  for(Target t:targets)if(t.hp>0&&x+12>t.x&&x-12<t.x+t.w&&y+12>t.y&&y-12<t.y+t.h){
   hit(t);vx*=t.enemy?.84f:.68f;vy*=.88f;
  }
  if(enemyLeft()==0){flightOver();return;}
  if(y+12>FLOOR){y=FLOOR-12;vy=-vy*.35f;vx*=.7f;}
  if(x>400||x<-45||y<-500||flightTime>4.5||Math.abs(vx)+Math.abs(vy)<17)flightOver();
 }
 void stepPlatform(){
  if(invincible>0)invincible-=STEP;
  float target=move*175;
  vx+=(target-vx)*Math.min(1,STEP*18);
  x=Math.max(16,x+vx*STEP);
  float oldFeet=y+16;
  vy+=630*STEP;y+=vy*STEP;ground=false;
  if(vy>=0)for(Platform p:platforms)
   if(x+playerRadius()>p.x&&x-playerRadius()<p.x+p.w&&oldFeet<=p.y+.1f&&y+16>=p.y){
    y=p.y-16;vy=0;ground=true;
    if(x>p.x+16&&x<p.x+p.w-16&&p.x+20>checkpointX){checkpointX=p.x+20;checkpointY=y;}
    break;
   }
  for(Iterator<Bolt> it=bolts.iterator();it.hasNext();){
   Bolt bolt=it.next();bolt.x+=bolt.dir*340*STEP;bolt.life-=STEP;
   boolean hit=false;
   for(Prize p:prizes)if(!p.used&&p.type==ENEMY&&p.enemyKind!=TRAP&&Math.abs(bolt.x-enemyX(p))<19&&Math.abs(bolt.y-enemyY(p))<21){p.used=true;score+=30;hit=true;break;}
   if(hit||bolt.life<=0||bolt.x<0||bolt.x>goal+80)it.remove();
  }
  float feet=y+16,head=feet-playerHeight();
  for(Prize p:prizes)if(!p.used){
   float ex=enemyX(p),ey=enemyY(p);
   if(p.type==ENEMY){
    if(Math.abs(x-ex)>=24+(powerTier>0?2:0)||y<ey-24||y>ey+24+(powerTier>0?8:0))continue;
    if(p.enemyKind==TRAP){if(trapActive(p)&&invincible<=0){lose();if(finished)return;}continue;}
    if(invincible<=0){
     if(vy>25&&y<ey-10){p.used=true;score+=30;vy=-180;}
     else{lose();if(finished)return;}
    }
   }else if(Math.abs(x-p.x)<playerRadius()+14&&feet>=p.y-12&&head<=p.y+12){
    p.used=true;score+=p.type==COIN?25:75;
    if(p.type==PLUS||p.type==PRO){setPowerTier(Math.max(powerTier,p.type==PRO?2:1));invincible=1;}
   }
  }
  if(y>610){setPowerTier(0);lose();}
  if(x>=goal&&ground){score+=400;won=finished=true;}
  camera=Math.max(0,Math.min(goal-300,x-112));
 }
 long activeMs(){return (long)(elapsed*1000);}
}
