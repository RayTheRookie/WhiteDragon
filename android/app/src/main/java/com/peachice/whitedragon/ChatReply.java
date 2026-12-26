package com.peachice.whitedragon;
import java.util.Locale;
import org.json.JSONObject;
import org.json.JSONTokener;

/**
 * The model can suggest bounded cosmetic effects or a single typed local game-action proposal.
 * Parsing does not grant authorization; the platform validates and executes existing game rules.
 */
final class ChatReply {
    static final String[] DELTA_KEYS={"affection","health","fullness","energy","knowledge","fitness","mood","cleanliness"};
    final String dialogue, action,nickname;
    final int[] delta;
    final PhoneAction phoneAction;
    final GameAction gameAction;
    final boolean gameActionPresent;
    private ChatReply(String dialogue,String action,int[] delta,PhoneAction phoneAction,String nickname){this(dialogue,action,delta,phoneAction,nickname,null,false);}
    private ChatReply(String dialogue,String action,int[] delta,PhoneAction phoneAction,String nickname,GameAction gameAction,boolean gameActionPresent){this.dialogue=dialogue;this.action=action;this.delta=delta;this.phoneAction=phoneAction;this.nickname=nickname;this.gameAction=gameAction;this.gameActionPresent=gameActionPresent;}
    private static String sanitizeDialogue(String s){
        String line=ChatApi.singleLine(s);
        if(line.codePointCount(0,line.length())>60)line=ChatApi.shorten(line,59)+"…";
        return line;
    }
    private static ChatReply fallback(String s){
        String d=sanitizeDialogue(s);
        if(d.isEmpty())d="唔，小龙刚刚没听清楚。";
        return new ChatReply(d,"idle",new int[DELTA_KEYS.length],null,null);
    }
    private static ChatReply malformed(String raw){
        // A structured but malformed tool-bearing reply must be visible to the tool dispatcher
        // as an invalid proposal rather than becoming a visual observation or ordinary dialogue.
        if(raw!=null&&java.util.regex.Pattern.compile("\"game_action\"\\s*:").matcher(raw).find()){
            ChatReply base=fallback("");return new ChatReply(base.dialogue,"idle",new int[DELTA_KEYS.length],null,null,null,true);
        }
        return fallback("");
    }
    private static String cleanReasoning(String raw){
        return raw.replaceAll("(?is)<(think|thinking|reasoning)>.*?</\\1>","")
                  .replaceAll("(?is)<(think|thinking|reasoning)>.*$","").trim();
    }
    static ChatReply parse(String raw){
        if(raw==null||raw.length()>262144)return fallback("");
        String s=cleanReasoning(raw);
        // Accept one fenced JSON object, but not objects hidden among language or extra blocks.
        if(s.startsWith("```")){
            int first=s.indexOf('\n');
            if(first<0||!s.endsWith("```"))return malformed(s);
            String label=s.substring(3,first).trim();
            if(!label.isEmpty()&&!"json".equalsIgnoreCase(label))return malformed(s);
            s=s.substring(first+1,s.length()-3).trim();
            if(!s.startsWith("{")||!s.endsWith("}"))return malformed(s);
        }
        if(!s.startsWith("{")||!s.endsWith("}")){
            // A malformed or partial structured result must never leak raw object syntax to dialogue.
            return s.indexOf('{')>=0||s.indexOf('}')>=0||s.indexOf('[')>=0||s.indexOf(']')>=0||s.contains("```")?malformed(s):fallback(s);
        }
        try{
            if(!new StrictJson(s).valid())return malformed(s);
            JSONTokener tok=new JSONTokener(s);
            Object value=tok.nextValue();
            if(!(value instanceof JSONObject)||tok.nextClean()!=0)return malformed(s);
            JSONObject o=(JSONObject)value;
            Object d=o.opt("dialogue");
            if(!(d instanceof String))return malformed(s);
            String dialogue=sanitizeDialogue((String)d);
            if(dialogue.isEmpty()||dialogue.indexOf('{')>=0||dialogue.indexOf('}')>=0||dialogue.contains("```"))return malformed(s);
            Object a=o.opt("action");
            String action=a instanceof String?((String)a).trim().toLowerCase(Locale.ROOT):"idle";
            switch(action){
                case "idle":case "wave":case "happy":case "heart":case "think":case "pout":case "stretch":case "head_pat":case "wing":case "nap":case "peek":break;
                default:action="idle";
            }
            // A malformed game proposal must not degrade into an unrelated mutation. Null/absent
            // preserves the legacy protocol; any non-null proposal, including bad fields, is isolated.
            if(present(o,"game_action")){
                GameAction proposal=GameAction.parse(o.optJSONObject("game_action"));
                if(present(o,"phone_action")||present(o,"nickname")||!zeroGameDelta(o))proposal=null;
                return new ChatReply(dialogue,"idle",new int[DELTA_KEYS.length],null,null,proposal,true);
            }
            JSONObject effects=o.optJSONObject("delta");
            int[] delta=new int[DELTA_KEYS.length];int budget=6;
            if(effects!=null)for(int i=0;i<delta.length;i++){
                Object num=effects.opt(DELTA_KEYS[i]);
                // Strict integral JSON numbers only, no coercion of strings, booleans or floating points.
                if(!(num instanceof Byte||num instanceof Short||num instanceof Integer||num instanceof Long||num instanceof java.math.BigInteger))continue;
                int n;
                try{
                    java.math.BigInteger integer=new java.math.BigInteger(num.toString());
                    n=integer.compareTo(java.math.BigInteger.valueOf(2))>0?2:integer.compareTo(java.math.BigInteger.valueOf(-2))<0?-2:integer.intValue();
                }catch(NumberFormatException e){continue;}
                n=Math.max(-budget,Math.min(budget,n));
                delta[i]=n;budget-=Math.abs(n);
            }
            return new ChatReply(dialogue,action,delta,PhoneAction.parse(o.optJSONObject("phone_action")),Nicknames.clean(o.opt("nickname")));
        }catch(Exception ignored){return malformed(s);}
    }
    private static boolean present(JSONObject o,String field){Object value=o.opt(field);return value!=null&&value!=JSONObject.NULL;}
    private static boolean zeroGameDelta(JSONObject o){
        if(!present(o,"delta"))return true;
        JSONObject d=o.optJSONObject("delta");if(d==null)return false;
        java.util.Iterator<String> keys=d.keys();while(keys.hasNext()){
            String key=keys.next();boolean known=false;for(String allowed:DELTA_KEYS)if(allowed.equals(key)){known=true;break;}
            Object value=d.opt(key);if(!known||!(value instanceof Byte||value instanceof Short||value instanceof Integer||value instanceof Long||value instanceof java.math.BigInteger)||!"0".equals(value.toString()))return false;
        }return true;
    }
    // org.json accepts some JavaScript-like syntax on Android; validate RFC-style JSON first.
    private static final class StrictJson{
        private final String s;private int p;
        StrictJson(String s){this.s=s;}
        boolean valid(){try{ws();value(0);ws();return p==s.length();}catch(IllegalArgumentException e){return false;}}
        void ws(){while(p<s.length()&&" \r\n\t".indexOf(s.charAt(p))>=0)p++;}
        boolean take(char c){ws();if(p<s.length()&&s.charAt(p)==c){p++;return true;}return false;}
        void need(char c){if(!take(c))throw new IllegalArgumentException();}
        void value(int depth){
            if(depth>16)throw new IllegalArgumentException();ws();if(p>=s.length())throw new IllegalArgumentException();
            char c=s.charAt(p);
            if(c=='{'){p++;if(take('}'))return;java.util.HashSet<String> keys=new java.util.HashSet<>();
                do{ws();int start=p;string();try{String key=(String)new JSONTokener(s.substring(start,p)).nextValue();if(!keys.add(key))throw new IllegalArgumentException();}catch(Exception e){throw new IllegalArgumentException();}
                    need(':');value(depth+1);}while(take(','));need('}');return;}
            if(c=='['){p++;if(take(']'))return;do{value(depth+1);}while(take(','));need(']');return;}
            if(c=='"'){string();return;}
            if(s.startsWith("true",p)){p+=4;return;}
            if(s.startsWith("false",p)){p+=5;return;}
            if(s.startsWith("null",p)){p+=4;return;}
            number();
        }
        void string(){
            if(p>=s.length()||s.charAt(p++)!='"')throw new IllegalArgumentException();
            while(p<s.length()){
                char c=s.charAt(p++);
                if(c=='"')return;
                if(c<32)throw new IllegalArgumentException();
                if(c=='\\'){
                    if(p>=s.length())throw new IllegalArgumentException();
                    c=s.charAt(p++);
                    if(c=='u'){for(int i=0;i<4;i++)if(p>=s.length()||Character.digit(s.charAt(p++),16)<0)throw new IllegalArgumentException();}
                    else if("\\/\"bfnrt".indexOf(c)<0)throw new IllegalArgumentException();
                }
            }
            throw new IllegalArgumentException();
        }
        boolean digit(){return p<s.length()&&s.charAt(p)>='0'&&s.charAt(p)<='9';}
        void digits(){if(!digit())throw new IllegalArgumentException();while(digit())p++;}
        void number(){
            if(p<s.length()&&s.charAt(p)=='-')p++;
            if(p<s.length()&&s.charAt(p)=='0')p++;else digits();
            if(p<s.length()&&s.charAt(p)=='.'){p++;digits();}
            if(p<s.length()&&(s.charAt(p)=='e'||s.charAt(p)=='E')){
                p++;if(p<s.length()&&(s.charAt(p)=='+'||s.charAt(p)=='-'))p++;digits();
            }
        }
    }

}
