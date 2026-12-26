package com.peachice.whitedragon;
import android.content.Context;
import android.graphics.Typeface;
import android.text.SpannableString;
import android.text.Spanned;
import android.text.style.ForegroundColorSpan;
import android.text.style.RelativeSizeSpan;
import android.text.style.StyleSpan;
final class PetFonts{
 private static Typeface cute;
 static Typeface cute(Context c){if(cute==null)try{cute=Typeface.createFromAsset(c.getAssets(),"fonts/KuaiLe.ttf");}catch(RuntimeException e){cute=Typeface.create("sans-serif-medium",Typeface.NORMAL);}return cute;}
 static CharSequence accent(String s,int start,int color,float size){
  if(start<0||start>=s.length())return s;
  SpannableString sp=new SpannableString(s);
  sp.setSpan(new RelativeSizeSpan(size),start,s.length(),Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
  sp.setSpan(new ForegroundColorSpan(color),start,s.length(),Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
  sp.setSpan(new StyleSpan(Typeface.BOLD_ITALIC),start,s.length(),Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
  return sp;
 }
}
