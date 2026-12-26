package com.peachice.whitedragon;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * An illustrated button, not a nested icon inside a generic tile. One full-bleed
 * picture, a thin white rounded rim, a restrained shadow, and an attached caption.
 * The entire visual area is the click target; no separate tiny action button.
 */
final class DistrictArtCard extends FrameLayout {
    public final String title,subtitle;
    final ImageView picture;
    final TextView titleLabel,subtitleLabel;
    final FrameLayout frame,artBody;
    final boolean available;
    private final float units,ratio,scale;
    private final int shadow,rim,caption;
    private float titleSize=-1,subtitleSize=-1;
    DistrictArtCard(Context context,Bitmap bitmap,String title,String subtitle,boolean enabled,float uiScale){
        super(context);
        this.title=title==null?"":title;this.subtitle=subtitle==null?"":subtitle;available=enabled;
        scale=Math.max(.7f,Math.min(1.8f,uiScale));units=scale*getResources().getDisplayMetrics().density;
        ratio=bitmap!=null&&bitmap.getHeight()>0?Math.max(.75f,Math.min(2.2f,(float)bitmap.getWidth()/bitmap.getHeight())):1.5f;
        float fontScale=Math.max(1f,Math.min(1.6f,getResources().getDisplayMetrics().scaledDensity/getResources().getDisplayMetrics().density));
        shadow=Math.max(2,px(2));rim=Math.max(2,px(2));
        int titleH=px(19*fontScale),subH=this.subtitle.isEmpty()?0:px(15*fontScale);
        caption=titleH+subH+px(4);
        // The desktop port doesn't implement expensive per-frame blurred shadows.
        // A small lavender offset silhouette keeps the raised appearance cheaply.
        setBackground(rounded(0x295A486F,18,0));
        setPadding(0,0,shadow,shadow);
        setElevation(px(2));
        setClipChildren(false);setClipToPadding(false);
        frame=new FrameLayout(context);frame.setBackground(rounded(0xFFFFFFFF,17,0xFFE8DFF2));
        frame.setPadding(rim,rim,rim,rim);frame.setClipToOutline(true);
        addView(frame,new FrameLayout.LayoutParams(-1,-1));
        artBody=new FrameLayout(context);artBody.setBackground(rounded(0xFFF7F0FB,15,0));artBody.setClipToOutline(true);
        frame.addView(artBody,new FrameLayout.LayoutParams(-1,-1));
        picture=new ImageView(context);picture.setImageBitmap(bitmap);picture.setScaleType(ImageView.ScaleType.CENTER_CROP);
        picture.setAlpha(enabled?1f:.52f);picture.setContentDescription(this.title+" 插画");
        FrameLayout.LayoutParams artParams=new FrameLayout.LayoutParams(-1,-1);
        artParams.bottomMargin=caption;artBody.addView(picture,artParams);
        LinearLayout labels=new LinearLayout(context);labels.setOrientation(LinearLayout.VERTICAL);labels.setGravity(Gravity.CENTER);
        labels.setPadding(px(4),px(2),px(4),px(2));
        GradientDrawable labelBg=new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                enabled?new int[]{0xFFFFFCFF,0xFFF3E8FC}:new int[]{0xFFF7F5FA,0xFFECE8F0});
        labels.setBackground(labelBg);
        titleLabel=label(context,this.title,14.5f,enabled?0xFF50396C:0xFF70647B,true);
        subtitleLabel=label(context,this.subtitle,10.5f,enabled?0xFF8A70A5:0xFF887B92,false);
        labels.addView(titleLabel,new LinearLayout.LayoutParams(-1,titleH));
        if(subH>0)labels.addView(subtitleLabel,new LinearLayout.LayoutParams(-1,subH));
        artBody.addView(labels,new FrameLayout.LayoutParams(-1,caption,Gravity.BOTTOM));
        setContentDescription(this.title+(this.subtitle.isEmpty()?"":"，"+this.subtitle));
    }

    String title(){return title;}
    /** Natural width/height lets square game art remain square and bank scenes stay 3:2. */
    int naturalHeight(int width){
        int imageWidth=Math.max(1,width-shadow-2*rim);
        return Math.max(caption+shadow+2*rim+px(44),(int)Math.ceil(imageWidth/ratio)+caption+shadow+2*rim);
    }
    /** Measured-width font fitting keeps even 145% desktop zoom / narrow mobile cards legible. */
    private void fitCaption(int width){
        int usable=Math.max(1,width-shadow-2*rim-2*px(4));
        float t=fit(title,14.5f,usable),u=fit(subtitle,10.5f,usable);
        if(Math.abs(t-titleSize)>.1f){titleLabel.setTextSize(t);titleSize=t;}
        if(Math.abs(u-subtitleSize)>.1f){subtitleLabel.setTextSize(u);subtitleSize=u;}
    }
    private float fit(String text,float base,int width){
        float weight=0;
        for(int i=0;i<text.length();){int cp=text.codePointAt(i);i+=Character.charCount(cp);
            if(Character.isWhitespace(cp))weight+=.34f;
            else if(cp>127&&cp!='·'&&cp!='%')weight+=1.08f;
            else if(cp>='0'&&cp<='9')weight+=.66f;
            else weight+=.62f;
        }
        float pxPerSp=Math.max(.1f,getResources().getDisplayMetrics().scaledDensity);
        return Math.min(base*scale,Math.max(8f,width/(pxPerSp*Math.max(1f,weight))));
    }
    private int px(float dp){return Math.max(1,Math.round(dp*units));}
    private GradientDrawable rounded(int color,float radius,int stroke){
        GradientDrawable bg=new GradientDrawable();bg.setColor(color);bg.setCornerRadius(px(radius));
        if(stroke!=0)bg.setStroke(px(1),stroke);
        return bg;
    }
    private TextView label(Context c,String value,float sp,int color,boolean bold){
        TextView t=new TextView(c);t.setText(value);t.setTextSize(sp*scale);
        t.setTypeface(bold?PetFonts.cute(c):Typeface.DEFAULT,bold?Typeface.BOLD:Typeface.NORMAL);
        t.setTextColor(color);t.setGravity(Gravity.CENTER);t.setIncludeFontPadding(false);t.setSingleLine(true);t.setMaxLines(1);
        return t;
    }
    @Override protected void onMeasure(int widthSpec,int heightSpec){
        int width=MeasureSpec.getSize(widthSpec);
        if(width<=0||MeasureSpec.getMode(widthSpec)==MeasureSpec.UNSPECIFIED){super.onMeasure(widthSpec,heightSpec);return;}
        fitCaption(width);int h=naturalHeight(width),mode=MeasureSpec.getMode(heightSpec);
        if(mode==MeasureSpec.EXACTLY)h=MeasureSpec.getSize(heightSpec);
        else if(mode==MeasureSpec.AT_MOST)h=Math.min(h,MeasureSpec.getSize(heightSpec));
        super.onMeasure(widthSpec,MeasureSpec.makeMeasureSpec(Math.max(1,h),MeasureSpec.EXACTLY));
    }
}
