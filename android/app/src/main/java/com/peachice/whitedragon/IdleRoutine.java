package com.peachice.whitedragon;
import java.util.Random;
/** Local visible-time, nonblocking idle activity scheduler. It never feeds, pays or uses an LLM.
 * All actual stat changes are still produced by CareModel.activityTick. */
final class IdleRoutine {
    static final long MIN_IDLE_MS=18000L,MAX_IDLE_MS=42000L,MIN_REST_MS=90000L,MAX_REST_MS=240000L;
    private long idleMs=0,waitMs=0,restMs=0,activeMs=0,targetMs=0;
    private int kind=-1,lastKind=-1;
    private static long between(Random r,long min,long max){return min+r.nextInt((int)(max-min)+1);}
    boolean running(){return kind>=0;}
    long remaining(){return running()?Math.max(0,targetMs-activeMs):0;}
    void userActivity(){idleMs=0;}
    int tick(long elapsed,boolean eligible,CareModel c,long wall,Random rng){
        if(elapsed<=0||elapsed>1000)return -1;
        restMs=Math.max(0,restMs-elapsed);
        if(running()||restMs>0||!eligible)return -1;
        if(waitMs<=0)waitMs=between(rng,MIN_IDLE_MS,MAX_IDLE_MS);
        idleMs+=elapsed;if(idleMs<waitMs)return -1;
        waitMs=between(rng,MIN_IDLE_MS,MAX_IDLE_MS);idleMs=0;
        // Always reserve a comfortable food/energy buffer. No automatic
        // consumption from the backpack or shop, even when it's hungry.
        if(c.fullness<30||c.energy<35||c.health<35||wall<c.moodUntil)return -1;
        int[] list=new int[3];int n=0;
        if(c.knowledge<100&&c.activityCheck(CareModel.READ,wall)==0)list[n++]=CareModel.READ;
        if(c.fullness>=35&&c.energy>=40&&c.activityCheck(CareModel.WALK,wall)==0)list[n++]=CareModel.WALK;
        if(c.fullness>=45&&c.energy>=60&&c.health>=50&&c.activityCheck(CareModel.TRAIN,wall)==0)list[n++]=CareModel.TRAIN;
        if(n==0)return -1;
        if(n>1){for(int i=0;i<n;i++)if(list[i]==lastKind){list[i]=list[n-1];n--;break;}}
        kind=list[rng.nextInt(n)];lastKind=kind;activeMs=0;
        targetMs=kind==CareModel.READ?between(rng,45000,90000):kind==CareModel.WALK?between(rng,35000,70000):between(rng,30000,60000);
        return kind;
    }
    boolean shouldStop(CareModel c){return running()&&(c.fullness<=24||c.energy<=25||c.health<=30);}
    boolean advance(long actualActivityMillis){
        if(!running()||actualActivityMillis<=0||actualActivityMillis>2000)return false;
        activeMs+=actualActivityMillis;return activeMs>=targetMs;
    }
    void stop(Random rng){if(!running())return;kind=-1;activeMs=targetMs=idleMs=0;restMs=between(rng,MIN_REST_MS,MAX_REST_MS);}
}
