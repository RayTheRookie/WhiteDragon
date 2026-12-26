package com.peachice.whitedragon;
import java.util.Random;
final class IdleRoutineTest{
    static void ok(boolean condition,String detail){if(!condition)throw new AssertionError(detail);}
    static CareModel pet(){CareModel c=new CareModel();c.fullness=100;c.energy=90;return c;}
    static int choose(IdleRoutine p,CareModel c,Random r,long t){
        int k=-1;for(int i=0;i<50&&k<0;i++)k=p.tick(1000,true,c,t+i*1000L,r);return k;
    }
    public static void main(String[] args){
        long t=1000000000L;int[] seen=new int[3];
        for(int seed=0;seed<100;seed++){
            Random r=new Random(seed);IdleRoutine p=new IdleRoutine();CareModel c=pet();c.digest(t);
            for(int i=0;i<120;i++)ok(p.tick(1000,false,c,t,r)==-1,"blocked menu/sleep/game no activity");
            ok(p.tick(900000,true,c,t,r)==-1,"no scheduler stall or offline catchup");
            int food=c.fullness,money=c.coins,k=choose(p,c,r,t);
            ok(k>=0&&k<=2&&p.running(),"random visible idle task");seen[k]++;
            int old=c.knowledge+c.fitness;ok(old==0&&c.fullness<=food&&c.coins==money,"no initial reward");
            boolean done=false;
            for(int i=0;i<100&&!done;i++){ok(!p.shouldStop(c),"reserve buffer");ok(c.activityTick(k,1000,t+60000+i*1000L),"same care tick as manual");done=p.advance(1000);}
            ok(done&&c.knowledge+c.fitness>old&&c.coins==money,"timed auto task earns normal stats, no Token");
            p.stop(r);ok(!p.running(),"routine ends");
            for(int i=0;i<89;i++)ok(p.tick(1000,true,c,t+180000+i*1000L,r)==-1,"long idle break");
            c.fullness=20;int free=c.coins;
            for(int i=0;i<300;i++)ok(p.tick(1000,true,c,t+300000+i*1000L,r)==-1,"hungry no autonomous task");
            ok(c.coins==free&&c.fullness<=20,"never feed or buy anything autonomously");
        }
        ok(seen[0]>10&&seen[1]>10&&seen[2]>10,"all three choices represented");
        CareModel c=pet();c.energy=36;IdleRoutine p=new IdleRoutine();Random r=new Random(0);
        ok(choose(p,c,r,t)==CareModel.READ,"low energy excludes walk and training");
        c.fullness=24;ok(p.shouldStop(c),"food reserve stop");
        p.stop(r);ok(!p.advance(5000),"no reward after cancel");
        System.out.println("IdleRoutineTest: visible idle, finite sessions, all three activities, ordinary rewards, reserve stop, no auto feeding/tokens, cooldown and blocked/background checks passed.");
    }
}
