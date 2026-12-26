package com.peachice.whitedragon;

public final class TierBehaviorTest {
    static void check(boolean value,String label){if(!value)throw new AssertionError(label);}
    static void bounds(){
        for(int tier=0;tier<=3;tier++){
            for(int seed=0;seed<1000;seed++){
                DragonPhysics physics=new DragonPhysics(seed);
                physics.setTier(tier);physics.start(50,500);physics.rest(18);
                float min=physics.hiddenMin(),max=physics.hiddenMax();
                check(physics.restTime>=min&&physics.restTime<=max,"initial hidden bound tier "+tier);
                if(tier==0)check(physics.restTime==9,"Android 4.5.8 Free initial duration");
                check(physics.attemptLimit>=1&&physics.attemptLimit<=5,"attempt limit");
                physics.shake(1);
                check(physics.restTime>=min&&physics.restTime<=max,"shake capped");
                physics.sulkOnly(13);
                check(physics.state==DragonPhysics.SULK&&physics.sulkTime==13,"overfeed preserved");
            }
        }
    }
    static void invitations(){
        for(int tier=0;tier<=3;tier++)for(int seed=0;seed<100;seed++){
            TierBehavior pet=new TierBehavior(seed);
            pet.reset(0);int seen=0;
            long previous=0;
            for(long t=0;t<=240000;t+=100){
                boolean eligible=t<10000||t>30000; // blocked while panel open
                int action=pet.tick(tier,t,eligible);
                if(action==TierBehavior.NONE)continue;
                check(eligible&&tier>=2,"only visible high tiers");
                check(action==++seen,"wave, pat, rest exactly once");
                if(seen==1){long active=t-20100;check(active>=19000&&active<=41000,"first active delay");}
                else check(t-previous>=20000&&t-previous<=35100,"spaced prompt");
                previous=t;
            }
            check(seen==(tier>=2?3:0),"two prompts and one rest only");
            pet.reset(240000);
            check(pet.tick(tier,240100,true)==TierBehavior.NONE,"reset no immediate prompt");
        }
    }
    public static void main(String[] args){bounds();invitations();System.out.println("TierBehaviorTest: 4,000 tier retreats, bounded invitations over 400 idle episodes, Free and overfeed preserved");}
}
