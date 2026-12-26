package com.peachice.whitedragon;

import java.util.Arrays;
import java.util.Objects;
import java.util.Random;

/** Ephemeral, local ritual state. A result and completion event exist only after a valid
 * animation ticket finishes. No network, persistence or chat memory access. */
final class TempleWizard {
    enum Kind { CHOICE, DATE, TIME, RITUAL, RESULT }
    static final String[] METHODS={"daily","slip","bazi","astrology","qimen","tarot"};
    private static final String[] DAILY={"学习","工作","日常","关系"};
    private static final String[] TAROT={"左边牌背","中间牌背","右边牌背"};
    private static final int TAROT_HIDDEN_COUNT=9;
    private static final String[] RITUAL_PROMPTS={
        "好嘞，我来翻开今天这张笺！",
        "来，轻轻摇一摇签筒吧。",
        "时辰记下啦，等我掐指算算～",
        "好啦，让我转一转星盘～",
        "时辰选好啦，我来排九宫。",
        "三张都齐啦！一起翻开看看。"
    };
    private static final String[] RITUAL_ACTION={"翻开今日签文","摇签筒","掐指一算","转动星盘","排九宫盘","翻开三张牌"};
    private static final String[] RITUAL_HINT={
        "看看今天这份寄语想说什么呀。","慢慢等，看看哪支签先落下。","年、月、日、时，待我把四柱排好呀。",
        "看看那一刻，太阳和月亮各在哪个星座。","稍等我一下哦，九宫慢慢就位。","我也有点好奇它们会是什么呢。"
    };
    private static final String[] DRAW_PROMPTS={
        "先挑一张看着顺眼的吧～",
        "好啦，再挑一张你喜欢的。",
        "最后一张啦！凭感觉挑吧～"
    };
    private static final String[] DRAW_HINTS={
        "这一张，看看过去留下了什么。",
        "这回听听当下的心声。",
        "看看接下来可以往哪儿走。"
    };
    private static final String[] RESULT_PROMPTS={
        "喏，今天这张笺送给你。",
        "签落下来啦，一起来读吧。",
        "四柱排好啦，看看这一页～",
        "星盘转好啦，来看看日月的寄语。",
        "九宫排好啦，一起看看。",
        "牌都翻开啦，来看看它们的寄语。"
    };
    static final class Step {
        final Kind kind;
        final String prompt,hint,action,animation;
        final String[] choices;
        final int index,count; // 1-based, includes result.
        final long revision; // identifies this choice stage, including after Back.
        Step(Kind kind,String prompt,String hint,String action,String animation,String[] choices,int index,int count,long revision){
            this.kind=kind;this.prompt=prompt;this.hint=hint;this.action=action;this.animation=animation;
            this.choices=choices==null?new String[0]:choices.clone();this.index=index;this.count=count;this.revision=revision;
        }
    }
    static final class Result {
        final String method,raw,display;
        final ActivityResult event;
        final TempleModel.Qimen qimen;
        final TempleModel.Card[] cards;
        final TempleModel.Slip slip;
        Result(String method,String raw,String display,ActivityResult event,TempleModel.Qimen qimen,TempleModel.Card[] cards,TempleModel.Slip slip){
            this.method=method;this.raw=raw;this.display=display;this.event=event;this.qimen=qimen;
            this.cards=cards==null?null:cards.clone();this.slip=slip;
        }
    }
    interface Clock { TempleModel.Moment now(); }
    final int mode;
    private final Random rng;
    private final Clock clock;
    private TempleModel.Moment moment;
    private Kind kind;
    private int dailyTopic=-1,qimenChoice=-1,cardCount;
    private final int[] picked=new int[3];
    private TempleModel.Card[] hiddenCards;
    private long generation,activeTicket=-1;
    private Result result;

    TempleWizard(int mode,Random rng){this(mode,rng,TempleModel.Moment::now);}
    /** Fixed reference time for deterministic tests. */
    TempleWizard(int mode,Random rng,TempleModel.Moment reference){this(mode,rng,()->reference);}
    private TempleWizard(int mode,Random rng,Clock clock){
        if(mode<0||mode>=METHODS.length)throw new IllegalArgumentException("temple mode");
        this.mode=mode;this.rng=Objects.requireNonNull(rng);this.clock=Objects.requireNonNull(clock);
        retry();
    }
    TempleModel.Moment moment(){return moment;}
    Result result(){return result;}
    int topic(){return dailyTopic;}
    /** Absolute hidden card positions, three independent groups of 0–2, 3–5, 6–8. */
    int[] selectedCards(){return Arrays.copyOf(picked,cardCount);}
    boolean ritualRunning(){return activeTicket>=0;}
    private boolean customQimen(){return mode==4&&qimenChoice==1;}
    private int count(){
        if(mode==0||mode==1)return 3;
        if(mode==2||mode==3)return 4;
        if(mode==4)return customQimen()?5:3;
        return 6;
    }
    private int index(){
        if(kind==Kind.RESULT)return count();
        if(kind==Kind.RITUAL)return count()-1;
        if(kind==Kind.DATE)return mode==4?2:1;
        if(kind==Kind.TIME)return mode==4?3:2;
        return mode==5?(hiddenCards==null?1:cardCount+2):1;
    }
    Step step(){
        String prompt,hint="",action="";String[] choices=null;
        switch(kind){
            case CHOICE:
                if(mode==0){prompt="今天你心里挂念什么呀？";hint="挑一个，我替你翻一张小笺。";choices=DAILY;}
                else if(mode==1){prompt="先静静想一想，你最想问什么呀？";hint="不用说出来，想好了咱们就摇签～";choices=new String[]{"想好了，开始摇签"};}
                else if(mode==4){prompt="现在起盘，还是挑个别的时辰呀？";hint="你来选时辰，我来排盘。";choices=new String[]{"就用现在","选择其他时刻"};}
                else if(hiddenCards==null){prompt="想一个心里挂念的问题吧，我来洗牌～";hint="先看看过去，再看看当下，最后看看接下来。";choices=new String[]{"洗牌，准备抽牌"};}
                else{
                    prompt=DRAW_PROMPTS[cardCount];
                    hint=DRAW_HINTS[cardCount];
                    choices=TAROT;
                }
                break;
            case DATE:
                prompt=mode==4?"想选哪一天起盘呢？":mode==3?"想看看哪一天出生时的星星呀？":"告诉我你想看的生日吧。";
                hint=mode==4?"先定好日子，待会儿再选时辰。":"先选好公历年月日，待会儿再问你时辰。";
                action="日期选好了";break;
            case TIME:
                prompt=mode==4?"那一天的几点几分呀？":"嗯嗯，那是什么时辰出生的呢？";
                hint=mode==2?"小时和分钟也选好，我就可以掐指算啦。":mode==3?"让我把那一刻的日月位置也对上。":"选好小时和分钟，就可以起盘啦。";
                action="时刻选好了";break;
            case RITUAL:
                prompt=RITUAL_PROMPTS[mode];hint=RITUAL_HINT[mode];action=RITUAL_ACTION[mode];break;
            default:
                prompt=RESULT_PROMPTS[mode];action="给小白龙看看";break;
        }
        return new Step(kind,prompt,hint,action,METHODS[mode],choices,index(),count(),generation);
    }
    /** Optional revision check prevents delayed/double taps from advancing a newer stage. */
    boolean choose(int option,long expectedRevision){return expectedRevision==generation&&choose(option);}
    boolean choose(int option){
        if(kind!=Kind.CHOICE||ritualRunning())return false;
        if(mode==0){
            if(option<0||option>=DAILY.length)return false;dailyTopic=option;kind=Kind.RITUAL;generation++;return true;
        }
        if(mode==1){
            if(option!=0)return false;kind=Kind.RITUAL;generation++;return true;
        }
        if(mode==4){
            if(option<0||option>1)return false;qimenChoice=option;moment=clock.now();
            kind=option==0?Kind.RITUAL:Kind.DATE;generation++;return true;
        }
        if(mode==5){
            if(hiddenCards==null){if(option!=0)return false;hiddenCards=shuffleBacks();generation++;return true;}
            if(option<0||option>=TAROT.length||cardCount>=3)return false;
            // Each stage exposes a fresh, disjoint group of three from the same hidden deal.
            picked[cardCount]=cardCount*TAROT.length+option;cardCount++;
            if(cardCount==3)kind=Kind.RITUAL;generation++;return true;
        }
        return false;
    }
    /** Invalid entries rejected, rather than silently clamped by TempleModel.Moment. */
    boolean setDate(int y,int m,int d){
        if(kind!=Kind.DATE||y<1900||y>2099||m<1||m>12||d<1||d>TempleModel.Moment.days(y,m))return false;
        moment=new TempleModel.Moment(y,m,d,moment.hour,moment.minute);return true;
    }
    boolean setTime(int h,int min){
        if(kind!=Kind.TIME||h<0||h>23||min<0||min>59)return false;
        moment=new TempleModel.Moment(moment.year,moment.month,moment.day,h,min);return true;
    }
    boolean next(){
        if(kind==Kind.DATE){kind=Kind.TIME;generation++;return true;}
        if(kind==Kind.TIME){kind=Kind.RITUAL;generation++;return true;}
        return false;
    }
    long beginRitual(){
        if(kind!=Kind.RITUAL||ritualRunning())return -1;
        activeTicket=++generation;return activeTicket;
    }
    void cancelRitual(){generation++;activeTicket=-1;}
    Result finishRitual(long ticket){
        if(kind!=Kind.RITUAL||activeTicket<0||ticket!=activeTicket||ticket!=generation)return null;
        activeTicket=-1;result=calculate();kind=Kind.RESULT;return result;
    }
    boolean back(){
        cancelRitual();result=null;
        switch(kind){
            case RESULT:kind=Kind.RITUAL;return true;
            case RITUAL:
                if(mode==0||mode==1||mode==4&&!customQimen()){kind=Kind.CHOICE;return true;}
                if(mode==2||mode==3||customQimen()){kind=Kind.TIME;return true;}
                if(mode==5){cardCount--;kind=Kind.CHOICE;return true;}
                return false;
            case TIME:kind=Kind.DATE;return true;
            case DATE:if(mode==4){kind=Kind.CHOICE;return true;}return false;
            case CHOICE:
                if(mode==5&&cardCount>0){cardCount--;return true;}
                if(mode==5&&hiddenCards!=null){hiddenCards=null;return true;}
                return false;
            default:return false;
        }
    }
    void retry(){
        cancelRitual();result=null;dailyTopic=qimenChoice=-1;cardCount=0;hiddenCards=null;
        moment=mode==4?clock.now():new TempleModel.Moment(2000,1,1,12,0);
        kind=mode==2||mode==3?Kind.DATE:Kind.CHOICE;
    }
    private static String compact(String raw){
        int end=raw.lastIndexOf('\n');return end>0?raw.substring(0,end):raw.trim();
    }
    /** All nine backs correspond to actual distinct, unseen cards from a partial Fisher-Yates shuffle.
     * The first three hidden cards match TempleModel.tarot for the same RNG seed; each draw offers one disjoint group of three. */
    private TempleModel.Card[] shuffleBacks(){
        int[] deck=new int[78];for(int i=0;i<78;i++)deck[i]=i;
        TempleModel.Card[] backs=new TempleModel.Card[TAROT_HIDDEN_COUNT];
        for(int i=0;i<backs.length;i++){
            int j=i+rng.nextInt(78-i),swap=deck[i];deck[i]=deck[j];deck[j]=swap;
            backs[i]=new TempleModel.Card(deck[i],rng.nextBoolean());
        }
        return backs;
    }
    /** Primary display wording only. Complete raw result stays intact for the isolated
     * optional review; precision assumptions remain available in the information panel. */
    private static String chartDisplay(String raw){
        return compact(raw)
            .replace("游戏寄语：把日主当作一个自我观察主题，记录今天你最擅长的一件小事。","小龙寄语：记下今天得心应手的一件小事。")
            .replace("月亮（近似）","月亮")
            .replace("象征关键词：","星语：")
            .replace("这只是一份星座小卡：今天给自己一个很小的","小龙寄语：今天给自己一个小小的")
            .replace("按本盘示例推至 ","本盘所临 ");
    }
    private Result calculate(){
        if(mode==0){
            TempleModel.Moment now=clock.now();Random daily=new Random(now.jdn()*37L+dailyTopic*133L);
            int id=daily.nextInt(ActivityResult.dailyHintCount(dailyTopic));
            String raw="今日主题 · "+ActivityResult.dailyTopic(dailyTopic)+"\n"+ActivityResult.dailyHint(dailyTopic,id)+"\n（每天同主题一张固定灵感笺）";
            return new Result("daily",raw,compact(raw),ActivityResult.templeDaily(dailyTopic,id),null,null,null);
        }
        if(mode==1){
            TempleModel.Slip slip=TempleModel.drawSlip(rng);String raw=slip.format();
            return new Result("slip",raw,compact(raw),ActivityResult.temple("slip","completed",slip.id+1),null,null,slip);
        }
        if(mode==2||mode==3){
            String method=METHODS[mode],raw=mode==2?TempleModel.bazi(moment):TempleModel.astrology(moment);
            return new Result(method,raw,chartDisplay(raw),ActivityResult.temple(method,"completed"),null,null,null);
        }
        if(mode==4){
            TempleModel.Qimen q=TempleModel.qimen(moment);
            String heading=q.heading()+"\n"+q.summary();StringBuilder raw=new StringBuilder(heading);
            int[][] luo={{4,9,2},{3,5,7},{8,1,6}};
            for(int[] row:luo)for(int cell:row)raw.append("\n").append(q.cell(cell));
            return new Result("qimen",raw.toString(),chartDisplay(heading),ActivityResult.temple("qimen","completed"),q,null,null);
        }
        TempleModel.Card[] cards={hiddenCards[picked[0]],hiddenCards[picked[1]],hiddenCards[picked[2]]};
        String[] positions={"回顾","当下","下一步"},symbols=new String[3];StringBuilder raw=new StringBuilder();
        for(int i=0;i<3;i++){
            TempleModel.Card card=cards[i];symbols[i]=card.name()+(card.reversed?"逆位":"正位");
            raw.append(positions[i]).append(" · ").append(card.name()).append("（").append(card.reversed?"逆":"正").append("位）\n").append(card.meaning(i)).append("\n\n");
        }
        return new Result("tarot",raw.toString(),raw.toString().trim(),ActivityResult.templeSymbols("tarot","completed",symbols),null,cards,null);
    }
}

