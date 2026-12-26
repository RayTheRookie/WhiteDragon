package com.peachice.whitedragon;
import android.content.Context;
import android.text.Layout;
import android.view.View;
import android.widget.TextView;
import android.text.TextPaint;

/** Preserve raw text; opt-in width-aware line breaks before native measurement.
 * Android still shapes and renders the chosen font and its native fallbacks. */
class SpeechTextView extends TextView {
    private String rawSpeech="";
    private boolean initialized;
    private final SpeechWrapCache wrapCache=new SpeechWrapCache();
    SpeechTextView(Context c){super(c);initialized=true;}
    @Override public void setText(CharSequence value,BufferType type){
        if(initialized)rawSpeech=value==null?"":value.toString();
        super.setText(value,type);
    }
    @Override protected void onMeasure(int widthSpec,int heightSpec){
        int mode=View.MeasureSpec.getMode(widthSpec), width=View.MeasureSpec.getSize(widthSpec);
        if(mode!=View.MeasureSpec.UNSPECIFIED){
            int cap=getMaxWidth();if(cap>=0)width=Math.min(width,cap);
            int available=SpeechBubbleGeometry.contentWidth(width,getCompoundPaddingLeft(),getCompoundPaddingRight());
            TextPaint paint=getPaint();
            String displayed=wrapCache.display(rawSpeech,available,paint.getTypeface(),paint.getTextSize(),
                    paint.getTextScaleX(),getLetterSpacing(),paint.getTextSkewX(),paint.isFakeBoldText(),
                    getFontFeatureSettings(),getFontVariationSettings(),getTextLocales(),
                    s->Layout.getDesiredWidth(s,paint));
            if(!displayed.contentEquals(super.getText()))super.setText(displayed,BufferType.NORMAL);
        } else if(!rawSpeech.contentEquals(super.getText()))super.setText(rawSpeech,BufferType.NORMAL);
        super.onMeasure(widthSpec,heightSpec);
    }
}