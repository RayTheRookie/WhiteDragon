package com.peachice.whitedragon;

import android.content.Context;
import android.graphics.Typeface;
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
    private TextView pickerValue;
    private Runnable sceneAction;private android.graphics.Bitmap ritualPlaque,tarotBack;private TempleWizard wizard;private LinearLayout stageControls,cardControls;private TempleStageLayout stageGeometry;private long ritualTicket=-1,ritualDue,wizardUiGeneration;
    private final TempleCardMotion cardMotion=new TempleCardMotion();private android.animation.ValueAnimator cardAnimator;private TempleWizard.Step cardVisualStep;private boolean cardNeedsRender;
    private final Runnable completeRitual=()->finishWizardRitual();
    private static final String[] TITLES={"今日运势 · 主题小笺","摇一支灵签","中华四柱 · 小龙八字","星星的方向 · 占星","奇门遁甲 · 九宫教学盘","塔罗 · 三张牌"};
    private static final String[] RULES={
        "选一个主题，领一张今日灵感。每天同主题固定一张，不需要姓名或生日。",
        "签筒内有16支虚构签文，等概率摇取，不消耗 Tokens。",
        "用公历日期和时刻，按立春、节气月与干支周期计算教学四柱。可用任意虚构日期。",
        "用公历日期与时刻观察近似太阳、月亮的十二星座主题。可用任意虚构日期。",
        "依据节气、符头和三元取阴阳遁、局数，简化盘仅展示传统地盘与本位星门。可用任意虚构日期。",
        "78张牌洗牌，随机无放回抽取三张，各自独立正逆位。位置是回顾、当下、下一步。"};
    private final DistrictModeArt modeArt;
    private TempleModel.Moment date=new TempleModel.Moment(2000,1,1,12,0),chart=TempleModel.Moment.now();
    private TextView output,dateLabel,analysisButton,analysisText;
    private LinearLayout qimenBoard;
    private final TempleAnalysis.ConfigSource configSource;
    private final TempleAnalysis.Transport transport;
    private final ActivityResultSink sink;
    private final Handler ui=new Handler(Looper.getMainLooper());
    private TempleAnalysis.Reading reading;
    private Future<?> runningAnalysis;
    private long generation;

    private int section,topic=0;
    TempleView(Context c){this(c,()->null,r->{});}
    TempleView(Context c,TempleAnalysis.ConfigSource source,ActivityResultSink sink){this(c,source,sink,ChatApi::sendTemple);}
    TempleView(Context c,TempleAnalysis.ConfigSource source,ActivityResultSink sink,TempleAnalysis.Transport transport){
        super(c);this.configSource=source;this.sink=sink;this.transport=transport;this.modeArt=new DistrictModeArt(c);setOrientation(VERTICAL);
        layer=new TempleLayer(c);body=col();body.setBackgroundColor(0xfff7f0ed);layer.addView(body,new FrameLayout.LayoutParams(-1,-1));
        addView(layer,new LinearLayout.LayoutParams(-1,-2,1f));showLobby();
    }
    private final class TempleLayer extends FrameLayout {
        TempleLayer(Context c){super(c);}
        @Override protected void onMeasure(int ws,int hs){
            body.measure(ws,View.MeasureSpec.getMode(hs)==View.MeasureSpec.EXACTLY?hs:View.MeasureSpec.makeMeasureSpec(0,View.MeasureSpec.UNSPECIFIED));
            int w=resolveSize(body.getMeasuredWidth(),ws),h=resolveSize(body.getMeasuredHeight(),hs);
            setMeasuredDimension(w,h);
            if(modal!=null)modal.measure(View.MeasureSpec.makeMeasureSpec(w,View.MeasureSpec.EXACTLY),View.MeasureSpec.makeMeasureSpec(h,View.MeasureSpec.EXACTLY));
        }
    }
    private int dp(float x){return Math.round(x*getResources().getDisplayMetrics().density);}
    private GradientDrawable bg(int c,float rad){GradientDrawable d=new GradientDrawable();d.setColor(c);d.setCornerRadius(dp(rad));return d;}
    private TextView text(String s,float size,int color,boolean bold){TextView t=new TextView(getContext());t.setText(s);t.setTextSize(size);t.setTextColor(color);if(bold)t.setTypeface(Typeface.DEFAULT,Typeface.BOLD);t.setPadding(dp(4),dp(4),dp(4),dp(4));return t;}
    private TextView button(String s,Runnable action){TextView t=text(s,14,INK,true);t.setGravity(Gravity.CENTER);t.setPadding(dp(6),dp(5),dp(6),dp(5));t.setBackground(bg(PINK,13));PressFeedback.bind(t,v->action.run());return t;}
    private LinearLayout col(){LinearLayout l=new LinearLayout(getContext());l.setOrientation(VERTICAL);return l;}
    private LinearLayout row(){LinearLayout l=new LinearLayout(getContext());l.setOrientation(HORIZONTAL);l.setGravity(Gravity.CENTER_VERTICAL);return l;}
    private void weighted(LinearLayout l,View v,int h){LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(0,h<0?h:dp(h),1);p.leftMargin=dp(2);p.rightMargin=dp(2);p.topMargin=dp(2);p.bottomMargin=dp(2);l.addView(v,p);}
    private void add(LinearLayout l,View v,int h,int top){LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,h<0?h:dp(h));p.topMargin=dp(top);l.addView(v,p);}
    private void heading(String s,String sub){add(body,text(s,19,ACCENT,true),-2,1);add(body,text(sub,13,MUTED,false),-2,4);}
    private void resultBox(String s){output=text(s,14,INK,true);output.setPadding(dp(11),dp(12),dp(11),dp(12));output.setBackground(bg(CREAM,15));}
    private void detach(View v){if(v.getParent() instanceof android.view.ViewGroup)((android.view.ViewGroup)v.getParent()).removeView(v);}
    private void closeModal(){
        hideKeyboard();
        if(modal!=null){layer.removeView(modal);modal=null;body.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_AUTO);}pickerValue=null;refreshLayout();
    }
    private void hideKeyboard(){
        try{
            android.view.inputmethod.InputMethodManager imm=(android.view.inputmethod.InputMethodManager)getContext().getSystemService(Context.INPUT_METHOD_SERVICE);
            if(imm!=null&&getWindowToken()!=null)imm.hideSoftInputFromWindow(getWindowToken(),0);
            View focus=getRootView().findFocus();if(focus instanceof android.widget.EditText)focus.clearFocus();
        }catch(RuntimeException ignored){}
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
            @Override protected void onMeasure(int ws,int hs){
                int w=View.MeasureSpec.getSize(ws),h=View.MeasureSpec.getSize(hs);
                int pw=Math.max(1,Math.min(dp(460),w-dp(16))),ph=Math.max(1,h-dp(16));
                int inner=Math.max(1,pw-dp(20));
                bar.measure(View.MeasureSpec.makeMeasureSpec(inner,View.MeasureSpec.EXACTLY),View.MeasureSpec.makeMeasureSpec(0,View.MeasureSpec.UNSPECIFIED));
                content.measure(View.MeasureSpec.makeMeasureSpec(inner,View.MeasureSpec.EXACTLY),View.MeasureSpec.makeMeasureSpec(0,View.MeasureSpec.UNSPECIFIED));
                int fit=Math.min(ph,bar.getMeasuredHeight()+content.getMeasuredHeight()+dp(16));
                panel.measure(View.MeasureSpec.makeMeasureSpec(pw,View.MeasureSpec.EXACTLY),View.MeasureSpec.makeMeasureSpec(Math.max(1,fit),View.MeasureSpec.EXACTLY));
                setMeasuredDimension(w,h);
            }
        };
        modal.setBackgroundColor(0x88514263);modal.setClickable(true);
        modal.addView(panel,new FrameLayout.LayoutParams(-2,-2,Gravity.CENTER));
        layer.addView(modal,new FrameLayout.LayoutParams(-1,-1));body.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);refreshLayout();scrollModeTop();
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
    private String conciseResult(String raw){
        // Keep the complete local calculation and private isolated API payload unchanged.
        if(section==0||section==1||section==2||section==3||section==4){
            int end=raw.lastIndexOf('\n');if(end>0)return raw.substring(0,end);
        }
        return raw.trim();
    }
    private void showResult(){
        if(output==null)return;
        if(resultPanel==null){
            resultPanel=col();resultTitle=text("",17,ACCENT,true);resultTitle.setGravity(Gravity.CENTER);
            add(resultPanel,resultTitle,-2,2);
            resultDetails=text("",13,INK,false);resultDetails.setPadding(dp(10),dp(6),dp(10),dp(6));resultDetails.setBackground(bg(CREAM,14));
            add(resultPanel,resultDetails,-2,3);
            if(qimenBoard!=null){detach(qimenBoard);add(resultPanel,qimenBoard,-2,4);}
            addAnalysisControls(resultPanel);
        }
        String brief=wizard!=null?output.getText().toString().trim():conciseResult(output.getText().toString());int first=brief.indexOf('\n');
        resultTitle.setText(first<0?brief:brief.substring(0,first));
        resultDetails.setText(first<0?"":brief.substring(first+1).trim());resultDetails.setVisibility(first<0?View.GONE:View.VISIBLE);
        showModal("小龙的仪式结果",resultPanel);
    }
    private void performed(){if(hero!=null)hero.react();showResult();}
    private void artPrimary(int mode){
        LinearLayout header=row();TextView title=text(TITLES[mode],17,ACCENT,true);header.addView(title,new LinearLayout.LayoutParams(0,-2,1));
        TextView info=button("i",this::showRules);info.setContentDescription("仪式说明");header.addView(info,new LinearLayout.LayoutParams(dp(40),dp(40)));add(body,header,-2,0);
        hero=new TempleIllustrationView(getContext(),mode);PressFeedback.bind(hero,v->{if(sceneAction!=null)sceneAction.run();});LinearLayout.LayoutParams artParams=new LinearLayout.LayoutParams(-1,-2,1f);artParams.topMargin=dp(1);body.addView(hero,artParams);
    }
    private void refreshLayout(){requestLayout();invalidate();    }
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
        analysisButton=button("给小白龙看看",this::requestAnalysis);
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
                analysisText.setText(reply!=null?"小龙说（仅供娱乐）\n"+reply:(error==null?"解读暂不可用，请重试。":error));
                refreshLayout();
            }));
        }catch(RejectedExecutionException busy){
            runningAnalysis=null;analysisButton.setEnabled(true);analysisText.setText("上一份解读仍在处理中，请稍后再试。");refreshLayout();
        }
    }
    @Override protected void onDetachedFromWindow(){
        cancelCardMotion(false);ui.removeCallbacks(completeRitual);
        // A quick backpack/settings jump temporarily detaches and reuses this exact page.
        // Preserve the local result, date and open modal; stop pending external work, never re-send.
        generation++;
        if(runningAnalysis!=null){runningAnalysis.cancel(true);runningAnalysis=null;
            if(analysisButton!=null)analysisButton.setEnabled(reading!=null);
            if(analysisText!=null){analysisText.setVisibility(View.VISIBLE);analysisText.setText("小龙暂停啦，可以再点一次。");}
        }
        super.onDetachedFromWindow();
    }
    @Override protected void onAttachedToWindow(){super.onAttachedToWindow();if(cardNeedsRender&&wizard!=null){cardNeedsRender=false;showWizardStep();}if(ritualTicket>=0){ui.removeCallbacks(completeRitual);ui.postDelayed(completeRitual,Math.max(0,ritualDue-android.os.SystemClock.uptimeMillis()));}}
    private void resetMode(int n){
        cancelCardMotion(false);cardNeedsRender=false;ui.removeCallbacks(completeRitual);ritualTicket=-1;wizardUiGeneration++;wizard=null;stageControls=null;cardControls=null;stageGeometry=null;
        closeModal();clearReading();analysisButton=analysisText=output=null;qimenBoard=null;resultPanel=null;hero=null;sceneAction=null;dateLabel=null;section=n;body.removeAllViews();
    }
    private void showLobby(){
        resetMode(-1);
        heading("选择今日仪式","想看看哪一项呀？小龙陪你。");
        String[] labels={"今日运势","灵签","四柱八字","西方占星","奇门九宫","塔罗三牌"};
        String[] subtitles={"每日主题小笺","十六支灵签","公历推四柱","太阳月亮星座","节气九宫简盘","三牌 · 正逆位"};
        for(int i=0;i<6;i+=2){
            LinearLayout r=row();
            for(int j=i;j<i+2;j++){
                final int n=j;
                DistrictArtCard card=new DistrictArtCard(getContext(),modeArt.temple(n),labels[n],subtitles[n],true,1f);
                PressFeedback.bind(card,v->show(n));weighted(r,card,-2);
            }
            add(body,r,-2,8);
        }
        refreshLayout();scrollModeTop();
    }
    private boolean sceneMode;
    void openSceneMode(int n){sceneMode=true;show(n);}
    private void show(int n){
        resetMode(n);
        if(!sceneMode)add(body,button("‹ 返回祈愿寺",this::showLobby),38,2);
        wizard=new TempleWizard(n,rng);buildWizardScene(n);showWizardStep();
        refreshLayout();scrollModeTop();
    }
    /** Native controls are children of the illustrated scene, never a second form below it. */
    private void buildWizardScene(int mode){
        FrameLayout stage=new FrameLayout(getContext()){
            @Override protected void onMeasure(int ws,int hs){
                int w=MeasureSpec.getSize(ws);if(w<1)w=dp(340);
                int wd=Math.round(w/getResources().getDisplayMetrics().density);
                TempleWizard.Step step=cardMotion.outgoing()&&cardVisualStep!=null?cardVisualStep:wizard.step();boolean picking=section==5&&step.kind==TempleWizard.Kind.CHOICE&&step.choices.length==3;
                int rows=step.kind==TempleWizard.Kind.CHOICE&&!picking?(step.choices.length+1)/2:step.kind==TempleWizard.Kind.RESULT||!picking&&ritualTicket<0?1:0;
                int controls=rows*64+(step.index>1&&step.kind!=TempleWizard.Kind.RESULT&&ritualTicket<0?52:0)+8;
                TempleStageLayout g=new TempleStageLayout(wd,picking,controls);stageGeometry=g;
                if(stageControls!=null){FrameLayout.LayoutParams lp=(FrameLayout.LayoutParams)stageControls.getLayoutParams();lp.width=dp(g.controlWidth);lp.topMargin=dp(g.controlY);lp.leftMargin=dp(g.controlX);}
                if(cardControls!=null){FrameLayout.LayoutParams lp=(FrameLayout.LayoutParams)cardControls.getLayoutParams();lp.width=dp(g.cardWidth);lp.topMargin=dp(g.cardY);lp.leftMargin=dp(g.cardX);}
                if(hero!=null)hero.stageGeometry(g);
                int h=resolveSize(dp(g.height),hs);
                super.onMeasure(MeasureSpec.makeMeasureSpec(w,MeasureSpec.EXACTLY),MeasureSpec.makeMeasureSpec(h,MeasureSpec.EXACTLY));
            }
        };
        TownAssets art=new TownAssets(getContext());android.graphics.Bitmap plaque=art.image("temple_ritual_button.png");if(plaque!=null&&plaque.getWidth()%3==0)ritualPlaque=android.graphics.Bitmap.createBitmap(plaque,0,0,plaque.getWidth()/3,plaque.getHeight());tarotBack=mode==5?art.image("temple_tarot_back.png"):null;if(mode==5&&tarotBack==null)tarotBack=art.image("blackjack_card_back.png");hero=new TempleIllustrationView(getContext(),mode);stage.addView(hero,new FrameLayout.LayoutParams(-1,-1));
        TextView info=button("i",this::showRules);info.setContentDescription("仪式说明");
        FrameLayout.LayoutParams ip=new FrameLayout.LayoutParams(dp(34),dp(34),Gravity.TOP|Gravity.RIGHT);ip.setMargins(dp(5),dp(5),dp(5),0);stage.addView(info,ip);
        stageControls=col();stageControls.setGravity(Gravity.CENTER);stageControls.setPadding(dp(2),dp(2),dp(2),dp(2));
        stage.addView(stageControls,new FrameLayout.LayoutParams(-1,-2,Gravity.TOP|Gravity.LEFT));
        cardControls=col();cardControls.setClipChildren(false);cardControls.setClipToPadding(false);cardControls.setGravity(Gravity.CENTER);cardControls.setPadding(dp(2),dp(2),dp(2),dp(2));
        stage.addView(cardControls,new FrameLayout.LayoutParams(-1,-2,Gravity.TOP|Gravity.LEFT));
        stage.addOnLayoutChangeListener((v,l,t,r,b,ol,ot,or,ob)->{if(r-l!=or-ol&&cardMotion.active()){cancelCardMotion(false);final TempleWizard expected=wizard;final long ticket=wizardUiGeneration;post(()->{if(currentWizardUi(expected,ticket)){cardNeedsRender=false;showWizardStep();}});return;}if(wizard!=null&&section==5&&wizard.step().kind==TempleWizard.Kind.CHOICE&&wizard.step().choices.length==3&&r-l!=or-ol){final TempleWizard expected=wizard;final long ticket=wizardUiGeneration;post(()->{if(currentWizardUi(expected,ticket))showWizardStep();});}});
        body.addView(stage,new LinearLayout.LayoutParams(-1,-2));resultBox("");
    }
    private TextView ritualButton(String label,Runnable run){
        TextView v=button(label,run);v.setTypeface(PetFonts.cute(getContext()),Typeface.BOLD);v.setTextSize(17);v.setMaxLines(2);v.setGravity(Gravity.CENTER);
        GradientDrawable d=bg(0xfffdf1d7,15);d.setStroke(dp(1),0xffc89d8b);v.setBackground(d);v.setElevation(dp(2));if(ritualPlaque!=null){android.graphics.drawable.BitmapDrawable plaque=new android.graphics.drawable.BitmapDrawable(getResources(),ritualPlaque);v.addOnLayoutChangeListener((view,l,t,r,b,ol,ot,or,ob)->{float ratio=(r-l)/(float)Math.max(1,b-t),artRatio=ritualPlaque.getWidth()/(float)ritualPlaque.getHeight();android.graphics.drawable.Drawable desired=ratio>=artRatio*.88f&&ratio<=artRatio*1.12f?plaque:d;if(v.getBackground()!=desired){v.setBackground(desired);v.setPadding(dp(6),dp(5),dp(6),dp(5));}});}return v;
    }

    private View tarotCard(String label,boolean selected,Runnable action){
        LinearLayout card=col();card.setGravity(Gravity.CENTER);card.setPadding(dp(1),dp(1),dp(1),dp(1));card.setContentDescription(label);
        ImageView image=new ImageView(getContext());image.setImageBitmap(tarotBack);image.setScaleType(ImageView.ScaleType.FIT_CENTER);image.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        card.addView(image,new LinearLayout.LayoutParams(-1,0,1f));
        PressFeedback.bind(card,v->action.run());if(selected){card.setEnabled(false);card.setAlpha(.42f);}return card;
    }
    /** Each rendered step grants its controls a one-step identity. A delayed
     * press cannot act on a later step, a new ritual or another picker. */
    private boolean currentWizardUi(TempleWizard expected,long ticket){
        return isAttachedToWindow()&&wizard==expected&&wizardUiGeneration==ticket&&ritualTicket<0&&!cardMotion.active();
    }
    private Runnable guardedWizard(Runnable action){
        final TempleWizard expected=wizard;final long ticket=wizardUiGeneration;
        return ()->{if(currentWizardUi(expected,ticket))action.run();};
    }
    private void showWizardStep(){
        if(wizard==null||stageControls==null)return;wizardUiGeneration++;TempleWizard.Step step=wizard.step();
        stageControls.removeAllViews();cardControls.removeAllViews();hero.tarotPicking(section==5&&step.kind==TempleWizard.Kind.CHOICE&&step.choices.length==3);hero.wizardPrompt(ritualTicket>=0?new String[]{"小签准备好啦……","沙沙沙，签筒摇起来啦！","让我排好四柱呀。","星盘正在转动呢。","九宫慢慢排好啦。","翻开选中的三张牌吧！"}[section]:step.prompt+(step.hint==null||step.hint.isEmpty()?"":" "+step.hint));hero.ritualPhase(step.kind==TempleWizard.Kind.RESULT?2:ritualTicket>=0?1:0);
        if(ritualTicket>=0)return;
        if(step.kind==TempleWizard.Kind.RESULT){
            LinearLayout r=row();weighted(r,ritualButton("查看结果",guardedWizard(this::showResult)),58);weighted(r,ritualButton("再来一次",guardedWizard(()->{clearReading();resultPanel=null;analysisButton=analysisText=null;qimenBoard=null;wizard.retry();showWizardStep();})),58);add(stageControls,r,-2,0);return;
        }
        if(step.kind==TempleWizard.Kind.CHOICE){
            String[] choices=step.choices;
            boolean cards=section==5&&choices.length==3;int cols=cards?3:choices.length>4?3:2;int cardRow=stageGeometry==null?108:stageGeometry.cardRow;
            for(int i=0;i<choices.length;i+=cols){LinearLayout r=row();
                for(int j=i;j<Math.min(i+cols,choices.length);j++){
                    final int option=j;boolean already=false;
                    Runnable choose=guardedWizard(()->{if(cards){startCardMotion(option);}else if(wizard.choose(option,step.revision))showWizardStep();});
                    if(cards&&tarotBack!=null)weighted(r,tarotCard(choices[j],already,choose),cardRow);
                    else{TextView cell=ritualButton(choices[j],choose);if(already){cell.setEnabled(false);cell.setAlpha(.45f);}weighted(r,cell,58);}
                }
                if(cards){r.setClipChildren(false);r.setClipToPadding(false);}add(cards?cardControls:stageControls,r,-2,0);
            }
        }else if(step.kind==TempleWizard.Kind.DATE||step.kind==TempleWizard.Kind.TIME){
            add(stageControls,ritualButton(step.action==null||step.action.isEmpty()?(step.kind==TempleWizard.Kind.DATE?"选择日期":"选择时刻"):step.action,guardedWizard(this::wizardPicker)),58,0);
        }else if(step.kind==TempleWizard.Kind.RITUAL){
            add(stageControls,ritualButton(step.action,guardedWizard(this::startWizardRitual)),58,0);
        }

        if(step.index>1){TextView previous=ritualButton("上一步",guardedWizard(()->{if(wizard.back())showWizardStep();}));add(stageControls,previous,46,2);}
        stageControls.requestLayout();invalidate();
    }
    private android.widget.NumberPicker wheel(int low,int high,int value){
        android.widget.NumberPicker pick=new android.widget.NumberPicker(getContext());pick.setMinValue(low);pick.setMaxValue(high);pick.setWrapSelectorWheel(false);pick.setValue(Math.max(low,Math.min(high,value)));pick.setDescendantFocusability(android.view.ViewGroup.FOCUS_BLOCK_DESCENDANTS);return pick;
    }
    private void wizardPicker(){
        if(wizard==null)return;final TempleWizard expected=wizard;final long ticket=wizardUiGeneration;final TempleWizard.Step step=wizard.step();final TempleModel.Moment m=wizard.moment();final FrameLayout[] pickerOwner={null};
        final LinearLayout content=col(),r=row();
        if(step.kind==TempleWizard.Kind.DATE){
            final android.widget.NumberPicker y=wheel(1900,2099,m.year),mo=wheel(1,12,m.month),day=wheel(1,TempleModel.Moment.days(m.year,m.month),m.day);
            final Runnable clamp=()->{int max=TempleModel.Moment.days(y.getValue(),mo.getValue());if(day.getValue()>max)day.setValue(max);day.setMaxValue(max);};
            y.setOnValueChangedListener((p,a,b)->clamp.run());mo.setOnValueChangedListener((p,a,b)->clamp.run());
            LinearLayout labels=row();for(String label:new String[]{"年","月","日"}){TextView v=text(label,13,INK,true);v.setGravity(Gravity.CENTER);weighted(labels,v,32);}add(content,labels,-2,0);
            weighted(r,y,145);weighted(r,mo,145);weighted(r,day,145);add(content,r,-2,2);
            add(content,ritualButton("确认日期",()->{if(modal==pickerOwner[0]&&modal!=null&&currentWizardUi(expected,ticket)&&wizard.step().kind==TempleWizard.Kind.DATE&&wizard.setDate(y.getValue(),mo.getValue(),day.getValue())&&wizard.next()){closeModal();showWizardStep();}}),56,5);
        }else if(step.kind==TempleWizard.Kind.TIME){
            android.widget.NumberPicker h=wheel(0,23,m.hour),min=wheel(0,59,m.minute);
            LinearLayout labels=row();for(String label:new String[]{"小时（24小时制）","分钟"}){TextView v=text(label,13,INK,true);v.setGravity(Gravity.CENTER);weighted(labels,v,32);}add(content,labels,-2,0);
            weighted(r,h,145);weighted(r,min,145);add(content,r,-2,2);
            add(content,ritualButton("确认时刻",()->{if(modal==pickerOwner[0]&&modal!=null&&currentWizardUi(expected,ticket)&&wizard.step().kind==TempleWizard.Kind.TIME&&wizard.setTime(h.getValue(),min.getValue())&&wizard.next()){closeModal();showWizardStep();}}),56,5);
        }else return;
        showModal(step.prompt,content);pickerOwner[0]=modal;
    }
    private View[] cardTiles(){
        if(cardControls==null||cardControls.getChildCount()!=1||!(cardControls.getChildAt(0) instanceof LinearLayout))return new View[0];
        LinearLayout row=(LinearLayout)cardControls.getChildAt(0);View[] views=new View[row.getChildCount()];for(int i=0;i<views.length;i++)views[i]=row.getChildAt(i);return views;
    }
    private void cardFrame(View v,TempleCardMotion.Frame f){
        v.setAlpha(f.alpha);v.setScaleX(f.scale);v.setScaleY(f.scale);v.setTranslationX(dp(f.x));v.setTranslationY(dp(f.y));v.setRotation(f.rotation);v.setTranslationZ(dp(f.elevation));
    }
    private void resetCardFrames(){
        for(View v:cardTiles()){v.setAlpha(1);v.setScaleX(1);v.setScaleY(1);v.setTranslationX(0);v.setTranslationY(0);v.setRotation(0);v.setTranslationZ(0);}
        if(stageControls!=null){stageControls.setAlpha(1);stageControls.setTranslationY(0);}
    }
    private void cancelCardMotion(boolean render){
        if(!cardMotion.active()&&cardAnimator==null)return;
        cardMotion.cancel();cardVisualStep=null;wizardUiGeneration++;android.animation.ValueAnimator old=cardAnimator;cardAnimator=null;if(old!=null)old.cancel();
        resetCardFrames();
        if(render&&wizard!=null&&isAttachedToWindow()){cardNeedsRender=false;showWizardStep();}
        else cardNeedsRender=wizard!=null;
    }
    private void startCardMotion(int option){
        if(wizard==null||cardMotion.active()||!isAttachedToWindow())return;
        final TempleWizard expected=wizard;final TempleWizard.Step before=wizard.step();final View[] prior=cardTiles();
        if(prior.length!=3)return;
        final long ticket=cardMotion.begin(expected,option);if(ticket<0)return;
        cardVisualStep=before;wizardUiGeneration++;for(View v:prior){v.animate().cancel();v.setScaleX(1);v.setScaleY(1);}
        hero.wizardPrompt(expected.selectedCards().length==3?"最后一张收好啦，准备揭晓！":"好，这张收下啦！");
        // Elevation makes the chosen art card visibly lift above its neighbours.
        cardAnimator=android.animation.ValueAnimator.ofFloat(0f,1f);cardAnimator.setDuration(TempleCardMotion.DURATION_MS);cardAnimator.setInterpolator(new android.view.animation.LinearInterpolator());
        cardAnimator.addUpdateListener(a->{
            if(!cardMotion.valid(ticket,expected)||wizard!=expected||!isAttachedToWindow())return;
            float p=(Float)a.getAnimatedValue();
            if(cardMotion.outgoing()&&p<TempleCardMotion.SWAP){
                for(int i=0;i<prior.length;i++)cardFrame(prior[i],TempleCardMotion.outgoing(p,i,option));
            }else{
                if(cardMotion.swap(ticket,expected,p)){
                    cardVisualStep=null;showWizardStep();stageControls.setAlpha(0);stageControls.setTranslationY(dp(14));
                }
                View[] entered=cardTiles();for(int i=0;i<entered.length;i++)cardFrame(entered[i],TempleCardMotion.incoming(p,i));
                TempleCardMotion.Frame f=TempleCardMotion.incoming(p,0);stageControls.setAlpha(f.alpha);stageControls.setTranslationY(dp(14*(1-f.alpha)));
            }
        });
        cardAnimator.addListener(new android.animation.AnimatorListenerAdapter(){
            @Override public void onAnimationEnd(android.animation.Animator a){
                if(!cardMotion.valid(ticket,expected)||wizard!=expected)return;
                if(cardMotion.swap(ticket,expected,1)){cardVisualStep=null;showWizardStep();}
                cardMotion.finish(ticket,expected);cardAnimator=null;cardVisualStep=null;resetCardFrames();
            }
        });
        cardAnimator.start();
    }
    private void startWizardRitual(){
        if(wizard==null||ritualTicket>=0)return;long ticket=wizard.beginRitual();if(ticket<0)return;
        ritualTicket=ticket;ritualDue=android.os.SystemClock.uptimeMillis()+1450;showWizardStep();
        ui.removeCallbacks(completeRitual);ui.postDelayed(completeRitual,1450);
    }
    private void finishWizardRitual(){
        if(wizard==null||ritualTicket<0||!isAttachedToWindow())return;long ticket=ritualTicket;ritualTicket=-1;
        TempleWizard.Result result=wizard.finishRitual(ticket);if(result==null){showWizardStep();return;}
        output.setText(result.display);qimenBoard=null;
        if(result.qimen!=null){qimenBoard=col();TempleModel.Qimen q=result.qimen;int[][] luo={{4,9,2},{3,5,7},{8,1,6}};
            for(int[] rr:luo){LinearLayout row=row();for(int cell:rr){TextView t=text(q.cell(cell),12,INK,true);t.setGravity(Gravity.CENTER);t.setBackground(bg(cell==q.chiefPalace?0xffead0ca:CREAM,10));weighted(row,t,66);}add(qimenBoard,row,-2,2);}
        }
        acceptReading(result.method,result.raw,result.event);showWizardStep();showResult();
    }
    private void scrollModeTop(){
        post(()->{android.view.ViewParent a=getParent();while(a!=null){if(a instanceof android.widget.ScrollView){((android.widget.ScrollView)a).scrollTo(0,0);break;}a=a.getParent();}});
    }

    private void daily(){
        String[] labels={"学习","工作","日常","关系"};
        LinearLayout row=row();for(int i=0;i<4;i++){final int t=i;weighted(row,button(labels[i],()->{topic=t;todayPrompt(true);performed();}),42);}add(body,row,-2,3);
        resultBox("");todayPrompt(false);
        sceneAction=()->{todayPrompt(true);performed();};
        add(body,button("领取今日小笺",sceneAction),43,3);
    }
    private void todayPrompt(boolean selected){
        TempleModel.Moment now=TempleModel.Moment.now();
        Random daily=new Random(now.jdn()*37L+topic*133L);
        int hint=daily.nextInt(ActivityResult.dailyHintCount(topic));
        String local="今日主题 · "+ActivityResult.dailyTopic(topic)+"\n"+ActivityResult.dailyHint(topic,hint)+"\n（每天同主题一张固定灵感笺）";
        output.setText(local);acceptReading("daily",local,selected?ActivityResult.templeDaily(topic,hint):null);
    }
    private void slip(){
        resultBox("小庙的签筒在等你，点一下抽签。");
        sceneAction=()->{TempleModel.Slip v=TempleModel.drawSlip(rng);String local=v.format();output.setText(local);acceptReading("slip",local,ActivityResult.temple("slip","completed",v.id+1));performed();};
        add(body,button("摇签筒 · 抽一签",sceneAction),44,4);
    }
    private TempleModel.Moment moment(){return section==4?chart:date;}
    private void change(int field,int amount){
        if(section==4)chart=chart.shift(field,amount);else date=date.shift(field,amount);
        refreshMoment();dateChanged();
    }
    private void dateChanged(){clearReading();if(output!=null)output.setText("时刻已更新，请重新生成本地结果。");if(qimenBoard!=null)qimenBoard.removeAllViews();refreshLayout();}
    private void refreshMoment(){if(dateLabel!=null)dateLabel.setText(moment().format());if(pickerValue!=null)pickerValue.setText(moment().format());}
    private void dateControls(){
        LinearLayout bar=row();dateLabel=text("",14,INK,true);dateLabel.setGravity(Gravity.CENTER);dateLabel.setBackground(bg(CREAM,13));bar.addView(dateLabel,new LinearLayout.LayoutParams(0,dp(44),1));
        bar.addView(button("选择时刻",this::showDatePicker),new LinearLayout.LayoutParams(dp(94),dp(44)));add(body,bar,-2,4);refreshMoment();
    }
    private void showDatePicker(){
        LinearLayout content=col();TextView value=text(moment().format(),15,INK,true);value.setGravity(Gravity.CENTER);value.setBackground(bg(CREAM,13));add(content,value,44,3);
        String[] fields={"年份","月份","日期","小时","分钟"};int[] steps={1,1,1,1,5};
        for(int i=0;i<5;i++){
            final int f=i,step=steps[i];LinearLayout row=row();TextView name=text(fields[i],13,INK,true);weighted(row,name,38);
            if(i==0)weighted(row,button("−10",()->change(f,-10)),38);
            weighted(row,button("−"+step,()->change(f,-step)),38);weighted(row,button("+"+step,()->change(f,step)),38);
            if(i==0)weighted(row,button("+10",()->change(f,10)),38);
            add(content,row,-2,2);
        }
        add(content,button("使用当前北京时间",()->{if(section==4)chart=TempleModel.Moment.now();else date=TempleModel.Moment.now();refreshMoment();dateChanged();}),40,4);
        
        add(content,button("完成",this::closeModal),43,4);
        showModal("选择公历时刻",content);pickerValue=value;
    }
    private void birth(){
        dateControls();resultBox("选好时刻，看看文化小卡。");
        sceneAction=this::showDatePicker;
        add(body,button(section==2?"推算四柱":"绘制星座小卡",()->{String method=section==2?"bazi":"astrology";String local=section==2?TempleModel.bazi(date):TempleModel.astrology(date);output.setText(local);acceptReading(method,local,ActivityResult.temple(method,"completed"));performed();}),44,4);
    }
    private void qimen(){
        dateControls();sceneAction=this::showDatePicker;
        add(body,button("排一张九宫简盘",()->{renderQimen();performed();}),44,4);
        resultBox("选好时间后点击排盘。");qimenBoard=col();
    }
    private void renderQimen(){
        TempleModel.Qimen q=TempleModel.qimen(chart);output.setText(q.heading()+"\n"+q.summary());
        qimenBoard.removeAllViews();StringBuilder analysis=new StringBuilder(q.heading()).append("\n").append(q.summary());
        int[][] luo={{4,9,2},{3,5,7},{8,1,6}};
        for(int[] rr:luo){LinearLayout row=row();for(int cell:rr){String local=q.cell(cell);TextView t=text(local,12,INK,true);t.setGravity(Gravity.CENTER);t.setBackground(bg(cell==q.chiefPalace?0xffead0ca:CREAM,10));weighted(row,t,66);analysis.append("\n").append(local);}add(qimenBoard,row,-2,2);}
        // No raw date/time or Qimen chart persist to chat; only the public method completion.
        acceptReading("qimen",analysis.toString(),ActivityResult.temple("qimen","completed"));
    }
    private void tarot(){
        resultBox("愿你今天有一点新灵感。");
        sceneAction=()->{
            TempleModel.Card[] chosen=TempleModel.tarot(rng);String[] positions={"回顾","当下","下一步"};StringBuilder local=new StringBuilder();String[] symbols=new String[3];
            for(int i=0;i<3;i++){
                TempleModel.Card v=chosen[i];symbols[i]=v.name()+(v.reversed?"逆位":"正位");
                String one=positions[i]+" · "+v.name()+"（"+(v.reversed?"逆":"正")+"位）\n"+v.meaning();local.append(one).append("\n\n");
            }
            output.setText(local.toString());acceptReading("tarot",local.toString(),ActivityResult.templeSymbols("tarot","completed",symbols));performed();
        };
        add(body,button("洗牌并抽三张",sceneAction),44,4);
    }
}
