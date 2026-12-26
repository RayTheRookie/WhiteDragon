package com.peachice.whitedragon;

import java.util.Random;

/** V2.5 regression suite: local state machine, projected tilt, escape and recovery. */
public final class DragonV25PhysicsTest {
    static void require(boolean b,String name){if(!b)throw new AssertionError(name);}
    static final float MX=360,MY=600,DT=1f/60;
    static void tick(DragonPhysics p,float seconds){for(int i=0;i<Math.ceil(seconds/DT);i++)p.step(DT,MX,MY,0,0,0,false,false);}
    static void tilt(DragonPhysics p,float seconds,float gx,float gy){for(int i=0;i<Math.ceil(seconds/DT);i++)p.step(DT,MX,MY,gx,gy,0,true,false);}
    static void waitFor(DragonPhysics p,int state,float limit,String name){
        for(int i=0;i<Math.ceil(limit/DT)&&p.state!=state;i++)p.step(DT,MX,MY,0,0,0,false,false);
        require(p.state==state,name+": state="+p.state);
    }
    static boolean angleNear(float a,float b,float eps){float d=(a-b)%360;if(d>180)d-=360;if(d<-180)d+=360;return Math.abs(d)<eps;}
    public static void main(String[] args){
        dizziness();naturalRecovery();attempts();watchdog();fourEdges();drop();ordinaryPeek();fuzz();
        System.out.println("PASS V2.5: bounded and shake-extended dizziness/hidden durations, visible flee before concealment, edge peek/hop and forced watchdog, randomized 1–5 retries, drag/shake interruption, finite sulk, moderate four-edge motion and corner/edge events, internal support angle during lift/pause, fall/landing before rolling, manual peek and 150,000 randomized motion steps");
    }
    static void dizziness(){
        DragonPhysics p=new DragonPhysics(123);p.start(130,MY);p.rest(18);
        require(p.state==DragonPhysics.DIZZY&&p.reveal==1&&p.dizzyTime==DragonPhysics.DIZZY_BASE,"visible dizziness phase");
        float begin=p.dizzyTime,hidden=p.restTime;
        require(p.shake(1)&&p.dizzyTime>begin&&p.restTime>hidden,"shake extends visible + hidden");
        require(!p.shake(1),"cooldown rejects repeat sensor sample");
        tick(p,.8f);require(p.shake(.8f),"later shake accepted");
        float before=p.dizzyTime;float px=p.x;
        for(int i=0;i<60;i++)p.step(DT,MX,MY,0,0,0,false,true);
        require(Math.abs(p.dizzyTime-before)<.001f&&p.x==px,"held sprite doesn't flee");
        int count=p.attempts;
        require(p.interruptEscape(235,200,MX,MY)&&p.x==235&&p.y==200&&p.attempts==count,"drag while dizzy repositions without counting failure");
        float elapsed=0;
        while(p.state==DragonPhysics.DIZZY&&elapsed<40){
            p.shake(1);p.step(DT,MX,MY,0,0,0,false,false);elapsed+=DT;
        }
        require(p.state==DragonPhysics.REST_APPROACH&&elapsed<=31f,"dizziness remains bounded even with constant attempted shake");
        require(p.restTime<=DragonPhysics.HIDDEN_MAX&&p.restTime>=DragonPhysics.HIDDEN_MIN,"hidden plan bounded");
    }
    static void naturalRecovery(){
        DragonPhysics p=new DragonPhysics(2);p.start(260,MY);p.rest(12);
        waitFor(p,DragonPhysics.REST_APPROACH,10,"stagger before running");
        require(p.side==1&&p.reveal==1,"runs to nearest side visibly");
        float lastX=p.x;
        for(int i=0;i<100&&p.state==DragonPhysics.REST_APPROACH;i++){
            p.step(DT,MX,MY,0,0,0,false,false);
            require(p.x>=lastX-.01f&&p.reveal==1,"visible approaching edge");lastX=p.x;
        }
        require(p.state==DragonPhysics.REST_ENTER&&p.x==MX,"starts concealment only at edge");
        float last=p.reveal;
        while(p.state==DragonPhysics.REST_ENTER){
            p.step(DT,MX,MY,0,0,0,false,false);
            require(p.reveal<=last+.001f,"concealment monotonic");last=p.reveal;
        }
        require(p.state==DragonPhysics.REST&&p.reveal==0,"hidden");
        float hidden=p.restTime;require(!p.shake(1)&&p.restTime==hidden,"hidden sensor event ignored");
        waitFor(p,DragonPhysics.REST_EXIT,hidden+1,"automatic emergence");
        boolean half=false,hop=false;float previous=0;
        for(int i=0;i<200;i++){
            p.step(DT,MX,MY,0,0,0,false,false);
            if(p.state==DragonPhysics.REST_EXIT){require(p.reveal>=previous-.001f,"reveal monotonic");previous=p.reveal;half|=Math.abs(p.reveal-.46f)<.001f;}
            if(p.state==DragonPhysics.REST_HOP){hop=true;require(p.reveal==1,"full visible hop");}
            if(hop&&p.state==DragonPhysics.IDLE)break;
        }
        require(half&&hop&&p.state==DragonPhysics.IDLE&&p.x<MX&&p.y==MY,"peek pause, hop inward and land");
    }
    static void attempts(){
        boolean[] seen=new boolean[6];
        for(int seed=0;seed<200;seed++){
            DragonPhysics p=new DragonPhysics(seed);p.start(50,MY);p.rest(18);require(p.attemptLimit>=1&&p.attemptLimit<=5,"limit range");seen[p.attemptLimit]=true;
        }
        // PRNG starts with many adjacent seeds giving similar first values; mix seeds to cover all limits.
        Random seeds=new Random(42);
        for(int i=0;i<60;i++){DragonPhysics p=new DragonPhysics(seeds.nextLong());p.start(50,MY);p.rest(18);seen[p.attemptLimit]=true;}
        for(int i=1;i<=5;i++)require(seen[i],"limit "+i+" realizable");
        DragonPhysics p=new DragonPhysics(9);p.start(220,MY);p.rest(18);p.attemptLimit=3;
        waitFor(p,DragonPhysics.REST_APPROACH,10,"first run");
        p.moveDuringEscape(180,100,MX,MY);float x=p.x;
        for(int i=0;i<45;i++)p.step(DT,MX,MY,0,0,0,true,true);
        require(p.state==DragonPhysics.REST_APPROACH&&p.x==x,"drag pauses escape run");
        require(p.interruptEscape(200,80,MX,MY)&&p.attempts==1&&p.state==DragonPhysics.DIZZY,"drag obstruction charges one attempt");
        p.interruptEscape(200,80,MX,MY);require(p.attempts==1,"drag completion cannot charge again during dizziness");
        waitFor(p,DragonPhysics.REST_APPROACH,8,"retry after first failure");
        require(p.shake(.9f)&&p.attempts==2&&p.state==DragonPhysics.DIZZY,"shake during running counts failure");
        require(!p.shake(.9f)&&p.attempts==2,"continuous samples won't charge twice");
        waitFor(p,DragonPhysics.REST_APPROACH,8,"last retry");
        require(p.interruptEscape(170,MY,MX,MY)&&p.attempts==3&&p.state==DragonPhysics.SULK&&p.ignoring(),"all attempts failed, sulk once");
        x=p.x;p.lift(30,50,MX,MY);require(p.x==30&&p.ignoring(),"sulk can be physically moved but ignores social touch");
        int failed=p.attempts;require(!p.shake(1)&&p.interruptEscape(30,50,MX,MY)&&p.attempts==failed,"sulk drag does not add failed attempts");
        tick(p,28);require(!p.resting()&&!p.ignoring()&&p.state==DragonPhysics.IDLE,"sulk recovers");
    }
    static void watchdog(){
        DragonPhysics p=new DragonPhysics(4);p.start(65,MY);p.rest(18);
        waitFor(p,DragonPhysics.REST,15,"watchdog hidden");
        p.recall(MX,MY);require(p.state==DragonPhysics.REST_EXIT&&p.reveal==0,"recall hidden starts peek");
        tick(p,4);require(p.state==DragonPhysics.IDLE&&p.y==MY,"forced hidden recall completes");
        p.rest(18);p.recall(MX,MY);
        require(p.state==DragonPhysics.IDLE&&p.reveal==1,"visible recall never hides pet");
    }
    static void fourEdges(){
        DragonPhysics p=new DragonPhysics(6);p.start(MX*.5f,MY);
        // Moderate horizontal tilt reaches the floor/right corner without rolling.
        boolean corner=false,roll=false;
        for(int i=0;i<300;i++){p.step(DT,MX,MY,-3,0,0,true,false);corner|=p.edgeAnim==DragonPhysics.EDGE_CORNER;roll|=p.state==DragonPhysics.ROLL;}
        require(p.x==MX&&p.y==MY&&!roll&&corner,"moderate right corner");
        require((p.supportEdge&(DragonPhysics.RIGHT|DragonPhysics.BOTTOM))==(DragonPhysics.RIGHT|DragonPhysics.BOTTOM),"right bottom support");
        require(angleNear(p.supportAngle,-90,1),"internal support angle right");
        boolean change=false,topCorner=false;
        for(int i=0;i<720;i++){p.step(DT,MX,MY,0,-3,0,true,false);change|=p.edgeAnim==DragonPhysics.EDGE_CHANGE;topCorner|=p.edgeAnim==DragonPhysics.EDGE_CORNER;}
        require(p.x==MX&&p.y==0&&change&&topCorner,"ceiling and edge changes");
        require(angleNear(p.supportAngle,180,1),"internal support angle top");
        tilt(p,7,3,0);require(p.x==0&&p.y==0&&angleNear(p.supportAngle,90,1),"left top corner and internal support angle");
        tilt(p,12,0,3);require(p.x==0&&p.y==MY&&angleNear(p.supportAngle,0,1),"bottom left corner and lower gravity");
        // No fake roll at a wall holding the whole gravity component.
        p.start(180,MY);tilt(p,4,0,-9.8f);
        require(p.y==0&&p.state==DragonPhysics.IDLE&&angleNear(p.supportAngle,180,1),"top stationary when gravity blocked");
        p.start(180,MY);tilt(p,3,0,9.8f);
        require(p.y==MY&&p.state==DragonPhysics.IDLE&&p.rollTurns==0,"upright floor no fake roll");
    }
    static void drop(){
        DragonPhysics p=new DragonPhysics(1);p.start(170,MY);p.lift(210,200,MX,MY);
        for(int i=0;i<90;i++)p.step(DT,MX,MY,5,0,0,true,true);
        require(p.state==DragonPhysics.LIFT&&p.x==210&&p.y==200&&angleNear(p.supportAngle,90,1),"internal surface angle follows gravity even while lifted/paused");
        p.release(MX,MY,14);require(p.state==DragonPhysics.FALL,"released not a ball");
        boolean land=false,roll=false;
        for(int i=0;i<160&&!land;i++){
            p.step(DT,MX,MY,9,0,0,true,false);land|=p.state==DragonPhysics.LAND;roll|=p.state==DragonPhysics.ROLL;
        }
        require(land&&!roll&&p.x==0,"fall contacts left support before rolling");
        for(int i=0;i<40;i++){p.step(DT,MX,MY,0,-9,0,true,false);require(p.state!=DragonPhysics.ROLL,"post landing nonroll grace");}
        tick(p,2);require(p.y==MY&&p.state==DragonPhysics.IDLE,"non-tilt resumes floor");
        p.stroll(1,90);tick(p,1);require(p.x>0&&p.state==DragonPhysics.WALK,"ordinary walking preserved");
    }
    static void ordinaryPeek(){
        DragonPhysics p=new DragonPhysics(1);p.start(170,MY);p.lift(0,320,MX,MY);p.release(MX,MY,10);
        waitFor(p,DragonPhysics.PEEK,2,"drag to edge manual hide unchanged");
        require(!p.tapPeek(MX,MY)&&p.peekTalked,"first tap talks");
        require(p.tapPeek(MX,MY)&&p.state==DragonPhysics.PEEK_EXIT,"second tap returns");
        tick(p,4);require(p.state==DragonPhysics.IDLE&&p.x>0&&p.y==MY,"manual peek return");
    }
    static void fuzz(){
        DragonPhysics p=new DragonPhysics(8);Random r=new Random(765);p.start(180,MY);
        for(int i=0;i<150000;i++){
            float mx=60+r.nextFloat()*800,my=70+r.nextFloat()*1200;
            if(i%151==0){
                float xx=r.nextFloat()*mx,yy=r.nextFloat()*my;
                if(p.canInterruptEscape()){p.moveDuringEscape(xx,yy,mx,my);p.interruptEscape(xx,yy,mx,my);}
                else if(!p.resting()){p.lift(xx,yy,mx,my);p.release(mx,my,4);}
            }
            if(i%331==0&&p.state==DragonPhysics.PEEK){p.tapPeek(mx,my);p.tapPeek(mx,my);}
            if(i%29==0)p.shake(r.nextFloat());
            p.step(.001f+r.nextFloat()*.049f,mx,my,r.nextFloat()*20-10,r.nextFloat()*20-10,r.nextFloat()*8-4,true,false);
            require(Float.isFinite(p.x)&&Float.isFinite(p.y)&&p.x>=0&&p.x<=mx&&p.y>=0&&p.y<=my,"bounded position");
            require(Float.isFinite(p.supportAngle)&&Float.isFinite(p.angle)&&p.reveal>=0&&p.reveal<=1,"bounded/finite animation");
            require(!p.resting()||p.attempts<=p.attemptLimit,"bounded attempts");
        }
    }
}
