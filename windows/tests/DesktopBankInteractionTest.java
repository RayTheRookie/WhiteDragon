package com.peachice.whitedragon;
import android.view.View;
import android.view.WindowManager;
import android.widget.TextView;
import javax.swing.SwingUtilities;

/** Runs actual Swing mouse event paths using an isolated local save. */
public final class DesktopBankInteractionTest {
    static void check(boolean yes,String msg){if(!yes)throw new AssertionError(msg);}
    static void tap(String label){
        View v=DesktopInteractionTest.find(WindowManager.lastView,x->x instanceof TextView t&&label.equals(t.getText().toString()));
        DesktopInteractionTest.click(v);
    }
    static void tapCard(String title){
        View v=DesktopInteractionTest.find(WindowManager.lastView,x->x instanceof DistrictArtCard t&&title.equals(t.title()));
        DesktopInteractionTest.click(v);
    }
    public static void main(String[] args)throws Exception{
        final Throwable[] error={null};
        SwingUtilities.invokeAndWait(()->{
            PetService pet=null;
            try{
                pet=new PetService();pet.onCreate();pet.onStartCommand(new android.content.Intent(pet,PetService.class),0,0);
                CareModel c=(CareModel)DesktopInteractionTest.field(pet,"care");
                BankModel bank=(BankModel)DesktopInteractionTest.field(pet,"bank");
                WorkshopEconomy w=(WorkshopEconomy)DesktopInteractionTest.field(pet,"workshop");
                c.coins=20_000;c.foodBag[0]=3;w.rawBag[0]=4;w.toolBag[0]=1;
                DistrictSceneTest.enter(pet,"showBank","loans");
                tapCard("申请抵押贷款");
                tap("+"); // food
                tap("核对贷款明细");
                Object borrowPage=DesktopInteractionTest.field(pet,"currentTownPage");View borrowShell=WindowManager.lastView;
                long wall=bank.observe(System.currentTimeMillis());
                java.util.List<BankModel.Pledge> pledged=java.util.List.of(new BankModel.Pledge(WorkshopEconomy.FOOD,0,1));
                int quote=bank.collateralValue(c,w,pledged,wall);
                int fresh=quote;
                for(int hour=1;hour<=48&&fresh==quote;hour++)fresh=bank.collateralValue(c,w,pledged,bank.observe(wall+hour*3_600_000L));
                check(fresh!=quote,"fixture changes bank collateral quote");
                tap("确认抵押");check(bank.loans().isEmpty()&&c.coins==20_000&&c.foodBag[0]==3,"stale quote does not settle");
                check(DesktopInteractionTest.field(pet,"currentTownPage")==borrowPage&&WindowManager.lastView==borrowShell,"stale collateral refresh preserves page/window");
                tap("确认抵押");
                check(bank.loans().size()==1&&c.foodBag[0]==2,"UI collateral debit");
                int loan=bank.loans().get(0).principal;
                check(c.coins==20_000+loan,"UI wallet credit");
                tap("查看 / 还款");
                tap("确认还款");
                check(bank.loans().isEmpty()&&c.foodBag[0]==3&&c.coins==20_000+loan-BankModel.loanDue(loan),"UI repay and reclaim");
                DistrictSceneTest.enter(pet,"showBank","products");
                tapCard(BankModel.PRODUCTS[BankModel.FIRST_PRODUCT].name);
                tap("确认存入");
                check(bank.positions().size()==1&&bank.positions().get(0).product==BankModel.FIRST_PRODUCT,"UI new rate available");
                DistrictSceneTest.enter(pet,"showBank","holdings");
                tap("取出 / 查看结算");
                Object withdrawalPage=DesktopInteractionTest.field(pet,"currentTownPage");View withdrawalShell=WindowManager.lastView;
                long positionId=bank.positions().get(0).id;long beforeTime=bank.observe(System.currentTimeMillis());
                int oldPayout=bank.quote(positionId,beforeTime).payout;
                int newPayout=oldPayout;
                for(int h=1;h<=72&&newPayout==oldPayout;h++)newPayout=bank.quote(positionId,bank.observe(beforeTime+h*3_600_000L)).payout;
                check(newPayout!=oldPayout,"fixture changes withdraw quote");
                int beforeWallet=c.coins;
                tap("确认取出");check(bank.positions().size()==1&&c.coins==beforeWallet,"stale withdrawal requires reconfirmation");
                check(DesktopInteractionTest.field(pet,"currentTownPage")==withdrawalPage&&WindowManager.lastView==withdrawalShell,"stale withdrawal refresh preserves page/window");
                tap("确认取出");
                check(bank.positions().isEmpty(),"UI withdraw");
                pet.onDestroy();pet=null;
                System.out.println("PASS: desktop bank real click path: choose collateral, quote, borrow, repay/reclaim, new product deposit and withdraw.");
            }catch(Throwable t){error[0]=t;t.printStackTrace();}finally{if(pet!=null)pet.onDestroy();}
        });
        System.exit(error[0]==null?0:1);
    }
}
