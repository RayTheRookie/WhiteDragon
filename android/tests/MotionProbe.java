package com.peachice.whitedragon;
public class MotionProbe {
 static float X=360,Y=600;
 static void run(boolean edge, int duration,boolean corner, boolean recovery){
    DragonPhysics p=new DragonPhysics(4); MotionPriority m=new MotionPriority();
    p.start(corner?X:120,Y);
    if(edge){
      p.hide(-1);for(int i=0;i<240;i++)p.step(1/60f,X,Y,0,9.8f,0,true,false,0);
      if(p.state!=DragonPhysics.PEEK)throw new RuntimeException();
    }
    long roll=-1,dizzy=-1; int flip=0;float last=0,gyro=0;
    int changes=0; boolean asleep=true;
    for(int i=0;i<420;i++){
       long now=i*1000/60;
       float gx=corner?-6.8f:0,gy=corner?7:9.8f;
       if(now<duration&&i%6==0)m.signal(now,1);
       gyro+=.25f*((corner&&now<duration?(i/15%2==0?3.5f:-3.5f):0)-gyro);
       m.prepareFrame(now,p,!p.resting());boolean real=m.active(now,true,gx,gy,p.x,p.y,X,Y);
       if(MotionPriority.preempt(real,false,false,p.resting())&&asleep){asleep=false;if(edge)m.wakeEdge(now,p,X,Y);}
       if(recovery&&!p.resting()&&Math.abs(gx)<1.8f&&gy>-1.8f)recovery=false;
       p.guardPassiveRoll(recovery);
       float a=p.angle; int s=p.state;
       p.step(1/60f,X,Y,gx,gy,gyro,true,false,m.shakeRoll(now));
       if(s!=p.state)changes++;
       if(p.state==DragonPhysics.ROLL){
          if(roll<0)roll=now;
          float delta=p.angle-a;
          if(last*delta<0)flip++;last=delta;
       }
       if(p.state==DragonPhysics.DIZZY){dizzy=now;break;}
    }
    System.out.printf("edge=%s corner=%s recovery=%s signal=%d awake=%s firstRoll=%d dizzy=%d reversals=%d changes=%d%n",edge,corner,recovery,duration,!asleep,roll,dizzy,flip,changes);
 }
 public static void main(String[]args){
   for(int ms:new int[]{500,1000,3000,6000}){run(false,ms,false,false);run(true,ms,false,false);}
   run(false,6000,true,false);run(false,6000,true,true);
 }
}
