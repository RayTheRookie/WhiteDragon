package com.peachice.whitedragon;

import java.io.*;
import java.util.Arrays;

/**
 * Only locally produced, user-visible game outcomes enter this ledger. No raw user birth
 * information, prompts, provider output, app names, phone data or private cards are accepted.
 * Factory arguments are controlled identifiers (not free-form text); public symbols are discrete
 * curated labels such as zodiac signs or tarot cards, never user-entered prose.
 */
final class ActivityResult {
    static final int MAX_NUMBERS=16,MAX_SYMBOLS=8,MAX_TOKEN=20_000_000,MAX_SCORE=1_000_000;
    static final String[] STAT_NAMES={"affection","health","fullness","energy","knowledge","fitness","mood","cleanliness"};
    static final String[] GAME_IDS={"basketball","jump_rope","air_hockey","flappy_dragon","gomoku","ski","angry_dragon","platform_rescue","jump","merge_dragon","match3","tile_match","rescue_dragon"};
    private static final String[] GAME_NAMES={"投篮","跳绳","桌面冰球","飞翔小龙","五子棋","滑雪大冒险","愤怒的小龙","超级马里龙","跳一跳","合成大龙娘","消消龙","龙了个龙","拯救小龙"};
    private static final String[] CASINO_IDS={"roulette","sicbo","blackjack","holdem","slots","dice"};
    private static final String[] LOTTERY_IDS={"ssq","scratch"};
    private static final String[] TEMPLE_IDS={"daily","slip","bazi","astrology","qimen","tarot","fortune","zodiac"};
    private static final String[] DAILY_TOPICS={"学习","工作","日常","关系"};
    private static final String[][] DAILY_HINTS={
        {"复习一个旧概念，再尝试解释给自己。","把想问的问题写下来，只处理最重要的一个。","留20分钟做一点不受打扰的阅读。","今天可以试着发现一个知识漏洞。"},
        {"挑一项小任务先完成，别被大计划压住。","做事前用一分钟列清可验证的结果。","把一件反复做的事情简化一下。","看看昨天的成果，有没有可以复用的步骤。"},
        {"让自己慢一点，整理身边的小空间。","找一个舒服的地方散步片刻。","记下三件让你心情轻松的小事。","给今天留一点不安排任务的休息时间。"},
        {"向身边的人问一句最近怎么样。","认真听完别人的看法，再表达自己的想法。","分享一个有趣的小发现，不必刻意讨好。","想起一个值得感谢的人时，可以真诚说声谢谢。"}
    };
    static String dailyHint(int topic,int hint){return DAILY_HINTS[topic][hint];}
    static int dailyHintCount(int topic){return DAILY_HINTS[topic].length;}
    static String dailyTopic(int topic){return DAILY_TOPICS[topic];}
    // No arbitrary user-controlled identifier may become an activity type or method.
    private static final String[] INTERACTION_IDS={"touch","touch_head","touch_horn","touch_wing","touch_tail","touch_belly","touch_feet","study","walk","train","food","bath","gift","workshop","market","bank","sign_in","ration","evolution","activity","sleep","motion","odd_item"};
    final String category,activity,outcome;
    final int spent,received,itemKind,itemId,itemCount,score,actions;
    private final int[] numbers,delta;
    private final String[] symbols;

    private ActivityResult(String category,String activity,String outcome,int spent,int received,
                           int itemKind,int itemId,int itemCount,int score,int actions,
                           int[] numbers,String[] symbols,int[] delta){
        this.category=category;this.activity=activity;this.outcome=outcome(category,outcome);
        this.spent=token(spent);this.received=token(received);
        boolean validItem=itemKind>=0&&itemKind<=4&&itemId>=0&&itemId<=255&&itemCount!=0&&WorkshopEconomy.tier(itemKind,itemId)<4;
        this.itemKind=validItem?itemKind:-1;this.itemId=validItem?itemId:-1;
        this.itemCount=validItem?Math.max(-99,Math.min(99,itemCount)):0;
        this.score=score<0?-1:Math.min(MAX_SCORE,score);
        this.actions=actions<0?-1:Math.min(MAX_SCORE,actions);
        this.numbers=cleanNumbers(numbers);this.symbols=cleanSymbols(symbols);
        this.delta=cleanDelta(delta);
    }

    static ActivityResult casino(String game,String outcome,int tokensSpent,int tokensReceived,int... publicNumbers){
        if(!valid(CASINO_IDS,game))return null;
        return new ActivityResult("casino",game,outcome,tokensSpent,tokensReceived,-1,-1,0,-1,-1,publicNumbers,null,null);
    }
    static ActivityResult lottery(String game,String outcome,int tokensSpent,int tokensReceived,int rewardKind,int rewardId,int rewardQty,int... publicNumbers){
        if(!valid(LOTTERY_IDS,game))return null;
        return new ActivityResult("lottery",game,outcome,tokensSpent,tokensReceived,rewardKind,rewardId,Math.max(0,rewardQty),-1,-1,publicNumbers,null,null);
    }
    static ActivityResult temple(String method,String outcome,int... publicResultIds){
        if(!valid(TEMPLE_IDS,method))return null;
        if("daily".equals(method)&&publicResultIds!=null&&publicResultIds.length==2&&publicResultIds[0]>=0&&publicResultIds[0]<4&&publicResultIds[1]>=0&&publicResultIds[1]<4)
            return templeDaily(publicResultIds[0],publicResultIds[1]);
        // Birth-derived methods intentionally retain only "completed", not the birth chart
        // or result categories that encode it. No direct birth information survives this call.
        if(privateTemple(method))return new ActivityResult("temple",method,"completed",0,0,-1,-1,0,-1,-1,null,null,null);
        int[] ids="slip".equals(method)&&publicResultIds!=null&&publicResultIds.length==1&&publicResultIds[0]>=1&&publicResultIds[0]<=16?publicResultIds:null;
        return new ActivityResult("temple",method,outcome,0,0,-1,-1,0,-1,-1,ids,null,null);
    }
    static ActivityResult templeDaily(int topic,int hint){
        if(topic<0||topic>=4||hint<0||hint>=4)return null;
        return new ActivityResult("temple","daily","completed",0,0,-1,-1,0,-1,-1,new int[]{topic,hint},new String[]{DAILY_TOPICS[topic]},null);
    }
    static ActivityResult templeSymbols(String method,String outcome,String... publicSymbols){
        if(!valid(TEMPLE_IDS,method))return null;
        if(privateTemple(method))return temple(method,outcome);
        java.util.ArrayList<String> curated=new java.util.ArrayList<>();
        if(publicSymbols!=null)for(String symbol:publicSymbols){
            if("daily".equals(method)&&Arrays.asList(DAILY_TOPICS).contains(symbol)){curated.add(symbol);break;}
            if("tarot".equals(method)&&tarotSymbol(symbol)&&curated.size()<3)curated.add(symbol);
        }
        return new ActivityResult("temple",method,outcome,0,0,-1,-1,0,-1,-1,null,curated.toArray(new String[0]),null);
    }
    static ActivityResult game(int game,boolean finished,int score,int actions,int tokensAward,int collisions,int[] statDeltas){
        if(game<0||game>=GAME_IDS.length)return null;
        return new ActivityResult("game",GAME_IDS[game],finished?"finished":"exited",0,tokensAward,-1,-1,0,score,actions,new int[]{Math.max(0,collisions)},null,statDeltas);
    }
    static ActivityResult interaction(String kind,String status,int spent,int received,int itemKind,int itemId,int itemChange,int... statDeltas){
        if(!valid(INTERACTION_IDS,kind))return null;
        return new ActivityResult("interaction",kind,status,spent,received,itemKind,itemId,itemChange,-1,-1,null,null,statDeltas);
    }
    static ActivityResult touch(int zone,int result,int[] delta){
        String id;
        switch(zone){case TouchZones.HEAD:id="touch_head";break;case TouchZones.HORN:id="touch_horn";break;case TouchZones.WING:id="touch_wing";break;case TouchZones.TAIL:id="touch_tail";break;case TouchZones.BELLY:id="touch_belly";break;case TouchZones.FEET:id="touch_feet";break;default:id="touch";break;}
        return interaction(id,result==TouchZones.ANNOYED?"annoyed":result==TouchZones.BELLY_SHY?"shy":result>=TouchZones.HORN_HAPPY||zone==TouchZones.HEAD?"happy":"normal",0,0,-1,-1,0,delta);
    }
    static int[] stats(CareModel care){return new int[]{care.affection,care.health,care.fullness,care.energy,care.knowledge,care.fitness,care.mood,care.cleanliness};}
    static int[] changed(int[] before,CareModel care){
        if(before==null||before.length!=8)return new int[0];
        int[] after=stats(care);for(int i=0;i<after.length;i++)after[i]-=before[i];return after;
    }
    private static boolean privateTemple(String method){return "bazi".equals(method)||"astrology".equals(method)||"zodiac".equals(method)||"qimen".equals(method);}
    private static boolean tarotSymbol(String symbol){
        if(symbol==null||symbol.length()>18)return false;
        for(int i=0;i<78;i++){String name=new TempleModel.Card(i,false).name();if(symbol.equals(name+"正位")||symbol.equals(name+"逆位"))return true;}return false;
    }
    private static boolean valid(String[] choices,String value){return value!=null&&Arrays.asList(choices).contains(value);}
    private static int token(int n){return Math.max(0,Math.min(MAX_TOKEN,n));}
    private static String outcome(String category,String value){
        if(value==null)return "completed";
        String[] allowed;
        switch(category){
            case "casino":allowed=new String[]{"win","loss","push","fold","jackpot"};break;
            case "lottery":allowed=new String[]{"issued","lost","tier_1","tier_2","tier_3","tier_4","tier_5","tier_6","tokens","item","item_substitute"};break;
            case "temple":allowed=new String[]{"completed","positive","neutral","negative"};break;
            case "game":allowed=new String[]{"finished","exited"};break;
            default:allowed=new String[]{"completed","accepted","annoyed","shy","happy","eaten","overfed","used","received","crafted","waste","bought","sold","deposited","withdrawn","borrowed","repaid","claimed","upgraded","started","cancelled","woke","slept","fall","land","dizzy","rested","normal","failed","ended"};break;
        }
        return valid(allowed,value)?value:"completed";
    }
    private static int[] cleanNumbers(int[] in){
        if(in==null)return new int[0];int n=Math.min(in.length,MAX_NUMBERS);int[] out=new int[n];
        for(int i=0;i<n;i++)out[i]=Math.max(-1,Math.min(999,in[i]));
        return out;
    }
    private static int[] cleanDelta(int[] in){
        if(in==null||in.length!=8)return new int[0];
        int[] out=in.clone();for(int i=0;i<out.length;i++)out[i]=Math.max(-100,Math.min(100,out[i]));return out;
    }
    private static String[] cleanSymbols(String[] in){
        if(in==null)return new String[0];java.util.ArrayList<String> out=new java.util.ArrayList<>();
        for(String raw:in){
            if(out.size()>=MAX_SYMBOLS)break;
            if(raw==null)continue;
            String s=raw.trim();
            // A symbol is an indivisible, short label. Digits, URLs, control characters,
            // brackets, colons, dates/times and multi-sentence output cannot cross this boundary.
            if(s.isEmpty()||s.codePointCount(0,s.length())>18||!symbolChars(s))continue;
            String low=s.toLowerCase(java.util.Locale.ROOT);
            if(low.contains("api")||low.contains("key")||low.contains("http")||low.contains("password")||low.contains("secret")||low.contains("token")
               ||s.contains("出生")||s.contains("密码")||s.contains("密钥")||s.contains("地址")||s.contains("生日"))continue;
            out.add(s);
        }
        return out.toArray(new String[0]);
    }
    private static boolean symbolChars(String s){
        for(int i=0;i<s.length();){int c=s.codePointAt(i);i+=Character.charCount(c);if(c==' '||c=='·'||c=='・'||c=='-'||c>='A'&&c<='Z'||c>='a'&&c<='z'||Character.UnicodeScript.of(c)==Character.UnicodeScript.HAN)continue;return false;}
        return true;
    }
    private static String name(String category,String id){
        if("game".equals(category)){int index=Arrays.asList(GAME_IDS).indexOf(id);return index<0?id:GAME_NAMES[index];}
        if("casino".equals(category)){String[] names={"欧式轮盘","骰宝","21点","德州扑克","老虎机","摇骰子"};int i=Arrays.asList(CASINO_IDS).indexOf(id);return i<0?id:names[i];}
        if("lottery".equals(category))return "ssq".equals(id)?"双色球":"刮刮卡";
        if("temple".equals(category)){String[] names={"今日运势","灵签","四柱八字","西方占星","奇门遁甲","塔罗","运势","星座"};int i=Arrays.asList(TEMPLE_IDS).indexOf(id);return i<0?id:names[i];}
        if("interaction".equals(category))switch(id){
            case "touch_head":return "摸头";case "touch_horn":return "摸龙角";case "touch_wing":return "摸翅膀";case "touch_tail":return "摸尾巴";case "touch_belly":return "摸肚肚";case "touch_feet":return "摸爪爪";case "touch":return "轻触";
            case "study":return "学习";case "walk":return "散步";case "train":return "锻炼";case "food":return "吃喝";case "bath":return "洗澡";case "gift":return "礼物";case "workshop":return "工坊";case "market":return "超市";case "bank":return "银行";case "sign_in":return "签到";case "ration":return "应急餐";case "evolution":return "进化";case "sleep":return "小憩";case "motion":return "运动";case "odd_item":return "使用奇品";default:break;
        }
        return id;
    }
    private static String numberSchema(String category,String id,String outcome){
        if("game".equals(category))return "collision_count";
        if("lottery".equals(category)&&"ssq".equals(id))return "issued".equals(outcome)?"selected_red_6_then_blue_1":"drawn_red_6_then_blue_1";
        if("temple".equals(category))switch(id){case "slip":return "slip_number_1_to_16";case "daily":return "theme_index_then_hint_index";default:break;}
        if("casino".equals(category))switch(id){
            case "roulette":return "winning_number";
            case "sicbo":case "dice":return "three_dice";
            case "slots":return "reel_symbols_0_cherry_1_lemon_2_bell_3_star_4_diamond_5_seven";
            case "blackjack":return "dealer_total_then_player_hand_totals";
            case "holdem":return "player_showdown_category_0_highcard_to_8_straightflush";
            default:break;
        }
        return "program_result_ids";
    }
    String json(long when,long now,long serial){
        StringBuilder b=new StringBuilder(260).append("{\"timestamp_ms\":").append(when)
            .append(",\"age_seconds\":").append(Math.max(0,(now-when)/1000)).append(",\"event_id\":").append(serial)
            .append(",\"category\":").append(q(category)).append(",\"activity_id\":").append(q(activity))
            .append(",\"activity_name\":").append(q(name(category,activity))).append(",\"outcome\":").append(q(outcome))
            .append(",\"game_only\":true");
        if(!"temple".equals(category))b.append(",\"game_tokens\":{\"spent\":").append(spent).append(",\"received\":").append(received).append(",\"net\":").append(received-spent).append('}');
        if(itemKind>=0)b.append(",\"inventory_change\":{\"kind\":").append(itemKind).append(",\"id\":").append(itemId).append(",\"item_name\":").append(q(WorkshopEconomy.name(itemKind,itemId))).append(",\"quantity\":").append(itemCount).append('}');
        if(score>=0)b.append(",\"score\":").append(score);if(actions>=0)b.append(",\"actions\":").append(actions);
        if(numbers.length>0){b.append(",\"number_schema\":").append(q(numberSchema(category,activity,outcome))).append(",\"public_numbers\":[");for(int i=0;i<numbers.length;i++){if(i>0)b.append(',');b.append(numbers[i]);}b.append(']');}
        if(symbols.length>0){b.append(",\"public_symbols\":[");for(int i=0;i<symbols.length;i++){if(i>0)b.append(',');b.append(q(symbols[i]));}b.append(']');}
        if("temple".equals(category)&&"slip".equals(activity)&&numbers.length==1){
            TempleModel.Slip slip=new TempleModel.Slip(numbers[0]-1);
            b.append(",\"public_reading\":{\"rating\":").append(q(slip.rating)).append(",\"title\":").append(q(slip.title)).append(",\"advice\":").append(q(slip.advice)).append('}');
        }else if("temple".equals(category)&&"daily".equals(activity)&&numbers.length==2){
            b.append(",\"public_reading\":{\"topic\":").append(q(dailyTopic(numbers[0]))).append(",\"hint\":").append(q(dailyHint(numbers[0],numbers[1]))).append('}');
        }
        if(delta.length==8){b.append(",\"actual_stat_delta\":{");for(int i=0;i<8;i++){if(i>0)b.append(',');b.append(q(STAT_NAMES[i])).append(':').append(delta[i]);}b.append('}');}
        return b.append('}').toString();
    }
    void write(DataOutputStream out)throws IOException{
        out.writeUTF(category);out.writeUTF(activity);out.writeUTF(outcome);
        out.writeInt(spent);out.writeInt(received);out.writeInt(itemKind);out.writeInt(itemId);out.writeInt(itemCount);out.writeInt(score);out.writeInt(actions);
        out.writeByte(numbers.length);for(int x:numbers)out.writeInt(x);
        out.writeByte(symbols.length);for(String x:symbols)out.writeUTF(x);
        out.writeByte(delta.length);for(int x:delta)out.writeInt(x);
    }
    static ActivityResult read(DataInputStream in)throws IOException{
        String cat=in.readUTF(),act=in.readUTF(),outcome=in.readUTF();int spent=in.readInt(),received=in.readInt(),kind=in.readInt(),item=in.readInt(),qty=in.readInt(),score=in.readInt(),actions=in.readInt();
        int l=in.readUnsignedByte();if(l>MAX_NUMBERS)throw new IOException("number count");int[] numbers=new int[l];for(int i=0;i<l;i++)numbers[i]=in.readInt();
        l=in.readUnsignedByte();if(l>MAX_SYMBOLS)throw new IOException("symbol count");String[] symbols=new String[l];for(int i=0;i<l;i++)symbols[i]=in.readUTF();
        l=in.readUnsignedByte();if(l!=0&&l!=8)throw new IOException("delta size");int[] delta=new int[l];for(int i=0;i<l;i++)delta[i]=in.readInt();
        if("casino".equals(cat))return casino(act,outcome,spent,received,numbers);
        if("lottery".equals(cat))return lottery(act,outcome,spent,received,kind,item,qty,numbers);
        if("temple".equals(cat))return numbers.length>0||symbols.length==0?temple(act,outcome,numbers):templeSymbols(act,outcome,symbols);
        if("game".equals(cat)){
            int mode=Arrays.asList(GAME_IDS).indexOf(act);return game(mode,"finished".equals(outcome),score,actions,received,numbers.length==0?0:numbers[0],delta);
        }
        if("interaction".equals(cat))return interaction(act,outcome,spent,received,kind,item,qty,delta);
        return null;
    }
    // All identifiers and labels are validated above; still escape every JSON string.
    private static String q(String s){return "\""+s.replace("\\","\\\\").replace("\"","\\\"").replace("\n","\\n").replace("\r","\\r")+"\"";}
}

/** UI implementations only call this hook after the real game result has been committed. */
@FunctionalInterface
interface ActivityResultSink {void record(ActivityResult result);}

/** Independent bounded typed result journal; timestamps are occurrence time, never birth time. */
final class ActivityResultLedger {
    static final int MAX_RESULTS=12,MAX_PER_CATEGORY=4,MAX_PENDING=256,MAX_PENDING_BATCH=32;
    static final long MAX_AGE_MS=24L*60L*60L*1000L,MAX_CLOCK_SKEW_MS=300000L;
    static final long MAX_ID=9_000_000_000_000_000L;
    private static final class Entry{
        final ActivityResult result;final long when,id;
        Entry(ActivityResult result,long when,long id){this.result=result;this.when=when;this.id=id;}
    }
    private final java.util.ArrayDeque<Entry> entries=new java.util.ArrayDeque<>();
    private final java.util.ArrayDeque<Entry> pending=new java.util.ArrayDeque<>();
    private long nextId=0,overflowTotal=0,overflowAcknowledged=0;
    void record(ActivityResult result,long when){
        if(result==null||when<=0||nextId>=MAX_ID)return;
        entries.removeIf(e->e.when<when-MAX_AGE_MS||e.when>when+MAX_CLOCK_SKEW_MS);
        int same=0;for(Entry e:entries)if(e.result.category.equals(result.category))same++;
        if(same>=MAX_PER_CATEGORY){java.util.Iterator<Entry> it=entries.iterator();while(it.hasNext())if(it.next().result.category.equals(result.category)){it.remove();break;}}
        while(entries.size()>=MAX_RESULTS)entries.removeFirst();
        Entry entry=new Entry(result,when,++nextId);entries.addLast(entry);
        if(pending.size()>=MAX_PENDING){pending.removeFirst();overflowTotal=Math.min(MAX_ID,overflowTotal+1);}
        pending.addLast(entry);
    }
    void clear(){entries.clear();pending.clear();nextId=overflowTotal=overflowAcknowledged=0;}
    int pendingRemaining(){return Math.max(0,pending.size()-MAX_PENDING_BATCH);}
    long pendingOverflow(){return overflowTotal-overflowAcknowledged;}
    long overflowTotal(){return overflowTotal;}
    void appendPendingJson(StringBuilder b,long now){
        b.append('[');int count=0;
        for(Entry e:pending){if(count>=MAX_PENDING_BATCH)break;if(count++>0)b.append(',');b.append(e.result.json(e.when,now,e.id));}
        b.append(']');
    }
    // Only acknowledge the entries offered in a request whose memory row was saved.
    void acknowledge(long throughId,long throughOverflow){
        while(!pending.isEmpty()&&pending.peekFirst().id<=throughId)pending.removeFirst();
        overflowAcknowledged=Math.max(overflowAcknowledged,Math.min(overflowTotal,throughOverflow));
    }
    void appendJson(StringBuilder b,long now){
        b.append('[');boolean first=true;
        for(Entry e:entries){
            if(e.when<now-MAX_AGE_MS||e.when>now+MAX_CLOCK_SKEW_MS)continue;
            if(!first)b.append(',');first=false;b.append(e.result.json(e.when,now,e.id));
        }
        b.append(']');
    }
    void write(DataOutputStream out)throws IOException{
        out.writeLong(nextId);out.writeByte(entries.size());
        for(Entry e:entries){out.writeLong(e.when);out.writeLong(e.id);e.result.write(out);}
        out.writeLong(overflowTotal);out.writeLong(overflowAcknowledged);out.writeShort(pending.size());
        for(Entry e:pending){out.writeLong(e.when);out.writeLong(e.id);e.result.write(out);}
    }
    void read(DataInputStream in,boolean hasPending)throws IOException{
        long next=in.readLong();int n=in.readUnsignedByte();
        if(next<0||next>MAX_ID||n>MAX_RESULTS)throw new IOException("activity ledger state");
        java.util.ArrayDeque<Entry> loaded=new java.util.ArrayDeque<>();long last=0;
        for(int i=0;i<n;i++){
            long when=in.readLong(),id=in.readLong();ActivityResult r=ActivityResult.read(in);
            if(when<=0||id<=last||id>next||r==null)throw new IOException("invalid activity result");
            loaded.addLast(new Entry(r,when,id));last=id;
        }
        java.util.ArrayDeque<Entry> queued=new java.util.ArrayDeque<>();
        long lost=0,ack=0;
        if(hasPending){
            lost=in.readLong();ack=in.readLong();int count=in.readUnsignedShort();
            if(lost<0||lost>MAX_ID||ack<0||ack>lost||count>MAX_PENDING)throw new IOException("pending ledger state");
            last=0;for(int i=0;i<count;i++){
                long when=in.readLong(),id=in.readLong();ActivityResult r=ActivityResult.read(in);
                if(when<=0||id<=last||id>next||r==null)throw new IOException("invalid pending result");
                queued.addLast(new Entry(r,when,id));last=id;
            }
        }else queued.addAll(loaded); // v2 recent records may already be in memory; stable IDs deduplicate.
        entries.clear();entries.addAll(loaded);pending.clear();pending.addAll(queued);nextId=next;
        overflowTotal=lost;overflowAcknowledged=ack;
    }
}
