package com.peachice.whitedragon;

import java.util.*;

/** Deterministic local slingshot game. The same 2D rigid-body world powers touch and mouse play.
 * Fixed 240 Hz simulation, SAT box manifolds, exact circle/box contact, angular impulse + friction.
 * No economy or network access here. Score is emitted through the existing GameView listener. */
final class AngryDragonEngine {
 static final float WIDTH=840,HEIGHT=474,FLOOR=433,ANCHOR_X=112,ANCHOR_Y=365,GRAVITY=430,STEP=1f/240,MAX_PULL=92,LAUNCH_SCALE=8.25f;
 static final int BLOCK=0,ENEMY=1,PROJECTILE=2,TERRAIN=3;
 static final int WOOD=0,STONE=1,GLASS=2;
 static final int NORMAL=0,DASH=1,SPLIT=2,HEAVY=3;
 static final int LAST_STAGE=3;
 final long seed;
 int stage=1,theme,score,actions,collisions,kind=NORMAL,shots,enemyKills,blocksBroken;
 final int[] stock=new int[4];
 boolean flying,finished,won,powerUsed;
 float aimX=ANCHOR_X,aimY=ANCHOR_Y,elapsed,accum,flightTime,quietTime;
 float pulseX,pulseY,pulseTime;
 Body primary;
 int nextId;
 final List<Body> bodies=new ArrayList<>();
 final List<Impact> impacts=new ArrayList<>();
 private final List<Contact> contacts=new ArrayList<>();
 private final Map<Long,Float> lastImpact=new HashMap<>();
 static final class Body {
  final int id,type,kind;
  final boolean circle,fixed;
  final float w,h,r,mass,invMass,invI,maxHp;
  float x,y,angle,vx,vy,av,hp;
  boolean alive=true;
  Body(int id,int type,int kind,boolean circle,boolean fixed,float x,float y,float w,float h,float mass,float hp){
   this.id=id;this.type=type;this.kind=kind;this.circle=circle;this.fixed=fixed;
   this.x=x;this.y=y;this.w=w;this.h=h;this.r=circle?w*.5f:0;this.mass=mass;
   invMass=fixed?0:1/mass;float inertia=circle?mass*r*r*.5f:mass*(w*w+h*h)/12;
   invI=fixed?0:1/inertia;this.hp=this.maxHp=hp;
  }
  float speed(){return (float)Math.hypot(vx,vy);}
  float damageFraction(){return maxHp>0?Math.max(0,Math.min(1,hp/maxHp)):1;}
  float bound(){return circle?r:(float)Math.hypot(w,h)*.5f;}
 }
 static final class Impact {
  final float x,y,strength;final int kind;
  float age;
  Impact(float x,float y,float s,int kind){this.x=x;this.y=y;strength=s;this.kind=kind;}
 }
 static final class Point {
  final float x,y;
  Point(float x,float y){this.x=x;this.y=y;}
 }
 static final class Contact {
  final Body a,b;final float nx,ny,depth,px,py,kN,kT,normalTarget;
  final float rax,ray,rbx,rby;float normalImpulse,tangentImpulse;
  Contact(Body a,Body b,float nx,float ny,float depth,float px,float py){
   this.a=a;this.b=b;this.nx=nx;this.ny=ny;this.depth=depth;this.px=px;this.py=py;
   rax=px-a.x;ray=py-a.y;rbx=px-b.x;rby=py-b.y;
   float an=cross(rax,ray,nx,ny),bn=cross(rbx,rby,nx,ny);
   kN=a.invMass+b.invMass+an*an*a.invI+bn*bn*b.invI;
   float at=cross(rax,ray,-ny,nx),bt=cross(rbx,rby,-ny,nx);
   kT=a.invMass+b.invMass+at*at*a.invI+bt*bt*b.invI;
   float incoming=relative(nx,ny);
   normalTarget=incoming<-45?-incoming*restitution(a,b):0;
  }
  float relative(float tx,float ty){
   return (b.vx-b.av*rby-a.vx+a.av*ray)*tx+(b.vy+b.av*rbx-a.vy-a.av*rax)*ty;
  }
  void impulse(float ix,float iy){
   a.vx-=ix*a.invMass;a.vy-=iy*a.invMass;a.av-=cross(rax,ray,ix,iy)*a.invI;
   b.vx+=ix*b.invMass;b.vy+=iy*b.invMass;b.av+=cross(rbx,rby,ix,iy)*b.invI;
  }
  void solve(){
   if(kN<1e-8f)return;
   float prev=normalImpulse;normalImpulse=Math.max(0,normalImpulse+(normalTarget-relative(nx,ny))/kN);
   float j=normalImpulse-prev;impulse(j*nx,j*ny);
   if(kT<1e-8f)return;
   float limit=friction(a,b)*normalImpulse;prev=tangentImpulse;
   tangentImpulse=clamp(tangentImpulse-relative(-ny,nx)/kT,-limit,limit);
   j=tangentImpulse-prev;impulse(-ny*j,nx*j);
  }
  void correct(int points){
   float m=a.invMass+b.invMass;
   if(m<1e-8f)return;
   float correction=Math.min(3,Math.max(depth-.12f,0)*.48f)/(m*points);
   a.x-=nx*correction*a.invMass;a.y-=ny*correction*a.invMass;
   b.x+=nx*correction*b.invMass;b.y+=ny*correction*b.invMass;
  }
 }
 AngryDragonEngine(long seed){this.seed=seed;buildLevel();}
 static float clamp(float x,float lo,float hi){return Math.max(lo,Math.min(hi,x));}
 static float cross(float ax,float ay,float bx,float by){return ax*by-ay*bx;}
 static float dot(float ax,float ay,float bx,float by){return ax*bx+ay*by;}
 static float restitution(Body a,Body b){if(a.type==PROJECTILE||b.type==PROJECTILE)return .20f;if(a.type==ENEMY||b.type==ENEMY)return .08f;return .045f;}
 static float surfaceFriction(Body a){return a.type==TERRAIN?.85f:a.type==BLOCK?(a.kind==STONE?.84f:a.kind==WOOD?.64f:.32f):.50f;}
 static float friction(Body a,Body b){return (float)Math.sqrt(surfaceFriction(a)*surfaceFriction(b));}
 Body add(int type,int kind,boolean circle,boolean fixed,float x,float y,float w,float h,float mass,float hp){
  Body b=new Body(nextId++,type,kind,circle,fixed,x,y,w,h,mass,hp);bodies.add(b);return b;
 }
 Body block(int kind,float x,float y,float w,float h){
  float density=kind==STONE?2.9f:kind==WOOD?1.15f:.62f;
  float hp=kind==STONE?130:kind==WOOD?70:32;
  return add(BLOCK,kind,false,false,x,y,w,h,Math.max(.4f,w*h*density/1400),hp);
 }
 Body enemy(int kind,float x,float y){
  float r=kind==1?15:kind==2?23:kind==3?20:19;
  float hp=kind==1?31:kind==2?105:kind==3?83:48;
  return add(ENEMY,kind,true,false,x,y,r*2,r*2,(kind==2?1.7f:.8f)+r*.025f,hp);
 }
 Body terrain(float x,float top,float w,float h){return add(TERRAIN,0,false,true,x,top+h*.5f,w,h,1,0);}
 Body projectile(int type,float x,float y,float r,float vx,float vy){
  float mass=(type==HEAVY?5.6f:type==SPLIT?1.7f:2.6f)*(r*r/(18*18));
  Body p=add(PROJECTILE,type,true,false,x,y,r*2,r*2,mass,0);p.vx=vx;p.vy=vy;return p;
 }
 private static float radiusFor(int kind){return kind==HEAVY?23:kind==DASH?17:kind==SPLIT?18:19;}
 void buildLevel(){
  bodies.clear();contacts.clear();lastImpact.clear();impacts.clear();nextId=0;primary=null;
  // Each level is reproducible independently, including terrain and block materials.
  Random r=new Random(seed^(0x9e3779b97f4a7c15L*stage));
  theme=r.nextInt(3);
  terrain(WIDTH/2,FLOOR,WIDTH+200,100);
  float a=495+r.nextInt(40),b=704+r.nextInt(28);
  float aTop=FLOOR-(theme==1?42:theme==2?20:0);
  float bTop=FLOOR-(theme==2?48:theme==0?22:0);
  if(aTop<FLOOR)terrain(a,aTop,152,FLOOR-aTop);
  if(bTop<FLOOR)terrain(b,bTop,148,FLOOR-bTop);
  int left=stage==1?WOOD:r.nextInt(3),right=stage==1?GLASS:r.nextInt(2),roof=r.nextInt(3);
  int form=r.nextInt(3);
  float span=82+r.nextInt(13),height=74+r.nextInt(15);
  int ak=stage==3?3:0, topKind=stage==2?2:1;
  if(form==2){
   // Staggered courtyard: stable low plinth with a tower offset from an exposed target.
   block(STONE,a-34,aTop-17,46,34);
   block(WOOD,a-34,aTop-45,34,22);
   block(right,a+33,aTop-29,49,58);
   block(roof,a+33,aTop-66,55,16);
   Body e=enemy(ak,a-33,aTop-56-19);e.y=aTop-56-e.r;
   Body top=enemy(topKind,a+33,aTop-74-15);top.y=aTop-74-top.r;
  }else{
   // Open bridge or two-storey fort, built from genuine independently moving blocks.
   block(left,a-span*.5f,aTop-height*.5f,19,height);
   block(right,a+span*.5f,aTop-height*.5f,19,height);
   block(roof,a,aTop-height-9,span+33,18);
   Body e=enemy(ak,a,aTop-19);e.y=aTop-e.r;
   float upper=aTop-height-18;
   if(form==1){
    float upHeight=31+r.nextInt(11);
    block(WOOD,a-26,upper-upHeight*.5f,22,upHeight);
    block(GLASS,a+26,upper-upHeight*.5f,22,upHeight);
    block(WOOD,a,upper-upHeight-8,82,16);
    upper-=upHeight+16;
   }else if(stage>=2){
    block(WOOD,a-35,upper-10,29,20);
   }
   Body top=enemy(topKind,a+(form==0&&stage>=2?13:r.nextInt(9)-4),upper-15);top.y=upper-top.r;
  }
  float sideHeight=35+r.nextInt(15);
  if(r.nextBoolean()||stage==1){
   block(stage==1?WOOD:STONE,b-28,bTop-sideHeight*.5f,18,sideHeight);
   block(GLASS,b+31,bTop-sideHeight*.5f,19,sideHeight);
   block(stage==3?WOOD:GLASS,b,bTop-sideHeight-8,90,16);
   if(stage>=2){Body inside=enemy(stage==3?2:1,b,bTop-17);inside.y=bTop-inside.r;}
   Body rightTop=enemy(stage>=3?3:0,b+(r.nextInt(15)-7),bTop-sideHeight-16-20);
   rightTop.y=bTop-sideHeight-16-rightTop.r;
  }else{
   // Two detached stepped platforms, each with different shielding.
   block(WOOD,b-38,bTop-16,48,32);
   block(GLASS,b+36,bTop-32,47,64);
   block(STONE,b+36,bTop-72,56,16);
   Body lower=enemy(stage==3?2:1,b-38,bTop-50);lower.y=bTop-32-lower.r;
   Body upper=enemy(stage==3?3:0,b+36,bTop-80-19);upper.y=bTop-80-upper.r;
  }
  stock[NORMAL]=2;stock[DASH]=2;stock[SPLIT]=stage>=2?2:1;stock[HEAVY]=stage>=2?2:1;
  shots=0;for(int n:stock)shots+=n;
  kind=NORMAL;aimX=ANCHOR_X;aimY=ANCHOR_Y;
  flying=powerUsed=false;flightTime=quietTime=0;pulseTime=0;accum=0;
 }
 boolean select(int k){
  if(flying||finished||k<0||k>=stock.length||stock[k]<=0)return false;
  kind=k;cancelAim();return true;
 }
 void cancelAim(){aimX=ANCHOR_X;aimY=ANCHOR_Y;}
 void aim(float x,float y){
  if(finished||flying)return;
  float dx=Math.min(0,x-ANCHOR_X),dy=y-ANCHOR_Y;
  float n=(float)Math.hypot(dx,dy);if(n>MAX_PULL){dx*=MAX_PULL/n;dy*=MAX_PULL/n;}
  aimX=ANCHOR_X+dx;aimY=ANCHOR_Y+dy;
 }
 float aimVX(){return (ANCHOR_X-aimX)*LAUNCH_SCALE;}
 float aimVY(){return (ANCHOR_Y-aimY)*LAUNCH_SCALE;}
 Point trajectory(float t){return new Point(aimX+aimVX()*t,aimY+aimVY()*t+.5f*GRAVITY*t*t);}
 boolean launch(){
  if(finished||flying||stock[kind]<=0||Math.hypot(ANCHOR_X-aimX,ANCHOR_Y-aimY)<10||aimVX()<35)return false;
  primary=projectile(kind,aimX,aimY,radiusFor(kind),aimVX(),aimVY());
  stock[kind]--;shots--;actions++;flying=true;powerUsed=false;flightTime=quietTime=0;return true;
 }
 boolean power(){
  if(!flying||powerUsed||finished||primary==null||!primary.alive)return false;
  Body p=primary;powerUsed=true;pulseX=p.x;pulseY=p.y;pulseTime=.48f;
  if(kind==DASH){float speed=Math.max(150,p.speed());float gain=Math.min(320,speed*.70f);p.vx+=p.vx/speed*gain;p.vy+=p.vy/speed*gain;if(p.vx<210)p.vx=210;}
  else if(kind==SPLIT){
   float speed=Math.max(150,p.speed());float heading=(float)Math.atan2(p.vy,p.vx);
   float r=12.5f;float nx=(float)-Math.sin(heading),ny=(float)Math.cos(heading);
   for(int s=-1;s<=1;s+=2){
    float h=heading+s*.24f;projectile(SPLIT,p.x+s*nx*(p.r+r+2),p.y+s*ny*(p.r+r+2),r,(float)Math.cos(h)*speed*.96f,(float)Math.sin(h)*speed*.96f);
   }
   p.vx*=.94f;p.vy*=.94f;
  }else if(kind==HEAVY){
   float range=107;
   for(Body b:bodies)if(b.alive&&!b.fixed&&b.type!=PROJECTILE){
    float dx=b.x-p.x,dy=b.y-p.y,d=(float)Math.hypot(dx,dy);
    if(d>range+b.bound())continue;
    float n=Math.max(1,d),strength=clamp(1-(d-b.bound()*.5f)/range,0,1);
    float j=330*strength/Math.max(.7f,b.mass);
    b.vx+=dx/n*j;b.vy+=dy/n*j-38*strength;b.av+=cross(dx/n,dy/n,1,-.7f)*strength*2.4f;
    damage(b,52*strength);
   }
   p.vx*=.72f;p.vy*=.72f;
  }else{p.vx*=1.10f;p.vy-=90;}
  return true;
 }
 int enemyLeft(){int n=0;for(Body b:bodies)if(b.alive&&b.type==ENEMY)n++;return n;}
 long activeMs(){return (long)(elapsed*1000);}
 private void damage(Body b,float amount){
  if(!b.alive||b.fixed||b.type==PROJECTILE||amount<=0)return;
  b.hp-=amount;
  if(b.hp<=0){b.alive=false;if(b.type==ENEMY){score+=100+b.kind*20;enemyKills++;}else{score+=b.kind==STONE?22:b.kind==WOOD?15:12;blocksBroken++;}
   impacts.add(new Impact(b.x,b.y,1,b.kind));
  }
 }
 private void impact(Contact c){
  float incoming=-c.relative(c.nx,c.ny);if(incoming<42||c.kN<1e-8f)return;
  long key=((long)Math.min(c.a.id,c.b.id)<<32)|(Math.max(c.a.id,c.b.id)&0xffffffffL);
  Float time=lastImpact.get(key);if(time!=null&&elapsed-time<.19f)return;
  // A high closing speed plus effective mass, not contact-count, causes damage.
  float strength=incoming*(float)Math.sqrt(1/c.kN);if(strength<43)return;
  lastImpact.put(key,elapsed);collisions++;
  damageFrom(c.a,strength);damageFrom(c.b,strength);
  if(impacts.size()<80)impacts.add(new Impact(c.px,c.py,clamp(strength/300,.2f,1),c.a.kind));
 }
 private void damageFrom(Body b,float strength){
  if(b.type==PROJECTILE||b.fixed)return;
  float threshold=b.type==ENEMY?(b.kind==2?51:42):b.kind==STONE?94:b.kind==WOOD?52:28;
  float ratio=b.type==ENEMY?.64f:b.kind==STONE?.33f:b.kind==WOOD?.58f:.94f;
  damage(b,Math.max(0,strength-threshold)*ratio);
 }
 void advance(float seconds){
  if(finished)return;
  accum+=clamp(seconds,0,.125f);
  while(accum+1e-8f>=STEP&&!finished){accum-=STEP;elapsed+=STEP;
   if(flying){flightTime+=STEP;simulate();if(flightTime>6.8f||quietTime>.82f)flightOver();}
   if(pulseTime>0)pulseTime=Math.max(0,pulseTime-STEP);
   for(int j=impacts.size()-1;j>=0;j--){Impact p=impacts.get(j);p.age+=STEP;if(p.age>.52f)impacts.remove(j);}
  }
 }
 /** Also used by deterministic test fixtures to verify resting and falling stacks. */
 void simulate(){
  for(Body b:bodies)if(b.alive&&!b.fixed){
   b.vy+=GRAVITY*STEP;b.vx*=.9993f;b.vy*=.9998f;b.av*=.9975f;
   b.vx=clamp(b.vx,-1100,1100);b.vy=clamp(b.vy,-1100,1100);b.av=clamp(b.av,-14,14);
   b.x+=b.vx*STEP;b.y+=b.vy*STEP;b.angle+=b.av*STEP;
   if(b.angle>Math.PI*2)b.angle-=(float)Math.PI*2;if(b.angle<-Math.PI*2)b.angle+=(float)Math.PI*2;
   if(b.x<-160||b.x>WIDTH+150||b.y>HEIGHT+160||b.y<-900){
    if(b.type==ENEMY||b.type==BLOCK)damage(b,b.maxHp+1);else b.alive=false;
   }
  }
  contacts.clear();
  for(int i=0;i<bodies.size();i++){
   Body a=bodies.get(i);if(!a.alive)continue;
   for(int j=i+1;j<bodies.size();j++){
    Body b=bodies.get(j);if(!b.alive||a.fixed&&b.fixed)continue;
    float d=a.bound()+b.bound();if(Math.abs(a.x-b.x)>d||Math.abs(a.y-b.y)>d)continue;
    int from=contacts.size();
    collide(a,b,contacts);
    if(contacts.size()==from)continue;
    Contact strongest=contacts.get(from);
    for(int k=from+1;k<contacts.size();k++)if(contacts.get(k).relative(contacts.get(k).nx,contacts.get(k).ny)<strongest.relative(strongest.nx,strongest.ny))strongest=contacts.get(k);
    impact(strongest);
   }
  }
  // An object shattered by this impact still absorbs its collision impulse; do not let the bird tunnel through broken material.
  for(int k=0;k<9;k++)for(Contact c:contacts)c.solve();
  for(int i=0;i<contacts.size();){
   Contact c=contacts.get(i);int j=i+1;while(j<contacts.size()&&contacts.get(j).a==c.a&&contacts.get(j).b==c.b)j++;
   if(c.a.alive&&c.b.alive)for(int k=i;k<j;k++)contacts.get(k).correct(j-i);
   i=j;
  }
  float worst=0;boolean liveShot=false;
  for(Body b:bodies)if(b.alive&&!b.fixed){
   if(b.type==PROJECTILE)liveShot=true;
   worst=Math.max(worst,b.speed()+Math.abs(b.av)*Math.min(30,b.bound()));
  }
  if(flightTime>1.15f&&(!liveShot||worst<21)&&worst<37)quietTime+=STEP;else quietTime=0;
 }
 void flightOver(){
  // Remaining structures do not get free damage after the shot ends.
  for(int i=bodies.size()-1;i>=0;i--)if(bodies.get(i).type==PROJECTILE||!bodies.get(i).alive)bodies.remove(i);
  for(Body b:bodies)if(!b.fixed){b.vx=b.vy=b.av=0;}
  primary=null;flying=false;cancelAim();quietTime=0;pulseTime=0;
  if(enemyLeft()==0){
   score+=180+shots*20;
   if(stage>=LAST_STAGE){finished=won=true;return;}
   stage++;buildLevel();return;
  }
  if(shots<=0){finished=true;return;}
  for(int i=1;i<=4;i++){int k=(kind+i)%4;if(stock[k]>0){kind=k;break;}}
 }
 /** Contacts generated from exact circle geometry or the convex intersection of two rectangles. */
 static void collide(Body a,Body b,List<Contact> out){
  if(a.circle&&b.circle){float dx=b.x-a.x,dy=b.y-a.y,d=(float)Math.hypot(dx,dy),sum=a.r+b.r;if(d>=sum)return;
   float nx=d<1e-5f?1:dx/d,ny=d<1e-5f?0:dy/d;float depth=sum-d;
   out.add(new Contact(a,b,nx,ny,depth,a.x+nx*(a.r-depth*.5f),a.y+ny*(a.r-depth*.5f)));return;}
  if(a.circle||b.circle){circleBox(a,b,out);return;}
  float ac=(float)Math.cos(a.angle),as=(float)Math.sin(a.angle),bc=(float)Math.cos(b.angle),bs=(float)Math.sin(b.angle);
  float[][] axes={{ac,as},{-as,ac},{bc,bs},{-bs,bc}};
  float dx=b.x-a.x,dy=b.y-a.y,depth=Float.MAX_VALUE,nx=0,ny=0;
  for(float[] axis:axes){float u=axis[0],v=axis[1];
   float ra=Math.abs(dot(ac,as,u,v))*a.w*.5f+Math.abs(dot(-as,ac,u,v))*a.h*.5f;
   float rb=Math.abs(dot(bc,bs,u,v))*b.w*.5f+Math.abs(dot(-bs,bc,u,v))*b.h*.5f;
   float dist=dot(dx,dy,u,v),over=ra+rb-Math.abs(dist);if(over<=0)return;
   if(over<depth){depth=over;float sign=dist<0?-1:1;nx=u*sign;ny=v*sign;}
  }
  // Clip the first polygon against the four oriented edges of the second. Two
  // extreme tangent points form a stable manifold for stacking and levering.
  List<Point> poly=new ArrayList<>(Arrays.asList(corners(a)));
  Point[] q=corners(b);
  for(int i=0;i<4&&!poly.isEmpty();i++){
   Point s=q[i],e=q[(i+1)%4];List<Point> next=new ArrayList<>();
   Point last=poly.get(poly.size()-1);float fl=edge(s,e,last);
   for(Point p:poly){
    float f=edge(s,e,p);boolean inside=f>=-.001f,was=fl>=-.001f;
    if(inside!=was){float u=fl/(fl-f);next.add(new Point(last.x+(p.x-last.x)*u,last.y+(p.y-last.y)*u));}
    if(inside)next.add(p);last=p;fl=f;
   }
   poly=next;
  }
  if(poly.isEmpty()){out.add(new Contact(a,b,nx,ny,depth,(a.x+b.x)*.5f,(a.y+b.y)*.5f));return;}
  float tx=-ny,ty=nx,lo=Float.MAX_VALUE,hi=-Float.MAX_VALUE,nlo=Float.MAX_VALUE,nhi=-Float.MAX_VALUE;
  for(Point p:poly){float t=dot(p.x,p.y,tx,ty),n=dot(p.x,p.y,nx,ny);lo=Math.min(lo,t);hi=Math.max(hi,t);nlo=Math.min(nlo,n);nhi=Math.max(nhi,n);}
  float n=(nlo+nhi)*.5f;
  if(hi-lo<2){float m=(hi+lo)*.5f;out.add(new Contact(a,b,nx,ny,depth,tx*m+nx*n,ty*m+ny*n));}
  else{out.add(new Contact(a,b,nx,ny,depth,tx*lo+nx*n,ty*lo+ny*n));out.add(new Contact(a,b,nx,ny,depth,tx*hi+nx*n,ty*hi+ny*n));}
 }
 private static float edge(Point s,Point e,Point p){return cross(e.x-s.x,e.y-s.y,p.x-s.x,p.y-s.y);}
 private static Point[] corners(Body b){
  float c=(float)Math.cos(b.angle),s=(float)Math.sin(b.angle),w=b.w*.5f,h=b.h*.5f;
  return new Point[]{new Point(b.x-w*c+h*s,b.y-w*s-h*c),new Point(b.x+w*c+h*s,b.y+w*s-h*c),new Point(b.x+w*c-h*s,b.y+w*s+h*c),new Point(b.x-w*c-h*s,b.y-w*s+h*c)};
 }
 private static void circleBox(Body a,Body b,List<Contact> out){
  Body c=a.circle?a:b,q=a.circle?b:a;float cos=(float)Math.cos(q.angle),sin=(float)Math.sin(q.angle);
  float dx=c.x-q.x,dy=c.y-q.y,lx=dx*cos+dy*sin,ly=-dx*sin+dy*cos;
  float px=clamp(lx,-q.w*.5f,q.w*.5f),py=clamp(ly,-q.h*.5f,q.h*.5f);
  float vx=lx-px,vy=ly-py,dist=(float)Math.hypot(vx,vy),depth;
  if(dist>c.r)return;
  float nx,ny;
  if(dist<.0001f){
   float xGap=q.w*.5f-Math.abs(lx),yGap=q.h*.5f-Math.abs(ly);
   if(xGap<yGap){nx=lx<0?-1:1;ny=0;px=nx*q.w*.5f;depth=xGap+c.r;}
   else{nx=0;ny=ly<0?-1:1;py=ny*q.h*.5f;depth=yGap+c.r;}
  }else{nx=vx/dist;ny=vy/dist;depth=c.r-dist;}
  float wx=nx*cos-ny*sin,wy=nx*sin+ny*cos;
  // above normal points box->circle, orient from a->b.
  float sx=q.x+px*cos-py*sin,sy=q.y+px*sin+py*cos,sign=a.circle?-1:1;
  out.add(new Contact(a,b,wx*sign,wy*sign,depth,sx,sy));
 }
}
