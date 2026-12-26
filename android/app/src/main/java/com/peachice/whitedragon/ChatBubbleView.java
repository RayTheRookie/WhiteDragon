package com.peachice.whitedragon;
import android.content.Context;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.text.InputFilter;
import android.text.InputType;
import android.view.*;
import android.view.inputmethod.EditorInfo;
import android.widget.*;
import org.json.JSONArray;
import org.json.JSONObject;
/** Native focusable dragon-themed chat overlay, not an embedded browser. */
final class ChatBubbleView extends FrameLayout {
    interface Listener{void send(String text);void close();void settings();void clearHistory();}
    private final Listener listener;
    private final LinearLayout messages;
    private final ScrollView scroll;
    private final EditText composer;
    private final TextView status,send,nameText;private final String tier;
    private final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path tail=new Path();
    private boolean busy,configured;private final int bubbleSkin,bubbleFont;private float anchorX=Float.NaN,anchorY=Float.NaN;private View actionCard;
    ChatBubbleView(Context c,Bitmap portrait,String tier,String nickname,boolean configured,JSONArray history,boolean busy,int skin,int font,Listener listener){
        super(c);this.listener=listener;this.tier=tier;this.configured=configured;this.bubbleSkin=skin;this.bubbleFont=font;
        setWillNotDraw(false);setClipChildren(false);setClipToPadding(false);setPadding(dp(14),dp(14),dp(14),dp(14));
        LinearLayout card=new LinearLayout(c);card.setOrientation(LinearLayout.VERTICAL);card.setBackground(shape(0xfffffaff,21));card.setClipToOutline(true);card.setElevation(dp(8));
        addView(card,new FrameLayout.LayoutParams(-1,-1));
        LinearLayout header=new LinearLayout(c);header.setGravity(Gravity.CENTER_VERTICAL);header.setPadding(dp(9),dp(6),dp(6),dp(6));
        GradientDrawable gradient=new GradientDrawable(GradientDrawable.Orientation.TL_BR,new int[]{0xff7752b3,0xffba95d2});gradient.setCornerRadius(dp(17));header.setBackground(gradient);
        ImageView picture=new ImageView(c);picture.setImageBitmap(portrait);picture.setScaleType(ImageView.ScaleType.FIT_CENTER);picture.setBackground(shape(0x30ffffff,11));header.addView(picture,new LinearLayout.LayoutParams(dp(42),dp(44)));
        LinearLayout title=new LinearLayout(c);title.setOrientation(LinearLayout.VERTICAL);title.setPadding(dp(7),0,0,0);
        nameText=text("",15,Color.WHITE,true);nameText.setSingleLine(true);nameText.setEllipsize(android.text.TextUtils.TruncateAt.END);setNickname(nickname);title.addView(nameText);status=text(configured?"小龙的悄悄话":"尚未连接模型",10,0xfff8ebff,false);title.addView(status);
        header.addView(title,new LinearLayout.LayoutParams(0,-2,1));
        TextView gear=button("⚙",0x33ffffff,Color.WHITE);gear.setContentDescription("聊天 API 设置");header.addView(gear,new LinearLayout.LayoutParams(dp(34),dp(36)));PressFeedback.bind(gear,v->listener.settings());
        TextView close=button("×",0x33ffffff,Color.WHITE);close.setContentDescription("收起聊天");LinearLayout.LayoutParams cp=new LinearLayout.LayoutParams(dp(34),dp(36));cp.leftMargin=dp(4);header.addView(close,cp);PressFeedback.bindNavigation(close,v->listener.close());card.addView(header,new LinearLayout.LayoutParams(-1,dp(57)));
        LinearLayout note=new LinearLayout(c);note.setGravity(Gravity.CENTER_VERTICAL);note.setPadding(dp(10),dp(2),dp(9),dp(2));
        TextView hint=text("GPT小白龙 · 私人桌宠",10,0xff9a83ad,false);note.addView(hint,new LinearLayout.LayoutParams(0,-2,1));TextView clear=button("清空",0xfff2e9f8,0xff8b70a4);clear.setTextSize(10);note.addView(clear,new LinearLayout.LayoutParams(dp(43),dp(24)));PressFeedback.bind(clear,v->listener.clearHistory());card.addView(note);
        scroll=new ScrollView(c);scroll.setFillViewport(true);scroll.setVerticalScrollBarEnabled(false);scroll.setBackgroundColor(0xfffbf6ff);
        messages=new LinearLayout(c);messages.setOrientation(LinearLayout.VERTICAL);messages.setPadding(dp(10),dp(6),dp(10),dp(8));scroll.addView(messages,new ScrollView.LayoutParams(-1,-2));card.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
        LinearLayout bottom=new LinearLayout(c);bottom.setGravity(Gravity.CENTER_VERTICAL);bottom.setPadding(dp(8),dp(6),dp(8),dp(8));
        composer=new EditText(c);composer.setTextSize(14);composer.setTypeface(ComicBubble.font(c,0));composer.setTextColor(0xff493761);composer.setHintTextColor(0xffae9abe);composer.setHint(configured?"和小龙说点什么…":"先完成 API 设置");composer.setBackground(shape(0xffeee5f6,15));composer.setPadding(dp(10),dp(6),dp(8),dp(6));composer.setSingleLine(false);composer.setMaxLines(2);composer.setInputType(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);composer.setImeOptions(EditorInfo.IME_ACTION_SEND|EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING);composer.setFilters(new InputFilter[]{new InputFilter.LengthFilter(400)});composer.setSaveEnabled(false);bottom.addView(composer,new LinearLayout.LayoutParams(0,dp(45),1));
        send=button(configured?"发送":"设置",0xff9876bd,Color.WHITE);LinearLayout.LayoutParams sendLp=new LinearLayout.LayoutParams(dp(56),dp(43));sendLp.leftMargin=dp(6);bottom.addView(send,sendLp);card.addView(bottom);
        PressFeedback.bind(send,v->submit());composer.setOnEditorActionListener((v,action,e)->{if(action==EditorInfo.IME_ACTION_SEND){submit();return true;}return false;});
        render(history);setBusy(busy);
    }
    private int dp(float n){return Math.round(n*getResources().getDisplayMetrics().density);}
    private GradientDrawable shape(int color,int corner){GradientDrawable g=new GradientDrawable();g.setColor(color);g.setCornerRadius(dp(corner));return g;}
    private TextView text(String s,float size,int col,boolean bold){TextView v=new TextView(getContext());v.setText(s);v.setTextSize(size);v.setTextColor(col);v.setTypeface(PetFonts.cute(getContext()),bold?Typeface.BOLD:Typeface.NORMAL);return v;}
    private TextView button(String s,int bg,int fg){TextView v=text(s,14,fg,true);v.setGravity(Gravity.CENTER);v.setBackground(shape(bg,10));return v;}
    EditText editor(){return composer;}
    void setBusy(boolean waiting){busy=waiting;send.setEnabled(!waiting);send.setAlpha(waiting?.58f:1);send.setText(waiting?"…":configured?"发送":"设置");composer.setEnabled(configured);if(waiting)status.setText("小龙组织语言中…");}
    void status(String text){status.setText(text);}
    void setNickname(String nickname){nameText.setText("✦ "+Nicknames.display(nickname)+" · "+tier);nameText.setContentDescription("昵称 "+Nicknames.display(nickname)+"，固定身份 "+Nicknames.IDENTITY+"，"+tier);}
    void render(JSONArray history){messages.removeAllViews();actionCard=null;if(history==null||history.length()==0){addLine(false,configured?"今天想说点什么呀？":"连接模型后就可以跟小龙聊天啦。");}
        else for(int i=0;i<history.length();i++){JSONObject row=history.optJSONObject(i);if(row==null)continue;String role=row.optString("role"),body=row.optString("content");if(body.isEmpty())continue;addLine("user".equals(role),body);JSONObject receipt=row.optJSONObject("game_action_result");if(!"user".equals(role)&&receipt!=null&&receipt.optBoolean("success"))addReceipt(receipt.optString("result"));}
        scroll.post(()->scroll.fullScroll(View.FOCUS_DOWN));}
    void pending(String user){if(user!=null&&!user.isEmpty())addLine(true,user);addLine(false,"⋯");scroll.post(()->scroll.fullScroll(View.FOCUS_DOWN));}
    void error(String message){addLine(false,message);scroll.post(()->scroll.fullScroll(View.FOCUS_DOWN));}
    /** Local receipt is a small fact label, not a second dragon dialogue. */
    private void addReceipt(String result){
        if(result==null||result.isEmpty())return;
        TextView label=text("✓ "+result,11,0xff6f5e85,false);label.setPadding(dp(8),dp(4),dp(8),dp(4));
        label.setMaxWidth(dp(236));label.setBackground(shape(0xfff0eaf6,10));label.setContentDescription("实际操作结果："+result);
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-2,-2);lp.topMargin=dp(2);lp.leftMargin=dp(3);messages.addView(label,lp);
    }
    private void addLine(boolean user,String s){LinearLayout row=new LinearLayout(getContext());row.setGravity(user?Gravity.RIGHT:Gravity.LEFT);ComicBubble.ChatLine painted=!user&&bubbleSkin>0?new ComicBubble.ChatLine(getContext(),bubbleSkin):null;TextView b=painted!=null&&painted.hasArt()?painted:user?text(s,14,0xff624479,false):new SpeechTextView(getContext());b.setText(s);b.setTextSize(14);b.setTextColor(user?0xff624479:ComicBubble.textColor(bubbleSkin));b.setTypeface(ComicBubble.font(getContext(),user?0:bubbleFont));boolean image=b==painted;b.setPadding(dp(image?28:10),dp(image?28:7),dp(image?28:10),dp(image?28:7));b.setMaxWidth(dp(236));GradientDrawable balloon=shape(user?0xffe6d5f2:ComicBubble.fillColor(bubbleSkin),bubbleSkin==5?5:18);balloon.setStroke(dp(1),user?0xffc7a8de:ComicBubble.strokeColor(bubbleSkin));if(!image)b.setBackground(balloon);LinearLayout.LayoutParams lp;if(image){int width=dp(236);painted.prepareTextWidth(width);painted.measure(View.MeasureSpec.makeMeasureSpec(width,View.MeasureSpec.EXACTLY),View.MeasureSpec.makeMeasureSpec(0,View.MeasureSpec.UNSPECIFIED));int measured=painted.getMeasuredHeight();int height=painted.finishTextHeight(width,measured);lp=new LinearLayout.LayoutParams(width,height);}else lp=new LinearLayout.LayoutParams(-2,-2);row.addView(b,lp);LinearLayout.LayoutParams rp=new LinearLayout.LayoutParams(-1,-2);rp.topMargin=dp(6);messages.addView(row,rp);}
    void offerAction(String title,String detail,String confirm,Bitmap preview,Runnable approve,Runnable reject){
        if(actionCard!=null)messages.removeView(actionCard);
        LinearLayout block=new LinearLayout(getContext());block.setOrientation(LinearLayout.VERTICAL);block.setPadding(dp(9),dp(8),dp(9),dp(8));
        GradientDrawable border=shape(0xfffffaf0,14);border.setStroke(dp(1),0xffe1c68f);block.setBackground(border);
        block.addView(text("✦ "+title,14,0xff9b7043,true));
        if(detail!=null&&!detail.isEmpty())block.addView(text(detail,12,0xff725d64,false));
        if(preview!=null){ImageView im=new ImageView(getContext());im.setImageBitmap(preview);im.setScaleType(ImageView.ScaleType.FIT_CENTER);block.addView(im,new LinearLayout.LayoutParams(-1,dp(158)));}
        LinearLayout controls=new LinearLayout(getContext());controls.setOrientation(LinearLayout.HORIZONTAL);
        TextView no=button("取消",0xffeee6f3,0xff80639d),yes=button(confirm,0xff9b78bd,Color.WHITE);controls.addView(no,new LinearLayout.LayoutParams(0,dp(36),1));LinearLayout.LayoutParams yp=new LinearLayout.LayoutParams(0,dp(36),1);yp.leftMargin=dp(6);controls.addView(yes,yp);block.addView(controls);
        PressFeedback.bind(no,v->{if(actionCard==block){messages.removeView(block);actionCard=null;reject.run();}});
        PressFeedback.bind(yes,v->{if(actionCard==block){messages.removeView(block);actionCard=null;approve.run();}});
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);lp.topMargin=dp(7);messages.addView(block,lp);actionCard=block;scroll.post(()->scroll.fullScroll(View.FOCUS_DOWN));
    }
    private void submit(){if(busy)return;if(!configured){listener.settings();return;}String value=composer.getText().toString().trim();if(value.isEmpty())return;composer.setText("");listener.send(value);}
    void setAnchor(float x,float y){if(anchorX!=x||anchorY!=y){anchorX=x;anchorY=y;invalidate();}}
    @Override protected void onDraw(Canvas c){super.onDraw(c);float w=getWidth(),h=getHeight();if(w<dp(34)||h<dp(34))return;
        float margin=dp(14);
        BubbleTail g=BubbleTail.compute(margin,margin,w-margin,h-margin,Float.isNaN(anchorX)?w*.5f:anchorX,Float.isNaN(anchorY)?h+dp(30):anchorY,dp(10),dp(8),false,dp(21));
        paint.setColor(0xfffffaff);paint.setAlpha(255);paint.setStyle(Paint.Style.FILL);tail.reset();tail.moveTo(g.x1,g.y1);tail.lineTo(g.tipX,g.tipY);tail.lineTo(g.x2,g.y2);tail.close();c.drawPath(tail,paint);
        paint.setColor(0xff76579b);paint.setStyle(Paint.Style.STROKE);paint.setStrokeWidth(dp(1.4f));c.drawPath(tail,paint);paint.setStyle(Paint.Style.FILL);
    }
}
