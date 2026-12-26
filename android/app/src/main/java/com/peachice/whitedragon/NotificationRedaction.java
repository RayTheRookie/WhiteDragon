package com.peachice.whitedragon;

import java.util.Locale;
import java.util.regex.Pattern;

/** Local-only notification preview filter; no network, feedback or persistent records. */
final class NotificationRedaction {
    static final int TITLE_LIMIT=80,TEXT_LIMIT=150;
    private static final Pattern AUTH=Pattern.compile("(?iu)(验证码|动态码|校验码|短信码|一次性密码|一次性口令|登录密码|支付密码|提取码|取件码|安全码|身份验证|授权登录|登录验证|二次验证|双重验证|重置密码|访问令牌|密码|密钥|银行卡|信用卡|账户余额|账户变动|消费金额|交易金额|转账|收款|付款|支付成功|账单|还款|金融|证券|医嘱|诊断|检查报告|病历|otp\\b|passcode|password|one[- ]?time|verification code|security code|authentication|login code|reset code|api.?key|access token|credit card|debit card|account balance|bank account|transaction|payment|transfer|medical|diagnosis|prescription)");
    private static final Pattern MAIL=Pattern.compile("(?i)\\b[A-Z0-9._%+-]+@[A-Z0-9.-]+\\.[A-Z]{2,}\\b");
    private static final Pattern PHONE=Pattern.compile("(?<!\\d)(?:[+]?[0-9][0-9() .\\-]{6,}[0-9])(?!\\d)");
    private static final Pattern NUMBER=Pattern.compile("(?<!\\d)\\d{4,8}(?!\\d)");
    private static final Pattern URL=Pattern.compile("(?iu)(?:https?://|www\\.)[^\\s，。、！？；]+");
    private static final Pattern TOKEN=Pattern.compile("(?i)(?<![A-Z0-9])(?=[A-Z0-9_-]{18,})(?=[A-Z0-9_-]*[A-Z])(?=[A-Z0-9_-]*[0-9])[A-Z0-9_-]+");
    static boolean privateCategory(String category){
        String c=category==null?"":category.toLowerCase(Locale.ROOT);
        return c.equals("msg")||c.equals("message")||c.equals("social")||c.equals("email")||c.equals("call")||c.equals("missed_call")||c.equals("voicecall")||c.equals("voicemail")||c.equals("authentication")||c.equals("location_sharing");
    }
    static boolean sensitive(String title,String text){return AUTH.matcher(safe(title)+" "+safe(text)).find();}
    private static String safe(String s){return s==null?"":s;}
    private static String scrub(String value,int max) {
        String s=safe(value).replaceAll("[\\p{Cntrl}\\s]+"," ").trim();
        s=MAIL.matcher(s).replaceAll("[地址已隐藏]");
        s=URL.matcher(s).replaceAll("[链接已隐藏]");
        s=PHONE.matcher(s).replaceAll("[号码已隐藏]");
        s=NUMBER.matcher(s).replaceAll("[数字已隐藏]");
        s=TOKEN.matcher(s).replaceAll("[令牌已隐藏]");
        int count=s.codePointCount(0,s.length());
        if(count>max)s=s.substring(0,s.offsetByCodePoints(0,max-1))+"…";
        return s;
    }
    static String app(String name){return scrub(name,40);}
    static String preview(String title,String text,String category,boolean hidden){
        if(hidden||privateCategory(category)||sensitive(title,text))return "（私密或敏感通知，内容已隐藏）";
        String t=scrub(title,TITLE_LIMIT),m=scrub(text,TEXT_LIMIT);
        if(t.isEmpty()&&m.isEmpty())return "（未提供可读文字）";
        if(t.equals(m))return t;
        return t.isEmpty()?m:m.isEmpty()?t:t+" · "+m;
    }
}
