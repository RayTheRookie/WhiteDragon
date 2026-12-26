package com.peachice.whitedragon;

import android.Manifest;
import android.app.Activity;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.view.WindowInsets;
import android.widget.*;
import android.util.TypedValue;

public final class MainActivity extends Activity {
    static final String PREFS="white_dragon_settings";
    static final String SIZE="size_dp";
    static final String TILT_SENSITIVITY="tilt_sensitivity";
    private final int bg=Color.parseColor("#F6F2FB"), ink=Color.parseColor("#30263F"), purple=Color.parseColor("#7956B3");
    private TextView status,sizeText;
    private PetView preview;
    private Button start;
    private SharedPreferences prefs;
    private int px(float dp){return (int)(dp*getResources().getDisplayMetrics().density+.5f);}
    @Override public void onCreate(Bundle b){
        super.onCreate(b);
        prefs=getSharedPreferences(PREFS,MODE_PRIVATE);
        migrateTokenUnits(prefs);
        getWindow().setStatusBarColor(bg);getWindow().setNavigationBarColor(bg);
        ScrollView scroll=new ScrollView(this);scroll.setFillViewport(true);scroll.setBackgroundColor(bg);
        LinearLayout root=new LinearLayout(this);root.setOrientation(LinearLayout.VERTICAL);root.setPadding(px(24),px(18),px(24),px(28));root.setGravity(Gravity.CENTER_HORIZONTAL);
        scroll.addView(root,new ScrollView.LayoutParams(-1,-1));setContentView(scroll);
        // Keep controls clear of system bars on Android 15 and later.
        root.setOnApplyWindowInsetsListener((v,insets)->{
            if(Build.VERSION.SDK_INT>=30){
                android.graphics.Insets bars=insets.getInsets(WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout());
                v.setPadding(px(24)+bars.left,px(18)+bars.top,px(24)+bars.right,px(28)+bars.bottom);
            }
            return insets;
        });
        TextView eyebrow=label("WHITE DRAGON  ·  02",13,purple);eyebrow.setGravity(Gravity.CENTER);root.addView(eyebrow);
        TextView title=label("GPT小白龙",28,ink);title.setTypeface(PetFonts.cute(this),1);title.setGravity(Gravity.CENTER);root.addView(title);
        TextView sub=label("在你的屏幕边缘自由冒泡～",15,purple);sub.setGravity(Gravity.CENTER);root.addView(sub);
        preview=new PetView(this,true);LinearLayout.LayoutParams pp=new LinearLayout.LayoutParams(px(158),px(171));pp.topMargin=px(12);root.addView(preview,pp);
        status=label("",14,ink);status.setGravity(Gravity.CENTER);root.addView(status);
        start=button("开启桌宠",true);add(root,start,14);
        PressFeedback.bind(start,v->openOrStart());
        Button quit=button("隐藏并停止桌宠",false);add(root,quit,8);
        PressFeedback.bind(quit,v->{stopService(new Intent(this,PetService.class));status.setText("桌宠已隐藏");});
        Button chatSetup=button("大模型 API 聊天设置",false);add(root,chatSetup,8);PressFeedback.bind(chatSetup,v->startActivity(new Intent(this,ChatSettingsActivity.class)));
        sizeText=label("",15,ink);add(root,sizeText,16);
        SeekBar size=new SeekBar(this);size.setMax(80);size.setProgress(prefs.getInt(SIZE,118)-80);root.addView(size,new LinearLayout.LayoutParams(-1,px(48)));updateSize(size.getProgress()+80);
        size.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){
            public void onProgressChanged(SeekBar v,int n,boolean user){updateSize(n+80);if(user){prefs.edit().putInt(SIZE,n+80).apply();}}
            public void onStartTrackingTouch(SeekBar v){}
            public void onStopTrackingTouch(SeekBar v){if(PetService.isRunning())try{startService(new Intent(MainActivity.this,PetService.class).setAction(PetService.ACTION_RESIZE));}catch(RuntimeException ignored){}}
        });
        TextView tiltLabel=label("倾斜敏感度："+prefs.getInt(TILT_SENSITIVITY,100)+"%",15,ink);add(root,tiltLabel,12);
        SeekBar tiltBar=new SeekBar(this);tiltBar.setMax(100);tiltBar.setProgress(prefs.getInt(TILT_SENSITIVITY,100)-50);root.addView(tiltBar,new LinearLayout.LayoutParams(-1,px(48)));
        tiltBar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){
            public void onProgressChanged(SeekBar v,int n,boolean user){tiltLabel.setText("倾斜敏感度："+(n+50)+"%");if(user)prefs.edit().putInt(TILT_SENSITIVITY,n+50).apply();}
            public void onStartTrackingTouch(SeekBar v){}public void onStopTrackingTouch(SeekBar v){}
        });
        Button migrate=button("迁移旧版养成数值",false);add(root,migrate,14);PressFeedback.bind(migrate,v->migrateProgress());
        Button usage=button("开启 / 管理 ChatGPT 时长奖励",false);add(root,usage,14);
        PressFeedback.bind(usage,v->{try{startActivity(new Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS));}catch(RuntimeException e){Toast.makeText(this,"在设置中搜索使用情况访问权限",Toast.LENGTH_LONG).show();}});
        TextView tip=label("玩法\n· 双击开启模型聊天；API 设置独立于 ChatGPT 会员，只有主动发送或开启自动气泡时才调用所选服务商。\n· 轻点不同部位：龙角、翅膀、尾巴、头顶、肚子都有随好感变化的反馈；闲置会睡觉，睡眠每5秒恢复1点精力。长按：养成商店、读书、散步、锻炼、休息、停止桌宠\n· 拖拽：拎起，松手掉落；拖至左右边缘：藏起来\n· 边缘第一次点：探头说话；下一次点：跳出来\n· 倾斜：散步、跑、滚；倾斜可沿四边移动，身体垂直当前重力侧的屏幕边缘；滚太多先晕眩，再跑向边缘躲起来。摇晃/拖住会打断逃跑，反复失败会短暂生气；通知栏可以叫回小龙\n· 学习/锻炼按持续时长增长，长按中止当前活动；游乐场 Free 有投篮、跳绳、桌面冰球、飞翔小龙、五子棋、滑雪；Go 解锁跳一跳和拯救小龙；Plus 解锁合成大龙娘、消消龙、龙了个龙；Pro 解锁愤怒的小龙和超级马里龙。游戏成绩另外奖励游戏 Tokens，免费档每日最多 15,000，随档位提升。撞障碍消耗健康与心情，反复催训练或过量喂食会降低好感。\n· 本地养成：Tokens 买食物，过量喂食会降低健康和好感，短暂生气，1～5 分钟或适量锻炼后恢复\n· 通知栏随时停止桌宠\n\n时长奖励是可选权限。仅在桌宠运行、手机解锁亮屏期间记录官方 ChatGPT 应用前台时长，1 分钟 1,000 游戏 Tokens，每日最多 60,000（不是 API 额度）。只在本机保存累计值，不读聊天内容、不截图、不上传。没有时长权限仍能玩。",14,ink);
        tip.setLineSpacing(px(4),1);add(root,tip,14);
        Button launch=button("打开 ChatGPT",false);add(root,launch,10);PressFeedback.bind(launch,v->PetService.openChatGPT(this));
        TextView version=label("独立个人桌宠 · V4.11.1 · 非官方客户端",12,Color.parseColor("#6C5F78"));version.setGravity(Gravity.CENTER);add(root,version,18);
    }
    /** Upgrade both currency counters in one transaction exactly once. */
    static void migrateTokenUnits(SharedPreferences p){
        if(p.getInt("token_units_version",0)>=1)return;
        int balance=CareModel.scaleLegacyToken(p.getInt("coins",15),CareModel.MAX_TOKEN);
        int earned=CareModel.scaleLegacyToken(p.getInt("earned_today",0),CareModel.DAILY_TOKEN_CAP);
        p.edit().putInt("coins",balance).putInt("earned_today",earned).putInt("token_units_version",1).commit();
    }
    private void migrateProgress(){
        if(PetService.isRunning()){Toast.makeText(this,"请先停止桌宠，再迁移数值。",Toast.LENGTH_LONG).show();return;}
        String[] keys={"coins","affection","health","fullness","knowledge","fitness","energy","mood_score","use_minutes","earned_today"};
        String[] labels={"旧版 Tokens 余额（原始数字）","好感","健康","饱腹","知识","体能","精力","心情","累计使用（分钟）","旧版今日已领 Tokens"};
        int[] defaults={15,0,85,25,0,0,90,75,0,0};
        EditText[] fields=new EditText[keys.length];ScrollView scroll=new ScrollView(this);LinearLayout form=new LinearLayout(this);form.setOrientation(LinearLayout.VERTICAL);form.setPadding(px(18),px(8),px(18),px(8));
        form.addView(label("仅用于 2.8 及更早的旧面值数值；输入原数字，余额和今日奖励自动乘 1,000。不会读取或修改旧版数据。正常覆盖升级无需手动迁移。",14,ink));
        for(int i=0;i<keys.length;i++){TextView title=label(labels[i],13,purple);form.addView(title);fields[i]=new EditText(this);fields[i].setSingleLine(true);fields[i].setInputType(android.text.InputType.TYPE_CLASS_NUMBER);fields[i].setText(String.valueOf(i==8?(int)Math.min(999999,prefs.getLong("use_ms",0)/60000):((i==0||i==9)?prefs.getInt(keys[i],defaults[i]*CareModel.TOKEN_PER_MIN)/CareModel.TOKEN_PER_MIN:prefs.getInt(keys[i],defaults[i]))));form.addView(fields[i]);}
        scroll.addView(form);android.app.AlertDialog dialog=new android.app.AlertDialog.Builder(this).setTitle("恢复游戏进度").setView(scroll).setNegativeButton("取消",null).setPositiveButton("保存进度",null).create();
        dialog.setOnShowListener(d->PressFeedback.bind(dialog.getButton(android.content.DialogInterface.BUTTON_POSITIVE),v->{
            int[] vals=new int[keys.length];for(int i=0;i<keys.length;i++){
                try{int n=Integer.parseInt(fields[i].getText().toString());int max=i==0?9999:i==8?999999:i==9?60:100;if(n<0||n>max)throw new NumberFormatException();vals[i]=n;}
                catch(NumberFormatException ex){fields[i].setError("请填写有效数值");fields[i].requestFocus();return;}
            }
            SharedPreferences.Editor edit=prefs.edit();for(int i=0;i<keys.length;i++){if(i==8)edit.putLong("use_ms",vals[i]*60000L);else if(i==0||i==9)edit.putInt(keys[i],CareModel.scaleLegacyToken(vals[i],i==0?CareModel.MAX_TOKEN:CareModel.DAILY_TOKEN_CAP));else edit.putInt(keys[i],vals[i]);}
            long now=System.currentTimeMillis();java.util.Calendar date=java.util.Calendar.getInstance();
            edit.putInt("credit_day",date.get(java.util.Calendar.YEAR)*1000+date.get(java.util.Calendar.DAY_OF_YEAR)).putLong("credit_ms",0).putInt("token_units_version",1).putLong("digest",now).putLong("energy_time",now).apply();dialog.dismiss();Toast.makeText(this,"已保存进度，旧版未修改。",Toast.LENGTH_LONG).show();
        }));dialog.show();
    }
    private TextView label(String s,int sp,int c){TextView t=new TextView(this);t.setText(s);t.setTextSize(TypedValue.COMPLEX_UNIT_SP,sp);t.setTextColor(c);t.setTypeface(PetFonts.cute(this));return t;}
    private Button button(String s,boolean primary){
        Button b=new Button(this);b.setText(s);b.setTypeface(PetFonts.cute(this));b.setAllCaps(false);b.setTextSize(16);b.setTextColor(primary?Color.WHITE:ink);
        GradientDrawable g=new GradientDrawable();g.setCornerRadius(px(13));g.setColor(primary?purple:Color.parseColor("#E7DEF2"));b.setBackground(g);return b;
    }
    private void add(LinearLayout l,View v,int top){LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,-2);p.topMargin=px(top);l.addView(v,p);}
    private void updateSize(int dp){sizeText.setText("桌宠大小："+dp+" dp");}
    @Override protected void onResume(){super.onResume();if(preview!=null)preview.start();refresh();}
    @Override protected void onPause(){if(preview!=null)preview.stop();super.onPause();}
    private void refresh(){
        boolean allowed=Settings.canDrawOverlays(this);
        status.setText(PetService.isRunning()?"已开启 · 在屏幕边缘见":allowed?"准备就绪 · 可以开启":"需要先授权悬浮窗");
        start.setText(allowed?"开启桌宠":"授权悬浮窗");
    }
    private void openOrStart(){
        if(!Settings.canDrawOverlays(this)){
            try{startActivity(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,Uri.parse("package:"+getPackageName())));}
            catch(Exception e){Toast.makeText(this,"请在系统设置中授权显示在其他应用上层",Toast.LENGTH_LONG).show();}
            return;
        }
        if(Build.VERSION.SDK_INT>=33&&checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED&&!prefs.getBoolean("asked_notifications",false)){
            prefs.edit().putBoolean("asked_notifications",true).apply();
            requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS},42);return;
        }
        startPet();
    }
    @Override public void onRequestPermissionsResult(int request,String[] permissions,int[] results){
        super.onRequestPermissionsResult(request,permissions,results);if(request==42)startPet();
    }
    private void startPet(){
        if(!Settings.canDrawOverlays(this)){refresh();return;}
        try{startForegroundService(new Intent(this,PetService.class));status.setText("正在开启…");moveTaskToBack(true);}
        catch(RuntimeException e){Toast.makeText(this,"启动失败，请回到桌宠应用重试",Toast.LENGTH_LONG).show();}
    }
}
