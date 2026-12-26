package com.peachice.whitedragon;

import android.app.Activity;
import android.app.AlertDialog;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Bundle;
import android.text.InputType;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.view.WindowInsets;
import android.view.WindowManager;
import android.widget.*;

public final class ChatSettingsActivity extends Activity {
    private static volatile boolean open=false;
    static boolean isOpen(){return open;}
    @Override protected void onResume(){super.onResume();open=true;}
    @Override protected void onPause(){open=false;super.onPause();}
    private final int ink=Color.rgb(68,50,89), muted=Color.rgb(131,105,152), purple=Color.rgb(125,83,179), bg=Color.rgb(249,244,252);
    private ChatConfigStore store;
    private Spinner providers;
    private EditText endpoint,model,key;
    private TextView state, destination;
    private int selected=-1;
    private boolean setting=false;
    private int dp(float n){return (int)(getResources().getDisplayMetrics().density*n*getSharedPreferences(MainActivity.PREFS,MODE_PRIVATE).getInt("desktop_ui_scale",110)/100f+.5f);}
    private GradientDrawable shape(int c,int r){GradientDrawable g=new GradientDrawable();g.setColor(c);g.setCornerRadius(dp(r));return g;}
    private LinearLayout vertical(){LinearLayout l=new LinearLayout(this);l.setOrientation(LinearLayout.VERTICAL);return l;}
    private TextView text(String s,float size,int color,boolean bold){
        TextView t=new TextView(this);t.setText(s);t.setTextSize(size*1.12f);t.setTextColor(color);
        t.setTypeface(Typeface.create(System.getProperty("os.name","").startsWith("Windows")?"Microsoft YaHei UI":"Noto Sans CJK SC",Typeface.NORMAL),bold?Typeface.BOLD:Typeface.NORMAL);t.setLineSpacing(dp(2),1f);return t;
    }
    private void add(LinearLayout parent,View v,int top){LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,-2);p.topMargin=dp(top);parent.addView(v,p);}
    private Button button(String label,boolean main){
        Button b=new Button(this);b.setAllCaps(false);b.setText(label);b.setTextSize(16);b.setTextColor(main?Color.WHITE:ink);
        b.setTypeface(Typeface.create(System.getProperty("os.name","").startsWith("Windows")?"Microsoft YaHei UI":"Noto Sans CJK SC",Typeface.NORMAL));b.setBackground(shape(main?purple:0xfff0e5f7,14));b.setMinHeight(dp(46));return b;
    }
    private EditText field(String hint,int type){
        EditText e=new EditText(this);e.setSingleLine(true);e.setInputType(type);e.setHint(hint);e.setTextSize(16);e.setTextColor(ink);
        e.setPadding(dp(12),dp(12),dp(12),dp(12));e.setBackground(shape(0xfff7f1fb,12));e.setSaveEnabled(false);return e;
    }
    @Override public void onCreate(Bundle b){
        super.onCreate(b);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
        getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        getWindow().setStatusBarColor(bg);getWindow().setNavigationBarColor(bg);
        store=new ChatConfigStore(this);
        ScrollView scroll=new ScrollView(this);scroll.setFillViewport(true);scroll.setVerticalScrollBarEnabled(false);scroll.setBackgroundColor(bg);
        LinearLayout root=vertical();root.setPadding(dp(18),dp(14),dp(18),dp(28));scroll.addView(root);setContentView(scroll);
        root.setFocusableInTouchMode(true);root.requestFocus();
        root.setOnApplyWindowInsetsListener((v,i)->{if(Build.VERSION.SDK_INT>=30){android.graphics.Insets bars=i.getInsets(WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout());root.setPadding(dp(18)+bars.left,dp(14)+bars.top,dp(18)+bars.right,dp(28)+bars.bottom);}return i;});
        Button back=button("‹ 返回桌宠",false);add(root,back,0);back.setOnClickListener(v->finish());
        LinearLayout hero=vertical();hero.setPadding(dp(16),dp(16),dp(16),dp(16));
        GradientDrawable banner=new GradientDrawable(GradientDrawable.Orientation.TL_BR,new int[]{0xff7956b3,0xffb293da});banner.setCornerRadius(dp(21));hero.setBackground(banner);
        hero.addView(text("✦  小龙的聊天工坊",25,Color.WHITE,true));
        hero.addView(text("选一个模型，让小龙开口说话。",15,0xfff9f0ff,false));
        state=text("",13,0xfff9f0ff,true);add(hero,state,6);add(root,hero,10);
        LinearLayout identity=vertical();identity.setPadding(dp(14),dp(12),dp(14),dp(12));identity.setBackground(shape(Color.WHITE,18));
        identity.addView(text("角色身份 · GPT小白龙",16,ink,true));
        android.content.SharedPreferences petPrefs=getSharedPreferences(MainActivity.PREFS,MODE_PRIVATE);
        EditText nickname=field("留空恢复 GPT小白龙",InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        nickname.setText(Nicknames.value(petPrefs.getString(Nicknames.KEY,"")));nickname.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(24)});add(identity,nickname,7);
        Button nicknameSave=button("保存昵称",false);add(identity,nicknameSave,6);nicknameSave.setOnClickListener(v->{String name=Nicknames.clean(nickname.getText().toString());if(name==null){nickname.setError("昵称最多12字符，不含换行或控制符");return;}if(petPrefs.edit().putString(Nicknames.KEY,name).commit()){nickname.setText(name);Toast.makeText(this,"昵称已保存："+Nicknames.display(name),Toast.LENGTH_SHORT).show();}else Toast.makeText(this,"无法保存昵称",Toast.LENGTH_SHORT).show();});
        add(identity,text("昵称能在聊天中修改，模型会读取这个名字；固定身份不因昵称或服务商改变。",12,muted,false),6);add(root,identity,12);
        LinearLayout form=vertical();form.setPadding(dp(15),dp(14),dp(15),dp(16));form.setBackground(shape(Color.WHITE,20));form.setElevation(dp(2));
        form.addView(text("服务商",15,ink,true));
        providers=new Spinner(this);ArrayAdapter<String> a=new ArrayAdapter<>(this,android.R.layout.simple_spinner_item,ChatApi.LABELS);
        a.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);providers.setAdapter(a);providers.setBackground(shape(0xfff7f1fb,11));providers.setPadding(dp(9),dp(8),dp(9),dp(8));add(form,providers,6);
        add(form,text("API 地址（HTTPS）",14,ink,true),13);
        endpoint=field("https://...",InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_VARIATION_URI|InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);add(form,endpoint,5);
        destination=text("",12,muted,false);add(form,destination,3);
        add(form,text("模型 ID",14,ink,true),12);
        model=field("请输入服务商提供的模型 ID",InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);add(form,model,5);
        add(form,text("API Key",14,ink,true),12);
        key=field("输入密钥",InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_VARIATION_PASSWORD);key.setImportantForAutofill(View.IMPORTANT_FOR_AUTOFILL_NO);key.setImeOptions(android.view.inputmethod.EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING);add(form,key,5);
        add(form,text("密钥仅加密保存在本机；更换 API 地址需要重新输入密钥。",12,muted,false),6);
        Button save=button("保存并开启聊天",true);add(form,save,16);save.setOnClickListener(v->save());
        Button disable=button("关闭 AI 聊天（保留配置）",false);add(form,disable,8);disable.setOnClickListener(v->{store.disable();updateState();Toast.makeText(this,"聊天已关闭，养成功能不受影响",Toast.LENGTH_SHORT).show();});
        Button clear=button("删除当前服务商的本地配置",false);add(form,clear,8);clear.setOnClickListener(v->new AlertDialog.Builder(this).setTitle("删除密钥？").setMessage("只删除当前服务商在此手机的配置，不影响养成数据，也不撤销服务商上的密钥。").setNegativeButton("取消",null).setPositiveButton("删除",(d,w)->{store.clear(selected);select(selected);updateState();}).show());
        add(root,form,13);
        LinearLayout notice=vertical();notice.setPadding(dp(14),dp(12),dp(14),dp(12));notice.setBackground(shape(0xfff2eaf8,14));
        notice.addView(text("关于隐私与费用",15,ink,true));
        Button inspectPrompt=button("查看小龙人设与回复协议",false);add(notice,inspectPrompt,6);
        inspectPrompt.setOnClickListener(v->new AlertDialog.Builder(this).setTitle("内置人设与 JSON 协议").setMessage(ChatContext.systemPrompt()).setPositiveButton("知道啦",null).show());
        Switch automatic=new Switch(this);automatic.setText("允许小龙偶尔主动开口（可产生 API 费用）");automatic.setTextColor(ink);automatic.setChecked(getSharedPreferences(MainActivity.PREFS,MODE_PRIVATE).getBoolean("auto_chat_enabled",false));
        add(notice,automatic,8);
        automatic.setOnCheckedChangeListener((v,checked)->getSharedPreferences(MainActivity.PREFS,MODE_PRIVATE).edit().putBoolean("auto_chat_enabled",checked).apply());
        add(notice,text("默认关闭；开启后随机互动/闲时触发，只在亮屏桌宠可见时请求。可设置滚动24小时上限与冷却。关闭后不再发起新自动请求。",12,muted,false),4);
        android.content.SharedPreferences carePrefs=getSharedPreferences(MainActivity.PREFS,MODE_PRIVATE);
        TextView limitLabel=text("24小时最多 "+carePrefs.getInt("auto_chat_limit",12)+" 次",13,ink,true);add(notice,limitLabel,10);
        SeekBar limit=new SeekBar(this);limit.setMax(AutoChatPolicy.MAX_LIMIT);limit.setProgress(carePrefs.getInt("auto_chat_limit",12));add(notice,limit,2);
        limit.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){public void onProgressChanged(SeekBar b,int n,boolean u){limitLabel.setText("24小时最多 "+n+" 次");if(u)carePrefs.edit().putInt("auto_chat_limit",n).apply();}public void onStartTrackingTouch(SeekBar b){}public void onStopTrackingTouch(SeekBar b){}});
        int initialCooldown=carePrefs.getInt("auto_chat_cooldown",180);TextView cooldownLabel=text("最短冷却 "+initialCooldown+" 秒",13,ink,true);add(notice,cooldownLabel,8);
        SeekBar delay=new SeekBar(this);delay.setMax(239);delay.setProgress(initialCooldown/15-1);add(notice,delay,2);
        delay.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){public void onProgressChanged(SeekBar b,int n,boolean u){int sec=(n+1)*15;cooldownLabel.setText("最短冷却 "+sec+" 秒");if(u)carePrefs.edit().putInt("auto_chat_cooldown",sec).apply();}public void onStartTrackingTouch(SeekBar b){}public void onStopTrackingTouch(SeekBar b){}});


        add(notice,text("聊天、主动互动与视觉事件共享模型记忆：最近20轮保留原文，等更早的原文累计20轮再总结一次，并合并至已有摘要。未满20轮的待整理原文暂时保留。每次整理会产生额外一次API请求。整理失败不删原文，5分钟后可随下次聊天再试。",13,muted,false),8);
        Button memoryView=button("查看当前模型的长期记忆",false);add(notice,memoryView,7);
        memoryView.setOnClickListener(v->{ChatApi.Config cfg=store.load();if(cfg==null){Toast.makeText(this,"请先开启模型聊天。",Toast.LENGTH_SHORT).show();return;}ChatMemory m=new ChatMemoryStore(this).load(ChatMemory.scope(cfg));new AlertDialog.Builder(this).setTitle("小龙的长期记忆").setMessage(m.status()+"\n\n"+(m.summary.isEmpty()?"尚无旧摘要。":m.summary)+(m.recentVision().isEmpty()?"":"\n\n近期视觉事件：\n"+m.recentVision())).setPositiveButton("关闭",null).show();});
        Button memoryClear=button("清空全部模型的本地记忆",false);add(notice,memoryClear,6);
        memoryClear.setOnClickListener(v->new AlertDialog.Builder(this).setTitle("清空全部聊天记忆？").setMessage("删除所有API配置的聊天原文、互动历史、视觉事件与长记忆摘要，不删除API密钥或养成数据。此操作不可撤销。").setNegativeButton("取消",null).setPositiveButton("清空",(d,w)->{if(new ChatMemoryStore(this).clearAll()){carePrefs.edit().remove("chat_pet_events").apply();Toast.makeText(this,"本地记忆已清空。",Toast.LENGTH_SHORT).show();}else Toast.makeText(this,"清空失败，请重试。",Toast.LENGTH_SHORT).show();}).show());
        add(notice,text("原文与摘要加密保存在本机，仅对当前配置的API发送。启用主动气泡后，自动回复也使用同一份聊天与互动记忆。可单独授权手机助手和前台App名称；通知与屏幕文字仅本次使用；已授权截图仅保存非敏感事件摘要，不保存原图，可随时清空聊天及视觉记忆。保存设置不联网。",13,muted,false),5);
        add(notice,text("API 使用由对应服务商计费，与 ChatGPT 会员、游戏等级及游戏 Tokens 无关。使用自己的 API Key，并确保地址属于你信任的服务商。",13,muted,false),6);add(root,notice,13);
        endpoint.addTextChangedListener(new TextWatcher(){public void beforeTextChanged(CharSequence s,int start,int count,int after){}public void onTextChanged(CharSequence s,int start,int before,int count){updateDestination();}public void afterTextChanged(Editable e){}});
        providers.setOnItemSelectedListener(new android.widget.AdapterView.OnItemSelectedListener(){public void onItemSelected(android.widget.AdapterView<?> p,View v,int position,long id){if(!setting&&position!=selected)select(position);}public void onNothingSelected(android.widget.AdapterView<?> p){}});
        int active=store.activeProvider();int initial=active>=0?active:0;providers.setSelection(initial);select(initial);updateState();
    }
    private void select(int id){
        if(id<0||id>=ChatApi.LABELS.length)return;
        setting=true;selected=id;
        endpoint.setText(store.baseUrl(id));model.setText(store.model(id));key.setText("");
        key.setHint(store.hasKey(id)?"已存密钥，不填则保留":"输入 API Key");setting=false;updateDestination();
    }
    private void updateDestination(){
        if(endpoint==null||destination==null)return;
        String value=endpoint.getText().toString().trim();
        try{java.net.URL target=ChatApi.endpoint(new ChatApi.Config(selected,value,"",""));destination.setText("请求目标："+target.toString());}catch(Exception e){destination.setText("请输入有效的 HTTPS 地址");}
    }
    private void updateState(){ChatApi.Config c=store.load();state.setText(c==null?"聊天未开启":"已开启 · "+ChatApi.LABELS[c.provider]+" · "+c.model);}
    private void save(){
        String url=endpoint.getText().toString().trim(),m=model.getText().toString().trim(),k=key.getText().toString().trim();
        if(k.isEmpty()){
            ChatApi.Config previous=store.loadProvider(selected);
            if(previous==null||!url.equals(previous.baseUrl)){key.setError("请输入 API Key（地址变更后必须重新输入）");return;}
            k=previous.key;
        }
        ChatApi.Config cfg=new ChatApi.Config(selected,url,m,k);
        try {ChatApi.validate(cfg);store.save(cfg);key.setText("");key.setHint("已存密钥，不填则保留");updateState();Toast.makeText(this,"已保存，双击小龙即可聊天",Toast.LENGTH_LONG).show();finish();}
        catch(IllegalArgumentException e){Toast.makeText(this,"配置无效，请检查 HTTPS 地址、模型 ID 和密钥。",Toast.LENGTH_LONG).show();}
        catch(Exception e){Toast.makeText(this,"密钥加密保存失败，原配置未修改。",Toast.LENGTH_LONG).show();}
    }
}
