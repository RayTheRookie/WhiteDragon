package com.peachice.whitedragon;

/** Arbitration between real sensor motion and ambient/sleep/activity animation.
 * These clocks are uptime only; sensor callbacks do not change physics state. */
final class MotionPriority {
    static final long PULSE_MS=550L,ROLL_PULSE_MS=750L,AMBIENT_DELAY_MS=12000L,CORNER_FACING_MS=160L;
    static final float SMALL=.25f,MEDIUM=.48f,LARGE=.72f;
    private long pulseUntil=-1,mediumUntil=-1,rollUntil=-1,lastMotion=-1,candidateSince=-1;
    private float smallStrength=0,mediumStrength=0,rollStrength=0;
    private int cornerCandidate=0;
    // Only a wake from an automatic edge nap may defer a roll. Store a
    // single peak, never a queue of sensor callbacks or an accumulated spin.
    private static final long EDGE_WAKE_LIMIT_MS=3000L;
    private long edgeDeadline=-1;
    private float edgePeak;

    private void forgetEdge(){edgeDeadline=-1;edgePeak=0;}
    void wakeEdge(long now,DragonPhysics pet,float mx,float my){
        if(pet.state!=DragonPhysics.PEEK&&pet.state!=DragonPhysics.PEEK_ENTER
                &&pet.state!=DragonPhysics.PEEK_APPROACH)return;
        edgeDeadline=now+EDGE_WAKE_LIMIT_MS;
        edgePeak=shakeStrength(now);
        pet.interruptAutoPeek(mx,my);
    }

    // Run before active() so the view and physics see the same pulse.
    void prepareFrame(long now,DragonPhysics pet,boolean allow){
        if(!allow){
            forgetEdge();
            rollUntil=mediumUntil=pulseUntil=-1;
            smallStrength=mediumStrength=rollStrength=0;
            return;
        }
        if(edgeDeadline<0)return;
        if(now>=edgeDeadline){forgetEdge();return;}
        edgePeak=Math.max(edgePeak,shakeStrength(now));
        if(pet.state==DragonPhysics.PEEK_EXIT||pet.state==DragonPhysics.FALL
                ||pet.state==DragonPhysics.LAND&&pet.landTime>0)return;
        // A long UI frame can advance several physics slices past LAND.
        boolean landed=pet.state==DragonPhysics.LAND||pet.state==DragonPhysics.IDLE
                ||pet.state==DragonPhysics.WALK||pet.state==DragonPhysics.RUN;
        if(landed&&edgePeak>=SMALL){
            // The exit, fall and landing have already played. Only this
            // intentional shake can end the remaining passive grace early.
            if(edgePeak>=LARGE)pet.rollImmunity=0;
            signal(now,edgePeak);
        }
        forgetEdge();
    }
    void reset(){forgetEdge();pulseUntil=mediumUntil=rollUntil=lastMotion=candidateSince=-1;smallStrength=mediumStrength=rollStrength=0;cornerCandidate=0;}
    static int level(float strength){return !Float.isFinite(strength)||strength<SMALL?0:strength<MEDIUM?1:strength<LARGE?2:3;}
    void signal(long now,float strength){
        int level=level(strength);if(level==0)return;strength=Math.min(1,strength);
        smallStrength=level==1?strength:SMALL;
        pulseUntil=now+PULSE_MS;lastMotion=now;
        if(level==2){
            mediumStrength=now<mediumUntil?Math.max(mediumStrength,strength):strength;
            mediumUntil=now+PULSE_MS;
        }else if(level==3){
            rollStrength=now<rollUntil?Math.max(rollStrength,strength):strength;
            rollUntil=now+ROLL_PULSE_MS;
        }
    }
    float shakeRoll(long now){return now<rollUntil?rollStrength:0;}
    float shakeStrength(long now){
        if(now<rollUntil)return rollStrength;
        if(now<mediumUntil)return mediumStrength;
        return now<pulseUntil?smallStrength:0;
    }
    /** Same contact normals as DragonPhysics: gravity pushing into a wall
     * is not movement. Static diagonal corner and flat-phone noise remain idle. */
    static float tangentialGravity(float gx,float gy,float x,float y,float mx,float my){
        if(!Float.isFinite(gx)||!Float.isFinite(gy))return 0;
        float dx=-gx,dy=gy;
        if(x<=1.8f&&dx<0||x>=mx-1.8f&&dx>0)dx=0;
        if(y<=1.8f&&dy<0||y>=my-1.8f&&dy>0)dy=0;
        return (float)Math.hypot(dx,dy);
    }
    boolean active(long now,boolean tilt,float gx,float gy,float x,float y,float mx,float my){
        if(!tilt)return false;
        boolean motion=now<pulseUntil||now<rollUntil||tangentialGravity(gx,gy,x,y,mx,my)>1.15f;
        if(motion)lastMotion=now;
        return motion;
    }
    boolean ambientAllowed(long now){return lastMotion<0||now-lastMotion>=AMBIENT_DELAY_MS;}
    long lastMotionAt(){return lastMotion;}
    /** At a corner, require a persistent direction change, never reselect the
     * facing every sensor frame while the character is pressed against two edges. */
    int facing(long now,int previous,float gx,float gy,boolean tilt,int contacts){
        int candidate=EdgeOrientation.target(previous,gx,gy,tilt);
        if(!tilt||Integer.bitCount(contacts)<2||candidate==previous){candidateSince=-1;return candidate;}
        if(candidateSince<0||cornerCandidate!=candidate){cornerCandidate=candidate;candidateSince=now;return previous;}
        if(now-candidateSince<CORNER_FACING_MS)return previous;
        candidateSince=-1;return candidate;
    }
    static boolean preempt(boolean physical,boolean held,boolean workshop,boolean resting){return physical&&!held&&!workshop&&!resting;}
    static boolean quiet(boolean physical,boolean stationary,boolean edgeSleep,boolean resting,boolean peeking,boolean peek){return !physical&&stationary&&!edgeSleep&&!resting&&!peeking&&!peek;}
    static boolean sleepVisual(int state){return state==DragonPhysics.IDLE||state==DragonPhysics.PEEK;}
    static boolean routineVisual(int state,int kind,int variant){
        return state==DragonPhysics.IDLE||state==DragonPhysics.RUN&&kind==CareModel.TRAIN&&variant==0
                ||state==DragonPhysics.WALK&&kind==CareModel.TRAIN&&variant==0;
    }
}
