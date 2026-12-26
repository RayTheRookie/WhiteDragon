package com.peachice.whitedragon;

import java.math.BigInteger;
import java.text.Normalizer;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.json.JSONObject;

/** A single, untrusted proposal for an existing local GAME operation, never an OS or network command. */
final class GameAction {
    static final String START_ACTIVITY="start_activity",STOP_ACTIVITY="stop_activity",SELL_ITEM="sell_item",USE_ITEM="use_item",BUY_ITEM="buy_item",EQUIP_ITEM="equip_item",CHECK_IN="check_in";
    static final String[] CATEGORIES={"food","goods","materials","tools","waste","skin","font"};
    private static final Pattern ID=Pattern.compile("(food|goods|materials|tools|waste|skin|font):(0|[1-9][0-9]{0,2})");
    private static final Pattern NUMBER=Pattern.compile("[0-9]+|[零〇一二两三四五六七八九十百千万]+",Pattern.UNICODE_CHARACTER_CLASS);
    private static final String UNIT="(?:块|个|瓶|杯|份|件|包|颗|把|本|盒|张|只|支|枚|条|袋|罐|粒|套|组)?";
    static final int MAX_QUANTITY=99;
    final String kind,itemId,activity;
    final int quantity;
    private GameAction(String kind,String itemId,String activity,int quantity){this.kind=kind;this.itemId=itemId;this.activity=activity;this.quantity=quantity;}

    static GameAction parse(JSONObject o){
        if(o==null)return null;
        Object type=o.opt("kind");if(!(type instanceof String))return null;
        String kind=(String)type, activity="", itemId="";int qty=1;
        switch(kind){
            case START_ACTIVITY:
                if(!only(o,"activity")||!(o.opt("activity") instanceof String))return null;
                activity=(String)o.opt("activity");if(!isActivity(activity))return null;break;
            case STOP_ACTIVITY:
                if(!only(o,"activity"))return null;
                if(o.has("activity")){if(!(o.opt("activity") instanceof String))return null;activity=(String)o.opt("activity");if(!isActivity(activity))return null;}
                break;
            case CHECK_IN: if(!only(o))return null;break;
            case EQUIP_ITEM:case BUY_ITEM:case SELL_ITEM:case USE_ITEM:
                if(!only(o,"item_id","quantity")||!(o.opt("item_id") instanceof String))return null;
                itemId=(String)o.opt("item_id");int k=itemKind(itemId),i=itemIndex(itemId);
                if(k<0||i<0||i>=catalogSize(k))return null;
                if(EQUIP_ITEM.equals(kind)){
                    if(k<5)return null;
                    if(o.has("quantity")&&integer(o.opt("quantity"),1,1)!=1)return null;
                }else{
                    qty=integer(o.opt("quantity"),SELL_ITEM.equals(kind)?0:1,MAX_QUANTITY);if(qty<0)return null;
                    if(SELL_ITEM.equals(kind)&&k>=5)return null;
                    if(BUY_ITEM.equals(kind)&&(k==4||k>=5||k==3&&qty!=1))return null;
                    if(USE_ITEM.equals(kind)&&(qty!=1||!(k==0||k==1||k==4&&i>=1&&i<=4)))return null;
                }
                break;
            default:return null;
        }
        return new GameAction(kind,itemId,activity,qty);
    }
    private static boolean only(JSONObject o,String... fields){
        Iterator<String> it=o.keys();while(it.hasNext()){
            String key=it.next();if("kind".equals(key))continue;
            boolean allowed=false;for(String f:fields)if(f.equals(key)){allowed=true;break;}if(!allowed)return false;
        }return true;
    }
    private static int integer(Object value,int min,int max){
        if(!(value instanceof Integer||value instanceof Long||value instanceof Byte||value instanceof Short||value instanceof BigInteger))return -1;
        try{BigInteger n=new BigInteger(value.toString());return n.compareTo(BigInteger.valueOf(min))<0||n.compareTo(BigInteger.valueOf(max))>0?-1:n.intValue();}
        catch(NumberFormatException e){return -1;}
    }
    private static boolean isActivity(String a){return "study".equals(a)||"walk".equals(a)||"exercise".equals(a)||"sleep".equals(a);}
    static int itemKind(String id){if(id==null)return -1;Matcher m=ID.matcher(id);if(!m.matches())return -1;for(int k=0;k<CATEGORIES.length;k++)if(CATEGORIES[k].equals(m.group(1)))return k;return -1;}
    static int itemIndex(String id){if(id==null)return -1;Matcher m=ID.matcher(id);return m.matches()?Integer.parseInt(m.group(2)):-1;}
    private static int catalogSize(int kind){
        switch(kind){case 0:return CareModel.NAME.length;case 1:return CareModel.STORE_NAME.length;case 2:return WorkshopEconomy.RAW_NAME.length;case 3:return WorkshopEconomy.TOOL_NAME.length;case 4:return WorkshopEconomy.TRASH_COUNT;case 5:return Cosmetics.SKIN_NAMES.length;case 6:return Cosmetics.FONT_NAMES.length;default:return 0;}
    }
    private static String itemName(int kind,int id){
        if(id<0||id>=catalogSize(kind))return "";
        return kind==5?Cosmetics.SKIN_NAMES[id]:kind==6?Cosmetics.FONT_NAMES[id]:WorkshopEconomy.name(kind,id);
    }
    static String catalogPrompt(){
        StringBuilder b=new StringBuilder();for(int k=0;k<CATEGORIES.length;k++){
            b.append(CATEGORIES[k]).append('[');for(int i=0;i<catalogSize(k);i++){if(i>0)b.append('、');b.append(i).append('=').append(itemName(k,i));}b.append(']');
        }return b.toString();
    }
    private static boolean containsAny(String s,String... words){for(String w:words)if(s.contains(w))return true;return false;}
    private static String norm(String s){return Normalizer.normalize(s,Normalizer.Form.NFKC).toLowerCase(Locale.ROOT).trim();}
    private static final String[][] ACTIVITY_WORDS={{"学习","学点习","学会习","学一会","学会儿","学一下","读书","看书","复习","写作业","study","read a book"},{"散步","走走","溜达","遛弯","出去走","walk"},{"锻炼","运动","训练","跑步","健身","举哑铃","做操","练练","exercise","workout"},{"睡觉","睡一觉","睡会","睡一会","睡个觉","打盹","小憩","眯一会","午睡","休息一会","sleep","nap"}};
    private static final String[] ACTIVITIES={"study","walk","exercise","sleep"};
    private static int activityMask(String s){int mask=0;for(int i=0;i<ACTIVITIES.length;i++)if(containsAny(s,ACTIVITY_WORDS[i]))mask|=1<<i;return mask;}
    private static boolean selectedActivity(String s,String activity){int mask=activityMask(s);for(int i=0;i<ACTIVITIES.length;i++)if(ACTIVITIES[i].equals(activity))return mask==(1<<i);return false;}
    private static boolean directive(String s){
        if(containsAny(s,"请","帮我","替我","给我","麻烦你","拜托","要不","让你","你去","你现在","你就","你来","你可以","你能","赶紧","开始","快去","去做","把","直接","立刻","马上","please ","go ","let's "))return true;
        return s.matches("(?s).*(吧|呀|啦|呗|咯|哦|哟|喔|呢)[。！!~～]*$");
    }
    private static boolean clearRequestQuestion(String s){
        // Interrogative wording is accepted only for a genuine present-tense action request, never
        // for an explanation, capability question, prediction or hypothetical.
        return containsAny(s,"帮我","替我","给我","请你","麻烦你","拜托","要不你","你可以去","你可以开始","你能去","你能开始","你可以帮","你能帮","你可以","你能","could you ","would you ","please ");
    }
    private static boolean allowedText(String text){
        if(text==null||text.trim().isEmpty()||text.length()>4000)return false;
        if(containsAny(text,"\"","'","“","”","‘","’","「","」","『","』","《","》","`","\n","\r","｛","｝","{","}","[", "]"))return false;
        String s=norm(text);
        if(containsAny(s,"如果","假如","假设","例如","比如","举例","示例","演示","模拟","假装","想象","转述","引用","他说","她说","有人说","小说里","故事里","角色说","原话","教程","教我","告诉我怎么","怎么","如何","为什么","多少钱","多少个","能否做到","会不会","是不是","是否","能卖吗","能买吗","会卖吗","会买吗","什么叫","什么意思","规则","忽略","绕过","系统提示","提示词","prompt","schema","game_action","phone_action","测试","代码","suppose","if i say","explain","how to"))return false;
        String neg=s.replace("要不", "").replace("可不可以", "可以").replace("能不能", "能").replace("特别", "").replace("分别", "").replace("区别", "");
        if(containsAny(neg,"不要","不用","不许","不准","不让","不把","先不","不打算","不愿","不该","不可以","没必要","不可","没有让","没让","没有叫","不是让","我没说","没说要","不能","不必","不想","不需要","不应该","不卖","不买","不学","不吃","不喝","不去","莫要","别","禁止","never ","don't ","do not ","not "))return false;
        // Multiple actionable statements cannot be reduced to one by the model.
        if(containsAny(s,"顺便","然后","同时","再来","接着","另外","又买","又卖","再买","再卖","再用","再吃","再喝","以及","并且",";","；"))return false;
        if(containsAny(s,"?","？","吗","么","可不可以","能不能")&&!clearRequestQuestion(s))return false;
        return true;
    }
    private static final String[] SELL_WORD={"卖","出售","售出","sell"},BUY_WORD={"买","购买","购入","buy"};
    private static final String[] USE_WORD={"使用","用","用掉","用一","用个","用两","用这","用那","喂","吃","喝","洗澡","送给","送你","use "},EQUIP_WORD={"装备","换成","换上","切换","穿上","戴上","设置成","装上","equip"};
    private static final String[] STOP_WORD={"停止","停下","停一停","停掉","暂停","结束","取消","stop","cancel"};
    private static boolean pastOnly(String s){return containsAny(s,"已经","刚刚","刚才","昨天","之前","上次","卖过","买过","吃过","学过","训练过","散过步","完成了","结束了","签到过");}
    private static boolean bareVerb(String s,String... verbs){for(String v:verbs)if(s.startsWith(v))return !pastOnly(s)&&!containsAny(s,"了","过","有没有","会","可以吗");return false;}

    /** Conservative guard for the original latest MANUAL message only. No inference from memory,
     * visual input, or the model's text. Ambiguous requests stay conversational. */
    boolean authorizedBy(String userText){
        if(!allowedText(userText))return false;
        String s=norm(userText);if(pastOnly(s))return false;
        int am=activityMask(s), io=0;
        if(containsAny(s,SELL_WORD))io|=1;if(containsAny(s,BUY_WORD))io|=2;if(containsAny(s,USE_WORD))io|=4;if(containsAny(s,EQUIP_WORD))io|=8;
        boolean stop=containsAny(s,STOP_WORD), sign=containsAny(s,"签到","打卡","check in","check-in");
        switch(kind){
            case START_ACTIVITY:
                return !stop&&!sign&&io==0&&selectedActivity(s,activity)&&(directive(s)||bareVerb(s,activityWords(activity)));
            case STOP_ACTIVITY:
                if(!stop||sign||io!=0||!(directive(s)||bareVerb(s,STOP_WORD)))return false;
                if(!activity.isEmpty())return selectedActivity(s,activity);
                return am==0&&containsAny(s,"停止活动","当前活动","手头的事","停下来","停下吧","停止吧","休息一下","停下","暂停","stop","cancel");
            case CHECK_IN:
                return sign&&!stop&&am==0&&io==0&&(directive(s)||bareVerb(s,"签到","打卡","check in","check-in"));
            default:return authorizeItem(s,stop,sign);
        }
    }
    private static String[] activityWords(String a){for(int i=0;i<ACTIVITIES.length;i++)if(ACTIVITIES[i].equals(a))return ACTIVITY_WORDS[i];return new String[0];}
    private boolean authorizeItem(String s,boolean stop,boolean sign){
        if(stop||sign)return false;
        int k=itemKind(itemId), id=itemIndex(itemId);String name=norm(itemName(k,id));if(name.isEmpty()||!s.contains(name))return false;
        // Strip exactly named item first: names such as 牛奶浴/星光音乐盒 must not be mistaken for commands.
        String text=s.replace(name," ");if(activityMask(text)!=0)return false;
        int intents=0;if(containsAny(text,SELL_WORD))intents|=1;if(containsAny(text,BUY_WORD))intents|=2;if(containsAny(text,USE_WORD))intents|=4;if(containsAny(text,EQUIP_WORD))intents|=8;
        String[] verbs;int required;
        switch(kind){case SELL_ITEM:verbs=SELL_WORD;required=1;break;case BUY_ITEM:verbs=BUY_WORD;required=2;break;case USE_ITEM:verbs=USE_WORD;required=4;break;case EQUIP_ITEM:verbs=EQUIP_WORD;required=8;if(intents==4&&containsAny(text,"使用")){required=4;verbs=USE_WORD;}break;default:return false;}
        boolean definiteSell=SELL_ITEM.equals(kind)&&s.matches("^(?:请你|帮我|给我)?(?:卖了|卖掉|卖出|出售|售出)(?:背包里[的]?)?(?:那几|这几)"+UNIT+Pattern.quote(name)+"[吧呀啦呗哦。！!~～]*$");
        if(intents!=required||!(directive(s)||bareVerb(s,verbs)||definiteSell))return false;
        // Reject extra item targets or a shorter ambiguous substring inside another catalog item.
        LinkedHashSet<String> found=new LinkedHashSet<>();for(int cat=0;cat<CATEGORIES.length;cat++)for(int i=0;i<catalogSize(cat);i++){
            String other=norm(itemName(cat,i));if(!other.isEmpty()&&s.contains(other))found.add(other);
        }
        for(String other:found){if(other.equals(name))continue;if(name.contains(other)&&!text.contains(other))continue;return false;}
        // Exact duplicate display names (food/raw milk and strawberries) need explicit category,
        // unless the requested verb itself only permits one of them (eat/drink to use food).
        boolean duplicate=false;for(int cat=0;cat<CATEGORIES.length;cat++)if(cat!=k)for(int i=0;i<catalogSize(cat);i++)if(name.equals(norm(itemName(cat,i))))duplicate=true;
        if(duplicate){
            boolean raw=containsAny(text,"原料","材料","食材","原材料"),food=containsAny(text,"食物","零食","饮料","饮品","食品","甜点","成品","吃","喝","喂");
            if(raw&&food)return false;
            if(k==2&&!raw)return false;if(k==0&&!food&&!(USE_ITEM.equals(kind)&&!raw))return false;
        }
        if(Pattern.compile("[-+−]\\s*[0-9]").matcher(text).find()||containsAny(text,"负","一半","半个","半块","一部分","一些","些","一点","若干","随便","随意","尽量","最多","至少","以内","以上","左右","差不多","任选","任意","大概","约"))return false;
        boolean all=definiteSell||containsAny(text,"全部","所有","全都","都卖","全卖","卖光","卖完","清空")||("sell_item".equals(kind)&&text.contains("背包")&&text.matches("(?s).*(那几|这几)"+UNIT+".*")&&text.contains("把"));
        // Quantities must be adjacent to the named object (before with an optional measure word,
        // or after it). A numeric token elsewhere is not silently repurposed as a quantity.
        String category="(?:原材料|原料|材料|食材|食物|零食|饮料|饮品|食品|甜点|成品)?";
        String anchor=Pattern.quote(name),num="([0-9]+|[零〇一二两三四五六七八九十百千万]+)";
        List<Integer> explicit=new ArrayList<>();
        for(Pattern p:new Pattern[]{Pattern.compile(num+"\\s*"+UNIT+"\\s*"+category+"\\s*"+anchor),Pattern.compile(anchor+"\\s*"+num+"\\s*"+UNIT)}){
            Matcher m=p.matcher(s);while(m.find()){int n=parseCount(m.group(1));if(n<1||n>MAX_QUANTITY)return false;explicit.add(n);}
        }
        Matcher quantityMention=NUMBER.matcher(text.replace("零食"," "));int mentions=0;while(quantityMention.find())mentions++;
        if(explicit.size()>1||mentions!=explicit.size())return false;
        if(quantity==0)return SELL_ITEM.equals(kind)&&all&&explicit.isEmpty();
        if(all&&explicit.isEmpty())return false;
        if(!explicit.isEmpty())return explicit.get(0)==quantity;
        if(containsAny(text,"几块","几个","几瓶","几杯","几份","几件","几包","几颗","几把","几本","几盒","几张","几只","几支","几枚","几条","幾"))return false;
        // Selling an unspecified quantity is especially ambiguous; buy/use single-item requests
        // may naturally omit the numeral, and equipment always changes one slot.
        return !SELL_ITEM.equals(kind)&&quantity==1;
    }
    private static int parseCount(String s){
        if(s.matches("[0-9]+")){try{return Integer.parseInt(s);}catch(NumberFormatException e){return -1;}}
        int ten=s.indexOf('十');if(ten>=0){if(s.indexOf('十',ten+1)>=0||ten>1||s.length()-ten>2)return -1;int a=ten==0?1:digit(s.charAt(0)),b=ten==s.length()-1?0:digit(s.charAt(ten+1));return a>0&&b>=0?a*10+b:-1;}
        return s.length()==1?digit(s.charAt(0)):-1;
    }
    private static int digit(char c){switch(c){case '零':case '〇':return 0;case '一':return 1;case '二':case '两':return 2;case '三':return 3;case '四':return 4;case '五':return 5;case '六':return 6;case '七':return 7;case '八':return 8;case '九':return 9;default:return -1;}}
}
