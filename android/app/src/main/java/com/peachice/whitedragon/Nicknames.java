package com.peachice.whitedragon;
/** A locally editable nickname may coexist with, but never replace, the fixed character identity. */
final class Nicknames {
    static final String IDENTITY="GPT小白龙",KEY="pet_nickname";
    static final int MAX_CODEPOINTS=12;
    static String clean(Object value){
        if(!(value instanceof String))return null;
        String raw=(String)value,text=raw.trim();if(text.codePointCount(0,text.length())>MAX_CODEPOINTS)return null;
        for(int i=0;i<raw.length();){int c=raw.codePointAt(i);int type=Character.getType(c);
            if(Character.isISOControl(c)||type==Character.FORMAT||type==Character.SURROGATE||type==Character.LINE_SEPARATOR||type==Character.PARAGRAPH_SEPARATOR||c=='{'||c=='}'||c=='<'||c=='>')return null;
            i+=Character.charCount(c);
        }
        return text;
    }
    static String value(Object value){String clean=clean(value);return clean==null?"":clean;}
    static String display(Object value){String name=value(value);return name.isEmpty()?IDENTITY:name;}
    private static boolean noChange(String s){return s.contains("不要")||s.contains("不想")||s.contains("别改")||s.contains("不许")||s.contains("禁止")||s.contains("如果")||s.contains("假如")||s.contains("比如")||s.contains("示例")||s.contains("don't")||s.contains("do not")||s.contains("what if");}
    static boolean requested(String user){
        if(user==null)return false;String s=user.toLowerCase(java.util.Locale.ROOT);
        // Strong explicit rename phrases permit a reversible direct update; ambiguous requests are proposed for confirmation.
        if(noChange(s)||s.contains("是什么")||s.contains("叫什么")||s.contains("什么昵称"))return false;
        return s.contains("以后叫")||s.contains("你就叫")||s.contains("昵称改")||s.contains("改昵称")||s.contains("改个昵称")||s.contains("取个昵称")||s.contains("起个昵称")||s.contains("昵称叫")||s.contains("设置昵称")||s.contains("取消昵称")||s.contains("清空昵称")||s.contains("给自己取名")||s.contains("给自己起名")||s.contains("给自己取个名")||s.contains("给自己起个名")||s.contains("rename yourself")||s.contains("set your nickname")||s.contains("change your nickname");
    }
    static boolean mentions(String user){
        if(user==null)return false;String s=user.toLowerCase(java.util.Locale.ROOT);
        return !noChange(s)&&(requested(user)||s.contains("昵称")||s.contains("小名")||s.contains("取名")||s.contains("起名")||s.contains("名字")||s.contains("叫你")||s.contains("你叫")||s.contains("称呼")||s.contains("nickname")||s.contains("name yourself")||s.contains("rename"));
    }
}
