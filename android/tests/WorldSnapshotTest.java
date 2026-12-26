package com.peachice.whitedragon;

import org.json.*;
import java.util.*;

/** Maximum legitimate inventory/ledger fixture + read-only current-state assertions. */
public final class WorldSnapshotTest {
    static void check(boolean ok,String msg){if(!ok)throw new AssertionError(msg);}
    static long WALL=1700000000000L;
    static JSONObject make(CareModel c,WorkshopEconomy w,BankModel b,LotteryModel l,Cosmetics cosmetics,long wall)throws Exception{
        return WorldSnapshot.capture(c,w,b,l,cosmetics,wall,"bank","town_page","小龙银行 · 我的持有",-1,"workshop","active",2500,7500L,true);
    }
    static void fixture(CareModel c,WorkshopEconomy w,BankModel b,LotteryModel l,Cosmetics cosmetics){fixture(c,w,b,l,cosmetics,WALL);}
    static void fixture(CareModel c,WorkshopEconomy w,BankModel b,LotteryModel l,Cosmetics cosmetics,long wall){
        c.tier=3;c.coins=CareModel.MAX_TOKEN/2;c.fullness=100;c.energy=100;c.health=100;c.fitness=100;
        Arrays.fill(c.foodBag,99);Arrays.fill(c.storeBag,99);Arrays.fill(w.rawBag,99);Arrays.fill(w.toolBag,1);Arrays.fill(w.oddBag,99);
        w.changePledge(c,WorkshopEconomy.TRASH,0,99);
        cosmetics.load((1<<Cosmetics.SKIN_NAMES.length)-1,(1<<Cosmetics.FONT_NAMES.length)-1,5,5);
        for(int i=0;i<BankModel.MAX_POSITIONS;i++)check(b.deposit(c,BankModel.FIRST_PRODUCT+i%(BankModel.PRODUCTS.length-BankModel.FIRST_PRODUCT),10000,wall)==1,"deposit "+i);
        for(int j=0;j<BankModel.MAX_LOANS;j++){
            List<BankModel.Pledge> pledge=new ArrayList<>();
            for(int i=0;i<BankModel.MAX_COLLATERAL_STACKS;i++)pledge.add(new BankModel.Pledge(WorkshopEconomy.FOOD,i,1));
            int value=b.collateralValue(c,w,pledge,wall);
            check(value>0&&b.borrow(c,w,pledge,wall,value)==1,"loan "+j);
        }
        for(int i=0;i<LotteryModel.MAX_TICKETS;i++)check(l.buyTown(c,new int[]{1,2,3,4,5,6},i%8+1,wall).accepted,"ticket "+i);
        // Leave room for crafted output; reserve actual ingredients, not guessed finished items.
        c.foodBag[0]=50;
        check(w.start(c,new int[]{0,1},-1,1)==1,"actual workshop start");
    }
    static void test()throws Exception{
        CareModel c=new CareModel();WorkshopEconomy w=new WorkshopEconomy();BankModel b=new BankModel(17);LotteryModel l=new LotteryModel(42);Cosmetics cosmetics=new Cosmetics();
        fixture(c,w,b,l,cosmetics);
        String bs=b.save(),ls=l.save(),ws=w.save();
        JSONObject world=make(c,w,b,l,cosmetics,WALL);
        check(world.toString().equals(make(c,w,b,l,cosmetics,WALL).toString()),"deterministic same facts");
        check(world.toString().length()<WorldSnapshot.MAX_CHARS,"world budget exceeded "+world.toString().length());
        JSONObject inventory=world.getJSONObject("inventory"),bank=world.getJSONObject("bank"),lottery=world.getJSONObject("lottery"),job=world.getJSONObject("workshop");
        check(inventory.getJSONArray("food").length()==CareModel.NAME.length,"full food inventory");
        check(inventory.getJSONArray("food").getJSONArray(0).getInt(2)==c.foodBag[0],"food count");
        check(inventory.getJSONArray("goods").length()==CareModel.STORE_NAME.length,"supplies");
        check(inventory.getJSONArray("materials").length()==WorkshopEconomy.RAW_NAME.length,"materials");
        check(inventory.getJSONArray("tools").length()==WorkshopEconomy.TOOL_NAME.length,"tools");
        check(inventory.getJSONArray("waste").length()==WorkshopEconomy.TRASH_COUNT,"all waste");
        check(inventory.getJSONArray("owned_skins").length()==Cosmetics.SKIN_NAMES.length&&inventory.getJSONArray("owned_fonts").length()==Cosmetics.FONT_NAMES.length&&inventory.getJSONArray("owned_fonts").getJSONArray(5).getInt(0)==5&&inventory.getJSONArray("owned_fonts").getJSONArray(5).getString(1).equals(Cosmetics.FONT_NAMES[5])&&inventory.getInt("equipped_font_id")==5,"cosmetic ownership");
        check(bank.getJSONArray("positions").length()==BankModel.MAX_POSITIONS&&bank.getJSONArray("loans").length()==BankModel.MAX_LOANS,"all bank holdings");
        check(bank.getJSONArray("loans").getJSONObject(0).getJSONArray("collateral").length()==BankModel.MAX_COLLATERAL_STACKS,"all loan collateral");
        check(bank.getInt("benchmark_8h_bps")==800&&bank.getInt("new_loan_24h_fee_bps")==3600&&bank.getInt("new_deposit_min_tokens")==500,"public bank benchmark");
        JSONArray products=world.getJSONObject("capabilities").getJSONArray("bank_products");
        check(products.length()==6&&products.getJSONArray(0).getBoolean(5)&&products.getJSONArray(0).getInt(6)==70&&products.getJSONArray(4).getInt(7)==970&&products.getJSONArray(5).getInt(6)==8000&&products.getJSONArray(5).getInt(7)==2470,"only currently offered public terms, not outcome");
        check(bank.getInt("principal_tokens")==b.principalTotal()&&bank.getInt("unrepaid_principal_tokens")==b.debtTotal(),"bank totals");
        check(bank.getJSONArray("positions").getJSONObject(0).getInt("withdraw_now_tokens")==b.snapshotQuote(b.positions().get(0).id,WALL).payout,"quote equals UI value");
        check(lottery.getInt("ticket_count")==LotteryModel.MAX_TICKETS&&lottery.getJSONArray("tickets").length()==LotteryModel.MAX_TICKETS,"every pending ticket");
        JSONArray first=lottery.getJSONArray("tickets").getJSONArray(0);check(first.getJSONArray(3).length()==6&&first.getString(5).equals("awaiting_draw"),"selection and draw status");
        check(job.getBoolean("working")&&job.getLong("remaining_ms")==w.remainingMs()&&job.getJSONArray("materials").length()==2,"active crafting");
        check(!job.has("output_id")&&!job.has("output_kind"),"unannounced recipe result");
        check(world.getJSONObject("capabilities").getJSONArray("games").length()==CareModel.GAME_COUNT,"all game features");
        check(world.getJSONObject("economy").getInt("wallet_tokens")==c.coins,"wallet");
        JSONObject future=make(c,w,b,l,cosmetics,WALL+2*BankModel.LOAN_TERM_MS);
        check(future.getJSONObject("lottery").getJSONArray("tickets").getJSONArray(0).getString(5).equals("ready_to_claim"),"draw ready");
        check(future.getJSONObject("bank").getJSONArray("loans").getJSONObject(0).getString("status").equals("overdue_pending_observation"),"overdue state without mutating model");
        check(bs.equals(b.save())&&ls.equals(l.save())&&ws.equals(w.save()),"read-only snapshot changed ledger");
        String json=world.toString();for(String forbidden:new String[]{"committedRate","committed_rate","seed","private_key","password","api_key","drawn_numbers","hidden_cards"})check(!json.contains(forbidden),"forbidden leak "+forbidden);
        c.tier=0;
        JSONArray games=make(c,w,b,l,cosmetics,WALL).getJSONObject("capabilities").getJSONArray("games");
        for(int i=0;i<games.length();i++)check(games.getJSONArray(i).getBoolean(3)==c.gameUnlocked(i),"tier game availability "+i);
        System.out.println("PASS maximum legitimate local world inventory/12 holdings/6 loans/80 tickets, current workshop, quotes and read-only deterministic schema, no hidden outcomes; "+json.length()+" chars.");
    }
    public static void main(String[] args)throws Exception{test();}
}
