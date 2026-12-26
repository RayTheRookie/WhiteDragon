package com.peachice.whitedragon;
import java.util.Random;
public final class DragonV2Test {
 static void require(boolean b,String m){if(!b)throw new AssertionError(m);}
 public static void main(String[] args){
  DragonPhysics p=new DragonPhysics();p.start(120,470);
  require(p.y==470&&p.state==DragonPhysics.IDLE,"spawn at floor");
  for(int i=0;i<180;i++)p.step(.016f,500,470,-2.5f,0,true,false);
  require(p.state==DragonPhysics.WALK&&p.x>120&&p.y==470,"small tilt walk");
  p.start(100,470);for(int i=0;i<90;i++)p.step(.016f,500,470,-5,0,true,false);
  require(p.state==DragonPhysics.RUN&&p.x>180,"moderate tilt run");
  p.start(0,470);boolean rolled=false,rested=false;
  for(int i=0;i<2000;i++){p.step(.016f,500,470,i/70%2==0?-9:9,1,true,false);
    rolled|=p.state==DragonPhysics.ROLL;if(p.state==DragonPhysics.DIZZY)break;}
  require(rolled&&p.state==DragonPhysics.DIZZY,"repeated rolls cause dizziness");
  for(int i=0;i<1500;i++){p.step(.016f,500,470,0,0,false,false);if(p.state==DragonPhysics.REST){rested=true;break;}}
  require(rested,"settled dizziness then rest");for(int i=0;i<1300;i++)p.step(.016f,500,470,0,0,true,false);
  require(p.state==DragonPhysics.IDLE,"rest completes");
  p.start(250,470);p.lift(220,80,500,470);p.release(500,470,14);
  require(p.state==DragonPhysics.FALL,"drop after drag");boolean landed=false;
  for(int i=0;i<150;i++){p.step(.016f,500,470,0,0,true,false);landed|=p.state==DragonPhysics.LAND;}
  require(landed&&p.y==470&&p.state==DragonPhysics.IDLE,"fall, landing and floor");
  p.lift(0,150,500,470);p.release(500,470,14);for(int i=0;i<130;i++)p.step(.016f,500,470,0,0,true,false);require(p.state==DragonPhysics.PEEK&&p.side==-1,"left hiding");
  require(!p.tapPeek(500,470)&&p.peekTalked&&p.state==DragonPhysics.PEEK,"first tap talks");
  for(int i=0;i<120;i++)p.step(.016f,500,470,9,1,true,false);
  require(p.state==DragonPhysics.PEEK,"peek not moved by tilt");
  require(p.tapPeek(500,470)&&p.state==DragonPhysics.PEEK_EXIT,"second separate tap emerges");
  for(int i=0;i<160;i++)p.step(.016f,500,470,0,0,true,false);
  require(p.state==DragonPhysics.IDLE&&p.y==470&&p.x>0,"jump returns to floor");
  p.lift(500,250,500,470);p.release(500,470,14);for(int i=0;i<130;i++)p.step(.016f,500,470,0,0,true,false);require(p.side==1&&p.state==DragonPhysics.PEEK,"right hiding");
  Random r=new Random(1234);for(int i=0;i<100000;i++){
   float mx=50+r.nextFloat()*1000,my=50+r.nextFloat()*1500;
   if(i%140==0){p.lift(r.nextFloat()*mx,r.nextFloat()*my,mx,my);p.release(mx,my,10);}
   if(i%333==0&&p.state==DragonPhysics.PEEK){p.tapPeek(mx,my);p.tapPeek(mx,my);}
   p.step(.001f+r.nextFloat()*.049f,mx,my,r.nextFloat()*20-10,r.nextFloat()*8-4,true,false);
   require(Float.isFinite(p.x)&&Float.isFinite(p.y)&&p.x>=0&&p.x<=mx&&p.y>=0&&p.y<=my,"bounded world");
  }
  // Regression: a visible stagger -> clipped retreat -> hidden -> peek hold -> emerge -> hop.
  for(int side:new int[]{-1,1}){
    p.start(side<0?100:400,470);p.rest(18);
    float previousX=p.x,lastReveal=1;boolean approach=false,enter=false,hidden=false,exit=false,peekHold=false,hop=false;
    for(int i=0;i<3000;i++){
      p.step(.016f,500,470,0,0,false,false);
      require(p.reveal>=0&&p.reveal<=1,"reveal bounded");
      if(p.state==DragonPhysics.REST_APPROACH){approach=true;require(side<0?p.x<=previousX+.01:p.x>=previousX-.01,"approach nearest edge");}
      if(p.state==DragonPhysics.REST_ENTER){enter=true;require(approach&&p.reveal<=lastReveal+.001&&Math.abs(p.x-(side<0?0:500))<.01,"retreat clipped at edge");}
      if(p.state==DragonPhysics.REST){hidden=true;require(enter&&p.reveal==0,"only hidden after sliding out");}
      if(p.state==DragonPhysics.REST_EXIT){exit=true;require(hidden&&p.reveal>=lastReveal-.001,"reveal smoothly");if(Math.abs(p.reveal-.46f)<.001)peekHold=true;}
      if(p.state==DragonPhysics.REST_HOP){hop=true;require(exit&&peekHold&&p.reveal==1,"peek before jumping");}
      if(hop&&p.state==DragonPhysics.LAND){require(p.y==470&&(side<0?p.x>0:p.x<500),"hop inward and land");break;}
      previousX=p.x;lastReveal=p.reveal;
    }
    require(approach&&enter&&hidden&&exit&&peekHold&&hop&&p.state==DragonPhysics.LAND,"all retreat stages complete");
  }
  // Regular hiding must approach and clip away, then wait for two separate taps.
  p.start(300,470);p.hide(-1);boolean movingToEdge=false,clipAway=false;
  for(int i=0;i<130;i++){p.step(.016f,500,470,0,0,true,false);movingToEdge|=p.state==DragonPhysics.PEEK_APPROACH;clipAway|=p.state==DragonPhysics.PEEK_ENTER;}
  require(movingToEdge&&clipAway&&p.state==DragonPhysics.PEEK&&p.side==-1,"manual edge approach/retreat");
  require(!p.tapPeek(500,470)&&p.peekTalked,"manual first tap");
  require(p.tapPeek(500,470)&&p.state==DragonPhysics.PEEK_EXIT,"manual second tap enters smooth exit");
  float f0=p.reveal;for(int i=0;i<15;i++)p.step(.016f,500,470,0,0,true,false);
  require(p.reveal>f0&&p.reveal<1,"manual exit increases visible width");
  for(int i=0;i<150;i++)p.step(.016f,500,470,0,0,true,false);
  require(p.state==DragonPhysics.IDLE&&p.x>0&&p.y==470,"manual exit hops inside");
  // Full-screen gravity: upward and diagonal tilt leave the floor; downward rolls return.
  p.start(250,600);float y0=p.y;boolean upward=false;
  for(int i=0;i<75;i++){p.step(.016f,500,600,0,-9.5f,0,true,false);upward|=p.state==DragonPhysics.ROLL;}
  require(upward&&p.y<y0-180&&p.x==250,"vertical uphill rolling");
  float oldX=p.x,oldY=p.y;
  for(int i=0;i<35;i++)p.step(.016f,500,600,-7,-7,0,true,false);
  require(p.x>oldX+30&&p.y<oldY-30,"diagonal rolling");
  p.start(250,600);for(int i=0;i<250;i++)p.step(.016f,500,600,0,-9.8f,0,true,false);
  require(p.y==0&&(p.state==DragonPhysics.IDLE||p.state==DragonPhysics.ROLL),"top edge remains still until tilt direction changes");
  p.start(250,600);for(int i=0;i<240;i++)p.step(.016f,500,600,0,9.8f,0,true,false);
  require(p.y==600&&p.state==DragonPhysics.IDLE&&p.rollTurns==0,"vertical gravity blocked at floor without fake rolling");
  p.start(250,600);for(int i=0;i<70;i++)p.step(.016f,500,600,0,-9,0,true,false);
  for(int i=0;i<120;i++)p.step(.016f,500,600,0,9,0,true,false);
  require(p.y==600,"downward rolling reaches floor");
  CareModel penalty=new CareModel();penalty.affection=10;penalty.failedEscape();require(penalty.affection==7&&penalty.health==81&&penalty.fullness==20&&penalty.mood==63,"game penalty exactly bounded");
  CareModel c=new CareModel();long now=1_000_000_000L;
  require(CareModel.scaleLegacyToken(123,CareModel.MAX_TOKEN)==123000&&CareModel.scaleLegacyToken(60,CareModel.DAILY_TOKEN_CAP)==60000,"legacy units conversion");
  require(CareModel.scaleLegacyToken(Integer.MAX_VALUE,CareModel.MAX_TOKEN)==CareModel.MAX_TOKEN&&CareModel.scaleLegacyToken(-1,CareModel.MAX_TOKEN)==0,"legacy overflow and bounds");
  require(CareModel.rewardPercent(30000)==50&&CareModel.rewardPercent(60000)==100,"daily progress");
  require(CareModel.tokenLabel(1000).equals("1,000"),"token format");
  require(c.coins==15000,"starter coins");c.award(30000,1);c.award(30000,1);require(c.coins==16000&&c.useMillis==60000,"one minute reward");
  for(int i=0;i<200;i++)c.award(60000,1);require(c.earnedToday==60000&&c.coins==75000,"daily cap");
  c.award(60000,2);require(c.coins==76000&&c.earnedToday==1000,"day reset");
  int before=c.affection;require(c.interact(now)&&!c.interact(now+1)&&c.affection==before+1,"pat cooldown");
  int health=c.health,coins=c.coins;require(c.feed(0,false,now)==1&&c.coins==coins-3000&&c.health>health,"shop, healing");
  c.fullness=98;health=c.health;coins=c.coins;
  require(c.feed(2,false,now)==2&&c.coins==coins&&c.health==health,"overfeed warning no spend");
  require(c.feed(2,true,now)==3&&c.coins==coins-CareModel.PRICE[2]&&c.health==health-12&&c.plumpUntil>now&&c.moodUntil>now,"forced overfeed");
  require(c.feed(0,true,now+1)==4,"rest won't feed again");c.digest(now+3600000);require(c.fullness<100,"digestion");
  c.coins=0;c.fullness=50;require(c.feed(0,false,now+3600000)==0&&c.coins==0,"insufficient funds");
  CareModel learn=new CareModel();long t0=1_000_000_000L;learn.fullness=85;
  require(learn.activityTick(CareModel.READ,1000,t0)&&learn.knowledge==0,"no lump-sum read reward");
  for(int i=1;i<30;i++)require(learn.activityTick(CareModel.READ,1000,t0+i*1000),"read tick");
  require(learn.knowledge==1&&learn.readMillis==30000&&learn.energy==89,"thirty seconds knowledge");
  int preHealth=learn.health;
  for(int i=0;i<90;i++)require(learn.activityTick(CareModel.WALK,1000,t0+31000+i*1000),"walk tick");
  require(learn.fitness==3&&learn.health==preHealth+1,"walk by duration");
  for(int i=0;i<72;i++)require(learn.activityTick(CareModel.TRAIN,1000,t0+122000+i*1000),"training tick");
  require(learn.fitness==6&&learn.health==preHealth+2&&learn.trainMillis==72000,"training by duration");
  require(!learn.activityTick(CareModel.READ,3000,t0+195000),"reject long dt");
  learn.energy=5;require(learn.expression()==1&&learn.activityCheck(CareModel.TRAIN,t0+196000)==1,"low energy mood and exercise gate");
  require(!learn.activityTick(CareModel.NAP,1000,t0+196000)&&learn.energy==5,"no instant nap bonus");
  require(learn.sleepTick(4999)==0&&learn.energy==5,"sleep accrues duration");
  require(learn.sleepTick(1)==1&&learn.energy==6,"five second sleep reward");
  for(int i=0;i<14;i++)learn.sleepTick(5000);
  require(learn.energy==20&&learn.sleepMillis==75000,"longer sleep gradual recovery");
  CareModel gamer=new CareModel();int oldFood=gamer.fullness;int oldHealth=gamer.health;int oldAff=gamer.affection;
  require(gamer.gameReward(0,100,0,20000)==0,"no unplayed reward");
  require(gamer.gameReward(0,9,8,25000)>0&&gamer.bestScores[0]==9&&gamer.fullness<oldFood&&gamer.health>oldHealth&&gamer.affection>oldAff,"game reward real actions");
  require(gamer.gameReward(3,20,0,20000)==0&&gamer.bestScores[3]==0,"Flappy no unplayed reward");
  require(gamer.gameReward(3,6,4,18000)>0&&gamer.bestScores[3]==6&&gamer.bestScores[0]==9,"Flappy independent best score and care reward");
  require(gamer.gameReward(3,2,2,5000)>0&&gamer.bestScores[3]==6,"Flappy retains best score");
  require(gamer.gameReward(6,20,20,20000)==0,"invalid mode rejected");
  int kn=gamer.knowledge,hp=gamer.health;
  require(gamer.gameReward(4,1,12,40000)>0&&gamer.bestScores[4]==1&&gamer.knowledge>kn&&gamer.health==hp,"Gomoku win and mental activity");
  require(gamer.gameReward(4,0,5,20000)>0&&gamer.bestScores[4]==1,"Gomoku loss does not add win");
  require(gamer.gameReward(4,1,8,20000)>0&&gamer.bestScores[4]==2,"Gomoku win count persists");
  CareModel economy=new CareModel();economy.health=80;economy.affection=30;economy.fullness=90;
  int base=economy.coins;
  CareModel.GameResult zero=economy.settleGame(3,0,0,4000,true,0,1);
  require(!zero.any()&&economy.coins==base,"idle/no outcome");
  CareModel.GameResult crashed=economy.settleGame(3,0,0,4000,true,1,1);
  require(crashed.health==-3&&crashed.mood==-2&&crashed.affection==0&&economy.coins==base,"crash without successful action costs health, not affection or cash");
  CareModel.GameResult ski=economy.settleGame(5,10,10,25000,true,1,1);
  require(ski.token==600&&economy.gameTokensToday==600&&ski.fitness>0&&economy.bestScores[5]==10,"ski score/fitness, tokens");
  CareModel.GameResult chess=economy.settleGame(4,1,8,25000,true,0,1);
  require(chess.token==1000&&chess.knowledge>0&&chess.health==0&&chess.fitness==0,"Gomoku mental activity, win currency");
  int win=economy.bestScores[4];CareModel.GameResult lose=economy.settleGame(4,0,8,25000,true,0,1);
  require(lose.token==0&&lose.affection>=0&&economy.bestScores[4]==win,"losing chess not penalized affection");
  for(int i=0;i<15;i++)economy.settleGame(1,Integer.MAX_VALUE,100,90000,true,0,1);
  require(economy.gameTokensToday==CareModel.DAILY_GAME_CAP&&economy.coins==base+CareModel.DAILY_GAME_CAP,"daily game income bounded");
  require(economy.settleGame(1,100,100,90000,true,0,2).token==CareModel.ROUND_GAME_CAP&&economy.gameTokensToday==CareModel.ROUND_GAME_CAP,"next day, per-round cap");
  CareModel refusals=new CareModel();refusals.affection=50;
  require(!refusals.repeatedTrainingRequest(now)&&refusals.repeatedTrainingRequest(now+1000)&&refusals.affection==49,"penalty only repeated request");
  require(!refusals.repeatedTrainingRequest(now+1500)&&refusals.affection==49,"penalty cooldown");
  CareModel overfeed=new CareModel();overfeed.affection=50;overfeed.fullness=99;
  require(overfeed.feed(2,true,now)==3&&overfeed.affection==47,"deliberate overfeed costs affection");
  CareModel annoyance=new CareModel();annoyance.affection=40;
  annoyance.touch(TouchZones.HORN,now);annoyance.touch(TouchZones.HORN,now+1000);
  require(annoyance.affection==39,"repeat unwanted touch bounded penalty");
  // Foreground watchdog can recall a hidden pet even if frame callbacks stopped completely.
  p.start(100,470);p.rest(18);for(int i=0;i<800;i++)p.step(.016f,500,470,0,0,true,false);
  require(p.state==DragonPhysics.REST,"test hidden after visible dizziness and run");p.recall(500,470);
  require(p.state==DragonPhysics.REST_EXIT,"watchdog forces exit");for(int i=0;i<180;i++)p.step(.016f,500,470,0,0,false,false);
  require(p.state==DragonPhysics.IDLE&&p.y==470,"watchdog finishes landing");
  DragonLines dialog=new DragonLines(new Random(42));String oldLine="";
  for(int i=0;i<100;i++){String line=dialog.study(0);require(!oldLine.equals(line),"no consecutive dialogue repeat");oldLine=line;}
  require(TouchZones.classify(.25f,.12f)==TouchZones.HORN&&TouchZones.classify(.5f,.32f)==TouchZones.HEAD&&TouchZones.classify(.84f,.56f)==TouchZones.WING&&TouchZones.classify(.8f,.8f)==TouchZones.TAIL&&TouchZones.classify(.5f,.91f)==TouchZones.FEET,"location hit zones");
  int aff=learn.affection, mood=learn.mood;
  require(learn.touch(TouchZones.HORN,t0+197000)==TouchZones.HORN&&learn.affection==aff,"horn neutral");
  require(learn.touch(TouchZones.HORN,t0+198000)==7&&learn.mood==mood-3&&learn.affection==Math.max(0,aff-1),"repeat sensitive touch annoys");
  require(learn.touch(TouchZones.HEAD,t0+203000)==TouchZones.HEAD&&learn.affection==Math.max(0,aff-1)+1,"head pat affection");
  learn.fullness=0;require(learn.expression()==2&&learn.activityCheck(CareModel.WALK,t0+204000)==2,"hungry presentation and gate");
  learn.digest(t0+900000);require(learn.energy>20,"passive energy recovery");
  UsageClock clock=new UsageClock();clock.begin(1000,11000);
  clock.event(1,"chat",2000);clock.event(1,"otherActivity",5000);clock.event(2,"chat",6000);clock.event(2,"otherActivity",8000);
  require(clock.finish()==6000,"overlapping activity handoff counts union");
  clock.begin(11000,21000);require(clock.finish()==0,"background no time");
  clock.begin(21000,31000);clock.event(1,"chat",25000);require(clock.finish()==6000,"resume time");
  clock.begin(31000,41000);clock.event(2,"chat",34000);require(clock.finish()==3000,"pause across polls");
  clock.reset();clock.begin(41000,51000);require(clock.finish()==0,"screen off reset");
  System.out.println("PASS: spawn, walk, run, roll, dizziness/rest, lift/fall/landing, two separate peek taps, 100,000 randomized physics steps, left/right multi-stage retreat and return, daily time Token, care, nutrition, overfeeding, cooldown, timed study/walking/training, game rewards, watchdog recall, full-plane 2D tilt, varied dialogue, timed sleep, regional touch, mood and energy, insufficient funds.");
 }
}
