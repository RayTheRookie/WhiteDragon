package com.peachice.whitedragon;
import java.util.*;
public final class WorkshopSlotsTest {
    static final long NOW=1798142400000L;
    private static void check(boolean value,String why){if(!value)throw new AssertionError(why);}
    private static CareModel care(){CareModel c=new CareModel();c.tier=3;c.coins=50000;c.fullness=c.fitness=c.energy=c.health=c.mood=100;return c;}
    private static WorkshopEconomy stock(){WorkshopEconomy w=new WorkshopEconomy();Arrays.fill(w.rawBag,20);Arrays.fill(w.toolBag,1);w.trashBag=20;return w;}
    private static void finish(WorkshopEconomy w,CareModel c){int n=0,end=0;while(w.busy()&&n++<1000)end=w.tick(c,Math.min(1000,Math.max(1,w.remainingMs())));check(!w.busy()&&end==1,"job must complete");}
    public static void main(String[] args){
        int W=WorkshopEconomy.WASTE;
        CareModel c=care();WorkshopEconomy w=stock();int old=w.trashBag;
        check(w.start(c,new int[]{-1,-1,-1},-1,1)==-1,"zero ingredients blocked");
        check(w.start(c,new int[]{0,2,-1},-1,2)==1&&w.jobKind()==WorkshopEconomy.TRASH&&w.jobId()==0,"missing tool makes trash, no rejection");
        check(w.rawBag[0]==18&&w.rawBag[2]==18&&c.fullness==96&&c.fitness==98,"failed recipe consumes input, stats");
        WorkshopEconomy copy=new WorkshopEconomy();copy.restore(w.save());
        check(copy.busy()&&copy.jobTool()==-1&&copy.batchQty()==2&&copy.remainingMs()==20000&&copy.jobId()==0,"failed active recipe survives restore");
        finish(copy,c);w=copy;check(w.trashBag==old+2&&!w.discovered(1),"garbage not recipe discovery");
        c=care();check(w.start(c,new int[]{0,2,-1},2,1)==1&&w.jobKind()==WorkshopEconomy.TRASH,"wrong owned tool starts");
        check(w.sell(c,WorkshopEconomy.TOOL,2,1,NOW)==-3&&!w.canPledge(c,WorkshopEconomy.TOOL,2,1),"wrong tool physically occupied");
        finish(w,c);check(w.toolBag[2]==1,"tool reusable, released");
        c=care();c.tier=1;check(w.start(c,new int[]{0,3},1,1)==1&&w.jobKind()==WorkshopEconomy.TRASH,"locked result outputs waste with valid inputs/tool");
        finish(w,c);c=care();
        check(w.start(c,new int[]{-1,3,-1},-1,1)==1&&w.jobKind()==WorkshopEconomy.FOOD&&w.jobId()==1,"single recipe with empty slots");
        finish(w,c);check(c.foodBag[1]==1,"single output");
        check(w.start(c,new int[]{4,0,1},1,2)==1&&w.jobKind()==WorkshopEconomy.FOOD&&w.jobId()==4,"order-independent triple recipe");
        copy=new WorkshopEconomy();copy.restore(w.save());check(copy.jobC()==4&&copy.jobTool()==1&&copy.batchQty()==2,"third material and tool restore");
        finish(copy,c);w=copy;check(c.foodBag[4]==2,"triple product batch");
        c=care();old=w.trashBag;
        check(w.start(c,new int[]{W,W,-1},0,2)==1&&w.jobKind()==WorkshopEconomy.TRASH&&w.jobId()==1,"two waste items + reusable tool secret");
        check(w.trashBag==old-4,"duplicate waste consumption");
        finish(w,c);check(w.oddBag[0]==2,"odd output retained");
        c.fullness=40;c.mood=60;check(w.useOdd(c,1)&&w.oddBag[0]==1&&c.fullness==48&&c.mood==57,"odd usable effect");
        copy=new WorkshopEconomy();copy.restore(w.save());check(copy.oddBag[0]==1&&copy.trashBag==w.trashBag&&copy.discoveredCount()==w.discoveredCount(),"odd inventory and discovery persist");
        copy.trashBag=1;c=care();int before=c.fullness;String state=copy.save();
        check(copy.start(c,new int[]{W,W},0,1)==-2&&copy.save().equals(state)&&c.fullness==before,"duplicate insufficient stock atomic");
        copy.trashBag=CareModel.MAX_STACK;check(copy.start(c,new int[]{W},-1,5)==1,"full waste can still transform same waste");
        finish(copy,c);check(copy.trashBag==CareModel.MAX_STACK,"waste cap no duplication");
        c=care();w=stock();check(w.start(c,new int[]{0,2,-1},0,1)==1,"legacy cake");
        String[] save=w.save().split(";",-1);String[] legacy=Arrays.copyOf(save,10+w.rawBag.length+w.toolBag.length+3);legacy[0]="2";legacy[8]="22000";legacy[9]="22000";
        copy=new WorkshopEconomy();copy.restore(String.join(";",legacy));check(copy.busy()&&copy.jobTool()==0&&copy.jobKind()==WorkshopEconomy.FOOD,"v2 active job migrates");finish(copy,c);
        check(c.foodBag[2]==1,"legacy result preserved");
        check(copy.canPledge(c,WorkshopEconomy.RAW,0,3),"available material collateral");int raw=copy.rawBag[0];copy.changePledge(c,WorkshopEconomy.RAW,0,-3);check(copy.rawBag[0]==raw-3,"collateral withheld");copy.changePledge(c,WorkshopEconomy.RAW,0,3);check(copy.rawBag[0]==raw,"collateral returned");
        int count=0,matched=0,odd=0,high=0;
        for(int a=-1;a<=W;a++)for(int b=a;b<=W;b++)for(int d=b;d<=W;d++)if(d>=0)for(int t=-1;t<WorkshopEconomy.TOOL_NAME.length;t++){
            c=care();w=stock();int[] materials={a,b,d};int[] quote=w.forecast(c,materials,t,1);int fee=w.processingFee(c,materials,t,1),wallet=c.coins;int r=w.start(c,materials,t,1);
            check(r==1,"all legal combinations launch: "+Arrays.toString(materials)+" tool "+t);
            check(w.remainingMs()==1000L*quote[0]&&c.fullness==100-quote[1]&&c.fitness==100-quote[2]&&c.coins==wallet-fee,"forecast and charges consistent");
            int[] need=new int[WorkshopEconomy.MATERIAL_COUNT];for(int x:materials)if(x>=0)need[x]++;
            check(w.jobUnitsPerSlot()==1&&w.materialUnits(c,materials,t)==1,"new slot always one physical unit");
            for(int x=0;x<W;x++)check(w.rawBag[x]==20-need[x],"every occupied raw slot exactly one");
            check(w.trashBag==20-need[W],"every waste slot exactly one");
            count++;if(w.jobKind()!=WorkshopEconomy.TRASH)matched++;else if(w.jobId()>0){odd++;if(w.sellPrice(WorkshopEconomy.TRASH,w.jobId(),NOW)>500)high++;}
        }
        check(matched==21&&odd==6&&high==2,"only authored rare combos: "+matched+"/"+odd+"/"+high);
        for(int i=0;i<WorkshopEconomy.recipeCount();i++){
            c=care();w=stock();WorkshopEconomy.Recipe r=WorkshopEconomy.recipeAt(i);
            int[] slots={r.a,r.b,r.c};int[] needed=new int[WorkshopEconomy.MATERIAL_COUNT];
            for(int x:slots)if(x>=0)needed[x]+=2;
            int fee=w.processingFee(c,slots,r.tool,2),wallet=c.coins;
            check(w.start(c,slots,r.tool,2)==1&&w.batchQty()==2&&w.jobUnitsPerSlot()==1,"batch starts for each authored recipe "+i);
            for(int x=0;x<W;x++)check(w.rawBag[x]==20-needed[x],"batch physical slots "+i);
            check(w.trashBag==20-needed[W]&&c.coins==wallet-fee,"batch waste and actual fee "+i);
            WorkshopEconomy resume=new WorkshopEconomy();resume.restore(w.save());
            check(resume.busy()&&resume.jobUnitsPerSlot()==1&&resume.remainingMs()==w.remainingMs(),"new v4 amount survives reload "+i);
            finish(resume,c);check(resume.discovered(i)&&resume.count(c,r.kind,r.id)==2&&c.coins==wallet-fee,"two products and no additional charge "+i);
        }
        System.out.println("WorkshopSlotsTest: "+count+" legal combinations all launch; "+matched+" traditional recipes, "+odd+" odd recipes, "+high+" moderately valuable curios; wrong tools, single/triple inputs, atomic batches, save migration, collateral, odd effects all pass.");
    }
}
