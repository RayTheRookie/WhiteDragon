package com.peachice.whitedragon;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * A deterministic, platform-independent game clock. Logical coordinates are dp-like
 * world units (360 x 640); Canvas scaling and frame rate never change the physics.
 */
final class GameEngine {
    static final int BASKETBALL=0, ROPE=1, PINGPONG=2, FLAPPY=3; // mode 2 is air hockey.
    static final float HOCKEY_TOP=152,HOCKEY_BOTTOM=542,HOCKEY_MID=347,PUCK_R=9f,MALLET_R=22f,GOAL_HALF=59f;
    // Desktop pointer tracks the target within at most three 120Hz steps; swept physics remains active.
    static final float PLAYER_SPEED=18000f,AI_SPEED=265f,MAX_PUCK_SPEED=720f;
    static final int EASY=0,NORMAL=1,HARD=2;
    static final float[] HOCKEY_AI_SPEEDS={110f,AI_SPEED,365f};
    private static final float[] AI_REACTION={.52f,.14f,.06f};
    private static final float[] AI_JITTER={.18f,.10f,.045f};
    private static final float[] AI_AIM_ERROR={105f,25f,9f};
    static final int HOCKEY_WIN=5,HOCKEY_SECONDS=90;
    static final float W=360f,H=640f, TOP=144f, FLOOR=549f, LEFT=22f, RIGHT=338f;
    static final float STEP=1f/120f;
    static final float FLAP_TOP=151f,FLAP_BOTTOM=542f,FLAP_X=102f,FLAP_R=12f,PIPE_W=47f,PIPE_SPACE=180f;
    static final float FLAP_G=650f,FLAP_UP=-292f,FLAP_MAX_FALL=390f;
    static final float BALL_R=11f, HOOP_HALF=27f, HOOP_X_LEFT=54f, HOOP_X_RIGHT=306f;
    private static final float BASKET_G=570f, ROPE_G=1100f, JUMP_V=412f;
    final int mode,difficulty;
    final List<Ball> balls=new ArrayList<>();
    final List<Pipe> pipes=new ArrayList<>();
    final Random random;
    boolean finished;
    int score, actions, streak, lives=3, baskets;
    float elapsed=0, leftRimY=255, rightRimY=310, ropePhase=.20f, jumpHeight=0, jumpVelocity=0;
    float puckX=180f,puckY=HOCKEY_MID,puckVX,puckVY;
    float playerX=180f,playerY=HOCKEY_BOTTOM-38f,playerTargetX=180f,playerTargetY=HOCKEY_BOTTOM-38f;
    float aiX=180f,aiY=HOCKEY_TOP+38f,aiTargetX=180f,aiTargetY=HOCKEY_TOP+38f;
    int aiScore=0;
    float nextAiDecision=0,serveUntil=0,stillTime=0;
    private int cornerId=0;
    private float cornerTime=0,aiRetreatUntil=0;
    String event=""; float eventEnd=0, petHitEnd=0, nextSpawn=0;
    float flapY=(FLAP_TOP+FLAP_BOTTOM)/2f,flapVY=-60f,flapCooldown=0,flapPoseEnd=0;
    int flapCount=0;
    static final int SHIELD=1,SLOW=2,STAR=3;
    static final float PICKUP_R=10f;
    int collisions=0,pickups=0;
    boolean shield=false;
    float slowUntil=0,flapShieldFlashUntil=0;
    private float nextPickupTime=7;
    private int pickupOrdinal=0;
    private float lastGapCenter=(FLAP_TOP+FLAP_BOTTOM)/2f;
    private double accumulator=0;
    private long ticks=0;

    static final class Ball {
        float x,y,vx,vy, tapCooldown;
        Ball(float x,float y,float vx,float vy){this.x=x;this.y=y;this.vx=vx;this.vy=vy;}
    }
    static final class Pipe {
        float x;
        final float gapCenter,gapHeight;
        boolean passed,shieldBypassed;
        int pickupKind=0;
        boolean pickupTaken;
        float pickupY;
        Pipe(float x,float center,float height){this.x=x;gapCenter=center;gapHeight=height;}
        float gapTop(){return gapCenter-gapHeight/2;}
        float gapBottom(){return gapCenter+gapHeight/2;}
    }
    GameEngine(int mode,long seed) { this(mode,seed,EASY); }
    GameEngine(int mode,long seed,int difficulty) {
        if(mode<BASKETBALL||mode>FLAPPY) throw new IllegalArgumentException("Unknown game");
        this.mode=mode;this.difficulty=Math.max(EASY,Math.min(HARD,difficulty));
        random=new Random(seed);
        if(mode==BASKETBALL){
            leftRimY=224+random.nextFloat()*117;
            rightRimY=224+random.nextFloat()*117;
            spawnBasketball();
            nextSpawn=6.2f;
        } else if(mode==PINGPONG) {
            serveHockey(random.nextBoolean()?1:-1);
        } else if(mode==FLAPPY){
            spawnPipe(390);spawnPipe(390+PIPE_SPACE);
        }
    }
    long activeMs(){return Math.round(ticks*1000.0/120.0);}
    void advance(double seconds){
        if(finished||!Double.isFinite(seconds)||seconds<0) return;
        // Host caps the delta for dropped/excessively delayed frames. No physics leap.
        accumulator+=seconds;
        while(accumulator+1e-9>=1d/120d&&!finished){
            accumulator-=1d/120d; ticks++; elapsed=(float)(ticks/120.0);
            if(mode==BASKETBALL) basketStep(STEP);
            else if(mode==ROPE) ropeStep(STEP);
            else if(mode==PINGPONG) pingStep(STEP);
            else flappyStep(STEP);
        }
    }
    private static float clamp(float a,float lo,float hi){return Math.max(lo,Math.min(hi,a));}
    private static float dist2(float x,float y,float a,float b){float dx=x-a,dy=y-b;return dx*dx+dy*dy;}
    private void show(String s){event=s; eventEnd=elapsed+1.15f;}
    private void finish(String s){if(finished)return;finished=true;event=s;eventEnd=Float.POSITIVE_INFINITY;}
    private void spawnBasketball(){
        float toRight=random.nextBoolean()?1:-1;
        balls.add(new Ball(180+(random.nextFloat()-.5f)*35, 494, toRight*(65+random.nextFloat()*72), -410-random.nextFloat()*30));
        petHitEnd=elapsed+.38f;
    }
    private void basketStep(float dt){
        // Hoop crossing must be on a downward trajectory, above->below, and the whole ball fits.
        for(int i=balls.size()-1;i>=0;i--){
            Ball b=balls.get(i); b.tapCooldown=Math.max(0,b.tapCooldown-dt);
            float px=b.x,py=b.y;
            b.vy+=BASKET_G*dt;b.x+=b.vx*dt;b.y+=b.vy*dt;
            if(b.x<LEFT+BALL_R){b.x=LEFT+BALL_R;b.vx=Math.abs(b.vx)*.78f;}
            if(b.x>RIGHT-BALL_R){b.x=RIGHT-BALL_R;b.vx=-Math.abs(b.vx)*.78f;}
            if(b.y<TOP+BALL_R){b.y=TOP+BALL_R;b.vy=Math.abs(b.vy)*.74f;}
            int hoop=scoredHoop(px,py,b.x,b.y,b.vy,leftRimY,rightRimY);
            if(hoop!=0){
                balls.remove(i); baskets++; score+=2;show(baskets%3==0?"哇，连着投进去好几颗！":"好准呀，进去了！");
                if(hoop<0) leftRimY=214+random.nextFloat()*148;
                else rightRimY=214+random.nextFloat()*148;
                nextSpawn=Math.min(nextSpawn,elapsed+.48f);
                continue;
            }
            rimBounce(b,HOOP_X_LEFT-HOOP_HALF,leftRimY);
            rimBounce(b,HOOP_X_LEFT+HOOP_HALF,leftRimY);
            rimBounce(b,HOOP_X_RIGHT-HOOP_HALF,rightRimY);
            rimBounce(b,HOOP_X_RIGHT+HOOP_HALF,rightRimY);
            if(b.y+BALL_R>=FLOOR){
                balls.remove(i); lives--;
                if(lives<=0){finish("球落地啦，休息一下吧！");return;}
                show("哎呀，没托住那颗。"); nextSpawn=Math.min(nextSpawn,elapsed+.65f);
            }
        }
        if(elapsed>=45){finish("时间到！");return;}
        // One to two balls: new throws begin only after some progress, never flood the court.
        if((balls.isEmpty()|| (baskets>=1&&balls.size()<2))&&elapsed>=nextSpawn){
            spawnBasketball();nextSpawn=elapsed+(baskets>=3?4.5f:6.0f);
        }
    }
    static int scoredHoop(float x0,float y0,float x1,float y1,float vy,float ly,float ry){
        if(vy<=0||y1<=y0)return 0;
        if(crosses(x0,y0,x1,y1,HOOP_X_LEFT,ly))return -1;
        if(crosses(x0,y0,x1,y1,HOOP_X_RIGHT,ry))return 1;
        return 0;
    }
    private static boolean crosses(float x0,float y0,float x1,float y1,float hx,float hy){
        if(y0>=hy||y1<hy)return false;
        float at=(hy-y0)/(y1-y0);
        float x=x0+(x1-x0)*at;
        return Math.abs(x-hx)<HOOP_HALF-BALL_R-2;
    }
    private static void rimBounce(Ball b,float x,float y){
        final float reach=BALL_R+3.0f;
        float dx=b.x-x,dy=b.y-y,d2=dx*dx+dy*dy;
        if(d2>=reach*reach) return;
        float d=(float)Math.sqrt(d2);
        float nx=d>.0001f?dx/d:0,ny=d>.0001f?dy/d:-1;
        b.x=x+nx*reach;b.y=y+ny*reach;
        float dot=b.vx*nx+b.vy*ny;
        if(dot<0){b.vx-=1.72f*dot*nx;b.vy-=1.72f*dot*ny;}
    }

    // The rope reaches the ground at each cycle boundary. A ballistic jump must
    // clear it at that exact instant, not simply register a tap in the right window.
    float ropePeriod(){return Math.max(.81f,1.49f-streak*.025f);}
    private void ropeStep(float dt){
        float before=jumpHeight;
        if(jumpHeight>0||jumpVelocity>0){
            jumpVelocity-=ROPE_G*dt;
            jumpHeight+=jumpVelocity*dt;
            if(jumpHeight<=0){jumpHeight=0;jumpVelocity=0;}
        }
        float prevPhase=ropePhase;
        ropePhase+=dt/ropePeriod();
        if(ropePhase>=1f){
            float t=(1f-prevPhase)/(ropePhase-prevPhase);
            float heightAtPass=before+(jumpHeight-before)*t;
            ropePhase-=1;
            if(heightAtPass>=30f){
                actions++;streak++;score++;
                int bonus=(streak%20==0?10:(streak%10==0?5:(streak%5==0?2:0)));
                score+=bonus;
                show(bonus>0?"哇，连着跳了好多下！":"嘿咻，绳子过去啦！");
            }else{finish("呜，刚刚绳子碰到脚啦。");return;}
        }
        if(elapsed>=180)finish("坚持了整整三分钟！");
    }

    private void serveHockey(int towardPlayer){
        puckX=180f;puckY=HOCKEY_MID;
        puckVX=(random.nextFloat()-.5f)*110f;puckVY=(towardPlayer>=0?1:-1)*205f;
        serveUntil=elapsed+.65f;stillTime=0;cornerId=0;cornerTime=0;aiRetreatUntil=0;
    }
    /** Player target is bounded to their own half; input does not teleport the mallet. */
    boolean drag(float x,float y){
        if(mode!=PINGPONG||finished||!Float.isFinite(x)||!Float.isFinite(y))return false;
        playerTargetX=clamp(x,LEFT+MALLET_R,RIGHT-MALLET_R);
        playerTargetY=clamp(y,HOCKEY_MID+MALLET_R,HOCKEY_BOTTOM-MALLET_R);
        return true;
    }
    private static float[] paddleVelocity(float x,float y,float tx,float ty,float speed,float dt){
        float vx=(tx-x)/dt,vy=(ty-y)/dt,n=(float)Math.hypot(vx,vy);
        if(n>speed){vx*=speed/n;vy*=speed/n;}
        return new float[]{vx,vy};
    }
    static boolean inGoal(float x){return Math.abs(x-W/2)<GOAL_HALF-PUCK_R;}
    /** Earliest impact between a moving puck and a moving mallet, in seconds. */
    static float sweptContact(float rx,float ry,float vx,float vy,float radius,float remaining){
        float aa=vx*vx+vy*vy,bb=rx*vx+ry*vy,cc=rx*rx+ry*ry-radius*radius;
        if(cc<=0f)return bb<0f?0f:Float.POSITIVE_INFINITY;
        if(aa<=.00001f||bb>=0f)return Float.POSITIVE_INFINITY;
        float d=bb*bb-aa*cc;
        if(d<0f)return Float.POSITIVE_INFINITY;
        float t=(-bb-(float)Math.sqrt(d))/aa;
        return t>=0&&t<=remaining?t:Float.POSITIVE_INFINITY;
    }
    private void capPuck(){
        float speed=(float)Math.hypot(puckVX,puckVY);
        if(speed>MAX_PUCK_SPEED){puckVX*=MAX_PUCK_SPEED/speed;puckVY*=MAX_PUCK_SPEED/speed;}
    }
    private void reflectPaddle(float mx,float my,float mvx,float mvy,boolean player){
        float nx=puckX-mx,ny=puckY-my,d=(float)Math.hypot(nx,ny);
        if(d<.001f){nx=0;ny=player?-1:1;}else{nx/=d;ny/=d;}
        float reach=MALLET_R+PUCK_R+.06f;
        puckX=mx+nx*reach;puckY=my+ny*reach;
        float rel=(puckVX-mvx)*nx+(puckVY-mvy)*ny;
        if(rel<0){
            puckVX-=1.96f*rel*nx;puckVY-=1.96f*rel*ny;capPuck();
            if(player){actions++;streak++;petHitEnd=elapsed+.2f;}
        }
    }
    private void goal(boolean player){
        if(player){score++;show("哇，这球爸爸打得好准！");}else{aiScore++;show("嘿嘿，这颗球归我啦！");}
        if(score>=HOCKEY_WIN||aiScore>=HOCKEY_WIN){finish(score>aiScore?"漂亮，你赢了！":"小龙赢啦，下次再战！");return;}
        serveHockey(player? -1:1);
    }
    /** A trapped puck can have high nominal speed because contact and rail projection
     * repeatedly undo its motion. Track residence in the actual corner, not speed. */
    private int puckCorner(){
        int side=puckX<=LEFT+PUCK_R+30?1:puckX>=RIGHT-PUCK_R-30?2:0;
        if(side==0)return 0;
        if(puckY<=HOCKEY_TOP+PUCK_R+30)return side;
        if(puckY>=HOCKEY_BOTTOM-PUCK_R-30)return side+2;
        return 0;
    }
    private void aiDecide(){
        // Back away from a jam instead of driving the mallet into the same
        // wall over and over. Move at the selected difficulty's ordinary speed.
        if(cornerId==1||cornerId==2){
            if(cornerTime>=.45f&&aiRetreatUntil<=elapsed&&
                dist2(aiX,aiY,puckX,puckY)<(MALLET_R+PUCK_R+20)*(MALLET_R+PUCK_R+20))
                aiRetreatUntil=elapsed+.8f;
            if(elapsed<aiRetreatUntil){
                aiTargetX=cornerId==1?LEFT+92:RIGHT-92;aiTargetY=HOCKEY_TOP+83;
                return;
            }
        }else aiRetreatUntil=0;
        if(elapsed<nextAiDecision)return;
        nextAiDecision=elapsed+AI_REACTION[difficulty]+random.nextFloat()*AI_JITTER[difficulty];
        float homeY=HOCKEY_TOP+42;
        if(difficulty==EASY){
            // Beginner reacts late and imperfectly; it cannot predict ricochets.
            // Follow the actual puck only once it's near the AI side of the table.
            // When the puck is below the center line, drift out toward the side:
            // this leaves a visible opening rather than auto-camping the goal.
            if(puckY<=HOCKEY_MID+18){
                aiTargetX=puckX+(random.nextFloat()-.5f)*AI_AIM_ERROR[difficulty];
                aiTargetY=puckY<HOCKEY_MID-25&&puckVY>-15?
                        clamp(puckY-28,homeY,HOCKEY_MID-28):homeY;
            }else{
                aiTargetX=W/2+(puckX-W/2)*.48f+(puckX<W/2?-45f:45f);
                aiTargetY=HOCKEY_TOP+76;
            }
        }else if(puckVY<-24&&puckY>homeY){
            // Predict the intercept on the defensive line, folded through side walls.
            float t=clamp((homeY-puckY)/puckVY,0,.70f), x=puckX+puckVX*t;
            float edge=LEFT+PUCK_R,span=RIGHT-LEFT-2*PUCK_R;
            float phase=(x-edge)%(2*span);if(phase<0)phase+=2*span;
            aiTargetX=edge+(phase>span?2*span-phase:phase)+(random.nextFloat()-.5f)*AI_AIM_ERROR[difficulty];
            aiTargetY=homeY;
        }else if(puckY<HOCKEY_MID-14){
            // Get above the puck, then strike toward the player's goal.
            aiTargetX=puckX+clamp((puckX-W/2)*.16f,-22f,22f);
            aiTargetY=puckY+(aiY<puckY-12?14:-22);
        }else{aiTargetX=W/2+(puckX-W/2)*.33f;aiTargetY=homeY;}
        aiTargetX=clamp(aiTargetX,LEFT+MALLET_R,RIGHT-MALLET_R);
        aiTargetY=clamp(aiTargetY,HOCKEY_TOP+MALLET_R,HOCKEY_MID-MALLET_R);
    }
    private void pingStep(float dt){
        if(elapsed>=HOCKEY_SECONDS){finish(score==aiScore?"时间到，平局！":score>aiScore?"时间到，你赢了！":"时间到，小龙赢啦！");return;}
        aiDecide();
        float[] pv=paddleVelocity(playerX,playerY,playerTargetX,playerTargetY,PLAYER_SPEED,dt);
        float[] av=paddleVelocity(aiX,aiY,aiTargetX,aiTargetY,HOCKEY_AI_SPEEDS[difficulty],dt);
        float remain=dt,px=playerX,py=playerY,ax=aiX,ay=aiY;
        if(elapsed>=serveUntil){
            capPuck();
            // Continuous collision: resolve earliest wall/goal/mallet event, then
            // consume remainder. Paddle centers move linearly through the same step.
            for(int i=0;i<8&&remain>1e-6f&&!finished;i++){
                float best=remain,hit=0;
                if(puckVX<0){float t=(LEFT+PUCK_R-puckX)/puckVX;if(t>=0&&t<=best){best=t;hit=1;}}
                if(puckVX>0){float t=(RIGHT-PUCK_R-puckX)/puckVX;if(t>=0&&t<=best){best=t;hit=2;}}
                if(puckVY<0){
                    float wall=HOCKEY_TOP+PUCK_R;
                    float t=(wall-puckY)/puckVY;
                    if(t>=0&&t<=best&&!inGoal(puckX+puckVX*t)){best=t;hit=3;}
                    float g=(HOCKEY_TOP-puckY)/puckVY;
                    if(g>=0&&g<=best&&inGoal(puckX+puckVX*g)){best=g;hit=5;}
                }
                if(puckVY>0){
                    float wall=HOCKEY_BOTTOM-PUCK_R;
                    float t=(wall-puckY)/puckVY;
                    if(t>=0&&t<=best&&!inGoal(puckX+puckVX*t)){best=t;hit=4;}
                    float g=(HOCKEY_BOTTOM-puckY)/puckVY;
                    if(g>=0&&g<=best&&inGoal(puckX+puckVX*g)){best=g;hit=6;}
                }
                float reach=MALLET_R+PUCK_R;
                float t=sweptContact(puckX-px,puckY-py,puckVX-pv[0],puckVY-pv[1],reach,best);
                if(t<=best){best=t;hit=7;}
                t=sweptContact(puckX-ax,puckY-ay,puckVX-av[0],puckVY-av[1],reach,best);
                if(t<=best){best=t;hit=8;}
                puckX+=puckVX*best;puckY+=puckVY*best;
                px+=pv[0]*best;py+=pv[1]*best;ax+=av[0]*best;ay+=av[1]*best;remain-=best;
                if(hit==0)break;
                if(hit==1){puckX=LEFT+PUCK_R+.01f;puckVX=Math.abs(puckVX)*.97f;}
                else if(hit==2){puckX=RIGHT-PUCK_R-.01f;puckVX=-Math.abs(puckVX)*.97f;}
                else if(hit==3){puckY=HOCKEY_TOP+PUCK_R+.01f;puckVY=Math.abs(puckVY)*.97f;}
                else if(hit==4){puckY=HOCKEY_BOTTOM-PUCK_R-.01f;puckVY=-Math.abs(puckVY)*.97f;}
                else if(hit==5||hit==6){goal(hit==5);break;}
                else if(hit==7)reflectPaddle(px,py,pv[0],pv[1],true);
                else if(hit==8)reflectPaddle(ax,ay,av[0],av[1],false);
                // Make progress on a grazing t=0 event without introducing a large leap.
                if(best<1e-5f)remain=Math.max(0f,remain-.00001f);
            }
            // A moving mallet may separate a wedged puck beyond a wall; project
            // it back inside and preserve a reflecting direction.
            if(puckX<LEFT+PUCK_R){puckX=LEFT+PUCK_R;puckVX=Math.abs(puckVX)*.97f;}
            if(puckX>RIGHT-PUCK_R){puckX=RIGHT-PUCK_R;puckVX=-Math.abs(puckVX)*.97f;}
            if(puckY<HOCKEY_TOP){if(inGoal(puckX))goal(true);else{puckY=HOCKEY_TOP+PUCK_R;puckVY=Math.abs(puckVY);}}
            if(puckY>HOCKEY_BOTTOM){if(inGoal(puckX))goal(false);else{puckY=HOCKEY_BOTTOM-PUCK_R;puckVY=-Math.abs(puckVY);}}
            // Soft drag and a symmetric, score-free dead-ball rule. A corner
            // may chatter at nonzero speed forever, so count residence even
            // when nominal velocity is high. Allow time for the AI to retreat
            // and for real rebounds to escape before the usual center faceoff.
            puckVX*=.9995f;puckVY*=.9995f;
            if(elapsed>=serveUntil&&!finished){
                int corner=puckCorner();
                if(corner!=0&&corner==cornerId)cornerTime+=dt;
                else{cornerId=corner;cornerTime=0;aiRetreatUntil=0;}
                if(Math.hypot(puckVX,puckVY)<22f)stillTime+=dt;else stillTime=0f;
                if(cornerTime>1.8f||stillTime>2f){
                    // This is a neutral faceoff, not a goal, and neither side
                    // gets a scoring/velocity advantage from a jam.
                    show("球卡住啦，这算死球，重新发吧。");
                    serveHockey(random.nextBoolean()?1:-1);
                }
            }
        }
        playerX=clamp(playerX+pv[0]*dt,LEFT+MALLET_R,RIGHT-MALLET_R);
        playerY=clamp(playerY+pv[1]*dt,HOCKEY_MID+MALLET_R,HOCKEY_BOTTOM-MALLET_R);
        aiX=clamp(aiX+av[0]*dt,LEFT+MALLET_R,RIGHT-MALLET_R);
        aiY=clamp(aiY+av[1]*dt,HOCKEY_TOP+MALLET_R,HOCKEY_MID-MALLET_R);
    }


    /** Difficulty is driven only by active time. Stars do not accelerate it. */
    float flapDifficulty(){return clamp(elapsed/95f,0,1);}
    float flapBaseSpeed(){return 120f+126f*flapDifficulty();}
    float flapScrollSpeed(){return flapBaseSpeed()*(elapsed<slowUntil?.64f:1f);}
    float flapGapHeight(){return 158f-54f*flapDifficulty();}
    private void spawnPipe(float x){
        float gap=flapGapHeight();
        float lo=FLAP_TOP+gap/2+23f,hi=FLAP_BOTTOM-gap/2-23f;
        float delta=pipes.isEmpty()&&actions==0?(random.nextFloat()-.5f)*52f:(random.nextFloat()-.5f)*(116f-40f*flapDifficulty());
        float center=clamp(lastGapCenter+delta,lo,hi);
        Pipe pipe=new Pipe(x,center,gap);
        if(elapsed>=nextPickupTime){
            // Rotate pickup kinds with a randomized initial offset, so every
            // sustained run encounters each kind. The items are inside safe gaps.
            if(pickupOrdinal==0)pickupOrdinal=random.nextInt(3)+3;
            pipe.pickupKind=1+(pickupOrdinal++%3);
            pipe.pickupY=center+(random.nextFloat()-.5f)*Math.min(30f,gap/3);
            nextPickupTime=elapsed+7+random.nextFloat()*3;
        }
        pipes.add(pipe);lastGapCenter=center;
    }
    private void collect(Pipe pipe){
        pipe.pickupTaken=true;pickups++;
        if(pipe.pickupKind==SHIELD){shield=true;show("有护盾啦，这下能挡一次碰撞！");}
        else if(pipe.pickupKind==SLOW){slowUntil=elapsed+5;show("咦，沙漏让云朵慢下来了！");}
        else if(pipe.pickupKind==STAR){score+=3;show("捡到亮晶晶的小星星啦！");}
    }
    private boolean absorbFlapCrash(){
        if(!shield){collisions++;return false;}
        shield=false;flapShieldFlashUntil=elapsed+.65f;show("护盾挡住啦！");return true;
    }
    private static float pointRectDistance2(float x,float y,float l,float t,float r,float b){
        float dx=Math.max(l-x,Math.max(0,x-r)),dy=Math.max(t-y,Math.max(0,y-b));return dx*dx+dy*dy;
    }
    private static float pointSegmentDistance2(float x,float y,float x0,float y0,float x1,float y1){
        float dx=x1-x0,dy=y1-y0,n=dx*dx+dy*dy;
        float at=n>1e-9f?clamp(((x-x0)*dx+(y-y0)*dy)/n,0,1):0;
        return dist2(x,y,x0+at*dx,y0+at*dy);
    }
    /** Exact continuous test for a circle following a segment against a rectangle.
     * Rounded-corner distance (not a harsh expanded AABB) makes grazes fair. */
    static boolean sweptCircleRect(float x0,float y0,float x1,float y1,float l,float t,float r,float b,float radius){
        if(r<l||b<t||radius<0)return false;
        float dx=x1-x0,dy=y1-y0,enter=0,exit=1;
        // Segment/rectangle slab intersection.
        boolean intersects=true;
        if(Math.abs(dx)<1e-8f){if(x0<l||x0>r)intersects=false;}
        else{float q0=(l-x0)/dx,q1=(r-x0)/dx;enter=Math.max(enter,Math.min(q0,q1));exit=Math.min(exit,Math.max(q0,q1));}
        if(Math.abs(dy)<1e-8f){if(y0<t||y0>b)intersects=false;}
        else{float q0=(t-y0)/dy,q1=(b-y0)/dy;enter=Math.max(enter,Math.min(q0,q1));exit=Math.min(exit,Math.max(q0,q1));}
        if(intersects&&enter<=exit)return true;
        // Otherwise nearest points are an endpoint against the rectangle, or a
        // rectangle corner against the segment (covers parallel near-grazes).
        float distance=Math.min(pointRectDistance2(x0,y0,l,t,r,b),pointRectDistance2(x1,y1,l,t,r,b));
        distance=Math.min(distance,pointSegmentDistance2(l,t,x0,y0,x1,y1));
        distance=Math.min(distance,pointSegmentDistance2(l,b,x0,y0,x1,y1));
        distance=Math.min(distance,pointSegmentDistance2(r,t,x0,y0,x1,y1));
        distance=Math.min(distance,pointSegmentDistance2(r,b,x0,y0,x1,y1));
        return distance<=radius*radius;
    }
    private void flappyStep(float dt){
        float oldY=flapY;
        float physicsDt=dt*(elapsed<slowUntil?.64f:1);
        flapCooldown=Math.max(0,flapCooldown-physicsDt);
        flapVY=Math.min(FLAP_MAX_FALL,flapVY+FLAP_G*physicsDt);
        flapY+=flapVY*physicsDt;
        if(flapY-FLAP_R<=FLAP_TOP||flapY+FLAP_R>=FLAP_BOTTOM){
            flapY=clamp(flapY,FLAP_TOP+FLAP_R,FLAP_BOTTOM-FLAP_R);
            if(!absorbFlapCrash()){finish("撞到边界啦，给翅膀歇一歇！");return;}
            // Bounce toward the playable space. A consumed shield cannot
            // repeatedly collide at the same boundary in the next tick.
            flapVY=flapY<(FLAP_TOP+FLAP_BOTTOM)/2?120f:-220f;
        }
        float travel=flapScrollSpeed()*dt;
        // Check all collisions before awarding a pass, so a crash on the trailing
        // edge never grants phantom points. Pipes move in the same fixed timestep.
        for(Pipe pipe:pipes){
            float oldX=pipe.x;pipe.x-=travel;
            float relOld=FLAP_X-oldX,relNew=FLAP_X-pipe.x;
            if(!pipe.shieldBypassed&&(sweptCircleRect(relOld,oldY,relNew,flapY,0,FLAP_TOP,PIPE_W,pipe.gapTop(),FLAP_R)
                    ||sweptCircleRect(relOld,oldY,relNew,flapY,0,pipe.gapBottom(),PIPE_W,FLAP_BOTTOM,FLAP_R))){
                if(!absorbFlapCrash()){finish("撞上云柱啦，再飞一次吧！");return;}
                pipe.shieldBypassed=true;
            }
            if(pipe.pickupKind!=0&&!pipe.pickupTaken&&pointSegmentDistance2(PIPE_W/2,pipe.pickupY,relOld,oldY,relNew,flapY)<=
                    (FLAP_R+PICKUP_R)*(FLAP_R+PICKUP_R))collect(pipe);
        }
        for(int i=pipes.size()-1;i>=0;i--){
            Pipe pipe=pipes.get(i);
            if(!pipe.passed&&pipe.x+PIPE_W<FLAP_X-FLAP_R){
                pipe.passed=true;
                if(!pipe.shieldBypassed){score++;actions++;streak=actions;if(elapsed>=eventEnd)show("从云缝里飞过去啦！");}
            }
            if(pipe.x+PIPE_W<10)pipes.remove(i);
        }
        if(pipes.isEmpty())spawnPipe(GameEngine.RIGHT+PIPE_SPACE);
        else if(pipes.get(pipes.size()-1).x<GameEngine.RIGHT)spawnPipe(pipes.get(pipes.size()-1).x+PIPE_SPACE);
        if(elapsed>=180)finish("飞了三分钟！小龙的翅膀好有力！");
    }

    /** Coordinates are already transformed from host view space into logical world. */
    boolean tap(float x,float y){
        if(finished||!Float.isFinite(x)||!Float.isFinite(y))return false;
        if(mode==BASKETBALL){
            Ball hit=null;float best=29f*29f;
            for(Ball b:balls){float d=dist2(x,y,b.x,b.y);if(d<=best&&b.tapCooldown<=0){hit=b;best=d;}}
            if(hit==null)return false;
            // The impulse points away from the contact. Tapping below the ball sends
            // it higher; touching either flank steers it. Gentle side bias aids small targets.
            float aim=hit.x<W/2?HOOP_X_LEFT:HOOP_X_RIGHT;
            float steering=(hit.x-x)*9.0f;
            float bias=clamp((aim-hit.x)*.85f,-105,105);
            hit.vx=clamp(hit.vx*.48f+steering+bias*.70f,-270,270);
            float up=clamp(265+(y-hit.y)*7.2f,205,440);
            hit.vy=Math.min(hit.vy*.16f-up,-195f);hit.vy=Math.max(hit.vy,-475f);
            hit.tapCooldown=.15f;actions++;petHitEnd=elapsed+.24f;
            return true;
        }
        if(mode==ROPE){
            if(x<76||x>284||y<324||y>FLOOR+34||jumpHeight>.01f||jumpVelocity>0)return false;
            jumpVelocity=JUMP_V;petHitEnd=elapsed+.30f;
            return true;
        }
        if(mode==FLAPPY){
            if(x<15||x>345||y<139||y>559||flapCooldown>0)return false;
            flapVY=FLAP_UP;flapCooldown=.105f;flapPoseEnd=elapsed+.22f;flapCount++;
            return true;
        }
        return drag(x,y); // A tap sets a target position; only a real collision counts.
    }
}
