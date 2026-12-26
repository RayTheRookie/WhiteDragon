package com.peachice.whitedragon;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Handler;
import android.os.SystemClock;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Locale;
import java.util.function.LongSupplier;

/** Real pocket of pending paper tickets, shared by the lottery shop and backpack. */
final class LotteryTicketPouch extends LinearLayout {
    private static final int INK=0xff573e59,MUTED=0xff8c7386,RED=0xffbe5478,BLUE=0xff5e82b8;
    private final CareModel care;
    private final WorkshopEconomy workshop;
    private final LotteryModel lottery;
    private final Runnable save, changed;
    private final ActivityResultSink sink;
    private final LongSupplier clock;
    private final LinearLayout tickets;
    private final TextView summary,result;
    private final DrawRibbon ribbon;
    private final ArrayList<Row> rows=new ArrayList<>();
    private final Handler handler=new Handler();
    private final Runnable tick=new Runnable(){public void run(){update();handler.postDelayed(this,1000);}};
    private static final class Row{
        final LotteryModel.Ticket ticket;final TextView status,claim;boolean initialized,lastReady;
        Row(LotteryModel.Ticket t,TextView s,TextView b){ticket=t;status=s;claim=b;}
    }
    LotteryTicketPouch(Context context,CareModel care,WorkshopEconomy workshop,LotteryModel lottery,Runnable save,ActivityResultSink sink,Runnable changed){
        this(context,care,workshop,lottery,save,sink,changed,System::currentTimeMillis);
    }
    LotteryTicketPouch(Context context,CareModel care,WorkshopEconomy workshop,LotteryModel lottery,Runnable save,ActivityResultSink sink,Runnable changed,LongSupplier clock){
        super(context);this.care=care;this.workshop=workshop;this.lottery=lottery;this.save=save;this.sink=sink;this.changed=changed;this.clock=clock;
        setOrientation(VERTICAL);
        summary=text("",14,INK,true);add(summary,-2,4);
        result=text("",12,INK,true);result.setPadding(dp(8),dp(5),dp(8),dp(5));result.setBackground(bg(0xfffff7ed,14));result.setVisibility(GONE);add(result,-2,4);
        ribbon=new DrawRibbon(context);ribbon.setVisibility(GONE);add(ribbon,62,6);
        tickets=new LinearLayout(context);tickets.setOrientation(VERTICAL);add(tickets,-2,5);refresh();
    }
    private int dp(float x){return Math.round(x*getResources().getDisplayMetrics().density);}
    private GradientDrawable bg(int c,int r){GradientDrawable d=new GradientDrawable();d.setColor(c);d.setCornerRadius(dp(r));return d;}
    private TextView text(String s,float size,int color,boolean bold){TextView t=new TextView(getContext());t.setText(s);t.setTextSize(size);t.setTextColor(color);if(bold)t.setTypeface(Typeface.DEFAULT,Typeface.BOLD);t.setPadding(dp(5),dp(3),dp(5),dp(3));return t;}
    private void add(View v,int height,int top){LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,height<0?height:dp(height));p.topMargin=dp(top);addView(v,p);}
    void refresh(){
        tickets.removeAllViews();rows.clear();
        for(LotteryModel.Ticket t:lottery.tickets()){
            LinearLayout card=new LinearLayout(getContext());card.setOrientation(VERTICAL);card.setPadding(dp(9),dp(8),dp(9),dp(8));card.setBackground(bg(0xfff9e9ef,16));
            TextView heading=text("双色球纸票 · #"+t.number()+(t.rule==LotteryModel.LEGACY?" · 旧制33/16":" · 新制16/8"),13,INK,true);card.addView(heading,new LinearLayout.LayoutParams(-1,-2));
            TicketFace face=new TicketFace(getContext(),t.selection);card.addView(face,new LinearLayout.LayoutParams(-1,dp(54)));
            TextView numbers=text("号码："+t.selection.format(),11,INK,false);card.addView(numbers,new LinearLayout.LayoutParams(-1,-2));
            TextView due=text("开奖："+LotteryModel.formatDraw(t.drawAt),12,MUTED,false);card.addView(due,new LinearLayout.LayoutParams(-1,-2));
            TextView status=text("",12,MUTED,false);card.addView(status,new LinearLayout.LayoutParams(-1,-2));
            TextView button=text("开奖后可领取",13,INK,true);button.setGravity(Gravity.CENTER);button.setBackground(bg(0xffeed9e5,12));
            button.setOnClickListener(v->claim(t.id));card.addView(button,new LinearLayout.LayoutParams(-1,dp(39)));
            LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,-2);p.topMargin=dp(7);tickets.addView(card,p);rows.add(new Row(t,status,button));
        }
        if(rows.isEmpty())tickets.addView(text("暂时没有待开奖或待领取的纸票。",12,MUTED,false),new LinearLayout.LayoutParams(-1,-2));
        update();
    }
    private void claim(long id){
        LotteryModel.Outcome outcome=lottery.claim(care,workshop,id,clock.getAsLong());
        if(outcome.accepted){
            save.run();int[] numbers=Arrays.copyOf(outcome.draw.red,7);numbers[6]=outcome.draw.blue;
            sink.record(ActivityResult.lottery("ssq",outcome.code,0,outcome.received,outcome.prizeKind,outcome.prizeId,outcome.prizeKind>=0?1:0,numbers));
            ribbon.setVisibility(VISIBLE);ribbon.reveal(outcome.draw);
        }
        result.setVisibility(VISIBLE);result.setText(outcome.title+"\n"+outcome.detail);
        refresh();changed.run();requestLayout();invalidate();
    }
    private void update(){
        long now=clock.getAsLong();int ready=0;
        for(Row r:rows){
            boolean due=lottery.ready(r.ticket,now);if(due)ready++;
            String status=due?"已开奖，可以领取。":"距开奖 "+remaining(Math.max(0,r.ticket.drawAt-lottery.observe(now)));
            if(!r.status.getText().toString().equals(status))r.status.setText(status);
            if(!r.initialized||r.lastReady!=due){
                r.initialized=true;r.lastReady=due;
                r.claim.setEnabled(due);r.claim.setText(due?"揭晓并领取 #"+r.ticket.number():"等待开奖");
                r.claim.setTextColor(due?INK:MUTED);r.claim.setBackground(bg(due?0xffeed1e1:0xffede4eb,12));
            }
        }
        String line="彩票夹 · "+rows.size()+" 张（"+ready+" 张可领取）";
        if(!summary.getText().toString().equals(line))summary.setText(line);
    }
    static String remaining(long ms){long mins=(ms+59_999)/60_000;return mins/60+" 小时 "+mins%60+" 分钟";}
    @Override protected void onAttachedToWindow(){super.onAttachedToWindow();handler.removeCallbacks(tick);tick.run();}
    @Override protected void onDetachedFromWindow(){handler.removeCallbacks(tick);super.onDetachedFromWindow();}
    private static void color(Paint p,int c){p.setColor(c);}
    static void drawNumbers(Canvas canvas,Paint p,float left,float y,float width,float radius,LotteryModel.BallDraw draw,int count){
        if(draw==null)return;float step=width/7f;radius=Math.min(radius,step*.42f);
        p.setTextAlign(Paint.Align.CENTER);p.setTypeface(Typeface.DEFAULT_BOLD);p.setTextSize(radius*1.05f);
        for(int k=0;k<7;k++){
            if(k>=count)break;float x=left+(k+.5f)*step;color(p,k<6?RED:BLUE);canvas.drawCircle(x,y,radius,p);
            color(p,0xfffff9fb);int n=k<6?draw.red[k]:draw.blue;canvas.drawText(n<10?"0"+n:String.valueOf(n),x,y+radius*.35f,p);
        }
    }
    /** A physical paper ticket with perforation and six red / one blue number marks. */
    static final class TicketFace extends View{
        private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);private final LotteryModel.BallDraw draw;
        TicketFace(Context c,LotteryModel.BallDraw draw){super(c);this.draw=draw;setContentDescription(draw.format());}
        @Override protected void onDraw(Canvas c){
            float w=getWidth(),h=getHeight();if(w<=0||h<=0)return;
            color(p,0xffe4bccc);c.drawRoundRect(2,3,w-2,h-1,9,9,p);
            color(p,0xfffffbef);c.drawRoundRect(1,1,w-4,h-4,9,9,p);
            color(p,0xffe8c4d4);for(int i=0;i<7;i++){float x=w-15,y=8+i*Math.max(1,(h-18)/7);c.drawCircle(x,y,1.2f,p);}
            drawNumbers(c,p,8,h*.46f,w-36,Math.min(h*.31f,20),draw,7);
        }
    }
    static final class DrawRibbon extends View{
        private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);private LotteryModel.BallDraw draw;private long start;
        DrawRibbon(Context c){super(c);}
        void reveal(LotteryModel.BallDraw draw){this.draw=draw;start=SystemClock.uptimeMillis();setContentDescription("开奖号码："+draw.format());invalidate();}
        @Override protected void onDraw(Canvas c){
            if(draw==null)return;float w=getWidth(),h=getHeight();long elapsed=SystemClock.uptimeMillis()-start;
            int count=Math.max(1,Math.min(7,1+(int)(elapsed/190)));
            color(p,0xfffff4e0);c.drawRoundRect(1,1,w-1,h-1,12,12,p);
            drawNumbers(c,p,5,h/2,w-10,Math.min(h*.34f,21),draw,count);
            if(count<7)postInvalidateOnAnimation();
        }
    }
}
