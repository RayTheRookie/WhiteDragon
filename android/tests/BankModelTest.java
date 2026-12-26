package com.peachice.whitedragon;
import java.util.Random;
public final class BankModelTest {
    static void check(boolean ok,String msg){if(!ok)throw new AssertionError(msg);}
    static long mix(long z){z=(z^(z>>>30))*0xbf58476d1ce4e5b9L;z=(z^(z>>>27))*0x94d049bb133111ebL;return z^(z>>>31);}
    static int oldRate(long seed,int p){
        int k=(int)Math.floorMod(mix(seed+0x9e3779b97f4a7c15L),100L);
        if(p==3)return k<30?1200:k<55?600:k<80?-300:-800;
        if(p==8)return k<50?5000:k<75?1500:k<90?-1500:k<98?-4000:-10000;
        if(p==9)return k<25?10000:k<40?3000:k<65?-2500:k<85?-6000:-10000;
        return new int[]{15,180,650,0,500,800,1000,2000}[p];
    }
    public static void main(String[] args){
        long start=1_000_000L;
        BankModel b=new BankModel(37);CareModel c=new CareModel();c.coins=0;
        check(b.deposit(c,10,500,start)==0,"no funds");
        c.coins=10_000;check(b.deposit(c,10,499,start)==-1,"minimum 500");
        for(int i=0;i<10;i++)check(b.deposit(c,i,500,start)==-1,"old no new purchase");
        check(b.deposit(c,10,10_000,start)==1&&c.coins==0,"deposit");
        long id=b.positions().get(0).id;
        check(b.quote(id,start).payout==10000&&b.quote(id,start+BankModel.HOUR-1).payout==10000,"flex no premature income");
        check(b.quote(id,start+BankModel.HOUR).payout==10070&&b.quote(id,start).payout==10070,"hour and rollback");
        check(b.quote(id,start+48*BankModel.HOUR).payout==11680,"cap");
        check(b.withdraw(c,id,start,10070)==-3&&b.withdraw(c,id,start,11680)==1&&c.coins==11680,"stale quote and withdraw");
        check(b.withdraw(c,id,start,11680)==-1,"no double withdrawal");
        b=new BankModel(1);c.coins=500;check(b.deposit(c,10,500,start)==1&&b.quote(1,start+BankModel.HOUR).payout==503,"minimum earns at least one");
        double previous=0;
        for(int p=10;p<14;p++){
            BankModel.Product product=BankModel.PRODUCTS[p];double rate=product.rateBps/10000.0;
            int h=product.termMinutes==0?1:product.termMinutes/60;
            double e=Math.pow(1+rate,24.0/h)-1;
            check(e>previous&&e<BankModel.LOAN_FEE_BPS/10000.0,"strict time/liquidity tradeoff and no loan arbitrage");
            previous=e;
            b=new BankModel(2);c.coins=10000;check(b.deposit(c,p,10000,start)==1,"fixed deposit");
            long due=start+h*BankModel.HOUR;
            BankModel.Quote early=b.quote(1,due-1);
            check(early.payout==10000-product.earlyFeeBps,"early fee");
            check(b.quote(1,due).payout==10000+product.rateBps,"fixed exact");
            BankModel restored=new BankModel(3);check(restored.restore(b.save())&&restored.save().equals(b.save()),"v3 roundtrip");
            c.coins=CareModel.MAX_TOKEN;check(restored.withdraw(c,1,due,10000+product.rateBps)==-2,"overflow retained");
        }
        // Old positions, all IDs and risk buckets preserved, including v1 original four.
        for(int i=0;i<10;i++)for(long seed=0;seed<500;seed++){
            int rate=oldRate(seed,i);
            String v2="2|"+seed+"|2|"+start+"|0|P,1,"+i+",1000,"+start+","+rate;
            b=new BankModel(9);check(b.restore(v2),"v2 legacy deposit "+i);
            if(i<4){BankModel v1=new BankModel(10);check(v1.restore("1|"+seed+"|2|"+start+"|1,"+i+",1000,"+start+","+rate),"v1 legacy");}
            BankModel.Product pr=BankModel.PRODUCTS[i];long due=start+(pr.termMinutes==0?24*BankModel.HOUR:pr.termMinutes*BankModel.MINUTE);
            int expected=i==0?1036:1000+(rate<0?-(int)Math.ceil(-rate/10.0):rate/10);
            check(b.quote(1,due).payout==expected,"legacy maturity");
            BankModel restored=new BankModel(14);check(restored.restore(b.save())&&restored.quote(1,due).payout==expected,"legacy migrated");
        }
        check(BankModel.BENCHMARK_8H_BPS==800&&BankModel.PRODUCTS[12].termMinutes==480&&BankModel.PRODUCTS[12].rateBps==800,"8h benchmark");
        double risk6=Math.pow(1+BankModel.expectedBps(14)/10000.0,4)-1,risk12=Math.pow(1+BankModel.expectedBps(15)/10000.0,2)-1;
        check(risk6>previous&&risk12>risk6,"risk premium grows with term");
        Random rng=new Random(77);
        int[][] rates={{2500,800,-800,-2500,-5000},{8000,2200,-1500,-3500,-6000,-10000}};
        int[][] weights={{40,35,20,4,1},{35,30,20,10,4,1}};
        for(int p=14;p<=15;p++){
            int[] outcomes=rates[p-14],w=weights[p-14],counts=new int[w.length];int expected=0;
            for(int i=0;i<w.length;i++)expected+=outcomes[i]*w[i];
            check(expected/100==BankModel.expectedBps(p),"exact expected rate");
            for(int n=0;n<20000;n++){
                b=new BankModel(rng.nextLong());c.coins=10000;check(b.deposit(c,p,10000,start)==1,"risk deposit");
                BankModel.Product pr=BankModel.PRODUCTS[p];long due=start+pr.termMinutes*BankModel.MINUTE;
                check(b.quote(1,start).payout==10000-pr.earlyFeeBps,"risk early no reveal");
                BankModel restored=new BankModel(1);check(restored.restore(b.save()),"risk reload");
                int gain=b.quote(1,due).profit;check(gain==restored.quote(1,due).profit,"risk fixed");
                int bucket=-1;for(int i=0;i<outcomes.length;i++)if(gain==outcomes[i])bucket=i;
                check(bucket>=0,"risk bounds");counts[bucket]++;
            }
            for(int i=0;i<w.length;i++)check(Math.abs(counts[i]-w[i]*200)<Math.max(100,6*Math.sqrt(w[i]*200)),"risk frequency "+p+"/"+i);
        }
        b=new BankModel(1);c.coins=CareModel.MAX_TOKEN;
        for(int j=0;j<BankModel.MAX_POSITIONS;j++)check(b.deposit(c,10,500,start)==1,"position cap");
        check(b.deposit(c,10,500,start)==-2&&b.withdraw(c,1,start,500)==1&&b.deposit(c,10,500,start)==1,"cap and unique ids");
        b=new BankModel(2);c.coins=CareModel.MAX_TOKEN;
        check(b.deposit(c,10,BankModel.MAX_DEPOSIT,start)==1&&b.deposit(c,11,BankModel.MAX_DEPOSIT,start)==1&&b.deposit(c,12,500,start)==-2,"total cap");
        // Loan quotes use resale value (actual reproducible market). No double pledge,
        // no spending collateral while borrowed, exact fixed fee, safe full-stack return.
        BankModel lender=new BankModel(22);WorkshopEconomy workshop=new WorkshopEconomy();c=new CareModel();
        c.coins=20_000;c.foodBag[0]=5;workshop.rawBag[0]=10;workshop.toolBag[0]=1;
        java.util.List<BankModel.Pledge> items=java.util.Arrays.asList(new BankModel.Pledge(WorkshopEconomy.FOOD,0,3),new BankModel.Pledge(WorkshopEconomy.RAW,0,5),new BankModel.Pledge(WorkshopEconomy.TOOL,0,1));
        int value=lender.collateralValue(c,workshop,items,start),principal=BankModel.loanPrincipal(value);
        check(value>0&&principal==value*60/100,"LTV");
        check(lender.borrow(c,workshop,items,start,value+1)==-3,"stale collateral quote");
        check(lender.borrow(c,workshop,items,start,value)==1,"borrow");
        check(c.coins==20_000+principal&&c.foodBag[0]==2&&workshop.rawBag[0]==5&&workshop.toolBag[0]==0,"atomic wallet/inventory");
        long loanId=lender.loans().get(0).id;
        check(lender.borrow(c,workshop,items,start,value)==0,"no double pledge");
        check(lender.loans().get(0).due()==principal+(principal*36+99)/100,"fixed 36% interest");
        // v2 active and repaid legacy loans retain 8%, and migrate to v3.
        String v2="2|22|2|1000000|0|L,1,1000000,600,1000,0,0,0,1";
        BankModel legacyLoan=new BankModel(2);check(legacyLoan.restore(v2)&&legacyLoan.loans().get(0).due()==648,"legacy loan 8%");
        BankModel migratedLoan=new BankModel(3);check(migratedLoan.restore(legacyLoan.save())&&migratedLoan.loans().get(0).due()==648,"legacy loan persisted");
        BankModel oldPaid=new BankModel(4);check(oldPaid.restore(v2.replace(",1000,0,0,0,1",",1000,1,0,0,1"))&&oldPaid.loans().get(0).repaid&&oldPaid.loans().get(0).feeBps==800,"v2 repaid preserved");
        BankModel afterRestart=new BankModel(12);check(afterRestart.restore(lender.save()),"loan roundtrip");
        String loanSaved=afterRestart.save();check(!afterRestart.restore(loanSaved+"|L,999,1,1,1,0,0,0,1")&&afterRestart.save().equals(loanSaved),"invalid loan state atomic");
        int cash=c.coins;c.foodBag[0]=CareModel.MAX_STACK;
        check(afterRestart.repay(c,workshop,loanId,start+BankModel.HOUR)==2,"repaid with full slot safely held");
        check(c.coins==cash-BankModel.loanDue(principal)&&afterRestart.loans().get(0).repaid,"repayment debit");
        check(afterRestart.repay(c,workshop,loanId,start+BankModel.HOUR)==-1,"no double repay");
        check(afterRestart.claim(c,workshop,loanId)==0&&workshop.toolBag[0]==0,"atomic claim wait");
        c.foodBag[0]-=3;
        afterRestart.observe(start+2*BankModel.LOAN_TERM_MS);
        check(afterRestart.claim(c,workshop,loanId)==1&&c.foodBag[0]==CareModel.MAX_STACK&&workshop.rawBag[0]==10&&workshop.toolBag[0]==1,"paid collateral never expires");
        check(afterRestart.claim(c,workshop,loanId)==-1,"no double claim");
        lender=new BankModel(22);value=lender.collateralValue(c,workshop,items,start);int priorCash=c.coins;
        check(lender.borrow(c,workshop,items,start,value)==1,"borrow default fixture");
        loanId=lender.loans().get(0).id;
        lender.observe(start+BankModel.LOAN_TERM_MS);
        check(lender.loans().isEmpty()&&lender.defaults()==1&&c.coins==priorCash+BankModel.loanPrincipal(value)&&workshop.toolBag[0]==0,"default forfeits pledged items only");
        check(lender.repay(c,workshop,loanId,start)==-1,"no rollback default resurrection");
        afterRestart=new BankModel(7);check(afterRestart.restore(lender.save())&&afterRestart.defaults()==1,"persisted default");
        c.foodBag[0]=5;c.coins=CareModel.MAX_TOKEN;value=afterRestart.collateralValue(c,workshop,java.util.Collections.singletonList(items.get(0)),afterRestart.observe(start));
        check(afterRestart.borrow(c,workshop,java.util.Collections.singletonList(items.get(0)),start,value)==-2&&c.foodBag[0]==5,"wallet overflow cannot remove collateral");

        System.out.println("PASS BankModel: flexible and compounded fixed yields, 40,000 risk outcomes, 5,000 legacy contracts, v3 loan migration and collateral/overflow");
    }
}
