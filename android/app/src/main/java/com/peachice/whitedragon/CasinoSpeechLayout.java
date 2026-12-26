package com.peachice.whitedragon;
import java.util.ArrayList;
import java.util.List;

/** Typography geometry in logical scene coordinates; no model/game dependencies. */
final class CasinoSpeechLayout {
    interface Width { float of(String text); }
    final String[] lines;
    final float width,height,padX,padY,lineHeight;
    CasinoSpeechLayout(String text,float maxWidth,float size,float fontHeight,Width measure){
        this(text,maxWidth,size,fontHeight,measure,Math.max(7,size*.67f),Math.max(5,size*.40f));
    }
    CasinoSpeechLayout(String text,float maxWidth,float size,float fontHeight,Width measure,float horizontalInset,float verticalInset){
        padX=horizontalInset;padY=verticalInset;
        lineHeight=Math.max(fontHeight,size*1.15f)+size*.10f;
        float content=Math.max(1,maxWidth-2*padX);
        List<String> rows=SpeechLineBreak.lines(text,content,measure::of);
        lines=rows.toArray(new String[0]);
        float widest=0;for(String r:lines)widest=Math.max(widest,measure.of(r));
        width=Math.min(maxWidth,Math.max(Math.min(maxWidth,3.3f*size),widest+2*padX));
        height=2*padY+lineHeight*lines.length;
    }
}
