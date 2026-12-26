package com.peachice.whitedragon;
import android.content.Context;
import android.widget.TextView;
/** This opt-in affects character speech only, not unrelated application labels. */
class SpeechTextView extends TextView {
    SpeechTextView(Context c){super(c);setSpeechLineBreaking(true);}
}