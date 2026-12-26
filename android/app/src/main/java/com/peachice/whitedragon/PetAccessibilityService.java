package com.peachice.whitedragon;

import android.accessibilityservice.AccessibilityService;
import android.accessibilityservice.GestureDescription;
import android.graphics.Bitmap;
import android.graphics.Path;
import android.graphics.Rect;
import android.hardware.HardwareBuffer;
import android.os.Build;
import android.os.PowerManager;
import android.app.KeyguardManager;
import android.view.Display;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityNodeInfo;
import android.view.accessibility.AccessibilityWindowInfo;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;
import java.util.regex.Pattern;

/**
 * Explicitly enabled, foreground-only device tools. Never consumes or stores accessibility events.
 * The caller presents a local confirmation for each invocation, and app package is checked again
 * just before performing a physical action. No general coordinates or global actions are exposed.
 */
public final class PetAccessibilityService extends AccessibilityService {
    private static volatile PetAccessibilityService live;
    private static final int MAX_NODES=240,MAX_DEPTH=22,MAX_TEXT=2800,MAX_LINES=35;
    private static final Pattern RISK=Pattern.compile("(?i)(密码|口令|支付|付款|转账|收款|验证码|安全码|私钥|助记词|银行卡|钱包|交易|购买|确认订单|立即下单|登录|授权|同意|删除|卸载|清除|发送|提交|确定|确认|批准|允许|拒绝|sign.?in|log.?in|password|passcode|one.time|verification.code|otp|payment|purchase|checkout|transfer|wallet|bank.card|pay.now|delete|remove|uninstall|clear.data|send|submit|confirm|approve|allow|grant|authorize|permission)");
    private static final Pattern SECRET=Pattern.compile("(?i)(密码|口令|支付密码|验证码|安全码|私钥|助记词|银行卡号|身份证号|确认支付|确认付款|确认转账|支付金额|银行卡信息|支付方式|填写密码|设置权限|password|passcode|verification.code|otp|private.key|seed.phrase|secret.key|card.number|credit.card)");
    private static final Pattern PRIVATE_PACKAGE=Pattern.compile("(?i)(^android$|^com\\.android\\.(settings|systemui|permissioncontroller|packageinstaller|inputmethod)|^com\\.google\\.android\\.(permissioncontroller|packageinstaller|inputmethod)|bank|banking|wallet|alipay|pay[.]app|password|authenticator|keyguard)");
    private static final Pattern CODE=Pattern.compile("(?<![0-9])[0-9]{4,8}(?![0-9])");
    private static final Pattern LONG_NUM=Pattern.compile("(?<![0-9])[0-9][0-9 -]{8,}[0-9](?![0-9])");
    private static final String DENIED="当前屏幕含敏感信息、系统权限界面或不可访问。请切换至普通应用页面。";
    private static final String OFF="请先在手机无障碍设置中手动启用小白龙的辅助操作服务。";

    @Override protected void onServiceConnected(){super.onServiceConnected();live=this;}
    @Override public void onAccessibilityEvent(AccessibilityEvent event){/* No access or collection of event content. */}
    @Override public void onInterrupt(){}
    @Override public boolean onUnbind(android.content.Intent i){if(live==this)live=null;return super.onUnbind(i);}
    @Override public void onDestroy(){if(live==this)live=null;super.onDestroy();}
    static boolean ready(){return live!=null;}

    private static String clean(CharSequence value){return value==null?"":value.toString().trim();}
    private static String normalized(CharSequence value){return clean(value).replaceAll("\\s+"," ").trim().toLowerCase(Locale.ROOT);}
    private boolean interactive(){
        PowerManager p=getSystemService(PowerManager.class);
        KeyguardManager k=getSystemService(KeyguardManager.class);
        return (p==null||p.isInteractive())&&(k==null||!k.isKeyguardLocked());
    }
    private boolean allowedPackage(String name){
        if(name.isEmpty()||name.equals(getPackageName())||name.contains("whitedragon")||PRIVATE_PACKAGE.matcher(name).find())return false;
        // Some manufacturers use one of these package suffixes for settings/permissions/launch.
        String s=name.toLowerCase(Locale.ROOT);
        return !(s.endsWith(".settings")||s.endsWith(".permissioncontroller")||s.endsWith(".systemui")||s.endsWith(".launcher"));
    }
    private static final class WindowRoot{
        final AccessibilityNodeInfo root;final String pkg;final int windowId;
        WindowRoot(AccessibilityNodeInfo r,String p,int id){root=r;pkg=p;windowId=id;}
        void close(){root.recycle();}
    }
    /** Prefer active/focused application; never fall through an active blocked app to other windows. */
    private WindowRoot foreground(){
        if(!interactive())return null;
        try{
            List<AccessibilityWindowInfo> windows=getWindows();
            if(windows!=null&&!windows.isEmpty()){
                WindowRoot best=null;int rank=-1;boolean blockedSystem=false;
                for(AccessibilityWindowInfo w:windows){
                    try{
                        if(w.getType()!=AccessibilityWindowInfo.TYPE_APPLICATION){
                            if((w.isActive()||w.isFocused())&&(w.getType()==AccessibilityWindowInfo.TYPE_INPUT_METHOD||w.getType()==AccessibilityWindowInfo.TYPE_SYSTEM)){
                                AccessibilityNodeInfo sys=w.getRoot();
                                try{String name=sys==null?"":clean(sys.getPackageName());if(!name.equals(getPackageName()))blockedSystem=true;}finally{if(sys!=null)sys.recycle();}
                            }
                            continue;
                        }
                        AccessibilityNodeInfo r=w.getRoot();if(r==null)continue;
                        String pkg=clean(r.getPackageName());
                        if(pkg.equals(getPackageName())){r.recycle();continue;}
                        int score=(w.isActive()?4:0)+(w.isFocused()?2:0);
                        if(score==0){r.recycle();continue;}
                        if(score>rank){if(best!=null)best.close();best=new WindowRoot(r,pkg,w.getId());rank=score;}else r.recycle();
                    }finally{w.recycle();}
                }
                if(blockedSystem){if(best!=null)best.close();return null;}
                if(best!=null){
                    if(!allowedPackage(best.pkg)){best.close();return null;}
                    return best;
                }
                // Overlay may own focus; never read an unfocused app merely because it is listed.
                return null;
            }
            AccessibilityNodeInfo r=getRootInActiveWindow();if(r==null)return null;
            String pkg=clean(r.getPackageName());if(!allowedPackage(pkg)){r.recycle();return null;}
            return new WindowRoot(r,pkg,r.getWindowId());
        }catch(RuntimeException e){return null;}
    }
    private static final class Scan{
        int count;boolean sensitive,truncated;final List<String> lines=new ArrayList<>();
        final List<AccessibilityNodeInfo> hits=new ArrayList<>();final String target;
        Scan(String t){target=normalized(t);}
        void close(){for(AccessibilityNodeInfo n:hits)n.recycle();hits.clear();}
    }
    private static String safeDisplay(String v){
        if(v.length()>140)v=v.substring(0,140);
        if(SECRET.matcher(v).find())return "[敏感内容已隐藏]";
        v=LONG_NUM.matcher(v).replaceAll("[号码已隐藏]");
        v=CODE.matcher(v).replaceAll("[数字已隐藏]");
        return v.replaceAll("[\\p{Cntrl}&&[^\\n\\t]]"," ").replaceAll("\\s+"," ").trim();
    }
    private static String maskId(String id){return id.length()>100?id.substring(0,100):id;}
    private static boolean matches(AccessibilityNodeInfo node,String target){
        if(target.isEmpty())return false;
        return target.equals(normalized(node.getText()))||target.equals(normalized(node.getContentDescription()))||target.equals(normalized(node.getViewIdResourceName()));
    }
    private static boolean dangerous(AccessibilityNodeInfo node){
        // Never click selected/editable/password fields or a risk-labeled node.
        return node.isPassword()||node.isEditable()||RISK.matcher(clean(node.getText())+" "+clean(node.getContentDescription())+" "+clean(node.getViewIdResourceName())).find();
    }
    private static boolean dangerousSubtree(AccessibilityNodeInfo node,int depth,int[] budget){
        if(depth>9||++budget[0]>100)return true;
        if(dangerous(node))return true;
        for(int i=0;i<node.getChildCount();i++){
            AccessibilityNodeInfo child=node.getChild(i);if(child==null)continue;
            try{if(child.isVisibleToUser()&&dangerousSubtree(child,depth+1,budget))return true;}finally{child.recycle();}
        }
        return false;
    }
    private static void scan(AccessibilityNodeInfo n,Scan s,int depth){
        if(depth>MAX_DEPTH||s.count++>=MAX_NODES){s.truncated=true;return;}
        if(!n.isVisibleToUser())return;
        String txt=clean(n.getText()),desc=clean(n.getContentDescription()),id=clean(n.getViewIdResourceName());
        if(n.isPassword()||SECRET.matcher(txt+" "+desc+" "+id).find()){s.sensitive=true;return;}
        String label=n.isEditable()?"[输入框内容隐藏]":safeDisplay(!txt.isEmpty()?txt:desc);
        if(s.lines.size()<MAX_LINES&&(!label.isEmpty()||n.isClickable()&&!id.isEmpty())){
            String line=(n.isClickable()&&!dangerous(n)?"[可点击] ":"")+label;
            if(n.isClickable()&&!dangerous(n)&&!id.isEmpty())line+=" {"+maskId(id)+"}";
            if(!s.lines.contains(line))s.lines.add(line);
        }
        if(matches(n,s.target)&&!dangerous(n)&&n.isEnabled()){
            // Obtain only matched visible elements. Exact target must resolve uniquely.
            s.hits.add(AccessibilityNodeInfo.obtain(n));
        }
        for(int i=0;i<n.getChildCount();i++){
            if(s.sensitive||s.truncated)break;
            AccessibilityNodeInfo child=n.getChild(i);if(child==null)continue;
            try{scan(child,s,depth+1);}finally{child.recycle();}
        }
    }
    private static Scan inspect(WindowRoot w,String target){Scan s=new Scan(target);scan(w.root,s,0);return s;}
    static String currentPackage(){
        PetAccessibilityService service=live;if(service==null)return "";
        WindowRoot w=service.foreground();if(w==null)return "";
        try{Scan scan=inspect(w,"");try{return scan.sensitive||scan.truncated?"":w.pkg;}finally{scan.close();}}catch(RuntimeException e){return "";}finally{w.close();}
    }
    static String screenText(){
        PetAccessibilityService service=live;if(service==null)return OFF;
        WindowRoot w=service.foreground();if(w==null)return DENIED;
        try{Scan scan=inspect(w,"");
            try{if(scan.sensitive||scan.truncated)return DENIED;
                StringBuilder b=new StringBuilder("应用：").append(w.pkg).append("\n屏幕文字（输入框与号码隐藏）：");
                for(String line:scan.lines){if(b.length()+line.length()+1>MAX_TEXT)break;b.append('\n').append(line);}
                return b.toString();
            }finally{scan.close();}
        }catch(RuntimeException e){return "读取失败，请返回普通页面重试。";}finally{w.close();}
    }
    private static AccessibilityNodeInfo actionable(AccessibilityNodeInfo target){
        AccessibilityNodeInfo node=AccessibilityNodeInfo.obtain(target);
        for(int i=0;node!=null&&i<5;i++){
            if(!node.isVisibleToUser()||dangerous(node)){node.recycle();return null;}
            if(node.isClickable()&&node.isEnabled()){
                if(dangerousSubtree(node,0,new int[]{0})){node.recycle();return null;}
                return node;
            }
            AccessibilityNodeInfo parent=node.getParent();node.recycle();node=parent;
        }
        if(node!=null)node.recycle();return null;
    }
    static String describeClick(String target){return clickInternal(target,null,true);}
    static String click(String target,String expectedPackage){return clickInternal(target,expectedPackage,false);}
    private static String clickInternal(String target,String expectedPackage,boolean preview){
        PetAccessibilityService service=live;if(service==null)return OFF;
        String label=clean(target);
        if(label.isEmpty()||label.length()>100||RISK.matcher(label).find())return "只能点击普通可见按钮，敏感提交或权限操作请自己完成。";
        WindowRoot w=service.foreground();if(w==null)return DENIED;
        try{
            if(!preview&&(expectedPackage==null||expectedPackage.isEmpty()||!w.pkg.equals(expectedPackage)))return "当前应用已变化，取消本次点击。";
            Scan scan=inspect(w,label);
            try{
                if(scan.sensitive||scan.truncated)return DENIED;
                if(scan.hits.size()!=1)return scan.hits.isEmpty()?"没有找到完全匹配的可见按钮。":"匹配到多个按钮，请指定唯一名称或资源ID。";
                AccessibilityNodeInfo node=actionable(scan.hits.get(0));
                if(node==null)return "目标不是安全的普通可点击按钮。";
                try{
                    if(preview)return "准备点击："+label+"（"+w.pkg+"）";
                    // Refresh and verify the node immediately before the only allowed action.
                    WindowRoot now=service.foreground();
                    if(now==null)return DENIED;
                    try{if(now.windowId!=w.windowId||!now.pkg.equals(w.pkg)||!node.refresh()||dangerous(node)||!node.isVisibleToUser()||!node.isEnabled())return "目标或页面已变化，点击已取消。";}
                    finally{now.close();}
                    return node.performAction(AccessibilityNodeInfo.ACTION_CLICK)?"已点击："+label:"系统未执行点击，请手动操作。";
                }finally{node.recycle();}
            }finally{scan.close();}
        }catch(RuntimeException e){return "点击失败，请重试。";}finally{w.close();}
    }
    static String swipe(String direction,String expectedPackage){
        PetAccessibilityService service=live;if(service==null)return OFF;
        String d=normalized(direction);float dx=0,dy=0;
        switch(d){case "up":case "向上":case "上":dy=-1;break;case "down":case "向下":case "下":dy=1;break;case "left":case "向左":case "左":dx=-1;break;case "right":case "向右":case "右":dx=1;break;default:return "只支持上下左右四个滑动方向。";}
        WindowRoot w=service.foreground();if(w==null)return DENIED;
        try{
            if(expectedPackage==null||!expectedPackage.equals(w.pkg))return "当前应用已变化，滑动已取消。";
            Scan scan=inspect(w,"");try{if(scan.sensitive||scan.truncated)return DENIED;}finally{scan.close();}
            Rect b=new Rect();w.root.getBoundsInScreen(b);
            if(b.width()<100||b.height()<100)return "可滑动的应用区域太小。";
            float x=b.exactCenterX(),y=b.exactCenterY(),mx=b.width()*.23f,my=b.height()*.23f;
            Path path=new Path();path.moveTo(x-dx*mx,y-dy*my);path.lineTo(x+dx*mx,y+dy*my);
            GestureDescription gesture=new GestureDescription.Builder().addStroke(new GestureDescription.StrokeDescription(path,0,420)).build();
            WindowRoot now=service.foreground();if(now==null)return DENIED;try{if(!now.pkg.equals(w.pkg)||now.windowId!=w.windowId)return "当前页面变化，滑动已取消。";}finally{now.close();}
            return service.dispatchGesture(gesture,null,null)?"已请求滑动。":"系统未执行滑动，请手动操作。";
        }catch(RuntimeException e){return "滑动失败，请重试。";}finally{w.close();}
    }
    static void screenshot(Consumer<Bitmap> done,Consumer<String> fail){
        PetAccessibilityService service=live;
        if(service==null){fail.accept(OFF);return;}
        if(Build.VERSION.SDK_INT<30){fail.accept("截屏需要 Android 11 或更新版本。");return;}
        WindowRoot w=service.foreground();if(w==null){fail.accept(DENIED);return;}
        final String pkg=w.pkg;final int win=w.windowId;final Rect appBounds=new Rect();w.root.getBoundsInScreen(appBounds);
        try{Scan s=inspect(w,"");try{if(s.sensitive||s.truncated){fail.accept(DENIED);return;}}finally{s.close();}}
        catch(RuntimeException e){fail.accept(DENIED);return;}finally{w.close();}
        try{
            service.takeScreenshot(Display.DEFAULT_DISPLAY,service.getMainExecutor(),new TakeScreenshotCallback(){
                @Override public void onSuccess(ScreenshotResult result){
                    HardwareBuffer buffer=result.getHardwareBuffer();Bitmap hw=null,safe=null;
                    try{
                        WindowRoot now=service.foreground();
                        if(now==null){fail.accept(DENIED);return;}
                        try{
                            if(!pkg.equals(now.pkg)||win!=now.windowId){fail.accept("页面已变化，截屏取消。");return;}
                            Scan scan=inspect(now,"");try{if(scan.sensitive||scan.truncated){fail.accept(DENIED);return;}}finally{scan.close();}
                        }finally{now.close();}
                        hw=Bitmap.wrapHardwareBuffer(buffer,result.getColorSpace());
                        if(hw==null){fail.accept("截屏无法读取。");return;}
                        safe=hw.copy(Bitmap.Config.ARGB_8888,false);
                        if(safe==null){fail.accept("截屏无法读取。");return;}
                        Rect crop=new Rect(0,0,safe.getWidth(),safe.getHeight());
                        if(!crop.intersect(appBounds)||crop.width()<100||crop.height()<100){fail.accept("应用显示区域不可读。");return;}
                        Bitmap appImage=Bitmap.createBitmap(safe,crop.left,crop.top,crop.width(),crop.height());if(appImage!=safe)safe.recycle();safe=appImage;
                        float scale=Math.min(1f,768f/Math.max(safe.getWidth(),safe.getHeight()));
                        if(scale<1){Bitmap scaled=Bitmap.createScaledBitmap(safe,Math.max(1,Math.round(safe.getWidth()*scale)),Math.max(1,Math.round(safe.getHeight()*scale)),true);if(scaled!=safe)safe.recycle();safe=scaled;}
                        Bitmap output=safe;safe=null;done.accept(output);
                    }catch(RuntimeException e){fail.accept("截屏失败，请手动操作。");}
                    finally{if(safe!=null)safe.recycle();if(hw!=null)hw.recycle();if(buffer!=null)buffer.close();}
                }
                @Override public void onFailure(int errorCode){fail.accept("系统未提供截屏（可能是受保护页面或系统限制）。");}
            });
        }catch(RuntimeException e){fail.accept("系统无法截屏，请检查权限和版本。");}
    }
}
