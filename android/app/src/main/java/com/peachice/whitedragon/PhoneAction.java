package com.peachice.whitedragon;

import java.math.BigInteger;
import java.util.Iterator;
import org.json.JSONObject;

/** A remote model's untrusted, single-action proposal. Parsing does not authorize or execute anything. */
final class PhoneAction {
    final String kind,target,label,direction;
    final int hour,minute,seconds;
    private PhoneAction(String kind,String target,String label,String direction,int hour,int minute,int seconds){
        this.kind=kind;this.target=target;this.label=label;this.direction=direction;
        this.hour=hour;this.minute=minute;this.seconds=seconds;
    }
    static PhoneAction parse(JSONObject o){
        if(o==null)return null;
        String kind=str(o,"kind",32,true);
        if(kind==null)return null;
        String target="",label="",direction="";
        int hour=-1,minute=-1,seconds=-1;
        switch(kind){
            case "open_app":
                if(!only(o,"target"))return null;
                target=str(o,"target",100,true);
                // Exact app label, or Android package name. Never accept a URI or a shell/intent expression.
                if(target==null||target.contains("/")||target.contains(":")||target.contains("\\")||target.contains(";")||target.contains("<")||target.contains(">")||target.contains("{")||target.contains("}"))return null;
                break;
            case "set_alarm":
                if(!only(o,"hour","minute","label"))return null;
                hour=integer(o,"hour",0,23);minute=integer(o,"minute",0,59);
                label=str(o,"label",80,false);
                if(hour<0||minute<0||label==null)return null;
                break;
            case "set_timer":
                if(!only(o,"seconds","label"))return null;
                seconds=integer(o,"seconds",1,86400);
                label=str(o,"label",80,false);
                if(seconds<0||label==null)return null;
                break;
            case "status": case "read_notifications": case "read_screen": case "screenshot":
                if(!only(o))return null;
                break;
            case "click":
                if(!only(o,"target"))return null;
                target=str(o,"target",120,true);
                if(target==null)return null;
                break;
            case "swipe":
                if(!only(o,"direction"))return null;
                direction=str(o,"direction",8,true);
                if(!"up".equals(direction)&&!"down".equals(direction)&&!"left".equals(direction)&&!"right".equals(direction))return null;
                break;
            default:return null;
        }
        return new PhoneAction(kind,target,label,direction,hour,minute,seconds);
    }
    private static boolean only(JSONObject o,String... fields){
        Iterator<String> keys=o.keys();
        while(keys.hasNext()){
            String k=keys.next();
            if("kind".equals(k))continue;
            boolean found=false;
            for(String field:fields)if(field.equals(k)){found=true;break;}
            if(!found)return false;
        }
        return true;
    }
    private static String str(JSONObject o,String field,int max,boolean required){
        if(!o.has(field))return required?null:"";
        Object value=o.opt(field);
        if(!(value instanceof String))return null;
        String s=((String)value);
        if(s.codePointCount(0,s.length())>max)return null;
        for(int i=0;i<s.length();){
            int c=s.codePointAt(i);i+=Character.charCount(c);
            if(Character.isISOControl(c)||Character.getType(c)==Character.FORMAT||Character.getType(c)==Character.SURROGATE||c==0x2028||c==0x2029)return null;
        }
        s=s.trim();
        return s.isEmpty()&&required?null:s;
    }
    private static int integer(JSONObject o,String key,int min,int max){
        Object value=o.opt(key);
        if(!(value instanceof Byte||value instanceof Short||value instanceof Integer||value instanceof Long||value instanceof BigInteger))return -1;
        try{
            BigInteger n=new BigInteger(value.toString());
            if(n.compareTo(BigInteger.valueOf(min))<0||n.compareTo(BigInteger.valueOf(max))>0)return -1;
            return n.intValue();
        }catch(NumberFormatException e){return -1;}
    }
}
