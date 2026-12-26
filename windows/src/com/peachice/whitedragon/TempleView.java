package com.peachice.whitedragon;

import android.content.Context;
import android.graphics.*;
import android.widget.EditText;
import android.os.Handler;
import android.os.Looper;
import java.util.concurrent.Future;
import java.util.concurrent.RejectedExecutionException;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.FrameLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.ImageView;
import java.security.SecureRandom;
import java.util.Random;

/** Cultural entertainment mini temple. All optional date selections live only in this view. */
final class TempleView extends LinearLayout {
    private static final int INK=0xff654c58,MUTED=0xff88777b,ACCENT=0xffad777b,CREAM=0xfffff4e2,PINK=0xfff4e3e0;
    private final Random rng=new SecureRandom();
    private final LinearLayout body;
    private final TempleLayer layer;
    private FrameLayout modal;
    private LinearLayout resultPanel;
    private TextView resultTitle,resultDetails;
    private TempleIllustrationView hero;
    private TempleWizard wizard;
    private RitualStage stage;
    private LinearLayout controls,cardControls;
    private TextView ruleButton,navButton,stepHint;
    private final EditText[] numbers=new EditText[3];
    private long ritualTicket=-1,controlGeneration;
    private Runnable ritualComplete;
    private Bitmap plaque,tarotBack;
    private boolean interrupted,reflowQueued;
    private int renderedCardColumns,renderedCardHeight;
    // One monotonic animation owns the current choice until the old group has visibly collected.
    private static final int CARD_OUT_MS=370,CARD_IN_MS=250;
    private int cardMotionPhase,chosenCard=-1;
    private long cardMotionStart,cardMotionRevision;
    private TempleWizard cardMotionWizard;
    private final Runnable cardTick=new Runnable(){public void run(){tickCardMotion();}};
    private boolean cardPicking(TempleWizard.Step step){return section==5&&step.kind==TempleWizard.Kind.CHOICE&&step.choices.length==3;}
    boolean cardMotionRunning(){return cardMotionPhase!=0;}
    int cardMotionPhase(){return cardMotionPhase;}
    private float cardMotionProgress(){return Math.min(1f,(System.nanoTime()-cardMotionStart)/1_000_000f/(cardMotionPhase==1?CARD_OUT_MS:CARD_IN_MS));}
    private static float smooth(float x){x=Math.max(0,Math.min(1,x));return x*x*(3-2*x);}
    private void cancelCardMotion(){
        ui.removeCallbacks(cardTick);cardMotionPhase=0;chosenCard=-1;cardMotionWizard=null;
        if(cardControls!=null)cardControls.repaint();
    }
    private void beginCardMotion(int option,long revision){
        if(cardMotionRunning()||wizard==null||!cardPicking(wizard.step())||wizard.step().revision!=revision)return;
        cardMotionWizard=wizard;cardMotionRevision=revision;chosenCard=option;
        cardMotionPhase=1;cardMotionStart=System.nanoTime();
        cardControls.repaint();ui.postDelayed(cardTick,16);
    }
    private void tickCardMotion(){
        if(!cardMotionRunning())return;
        if(wizard!=cardMotionWizard||wizard==null||wizard.step().revision!=cardMotionRevision){cancelCardMotion();return;}
        if(cardMotionProgress()>=1){
            if(cardMotionPhase==1){
                int choice=chosenCard;long revision=cardMotionRevision;
                if(!wizard.choose(choice,revision)){cancelCardMotion();showStep();return;}
                if(cardPicking(wizard.step())){
                    cardMotionPhase=2;cardMotionRevision=wizard.step().revision;chosenCard=-1;cardMotionStart=System.nanoTime();
                    showStep();ui.postDelayed(cardTick,16);return;
                }
                cancelCardMotion();showStep();return;
            }
            cancelCardMotion();showStep();return;
        }
        cardControls.repaint();ui.postDelayed(cardTick,16);
    }
    private static final String[] MODES={"daily","slip","bazi","astrology","qimen","tarot"};
    private static final String[] TITLES={"今日运势 · 主题小笺","摇一支灵签","中华四柱 · 小龙八字","星星的方向 · 占星","奇门遁甲 · 九宫教学盘","塔罗 · 三张牌"};
    private static final String[] RULES={
        "选一个主题，领一张今日灵感。每天同主题固定一张，不需要姓名或生日。",
        "签筒内有16支虚构签文，等概率摇取，不消耗 Tokens。",
        "用公历日期和时刻，按立春、节气月与干支周期计算教学四柱。可用任意虚构日期。",
        "用公历日期与时刻观察近似太阳、月亮的十二星座主题。可用任意虚构日期。",
        "依据节气、符头和三元取阴阳遁、局数，简化盘仅展示传统地盘与本位星门。可用任意虚构日期。",
        "78张牌洗牌，随机无放回抽取三张，各自独立正逆位。位置是回顾、当下、下一步。"};
    private final DistrictModeArt modeArt;private final float cardScale;
    private TextView analysisButton,analysisText;
    private LinearLayout qimenBoard;
    private final TempleAnalysis.ConfigSource configSource;
    private final TempleAnalysis.Transport transport;
    private final ActivityResultSink sink;
    private final Handler ui=new Handler(Looper.getMainLooper());
    private TempleAnalysis.Reading reading;
    private Future<?> runningAnalysis;
    private long generation;

    private int section;
    TempleView(Context c){this(c,()->null,r->{});}
    TempleView(Context c,TempleAnalysis.ConfigSource source,ActivityResultSink sink){this(c,source,sink,ChatApi::sendTemple,1f);}
    TempleView(Context c,TempleAnalysis.ConfigSource source,ActivityResultSink sink,float cardScale){this(c,source,sink,ChatApi::sendTemple,cardScale);}
    TempleView(Context c,TempleAnalysis.ConfigSource source,ActivityResultSink sink,TempleAnalysis.Transport transport){this(c,source,sink,transport,1f);}
    TempleView(Context c,TempleAnalysis.ConfigSource source,ActivityResultSink sink,TempleAnalysis.Transport transport,float cardScale){
        super(c);this.cardScale=cardScale;this.configSource=source;this.sink=sink;this.transport=transport;this.modeArt=new DistrictModeArt(c);TownAssets ritualArt=new TownAssets(c);plaque=ritualArt.image("temple_ritual_button.png");tarotBack=ritualArt.image("temple_tarot_back.png");if(tarotBack==null)tarotBack=ritualArt.image("temple_prop_5.png");setOrientation(VERTICAL);
        layer=new TempleLayer(c);body=col();body.setBackgroundColor(0xfff7f0ed);layer.addView(body,new FrameLayout.LayoutParams(-1,-1));
        addView(layer,new LinearLayout.LayoutParams(-1,-2,1f));showLobby();
    }
    private final class TempleLayer extends FrameLayout {
        TempleLayer(Context c){super(c);}
        @Override public java.awt.Dimension measureFor(int w){return body.measureFor(w);}

    }
    private int dp(float x){return Math.round(x*getResources().getDisplayMetrics().density);}
    private GradientDrawable bg(int c,float rad){GradientDrawable d=new GradientDrawable();d.setColor(c);d.setCornerRadius(dp(rad));return d;}
    private TextView text(String s,float size,int color,boolean bold){TextView t=new TextView(getContext());t.setText(s);t.setTextSize(size);t.setTextColor(color);if(bold)t.setTypeface(Typeface.DEFAULT,Typeface.BOLD);t.setPadding(dp(4),dp(4),dp(4),dp(4));return t;}
    private TextView button(String s,Runnable action){TextView t=text(s,14,INK,true);t.setGravity(Gravity.CENTER);t.setPadding(dp(6),dp(5),dp(6),dp(5));t.setBackground(bg(PINK,13));t.setOnClickListener(v->action.run());return t;}
    private LinearLayout col(){LinearLayout l=new LinearLayout(getContext());l.setOrientation(VERTICAL);return l;}
    private LinearLayout row(){LinearLayout l=new LinearLayout(getContext());l.setOrientation(HORIZONTAL);l.setGravity(Gravity.CENTER_VERTICAL);return l;}
    private void weighted(LinearLayout l,View v,int h){LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(0,h<0?h:dp(h),1);p.leftMargin=dp(2);p.rightMargin=dp(2);p.topMargin=dp(2);p.bottomMargin=dp(2);l.addView(v,p);}
    private void add(LinearLayout l,View v,int h,int top){LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,h<0?h:dp(h));p.topMargin=dp(top);l.addView(v,p);}
    private void heading(String s,String sub){add(body,text(s,19,ACCENT,true),-2,1);add(body,text(sub,13,MUTED,false),-2,4);}
    private void detach(View v){if(v.getParent() instanceof android.view.ViewGroup)((android.view.ViewGroup)v.getParent()).removeView(v);}
    private void closeModal(){
        hideKeyboard();
        if(modal!=null){layer.removeView(modal);modal=null;}refreshLayout();
    }
    private void hideKeyboard(){} // Desktop ritual controls do not use an IME.
    /** The desktop status overlay lives above the page scroll, not in this modal.
     * Discover its actual visible bounds, including the expanded HUD, instead of
     * guessing a fixed pixel height or hiding the user's persistent controls. */
    private int modalSafeTop(int left,int right,int h){
        int safe=dp(8);
        if(modal==null)return safe;
        for(java.awt.Container parent=modal.getParent();parent!=null;parent=parent.getParent()){
            for(java.awt.Component child:parent.getComponents()){
                if(!(child instanceof TownHudStatus)||!child.isVisible()||child.getWidth()<=0||child.getHeight()<=0)continue;
                java.awt.Point pt=javax.swing.SwingUtilities.convertPoint(child,0,0,modal);
                if(pt.x<right&&pt.x+child.getWidth()>left&&pt.y<h)
                    safe=Math.max(safe,pt.y+child.getHeight()+dp(8));
            }
        }
        return Math.min(safe,Math.max(dp(8),h-dp(74)));
    }
    /** A modal remains in this view tree (a service overlay needs no Activity window token). */
    private void showModal(String title,LinearLayout content){
        closeModal();
        LinearLayout panel=col();panel.setPadding(dp(10),dp(7),dp(10),dp(9));panel.setBackground(bg(0xfffff9ee,20));
        LinearLayout bar=row();if(hero!=null&&hero.propImage()!=null){ImageView icon=new ImageView(getContext());icon.setImageBitmap(hero.propImage());icon.setScaleType(ImageView.ScaleType.FIT_CENTER);bar.addView(icon,new LinearLayout.LayoutParams(dp(38),dp(38)));}
        TextView heading=text(title,15,ACCENT,true);bar.addView(heading,new LinearLayout.LayoutParams(0,-2,1));
        bar.addView(button("关闭",this::closeModal),new LinearLayout.LayoutParams(dp(56),dp(39)));add(panel,bar,-2,0);
        ScrollView scroll=new ScrollView(getContext());scroll.setFillViewport(false);scroll.setVerticalScrollBarEnabled(false);
        detach(content);scroll.addView(content,new ScrollView.LayoutParams(-1,-2));
        panel.addView(scroll,new LinearLayout.LayoutParams(-1,0,1f));
        modal=new FrameLayout(getContext()){
            @Override public void doLayout(){
                int w=getWidth(),h=getHeight(),pw=Math.max(1,Math.min(dp(460),w-dp(16))),inner=Math.max(1,pw-dp(20));
                int left=(w-pw)/2,safeTop=modalSafeTop(left,left+pw,h),ph=Math.max(1,h-safeTop-dp(8));
                int fit=Math.min(ph,bar.measureFor(inner).height+content.measureFor(inner).height+dp(16));
                panel.setBounds(left,Math.max(safeTop,(h-fit)/2),pw,Math.max(1,fit));panel.doLayout();
            }
        };
        modal.setBackgroundColor(0x88514263);modal.setClickable(true);
        modal.addView(panel,new FrameLayout.LayoutParams(-2,-2,Gravity.CENTER));
        layer.addView(modal,new FrameLayout.LayoutParams(-1,-1));layer.setComponentZOrder(modal,0);refreshLayout();scrollModeTop();
    }
    private static final String[] METHODS={
        "今日灵感由日期与主题确定，同日同主题固定一张。",
        "签文为虚构故事，可用于自我反思。",
        "依据近似太阳黄经定立春与节月，UTC+8、午夜换日，不含真太阳时、藏干喜忌和大运。节气交界前后需专业历书核对。",
        "按近似太阳／月球黄经分十二黄道星座，固定 UTC+8；未输入地理位置，不计算上升、宫位或精密星盘，临界日期可能误差。",
        "本盘为时家奇门拆补法教学简盘：展示节气、阴阳遁、三元局数、地盘奇仪及本位星门，不含完整天盘、神盘及实占规则，不能用于真实预测。",
        "三张牌的正逆位和位置只用作文化象征与自我观察。"
    };
    private void showRules(){
        LinearLayout info=col();
        add(info,text(RULES[section],13,INK,false),-2,2);
        add(info,text(METHODS[section],12,MUTED,false),-2,4);
        add(info,text("传统文化互动与象征游戏，仅供娱乐，不预测命运、健康或财富，不替代重要决定。",12,MUTED,false),-2,6);
        add(info,text("日期仅存在本页面，不上传或保存。本地计算无需网络。给小白龙看看为独立单次请求，仅主动点击后发送本次计算结果，不发送原始时刻、身份、宠物属性、聊天记录，也不写入聊天记忆。结果可能间接透露信息，可用虚构日期；可能产生 API 费用。",12,MUTED,false),-2,6);
        showModal("仪式说明",info);
    }
    private void showResult(){
        TempleWizard.Result result=wizard==null?null:wizard.result();
        if(result==null)return;
        if(resultPanel==null){
            resultPanel=col();resultTitle=text("",17,ACCENT,true);resultTitle.setGravity(Gravity.CENTER);
            add(resultPanel,resultTitle,-2,2);
            resultDetails=text("",13,INK,false);resultDetails.setPadding(dp(10),dp(6),dp(10),dp(6));resultDetails.setBackground(bg(CREAM,14));
            add(resultPanel,resultDetails,-2,3);
            if(result.qimen!=null){qimenBoard=col();int[][] luo={{4,9,2},{3,5,7},{8,1,6}};
                for(int[] rr:luo){LinearLayout row=row();for(int cell:rr){TextView t=text(result.qimen.cell(cell),12,INK,true);t.setGravity(Gravity.CENTER);t.setBackground(bg(cell==result.qimen.chiefPalace?0xffead0ca:CREAM,10));weighted(row,t,66);}add(qimenBoard,row,-2,2);}
                add(resultPanel,qimenBoard,-2,4);
            }
            addAnalysisControls(resultPanel);
        }
        String brief=result.display.trim();int first=brief.indexOf('\n');
        resultTitle.setText(first<0?brief:brief.substring(0,first));
        resultDetails.setText(first<0?"":brief.substring(first+1).trim());resultDetails.setVisibility(first<0?View.GONE:View.VISIBLE);
        showModal("小龙的仪式结果",resultPanel);
    }
    /** One illustrated scene, not a heading + image + lower controls strip.
     * Native controls are siblings over the scene and therefore remain keyboard/mouse reachable. */
    private final class RitualStage extends FrameLayout {
        RitualStage(Context c){super(c);setStableSurface(true);}
        @Override public java.awt.Dimension measureFor(int w){
            int h=Math.max(dp(360),Math.round(w*(w>=520?.65f:1.58f)));
            for(java.awt.Container a=getParent();a!=null;a=a.getParent())if(a instanceof ScrollView){
                javax.swing.JViewport viewport=(javax.swing.JViewport)javax.swing.SwingUtilities.getAncestorOfClass(javax.swing.JViewport.class,a);
                int available=viewport==null?((ScrollView)a).getHeight():viewport.getExtentSize().height;
                if(available>0)h=Math.max(dp(320),available);
                break;
            }
            return new java.awt.Dimension(Math.max(1,w),h);
        }
        @Override public void doLayout(){
            int w=getWidth(),h=getHeight();if(w<=0||h<=0)return;
            hero.setBounds(0,0,w,h);hero.doLayout();
            boolean wide=w>=520;TempleWizard.Step step=wizard.step();
            boolean cards=section==5&&step.kind==TempleWizard.Kind.CHOICE&&step.choices.length==3;
            int expectedHeight=cardHeight(w,h);
            if(cards&&!cardMotionRunning()&&(renderedCardColumns!=3||Math.abs(renderedCardHeight-expectedHeight)>5)&&!reflowQueued){
                reflowQueued=true;final RitualStage selected=this;final TempleWizard flow=wizard;
                TempleView.this.ui.post(()->{reflowQueued=false;if(!cardMotionRunning()&&stage==selected&&wizard==flow&&flow.step().kind==TempleWizard.Kind.CHOICE&&flow.step().choices.length==3)showStep();});
            }
            int side=dp(9),pw=wide?Math.min(dp(445),Math.round(w*.44f)):Math.min(w-2*side,dp(380));
            int ph=controls.measureFor(pw).height;
            int x=(w-pw)/2;
            int y=Math.round(h*(wide?.855f:cards?.89f:.83f)-ph*.5f);
            x=Math.max(side,Math.min(w-pw-side,x));y=Math.max(dp(55),Math.min(h-ph-dp(12),y));
            controls.setBounds(x,y,pw,ph);controls.doLayout();
            if(cards){
                int cw=wide?Math.min(dp(520),Math.round(w*.45f)):w-2*side;
                int ch=cardControls.measureFor(cw).height;
                int cx=wide?Math.round(w*.65f-cw*.5f):(w-cw)/2;
                int cy=wide?Math.round(h*.57f-ch*.5f):y-ch-dp(6);
                cx=Math.max(side,Math.min(w-cw-side,cx));
                cy=Math.max(wide?Math.round(h*.17f):dp(55),Math.min(h-ch-dp(12),cy));
                cardControls.setBounds(cx,cy,cw,ch);cardControls.doLayout();
            }else cardControls.setBounds(0,0,0,0);
            ruleButton.setBounds(dp(12),dp(12),dp(39),dp(37));
            if(navButton!=null)navButton.setBounds(dp(58),dp(12),dp(102),dp(37));
        }
    }
    private TextView carved(String label,Runnable action){
        TextView view=new TextView(getContext()){
            final Paint artPaint=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG);
            final RectF dest=new RectF();
            @Override protected void onDraw(Canvas c){
                if(plaque!=null&&plaque.getWidth()%3==0&&getWidth()>=getHeight()*1.8f){
                    int fw=plaque.getWidth()/3,f=!isEnabled()?2:getMousePositionSafe()?1:0;
                    float ratio=fw/(float)plaque.getHeight(),w=Math.min(getWidth(),getHeight()*ratio),h=w/ratio;
                    dest.set((getWidth()-w)/2,(getHeight()-h)/2,(getWidth()+w)/2,(getHeight()+h)/2);artPaint.setColor(Color.WHITE);
                    c.drawBitmap(plaque,new Rect(f*fw,0,(f+1)*fw,plaque.getHeight()),dest,artPaint);
                }else{
                    artPaint.setColor(0x426c3f60);c.drawRoundRect(2,4,getWidth()-2,getHeight()-1,13,13,artPaint);
                    artPaint.setColor(isEnabled()?0xffffedbe:0xffd7c4c1);c.drawRoundRect(2,1,getWidth()-2,getHeight()-4,12,12,artPaint);
                    artPaint.setColor(0xffd8a66e);artPaint.setStyle(Paint.Style.STROKE);artPaint.setStrokeWidth(1.8f);
                    c.drawRoundRect(3,2,getWidth()-3,getHeight()-5,11,11,artPaint);artPaint.setStyle(Paint.Style.FILL);
                }
            }
            boolean getMousePositionSafe(){try{return getMousePosition()!=null;}catch(java.awt.HeadlessException e){return false;}}
        };
        view.setText(label);view.setTextSize(19);view.setTextColor(INK);view.setTypeface(PetFonts.cute(getContext()));
        view.setGravity(Gravity.CENTER);view.setPadding(dp(4),dp(3),dp(4),dp(5));view.setOnClickListener(v->action.run());view.setContentDescription(label);
        view.setPressNavigation(false);view.setPressFeedbackEnabled(false);
        view.addMouseListener(new java.awt.event.MouseAdapter(){public void mouseEntered(java.awt.event.MouseEvent e){view.repaint();}public void mouseExited(java.awt.event.MouseEvent e){view.repaint();}});
        return view;
    }
    // Keep genuine vertical art prominent at large and small native window sizes.
    private int cardHeight(int width,int height){
        float density=getResources().getDisplayMetrics().density;
        int h=Math.round(height/density);
        int w=Math.round(width/density);
        int group=w>=520?Math.min(520,Math.round(w*.45f)):w-18;
        int fit=Math.round((group/3f-12)*208f/144f)+21;
        return Math.max(105,Math.min(fit,Math.round(h*(width>=520?.48f:.31f))));
    }
    private TextView tarotTile(String label,Runnable action,int tileHeight,int option){
        TextView view=new TextView(getContext()){
            final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG);
            @Override protected void onDraw(Canvas c){
                if(tarotBack==null)return;
                float h=Math.max(8,getHeight()-dp(6)),w=h*tarotBack.getWidth()/tarotBack.getHeight();
                w=Math.min(getWidth()-dp(8),w);h=w*tarotBack.getHeight()/tarotBack.getWidth();
                float x=(getWidth()-w)/2,y=(getHeight()-dp(6)-h)/2;
                                float alpha=1,scale=1,dx=0,dy=0,highlight=0;
                if(cardMotionPhase==1){
                    float t=cardMotionProgress();
                    if(option==chosenCard){
                        float lift=smooth(t/.36f),collect=smooth((t-.36f)/.64f);
                        highlight=lift*(1-collect);scale=1+.025f*lift-.72f*collect;
                        dy=-dp(6)*lift+h*.34f*collect;dx=(1-option)*w*.25f*collect;
                        alpha=1-collect;
                    }else{
                        float away=smooth((t-.08f)/.80f);
                        scale=1-.32f*away;dx=(option-chosenCard)*dp(9)*away;dy=h*.18f*away;alpha=1-away;
                    }
                }else if(cardMotionPhase==2){
                    float t=smooth((cardMotionProgress()-option*.12f)/.76f);
                    alpha=t;scale=.72f+.28f*t;dy=h*.16f*(1-t);
                }
                c.save();c.translate(dx,dy);c.scale(scale,scale,x+w/2,y+h/2);
                if(highlight>.01f){
                    p.setColor(0xffedcc76);p.setAlpha(Math.round(220*highlight));p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(dp(4));
                    c.drawRoundRect(x-2,y-2,x+w+2,y+h+2,dp(9),dp(9),p);p.setStyle(Paint.Style.FILL);
                }
                p.setColor(Color.WHITE);p.setAlpha(Math.round(255*alpha));
                c.drawBitmap(tarotBack,null,new RectF(x,y,x+w,y+h),p);c.restore();
            }
        };
        view.setText(label);view.setTypeface(PetFonts.cute(getContext()));view.setTextSize(14);view.setTextColor(Color.TRANSPARENT);view.setGravity(Gravity.CENTER_HORIZONTAL);view.setSingleLine(true);
        view.setPadding(0,0,0,0);view.setOnClickListener(v->action.run());view.setContentDescription(label);view.setPressFeedbackEnabled(false);
        return view;
    }
    private void artPrimary(int mode){
        stage=new RitualStage(getContext());hero=new TempleIllustrationView(getContext(),mode);
        stage.addView(hero,new FrameLayout.LayoutParams(-1,-1));
        controls=col();stage.addView(controls,new FrameLayout.LayoutParams(-2,-2));stage.setComponentZOrder(controls,0);
        cardControls=col();stage.addView(cardControls,new FrameLayout.LayoutParams(-2,-2));stage.setComponentZOrder(cardControls,0);cardControls.setVisibility(View.GONE);
        ruleButton=carved("i",this::showRules);ruleButton.setTextSize(14);ruleButton.setContentDescription("仪式说明");stage.addView(ruleButton,new FrameLayout.LayoutParams(dp(39),dp(37)));stage.setComponentZOrder(ruleButton,0);
        navButton=sceneMode?null:carved("‹ 返回祈愿寺",this::showLobby);
        if(navButton!=null){stage.addView(navButton,new FrameLayout.LayoutParams(dp(102),dp(37)));stage.setComponentZOrder(navButton,0);}
        body.addView(stage,new LinearLayout.LayoutParams(-1,-2,1f));
    }
    private Runnable currentControl(Runnable action){
        final long revision=controlGeneration;final TempleWizard selected=wizard;
        return ()->{if(wizard==selected&&controlGeneration==revision)action.run();};
    }
    private void showStep(){
        if(wizard==null||controls==null)return;controlGeneration++;
        TempleWizard.Step step=wizard.step();
        controls.removeAllViews();cardControls.removeAllViews();
        boolean picking=section==5&&step.kind==TempleWizard.Kind.CHOICE&&step.choices.length==3;cardControls.setVisibility(picking?View.VISIBLE:View.GONE);
        stepHint=text("",12,INK,false);stepHint.setGravity(Gravity.CENTER);stepHint.setBackground(bg(0xf7fff6df,9));stepHint.setPadding(dp(5),dp(3),dp(5),dp(3));add(controls,stepHint,-2,2);stepHint.setVisibility(View.GONE);
        hero.wizardStep(ritualTicket>=0?"小龙正在认真准备哦…":step.prompt+(step.hint==null||step.hint.isEmpty()?"":"\n"+step.hint),!picking,step.kind==TempleWizard.Kind.RESULT,ritualTicket>=0);
        if(step.kind==TempleWizard.Kind.CHOICE){
            int cols=picking?3:step.choices.length<=1?1:2;
            renderedCardColumns=picking?cols:0;
            renderedCardHeight=picking?cardHeight(stage.getWidth(),stage.getHeight()):0;
            for(int i=0;i<step.choices.length;){
                LinearLayout r=row();
                for(int c=0;c<cols&&i<step.choices.length;c++,i++){
                    final int option=i;Runnable choose=currentControl(()->{if(picking)beginCardMotion(option,step.revision);else if(wizard.choose(option,step.revision))showStep();});TextView pick=picking?tarotTile(step.choices[i],choose,renderedCardHeight,option):carved(step.choices[i],choose);
                    weighted(r,pick,picking?renderedCardHeight:64);
                }add(picking?cardControls:controls,r,-2,2);
            }
        }else if(step.kind==TempleWizard.Kind.DATE||step.kind==TempleWizard.Kind.TIME){
            boolean date=step.kind==TempleWizard.Kind.DATE;TempleModel.Moment m=wizard.moment();
            String[] labels=date?new String[]{"年","月","日"}:new String[]{"时","分"};
            int[] values=date?new int[]{m.year,m.month,m.day}:new int[]{m.hour,m.minute};
            LinearLayout fields=row();
            for(int i=0;i<labels.length;i++){
                LinearLayout cell=col();TextView cap=text(labels[i],12,INK,true);cap.setGravity(Gravity.CENTER);add(cell,cap,-2,0);
                EditText number=new EditText(getContext());number.setInputType(2);number.setTextSize(18);number.setTextColor(INK);number.setTypeface(PetFonts.cute(getContext()));number.setPadding(dp(8),dp(3),dp(4),dp(3));number.setText(Integer.toString(values[i]));
                for(java.awt.Component child:number.getComponents())if(child instanceof javax.swing.JTextField)((javax.swing.JTextField)child).setHorizontalAlignment(javax.swing.JTextField.CENTER);number.setContentDescription(labels[i]);number.setBackground(bg(0xfffff5df,10));number.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(i==0&&date?4:2)});
                numbers[i]=number;add(cell,number,43,1);weighted(fields,cell,70);
            }
            add(controls,fields,-2,2);
            TextView next=carved(step.action,currentControl(()->{
                try{
                    int a=Integer.parseInt(numbers[0].getText().toString().trim()),b=Integer.parseInt(numbers[1].getText().toString().trim());
                    boolean ok=date?wizard.setDate(a,b,Integer.parseInt(numbers[2].getText().toString().trim())):wizard.setTime(a,b);
                    if(ok&&wizard.next())showStep();else {stepHint.setText(date?"请填写有效的年月日。":"请填写 0–23 时、0–59 分。");stepHint.setVisibility(View.VISIBLE);stage.doLayout();}
                }catch(NumberFormatException invalid){stepHint.setText("请把数字填写完整。");stepHint.setVisibility(View.VISIBLE);stage.doLayout();}
            }));add(controls,next,68,4);
        }else if(step.kind==TempleWizard.Kind.RITUAL){
            TextView primary=carved(ritualTicket>=0?"小龙准备中…":step.action,currentControl(this::startRitual));
            primary.setEnabled(ritualTicket<0);add(controls,primary,70,4);
        }else if(step.kind==TempleWizard.Kind.RESULT){
            LinearLayout r=row();weighted(r,carved("再看结果",currentControl(this::showResult)),60);
            weighted(r,carved("再来一次",currentControl(()->{clearCurrentResult();wizard.retry();showStep();})),60);add(controls,r,-2,4);
        }
        if(step.index>1&&step.kind!=TempleWizard.Kind.RESULT){
            add(controls,carved("上一步",currentControl(()->{cancelCardMotion();cancelRitual();if(wizard.back()){clearCurrentResult();showStep();}})),50,3);
        }
        stage.doLayout();refreshLayout();
    }
    private void clearCurrentResult(){closeModal();clearReading();analysisText=analysisButton=null;qimenBoard=null;resultPanel=null;resultTitle=resultDetails=null;}
    private void startRitual(){
        if(wizard==null||ritualTicket>=0)return;
        long ticket=wizard.beginRitual();if(ticket<0)return;ritualTicket=ticket;
        showStep();final TempleWizard selected=wizard;
        ritualComplete=()->{if(wizard==selected&&ritualTicket==ticket)finishPendingRitual();};
        ui.postDelayed(ritualComplete,section==1?1500:section==5?1600:1200);
    }
    /** Shared completion path, invoked once by the animation timer. */
    void finishPendingRitual(){
        if(ritualTicket<0||wizard==null)return;long ticket=ritualTicket;ritualTicket=-1;
        if(ritualComplete!=null){ui.removeCallbacks(ritualComplete);ritualComplete=null;}
        TempleWizard.Result result=wizard.finishRitual(ticket);
        if(result==null){showStep();return;}
        clearCurrentResult();acceptReading(result.method,result.raw,result.event);showStep();showResult();
    }
    private void cancelRitual(){
        if(ritualComplete!=null){ui.removeCallbacks(ritualComplete);ritualComplete=null;}
        if(ritualTicket>=0&&wizard!=null)wizard.cancelRitual();ritualTicket=-1;
    }
    TempleWizard.Step wizardStep(){return wizard==null?null:wizard.step();}
    boolean ritualRunning(){return ritualTicket>=0;}
    private void refreshLayout(){requestLayout();invalidate();if(modal!=null)modal.doLayout(); java.awt.Container a=getParent();while(a!=null){if(a instanceof android.widget.ScrollView){((android.widget.ScrollView)a).doLayout();a.repaint();break;}a=a.getParent();}}
    /** Only these program-generated current results are eligible for a separately approved AI reading. */
    private void clearReading(){
        generation++;if(runningAnalysis!=null){runningAnalysis.cancel(true);runningAnalysis=null;}
        reading=null;
        if(analysisText!=null){analysisText.setText("");analysisText.setVisibility(View.GONE);}
        if(analysisButton!=null)analysisButton.setEnabled(false);
    }
    private void acceptReading(String method,String result,ActivityResult event){
        clearReading();
        reading=new TempleAnalysis.Reading(method,result);
        if(event!=null)sink.record(event);
        if(analysisButton!=null)analysisButton.setEnabled(true);
        if(analysisText!=null){analysisText.setText("");analysisText.setVisibility(View.GONE);}
        refreshLayout();
    }
    private void addAnalysisControls(LinearLayout target){
        final TempleAnalysis.Reading chosen=reading;
        analysisButton=button("给小白龙看看",()->{if(reading==chosen)requestAnalysis();});
        analysisButton.setBackground(bg(0xffe8d8ec,13));analysisButton.setEnabled(reading!=null);add(target,analysisButton,42,5);
        TextView hint=text("自愿发送本次结果 · 可能产生 API 费用",10,MUTED,false);hint.setGravity(Gravity.CENTER);add(target,hint,-2,0);
        analysisText=text("",13,INK,false);
        analysisText.setPadding(dp(10),dp(8),dp(10),dp(8));analysisText.setBackground(bg(0xfff6edf6,15));add(target,analysisText,-2,5);analysisText.setVisibility(View.GONE);
    }
    private void requestAnalysis(){
        if(reading==null||runningAnalysis!=null)return;
        final long ticket=++generation;final TempleAnalysis.Reading selected=reading;
        analysisButton.setEnabled(false);analysisText.setVisibility(View.VISIBLE);analysisText.setText("小龙看看哦…");refreshLayout();
        try{
            runningAnalysis=TempleAnalysis.submit(configSource,selected,transport,(reply,error)->ui.post(()->{
                if(ticket!=generation||reading!=selected||analysisText==null)return;
                runningAnalysis=null;analysisButton.setEnabled(true);
                analysisText.setText(reply!=null?"小龙说\n"+reply:(error==null?"解读暂不可用，请重试。":error));
                refreshLayout();
            }));
        }catch(RejectedExecutionException busy){
            runningAnalysis=null;analysisButton.setEnabled(true);analysisText.setText("上一份解读仍在处理中，请稍后再试。");refreshLayout();
        }
    }
    @Override protected void onDetachedFromWindow(){
        // A quick backpack/settings jump temporarily detaches and reuses this exact page.
        // Preserve the local result, date and open modal; stop pending external work, never re-send.
        generation++;
        if(cardMotionRunning()){cancelCardMotion();interrupted=true;}
        if(ritualTicket>=0){cancelRitual();interrupted=true;}
        if(runningAnalysis!=null){runningAnalysis.cancel(true);runningAnalysis=null;
            if(analysisButton!=null)analysisButton.setEnabled(reading!=null);
            if(analysisText!=null){analysisText.setVisibility(View.VISIBLE);analysisText.setText("小龙暂停啦，可以再点一次。");}
        }
        super.onDetachedFromWindow();
    }
    @Override protected void onAttachedToWindow(){
        super.onAttachedToWindow();
        if(interrupted&&wizard!=null){interrupted=false;ui.post(()->{if(wizard!=null)showStep();});}
    }
    private void resetMode(int n){
        controlGeneration++;cancelCardMotion();cancelRitual();clearCurrentResult();wizard=null;hero=null;stage=null;controls=cardControls=null;ruleButton=navButton=null;section=n;body.removeAllViews();
    }
    private void showLobby(){
        resetMode(-1);
        heading("今天想算什么呀？","选一种传统文化小仪式吧。");
        String[] labels={"今日运势","灵签","四柱八字","西方占星","奇门九宫","塔罗三牌"};
        String[] subtitles={"每日灵感小签","十六支灵签","传统四柱","太阳星座","九宫排盘","回顾 · 当下 · 下一步"};
        DesktopCardGrid grid=new DesktopCardGrid(getContext(),cardScale,170,228);
        for(int j=0;j<6;j++){final int n=j;DistrictArtCard card=new DistrictArtCard(getContext(),modeArt.temple(n),labels[n],subtitles[n],true,cardScale);card.setOnClickListener(v->show(n));grid.append(card);}
        add(body,grid,-2,8);refreshLayout();scrollModeTop();
    }
    private boolean sceneMode;
    void openSceneMode(int n){sceneMode=true;show(n);}
    private void show(int n){
        resetMode(n);wizard=new TempleWizard(n,rng);artPrimary(n);showStep();scrollModeTop();
    }
    private void scrollModeTop(){
        java.awt.Container a=getParent();while(a!=null){if(a instanceof ScrollView){((ScrollView)a).scrollTo(0,0);break;}a=a.getParent();}
    }
}
