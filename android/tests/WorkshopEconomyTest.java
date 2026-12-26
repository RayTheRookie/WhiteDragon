package com.peachice.whitedragon;

public final class WorkshopEconomyTest {
    static final long T=1770000000000L;
    static void ok(boolean v,String s){if(!v)throw new AssertionError(s);}
    static void finish(WorkshopEconomy w,CareModel c,int expected){
        int result=0;long n=0;while(w.busy()&&n++<5000){result=w.tick(c,1000);}
        ok(!w.busy()&&result==expected,"completion "+expected);
    }
    static int ask(int base,int factor){return Math.max(10,(base*factor+500)/1000*10);}
    static int bid(int base,int factor,int spread){int a=ask(base,factor);return Math.max(1,Math.min(a-1,ask(base,factor)*spread/1000*10));}
    static void balanceAudit(){
        // Exact adverse bounds including quote rounding; sample seeded install/hour pairs for median.
        WorkshopEconomy market=new WorkshopEconomy();String[] save=market.save().split(";",-1);int grossCount=0;long[] tierTotal=new long[4],tierDuration=new long[4];int[] tierCount=new int[4];
        for(int i=0;i<21;i++){
            WorkshopEconomy.Recipe r=WorkshopEconomy.recipeAt(i);int units=WorkshopEconomy.unitsForRecipe(i),fee=WorkshopEconomy.feeForRecipe(i),seconds=WorkshopEconomy.secondsForRecipe(i);
            int low=fee,high=fee;for(int m:new int[]{r.a,r.b,r.c})if(m>=0){low+=units*ask(WorkshopEconomy.RAW_PRICE[m],76);high+=units*ask(WorkshopEconomy.RAW_PRICE[m],125);}
            int base=WorkshopEconomy.basePrice(r.kind,r.id);ok(bid(base,76,78)-high>=-500,"adverse quote bound recipe "+i);
            ok((long)(bid(base,125,87)-low)*60<=4700L*seconds,"bounded best gross rate recipe "+i);
            int[] net=new int[2400];int n=0,wins=0;long sum=0;
            for(int seed=0;seed<10;seed++){save[1]=Long.toString(seed*101719L+79);market.restore(String.join(";",save));
                for(int hour=0;hour<240;hour++){long wall=T+hour*WorkshopEconomy.HOUR_MS;int cost=fee;
                    for(int m:new int[]{r.a,r.b,r.c})if(m>=0)cost+=units*market.buyPrice(WorkshopEconomy.RAW,m,wall);
                    int profit=market.sellPrice(r.kind,r.id,wall)-cost;if(profit>0)wins++;sum+=profit;net[n++]=profit;grossCount++;}
            }
            java.util.Arrays.sort(net);
            ok(wins>=net.length*0.95,"positive same-hour expected margin "+i);
            int median=net[net.length/2];ok(median>0&&sum>0,"positive median and mean "+i);
            double opportunityCost=high*(Math.pow(1+BankModel.BENCHMARK_8H_BPS/10000.0,seconds/(8*BankModel.HOUR/1000.0))-1);
            ok(median-opportunityCost>0,"positive typical margin after 8h/8% opportunity cost "+i);
            if(r.tier==0)ok(median>=1000&&median<=(i==1?3700:2400),"starter margin 1–2k except longer cake "+i);
            ok(fee==0,"no craft fees "+i);
            tierTotal[r.tier]+=median;tierDuration[r.tier]+=seconds;tierCount[r.tier]++;
            System.out.printf("recipe %02d %s units=%d fee=%d seconds=%d exact gross bounds=%d..%d sampled min/mean/median/max=%d/%d/%d/%d%n",i,WorkshopEconomy.name(r.kind,r.id),units,fee,seconds,bid(base,76,78)-high,bid(base,125,87)-low,net[0],sum/net.length,net[net.length/2],net[net.length-1]);
        }
        ok(grossCount==50400,"quote sample coverage");
        for(int t=1;t<4;t++){
            ok(tierTotal[t]*tierCount[t-1]>tierTotal[t-1]*tierCount[t],"strict expected tier profit progression");
            ok(tierDuration[t]*tierCount[t-1]>tierDuration[t-1]*tierCount[t],"strict tier time progression");
            ok(tierTotal[t]*tierDuration[t-1]>tierTotal[t-1]*tierDuration[t],"positive labor-rate progression");
        }
    }
    public static void main(String[] args){
        WorkshopEconomy w=new WorkshopEconomy(), restored=new WorkshopEconomy();
        restored.restore(w.save());
        int cross=0, profitable=0;
        int[] kinds={WorkshopEconomy.FOOD,WorkshopEconomy.GOODS,WorkshopEconomy.RAW,WorkshopEconomy.TOOL};
        int[] lengths={CareModel.PRICE.length,CareModel.STORE_PRICE.length,WorkshopEconomy.RAW_NAME.length,WorkshopEconomy.TOOL_NAME.length};
        // Stable quotes per install, repeated within one hour, and legitimate cross-hour fluctuation.
        for(int j=0;j<kinds.length;j++)for(int i=0;i<lengths[j];i++){
            int min=Integer.MAX_VALUE,max=0;
            for(int h=0;h<200;h++){
                long t=WorkshopEconomy.hour(T)*WorkshopEconomy.HOUR_MS+h*WorkshopEconomy.HOUR_MS;
                int a=w.buyPrice(kinds[j],i,t),b=w.sellPrice(kinds[j],i,t);
                ok(a==w.buyPrice(kinds[j],i,t+3599999L)&&a==restored.buyPrice(kinds[j],i,t),"quote determinism");
                ok(b==restored.sellPrice(kinds[j],i,t)&&b<a&&b>0,"bid<ask");
                min=Math.min(min,a);max=Math.max(max,b);
            }
            if(max>min)cross++;
        }
        ok(cross>lengths[0],"cross-hour trade exists");
        // Every fixed recipe is tier- and item-consistent and profitable even in sampled adverse quotes.
        long pairs=0;boolean[] tiers=new boolean[4];
        for(int i=0;i<WorkshopEconomy.RECIPES.length;i++){
            WorkshopEconomy.Recipe r=WorkshopEconomy.RECIPES[i];tiers[r.tier]=true;
            ok(i==WorkshopEconomy.recipeIndex(r.a,r.b)&&i==WorkshopEconomy.recipeIndex(r.b,r.a),"pair uniqueness");
            ok(r.tier>=WorkshopEconomy.RAW_TIER[r.a]&&r.tier>=WorkshopEconomy.RAW_TIER[r.b]&&r.tier>=WorkshopEconomy.tier(r.kind,r.id),"tier consistency");
            ok(r.tool<0||r.tier>=WorkshopEconomy.TOOL_TIER[r.tool],"tool tier");
            for(int h=0;h<200;h++){
                long t=T+h*WorkshopEconomy.HOUR_MS;
                int cost=WorkshopEconomy.unitsForRecipe(i)*(w.buyPrice(WorkshopEconomy.RAW,r.a,t)+w.buyPrice(WorkshopEconomy.RAW,r.b,t))+WorkshopEconomy.feeForRecipe(i);
                int value=w.sellPrice(r.kind,r.id,t);
                if(value>cost)profitable++;
                pairs++;
            }
        }
        for(boolean tier:tiers)ok(tier,"coverage");
        ok(profitable>=pairs*0.95,"most sampled productive craft quotes positive");
        balanceAudit();
        CareModel c=new CareModel();
        // Hard zero at the beginning of a new day: ration, sign-in and walking permit starter crafting.
        c.coins=c.fullness=c.fitness=0;c.earnedToday=CareModel.DAILY_TOKEN_CAP;c.gameTokensToday=CareModel.DAILY_GAME_CAP;
        ok(w.canEmergencyRation(c,T)&&w.emergencyRation(c,T)&&c.fullness==25&&c.coins==0,"ration from zero");
        ok(!w.emergencyRation(c,T),"ration gate prevents spamming");
        ok(w.signIn(c,T)==3000&&c.coins==3000,"daily sign-in independent of game and usage caps");
        for(int i=0;i<30;i++)ok(c.activityTick(CareModel.WALK,1000,T+1000L*i),"walk for fitness");
        ok(c.fitness==1&&c.fullness==24,"walking earns fitness without free work");
        ok(w.tick(c,60000)==0&&!w.busy(),"idle workshop cannot produce Token");
        ok(w.buy(c,WorkshopEconomy.RAW,0,1,T)==1&&w.buy(c,WorkshopEconomy.RAW,1,1,T)==1,"starter ingredients from zero");
        int balance=c.coins,full=c.fullness,fit=c.fitness;
        ok(w.knownGrossMargin(c,new int[]{0,1},-1,1,T)==null,"unknown recipe not revealed");
        ok(w.start(c,0,1,1)==1&&w.rawBag[0]==0&&w.rawBag[1]==0&&c.fullness==full-2&&c.fitness==fit-1,"starter craft charges exactly once");
        ok(w.tick(c,1000)==0&&w.remainingMs()==49000,"progress");
        restored=new WorkshopEconomy();restored.restore(w.save());
        ok(restored.busy()&&restored.remainingMs()==49000&&restored.jobUnitsPerSlot()==1&&restored.jobA()==0&&restored.jobB()==1,"job resume");
        finish(restored,c,1);w=restored;
        ok(c.foodBag[0]==1&&w.discovered(0)&&w.discoveredCount()==1,"craft output existing food bag");
        int bid=w.sellPrice(WorkshopEconomy.FOOD,0,T);
        ok(w.knownGrossMargin(c,new int[]{0,1},-1,1,T)==bid-(w.buyPrice(WorkshopEconomy.RAW,0,T)+w.buyPrice(WorkshopEconomy.RAW,1,T)),"known forecast exact current quote");
        ok(w.sell(c,WorkshopEconomy.FOOD,0,1,T)==1&&c.coins==balance+bid&&c.foodBag[0]==0,"sell crafted food");
        c.coins=50000;c.fullness=c.fitness=100;
        ok(w.buy(c,WorkshopEconomy.TOOL,0,1,T)==1&&w.buy(c,WorkshopEconomy.TOOL,0,1,T)==-2,"reusable single tool");
        ok(w.buy(c,WorkshopEconomy.RAW,0,20,T)==1&&w.buy(c,WorkshopEconomy.RAW,2,20,T)==1,"ingredients");
        ok(w.start(c,0,2,4)==1,"batch cake");
        ok(w.sell(c,WorkshopEconomy.TOOL,0,1,T)==-3,"reserve tool");
        c.foodBag[2]=CareModel.MAX_STACK-4;
        ok(w.buy(c,WorkshopEconomy.FOOD,2,1,T)==-2,"reserve output");
        int h=c.health,m=c.mood;
        finish(w,c,1);ok(c.foodBag[2]==CareModel.MAX_STACK&&w.toolBag[0]==1&&w.discovered(1),"batch completion no discard");
        ok(c.health==h-8&&c.mood==m-16,"long batch bounded prolonged penalty");
        // Locked known combination cannot be converted into trash, nor consume materials.
        w.rawBag[0]=5;w.rawBag[3]=5;full=c.fullness;fit=c.fitness;
        ok(w.start(c,0,3,1)==-1&&w.rawBag[0]==5&&w.rawBag[3]==5&&c.fullness==full&&c.fitness==fit,"locked recipe atomic");
        // Missing necessary tool and unknown combo.
        ok(w.start(c,8,9,1)==-1,"tool gate");
        w.rawBag[1]=5;w.rawBag[6]=5;
        ok(w.start(c,1,6,3)==1,"unknown pair yields trash");
        finish(w,c,1);ok(w.trashBag==3&&w.discoveredCount()==2,"trash doesn't reveal recipe");
        ok(w.sell(c,WorkshopEconomy.TRASH,0,3,T)==1&&w.trashBag==0&&w.buy(c,WorkshopEconomy.TRASH,0,1,T)==-1,"trash resale only");
        // Longer work exact penalty, persisted recipe state and cancel forfeits materials.
        c.tier=3;c.fullness=c.fitness=c.health=c.mood=100;w.toolBag[3]=1;w.rawBag[9]=w.rawBag[10]=30;c.coins=100000;int preFee=c.coins;
        ok(w.start(c,9,10,10)==1&&c.coins==preFee&&w.rawBag[9]==20&&w.rawBag[10]==20,"long batch charges units and fixed supplies once");
        w.tick(c,1000);restored=new WorkshopEconomy();restored.restore(w.save());w=restored;
        ok(w.remainingMs()==3999000,"long batch restore");
        finish(w,c,1);ok(c.storeBag[7]==10&&c.health<100&&c.mood<100&&c.health>=90&&c.mood>=80,"bounded prolonged penalty");
        c.fullness=c.fitness=100;w.rawBag[0]=w.rawBag[1]=5;
        ok(w.start(c,0,1,1)==1&&w.cancel(c)&&!w.busy()&&w.rawBag[0]==4&&w.rawBag[1]==4,"cancel consumed ingredients, not duped");
        // A prepaid old job remains on its original duration with no added fees or ingredients.
        c.tier=3;c.coins=5000;c.fullness=c.fitness=100;w.rawBag[0]=w.rawBag[1]=7;
        ok(w.start(c,0,1,1)==1,"migration fixture");
        String[] old=w.save().split(";",-1);old=java.util.Arrays.copyOf(old,old.length-1);old[0]="3";old[8]="11000";old[9]="12000";
        WorkshopEconomy oldJob=new WorkshopEconomy();oldJob.restore(String.join(";",old));
        int oldWallet=c.coins,oldFood=c.foodBag[0];ok(oldJob.busy()&&oldJob.remainingMs()==11000&&oldJob.jobUnitsPerSlot()==1,"4.14.3 old in-flight time and units preserved");
        finish(oldJob,c,1);ok(c.coins==oldWallet&&c.foodBag[0]==oldFood+1,"no retroactive charges, old output preserved");w=oldJob;
        old[8]="44000";old[9]="45000";
        WorkshopEconomy priorJob=new WorkshopEconomy();priorJob.restore(String.join(";",old));
        oldWallet=c.coins;oldFood=c.foodBag[0];
        ok(priorJob.busy()&&priorJob.remainingMs()==44000&&priorJob.jobUnitsPerSlot()==7,"4.14.4 prepaid old duration and units restored");
        finish(priorJob,c,1);ok(c.coins==oldWallet&&c.foodBag[0]==oldFood+1,"prior job not charged again, old output exactly once");w=priorJob;
        old[8]="49000";old[9]="50000";
        WorkshopEconomy lastJob=new WorkshopEconomy();lastJob.restore(String.join(";",old));
        ok(lastJob.busy()&&lastJob.jobUnitsPerSlot()==4,"4.14.5–11 prepaid hidden-unit amount preserved");
        WorkshopEconomy v4=new WorkshopEconomy();v4.restore(lastJob.save());
        ok(v4.busy()&&v4.jobUnitsPerSlot()==4&&v4.remainingMs()==49000,"v4 resave of legacy job preserves actual paid units");
        oldWallet=c.coins;oldFood=c.foodBag[0];finish(v4,c,1);
        ok(c.coins==oldWallet&&c.foodBag[0]==oldFood+1,"v4 migrated job produces once without recharging");w=v4;
        // Owned inputs can be processed even with zero liquid Tokens; there is no extra fee.
        c.coins=0;c.fullness=c.fitness=100;w.toolBag[3]=1;w.rawBag[9]=w.rawBag[10]=3;
        ok(w.start(c,new int[]{9,10},3,1)==1&&w.cancel(c)&&c.coins==0&&w.rawBag[9]==2&&w.rawBag[10]==2,"no fee and cancellation no refund");
        String state=w.save();w.restore("corrupt");ok(state.equals(w.save()),"malformed save atomic");
        c.coins=0;c.fullness=0;c.foodBag[0]=1;ok(!w.canEmergencyRation(c,T),"owned food gate");
        java.util.Arrays.fill(c.foodBag,0);c.coins=CareModel.MAX_TOKEN;ok(!w.canEmergencyRation(c,T),"afford food gate");
        WorkshopEconomy daily=new WorkshopEconomy();CareModel poor=new CareModel();poor.coins=poor.fullness=0;
        ok(daily.rationsLeft(T)==2&&daily.emergencyRation(poor,T),"first daily ration");poor.fullness=0;
        ok(daily.emergencyRation(poor,T)&&daily.rationsLeft(T)==0,"second daily ration");poor.fullness=0;ok(!daily.emergencyRation(poor,T),"third ration blocked");
        ok(daily.signIn(poor,T)==3000&&poor.coins==3000&&daily.signIn(poor,T)==0,"daily claim exactly once");
        restored=new WorkshopEconomy();restored.restore(daily.save());ok(restored.rationsLeft(T)==0&&restored.signIn(poor,T)==0,"daily limit persists");
        ok(restored.signIn(poor,T-86400000L)==0&&restored.rationsLeft(T-86400000L)==0,"clock rollback no same day bonus");
        long tomorrow=T+86400000L;poor.coins=poor.fullness=0;ok(restored.rationsLeft(tomorrow)==2&&restored.signIn(poor,tomorrow)==3000,"next day renews");
        poor.coins=poor.fullness=0;ok(restored.tick(poor,1000)==0&&poor.coins==0,"no free work income");
        // Migrate an old type-2 cleanup job without reviving it, preserving other data.
        String[] legacy=restored.save().split(";",-1);legacy[4]="2";legacy[5]="-1";legacy[6]="-1";legacy[7]="1";legacy[8]="22000";legacy[9]="45000";
        WorkshopEconomy migrated=new WorkshopEconomy();migrated.restore(String.join(";",legacy));
        ok(!migrated.busy()&&migrated.signedToday(tomorrow)&&migrated.tick(poor,1000)==0&&poor.coins==0,"legacy cleanup discarded, daily claim preserved");
        ok(daily.buyPrice(WorkshopEconomy.RAW,0,T)+daily.buyPrice(WorkshopEconomy.RAW,1,T)<1000,"starter cookie affordable on sign-in");
        System.out.println("Daily rewards: 2 emergency rations/day, 3000 T sign-in, rollover, save/reload and legacy cleanup removal pass.");
        System.out.println("WorkshopEconomyTest: "+cross+" items support cross-hour resale; "+profitable+"/"+pairs+" profitable crafting quotes; stable market, hard-zero recovery, atomic batches, trash, discovery, reservations and persistence passed.");
    }
}
