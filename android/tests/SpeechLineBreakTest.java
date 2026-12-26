package com.peachice.whitedragon;
import java.util.List;
import java.util.Arrays;

public final class SpeechLineBreakTest {
    private static void check(boolean yes,String message){if(!yes)throw new AssertionError(message);}
    private static float units(String s){int n=0;for(int i=0;i<s.length();i=SpeechLineBreak.nextCluster(s,i))n++;return n;}
    private static List<String> fit(String text,int width){
        List<String> rows=SpeechLineBreak.lines(text,width,SpeechLineBreakTest::units);
        check(String.join("",rows).equals(text.replace("\r","").replace("\n","")),"all glyphs preserved: "+rows);
        for(String row:rows){check(units(row)<=width,"width exceeded: "+rows);}
        return rows;
    }
    public static void main(String[] args){
        String sample="嗨，今天也很开心呀！";
        List<String> rows=fit(sample,9);
        check(rows.size()==2&&rows.get(1).length()>1&&!rows.get(1).startsWith("！"),"no orphan punctuation at width nine: "+rows);
        for(int width=4;width<=12;width++){
            List<String> cjk=fit("爸爸，今天也很开心呀！「小龙」会认真读书。",width);
            for(String row:cjk){
                check(!row.startsWith("，")&&!row.startsWith("！")&&!row.startsWith("」")&&!row.startsWith("。"),"closing punctuation stays with text: "+cjk);
                check(!row.endsWith("「"),"opening punctuation stays with next glyph: "+cjk);
            }
            List<String> continuous=fit("真的吗？！哈哈……一起走！",width);
            for(String row:continuous)check(!row.startsWith("？")&&!row.startsWith("！")&&!row.startsWith("…"),"paired punctuation stays together: "+continuous);
        }
        List<String> latin=fit("小龙 Alpha Beta 中文",8);check(latin.stream().anyMatch(s->s.contains("Alpha"))&&latin.stream().anyMatch(s->s.contains("Beta")),"Latin words intact: "+latin);
        String emoji="👨‍👩‍👧‍👦👍🏽🇨🇳á1️⃣";
        List<String> clusters=fit(emoji,1);check(clusters.equals(Arrays.asList("👨‍👩‍👧‍👦","👍🏽","🇨🇳","á","1️⃣")),"emoji, flag, combining, keycap stay intact: "+clusters);
        check(SpeechLineBreak.lines("第一行\n\n第二行\n",20,SpeechLineBreakTest::units).equals(Arrays.asList("第一行","","第二行","")),"manual and trailing line breaks retained");
        check(SpeechLineBreak.lines("A\r\nB\rC",20,SpeechLineBreakTest::units).equals(Arrays.asList("A","B","C")),"CRLF retained as one line break");
        check(fit("！？？！！",1).size()==5,"extremely narrow punctuation-only text never lost");
        CasinoSpeechLayout scene=new CasinoSpeechLayout(sample,9,1,1,SpeechLineBreakTest::units,0,0);
        check(Arrays.equals(scene.lines,rows.toArray(new String[0])),"scene uses same wrapping");
        check(SpeechLineBreak.truncate("x👨‍👩‍👧‍👦y",4).equals("x…"),"truncation never breaks joined emoji");
        check(SpeechLineBreak.dropLastCluster("x👍🏽").equals("x"),"scene ellipsis removes the entire grapheme");
        // Phone layout regression: the exact proportional padding must enter the
        // child measure pass (not the initial 40dp estimate). Exercise practical
        // preview widths and Android display/font scales, including narrow phones.
        int layouts=0;
        for(float density:new float[]{1,1.25f,1.5f,2,2.625f,2.75f,3,3.5f,4})
            for(float fontScale:new float[]{.85f,1,1.15f,1.3f,1.5f,2})
                for(int widthDp:new int[]{180,200,220,260,300,330})for(int skin:new int[]{1,3,4,5}){
                    int full=Math.round(widthDp*density),outer=Math.round(14*density);
                    int inset=SpeechBubbleGeometry.inset(full,outer,SpeechBubbleGeometry.x(skin));
                    int content=SpeechBubbleGeometry.contentWidth(full,inset,inset);
                    float glyph=15*density*fontScale;
                    List<String> measured=SpeechLineBreak.lines(sample,content,t->units(t)*glyph);
                    check(String.join("",measured).equals(sample),"same original displayed at scale");
                    for(String line:measured)check(units(line)*glyph<=content+.001f||units(line)==1,"no measured line crops at final phone width");
                    layouts++;
                }
        check(layouts==1296,"full Android density/font-scale geometry matrix");
        SpeechWrapCache cache=new SpeechWrapCache();Object face=new Object(),locale=new Object();
        final int[] measurements={0};
        SpeechLineBreak.Width widthOf=t->{measurements[0]++;return units(t);};
        String raw="嗨，今天也很开心呀！\n\n第二段";
        String cached=cache.display(raw,9,face,15,1,0,0,false,null,null,locale,widthOf);
        int evaluated=measurements[0];check(evaluated>0,"first cache call wraps");
        for(int i=0;i<100;i++)check(cache.display(new String(raw),9,face,15,1,0,0,false,null,null,locale,widthOf).equals(cached),"cached output including manual breaks");
        check(measurements[0]==evaluated,"identical repeated measures do no extra width calculation");
        cache.display(raw,8,face,15,1,0,0,false,null,null,locale,widthOf);check(measurements[0]>evaluated,"width changes invalidate");evaluated=measurements[0];
        cache.display(raw,8,new Object(),15,1,0,0,false,null,null,locale,widthOf);check(measurements[0]>evaluated,"face identity changes invalidate");evaluated=measurements[0];
        cache.display(raw,8,face,18,1,0,0,false,null,null,locale,widthOf);check(measurements[0]>evaluated,"size changes invalidate");evaluated=measurements[0];
        cache.display(raw,8,face,18,.9f,0,0,false,null,null,locale,widthOf);check(measurements[0]>evaluated,"scale changes invalidate");evaluated=measurements[0];
        cache.display(raw,8,face,18,.9f,.1f,0,false,null,null,locale,widthOf);check(measurements[0]>evaluated,"letter spacing changes invalidate");evaluated=measurements[0];
        check(cache.display(raw+"尾",8,face,18,.9f,.1f,0,false,null,null,locale,widthOf).endsWith("尾")&&measurements[0]>evaluated,"raw changes invalidate");
        System.out.println("PASS kinsoku width, graphemes, continuous punctuation, Latin word breaks, and manual scene newlines: "+rows);
    }
}