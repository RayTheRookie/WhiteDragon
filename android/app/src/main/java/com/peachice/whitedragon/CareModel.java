package com.peachice.whitedragon;
/** Bounded local game economy; no illness from being offline, and no purchases. */
final class CareModel {
    static final int TOKEN_PER_MIN=1000,DAILY_TOKEN_CAP=60000,MAX_TOKEN=9999000,START_TOKEN=15000;
    static final int DAILY_GAME_CAP=15000,ROUND_GAME_CAP=2500;
    int gameTokensToday=0,gameTokenDay=0;
    int coins=START_TOKEN,affection=0,health=85,fullness=25,earnedToday=0,day=0;
    int knowledge=0,fitness=0,energy=90,mood=75;
    long lastEnergy=0,lastActivity=0,sleepMillis=0,sleepCredit=0,lastTouch=-1,lastSensitive=-1;
    int sensitiveCount=0;
    long lastTouchPenalty=-1,lastTrainingRefusal=-1,lastTrainingPenalty=-1;
    static final int LOW=0,WARM=1,TRUSTING=2,VERY_HIGH=3;
    static final long TOUCH_INTERVAL_MS=650L, TOUCH_REWARD_MS=15000L, TOUCH_PENALTY_MS=15000L, SENSITIVE_WINDOW_MS=3500L;
    long readMillis=0,walkMillis=0,trainMillis=0,gameMillis=0;
    static final int GAME_COUNT=13;
    static final int RESCUE_GAME=12;
    final int[] bestScores=new int[GAME_COUNT];
    int tier=0,cleanliness=100,affectionCredit=0,knowledgeCredit=0;
    long lastClean=0;
    static final String[] TIER_NAMES={"Free","Go","Plus","Pro"};
    static final int[] UPGRADE_COST={45000,120000,260000,0};
    static final int[] FOOD_TIER={0,0,0,1,1,2,2,3,3,0,0,1,1,2,3,0,0,1,1,2,2,3,3};
    static final String[] STORE_NAME={"香皂","小铃铛","牛奶浴","星星发夹","花瓣浴","紫水晶","泡泡温泉","月光王冠","清爽沐浴露","小龙香波","温柔洗面奶","樱花香波","晚安绘本","星光音乐盒","泡泡海绵","紫藤蝴蝶结","绿茶洁面泡沫","星星抱枕","薰衣草沐浴露","白龙玩偶","珍珠浴盐","月夜水晶球"};
    static final int[] STORE_PRICE={1800,2500,4000,6000,7000,12000,10000,24000,3200,4800,6500,9000,8000,18000,1600,3500,5200,9000,7600,15000,12500,28000};
    static final int[] STORE_TIER={0,0,1,1,2,2,3,3,1,1,2,3,1,2,0,0,1,1,2,2,3,3};
    static final int[] STORE_KIND={0,1,0,1,0,1,0,1,0,0,0,0,1,1,0,1,0,1,0,1,0,1};
    static final int[] STORE_GAIN={28,4,48,10,72,19,100,36,38,45,62,85,12,26,23,6,55,15,78,23,95,42};
    static final int[] STORE_ANIMATION={0,5,1,5,1,5,1,5,0,1,1,1,5,5,0,5,1,5,1,5,1,5};
    String tierName(){return TIER_NAMES[Math.max(0,Math.min(3,tier))];}
    int upgradeCost(){return UPGRADE_COST[Math.max(0,Math.min(3,tier))];}
    boolean canUpgrade(){return tier>=0&&tier<3&&affection==100&&knowledge==100&&coins>=upgradeCost();}
    boolean upgrade(){
        if(!canUpgrade())return false;
        coins-=upgradeCost();tier++;affection=knowledge=affectionCredit=knowledgeCredit=0;
        mood=100;return true;
    }
    int effectiveAffection(){return Math.max(0,Math.min(3,tier))*100+clamp(affection);}
    int gainDivisor(){return Math.max(1,Math.min(4,tier+1));}
    // Progress becomes gradually more valuable near mastery, while preserving fractional credits.
    int progressCost(int value){return gainDivisor()*(value>=80?2:1);}
    private long touchRewardInterval(){return affection>=80?60000L:affection>=30?30000L:TOUCH_REWARD_MS;}
    void gainAffection(int n){
        if(n<=0)return;
        if(affection>=100){affectionCredit=0;return;}
        affectionCredit+=Math.min(1000,n);while(affection<100&&affectionCredit>=progressCost(affection)){affectionCredit-=progressCost(affection);affection++;}
        if(affection==100)affectionCredit=0;
    }
    void gainKnowledge(int n){
        if(n<=0)return;
        if(knowledge>=100){knowledgeCredit=0;return;}
        knowledgeCredit+=Math.min(1000,n);while(knowledge<100&&knowledgeCredit>=progressCost(knowledge)){knowledgeCredit-=progressCost(knowledge);knowledge++;}
        if(knowledge==100)knowledgeCredit=0;
    }
    static int gameTier(int mode){
        if(mode>=0&&mode<6)return 0;
        if(mode==8||mode==RESCUE_GAME)return 1;
        if(mode==9||mode==10||mode==11)return 2;
        if(mode==6||mode==7)return 3;
        return 4;
    }
    boolean gameUnlocked(int mode){return mode>=0&&mode<GAME_COUNT&&gameTier(mode)<=tier;}
    boolean foodUnlocked(int food){return food>=0&&food<FOOD_TIER.length&&FOOD_TIER[food]<=tier;}
    boolean canBuy(int item){return item>=0&&item<STORE_TIER.length&&STORE_TIER[item]<=tier;}
    int buy(int item,long now){ // -1 unavailable, 0 insufficient Token, 1 purchased
        digest(now);
        if(!canBuy(item))return -1;
        if(coins<STORE_PRICE[item])return 0;
        coins-=STORE_PRICE[item];storeEffect(item);return 1;
    }
    private void storeEffect(int item){
        if(STORE_KIND[item]==0){cleanliness=clamp(cleanliness+STORE_GAIN[item]);health=clamp(health+1+tier);mood=clamp(mood+3+tier);}
        else{gainAffection(STORE_GAIN[item]);mood=clamp(mood+4+tier);}
    }
    int roundGameCap(){return ROUND_GAME_CAP*(tier+1);}
    int dailyGameCap(){return DAILY_GAME_CAP*(tier+1);}
    private int moodGain(int n){return n>0?Math.max(1,(n+1)/2):0;}
    private void cleanTick(long now){
        if(lastClean==0||now<lastClean){lastClean=now;return;}
        long n=(now-lastClean)/1800000L;
        if(n>0){cleanliness=clamp(cleanliness-(int)Math.min(12,n));lastClean+=n*1800000L;}
    }
    static final int READ=0,WALK=1,TRAIN=2,NAP=3;
    long useMillis=0,creditMillis=0,lastDigest=0,lastPat=-1,plumpUntil=0,moodUntil=0,overfeedSulkUntil=0,plumpTrainBase=0;
    private final java.util.Random careRandom=new java.util.Random();
    static final long PLUMP_EXERCISE_MS=12000;
    // Hunger uses elapsed foreground play time, not the wall clock. A locked or
    // stopped phone, hidden pet, sleep, game or open menu never accumulates it.
    static final int HUNGER_LOW=20,HUNGER_SEVERE=8;
    static final long HUNGER_GRACE=900000L,HUNGER_INTERVAL=300000L,
            HUNGER_FIRST_NOTICE=25000L,HUNGER_ANIM_DELAY=12000L,HUNGER_CLOCK_CAP=604800000L;
    static final int HUNGER_MAX_PENALTIES=6,HUNGER_NONE=0,HUNGER_TUMMY=1,HUNGER_POUT=2;
    long hungerMillis=0,hungerNextNotice=HUNGER_FIRST_NOTICE;
    int hungerPenaltySteps=0;
    void resetHunger(){hungerMillis=0;hungerNextNotice=HUNGER_FIRST_NOTICE;hungerPenaltySteps=0;}
    void restoreHunger(long elapsed,long next,int steps){
        hungerMillis=Math.max(0,Math.min(HUNGER_CLOCK_CAP,elapsed));
        hungerNextNotice=Math.max(HUNGER_FIRST_NOTICE,Math.min(HUNGER_CLOCK_CAP,Math.min(hungerMillis+120000L,next)));
        hungerPenaltySteps=Math.max(0,Math.min(HUNGER_MAX_PENALTIES,steps));
        if(fullness>=HUNGER_LOW)resetHunger();
    }
    int hungerVisual(){return fullness<HUNGER_LOW&&hungerMillis>=HUNGER_ANIM_DELAY?fullness<HUNGER_SEVERE?2:1:0;}
    /** A maximum of one mild penalty per interval, at most six per hunger bout.
     * Active fragments must be real frame deltas, so a scheduler stall cannot
     * replay minutes of missed simulation. Feeding clears the bout. */
    boolean hungerTick(long millis,boolean eligible){
        if(fullness>=HUNGER_LOW){resetHunger();return false;}
        if(!eligible||millis<=0||millis>1000)return false;
        hungerMillis=Math.min(HUNGER_CLOCK_CAP,hungerMillis+millis);
        if(hungerPenaltySteps>=HUNGER_MAX_PENALTIES||hungerMillis<HUNGER_GRACE+hungerPenaltySteps*HUNGER_INTERVAL)return false;
        hungerPenaltySteps++;affection=clamp(affection-1);mood=clamp(mood-2);fitness=clamp(fitness-1);health=clamp(health-1);
        return true;
    }
    /** Local authored hunger quips are spaced out by the active clock and
     * only presented when free to animate. Grump is a brief expression,
     * not a new physics state or refusal to eat. */
    int hungerNotice(boolean eligible,java.util.Random random){
        if(!eligible||fullness>=HUNGER_LOW||hungerMillis<hungerNextNotice)return HUNGER_NONE;
        long min=fullness<HUNGER_SEVERE?50000L:75000L,span=fullness<HUNGER_SEVERE?35000L:35000L;
        hungerNextNotice=hungerMillis+min+random.nextInt((int)span+1);
        return hungerMillis>=HUNGER_GRACE&&random.nextInt(4)==0?HUNGER_POUT:HUNGER_TUMMY;
    }
    static final int[] PRICE={3000,5000,6000,6000,9500,12000,15000,18000,24000,1800,3000,4500,5500,8500,12000,4200,2200,10500,6500,14800,9800,28000,14500},FOOD={16,27,38,25,42,32,45,38,50,4,10,12,15,20,25,24,7,44,17,46,22,52,18},HEAL={3,5,8,8,12,15,18,22,30,1,3,4,5,8,12,6,4,13,7,21,14,34,19};
    static final String[] NAME={"饼干","草莓","小蛋糕","布丁","芝士三明治","水果圣代","牛排套餐","星光马卡龙","龙族下午茶","温热红茶","牛奶","鲜榨果汁","香草拿铁","玫瑰奶茶","月光花茶","海苔饭团","蜂蜜柠檬水","蛋包饭","草莓奶昔","鲑鱼盖饭","蓝莓酸奶冰沙","黄油蒜香龙虾","星辰葡萄气泡汁"};
    static final int[] FOOD_KIND={2,2,2,2,3,2,3,2,3,4,4,4,4,4,4,2,4,3,4,3,4,3,4};
    // Catalog IDs are append-only: the first 15 foods and 14 supplies remain unchanged.
    // Persisted bag_food_N / bag_store_N entries retain their meanings; new entries default to zero.
    private static final String[] FOOD_DESCRIPTION={
        "金黄酥脆的巧克力曲奇，外脆内软，适合随手来一块。",
        "带着新鲜叶片的甜草莓，果香清新，酸甜刚刚好。",
        "一小块草莓奶油蛋糕，奶油像云朵一样轻盈。",
        "焦糖覆盖着滑嫩的布丁，小勺轻轻一挖就会晃动。",
        "外层烤得微焦，融化的芝士夹在两片吐司之间。",
        "水果、冰淇淋与奶油盛在玻璃杯里，缤纷的午后甜品。",
        "香煎牛排搭配新鲜绿叶菜，摆好餐具慢慢享用。",
        "紫色星星糖霜点缀的法式小圆饼，酥脆而甜蜜。",
        "龙族大小姐的三层甜点架，精致茶点搭配鲜花。",
        "琥珀色的热茶传来清香，适合休息的时候慢慢喝。",
        "一瓶香醇的温牛奶，没什么比朴素的温柔更可爱。",
        "现榨的橙汁带着饱满果香，清新爽口。",
        "温热牛奶与香草风味组合成绵密清甜的饮料。",
        "带有玫瑰香的粉色奶茶，花瓣点缀在奶泡上。",
        "月牙装饰的紫色茶杯盛着淡雅花茶，像喝下一小杯月光。",
        "裹了海苔的三角饭团，软糯米饭中藏着香香的馅料。",
        "蜂蜜的甘甜与柠檬的微酸相遇，少量饱腹但十分清爽。",
        "软嫩金黄色蛋皮包裹番茄炒饭，红色酱汁点成可爱的图案。",
        "新鲜草莓和牛奶打成浓稠粉红奶昔，杯口挂着一颗草莓。",
        "鲜香鲑鱼与时蔬铺满一碗温热米饭，兼顾丰盛与健康。",
        "酸甜蓝莓和绵密酸奶搅打成冰沙，运动后喝特别满足。",
        "黄油和蒜香轻轻包裹鲜甜龙虾肉，贵气又诱人的正式餐点。",
        "精致水晶杯中的无酒精紫葡萄气泡汁，轻盈气泡像闪烁星辰。"
    };
    private static final String[] STORE_DESCRIPTION={
        "清香温和的日常香皂，泡泡洗去一天的灰尘。",
        "叮铃一声就能听到的小铃铛，轻巧精致的日常小礼物。",
        "温暖柔滑的奶香浴，给龙鳞洗个舒服的澡。",
        "闪闪发光的小星星发夹，让银白头发多一点俏皮。",
        "温水中浮着花瓣，洗护时有淡淡的花香。",
        "剔透的紫水晶闪着梦幻光芒，可以放在小窝收藏。",
        "泡泡满满的温泉护理，给龙娘一次彻底放松。",
        "月牙和宝石点缀的王冠，是特别隆重的一份礼物。",
        "清爽温和的沐浴露，洗完留下淡淡香气。",
        "专为小龙的银白头发准备的柔滑香波。",
        "细腻泡沫温柔清洁脸蛋，洗后清清爽爽。",
        "樱花香波带来春日花香和柔顺银发。",
        "睡前轻轻翻读温暖的绘本，送给喜欢故事的小龙。",
        "旋动发条就响起悠扬旋律，星星随着音乐轻轻转动。",
        "柔软的小海绵沾水就能打出泡泡，简单又经济的日常清洁用品。",
        "紫藤色丝带扎成蝴蝶结，适合给小龙打扮得可可爱爱。",
        "绿茶清香的绵密洁面泡沫，舒舒服服洗去脸上浮灰。",
        "绒绒的黄色星形抱枕，看起来就像把星星抱进怀里。",
        "薰衣草香气的高级沐浴露，给疲惫的小龙带来清新的享受。",
        "银色小角、圆滚滚肚皮的小白龙玩偶，小窝里最好捏的一团。",
        "像珍珠般闪亮的浴盐，融入温水后泛起柔和珠光。",
        "月亮与星星藏在水晶球中，摇晃后有点点闪光，像自己的小夜空。"
    };
    static String productDescription(boolean food,int item){
        String[] descriptions=food?FOOD_DESCRIPTION:STORE_DESCRIPTION;
        return item>=0&&item<descriptions.length?descriptions[item]:"";
    }
    static final int MAX_STACK=99;
    final int[] foodBag=new int[NAME.length],storeBag=new int[STORE_NAME.length];
    static int stack(int n){return Math.max(0,Math.min(MAX_STACK,n));}
    int purchaseFood(int i){return purchase(i,foodUnlocked(i),PRICE,foodBag);}
    int purchaseStore(int i){return purchase(i,canBuy(i),STORE_PRICE,storeBag);}
    private int purchase(int i,boolean unlocked,int[] price,int[] bag){
        if(!unlocked||i<0||i>=bag.length)return -1;
        if(bag[i]>=MAX_STACK)return -2;
        if(coins<price[i])return 0;
        coins-=price[i];bag[i]=stack(bag[i])+1;return 1;
    }
    int useFood(int i,boolean force,long now){
        digest(now);
        if(i<0||i>=foodBag.length)return 0;
        if(!foodUnlocked(i))return 5;
        if(foodBag[i]<=0)return 0;
        int result=foodEffect(i,force,now);
        if(result==1||result==3)foodBag[i]--;
        return result;
    }
    int useStore(int i,long now){
        digest(now);if(!canBuy(i))return -1;
        if(storeBag[i]<=0)return 0;
        storeBag[i]--;storeEffect(i);return 1;
    }
    static int scaleLegacyToken(int old,int cap){return (int)Math.max(0,Math.min(cap,(long)old*TOKEN_PER_MIN));}
    static String tokenLabel(int n){return String.format(java.util.Locale.US,"%,d",n);}
    static int rewardPercent(int earned){return Math.max(0,Math.min(100,(int)((long)earned*100/DAILY_TOKEN_CAP)));}
    static int clamp(int v){return Math.max(0,Math.min(100,v));}
    boolean isPlump(long now){return plumpUntil>now;}
    boolean isOverfeedSulking(long now){return overfeedSulkUntil>now;}
    void clearExpiredOverfeed(long now){
        if(overfeedSulkUntil>0&&now>=overfeedSulkUntil){overfeedSulkUntil=0;moodUntil=Math.min(moodUntil,now);}
        if(plumpUntil>0&&now>=plumpUntil)plumpUntil=0;
    }
    void digest(long now){
        clearExpiredOverfeed(now);cleanTick(now);
        if(lastEnergy==0||now<lastEnergy)lastEnergy=now;
        long recover=(now-lastEnergy)/60000L;if(recover>0){energy=clamp(energy+(int)Math.min(100,recover*2));lastEnergy+=recover*60000L;}
        if(lastDigest==0||now<lastDigest){lastDigest=now;return;}long n=(now-lastDigest)/900000L;if(n>0){
            // Limit a long offline catch-up; an active idle pet loses four points per hour.
            int steps=(int)Math.min(12,n);fullness=clamp(fullness-steps);
            if(mood<75)mood=Math.min(75,mood+steps);else if(mood>75)mood=Math.max(75,mood-steps);
            lastDigest+=n*900000L;}}
    void award(long ms,int today){if(day<today){day=today;earnedToday=0;creditMillis=0;}if(ms<=0||ms>60000)return;
        useMillis+=ms;if(earnedToday>=DAILY_TOKEN_CAP)return;creditMillis+=ms;
        int n=(int)Math.min((DAILY_TOKEN_CAP-earnedToday)/TOKEN_PER_MIN,creditMillis/60000);
        int before=earnedToday/TOKEN_PER_MIN;
        coins=Math.min(MAX_TOKEN,coins+n*TOKEN_PER_MIN);
        earnedToday+=n*TOKEN_PER_MIN;creditMillis-=n*60000L;
        gainAffection((earnedToday/TOKEN_PER_MIN)/10-before/10);}
    static int trustTier(int affection){return affection>=85?VERY_HIGH:affection>=65?TRUSTING:affection>=30?WARM:LOW;}
    int affectionTier(){return trustTier(effectiveAffection());}
    private static boolean recent(long now,long previous,long interval){return previous>=0&&now>=previous&&now-previous<interval;}
    /** All positive touch rewards share a single cooldown, even across body parts. */
    private boolean touchReward(long now,int affectionGain,int moodGain){
        if(recent(now,lastPat,touchRewardInterval()))return false;
        lastPat=now;gainAffection(Math.min(2,affectionGain));mood=clamp(mood+moodGain(moodGain));return true;
    }
    private void touchPenalty(long now,int moodLoss){
        if(recent(now,lastTouchPenalty,TOUCH_PENALTY_MS))return;
        lastTouchPenalty=now;mood=clamp(mood-moodLoss);if(moodLoss>=3)affection=clamp(affection-1);
    }
    boolean interact(long now){return touchReward(now,1,2);}
    // 0 ready, 1 tired, 2 hungry, 3 cooldown, 4 resting
    int activityCheck(int kind,long now){
        digest(now);if(kind<READ||kind>NAP)return 4;if(now<moodUntil)return 4;
        
        if(kind==NAP)return 0;
        int required=kind==READ?3:kind==WALK?3:5;
        if(energy<required+5)return 1;
        if(fullness<8+(kind==TRAIN?10:0))return 2;
        return 0;
    }
    /** Add time in a selected activity. Sub-interval progress persists between sessions. */
    boolean activityTick(int kind,long millis,long now){
        if(kind==NAP||millis<=0||millis>2000||activityCheck(kind,now)!=0)return false;
        long oldAll=readMillis+walkMillis+trainMillis;
        if(kind==READ){
            long old=readMillis;readMillis+=millis;int n=(int)(readMillis/30000-old/30000);
            gainKnowledge(n);energy=clamp(energy-n);fullness=clamp(fullness-(int)(readMillis/90000-old/90000));
            mood=clamp(mood+(int)(readMillis/90000-old/90000));
        }else if(kind==WALK){
            long old=walkMillis;walkMillis+=millis;int n=(int)(walkMillis/30000-old/30000);
            fitness=clamp(fitness+n);energy=clamp(energy-n);fullness=clamp(fullness-n);mood=clamp(mood+(int)(walkMillis/90000-old/90000));
            health=clamp(health+(int)(walkMillis/90000-old/90000));
        }else if(kind==TRAIN){
            long old=trainMillis;trainMillis+=millis;int n=(int)(trainMillis/24000-old/24000);
            fitness=clamp(fitness+n);energy=clamp(energy-2*n);fullness=clamp(fullness-n);
            health=clamp(health+(int)(trainMillis/72000-old/72000));mood=clamp(mood+(int)(trainMillis/72000-old/72000));
            if(isPlump(now)&&trainMillis-plumpTrainBase>=PLUMP_EXERCISE_MS)plumpUntil=0;
        }
        long all=readMillis+walkMillis+trainMillis;
        gainAffection((int)(all/90000-oldAll/90000));lastActivity=now;return true;
    }
    /** Explicitly insisting on training after a refusal is a separate local game choice. */
    boolean repeatedTrainingRequest(long now){
        boolean repeat=recent(now,lastTrainingRefusal,15000L);
        lastTrainingRefusal=now;
        if(!repeat||recent(now,lastTrainingPenalty,15000L))return false;
        lastTrainingPenalty=now;affection=clamp(affection-1);mood=clamp(mood-3);return true;
    }
    void gameDay(int today){if(gameTokenDay<today){gameTokenDay=today;gameTokensToday=0;}}
    static final class GameResult {
        int token,health,affection,knowledge,fitness,energy,fullness,mood,primary;
        boolean any(){return token!=0||health!=0||affection!=0||knowledge!=0||fitness!=0||energy!=0||fullness!=0||mood!=0;}
        private static void add(StringBuilder s,String name,int n){
            if(n==0)return;if(s.length()>0)s.append(" · ");s.append(name).append(n>0?" +":" ").append(n);
        }
        String summary(){
            StringBuilder s=new StringBuilder();
            if(token>0)s.append("+").append(tokenLabel(token)).append(" Tokens");
            add(s,"知识",knowledge);add(s,"体能",fitness);add(s,"健康",health);add(s,"好感",affection);
            if(!any())return "未获得成绩奖励";
            if(s.length()==0)add(s,"心情",mood);
            if(s.length()==0)add(s,"精力",energy);
            return s.toString();
        }
        String details(){StringBuilder s=new StringBuilder(summary());add(s,"精力",energy);add(s,"饱腹",fullness);add(s,"心情",mood);return s.toString();}
    }
    /** All currency is awarded for score, not merely opening the game. The physics
     * engine reports actual unshielded collisions; no affection penalty for losing. */
    GameResult settleGame(int mode,int score,int actions,long activeMs,boolean finished,int collisions,int today){
        GameResult r=new GameResult();gameDay(today);
        if(mode<0||mode>=bestScores.length||!gameUnlocked(mode)||activeMs<1500)return r;
        int crash=mode==RESCUE_GAME?Math.max(0,Math.min(1,collisions)):(mode==3||mode==5||mode==0)?Math.max(0,Math.min(3,collisions)):0;
        if(actions<=0&&crash==0)return r;
        int hp=health,af=affection,kn=knowledge,ft=fitness,en=energy,food=fullness,md=mood,balance=coins;
        score=Math.max(0,score);actions=Math.max(0,actions);
        if(actions>0){
            if(mode==4)bestScores[mode]=Math.min(99999,bestScores[mode]+(finished&&score>0?1:0));
            else bestScores[mode]=Math.max(bestScores[mode],score);
            int gain=Math.min(6,Math.max(1,Math.min(1000,actions)/8+(int)(Math.min(300000,activeMs)/45000)));
            if(mode==4||mode==9||mode==10||mode==11){
                int mental=Math.min(6,gain);gainKnowledge(mental);
                gainAffection(Math.max(1,mental/3));mood=clamp(mood+moodGain(mental));
                fullness=clamp(fullness-Math.max(1,mental/2));energy=clamp(energy-Math.max(1,mental));r.primary=mental;
            }else{
                int physical=mode==1||mode==5?Math.max(1,gain):Math.max(1,gain/2);
                int heart=mode==0||mode==1||mode==5?gain:Math.max(1,gain/2);
                fitness=clamp(fitness+Math.min(3,physical));health=clamp(health+Math.min(3,heart));
                if(mode==2||mode==3||mode==6||mode==7||mode==8||mode==RESCUE_GAME)gainKnowledge(Math.max(1,gain/4));
                gainAffection(Math.max(1,gain/3));mood=clamp(mood+moodGain(gain));
                fullness=clamp(fullness-Math.max(1,gain));energy=clamp(energy-Math.max(1,gain));r.primary=gain;
            }
            int[] rates={120,75,250,100,1000,60,100,80,100,35,30,25,60};
            long payout=(long)score*rates[mode];
            if(mode==4)payout=finished&&score>0?1000:0;
            int award=(int)Math.max(0,Math.min(Math.min(roundGameCap(),payout*(tier+1)),dailyGameCap()-gameTokensToday));
            coins=Math.min(MAX_TOKEN,coins+award);gameTokensToday+=coins-balance;
        }
        if(crash>0){
            if(mode==3||mode==5){
                health=clamp(health-crash*3);energy=clamp(energy-crash);mood=clamp(mood-crash*2);
            }else if(mode==RESCUE_GAME){health=clamp(health-2*crash);energy=clamp(energy-crash);mood=clamp(mood-crash);}else mood=clamp(mood-crash);
        }
        gameMillis+=Math.min(300000,activeMs);
        r.token=coins-balance;r.health=health-hp;r.affection=affection-af;r.knowledge=knowledge-kn;
        r.fitness=fitness-ft;r.energy=energy-en;r.fullness=fullness-food;r.mood=mood-md;
        return r;
    }
    /** Compatibility wrapper for deterministic existing tests. */
    int gameReward(int mode,int score,int actions,long activeMs){return settleGame(mode,score,actions,activeMs,true,0,gameTokenDay).primary;}
    // Real elapsed visible sleep: +1 energy each five seconds; no score on start/wake.
    int sleepTick(long millis){
        if(millis<=0||millis>10000)return 0;
        sleepMillis+=millis;sleepCredit+=millis;int gain=(int)(sleepCredit/5000L);sleepCredit%=5000L;
        int before=energy;energy=clamp(energy+gain);return energy-before;
    }
    /**
     * Reaction and stat reward are separate: each accepted gentle tap can animate, but only
     * positive stat awards are paced by one shared 15–60 second cooldown.
     * The trust tiers simply select fictional pet comfort/reaction states.
     */
    int touch(int zone,long now){
        if(!TouchZones.isInput(zone)||recent(now,lastTouch,TOUCH_INTERVAL_MS))return TouchZones.NONE;
        lastTouch=now;
        int tier=affectionTier();
        if(zone==TouchZones.HEAD){sensitiveCount=0;interact(now);return zone;}
        if(zone==TouchZones.BELLY){
            sensitiveCount=0;
            if(tier<TRUSTING)return TouchZones.BELLY_SHY;
            touchReward(now,tier==VERY_HIGH?2:1,tier==VERY_HIGH?4:3);
            return TouchZones.BELLY_HAPPY;
        }
        if(zone==TouchZones.WING){
            sensitiveCount=0;
            touchReward(now,tier>=TRUSTING?1:0,tier==VERY_HIGH?3:tier==TRUSTING?2:1);
            return tier>=TRUSTING?TouchZones.WING_HAPPY:zone;
        }
        if(zone==TouchZones.HORN||zone==TouchZones.TAIL){
            if(tier>=TRUSTING){
                sensitiveCount=0;
                if(zone==TouchZones.HORN){
                    // Horn taps are its favorite comfortable touch at high trust.
                    touchReward(now,tier==VERY_HIGH?3:2,tier==VERY_HIGH?6:5);
                    return TouchZones.HORN_HAPPY;
                }
                touchReward(now,tier==VERY_HIGH?1:0,tier==VERY_HIGH?3:2);
                return TouchZones.TAIL_HAPPY;
            }
            sensitiveCount=recent(now,lastSensitive,SENSITIVE_WINDOW_MS)?sensitiveCount+1:1;
            lastSensitive=now;
            if(sensitiveCount>=2){touchPenalty(now,3);return TouchZones.ANNOYED;}
            if(zone==TouchZones.TAIL&&tier==LOW)touchPenalty(now,1);
            else if(zone==TouchZones.HORN&&tier==WARM)touchReward(now,0,1);
            return zone;
        }
        sensitiveCount=0;
        if(zone==TouchZones.FEET){
            if(energy<20)touchPenalty(now,1);
            else if(tier>=TRUSTING){touchReward(now,0,1);return TouchZones.FEET_HAPPY;}
            return zone;
        }
        return zone;
    }
    /** One penalty per failed escape episode; no per-frame decay or real-world consequence. */
    void failedEscape(){affection=clamp(affection-3);health=clamp(health-4);fullness=clamp(fullness-5);mood=clamp(mood-12);}
    int expression(){return energy<20?1:fullness<12?2:mood<35?3:mood>=85?4:0;}
    // 0 insufficient funds, 1 eaten, 2 too full, 3 forced overfeed, 4 resting.
    int feed(int food,boolean force,long now){digest(now);if(food<0||food>=PRICE.length)return 0;if(!foodUnlocked(food))return 5;if(now<moodUntil)return 4;
        if(fullness+FOOD[food]>100&&!force)return 2;if(coins<PRICE[food])return 0;
        coins-=PRICE[food];return foodEffect(food,force,now);
    }
    private int foodEffect(int food,boolean force,long now){
        if(now<moodUntil)return 4;
        if(fullness+FOOD[food]>100&&!force)return 2;
        if(fullness+FOOD[food]>100){fullness=100;resetHunger();health=clamp(health-12);affection=clamp(affection-3);mood=clamp(mood-15);plumpUntil=now+(60+careRandom.nextInt(241))*1000L;plumpTrainBase=trainMillis;overfeedSulkUntil=now+(6+careRandom.nextInt(15))*1000L;moodUntil=overfeedSulkUntil;return 3;}
        fullness=clamp(fullness+FOOD[food]);resetHunger();health=clamp(health+HEAL[food]);gainAffection(1+tier);mood=clamp(mood+moodGain(4));return 1;
    }
}
