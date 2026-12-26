package com.peachice.whitedragon;

import java.util.Random;

/** Pure text substitution at an existing occasional local idle utterance. No timer,
 * care/model state changes, API, persistence or shared simulation RNG. */
final class IdleDragonTips {
    static final int MIN_ORDINARY=3, CHANCE_PERCENT=27;
    static final int TOWN=0,BAG=1,DAILY=2,CRAFT=3,TOUCH=4,GAME=5,MOTION=6;
    static final class Entry {
        final int topic,game,minTier; final boolean androidOnly; final String text;
        Entry(int topic,int game,int minTier,boolean androidOnly,String text){
            this.topic=topic;this.game=game;this.minTier=minTier;this.androidOnly=androidOnly;this.text=text;
        }
        boolean allowed(int tier,boolean android){
            return tier>=minTier&&(!androidOnly||android)&&(game<0||CareModel.gameTier(game)<=tier);
        }
    }
    private static Entry tip(int topic,String text){return new Entry(topic,-1,0,false,text);}
    private static Entry tier(int topic,int minTier,String text){return new Entry(topic,-1,minTier,false,text);}
    private static Entry game(int mode,String text){return new Entry(GAME,mode,0,false,text);}
    private static Entry phone(String text){return new Entry(MOTION,-1,0,true,text);}
    // Authored little observations about existing verified mechanics, never an
    // exhaustive tutorial, mandate or real-world payment/monitoring claim.
    static final Entry[] ENTRIES={
        tip(TOWN,"小镇的天色会慢慢变，晚上也想去散散步。"),
        tip(TOWN,"地图右上角的龙头一点，彩色属性都露脸啦。"),
        tip(TOWN,"逛到超市里，各个货架都藏着不同东西呢。"),
        tip(TOWN,"今天也想去寺庙抽根签，看看签诗是什么。"),
        tip(BAG,"刚买的小点心在背包里，拖给我就能吃啦。"),
        tip(BAG,"咦，背包里的小图标还能点开看详情呢。"),
        tip(BAG,"洗澡和吃饭一样，背包里的香皂也能拖给我。"),
        tip(BAG,"有些小礼物用起来会有不一样的动作呢。"),
        tip(BAG,"背包角角的小图标真方便，逛小镇也能打开。"),
        tip(DAILY,"小龙睡一会儿，精力就一点点回来啦。"),
        tip(DAILY,"读完一本书，我的知识也会悄悄涨一点。"),
        tip(DAILY,"我散步的时候，偶尔会想自己转一小圈。"),
        tip(DAILY,"练练小爪子也不错，体能是慢慢积攒的。"),
        tip(DAILY,"累了就歇口气，休息也是今天的一件小事。"),
        tip(DAILY,"小窝的每日签到，原来有一份小镇 Tokens 呢。"),
        tip(CRAFT,"工坊的大格子是给工具的，好像个小王座。"),
        tip(CRAFT,"少放一种材料，也许反而能做出点新东西。"),
        tip(CRAFT,"不是每个配方都非得带工具，嘿嘿。"),
        tip(CRAFT,"做砸的废料先别急着丢，也许还有小秘密。"),
        tip(CRAFT,"配方图鉴里那些空白，是还没做出来的惊喜。"),
        tip(CRAFT,"工坊一次做好几份时，我会在屏幕边边忙活。"),
        tip(CRAFT,"街边商店的买卖价，过一个小时就可能变啦。"),
        tip(CRAFT,"亲手做的东西，自己用或者卖掉都行呢。"),
        tip(TOUCH,"小龙的头、翅膀和尾巴，反应都不太一样哦。"),
        tip(TOUCH,"我怕痒的时候先摸摸头，别急着碰角角。"),
        tier(TOUCH,1,"熟悉以后轻轻碰碰角角，感觉就不一样啦。"),
        tier(TOUCH,2,"我现在可不那么怕轻轻摸龙角啦。"),
        tip(MOTION,"屏幕边边是我的小藏身处，探头也很舒服。"),
        tip(MOTION,"我探出脑袋时，戳戳我还能蹦回桌面。"),
        phone("手机轻轻倾斜时，小爪子会跟着挪动呢。"),
        phone("不想我跟着手机动，就让倾斜感应歇歇吧。"),
        game(0,"投篮时把小球托住，慢慢送到篮筐真有成就感。"),
        game(1,"跳绳连跳得越久，小翅膀都跟着开心起来啦。"),
        game(2,"桌面冰球的小圆饼撞到边墙还会弹回来呢。"),
        game(3,"飞翔时，轻轻扑一下翅膀比乱拍更容易过管子。"),
        game(4,"五子棋对面也会认真堵住我的四连呢。"),
        game(5,"滑雪路上的小道具，有时候能帮我躲过碰撞。"),
        game(8,"跳一跳长按久一点，真的会跳得更远哦。"),
        game(12,"拯救小龙画的墨线有限，我得省着用小笔尖。"),
        game(12,"拯救小龙开跑前画好挡板，才有时间喘口气。"),
        game(9,"合成大龙娘时，小小标志居然能慢慢长成龙。"),
        game(9,"合成时把相同的笑脸放近一点，嘿嘿。"),
        game(10,"消消龙里连起来三个一样的头像，就会闪亮亮。"),
        game(10,"消掉一串又掉下来新的，这种连锁最有趣啦。"),
        game(11,"龙了个龙只有五个格子，三个同款就能腾地方。"),
        game(11,"龙了个龙上层小块消开后，底下才露出来。"),
        game(6,"愤怒的小龙里，木头和石头砸起来感觉不一样。"),
        game(6,"弹弓里的小龙们各有本领，出手时要试试呢。"),
        game(7,"超级马里龙捡到升级道具，个子和本领都会变。"),
        game(7,"超级马里龙的魔法弹还能打中前面的怪物呢。")
    };
    private final Random random;
    private final boolean[] used=new boolean[ENTRIES.length];
    private int ordinary=0,lastTopic=-1,previousTopic=-1,recentAt=0;
    private final int[] recent=new int[12];
    IdleDragonTips(){this(System.nanoTime());}
    IdleDragonTips(long seed){random=new Random(seed);java.util.Arrays.fill(recent,-1);}
    /** Always returns exactly one line; an ineligible opportunity neither
     * consumes randomness nor advances the substitution counter. */
    String pick(String fallback,int tier,boolean android,boolean eligible){
        if(!eligible||fallback==null||fallback.isEmpty())return fallback;
        if(ordinary<MIN_ORDINARY){ordinary++;return fallback;}
        if(random.nextInt(100)>=CHANCE_PERCENT)return fallback;
        int[] candidates=new int[ENTRIES.length];int n=collect(candidates,tier,android);
        if(n==0){java.util.Arrays.fill(used,false);n=collect(candidates,tier,android);}
        if(n==0)return fallback;
        int index=candidates[random.nextInt(n)];used[index]=true;
        previousTopic=lastTopic;lastTopic=ENTRIES[index].topic;recent[recentAt]=index;recentAt=(recentAt+1)%recent.length;ordinary=0;
        return ENTRIES[index].text;
    }
    private int collect(int[] out,int tier,boolean android){
        int n=0;
        for(int i=0;i<ENTRIES.length;i++){Entry e=ENTRIES[i];
            if(!used[i]&&!recent(i)&&e.topic!=lastTopic&&e.topic!=previousTopic&&e.allowed(tier,android))out[n++]=i;
        }
        return n;
    }
    private boolean recent(int index){for(int i:recent)if(i==index)return true;return false;}
}
