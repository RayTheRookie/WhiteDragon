package com.peachice.whitedragon;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import java.util.List;

/** Read-only current local game world, independent from event/history storage. */
final class WorldSnapshot {
    static final int VERSION=1, MAX_CHARS=24000;
    private static final String[] KINDS={"food","goods","materials","tools","waste"};
    private static final String[] GAME_NAMES={"投篮","跳绳","桌面冰球","飞翔小龙","五子棋","滑雪大冒险","愤怒的小龙","超级马里龙","跳一跳","合成大龙娘","消消龙","龙了个龙","拯救小龙"};
    private static final String[] FEATURES={"home","daily_activities","shop","inventory","workshop","market","bank","lottery","casino","temple","playground","cosmetics","settings","chat"};
    static String sceneForPage(String page){
        if(page.contains("背包"))return "inventory";
        if(page.contains("设置"))return "settings";
        if(page.contains("工坊")||page.contains("加工"))return "workshop";
        if(page.contains("日常")||page.contains("养成"))return "home";
        if(page.contains("银行"))return "bank";
        if(page.contains("百货")||page.contains("交易")||page.contains("货架")||page.contains("原料"))return "shop";
        if(page.contains("游乐场"))return "playground";
        if(page.contains("彩票")||page.contains("纸票"))return "lottery";
        if(page.contains("祈愿寺"))return "temple";
        if(page.contains("赌场"))return "casino";
        if(page.contains("小龙之家"))return "home";
        return "town_page";
    }
    private static JSONArray row(Object... values){JSONArray a=new JSONArray();for(Object v:values)a.put(v);return a;}
    private static int count(int kind){
        switch(kind){case WorkshopEconomy.FOOD:return CareModel.NAME.length;case WorkshopEconomy.GOODS:return CareModel.STORE_NAME.length;
        case WorkshopEconomy.RAW:return WorkshopEconomy.RAW_NAME.length;case WorkshopEconomy.TOOL:return WorkshopEconomy.TOOL_NAME.length;case WorkshopEconomy.TRASH:return WorkshopEconomy.TRASH_COUNT;default:return 0;}
    }
    static JSONObject capture(CareModel care,WorkshopEconomy workshop,BankModel bank,LotteryModel lottery,Cosmetics cosmetics,long wall,
                              String district,String ui,String page,int gameId,String activity,String activityStatus,long elapsedMs,Long remainingMs,boolean autonomous)throws JSONException{
        JSONObject out=new JSONObject().put("schema_version",VERSION).put("captured_at_ms",wall);
        JSONObject place=new JSONObject().put("last_town_district",ChatContext.bounded(district,40)).put("ui",ChatContext.bounded(ui,32))
                .put("page",ChatContext.bounded(page,72));
        if(gameId>=0&&gameId<ActivityResult.GAME_IDS.length)place.put("minigame_id",ActivityResult.GAME_IDS[gameId]).put("minigame_name",GAME_NAMES[gameId]);
        out.put("location",place);
        JSONObject active=new JSONObject().put("kind",ChatContext.bounded(activity,32)).put("status",ChatContext.bounded(activityStatus,24)).put("autonomous",autonomous);
        if(elapsedMs>=0)active.put("elapsed_ms",elapsedMs);
        if(remainingMs!=null)active.put("remaining_ms",Math.max(0,remainingMs));
        out.put("active_activity",active);
        JSONObject inv=new JSONObject().put("columns",row("id","name","count"));
        for(int k=0;k<KINDS.length;k++){
            JSONArray items=new JSONArray();
            for(int i=0;i<count(k);i++){int n=workshop.count(care,k,i);if(n>0)items.put(row(i,WorkshopEconomy.name(k,i),n));}
            inv.put(KINDS[k],items);
        }
        JSONArray skins=new JSONArray(),fonts=new JSONArray();
        for(int i=0;i<Cosmetics.SKIN_NAMES.length;i++)if(cosmetics.owns(true,i))skins.put(row(i,Cosmetics.SKIN_NAMES[i],1));
        for(int i=0;i<Cosmetics.FONT_NAMES.length;i++)if(cosmetics.owns(false,i))fonts.put(row(i,Cosmetics.FONT_NAMES[i],1));
        inv.put("owned_skins",skins).put("owned_fonts",fonts).put("equipped_skin_id",cosmetics.skin).put("equipped_font_id",cosmetics.font);
        out.put("inventory",inv);
        JSONObject bankJson=new JSONObject().put("benchmark_8h_bps",BankModel.BENCHMARK_8H_BPS).put("new_loan_24h_fee_bps",BankModel.LOAN_FEE_BPS).put("new_deposit_min_tokens",BankModel.MIN_DEPOSIT).put("principal_tokens",bank.principalTotal()).put("unrepaid_principal_tokens",bank.debtTotal()).put("defaults",bank.defaults());
        JSONArray positions=new JSONArray(),loans=new JSONArray();
        long valuation=0,debtDue=0,loanClock=bank.snapshotClock(wall);
        for(BankModel.Position p:bank.positions()){
            BankModel.Quote q=bank.snapshotQuote(p.id,wall);
            // Quote is exactly what the user can see if withdrawn now, never hidden future committed rate.
            if(q==null)continue;
            JSONObject item=new JSONObject().put("id",p.id).put("product_id",p.product).put("name",BankModel.positionName(p.product))
                    .put("principal_tokens",q.principal).put("withdraw_now_tokens",q.payout).put("early_fee_tokens",q.fee)
                    .put("opened_at_ms",p.openedAt).put("mature",q.mature).put("remaining_ms",q.remainingMs);
            if(BankModel.PRODUCTS[p.product].termMinutes>0)item.put("due_at_ms",p.openedAt+BankModel.PRODUCTS[p.product].termMinutes*BankModel.MINUTE);
            positions.put(item);valuation+=q.payout;
        }
        for(BankModel.Loan l:bank.loans()){
            long remain=l.remaining(loanClock);
            String state=l.repaid?"repaid_collateral_claimable":remain==0?"overdue_pending_observation":"active";
            JSONArray pledges=new JSONArray();
            for(BankModel.Pledge p:l.collateral)pledges.put(row(KINDS[p.kind],p.item,WorkshopEconomy.name(p.kind,p.item),p.quantity));
            loans.put(new JSONObject().put("id",l.id).put("status",state).put("principal_tokens",l.principal)
                    .put("collateral_value_at_borrow_tokens",l.value).put("contract_fee_bps",l.feeBps).put("repay_due_tokens",l.repaid?0:l.due())
                    .put("opened_at_ms",l.openedAt).put("due_at_ms",l.openedAt+BankModel.LOAN_TERM_MS)
                    .put("remaining_ms",remain).put("collateral",pledges));
            if(!l.repaid)debtDue+=l.due();
        }
        out.put("bank",bankJson.put("withdraw_now_total_tokens",valuation).put("repay_due_total_tokens",debtDue)
                .put("positions",positions).put("loans",loans).put("collateral_columns",row("kind","id","name","count")));
        JSONArray tickets=new JSONArray();
        long lotteryClock=lottery.snapshotClock(wall);
        for(LotteryModel.Ticket t:lottery.tickets()){
            JSONArray red=new JSONArray();for(int r:t.selection.red)red.put(r);
            tickets.put(row(t.id,t.drawAt,t.rule==LotteryModel.TOWN?"town":"legacy",red,t.selection.blue,lotteryClock>=t.drawAt?"ready_to_claim":"awaiting_draw"));
        }
        out.put("lottery",new JSONObject().put("ticket_count",lottery.ticketCount()).put("columns",row("id","draw_at_ms","rule","selected_red","selected_blue","status")).put("tickets",tickets));
        JSONObject job=new JSONObject().put("working",workshop.busy()).put("discovered_recipes",workshop.discoveredCount())
                .put("remaining_ms",workshop.busy()?workshop.remainingMs():0);
        if(workshop.busy()){
            long total=workshop.totalMs(),remain=workshop.remainingMs();
            JSONArray materials=new JSONArray();
            for(int i:new int[]{workshop.jobA(),workshop.jobB(),workshop.jobC()})if(i>=0&&i<WorkshopEconomy.MATERIAL_COUNT)materials.put(row(i,WorkshopEconomy.materialName(i)));
            job.put("materials",materials).put("material_columns",row("id","name")).put("batch_qty",workshop.batchQty()).put("material_units_per_slot",workshop.jobUnitsPerSlot()).put("total_ms",total)
                    .put("progress_percent",total>0?Math.min(100,Math.max(0,100*(total-remain)/total)):0);
            if(workshop.jobTool()>=0)job.put("tool",row(workshop.jobTool(),WorkshopEconomy.TOOL_NAME[workshop.jobTool()]));
            // Recipe output is hidden until crafting actually completes; never expose prediction.
        }
        out.put("workshop",job);
        int tier=Math.max(0,Math.min(3,care.tier));
        JSONArray features=new JSONArray(),games=new JSONArray(),shop=new JSONArray(),products=new JSONArray();
        for(String feature:FEATURES)features.put(row(feature,0,true));
        for(int i=0;i<CareModel.GAME_COUNT;i++)games.put(row(ActivityResult.GAME_IDS[i],GAME_NAMES[i],CareModel.gameTier(i),care.gameUnlocked(i),care.bestScores[i]));
        for(int k=0;k<KINDS.length;k++){
            int total=count(k),unlocked=0;for(int i=0;i<total;i++)if(workshop.unlocked(care,k,i))unlocked++;
            shop.put(row(KINDS[k],unlocked,total));
        }
        for(int i=BankModel.FIRST_PRODUCT;i<BankModel.PRODUCTS.length;i++){
            BankModel.Product p=BankModel.PRODUCTS[i];
            products.put(row(i,p.name,p.tier,tier>=p.tier,p.termMinutes==0?60:p.termMinutes,p.termMinutes==0,p.rateBps,BankModel.expectedBps(i),p.earlyFeeBps,p.maxLossBps,p.risky));
        }
        out.put("capabilities",new JSONObject().put("tier_index",tier).put("feature_columns",row("id","min_tier","available")).put("features",features)
                .put("game_columns",row("id","name","required_tier","unlocked","best_score")).put("games",games)
                .put("shop_columns",row("kind","unlocked_count","catalog_count")).put("shop",shop)
                .put("bank_product_columns",row("id","name","required_tier","available","rate_period_minutes","flexible","max_return_bps","expected_return_bps","early_fee_bps","max_loss_bps","risky")).put("bank_products",products)
                .put("evolution_available",care.canUpgrade()).put("next_evolution_cost_tokens",tier<3?care.upgradeCost():0));
        out.put("economy",new JSONObject().put("wallet_tokens",care.coins)
                .put("game_rewards_today_tokens",care.gameTokenDay>=WorkshopEconomy.dayKey(wall)?care.gameTokensToday:0)
                .put("casino_initial_stake_cap_tokens",CasinoModel.initialBetCap(care)).put("daily_game_reward_cap_tokens",care.dailyGameCap()).put("round_game_reward_cap_tokens",care.roundGameCap())
                .put("daily_sign_in_claimed",workshop.signedToday(wall)).put("emergency_rations_left",workshop.rationsLeft(wall)));
        // All row counts are constrained by existing game-model caps and catalog sizes. No transcripts,
        // seeds, unannounced outcomes, hidden cards, user files, identity, financial accounts, or OS input.
        if(out.toString().length()>MAX_CHARS)throw new JSONException("world snapshot exceeds supported schema bound");
        return out;
    }
}
