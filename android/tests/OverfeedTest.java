package com.peachice.whitedragon;
import java.util.HashSet;
public final class OverfeedTest {
    static void require(boolean b,String s){if(!b)throw new AssertionError(s);}
    public static void main(String[] args){
        final long t=1000000L;
        HashSet<Long> plumpTimes=new HashSet<>(),sulkTimes=new HashSet<>();
        for(int i=0;i<120;i++){
            CareModel c=new CareModel();c.fullness=99;c.affection=50;
            require(c.feed(2,false,t)==2&&!c.isPlump(t)&&!c.isOverfeedSulking(t),"warning before force");
            require(c.feed(2,true,t)==3&&c.health==73&&c.affection==47,"one penalty");
            long round=c.plumpUntil-t,angry=c.overfeedSulkUntil-t;
            require(round>=60000&&round<=300000&&angry>=6000&&angry<=20000,"duration bounds");
            plumpTimes.add(round);sulkTimes.add(angry);
            require(c.isPlump(t+angry)&&!c.isOverfeedSulking(t+angry),"anger and tummy independent");
            c.digest(t+round);require(!c.isPlump(t+round)&&c.overfeedSulkUntil==0,"natural recovery and deadline cleared");
        }
        require(plumpTimes.size()>25&&sulkTimes.size()>8,"durations varied");
        CareModel c=new CareModel();c.fullness=100;c.trainMillis=120000;
        require(c.feed(0,true,t)==3,"overfeed exercise setup");
        long ready=c.overfeedSulkUntil+1;c.digest(ready);
        require(c.isPlump(ready),"still rounded after sulk");
        for(int i=1;i<=11;i++){require(c.activityTick(CareModel.TRAIN,1000,ready+i*1000),"allowed exercise");require(c.isPlump(ready+i*1000),"no premature recovery");}
        require(c.activityTick(CareModel.TRAIN,1000,ready+12000)&&!c.isPlump(ready+12000),"12 seconds actual exercise recovers");
        DragonPhysics p=new DragonPhysics(31);p.start(150,500);p.sulkOnly(6);
        require(p.ignoring()&&p.state==DragonPhysics.SULK&&p.attempts==0&&!p.canInterruptEscape(),"direct sulk, no escape");
        require(!p.shake(1),"shake cannot convert food sulk into dizziness");
        p.moveDuringEscape(120,180,300,500);p.interruptEscape(120,180,300,500);
        for(int i=0;i<600;i++){p.step(1f/60,300,500,0,0,0,false,false);require(p.state!=DragonPhysics.DIZZY&&p.state!=DragonPhysics.REST_APPROACH&&p.state!=DragonPhysics.REST_ENTER&&p.state!=DragonPhysics.REST,"never hides or sees dizzy");}
        require(!p.ignoring()&&p.y==500&&p.attempts==0,"settled then ordinary behavior");
        p.sulkOnly(19);p.recall(300,500);require(!p.resting()&&p.attempts==0,"deadline recall clears direct sulk without escape");
        System.out.println("PASS: 120 randomized 1–5 minute plump & 6–20s sulk deadlines, one food penalty, 12s safe training recovery, direct sulk/drag/recall, no dizziness or concealment.");
    }
}
