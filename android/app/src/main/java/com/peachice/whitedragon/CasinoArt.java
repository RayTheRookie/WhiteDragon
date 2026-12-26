package com.peachice.whitedragon;

import android.content.Context;
import android.graphics.*;
import android.view.View;
import java.lang.ref.WeakReference;
import java.io.InputStream;
import java.util.ArrayList;

/**
 * One generated atlas per open casino. Decode off the main/UI thread, never
 * decode/crop during a paint; all sprites use bounded original source rects.
 * The panel owns the atlas and releasing the panel releases this reference.
 */
final class CasinoArt {
    static final int WHEEL=0,DIE=1,MACHINE=2,CARD_BACK=3,CARD_FACE=4,
            SPADE=5,HEART=6,CLUB=7,DIAMOND=8,CHERRY=9,LEMON=10,BELL=11,
            STAR=12,GEM=13,SEVEN=14,CHIPS=15;
    static final int SIZE=896;
    private static final int[][] BOUNDS={{3,3,221,221},{227,4,445,219},{451,23,669,200},{706,3,861,221},
            {31,227,192,445},{233,227,438,445},{451,240,669,431},{675,228,893,444},
            {27,451,196,669},{232,451,440,669},{451,452,669,667},{675,461,893,658},
            {3,680,221,888},{227,693,445,874},{451,677,669,890},{675,678,893,890}};
    private final Rect[] source=new Rect[BOUNDS.length];
    private final RectF dest=new RectF();
    private final Paint imagePaint=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG);
    private final ArrayList<WeakReference<View>> waiting=new ArrayList<>();
    private volatile Bitmap atlas;
    private volatile boolean complete;
    CasinoArt(Context c){
        for(int i=0;i<source.length;i++){int[] b=BOUNDS[i];source[i]=new Rect(b[0],b[1],b[2],b[3]);}
        final Context app=c.getApplicationContext();
        Thread worker=new Thread(()->{
            Bitmap q=CasinoSceneBitmapCache.load(app,"casino_props.webp");
            Bitmap decoded=q!=null&&q.getWidth()==SIZE&&q.getHeight()==SIZE?q:null;
            ArrayList<WeakReference<View>> listeners;
            synchronized(CasinoArt.this){atlas=decoded;complete=true;listeners=new ArrayList<>(waiting);waiting.clear();}
            for(WeakReference<View> ref:listeners){View v=ref.get();if(v!=null)v.post(v::invalidate);}
        },"dragon-casino-art");worker.setDaemon(true);worker.start();
    }
    synchronized void watch(View view){
        if(!complete){
            // Views replaced during betting are allowed to be collected.
            for(int i=waiting.size()-1;i>=0;i--)if(waiting.get(i).get()==null)waiting.remove(i);
            waiting.add(new WeakReference<>(view));
        }
    }
    boolean hasAtlas(){return atlas!=null;}
    boolean finished(){return complete;}
    boolean draw(Canvas c,int id,float l,float t,float r,float b){
        Bitmap im=atlas;if(im==null||id<0||id>=source.length||r<=l||b<=t)return false;
        Rect s=source[id];float scale=Math.min((r-l)/s.width(),(b-t)/s.height());
        float w=s.width()*scale,h=s.height()*scale;
        float x=(l+r-w)/2,y=(t+b-h)/2;dest.set(x,y,x+w,y+h);
        c.drawBitmap(im,s,dest,imagePaint);return true;
    }
}

/** Generated ornate card face/back with exact live rank and suit overlays.
 * Masked cards are not passed the private card identifier at all. */
final class CasinoCardView extends View {
    final CasinoArt art;final int card;final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);final Typeface font;
    static final String[] RANKS={"2","3","4","5","6","7","8","9","10","J","Q","K","A"};
    static final String[] SUITS={"♠","♥","♣","♦"};
    static final int[] EMBLEMS={CasinoArt.SPADE,CasinoArt.HEART,CasinoArt.CLUB,CasinoArt.DIAMOND};
    CasinoCardView(Context c,CasinoArt art,int card){
        super(c);this.art=art;this.card=card;font=PetFonts.cute(c);art.watch(this);
        setContentDescription(card<0?"暗牌":CasinoModel.card(card));
    }
    void text(Canvas c,String s,float x,float y,int size,int color){paint.setColor(color);paint.setTextSize(size);paint.setTypeface(font);paint.setTextAlign(Paint.Align.CENTER);paint.setStyle(Paint.Style.FILL);c.drawText(s,x,y,paint);}
    @Override protected void onDraw(Canvas c){
        float w=getWidth(),h=getHeight();if(w<1||h<1)return;
        float scale=Math.min(w/58f,h/82f);
        c.save();c.translate(w/2,h/2);c.scale(scale,scale);
        if(card<0){
            if(!art.draw(c,CasinoArt.CARD_BACK,-29,-41,29,41)){
                paint.setColor(0xff8968b5);c.drawRoundRect(-27,-39,27,39,6,6,paint);text(c,"◆",0,8,22,0xfffaf8ff);
            }
        }else{
            if(!art.draw(c,CasinoArt.CARD_FACE,-29,-41,29,41)){
                paint.setColor(0xffffffff);c.drawRoundRect(-27,-39,27,39,6,6,paint);
            }
            int rank=CasinoModel.rank(card),suit=CasinoModel.suit(card);
            String r=RANKS[rank-2];int ink=suit%2==1?0xffa43657:0xff50345f;
            text(c,r,0,-20,17,ink);
            if(!art.draw(c,EMBLEMS[suit],-13,-13,13,13))text(c,SUITS[suit],0,8,23,ink);
            text(c,r,0,27,17,ink);
        }
        c.restore();
    }
}

final class CasinoChipView extends View {
    final CasinoArt art;final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
    CasinoChipView(Context c,CasinoArt a){super(c);art=a;a.watch(this);setContentDescription("虚拟筹码");}
    @Override protected void onDraw(Canvas canvas){
        float w=getWidth(),h=getHeight();
        if(!art.draw(canvas,CasinoArt.CHIPS,1,1,w-1,h-1)){
            p.setColor(0xffc5a4dd);canvas.drawCircle(w/2,h/2,Math.min(w,h)*.36f,p);
        }
    }
}
