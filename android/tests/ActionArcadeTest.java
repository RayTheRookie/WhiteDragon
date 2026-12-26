package com.peachice.whitedragon;
public final class ActionArcadeTest {
 static void check(boolean pass,String msg){if(!pass)throw new AssertionError(msg);}
 public static void main(String[] a){
  for(int i=0;i<100;i++){
   ActionArcadeEngine g=new ActionArcadeEngine(6,i);
   check(g.enemyLeft()==3,"starting targets");
   g.aim(-200,590);check(Math.hypot(g.aimX-g.x,g.aimY-g.y)<=88.001,"aim limit");
   check(g.launch()&&g.actions==1,"launch");
   g.power();float speed=g.vx;g.power();check(g.vx==speed,"one power");
   for(int k=0;k<600;k++)g.advance(1f/120);
   check(!g.flying,"shot timeout");
   ActionArcadeEngine p=new ActionArcadeEngine(7,i);
   float end=0;
   for(ActionArcadeEngine.Platform platform:p.platforms){
    check(platform.x-end<=64,"gap bounded");check(platform.w>=160,"landing width");end=platform.x+platform.w;
   }
   check(p.jump()&&!p.jump(),"no air jumps");
   p.move(1);for(int k=0;k<120;k++)p.advance(1f/120);
   check(p.x>120,"real movement");
  }
  int slingWins=0,platformWins=0;
  for(int seed=0;seed<20;seed++){
   ActionArcadeEngine g=new ActionArcadeEngine(6,seed);
   while(!g.finished){
    int best=-1,bp=-1;float bx=0,by=0;
    for(int x=0;x<=55;x+=6)for(int y=420;y<=550;y+=5)for(int power=-1;power<=160;power+=81){
     ActionArcadeEngine sim=copy(g);shoot(sim,x,y,power);
     if(sim.score>best){best=sim.score;bx=x;by=y;bp=power;}
    }
    shoot(g,bx,by,bp);
   }
   if(g.won)slingWins++;
  }
  for(int seed=0;seed<50;seed++){
   ActionArcadeEngine g=new ActionArcadeEngine(7,seed);
   for(int tick=0;tick<120*100&&!g.finished;tick++){
    g.move(1);
    if(g.ground)for(ActionArcadeEngine.Platform q:g.platforms)if(g.x>=q.x-10&&g.x<q.x+q.w+10){
     if(g.x>q.x+q.w-50)g.jump();
     for(ActionArcadeEngine.Prize p:g.prizes)if(p.type==2&&!p.used&&p.x>g.x&&p.x-g.x<35)g.jump();
    }
    g.advance(1f/120);
   }
   if(g.won)platformWins++;
  }
  check(slingWins==20,"sling scripted completion");
  check(platformWins>=45,"platform simple pilot completion");
  System.out.println("ActionArcadeTest: 100 procedural seeds; sling pilot "+slingWins+"/20; platform pilot "+platformWins+"/50");
 }
 static ActionArcadeEngine copy(ActionArcadeEngine a){
  ActionArcadeEngine b=new ActionArcadeEngine(6,0);b.targets.clear();
  for(ActionArcadeEngine.Target t:a.targets)b.targets.add(new ActionArcadeEngine.Target(t.x,t.y,t.w,t.h,t.hp,t.enemy));
  b.shots=a.shots;b.stage=3;b.kind=a.kind;return b;
 }
 static void shoot(ActionArcadeEngine g,float x,float y,int powerStep){
  g.aim(x,y);g.launch();int k=0;while(g.flying&&k<580){if(k==powerStep)g.power();g.advance(1f/120);k++;}
 }
}
