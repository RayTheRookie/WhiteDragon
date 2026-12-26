package com.peachice.whitedragon;

/**
 * Deterministic local market and single-job workshop. Inventory is identical to CareModel
 * for crafted food and supplies; raw materials, reusable tools and offcuts are append-only.
 * All balances are fictional tokens. No wall-time crafting or automatic external activity.
 */
final class WorkshopEconomy {
    static final int FOOD=0, GOODS=1, RAW=2, TOOL=3, TRASH=4;
    static final int MAX_BATCH=10, TOOL_CAP=1,DAILY_RATIONS=2,SIGN_IN_REWARD=3000;
    static final long HOUR_MS=3600000L;
    static final String[] RAW_NAME={"面粉","鸡蛋","牛奶","草莓","奶酪","茶叶","蜂蜜","花瓣","棉布","丝带","水晶碎片","薰衣草"};
    static final int[] RAW_PRICE={450,300,1000,1900,1800,160,120,900,800,700,2400,1100};
    static final int[] RAW_TIER={0,0,0,0,1,0,0,1,0,0,2,1};
    static final String[] TOOL_NAME={"搅拌碗","小平底锅","针线盒","宝石刻刀"};
    static final int[] TOOL_PRICE={1800,3200,2200,5200};
    static final int[] TOOL_TIER={0,1,0,2};
    static final String TRASH_NAME="加工废料";
    // Material id 0..11 maps to raw inventory; 12 maps to ordinary waste.
    static final int WASTE=RAW_NAME.length,MATERIAL_COUNT=WASTE+1,TRASH_COUNT=7;
    static final String[] TRASH_NAMES={TRASH_NAME,"奇味泡泡饮","黑暗烤饼","会响的小布团","歪歪幸运符","闪闪边角挂件","怪异结晶"};
    static final String[] TRASH_DETAILS={
        "加工失败留下的废料。回收只值一点点，也能在工作台继续进行奇怪实验。",
        "闻起来像蜂蜜和旧茶叶。喝一次：饱腹 +8，心情 −3。",
        "不小心烤糊了也没完全坏掉。吃一次：饱腹 +12，健康 −4，心情 −5。",
        "捏一下就发出超奇怪的声音。使用一次：心情 +5，精力 +3。",
        "很歪，却莫名其妙地让人开心。使用一次：心情 +9，好感 +1。",
        "回收员偶尔会欣赏的小挂件，只可收藏或回收。",
        "少见的边角晶体，卖价比普通废料高一些，只可收藏或回收。"
    };
    private static final int[] TRASH_VALUE={80,50,45,60,65,850,1800};
    final int[] oddBag=new int[TRASH_COUNT-1];
    static int materialKind(int m){return m==WASTE?TRASH:RAW;}
    static int materialItem(int m){return m==WASTE?0:m;}
    static String materialName(int m){return m>=0&&m<MATERIAL_COUNT?name(materialKind(m),materialItem(m)):"";}
    static final class Recipe {
        final int a,b,c,tool,tier,kind,id,seconds,fullness,fitness;
        Recipe(int a,int b,int tool,int tier,int kind,int id,int seconds,int fullness,int fitness) {
            this(a,b,-1,tool,tier,kind,id,seconds,fullness,fitness);
        }
        Recipe(int a,int b,int c,int tool,int tier,int kind,int id,int seconds,int fullness,int fitness) {
            this.a=a;this.b=b;this.c=c;this.tool=tool;this.tier=tier;this.kind=kind;this.id=id;
            this.seconds=seconds;this.fullness=fullness;this.fitness=fitness;
        }
    }
    // IDs and positions are permanent: discovery state is a bit mask.
    static final Recipe[] RECIPES={
        new Recipe(0,1,-1,0,FOOD,0,12,2,1),     // 面粉+鸡蛋：曲奇
        new Recipe(0,2,0,0,FOOD,2,22,4,2),      // 面粉+奶：小蛋糕
        new Recipe(5,6,-1,0,FOOD,9,9,1,1),      // 茶叶+蜂蜜：热茶
        new Recipe(8,9,2,0,GOODS,15,16,3,1),    // 棉布+丝带：蝴蝶结
        new Recipe(1,2,0,1,FOOD,3,20,3,2),      // 鸡蛋+奶：布丁
        new Recipe(2,3,0,1,FOOD,18,20,3,2),     // 奶+草莓：奶昔
        new Recipe(0,4,1,1,FOOD,4,30,4,2),      // 面粉+奶酪：三明治
        new Recipe(2,7,0,1,GOODS,2,20,3,2),     // 奶+花瓣：牛奶浴
        new Recipe(7,8,2,1,GOODS,17,28,4,2),    // 花瓣印花布：抱枕
        new Recipe(5,11,0,1,GOODS,16,19,3,2),   // 茶叶+薰衣草：洁面泡沫
        new Recipe(2,5,0,2,FOOD,13,28,4,3),     // 奶+茶叶：奶茶
        new Recipe(7,11,0,2,GOODS,4,32,4,3),    // 花瓣+薰衣草：花瓣浴
        new Recipe(2,11,0,2,GOODS,18,29,4,3),   // 奶+薰衣草：沐浴露
        new Recipe(10,10,3,2,GOODS,5,30,4,3), // 双碎片镶接：紫水晶
        new Recipe(0,3,1,3,FOOD,7,38,5,4),      // 面粉+草莓：马卡龙
        new Recipe(5,7,0,3,FOOD,14,30,4,3),     // 茶叶+花瓣：月光花茶
        new Recipe(9,10,3,3,GOODS,7,45,6,4)     // 丝带+水晶：王冠
    };
    // Additional experiments are append-only, so old discovery indices remain unchanged.
    static final Recipe[] EXPERIMENTS={
        new Recipe(3,-1,-1,-1,0,FOOD,1,11,2,1),
        new Recipe(5,-1,-1,0,0,FOOD,9,13,2,1),
        new Recipe(0,1,4,1,1,FOOD,4,32,5,2),
        new Recipe(2,3,6,0,1,FOOD,18,25,4,2),
        new Recipe(WASTE,WASTE,-1,0,0,TRASH,1,16,3,1),
        new Recipe(0,WASTE,WASTE,1,1,TRASH,2,20,3,2),
        new Recipe(8,WASTE,WASTE,2,0,TRASH,3,19,3,1),
        new Recipe(7,WASTE,-1,-1,1,TRASH,4,18,3,2),
        new Recipe(9,WASTE,WASTE,2,0,TRASH,5,30,4,2),
        new Recipe(WASTE,10,WASTE,3,2,TRASH,6,38,5,3)
    };
    // One filled material slot always represents one actual inventory unit.
    // Two equal slots consume two units; batch quantity multiplies the slot count.
    // Historical prepaid jobs retain the already-consumed quantities, not current prices.
    private static final int[] LEGACY_INPUT_UNITS={4,5,1,1,2,1,2,1,2,1,3,1,1,1,7,4,3,2,3,2,1};
    // 4.14.4 prepaid jobs use their saved total to identify the exact old recipe quantities.
    private static final int[] PRIOR_INPUT_UNITS={7,3,3,1,2,1,2,1,2,1,4,1,1,1,7,5,3,2,7,2,1};
    private static final int[] LEGACY_PROCESS_SECONDS={50,100,35,50,90,95,100,60,100,85,105,110,120,130,180,150,240,75,40,100,95};
    private static final int[] PROCESS_SECONDS={50,120,35,50,90,95,145,60,150,85,145,110,120,130,310,220,400,75,40,145,95};
    private static final int[] PRIOR_PROCESS_SECONDS={45,130,30,50,110,120,120,55,115,105,115,130,150,155,240,160,310,75,30,120,115};
    private static final int MAX_JOB_SECONDS=400*MAX_BATCH;
    static int unitsForRecipe(int ri){return 1;}
    static int secondsForRecipe(int ri){return ri>=0&&ri<PROCESS_SECONDS.length?PROCESS_SECONDS[ri]:recipeAt(ri).seconds;}
    private static boolean validJobTime(int ri,int quantity,long total){
        Recipe r=recipeAt(ri);
        return total==r.seconds*1000L*quantity||total==secondsForRecipe(ri)*1000L*quantity||
                (ri<LEGACY_PROCESS_SECONDS.length&&total==LEGACY_PROCESS_SECONDS[ri]*1000L*quantity)||
                (ri<PRIOR_PROCESS_SECONDS.length&&total==PRIOR_PROCESS_SECONDS[ri]*1000L*quantity);
    }
    static int feeForRecipe(int ri){return 0;}
    static int recipeCount(){return RECIPES.length+EXPERIMENTS.length;}
    static Recipe recipeAt(int i){return i<RECIPES.length?RECIPES[i]:EXPERIMENTS[i-RECIPES.length];}
    static String ingredientsText(int... m){
        StringBuilder out=new StringBuilder();
        for(int x:m)if(x>=0){if(out.length()>0)out.append("＋");out.append(materialName(x));}
        return out.toString();
    }
    final int[] rawBag=new int[RAW_NAME.length], toolBag=new int[TOOL_NAME.length];
    int trashBag=0;
    private int rationDay=0,rationCount=0,lastSignDay=0;
    private long seed=new java.util.Random().nextLong(), discovery=0;
    // job type: 0 idle, 1 crafting. Legacy type 2 is discarded on restore.
    private int jobType=0, a=-1,b=-1,cMat=-1,jobTool=-1,qty=0,recipe=-1,outKind=TRASH,outId=0;
    private long remaining=0,total=0;
    private int paidUnitsPerSlot=1;
    private static long mix(long x){x=(x^(x>>>30))*0xbf58476d1ce4e5b9L;x=(x^(x>>>27))*0x94d049bb133111ebL;return x^(x>>>31);}
    static long hour(long wall){return Math.max(0L,wall)/HOUR_MS;}
    static int tier(int kind,int id){
        if(id<0)return 4;
        switch(kind){
            case FOOD:return id<CareModel.FOOD_TIER.length?CareModel.FOOD_TIER[id]:4;
            case GOODS:return id<CareModel.STORE_TIER.length?CareModel.STORE_TIER[id]:4;
            case RAW:return id<RAW_TIER.length?RAW_TIER[id]:4;
            case TOOL:return id<TOOL_TIER.length?TOOL_TIER[id]:4;
            case TRASH:return id<TRASH_COUNT?0:4;
            default:return 4;
        }
    }
    static String name(int kind,int id){
        if(id<0)return "未知物品";
        switch(kind){
            case FOOD:return id<CareModel.NAME.length?CareModel.NAME[id]:"未知物品";
            case GOODS:return id<CareModel.STORE_NAME.length?CareModel.STORE_NAME[id]:"未知物品";
            case RAW:return id<RAW_NAME.length?RAW_NAME[id]:"未知物品";
            case TOOL:return id<TOOL_NAME.length?TOOL_NAME[id]:"未知物品";
            case TRASH:return id<TRASH_COUNT?TRASH_NAMES[id]:"未知物品";
            default:return "未知物品";
        }
    }
    static int basePrice(int kind,int id){
        if(id<0)return 0;
        switch(kind){
            case FOOD:return id<CareModel.PRICE.length?CareModel.PRICE[id]:0;
            case GOODS:return id<CareModel.STORE_PRICE.length?CareModel.STORE_PRICE[id]:0;
            case RAW:return id<RAW_PRICE.length?RAW_PRICE[id]:0;
            case TOOL:return id<TOOL_PRICE.length?TOOL_PRICE[id]:0;
            case TRASH:return id<TRASH_COUNT?TRASH_VALUE[id]:0;
            default:return 0;
        }
    }
    /** Quote is stable on reload and varies independently by item, hour and installation. */
    int buyPrice(int kind,int id,long wall){
        int base=basePrice(kind,id);
        if(base<=0||kind==TRASH)return 0;
        long bits=mix(seed+hour(wall)*0x9e3779b97f4a7c15L+(kind*1000L+id)*0xd1b54a32d192ed03L);
        int factor=76+(int)((bits>>>1)%50); // 76..125% of baseline
        return Math.max(10,(base*factor+500)/1000*10);
    }
    int sellPrice(int kind,int id,long wall){
        if(kind==TRASH&&id==0){long bits=mix(seed^hour(wall)^0x55a3cc4b71L);return 50+(int)((bits>>>1)%4)*10;}
        if(kind==TRASH&&id>0&&id<TRASH_COUNT){
            long bits=mix(seed^hour(wall)^((id+1L)*0x55a3cc4b71L));
            return Math.max(10,TRASH_VALUE[id]*(85+(int)((bits>>>1)%31))/100);
        }
        int ask=buyPrice(kind,id,wall);if(ask<=0)return 0;
        long bits=mix(seed+hour(wall)*0xc2b2ae3d27d4eb4fL+(kind*1000L+id)*0x165667b19e3779f9L);
        int factor=78+(int)((bits>>>1)%10); // bid below ask within the same hour
        return Math.max(1,Math.min(ask-1,(ask*factor/1000)*10));
    }
    boolean unlocked(CareModel c,int kind,int id){return c!=null&&tier(kind,id)<=c.tier&&tier(kind,id)<4;}
    int count(CareModel c,int kind,int id){
        if(c==null||id<0)return 0;
        switch(kind){
            case FOOD:return id<c.foodBag.length?c.foodBag[id]:0;
            case GOODS:return id<c.storeBag.length?c.storeBag[id]:0;
            case RAW:return id<rawBag.length?rawBag[id]:0;
            case TOOL:return id<toolBag.length?toolBag[id]:0;
            case TRASH:return id==0?trashBag:id<TRASH_COUNT?oddBag[id-1]:0;
            default:return 0;
        }
    }
    private void set(CareModel c,int kind,int id,int count){
        switch(kind){
            case FOOD:c.foodBag[id]=count;break;
            case GOODS:c.storeBag[id]=count;break;
            case RAW:rawBag[id]=count;break;
            case TOOL:toolBag[id]=count;break;
            case TRASH:if(id==0)trashBag=count;else oddBag[id-1]=count;break;
            default:throw new IllegalArgumentException("kind");
        }
    }
    int reserved(int kind,int id){return jobType==1&&outKind==kind&&outId==id?qty:0;}
    private static int cap(int kind){return kind==TOOL?TOOL_CAP:CareModel.MAX_STACK;}
    int buy(CareModel c,int kind,int id,int quantity,long wall){
        int quote=buyPrice(kind,id,wall);
        if(!unlocked(c,kind,id)||quantity<1||quantity>CareModel.MAX_STACK||quote<=0)return -1;
        int now=count(c,kind,id);if(now+quantity+reserved(kind,id)>cap(kind))return -2;
        long cost=(long)quote*quantity;if(c.coins<cost)return 0;
        c.coins-=(int)cost;set(c,kind,id,now+quantity);return 1;
    }
    int sell(CareModel c,int kind,int id,int quantity,long wall){
        int quote=sellPrice(kind,id,wall);
        if(!unlocked(c,kind,id)||quantity<1||quantity>CareModel.MAX_STACK||quote<=0)return -1;
        int now=count(c,kind,id);if(now<quantity)return 0;
        if(kind==TOOL&&jobType==1&&jobTool==id&&now-quantity<1)return -3;
        long value=(long)quote*quantity;if(value+c.coins>CareModel.MAX_TOKEN)return -2;
        set(c,kind,id,now-quantity);c.coins+=(int)value;return 1;
    }
    static int recipeIndex(int a,int b){
        for(int i=0;i<RECIPES.length;i++){Recipe r=RECIPES[i];if(r.a==a&&r.b==b||r.a==b&&r.b==a)return i;}
        return -1;
    }
    // Collateral held by a bank is removed from inventory, never available to craft or sell twice.
    boolean canPledge(CareModel c,int kind,int id,int quantity){
        return quantity>0&&unlocked(c,kind,id)&&count(c,kind,id)>=quantity&&
            !(kind==TOOL&&busy()&&jobTool==id&&count(c,kind,id)-quantity<1);
    }
    int maxCount(int kind){return cap(kind);}
    void changePledge(CareModel c,int kind,int id,int delta){
        long after=(long)count(c,kind,id)+delta;
        if(!unlocked(c,kind,id)||after<0||after+reserved(kind,id)>cap(kind)||
           delta<0&&!canPledge(c,kind,id,-delta))throw new IllegalArgumentException("pledge inventory");
        set(c,kind,id,(int)after);
    }
    boolean discovered(int i){return i>=0&&i<recipeCount()&&(discovery&(1L<<i))!=0;}
    int discoveredCount(){return Long.bitCount(discovery);}
    static int previewSeconds(int a,int b,int quantity){int ri=recipeIndex(a,b);return (ri<0?10:secondsForRecipe(ri))*Math.max(1,Math.min(MAX_BATCH,quantity));}
    static int previewFullness(int a,int b,int quantity){int ri=recipeIndex(a,b);return (ri<0?2:RECIPES[ri].fullness)*Math.max(1,Math.min(MAX_BATCH,quantity));}
    static int previewFitness(int a,int b,int quantity){int ri=recipeIndex(a,b);return (ri<0?1:RECIPES[ri].fitness)*Math.max(1,Math.min(MAX_BATCH,quantity));}
    private static int[] normalized(int... materials){
        if(materials==null||materials.length>3)return null;
        int[] a={-1,-1,-1};
        for(int i=0;i<materials.length;i++){if(materials[i]<-1||materials[i]>=MATERIAL_COUNT)return null;a[i]=materials[i];}
        java.util.Arrays.sort(a);
        return a;
    }
    private static int findRecipe(int[] materials,int tool){
        if(materials==null)return -1;
        for(int i=0;i<recipeCount();i++){Recipe r=recipeAt(i);
            if(r.tool==tool&&java.util.Arrays.equals(materials,normalized(r.a,r.b,r.c)))return i;
        }
        return -1;
    }
    private int effectiveRecipe(CareModel care,int[] materials,int tool){
        int ri=findRecipe(materials,tool);if(ri<0||care==null)return -1;
        Recipe r=recipeAt(ri);return care.tier>=r.tier&&unlocked(care,r.kind,r.id)?ri:-1;
    }
    private static int materialQty(int[] materials){int n=0;if(materials!=null)for(int x:materials)if(x>=0)n++;return n;}
    private static int wasteSeconds(int n){return 10+Math.max(0,n-2)*4;}
    private static int wasteFullness(int n){return n>=3?3:2;}
    private static int wasteFitness(int n){return n>=3?2:1;}
    int[] forecast(CareModel care,int[] materials,int tool,int quantity){
        int[] norm=normalized(materials);int n=materialQty(norm);if(n==0)return new int[]{0,0,0};
        int ri=effectiveRecipe(care,norm,tool);Recipe r=ri<0?null:recipeAt(ri);
        int q=Math.max(1,Math.min(MAX_BATCH,quantity));
        return new int[]{q*(r==null?wasteSeconds(n):secondsForRecipe(ri)),q*(r==null?wasteFullness(n):r.fullness),q*(r==null?wasteFitness(n):r.fitness)};
    }
    int materialUnits(CareModel care,int[] materials,int tool){return unitsForRecipe(effectiveRecipe(care,normalized(materials),tool));}
    int processingFee(CareModel care,int[] materials,int tool,int quantity){
        return feeForRecipe(effectiveRecipe(care,normalized(materials),tool))*Math.max(1,Math.min(MAX_BATCH,quantity));
    }
    /** Same-hour resale less current replacement material prices and fixed supplies. No spoilers. */
    Integer knownGrossMargin(CareModel care,int[] materials,int tool,int quantity,long wall){
        int[] norm=normalized(materials);int ri=effectiveRecipe(care,norm,tool);
        if(ri<0||!discovered(ri))return null;
        Recipe r=recipeAt(ri);if(r.kind==TRASH)return null;
        int q=Math.max(1,Math.min(MAX_BATCH,quantity)),units=unitsForRecipe(ri),cost=feeForRecipe(ri);
        for(int m:norm)if(m>=0)cost+=units*buyPrice(materialKind(m),materialItem(m),wall);
        return q*(sellPrice(r.kind,r.id,wall)-cost);
    }
    int materialCount(CareModel care,int m){return m>=0&&m<MATERIAL_COUNT?count(care,materialKind(m),materialItem(m)):0;}
    boolean materialUnlocked(CareModel care,int m){return m>=0&&m<MATERIAL_COUNT&&unlocked(care,materialKind(m),materialItem(m));}
    int start(CareModel care,int[] materials,int tool,int quantity){
        if(busy())return -4;
        int[] norm=normalized(materials);int n=materialQty(norm);
        if(care==null||n<1||quantity<1||quantity>MAX_BATCH||tool< -1||tool>=TOOL_NAME.length)return -1;
        if(tool>=0&&(!unlocked(care,TOOL,tool)||toolBag[tool]<1))return -2;
        int ri=effectiveRecipe(care,norm,tool);Recipe r=ri<0?null:recipeAt(ri);
        int units=unitsForRecipe(ri),fee=feeForRecipe(ri)*quantity;
        int[] needed=new int[MATERIAL_COUNT];
        for(int m:norm)if(m>=0){if(!materialUnlocked(care,m))return -1;needed[m]+=quantity*units;}
        for(int i=0;i<needed.length;i++)if(needed[i]>materialCount(care,i))return -2;
        int k=r==null?TRASH:r.kind,id=r==null?0:r.id;
        if(count(care,k,id)+quantity-(k==TRASH&&id==0?needed[WASTE]:0)>cap(k))return -2;
        int[] cost=forecast(care,norm,tool,quantity);
        if(care.fullness<cost[1]||care.fitness<cost[2])return -3;
        if(care.coins<fee)return -5;
        for(int i=0;i<needed.length;i++)if(needed[i]>0)set(care,materialKind(i),materialItem(i),materialCount(care,i)-needed[i]);
        care.fullness-=cost[1];care.fitness-=cost[2];care.coins-=fee;
        jobType=1;a=norm[3-n];b=n>=2?norm[4-n]:-1;cMat=n==3?norm[2]:-1;
        jobTool=tool;qty=quantity;recipe=ri;outKind=k;outId=id;
        paidUnitsPerSlot=1;total=remaining=(long)cost[0]*1000L;return 1;
    }
    /** Compatibility for existing model clients; the new workbench always uses explicit tool slots. */
    int start(CareModel care,int first,int second,int quantity){
        int ri=recipeIndex(first,second);Recipe r=ri<0?null:RECIPES[ri];
        if(r!=null&&(care==null||care.tier<r.tier||!unlocked(care,r.kind,r.id)||r.tool>=0&&toolBag[r.tool]==0))return -1;
        return start(care,new int[]{first,second},r==null?-1:r.tool,quantity);
    }
    static boolean canUseOdd(int id){return id>=1&&id<=4;}
    boolean useOdd(CareModel care,int id){
        if(care==null||!canUseOdd(id)||oddBag[id-1]<1)return false;
        oddBag[id-1]--;
        switch(id){
            case 1:care.fullness=CareModel.clamp(care.fullness+8);care.mood=CareModel.clamp(care.mood-3);break;
            case 2:care.fullness=CareModel.clamp(care.fullness+12);care.health=CareModel.clamp(care.health-4);care.mood=CareModel.clamp(care.mood-5);break;
            case 3:care.mood=CareModel.clamp(care.mood+5);care.energy=CareModel.clamp(care.energy+3);break;
            case 4:care.mood=CareModel.clamp(care.mood+9);care.affection=CareModel.clamp(care.affection+1);break;
        }
        if(care.fullness>=20)care.resetHunger();
        return true;
    }
    boolean busy(){return jobType==1;}
    long remainingMs(){return remaining;}
    long totalMs(){return total;}
    int batchQty(){return qty;}
    int jobUnitsPerSlot(){return busy()?paidUnitsPerSlot:1;}
    private static int legacyJobUnits(int ri,int quantity,long total){
        if(ri<0)return 1;
        if(ri<LEGACY_INPUT_UNITS.length&&total==LEGACY_PROCESS_SECONDS[ri]*1000L*quantity)return LEGACY_INPUT_UNITS[ri];
        if(ri<PRIOR_PROCESS_SECONDS.length&&total==PRIOR_PROCESS_SECONDS[ri]*1000L*quantity)return PRIOR_INPUT_UNITS[ri];
        return 1;
    }
    int jobA(){return a;}
    int jobB(){return b;}
    int jobC(){return cMat;}
    int jobTool(){return jobTool;}
    String jobIngredients(){return ingredientsText(a,b,cMat);}
    int jobKind(){return outKind;}
    int jobId(){return outId;}
    /** Advance only active elapsed time. A paused or stalled frame never replays offline costs. */
    int tick(CareModel c,long activeMs){
        if(c==null||!busy()||activeMs<=0||activeMs>1000)return 0;
        long was=total-remaining;remaining=Math.max(0L,remaining-activeMs);
        if(jobType==1){
            long elapsed=total-remaining; // mild prolonged-work strain after first minute, every subsequent 45s
            int oldSteps=(int)Math.min(8,Math.max(0,(was-60000)/45000)),newSteps=(int)Math.min(8,Math.max(0,(elapsed-60000)/45000));
            if(newSteps>oldSteps){int n=newSteps-oldSteps;c.health=CareModel.clamp(c.health-n);c.mood=CareModel.clamp(c.mood-n*2);}
        }
        if(remaining>0)return 0;
        int current=count(c,outKind,outId);
        if(current+qty>cap(outKind))return 0; // wait with completed product in reserve, never discard
        set(c,outKind,outId,current+qty);
        if(recipe>=0)discovery|=1L<<recipe;
        jobType=0;return 1;
    }
    /** Cancel is explicit and forfeits already consumed ingredients/time; a completed job cannot be cancelled. */
    boolean cancel(CareModel c){
        if(!busy()||remaining<=0)return false;
        jobType=0;remaining=0;total=0;return true;
    }
    static int dayKey(long wall){if(wall<=0)return 0;java.time.LocalDate d=java.time.Instant.ofEpochMilli(wall).atZone(java.time.ZoneId.systemDefault()).toLocalDate();return d.getYear()*1000+d.getDayOfYear();}
    int rationsLeft(long wall){int day=dayKey(wall);return day<=0||day<rationDay?0:day>rationDay?DAILY_RATIONS:Math.max(0,DAILY_RATIONS-rationCount);}
    boolean canSignIn(CareModel c,long wall){return c!=null&&dayKey(wall)>lastSignDay&&c.coins<CareModel.MAX_TOKEN;}
    int signIn(CareModel c,long wall){
        if(!canSignIn(c,wall))return 0;
        int reward=Math.min(SIGN_IN_REWARD,CareModel.MAX_TOKEN-c.coins);lastSignDay=dayKey(wall);c.coins+=reward;return reward;
    }
    boolean signedToday(long wall){return dayKey(wall)<=lastSignDay;}
    boolean canEmergencyRation(CareModel c,long wall){
        if(c==null||c.fullness>=8||rationsLeft(wall)<=0)return false;
        int cheapest=Integer.MAX_VALUE;
        for(int i=0;i<c.foodBag.length;i++)if(c.foodUnlocked(i)){
            if(c.foodBag[i]>0)return false;
            cheapest=Math.min(cheapest,buyPrice(FOOD,i,wall));
        }
        return c.coins<cheapest;
    }
    boolean emergencyRation(CareModel c,long wall){
        if(!canEmergencyRation(c,wall))return false;
        // Instant direct nourishing ration; no inventory, token value, bonus stats or resale.
        int day=dayKey(wall);if(day>rationDay){rationDay=day;rationCount=0;}rationCount++;
        c.fullness=25;c.resetHunger();return true;
    }
    String save(){
        StringBuilder s=new StringBuilder("4;").append(seed).append(';').append(discovery).append(';').append(trashBag)
                .append(';').append(jobType).append(';').append(a).append(';').append(b).append(';').append(qty).append(';')
                .append(remaining).append(';').append(total);
        for(int x:rawBag)s.append(';').append(x);
        for(int x:toolBag)s.append(';').append(x);
        s.append(';').append(rationDay).append(';').append(rationCount).append(';').append(lastSignDay);
        s.append(';').append(cMat).append(';').append(jobTool).append(';').append(recipe).append(';').append(outKind).append(';').append(outId);
        for(int x:oddBag)s.append(';').append(x);
        s.append(';').append(jobUnitsPerSlot());
        return s.toString();
    }
    /** Malformed state never partially mutates this model. */
    void restore(String saved){
        if(saved==null||saved.isEmpty()||saved.length()>1024)return;
        try{
            String[] f=saved.split(";",-1);int base=10+rawBag.length+toolBag.length;
            boolean v4=f.length==base+9+oddBag.length&&f[0].equals("4");
            boolean v3=v4||f.length==base+8+oddBag.length&&f[0].equals("3");
            boolean v2=f.length==base+3&&f[0].equals("2");
            if(!v3&&!v2&&(f.length!=base||!f[0].equals("1")))return;
            int rd=v3||v2?bounded(f[base],0,Integer.MAX_VALUE):0,rc=v3||v2?bounded(f[base+1],0,DAILY_RATIONS):0,sd=v3||v2?bounded(f[base+2],0,Integer.MAX_VALUE):0;
            long ns=Long.parseLong(f[1]),nd=Long.parseLong(f[2]);
            int maxMat=v3?WASTE:RAW_NAME.length-1;
            int nt=bounded(f[3],0,CareModel.MAX_STACK),jt=bounded(f[4],0,2),ja=bounded(f[5],-1,maxMat),jb=bounded(f[6],-1,maxMat),jq=bounded(f[7],0,MAX_BATCH);
            if(nd<0||nd>>>(v3?recipeCount():RECIPES.length)!=0)return;
            long rem=Long.parseLong(f[8]),tot=Long.parseLong(f[9]);
            if(rem<0||tot<0||rem>tot||tot>MAX_JOB_SECONDS*1000L)return;
            int[] nr=new int[rawBag.length],nTools=new int[toolBag.length],nOdd=new int[oddBag.length];
            for(int i=0;i<nr.length;i++)nr[i]=bounded(f[10+i],0,CareModel.MAX_STACK);
            for(int i=0;i<nTools.length;i++)nTools[i]=bounded(f[10+nr.length+i],0,TOOL_CAP);
            int ri=-1,k=TRASH,id=0,jc=-1,jtool=-1;
            if(v3){for(int i=0;i<nOdd.length;i++)nOdd[i]=bounded(f[base+8+i],0,CareModel.MAX_STACK);}
            if(jt==1){
                if(ja<0||jq<1||!v3&&jb<0)return;
                if(v3){
                    jc=bounded(f[base+3],-1,WASTE);jtool=bounded(f[base+4],-1,TOOL_NAME.length-1);
                    ri=bounded(f[base+5],-1,recipeCount()-1);k=bounded(f[base+6],FOOD,TRASH);id=bounded(f[base+7],0,1000);
                    if(jtool>=0&&nTools[jtool]==0)return;
                    int[] norms=normalized(ja,jb,jc);int n=materialQty(norms);
                    if(ri>=0){
                        Recipe r=recipeAt(ri);if(findRecipe(norms,jtool)!=ri||k!=r.kind||id!=r.id||!validJobTime(ri,jq,tot))return;
                    }else if(k!=TRASH||id!=0||tot!=wasteSeconds(n)*1000L*jq)return;
                }else{
                    ri=recipeIndex(ja,jb);Recipe r=ri<0?null:RECIPES[ri];
                    if(r!=null){k=r.kind;id=r.id;jtool=r.tool;if(r.tool>=0&&nTools[r.tool]==0)return;}
                    if(r==null?tot!=10*1000L*jq:!validJobTime(ri,jq,tot))return;
                }
            }else{
                jt=0;ja=jb=-1;jq=0;rem=tot=0;
            }
            int paid=jt==1?(v4?bounded(f[base+8+oddBag.length],1,7):legacyJobUnits(ri,jq,tot)):1;
            if(jt==1&&paid!=1&&paid!=legacyJobUnits(ri,jq,tot))return;
            paidUnitsPerSlot=paid;rationDay=rd;rationCount=rc;lastSignDay=sd;seed=ns;discovery=nd;trashBag=nt;jobType=jt;a=ja;b=jb;cMat=jc;jobTool=jtool;qty=jq;remaining=rem;total=tot;recipe=ri;outKind=k;outId=id;
            System.arraycopy(nr,0,rawBag,0,nr.length);System.arraycopy(nTools,0,toolBag,0,nTools.length);System.arraycopy(nOdd,0,oddBag,0,oddBag.length);
        }catch(RuntimeException ignored){}
    }
    private static int bounded(String s,int min,int max){int x=Integer.parseInt(s);if(x<min||x>max)throw new IllegalArgumentException("range");return x;}
}
