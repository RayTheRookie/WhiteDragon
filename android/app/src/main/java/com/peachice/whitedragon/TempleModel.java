package com.peachice.whitedragon;

import java.util.Calendar;
import java.util.GregorianCalendar;
import java.util.Locale;
import java.util.Random;
import java.util.TimeZone;

/** Cultural calendar and symbolic games, not predictions. No birth data is stored or sent. */
final class TempleModel {
    private static final String[] STEM={"甲","乙","丙","丁","戊","己","庚","辛","壬","癸"};
    private static final String[] BRANCH={"子","丑","寅","卯","辰","巳","午","未","申","酉","戌","亥"};
    private static final String[] ANIMAL={"鼠","牛","虎","兔","龙","蛇","马","羊","猴","鸡","狗","猪"};
    private static final String[] TERMS={"春分","清明","谷雨","立夏","小满","芒种","夏至","小暑","大暑","立秋","处暑","白露","秋分","寒露","霜降","立冬","小雪","大雪","冬至","小寒","大寒","立春","雨水","惊蛰"};
    private static int mod(int a,int b){int r=a%b;return r<0?r+b:r;}
    private static double norm(double a){double r=a%360;return r<0?r+360:r;}
    private static double sin(double d){return Math.sin(Math.toRadians(d));}
    static final class Moment {
        final int year,month,day,hour,minute;
        Moment(int y,int m,int d,int h,int min){
            year=Math.max(1900,Math.min(2099,y));month=Math.max(1,Math.min(12,m));day=Math.max(1,Math.min(days(year,month),d));hour=mod(h,24);minute=mod(min,60);
        }
        Moment shift(int field,int amount){
            switch(field){
                case 0:return new Moment(year+amount,month,day,hour,minute);
                case 1:return new Moment(year,month+amount,day,hour,minute);
                case 2:return new Moment(year,month,day+amount,hour,minute);
                case 3:return new Moment(year,month,day,hour+amount,minute);
                default:return new Moment(year,month,day,hour,minute+amount);
            }
        }
        static int days(int y,int m){if(m==2)return y%4==0&&(y%100!=0||y%400==0)?29:28;return m==4||m==6||m==9||m==11?30:31;}
        static Moment now(){Calendar c=new GregorianCalendar(TimeZone.getTimeZone("GMT+08:00"));return new Moment(c.get(Calendar.YEAR),1+c.get(Calendar.MONTH),c.get(Calendar.DAY_OF_MONTH),c.get(Calendar.HOUR_OF_DAY),c.get(Calendar.MINUTE));}
        String format(){return String.format(Locale.ROOT,"%04d-%02d-%02d %02d:%02d (UTC+8)",year,month,day,hour,minute);}
        int jdn(){int a=(14-month)/12,y=year+4800-a,m=month+12*a-3;return day+(153*m+2)/5+365*y+y/4-y/100+y/400-32045;}
        double julian(){return jdn()-.5+(hour-8+minute/60.0)/24;}
    }
    /** Approximate apparent solar longitude, accurate sufficiently for ordinary sign/term illustrations, not boundary minute certification. */
    static double sunLongitude(Moment m){
        double t=(m.julian()-2451545)/36525.0;
        double L=norm(280.46646+36000.76983*t+.0003032*t*t);
        double M=norm(357.52911+35999.05029*t-.0001537*t*t);
        double C=(1.914602-.004817*t-.000014*t*t)*sin(M)+(.019993-.000101*t)*sin(2*M)+.000289*sin(3*M);
        return norm(L+C-.00569-.00478*sin(125.04-1934.136*t));
    }
    static double moonLongitude(Moment m){
        double d=m.julian()-2451545;
        double l=norm(218.316+13.176396*d),M=norm(134.963+13.064993*d),s=norm(357.529+.98560028*d);
        double D=norm(297.850+12.190749*d),F=norm(93.272+13.229350*d);
        return norm(l+6.289*sin(M)+1.274*sin(2*D-M)+.658*sin(2*D)+.214*sin(2*M)-.186*sin(s)-.114*sin(2*F));
    }
    static final class Pillars{
        final int year,monthStem,monthBranch,day,hour;
        final double solar;
        Pillars(int y,int ms,int mb,int d,int h,double s){year=y;monthStem=ms;monthBranch=mb;day=d;hour=h;solar=s;}
        String format(){return "年柱 "+pillar(year)+"  ·  月柱 "+STEM[monthStem]+BRANCH[monthBranch]+"\n日柱 "+pillar(day)+"  ·  时柱 "+pillar(hour);}
    }
    static String pillar(int i){return STEM[mod(i,10)]+BRANCH[mod(i,12)];}
    static Pillars pillars(Moment m){
        double solar=sunLongitude(m);
        int sy=m.year;if(m.month<=2&&solar>=270&&solar<315)sy--;
        int y=mod(sy-4,60);
        int lunarMonth=(int)(norm(solar-315)/30); // 寅月 from 立春
        int ms=mod((y%10%5)*2+2+lunarMonth,10),mb=mod(2+lunarMonth,12);
        int day=mod(m.jdn()+49,60); // Gregorian civil-date, midnight day rollover
        int hourBranch=(m.hour+1)/2%12;
        int hstem=mod((day%10%5)*2+hourBranch,10);
        int hour=0;while(hour%10!=hstem||hour%12!=hourBranch)hour++;
        return new Pillars(y,ms,mb,day,hour,solar);
    }
    static String bazi(Moment m){
        Pillars p=pillars(m);
        String[] elem={"木","木","火","火","土","土","金","金","水","水"};
        return p.format()+"\n生肖（按立春）"+ANIMAL[p.year%12]+" · 日主 "+STEM[p.day%10]+elem[p.day%10]+" · 节气 "+TERMS[(int)(p.solar/15)]+"\n"+
                "游戏寄语：把日主当作一个自我观察主题，记录今天你最擅长的一件小事。\n"+
                "依据近似太阳黄经定立春与节月，UTC+8、午夜换日，不含真太阳时、藏干喜忌和大运。节气交界前后需专业历书核对。";
    }
    private static final String[] SIGNS={"白羊","金牛","双子","巨蟹","狮子","处女","天秤","天蝎","射手","摩羯","水瓶","双鱼"};
    private static final String[] ELEMENT={"火","土","风","水"},MODE={"开创","固定","变动"};
    private static final String[] STAR_PROMPTS={"尝试","稳定","交流","照顾","表达","整理","平衡","探索","学习","执行","创新","想象"};
    static int sunSign(Moment m){return (int)(sunLongitude(m)/30);}
    static String astrology(Moment m){
        int sun=sunSign(m),moon=(int)(moonLongitude(m)/30);
        return "太阳 "+SIGNS[sun]+"座 · "+ELEMENT[sun%4]+"象 / "+MODE[sun%3]+"\n月亮（近似）"+SIGNS[moon]+"座\n"+
                "象征关键词："+STAR_PROMPTS[sun]+"、"+STAR_PROMPTS[moon]+"。\n这只是一份星座小卡：今天给自己一个很小的"+STAR_PROMPTS[sun]+"任务。\n"+
                "按近似太阳／月球黄经分十二黄道星座，固定 UTC+8；未输入地理位置，不计算上升、宫位或精密星盘，临界日期可能误差。";
    }
    // 时家拆补教学盘：按节气、日符头三元取局；列地盘、本位星门和值符/值使。
    private static final int[][] JU={
        {3,9,6},{4,1,7},{5,2,8},{4,1,7},{5,2,8},{6,3,9},
        {9,3,6},{8,2,5},{7,1,4},{2,5,8},{1,4,7},{9,3,6},
        {7,1,4},{6,9,3},{5,8,2},{6,9,3},{5,8,2},{4,7,1},
        {1,7,4},{2,8,5},{3,9,6},{8,5,2},{9,6,3},{1,7,4}};
    private static final String[] EARTH={"戊","己","庚","辛","壬","癸","丁","丙","乙"};
    private static final String[] STAR={"","天蓬","天芮","天冲","天辅","天禽","天心","天柱","天任","天英"};
    private static final String[] DOOR={"","休","死","伤","杜","中","开","惊","生","景"};
    private static final String[] PALACE={"","坎","坤","震","巽","中","乾","兑","艮","离"};
    static final class Qimen{
        final int term,yuan,ju,chiefPalace,doorPalace;
        final boolean yang;
        final String[] earth;
        Qimen(int term,int yuan,int ju,boolean yang,String[] earth,int chief,int door){this.term=term;this.yuan=yuan;this.ju=ju;this.yang=yang;this.earth=earth;chiefPalace=chief;doorPalace=door;}
        String heading(){return TERMS[term]+"  ·  "+(yang?"阳遁":"阴遁")+ju+"局  ·  "+new String[]{"上元","中元","下元"}[yuan];}
        String cell(int p){return PALACE[p]+p+"  "+earth[p]+"\n"+STAR[p]+" · "+DOOR[p]+"门";}
        String summary(){return "旬首所临本位值符："+STAR[chiefPalace]+"；值使："+DOOR[chiefPalace==5?2:chiefPalace]+"门，按本盘示例推至 "+PALACE[doorPalace]+doorPalace+"。\n本盘为时家奇门拆补法教学简盘：展示节气、阴阳遁、三元局数、地盘奇仪及本位星门，不含完整天盘、神盘及实占规则，不能用于真实预测。";}
    }
    static Qimen qimen(Moment m){
        Pillars p=pillars(m);int term=(int)(p.solar/15);boolean yang=p.solar>=270||p.solar<90;
        int chiefDay=mod(p.day-p.day%5,60),branch=chiefDay%12;
        int yuan=branch%3==0?0:branch%3==2?1:2; // 子卯午酉 / 寅巳申亥 / 丑辰未戌
        int ju=JU[term][yuan];String[] earth=new String[10];
        for(int i=0;i<9;i++)earth[1+mod(ju-1+(yang?i:-i),9)]=EARTH[i];
        String xunStem=EARTH[p.hour/10];int chief=1;while(chief<9&&!xunStem.equals(earth[chief]))chief++;
        int door=1+mod(chief-1+(yang?p.hour%10:-p.hour%10),9);if(door==5)door=2;
        return new Qimen(term,yuan,ju,yang,earth,chief,door);
    }
    private static final String[][] SLIPS={
        {"上吉","云开月明","今日适合专心一件小事，不必追赶所有计划。"},
        {"中吉","风过竹林","学一点新东西，保持轻松，不懂就问。"},
        {"平签","鱼游静水","先观察，再做选择；留一点休息时间。"},
        {"上吉","星火相逢","试试把一个创意写成三句话。"},
        {"小吉","竹影摇窗","把桌面清理干净，给思绪留白。"},
        {"平签","微雨洗尘","适合整理旧事项，不急着新增任务。"},
        {"中吉","桂香入袖","和朋友聊一个有趣的发现。"},
        {"小吉","行舟缓水","按自己的节奏前进，不必与别人比较。"},
        {"平签","石上清泉","喝杯水、休息一下，再想下一步。"},
        {"上吉","灯暖庭前","做一件温暖的小事，给今天增加一点快乐。"},
        {"中吉","新芽破土","一次小尝试比完美计划更有趣。"},
        {"平签","山藏云间","看不清的事情先放一放，收集更多信息。"},
        {"小吉","雨落荷叶","把复杂问题拆成一个可执行的问题。"},
        {"上吉","晨鸟轻歌","完成手边工作，再给自己安排一点奖励。"},
        {"中吉","泉鸣松下","适合同自己聊一聊，记下最近的收获。"},
        {"平签","晚霞归林","今天留给自己一些安静的空间。"}
    };
    static final class Slip {
        final int id;final String rating,title,advice;
        Slip(int id){this.id=id;String[] s=SLIPS[id];rating=s[0];title=s[1];advice=s[2];}
        String format(){return "第 "+(id+1)+" 签 · "+rating+"\n「"+title+"」\n"+advice+"\n签文仅作文化娱乐与自我反思。";}
    }
    static Slip drawSlip(Random r){return new Slip(r.nextInt(SLIPS.length));}
    static String slip(Random r){return drawSlip(r).format();}
    private static final String[] MAJOR={"愚人","魔术师","女祭司","皇后","皇帝","教皇","恋人","战车","力量","隐者","命运之轮","正义","倒吊人","死神","节制","恶魔","高塔","星星","月亮","太阳","审判","世界"};
    private static final String[] MAJOR_THEME={"启程","机会","直觉","丰盈","秩序","学习","选择","方向","耐心","独处","变化","衡量","换位","结束旧习惯","节奏","限制","重新整理","希望","探索不确定","喜悦","回顾","完成"};
    private static final String[] SUIT={"权杖","圣杯","宝剑","星币"},SUIT_THEME={"行动","情绪","思考","实践"};
    private static final String[] RANK={"王牌","二","三","四","五","六","七","八","九","十","侍从","骑士","王后","国王"};
    private static final String[] RANK_THEME={"开始","协调","成长","稳定","调整","互助","坚持","进展","成果","完成","好奇","执行","照料","担当"};
    static final class Card{
        final int id;final boolean reversed;
        Card(int id,boolean reversed){this.id=id;this.reversed=reversed;}
        String name(){if(id<22)return MAJOR[id];int k=id-22;return SUIT[k/14]+RANK[k%14];}
        String theme(){if(id<22)return MAJOR_THEME[id];int k=id-22;return SUIT_THEME[k/14]+"·"+RANK_THEME[k%14];}
        String meaning(){return meaning(2);}
        String meaning(int position){return TarotReading.line(id,reversed,position);}
    }
    static Card[] tarot(Random r){
        int[] deck=new int[78];for(int i=0;i<78;i++)deck[i]=i;Card[] cards=new Card[3];
        for(int i=0;i<3;i++){int j=i+r.nextInt(78-i),t=deck[i];deck[i]=deck[j];deck[j]=t;cards[i]=new Card(deck[i],r.nextBoolean());}
        return cards;
    }
}
