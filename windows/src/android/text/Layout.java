package android.text;
public class Layout{public enum Alignment{ALIGN_CENTER,ALIGN_NORMAL}public static float getDesiredWidth(CharSequence s,TextPaint p){return p.measureText(s.toString());}}