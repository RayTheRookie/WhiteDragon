package com.peachice.whitedragon;

import org.json.JSONObject;

/** Exercises the real executor used by the Android manual-response callback.
 * The test Host substitutes only UI/animation; each transaction uses real models. */
public final class AndroidGameActionExecutorTest {
    private static final long NOW=1735218000100L;
    private static void check(boolean ok,String why){if(!ok)throw new AssertionError(why);}
    private static GameAction action(String kind,String id,int qty,String activity)throws Exception{
        JSONObject json=new JSONObject().put("kind",kind);
        if(id!=null)json.put("item_id",id);
        if(qty>=0)json.put("quantity",qty);
        if(activity!=null)json.put("activity",activity);
        GameAction a=GameAction.parse(json);check(a!=null,"parse "+json);return a;
    }
    private static final class ModelHost implements GameActionExecutor.Host {
        final CareModel care;final WorkshopEconomy market;final Cosmetics cosmetics;int current=-1,calls,starts,stops;boolean animatable=true;
        ModelHost(CareModel care,WorkshopEconomy market,Cosmetics cosmetics){this.care=care;this.market=market;this.cosmetics=cosmetics;}
        public int currentActivity(){return current;}
        public boolean routineAvailable(){return animatable;}
        public boolean startActivity(int kind){calls++;starts++;current=kind;return true;}
        public boolean stopActivity(){calls++;stops++;current=-1;return true;}
        public int trade(int kind,int id,int quantity,boolean buying,long wall){calls++;return buying?market.buy(care,kind,id,quantity,wall):market.sell(care,kind,id,quantity,wall);}
        public int use(int kind,int id){calls++;if(kind==WorkshopEconomy.FOOD)return care.useFood(id,false,NOW);if(kind==WorkshopEconomy.GOODS)return care.useStore(id,NOW);return market.useOdd(care,id)?1:0;}
        public boolean equip(boolean skin,int id){calls++;return cosmetics.owns(skin,id)&&cosmetics.purchaseOrEquip(care,skin,id)==2;}
        public int checkIn(){calls++;return market.signIn(care,NOW);}
    }
    private static GameActionExecutor.Result run(GameAction a,String user,ModelHost host,GameActionExecutor.Snapshot snap,long wall,boolean ready){
        return GameActionExecutor.execute(a,user,host.care,host.market,host.cosmetics,host,snap,wall,ready);
    }
    private static GameActionExecutor.Result run(GameAction a,String user,ModelHost host){return run(a,user,host,new GameActionExecutor.Snapshot(host.care,host.market,NOW),NOW,true);}
    public static void main(String[] args)throws Exception{
        CareModel c=new CareModel();WorkshopEconomy w=new WorkshopEconomy();Cosmetics cosmetics=new Cosmetics();
        c.coins=100_000;c.fullness=55;c.energy=95;c.lastDigest=NOW;c.lastEnergy=NOW;
        ModelHost h=new ModelHost(c,w,cosmetics);
        GameAction study=action("start_activity",null,-1,"study");
        int knowledge=c.knowledge;
        GameActionExecutor.Result started=run(study,"傻子龙要不你学点习吧",h);
        check(started.success&&h.current==CareModel.READ&&h.starts==1&&c.knowledge==knowledge,"study enters real selected activity without instant knowledge");
        for(int i=0;i<30;i++)check(c.activityTick(CareModel.READ,1000,NOW),"timed activity actually progresses");
        check(c.readMillis==30_000&&c.knowledge>knowledge,"real study rewards after elapsed time only");
        check(run(study,"去学习吧",h).success&&h.starts==1,"already studying does not restart");
        GameAction stop=action("stop_activity",null,-1,"study");
        check(run(stop,"停止学习",h).success&&h.current==-1&&h.stops==1,"stopping actually ends activity");
        int calls=h.calls;
        check(!run(study,"你喜欢学习吗？",h).success&&h.calls==calls,"question cannot start an activity");
        h.animatable=false;check(!run(study,"去学习吧",h).success&&h.calls==calls,"animation/work guard");h.animatable=true;

        c.foodBag[0]=5;int bid=w.sellPrice(WorkshopEconomy.FOOD,0,NOW),wallet=c.coins;
        GameAction sell=action("sell_item","food:0",3,null);GameActionExecutor.Snapshot one=new GameActionExecutor.Snapshot(c,w,NOW);
        GameActionExecutor.Result sold=run(sell,"把背包里的3块饼干卖掉",h,one,NOW,true);
        check(sold.success&&c.foodBag[0]==2&&c.coins-wallet==bid*3&&sold.message.contains(CareModel.tokenLabel(bid*3)),"sale real stock + exact current quote");
        calls=h.calls;check(!run(sell,"把背包里的3块饼干卖掉",h,one,NOW,true).success&&h.calls==calls,"same response cannot execute twice");
        GameAction all=action("sell_item","food:0",0,null);GameActionExecutor.Snapshot old=new GameActionExecutor.Snapshot(c,w,NOW);
        c.foodBag[0]++;
        check(!run(all,"把背包里所有饼干卖掉",h,old,NOW,true).success&&c.foodBag[0]==3&&h.calls==calls,"sell-all cannot include newly acquired items");
        wallet=c.coins;
        check(run(all,"把背包里那几块饼干卖了吧",h).success&&c.foodBag[0]==0&&c.coins-wallet==bid*3,"sell all exactly actual inventory");
        c.foodBag[0]=3;wallet=c.coins;calls=h.calls;
        check(!run(sell,"不要卖饼干",h).success&&!run(sell,"饼干卖多少钱？",h).success&&!run(sell,"卖3块小蛋糕",h).success&&c.foodBag[0]==3&&c.coins==wallet&&h.calls==calls,"negated/question/wrong-item requests safe");
        check(!run(sell,"卖掉3块饼干",h,new GameActionExecutor.Snapshot(c,w,NOW),NOW+WorkshopEconomy.HOUR_MS,true).success&&h.calls==calls,"quote hour stale");
        check(!run(sell,"卖掉3块饼干",h,null,NOW,true).success&&!run(sell,"卖掉3块饼干",h,new GameActionExecutor.Snapshot(c,w,NOW),NOW,false).success&&h.calls==calls,"not manual or stale screen cannot execute");

        GameAction buy=action("buy_item","food:0",2,null);wallet=c.coins;int ask=w.buyPrice(WorkshopEconomy.FOOD,0,NOW);
        check(run(buy,"买2块饼干",h).success&&c.foodBag[0]==5&&wallet-c.coins==2*ask,"buy uses exact current price and quantity");
        c.coins=0;calls=h.calls;check(!run(buy,"买2块饼干",h).success&&c.foodBag[0]==5&&c.coins==0,"insufficient funds no phantom buy");
        c.coins=100_000;c.fullness=40;
        GameAction use=action("use_item","food:0",1,null);
        check(run(use,"吃一块饼干",h).success&&c.foodBag[0]==4&&c.fullness==56,"consumed actual one food");
        c.fullness=100;calls=h.calls;check(!run(use,"吃一块饼干",h).success&&c.foodBag[0]==4&&c.fullness==100&&h.calls==calls,"no forced overfeeding");
        c.storeBag[0]=1;c.cleanliness=20;
        GameAction bath=action("use_item","goods:0",1,null);
        check(run(bath,"用一块香皂",h).success&&c.storeBag[0]==0&&c.cleanliness>20,"real supply consumed");
        c.coins=100_000;wallet=c.coins;GameAction checkIn=action("check_in",null,-1,null);
        check(run(checkIn,"帮我每日签到",h).success&&c.coins-wallet==WorkshopEconomy.SIGN_IN_REWARD,"real daily reward");
        wallet=c.coins;calls=h.calls;check(!run(checkIn,"帮我每日签到",h).success&&c.coins==wallet&&h.calls==calls,"daily reward never repeats");
        GameAction equip=action("equip_item","skin:1",1,null);wallet=c.coins;
        check(!run(equip,"装备墨线漫画",h).success&&c.coins==wallet&&!cosmetics.owns(true,1),"equip cannot secretly purchase");
        check(cosmetics.purchaseOrEquip(c,true,1)==1&&cosmetics.purchaseOrEquip(c,true,0)==2,"fixture already-owned cosmetics");wallet=c.coins;
        check(run(equip,"装备墨线漫画",h).success&&cosmetics.skin==1&&c.coins==wallet,"owned cosmetic equips without charging");
        // Invalid/missing action consumes this response, and cannot be replaced or replayed.
        GameActionExecutor.Snapshot rejected=new GameActionExecutor.Snapshot(c,w,NOW);calls=h.calls;
        check(!run(null,"卖掉3块饼干",h,rejected,NOW,true).success&&!run(sell,"卖掉3块饼干",h,rejected,NOW,true).success&&h.calls==calls,"invalid action consumes request without execution");
        GameAction locked=action("buy_item","food:21",1,null);wallet=c.coins;calls=h.calls;
        check(!run(locked,"买一份黄油蒜香龙虾",h).success&&c.coins==wallet&&h.calls==calls,"tier lock revalidated");
        c.foodBag[0]=CareModel.MAX_STACK;wallet=c.coins;
        check(!run(buy,"买2块饼干",h).success&&c.foodBag[0]==CareModel.MAX_STACK&&c.coins==wallet,"stack cap revalidated");
        c.fullness=100;c.fitness=100;w.rawBag[0]=2;w.rawBag[2]=2;w.toolBag[0]=1;
        check(w.start(c,new int[]{0,2},0,1)==1&&w.busy(),"fixture real processing with reserved tool");
        GameAction tool=action("sell_item","tools:0",1,null);wallet=c.coins;
        check(!run(tool,"卖掉1个搅拌碗",h).success&&w.toolBag[0]==1&&c.coins==wallet&&w.busy(),"processing tool cannot be sold");
        calls=h.calls;check(!run(study,"去学习吧",h).success&&h.calls==calls,"workshop active prevents new care task");
        System.out.println("PASS Android game-action executor real domain study/timing, stop, buy/sell/all, stale/duplicate/auth, use/overfeed, daily/equipment");
    }
}