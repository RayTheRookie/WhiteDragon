package com.peachice.whitedragon;

/** One manual, current-response game command. The Host calls the very same
 * local domain operation and event/presentation code as the corresponding UI. */
final class GameActionExecutor {
    interface Host {
        int currentActivity();
        boolean routineAvailable();
        boolean startActivity(int kind);
        boolean stopActivity();
        int trade(int kind,int item,int amount,boolean buying,long quoteWall);
        int use(int kind,int item);
        boolean equip(boolean skin,int item);
        int checkIn();
    }
    static final class Result {
        final boolean success;
        final String action,message;
        Result(boolean success,String action,String message){this.success=success;this.action=action;this.message=message;}
    }
    static final class Snapshot {
        final long wall;
        private final int[][] counts; private boolean consumed;
        Snapshot(CareModel care,WorkshopEconomy market,long wall){
            this.wall=wall;counts=new int[5][];
            for(int kind=0;kind<counts.length;kind++){
                counts[kind]=new int[size(kind)];
                for(int item=0;item<counts[kind].length;item++)counts[kind][item]=market.count(care,kind,item);
            }
        }
        int count(int kind,int item){return counts[kind][item];}
        boolean claim(){if(consumed)return false;consumed=true;return true;}
    }
    private static int size(int kind){
        switch(kind){case WorkshopEconomy.FOOD:return CareModel.NAME.length;case WorkshopEconomy.GOODS:return CareModel.STORE_NAME.length;
            case WorkshopEconomy.RAW:return WorkshopEconomy.RAW_NAME.length;case WorkshopEconomy.TOOL:return WorkshopEconomy.TOOL_NAME.length;
            case WorkshopEconomy.TRASH:return WorkshopEconomy.TRASH_COUNT;default:return 0;}
    }
    private static final class Item {
        final int kind,id;
        Item(int kind,int id){this.kind=kind;this.id=id;}
    }
    private static Item item(String input){
        int kind=GameAction.itemKind(input),id=GameAction.itemIndex(input);
        return kind>=0&&kind<5&&id>=0&&id<size(kind)?new Item(kind,id):null;
    }
    static int activity(String value){
        switch(value==null?"":value){case "study":return CareModel.READ;case "walk":return CareModel.WALK;
            case "exercise":return CareModel.TRAIN;case "sleep":return CareModel.NAP;default:return -1;}
    }
    static String activityName(int kind){
        switch(kind){case CareModel.READ:return "学习";case CareModel.WALK:return "散步";case CareModel.TRAIN:return "锻炼";case CareModel.NAP:return "睡觉";default:return "活动";}
    }
    private static Result no(String action,String message){return new Result(false,action,message);}
    private static Result yes(String action,String message){return new Result(true,action,message);}
    static Result execute(GameAction command,String user,CareModel care,WorkshopEconomy market,Cosmetics cosmetics,Host host,Snapshot snapshot,long now,boolean ready){
        String action=command==null?"未识别":command.kind;
        if(snapshot==null||!snapshot.claim()||!ready)return no(action,"刚才的操作已经过时啦，这次先不动。");
        if(command==null)return no(action,"这次操作没看明白，没动任何东西哦。");
        if(!command.authorizedBy(user))return no(action,"这件事还没说清楚呢，小龙先不动。");
        switch(action){
            case "start_activity":{
                int kind=activity(command.activity);if(kind<0)return no(action,"小龙还不会这项活动。");
                if(host.currentActivity()==kind)return yes(action,"我已经在"+activityName(kind)+"啦，不用重新开始。");
                if(market.busy()||!host.routineAvailable())return no(action,"小龙现在还在忙，等空下来再"+activityName(kind)+"吧。");
                int check=care.activityCheck(kind,now);
                if(check!=0)return no(action,check==1?"爪爪累啦，先歇会儿再说。":check==2?"肚子空空的，先吃点东西吧。":"小龙还在休息呢，待会儿再来。");
                if(!host.startActivity(kind))return no(action,"这次没能开始，稍等一会儿吧。");
                return yes(action,"好啦，小龙去"+activityName(kind)+"啦！");
            }
            case "stop_activity":{
                int current=host.currentActivity(),requested=activity(command.activity);
                if(current<0||requested>=0&&requested!=current)return no(action,"小龙现在没在做这项活动哦。");
                if(!host.stopActivity())return no(action,"这次没能结束活动。");
                return yes(action,"好啦，先结束"+activityName(current)+"，歇歇吧。");
            }
            case "sell_item":case "buy_item":{
                Item target=item(command.itemId);if(target==null)return no(action,"没找到这件商品，小龙没动背包。");
                boolean buy="buy_item".equals(action);
                if(!market.unlocked(care,target.kind,target.id))return no(action,"这件物品还没有解锁呢。");
                int current=market.count(care,target.kind,target.id),qty=command.quantity;
                if(!buy&&qty==0){
                    // "All" refers to the stock the request saw, not newly acquired stock.
                    if(current!=snapshot.count(target.kind,target.id))return no(action,"背包数量刚变过，再确认一下要卖多少吧。");
                    qty=current;
                }
                if(qty<1||qty>CareModel.MAX_STACK)return no(action,"这次数量不合适，没有交易。");
                if(!buy&&current<qty)return no(action,"背包里没有这么多，没卖出哦。");
                if(WorkshopEconomy.hour(snapshot.wall)!=WorkshopEconomy.hour(now))return no(action,"刚换了行情呢，再说一次就好。");
                int wallet=care.coins,code=host.trade(target.kind,target.id,qty,buy,snapshot.wall);
                if(code!=1)return no(action,code==-4?"刚换了行情呢，再说一次就好。":code==-3?"这个工具正在加工，不能卖。":code==-2?"库存或钱包已经到上限啦。":code==-1?"这件东西不能这样交易。":buy?"Tokens 不够啦，没买成。":"库存不足，没卖成。");
                int delta=buy?wallet-care.coins:care.coins-wallet;String name=WorkshopEconomy.name(target.kind,target.id);
                return yes(action,(buy?"买到":"卖掉")+name+" ×"+qty+"，"+(buy?"花了":"收到")+CareModel.tokenLabel(delta)+" Tokens！");
            }
            case "use_item":{
                Item target=item(command.itemId);
                if(target==null||command.quantity!=1)return no(action,"一次只用一件东西哦。");
                if(target.kind!=WorkshopEconomy.FOOD&&target.kind!=WorkshopEconomy.GOODS&&!(target.kind==WorkshopEconomy.TRASH&&WorkshopEconomy.canUseOdd(target.id)))return no(action,"这件物品不能直接使用。");
                if(!market.unlocked(care,target.kind,target.id))return no(action,"这件商品还没有解锁。");
                if(market.count(care,target.kind,target.id)<1)return no(action,"背包里已经没有这件东西啦。");
                if(market.busy()||!host.routineAvailable())return no(action,"小龙正在忙，等会儿再用这件吧。");
                care.digest(now);
                if(target.kind==WorkshopEconomy.FOOD){
                    if(now<care.moodUntil)return no(action,"小龙现在还在休息，晚点再吃吧。");
                    if(care.fullness+CareModel.FOOD[target.id]>100)return no(action,"已经吃饱啦，这次没有继续喂哦。");
                }
                int code=host.use(target.kind,target.id);
                if(code!=1)return no(action,"这次没有用掉这件东西，再试试吧。");
                return yes(action,"小龙已经用掉一件"+WorkshopEconomy.name(target.kind,target.id)+"啦！");
            }
            case "equip_item":{
                int kind=GameAction.itemKind(command.itemId),id=GameAction.itemIndex(command.itemId);
                if((kind!=5&&kind!=6)||id<0)return no(action,"小龙没找到这款装扮。");
                boolean skin=kind==5;
                if(!cosmetics.owns(skin,id))return no(action,"这款还没买到呢，小龙没有替你花钱。");
                if(!host.equip(skin,id))return no(action,"这次没有更换装扮。");
                return yes(action,"嘿嘿，换上"+(skin?Cosmetics.SKIN_NAMES:Cosmetics.FONT_NAMES)[id]+"啦！");
            }
            case "check_in":{
                if(market.signedToday(now))return no(action,"今天已经签到过啦。");
                int earned=host.checkIn();return earned>0?yes(action,"签到成功，领到"+CareModel.tokenLabel(earned)+" Tokens！"):no(action,"钱包已经满啦，这次没能领到签到奖励。");
            }
            default:return no(action,"小龙不会执行这个操作哦。");
        }
    }
}