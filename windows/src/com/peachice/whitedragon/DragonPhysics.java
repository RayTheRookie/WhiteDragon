package com.peachice.whitedragon;

import java.util.Random;

/** Pure local motion and recovery state machine. Positions are dp, angles are clockwise degrees. */
final class DragonPhysics {
    static final int IDLE=0,WALK=1,RUN=2,ROLL=3,FALL=4,LAND=5,LIFT=6,PEEK=7,
            REST=8,REST_APPROACH=9,REST_ENTER=10,REST_EXIT=11,REST_HOP=12,
            PEEK_APPROACH=13,PEEK_ENTER=14,PEEK_EXIT=15,DIZZY=16,SULK=17;
    static final int SUPPORT_LEFT=1,SUPPORT_RIGHT=2,SUPPORT_TOP=4,SUPPORT_BOTTOM=8;
    // Short aliases are useful to the renderer and tests.
    static final int LEFT=SUPPORT_LEFT, RIGHT=SUPPORT_RIGHT, TOP=SUPPORT_TOP, BOTTOM=SUPPORT_BOTTOM;
    static final int EDGE_NONE=0,EDGE_HIT=1,EDGE_CHANGE=2,EDGE_CORNER=3;
    static final float DIZZY_BASE=3.5f,DIZZY_MAX=10f, HIDDEN_MAX=15f, HIDDEN_MIN=5f;

    float x,y,vx,vy,angle,spin,rollTurns,landTime,restTime,autoTime;
    float reveal=1,restPhase=0,restStartX=0,restDuration=0;
    float supportAngle=0,edgeAnimTime=0,dizzyTime=0,sulkTime=0,shakeAccumulation=0;
    float rollImmunity=0;
    int supportEdge=SUPPORT_BOTTOM,edgeAnim=EDGE_NONE;
    int state=IDLE,side=0,attempts=0,attemptLimit=1;
    boolean peekTalked=false,settled=true,settling=false;

    private final Random random;
    private int autoDir=0,lastSupport=SUPPORT_BOTTOM;
    private int tier=0;
    void setTier(int value){tier=Math.max(0,Math.min(3,value));}
    float hiddenMin(){return tier==0?HIDDEN_MIN:tier==1?4f:tier==2?3f:2f;}
    float hiddenMax(){return tier==0?HIDDEN_MAX:tier==1?12f:tier==2?9f:6f;}
    private float autoSpeed=74,shakeCooldown=0,dizzySpent=0;
    private float settledHold=0,anchorY=0,lastDx=0,lastDy=1;
    private boolean lastTilt=false,escapeReady=false;
    private boolean forceFloorFall=false;
    // Windows-only toy motion; independent of tilt and dizziness.
    private float batTime=0,batFloorImpact=0;
    boolean canDesktopBat(){return (state==FALL||state==ROLL&&batTime>0)&&vy>=-.01f;}
    boolean desktopBall(){return state==ROLL&&batTime>0;}
    boolean desktopBat(float horizontal,float mx,float my){
        if(!canDesktopBat()||y>=my-.3f)return false;
        horizontal=clamp(finite(horizontal),-1f,1f);
        if(Math.abs(horizontal)<.15f)horizontal=x<mx/2?1f:-1f;
        vx=clamp(horizontal*370f+vx*.28f,-520f,520f);vy=-Math.min(690f,490f+Math.max(0,vy)*.21f);
        autoTime=landTime=0;batTime=4.2f;batFloorImpact=0;state=ROLL;side=0;reveal=1;
        forceFloorFall=false;markUnsettled();return true;
    }
    /** An exposed real ledge is a virtual ball bumper only. */
    boolean desktopBallBounce(float floor){
        if(!desktopBall())return false;
        float impact=Math.max(vy,batFloorImpact);
        if(impact<115f)return false;
        y=Math.max(0,finite(floor)-.6f);vy=-Math.max(90f,impact*.57f);
        vx*=.84f;batFloorImpact=0;return true;
    }
    private void desktopBallStep(float dt,float mx,float my){
        batTime=Math.max(0,batTime-dt);batFloorImpact=0;
        vy=Math.min(760f,vy+950f*dt);vx*=Math.exp(-dt*.33f);
        float nx=x+vx*dt,ny=y+vy*dt;
        if(nx<=0){nx=0;if(vx<0)vx=-vx*.74f;}
        else if(nx>=mx){nx=mx;if(vx>0)vx=-vx*.74f;}
        if(ny<=0){ny=0;if(vy<0)vy=-vy*.5f;}
        if(ny>=my){
            ny=my;batFloorImpact=Math.max(0,vy);
            if(vy>115f&&batTime>0){vy=-vy*.57f;vx*=.84f;}
            else{batTime=0;state=LAND;landTime=.26f;vx=vy=0;angle=0;settled=true;settling=false;}
        }
        angle=wrap(angle+(vx>=0?1f:-1f)*Math.max(240f,Math.abs(vx)*1.6f)*dt);
        x=nx;y=ny;
        if(batTime<=0&&state==ROLL){state=FALL;angle=0;markUnsettled();}
    }

    DragonPhysics(){this(System.nanoTime());}
    DragonPhysics(long seed){random=new Random(seed);}
    static float clamp(float v,float l,float h){return Math.max(l,Math.min(Math.max(l,h),v));}
    static float smooth(float t){t=clamp(t,0,1);return t*t*(3-2*t);}
    private static float finite(float v){return Float.isFinite(v)?v:0;}
    private static float wrap(float a){a%=360;if(a>180)a-=360;if(a<-180)a+=360;return a;}

    void start(float x,float maxY){
        this.x=Math.max(0,finite(x));this.y=Math.max(0,finite(maxY));
        vx=vy=angle=spin=rollTurns=landTime=restTime=0;
        settled=true;settling=false;settledHold=0;anchorY=this.y;lastDx=0;lastDy=1;lastTilt=false;escapeReady=false;
        side=0;state=IDLE;peekTalked=false;reveal=1;restPhase=0;autoTime=0;
        dizzyTime=sulkTime=shakeAccumulation=shakeCooldown=dizzySpent=rollImmunity=0;
        attempts=0;attemptLimit=1;forceFloorFall=false;batTime=batFloorImpact=0;
        supportAngle=0;supportEdge=lastSupport=SUPPORT_BOTTOM;edgeAnim=EDGE_NONE;edgeAnimTime=0;
    }
    void lift(float x,float y,float mx,float my){
        // An escape drag must not erase the episode or its attempts counter.
        if(canDragSpecial()){moveDuringEscape(x,y,mx,my);return;}
        if(ignoring()||state==REST||state==REST_EXIT||state==REST_HOP)return;
        side=0;this.x=clamp(finite(x),0,mx);this.y=clamp(finite(y),0,my);vx=vy=0;
        state=LIFT;angle=0;rollTurns=0;batTime=batFloorImpact=0;forceFloorFall=false;autoTime=0;markUnsettled();
    }
    void release(float mx,float my,float edge){
        if(state!=LIFT)return;
        if(x<=edge||x>=mx-edge){hide(x<mx/2?-1:1);return;}
        // First fall and make contact, then a short non-rolling grace period.
        state=FALL;vy=vx=angle=rollTurns=0;rollImmunity=1.0f;forceFloorFall=false;markUnsettled();
    }
    void hide(int s){
        side=s<0?-1:1;state=PEEK_APPROACH;vx=vy=angle=0;peekTalked=false;
        restPhase=0;restDuration=0;restStartX=x;reveal=1;autoTime=0;
    }
    boolean peekingTransition(){return state==PEEK_APPROACH||state==PEEK_ENTER||state==PEEK_EXIT;}
    private void peekStep(float dt,float mx,float my,float dx,float dy,boolean tilt){
        restPhase+=dt;float edge=side<0?0:mx;
        switch(state){
            case PEEK_APPROACH:
                if(restDuration==0){restStartX=x;restDuration=clamp(Math.abs(edge-x)/200,.16f,1.2f);}
                x=clamp(restStartX+(edge-restStartX)*smooth(restPhase/restDuration),0,mx);
                if(restPhase>=restDuration){x=edge;restPhase=0;state=PEEK_ENTER;reveal=1;}break;
            case PEEK_ENTER:
                x=edge;reveal=1-smooth(restPhase/.38f);
                if(restPhase>=.38f){state=PEEK;restPhase=0;reveal=0;}break;
            case PEEK_EXIT:
                x=edge;reveal=.62f+.38f*smooth(restPhase/.40f);
                if(restPhase>=.40f){
                    int from=edge<mx/2?-1:1;state=FALL;side=0;peekTalked=false;reveal=1;
                    launchFromEdge(from,dx,dy,tilt);forceFloorFall=false;rollImmunity=1.4f;
                }break;
        }
    }
    boolean tapPeek(float mx,float my){
        if(state!=PEEK)return false;
        if(!peekTalked){peekTalked=true;return false;}
        x=side<0?0:mx;y=clamp(y,0,my);state=PEEK_EXIT;restPhase=0;reveal=.62f;return true;
    }
    void stroll(int d){stroll(d,74);}
    void stroll(int d,float speed){autoDir=d<0?-1:1;autoTime=3.8f;autoSpeed=clamp(speed,45,220);}

    boolean resting(){return state==DIZZY||state==SULK||state==REST||state==REST_APPROACH||
            state==REST_ENTER||state==REST_EXIT||state==REST_HOP;}
    boolean ignoring(){return state==SULK;}
    boolean canInterruptEscape(){return state==DIZZY||state==REST_APPROACH||state==REST_ENTER;}
    boolean canDragSpecial(){return canInterruptEscape()||state==SULK;}
    boolean slidingEdge(){return state==REST_ENTER||state==REST_EXIT||state==PEEK_ENTER||state==PEEK_EXIT;}
    /** Safe bound for host diagnostics/watchdog; actual hidden countdown is restTime. */
    float remainingEpisodeSeconds(){
        switch(state){
            case DIZZY:return Math.max(0,dizzyTime)+4f+restTime+3f;
            case REST_APPROACH:return Math.max(0,restDuration-restPhase)+2f+restTime+3f;
            case REST_ENTER:return Math.max(0,.64f-restPhase)+restTime+3f;
            case REST:return Math.max(0,restTime)+3f;
            case REST_EXIT:return Math.max(0,1.65f-restPhase)+1.2f;
            case REST_HOP:return 1.2f;
            case SULK:return Math.max(0,sulkTime)+1.2f;
            default:return 0;
        }
    }
    /** Begins a visible dizziness phase, then a run/hide attempt sequence. */
    void rest(float seconds){
        state=DIZZY;
        // Free retains its original deterministic starting interval. Advanced tiers
        // use independently sampled shorter intervals, including shake-extension caps.
        restTime=tier==0?clamp(finite(seconds)*.5f,HIDDEN_MIN,HIDDEN_MAX):
                hiddenMin()+(hiddenMax()-hiddenMin())*.55f*random.nextFloat();
        dizzyTime=DIZZY_BASE;dizzySpent=0;
        restPhase=0;restStartX=x;restDuration=0;side=0;reveal=1;vx=vy=angle=rollTurns=0;autoTime=0;
        attemptLimit=1+random.nextInt(5);attempts=0;shakeCooldown=0;shakeAccumulation=0;sulkTime=0;
        markUnsettled();escapeReady=false;
    }
    /** Eating too much never starts a dizziness or hiding episode. */
    void sulkOnly(float seconds){
        state=SULK;sulkTime=clamp(finite(seconds),.05f,30f);
        dizzyTime=dizzySpent=restTime=restPhase=restDuration=0;
        attempts=0;attemptLimit=1;shakeCooldown=shakeAccumulation=0;
        vx=vy=angle=rollTurns=autoTime=landTime=0;side=0;reveal=1;
        rollImmunity=1.3f;forceFloorFall=false;escapeReady=false;markUnsettled();
    }
    /** Repositions the visible escape sprite while the host holds the gesture. */
    void moveDuringEscape(float px,float py,float mx,float my){
        if(!canDragSpecial())return;
        x=clamp(finite(px),0,mx);y=clamp(finite(py),0,my);vx=vy=0;markUnsettled();escapeReady=false;
        // A partially clipped sprite becomes whole when caught by the user.
        if(state==REST_ENTER){state=REST_APPROACH;reveal=1;}
    }
    /**
     * A completed escape drag counts once. Dragging while merely dizzy only
     * postpones the first run. Never count a touch or a drag on a hidden pet.
     */
    boolean interruptEscape(float px,float py,float mx,float my){
        if(!canDragSpecial())return false;
        x=clamp(finite(px),0,mx);y=clamp(finite(py),0,my);vx=vy=0;reveal=1;markUnsettled();escapeReady=false;
        if(state==SULK)return true; // no attempt, reward, or cooldown reset
        if(state==DIZZY){extendDizziness(.35f,.3f);return true;}
        failAttempt();return true;
    }
    private void extendDizziness(float visible,float hidden){
        dizzyTime=Math.max(0,Math.min(DIZZY_MAX-dizzySpent,dizzyTime+visible));
        restTime=clamp(restTime+hidden,hiddenMin(),hiddenMax());
    }
    private void failAttempt(){
        attempts=Math.min(attemptLimit,attempts+1);restPhase=0;restDuration=0;
        vx=vy=angle=0;side=0;reveal=1;markUnsettled();escapeReady=false;
        if(attempts>=attemptLimit){
            state=SULK;sulkTime=(7f-tier*1.2f)+random.nextFloat()*(4f-tier*.6f);dizzyTime=0;
        }else{
            state=DIZZY;
            // A short retry stagger; shaking may extend this up to the episode cap.
            dizzyTime=Math.min(Math.max(.3f,DIZZY_MAX-dizzySpent),1.6f+random.nextFloat()*.9f);
            shakeCooldown=Math.max(shakeCooldown,.55f);
        }
    }
    /** Host supplies filtered, event-like shake strength (0..1), never constant tilt. */
    boolean shake(float strength){
        strength=clamp(finite(strength),0,1);
        if(strength<.25f||shakeCooldown>0||!canInterruptEscape())return false;
        shakeCooldown=.72f;shakeAccumulation=Math.min(25f,shakeAccumulation+strength);
        if(state==DIZZY){extendDizziness(.25f+.65f*strength,.20f+.45f*strength);return true;}
        // A shake while running prevents this attempt. A drag can still be completed,
        // but its release in DIZZY will not charge another failed run.
        failAttempt();return true;
    }
    /** Begin or extend the existing Android dizziness episode while the desktop
     * mouse is repeatedly shaken. Ordinary repositioning never calls this. */
    boolean dragShake(float strength){
        strength=clamp(finite(strength),0,1);
        if(strength<.25f)return false;
        if(state==LIFT){
            rest(18);
            shakeCooldown=.72f;shakeAccumulation=strength;return true;
        }
        return shake(strength);
    }
    /** Host detected the exact downward intersection with an exposed ledge. */
    void landOnDesktopSurface(float floor){
        batTime=batFloorImpact=0;y=Math.max(0,finite(floor));vx=vy=0;
        supportEdge|=SUPPORT_BOTTOM;settled=true;settling=false;settledHold=.11f;
        if(!resting()&&!peekingTransition()&&state!=PEEK&&state!=LIFT){
            state=LAND;landTime=.24f;rollImmunity=Math.max(rollImmunity,.9f);forceFloorFall=false;
        }
    }
    /** A removed or walked-off support must initiate a real gravity fall without
     * erasing the special emotion/recovery state. */
    void loseDesktopSurface(){
        if(!resting()&&!peekingTransition()&&state!=PEEK&&state!=LIFT)state=FALL;
        landTime=0;markUnsettled();supportEdge&=~SUPPORT_BOTTOM;
    }
    /** Autonomous patrol reverses at the available ledge rather than stepping off air. */
    void turnAtDesktopLedge(float previousX){
        x=previousX;vx=0;autoDir=-autoDir;state=IDLE;settled=true;settling=false;
    }
    /** Host watchdog/manual recall. Preserve the actual support height while hidden. */
    void recall(float maxX,float maxY){
        if(!resting())return;
        if(state==REST||state==REST_EXIT||state==REST_ENTER){
            if(side==0)side=x<maxX/2?-1:1;
            x=side<0?0:maxX;y=clamp(anchorY,0,maxY);state=REST_EXIT;restPhase=0;restTime=0;reveal=0;
            vx=vy=angle=rollTurns=0;markUnsettled();
        }else{
            // A visible sulking/dizzy sprite does not teleport to the bottom on recall.
            x=clamp(x,0,maxX);y=clamp(y,0,maxY);side=0;reveal=1;vx=vy=angle=rollTurns=0;
            dizzyTime=sulkTime=restTime=0;rollImmunity=1.3f;forceFloorFall=false;
            state=stablePosition(maxX,maxY,lastDx,lastDy,lastTilt)?IDLE:FALL;
            markUnsettled();
        }
    }

    private void markUnsettled(){settled=false;settling=false;settledHold=0;}
    /** Ignore small projected noise while keeping orientation from the original vector. */
    private static float effectiveX(float dx,float dy,boolean tilt){
        float mag=(float)Math.hypot(dx,dy);
        if(!tilt||mag<.9f)return 0;
        return Math.abs(dx)<Math.max(.62f,mag*.115f)?0:dx;
    }
    private static float effectiveY(float dx,float dy,boolean tilt){
        float mag=(float)Math.hypot(dx,dy);
        if(!tilt||mag<.9f)return 1;
        return Math.abs(dy)<Math.max(.62f,mag*.115f)?0:dy;
    }
    private boolean stablePosition(float mx,float my,float dx,float dy,boolean tilt){
        float ex=effectiveX(dx,dy,tilt),ey=effectiveY(dx,dy,tilt);
        if(ex==0&&ey==0)ey=1;
        boolean horizontal=ex==0||(ex<0?x<=.35f:x>=mx-.35f);
        boolean vertical=ey==0||(ey<0?y<=.35f:y>=my-.35f);
        return horizontal&&vertical;
    }
    /** Host-facing stability predicate: raw sensor convention is the same as step. */
    boolean isGravityStable(float mx,float my,float gx,float gy,boolean tilt){
        return stablePosition(mx,my,tilt?-finite(gx):0,tilt?finite(gy):1,tilt)
                &&Math.hypot(vx,vy)<4f;
    }
    boolean stableForGravity(float mx,float my,float gx,float gy,boolean tilt){
        return isGravityStable(mx,my,gx,gy,tilt);
    }
    /** Stationary routine/sleep host path: settle without changing state, rolling, or ticking tasks. */
    void settleOnly(float dt,float mx,float my,float gx,float gy,boolean tilt){
        dt=clamp(finite(dt),.001f,.05f);mx=Math.max(0,finite(mx));my=Math.max(0,finite(my));
        x=clamp(finite(x),0,mx);y=clamp(finite(y),0,my);
        float dx=tilt?-finite(gx):0,dy=tilt?finite(gy):1;
        lastDx=dx;lastDy=dy;lastTilt=tilt;
        shakeCooldown=Math.max(0,shakeCooldown-dt);rollImmunity=Math.max(0,rollImmunity-dt);
        edgeAnimTime=Math.max(0,edgeAnimTime-dt);if(edgeAnimTime==0)edgeAnim=EDGE_NONE;
        orient(dt,dx,dy,tilt);settleGravity(dt,mx,my,dx,dy,tilt);updateContacts(mx,my,false);
    }
    /** A visible special-state character falls to all significant supporting surfaces.
     * Keep its current emotion/state during the fall; only the settled interval counts. */
    private boolean settleGravity(float dt,float mx,float my,float dx,float dy,boolean tilt){
        float ex=effectiveX(dx,dy,tilt),ey=effectiveY(dx,dy,tilt);
        if(ex==0&&ey==0)ey=1;
        float mag=(float)Math.hypot(ex,ey);
        // Preserve inward launch velocity; damp only the unforced tangent after the hop.
        float normX=ex/mag,normY=ey/mag;
        if(ex==0)vx*=Math.max(0,1f-dt*7f);else vx+=normX*950*dt;
        if(ey==0)vy*=Math.max(0,1f-dt*7f);else vy+=normY*950*dt;
        vx=clamp(vx,-720,720);vy=clamp(vy,-720,720);
        if(ex==0&&Math.abs(vx)<2)vx=0;
        if(ey==0&&Math.abs(vy)<2)vy=0;
        float nx=x+vx*dt,ny=y+vy*dt;
        if(nx<=0){nx=0;if(vx<0)vx=0;}
        if(nx>=mx){nx=mx;if(vx>0)vx=0;}
        if(ny<=0){ny=0;if(vy<0)vy=0;}
        if(ny>=my){ny=my;if(vy>0)vy=0;}
        x=nx;y=ny;
        if(stablePosition(mx,my,dx,dy,tilt)&&Math.hypot(vx,vy)<4f){
            settledHold+=dt;
            if(settledHold>=.11f){vx=vy=0;settled=true;settling=false;return true;}
        }else settledHold=0;
        settled=false;settling=true;return false;
    }
    private void chooseEscape(float mx){
        side=x<mx/2?-1:1;restStartX=x;anchorY=y;
        restDuration=clamp(Math.abs((side<0?0:mx)-x)/174,.36f,2.15f);
        restPhase=0;state=REST_APPROACH;escapeReady=true;
    }
    private void launchFromEdge(int from,float dx,float dy,boolean tilt){
        float ex=effectiveX(dx,dy,tilt),ey=effectiveY(dx,dy,tilt);
        if(ex==0&&ey==0)ey=1;
        float mag=(float)Math.hypot(ex,ey);
        // An inward leap plus a component opposing gravity. For a side-wall
        // gravity direction the leap travels into the screen before falling back.
        vx=(from<0?135:-135)-ex/mag*150;
        vy=-ey/mag*235;
        markUnsettled();
    }
    private void restStep(float dt,float maxX,float maxY,float dx,float dy,boolean tilt,boolean pause){
        if(pause&&canDragSpecial())return;
        switch(state){
            case DIZZY:
                if(!settleGravity(dt,maxX,maxY,dx,dy,tilt))return;
                // A change of gravity postpones the visible dizzy timer until settled.
                dizzyTime-=dt;dizzySpent+=dt;restPhase+=dt;
                if(dizzyTime<=0||dizzySpent>=DIZZY_MAX){dizzyTime=0;chooseEscape(maxX);}
                break;
            case REST_APPROACH:{
                // Reorienting the device can remove the pet's current support.
                // Fall again before choosing a fresh side, without charging a failed attempt.
                if(!escapeReady||!stablePosition(maxX,maxY,dx,dy,tilt)){
                    escapeReady=false;
                    if(!settleGravity(dt,maxX,maxY,dx,dy,tilt))return;
                    chooseEscape(maxX);
                }
                if(side==0||restDuration<=0)chooseEscape(maxX);
                restPhase+=dt;
                float edge=side<0?0:maxX,progress=smooth(restPhase/restDuration);
                x=clamp(restStartX+(edge-restStartX)*progress,0,maxX);
                y=clamp(anchorY,0,maxY);vx=side*174;vy=0;
                if(restPhase>=restDuration){
                    x=edge;anchorY=y;state=REST_ENTER;restPhase=0;reveal=1;vx=0;
                }
                break;
            }
            case REST_ENTER:
                restPhase+=dt;x=side<0?0:maxX;y=clamp(anchorY,0,maxY);reveal=1-smooth(restPhase/.64f);
                if(restPhase>=.64f){state=REST;restPhase=0;reveal=0;}break;
            case REST:
                restPhase+=dt;reveal=0;x=side<0?0:maxX;y=clamp(anchorY,0,maxY);restTime-=dt;
                if(restTime<=0){restTime=0;state=REST_EXIT;restPhase=0;reveal=0;}break;
            case REST_EXIT:
                restPhase+=dt;x=side<0?0:maxX;y=clamp(anchorY,0,maxY);
                if(restPhase<.58f)reveal=.46f*smooth(restPhase/.58f);
                else if(restPhase<1.19f)reveal=.46f;
                else reveal=.46f+.54f*smooth((restPhase-1.19f)/.46f);
                if(restPhase>=1.65f){
                    int from=side;state=REST_HOP;restPhase=0;reveal=1;side=0;
                    launchFromEdge(from,dx,dy,tilt);rollImmunity=1.5f;rollTurns=0;
                }break;
            case REST_HOP:
                restPhase+=dt;
                if(settleGravity(dt,maxX,maxY,dx,dy,tilt)){
                    state=LAND;landTime=.24f;vy=vx=0;side=0;rollImmunity=Math.max(rollImmunity,1.1f);
                }
                break;
            case SULK:
                if(!settleGravity(dt,maxX,maxY,dx,dy,tilt))return;
                sulkTime-=dt;restPhase+=dt;
                if(sulkTime<=0){
                    sulkTime=0;state=IDLE;reveal=1;side=0;rollImmunity=1.3f;rollTurns=0;
                    angle=0;forceFloorFall=false;
                }break;
        }
    }
    private void orient(float dt,float dx,float dy,boolean tilt){
        if(!tilt||Math.hypot(dx,dy)<.9){dx=0;dy=1;}
        // Internal tangent for supported walking; the renderer stays upright in V2.7.
        float target=(float)-Math.toDegrees(Math.atan2(dx,dy));
        float difference=wrap(target-supportAngle);
        supportAngle+=difference*(1f-(float)Math.exp(-dt*12f));
        if(Math.abs(supportAngle)>720)supportAngle=wrap(supportAngle);
    }
    private int contacts(float mx,float my){
        int s=0;
        if(x<=.35f)s|=SUPPORT_LEFT;if(x>=mx-.35f)s|=SUPPORT_RIGHT;
        if(y<=.35f)s|=SUPPORT_TOP;if(y>=my-.35f)s|=SUPPORT_BOTTOM;
        return s;
    }
    private void updateContacts(float mx,float my,boolean animate){
        int old=supportEdge,n=contacts(mx,my);
        supportEdge=n;
        if(n!=0&&n!=old){
            if(animate){
                // A change of supporting surface and a blocked corner are separate reactions.
                if(Integer.bitCount(n)>1)edgeAnim=EDGE_CORNER;
                else if(lastSupport!=0&&lastSupport!=n)edgeAnim=EDGE_CHANGE;
                else edgeAnim=EDGE_HIT;
                edgeAnimTime=edgeAnim==EDGE_CORNER?1.15f:.85f;
            }
            lastSupport=n;
        }
    }
    private void fallStep(float dt,float mx,float my,float dx,float dy,boolean tilt){
        state=FALL;angle=0;
        if(settleGravity(dt,mx,my,dx,dy,tilt&&!forceFloorFall)){
            state=LAND;landTime=.26f;vx=vy=0;rollImmunity=Math.max(rollImmunity,.9f);forceFloorFall=false;
        }
    }
    private void floorStep(float dt,float mx,float my){
        if(state==FALL||y<my-.3f){fallStep(dt,mx,my,0,1,false);return;}
        y=my;vy=0;
        float target=0;if(autoTime>0){autoTime=Math.max(0,autoTime-dt);target=autoDir*autoSpeed;}
        vx+=(target-vx)*(1f-(float)Math.exp(-dt*8f));if(Math.abs(vx)<1)vx=0;
        float nx=x+vx*dt;
        if(nx<=0||nx>=mx){if(autoTime>0&&((nx<=0&&autoDir<0)||(nx>=mx&&autoDir>0)))autoDir=-autoDir;vx=0;}
        x=clamp(nx,0,mx);state=Math.abs(vx)>115?RUN:Math.abs(vx)>5?WALK:IDLE;
        angle=0;rollTurns=Math.max(0,rollTurns-dt*.10f);
    }
    private void tiltStep(float dt,float mx,float my,float dx,float dy,float gyro){
        if(state==FALL){fallStep(dt,mx,my,dx,dy,true);return;}
        if(contacts(mx,my)==0&&state==IDLE){state=FALL;markUnsettled();fallStep(dt,mx,my,dx,dy,true);return;}
        float raw=(float)Math.hypot(dx,dy);
        if(raw<.9f&&y<my-.3f){state=FALL;vx=vy=0;markUnsettled();fallStep(dt,mx,my,0,1,false);return;}
        // Cancel every wall's outward normal component. Tangential gravity moves
        // the pet along floors, ceilings and vertical walls equally.
        if(x<=.3f&&dx<0)dx=0;
        if(x>=mx-.3f&&dx>0)dx=0;
        if(y<=.3f&&dy<0)dy=0;
        if(y>=my-.3f&&dy>0)dy=0;
        float magnitude=(float)Math.hypot(dx,dy),tx=0,ty=0;
        boolean roll=magnitude>6.4f&&rollImmunity<=0;
        if(magnitude>1.15f){
            float speed=roll?260+clamp((magnitude-6.4f)*25,0,100):(magnitude>3.7f?165:72);
            if(rollImmunity>0&&magnitude>6.4f)speed=180;
            tx=dx/magnitude*speed;ty=dy/magnitude*speed;
        }
        if(autoTime>0){
            autoTime=Math.max(0,autoTime-dt);
            if(magnitude<=1.15f){
                float theta=(float)Math.toRadians(supportAngle);
                tx=(float)Math.cos(theta)*autoSpeed*autoDir;
                ty=(float)Math.sin(theta)*autoSpeed*autoDir;
            }
        }
        float ox=x,oy=y,force=1f-(float)Math.exp(-dt*(roll?7f:8f));
        vx+=(tx-vx)*force;vy+=(ty-vy)*force;
        float nx=x+vx*dt,ny=y+vy*dt;
        boolean blocked=false;
        if(nx<=0){nx=0;if(vx<0){vx=0;blocked=true;}}
        if(nx>=mx){nx=mx;if(vx>0){vx=0;blocked=true;}}
        if(ny<=0){ny=0;if(vy<0){vy=0;blocked=true;}}
        if(ny>=my){ny=my;if(vy>0){vy=0;blocked=true;}}
        if(blocked&&autoTime>0&&magnitude<=1.15f)autoDir=-autoDir;
        x=nx;y=ny;float movedX=x-ox,movedY=y-oy,distance=(float)Math.hypot(movedX,movedY);
        if(roll&&distance>.015f){
            state=ROLL;
            float direction=Math.abs(movedX)>.015f?Math.signum(movedX):Math.signum(movedY);
            float rotation=distance*2.05f*direction+clamp(gyro,-4,4)*dt*16;
            angle+=rotation;rollTurns+=Math.abs(rotation)/360f;
            if(rollTurns>=4.5f){rest(18);return;}
        }else{
            float speed=(float)Math.hypot(vx,vy);
            state=distance>.002f?(speed>115?RUN:speed>5?WALK:IDLE):IDLE;
            angle=0;rollTurns=Math.max(0,rollTurns-dt*.10f);
        }
    }
    void step(float dt,float maxX,float maxY,float gx,float gyro,boolean tilt,boolean pause){
        step(dt,maxX,maxY,gx,0,gyro,tilt,pause);
    }
    void step(float dt,float maxX,float maxY,float gx,float gy,float gyro,boolean tilt,boolean pause){
        dt=clamp(finite(dt),.001f,.05f);maxX=Math.max(0,finite(maxX));maxY=Math.max(0,finite(maxY));
        x=clamp(finite(x),0,maxX);y=clamp(finite(y),0,maxY);
        shakeCooldown=Math.max(0,shakeCooldown-dt);rollImmunity=Math.max(0,rollImmunity-dt);
        edgeAnimTime=Math.max(0,edgeAnimTime-dt);if(edgeAnimTime==0)edgeAnim=EDGE_NONE;
        float dx=tilt?-finite(gx):0,dy=tilt?finite(gy):1;
        lastDx=dx;lastDy=dy;lastTilt=tilt;
        orient(dt,dx,dy,tilt);
        if(resting()){restStep(dt,maxX,maxY,dx,dy,tilt,pause);updateContacts(maxX,maxY,false);return;}
        if(peekingTransition()){peekStep(dt,maxX,maxY,dx,dy,tilt);updateContacts(maxX,maxY,false);return;}
        if(state==PEEK||state==LIFT){updateContacts(maxX,maxY,false);return;}
        // A host-visible touch/menu may freeze normal motion. Stationary care and
        // sleep use settleOnly, which does not freeze an unsupported sprite.
        if(pause){updateContacts(maxX,maxY,false);return;}
        if(landTime>0){
            if(!stablePosition(maxX,maxY,dx,dy,tilt)){landTime=0;state=FALL;markUnsettled();fallStep(dt,maxX,maxY,dx,dy,tilt);}
            else{landTime=Math.max(0,landTime-dt);vx=vy=0;state=LAND;settled=true;}
            updateContacts(maxX,maxY,tilt);return;
        }
        if(!tilt&&desktopBall())desktopBallStep(dt,maxX,maxY);else if(!tilt)floorStep(dt,maxX,maxY);else tiltStep(dt,maxX,maxY,dx,dy,finite(gyro));
        x=clamp(x,0,maxX);y=clamp(y,0,maxY);updateContacts(maxX,maxY,tilt&&!resting());
        if(state!=FALL&&!resting()){settled=stablePosition(maxX,maxY,dx,dy,tilt)&&Math.hypot(vx,vy)<4f;settling=false;}
    }
}
