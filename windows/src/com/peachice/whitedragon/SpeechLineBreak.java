package com.peachice.whitedragon;

import java.text.BreakIterator;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/** Width-measured line breaking for short dragon remarks and long chat history.
 * Preserves every grapheme and manual newline. Forbidden punctuation breaks only
 * occur as a last resort when the viewport cannot contain the adjoining glyphs. */
public final class SpeechLineBreak {
    private SpeechLineBreak(){}
    public interface Width { float of(String text); }
    private static final String CLOSE="、。，．！？；：％‰…‥々〻）］｝〉》」』】〕〗〙〛’”»！?!.:,;)]}%";
    private static final String OPEN="（［｛〈《「『【〔〖〘〚‘“«([{";
    public static List<String> lines(String text,float width,Width measure){
        ArrayList<String> result=new ArrayList<>();
        if(text==null)text="";
        String[] paragraphs=text.split("\\r\\n|\\n|\\r",-1);
        for(String paragraph:paragraphs)wrap(paragraph,Math.max(1,width),measure,result);
        return result;
    }
    private static void wrap(String text,float max,Width measure,List<String> result){
        if(text.isEmpty()||measure.of(text)<=max){result.add(text);return;}
        ArrayList<Integer> boundaries=new ArrayList<>();boundaries.add(0);
        for(int i=0;i<text.length();){i=nextCluster(text,i);boundaries.add(i);}
        int count=boundaries.size()-1;
        Set<Integer> words=new HashSet<>();
        BreakIterator word=BreakIterator.getWordInstance(Locale.CHINESE);word.setText(text);
        for(int k=word.first();k!=BreakIterator.DONE;k=word.next())words.add(k);
        double[] cost=new double[count+1];int[] next=new int[count];
        for(int start=count-1;start>=0;start--){
            cost[start]=Double.POSITIVE_INFINITY;
            for(int end=start+1;end<=count;end++){
                int a=boundaries.get(start),b=boundaries.get(end);
                float actual=measure.of(text.substring(a,b));
                if(end>start+1&&actual>max)break;
                double free=Math.max(0,1-actual/max);
                // A line costs one; squared raggedness gently balances the last
                // two lines instead of leaving a single character or particle.
                double candidate=1+free*free+cost[end];
                if(end<count)candidate+=breakPenalty(text,b,words);
                else if(start>0&&end-start==1)candidate+=1.4;
                if(candidate<cost[start]){cost[start]=candidate;next[start]=end;}
            }
        }
        for(int start=0;start<count;){int end=Math.max(start+1,next[start]);result.add(text.substring(boundaries.get(start),boundaries.get(end)));start=end;}
    }
    private static double breakPenalty(String text,int boundary,Set<Integer> words){
        int a=text.codePointBefore(boundary),b=text.codePointAt(boundary);
        if(CLOSE.indexOf(b)>=0||OPEN.indexOf(a)>=0)return 10000;
        // Pairs such as —— and ——, ……, consecutive !?, plus Latin
        // compounds stay together whenever enough space exists.
        if((a==b&&(a==0x2014||a==0x2026||a=='.'))||(a=='!'&&b=='?')||(a=='?'&&b=='!'))return 1000;
        if(latinWord(a)&&latinWord(b))return 100;
        if(Character.isWhitespace(a)||CLOSE.indexOf(a)>=0)return 0;
        return words.contains(boundary)?.04:.14;
    }
    private static boolean latinWord(int cp){return cp<128&&(Character.isLetterOrDigit(cp)||cp=='_'||cp=='\'');}
    private static boolean extension(int cp){
        int type=Character.getType(cp);
        return type==Character.NON_SPACING_MARK||type==Character.COMBINING_SPACING_MARK||type==Character.ENCLOSING_MARK
                ||(cp>=0xfe00&&cp<=0xfe0f)||(cp>=0xe0100&&cp<=0xe01ef)||(cp>=0x1f3fb&&cp<=0x1f3ff)||(cp>=0xe0020&&cp<=0xe007f);
    }
    private static boolean regional(int cp){return cp>=0x1f1e6&&cp<=0x1f1ff;}
    static String dropLastCluster(String value){
        int last=0;for(int i=0;i<value.length();){last=i;i=nextCluster(value,i);}
        return value.substring(0,last);
    }
    static String truncate(String value,int codepoints){
        if(value.codePointCount(0,value.length())<=codepoints)return value;
        int limit=Math.max(0,codepoints-1),end=0,count=0;
        while(end<value.length()){
            int next=nextCluster(value,end),size=value.codePointCount(end,next);
            if(count+size>limit)break;
            count+=size;end=next;
        }
        return value.substring(0,end)+"…";
    }
    static int nextCluster(String value,int at){
        int cp=value.codePointAt(at),next=at+Character.charCount(cp);
        if(regional(cp)&&next<value.length()&&regional(value.codePointAt(next)))next+=Character.charCount(value.codePointAt(next));
        while(next<value.length()){
            int n=value.codePointAt(next);
            if(extension(n)){next+=Character.charCount(n);continue;}
            if(n==0x200d&&next+1<value.length()){next++;next+=Character.charCount(value.codePointAt(next));continue;}
            break;
        }
        return next;
    }
}