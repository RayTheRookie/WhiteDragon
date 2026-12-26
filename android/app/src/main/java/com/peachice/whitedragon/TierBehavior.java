package com.peachice.whitedragon;

import java.util.Random;

/** Optional local idle invitations. Never changes care stats or sends external messages.
 * Time only accumulates while the overlay is eligible; two invitations maximum per
 * uninterrupted idle episode, ending in one calm self-directed rest action. */
final class TierBehavior {
    static final int NONE=0,WAVE=1,PAT=2,REST=3;
    private final Random random;
    private long last=-1, remaining;
    private int phase, activeTier=-1;
    TierBehavior(){this(System.nanoTime());}
    TierBehavior(long seed){random=new Random(seed);}
    void reset(long now){last=now;phase=0;activeTier=-1;remaining=0;}
    private long first(int tier){return (tier==3?20000:30000)+random.nextInt(tier==3?8001:10001);}
    private long interval(){return 20000+random.nextInt(15001);}
    int tick(int tier,long now,boolean eligible){
        tier=Math.max(0,Math.min(3,tier));
        if(activeTier!=tier||last<0||now<last){
            activeTier=tier;last=now;phase=0;remaining=first(tier);return NONE;
        }
        long delta=Math.max(0,Math.min(1000,now-last));last=now;
        if(tier<2||!eligible||phase>=3)return NONE;
        remaining-=delta;if(remaining>0)return NONE;
        phase++;
        if(phase==1){remaining=interval();return WAVE;}
        if(phase==2){remaining=interval();return PAT;}
        return REST;
    }
}
