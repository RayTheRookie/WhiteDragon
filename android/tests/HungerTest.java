package com.peachice.whitedragon;

import java.util.Random;

/** Foreground-only hunger timers, bounded reversible stat losses and local reminder spacing. */
public final class HungerTest {
    private static void ok(boolean condition,String label){if(!condition)throw new AssertionError(label);}
    private static CareModel hungry(int fullness){
        CareModel m=new CareModel();m.fullness=fullness;m.affection=80;m.mood=80;m.fitness=80;m.health=80;return m;
    }
    private static void tick(CareModel m,long millis,boolean eligible){
        while(millis>0){long step=Math.min(100,millis);m.hungerTick(step,eligible);millis-=step;}
    }
    public static void main(String[] args){
        CareModel m=hungry(5);
        tick(m,360000,false);ok(m.hungerMillis==0&&m.affection==80&&m.health==80,"hidden/sleep/menu time paused");
        m.hungerTick(360000,true);ok(m.hungerMillis==0&&m.health==80,"scheduler stall never charged");
        m.digest(1000);m.digest(3600000);ok(m.hungerMillis==0&&m.health==80&&m.affection==80,"wall clock digestion alone does not penalize");
        int moodBase=m.mood;
        tick(m,CareModel.HUNGER_ANIM_DELAY-100,true);ok(m.hungerVisual()==0,"visual grace");
        tick(m,100,true);ok(m.hungerVisual()==2,"severe visual");
        tick(m,CareModel.HUNGER_GRACE-m.hungerMillis-100,true);ok(m.hungerPenaltySteps==0&&m.fitness==80,"stat grace");
        tick(m,100,true);ok(m.hungerPenaltySteps==1&&m.affection==79&&m.health==79&&m.fitness==79&&m.mood==moodBase-2,"first gentle stat loss");
        tick(m,CareModel.HUNGER_INTERVAL-100,true);ok(m.health==79,"inter-penalty cooldown");
        tick(m,100,true);ok(m.health==78&&m.affection==78&&m.fitness==78&&m.mood==moodBase-4,"second gentle stat loss");
        tick(m,3600000,true);ok(m.hungerPenaltySteps==6&&m.affection==74&&m.health==74&&m.fitness==74&&m.mood==moodBase-12,"episode losses capped");

        // A normal meal is atomic and restarts the local game clock. No
        // feeding refusal or simulated illness is caused by hungry grump.
        m.foodBag[15]=1;m.lastDigest=3600000;m.lastEnergy=3600000;
        ok(m.useFood(15,false,3600100)==1&&m.foodBag[15]==0&&m.fullness>=24,"meal succeeds");
        ok(m.hungerMillis==0&&m.hungerPenaltySteps==0&&m.hungerNextNotice==CareModel.HUNGER_FIRST_NOTICE&&m.hungerVisual()==0&&m.health>74,"meal restores state");
        m.fullness=25;tick(m,600000,true);ok(m.hungerMillis==0,"well fed never penalized");
        m.fullness=1;m.foodBag[9]=1;tick(m,120000,true);
        ok(m.useFood(9,false,3600200)==1&&m.hungerMillis==0,"small drink restarts hunger grace even if still a little hungry");

        // Test deterministic bounds for many low/fullness trajectories and seeds,
        // no repeat while panel/touch/sleep/game prevents expression.
        int grumps=0,tummy=0;
        for(int seed=0;seed<200;seed++){
            Random random=new Random(seed);
            CareModel test=hungry(seed%2==0?4:14);
            tick(test,CareModel.HUNGER_FIRST_NOTICE-100,true);
            ok(test.hungerNotice(true,random)==CareModel.HUNGER_NONE,"initial notice delay");
            tick(test,100,true);
            ok(test.hungerNotice(false,random)==CareModel.HUNGER_NONE,"no popup when ineligible");
            ok(test.hungerNotice(true,random)==CareModel.HUNGER_TUMMY,"first calm notice");
            for(int j=0;j<20;j++){
                long elapsed=test.hungerNextNotice-test.hungerMillis;
                long low=test.fullness<CareModel.HUNGER_SEVERE?50000:75000,high=low+35000;
                ok(elapsed>=low&&elapsed<=high,"bounded randomized interval");
                ok(test.hungerNotice(true,random)==CareModel.HUNGER_NONE,"no repeated notice");
                tick(test,elapsed,true);
                int notice=test.hungerNotice(true,random);
                ok(notice==CareModel.HUNGER_TUMMY||notice==CareModel.HUNGER_POUT,"notice delivered");
                if(notice==CareModel.HUNGER_POUT){ok(test.hungerMillis>=CareModel.HUNGER_GRACE,"pout requires prolonged hunger");grumps++;}else tummy++;
            }
            CareModel restored=hungry(test.fullness);
            restored.restoreHunger(test.hungerMillis,test.hungerNextNotice,test.hungerPenaltySteps);
            ok(restored.hungerMillis==test.hungerMillis&&restored.hungerNextNotice==test.hungerNextNotice&&restored.hungerPenaltySteps==test.hungerPenaltySteps,"persisted time restored");
            long prior=restored.hungerMillis;tick(restored,360000,false);ok(restored.hungerMillis==prior,"lock/resume no replay");
        }
        ok(grumps>100&&tummy>2000,"randomized varied expressions");
        System.out.println("PASS hunger: visible-time grace, capped stat decay, successful feeding reset, 4,000 bounded notices and no offline catch-up ("+grumps+" pouts / "+tummy+" tummy expressions)");
    }
}
