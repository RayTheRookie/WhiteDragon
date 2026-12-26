package com.peachice.whitedragon;

import java.util.Objects;

/** Single-entry per-view cache: reused measure/layout passes do no line-breaking work. */
final class SpeechWrapCache {
    private String raw,displayed,features,variations;
    private int width;
    private Object typeface,locales;
    private float size,scale,spacing,skew;
    private boolean fakeBold;
    String display(String text,int available,Object face,float textSize,float scaleX,
                   float letterSpacing,float skewX,boolean bold,String fontFeatures,
                   String fontVariations,Object textLocales,SpeechLineBreak.Width measure){
        if(displayed!=null&&text.equals(raw)&&available==width&&face==typeface
                &&textSize==size&&scaleX==scale&&letterSpacing==spacing&&skewX==skew
                &&bold==fakeBold&&Objects.equals(features,fontFeatures)
                &&Objects.equals(variations,fontVariations)&&Objects.equals(locales,textLocales))return displayed;
        raw=text;width=available;typeface=face;size=textSize;scale=scaleX;spacing=letterSpacing;
        skew=skewX;fakeBold=bold;features=fontFeatures;variations=fontVariations;locales=textLocales;
        displayed=String.join("\n",SpeechLineBreak.lines(text,available,measure));
        return displayed;
    }
}