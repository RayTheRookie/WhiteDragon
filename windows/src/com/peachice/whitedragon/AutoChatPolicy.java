package com.peachice.whitedragon;
import java.util.ArrayDeque;
import java.util.Random;
/** Adjustable rolling 24h rate limit plus random eligible delays; no retry or hidden calls. */
final class AutoChatPolicy {
    static final int DAILY_LIMIT=12,MAX_LIMIT=144,MIN_COOLDOWN_SECONDS=15,MAX_COOLDOWN_SECONDS=3600;
    static final long COOLDOWN=180000L,EVENT_EXPIRES=20000L,DAY=86400000L;
    static final long IDLE_MIN=300000L,IDLE_MAX=540000L;
    private final Random random;
    private final ArrayDeque<Long> attempts=new ArrayDeque<>();
    int day,used,limit=DAILY_LIMIT;long lastWall,cooldown=COOLDOWN;
    private long eventAt=-1,eventUntil=-1,idleAt=-1,lastInteraction=-1;
    AutoChatPolicy(){this(System.nanoTime());}
    AutoChatPolicy(long seed){random=new Random(seed);}
    void configure(int count,int seconds){
        int n=Math.max(0,Math.min(MAX_LIMIT,count));long c=1000L*Math.max(MIN_COOLDOWN_SECONDS,Math.min(MAX_COOLDOWN_SECONDS,seconds));
        if(n!=limit||c!=cooldown){limit=n;cooldown=c;resetTransient();}
    }
    void restore(int day,int count,long last){this.day=day;lastWall=Math.max(0,last);attempts.clear();if(lastWall>0)for(int i=0;i<Math.min(MAX_LIMIT,Math.max(0,count));i++)attempts.add(lastWall);used=attempts.size();}
    void restoreWindow(String encoded){if(encoded==null||encoded.isEmpty())return;try{ArrayDeque<Long> values=new ArrayDeque<>();long prev=0;for(String s:encoded.split(",")){long v=Long.parseLong(s);if(v<prev||v<=0||values.size()>=MAX_LIMIT)return;values.add(v);prev=v;}attempts.clear();attempts.addAll(values);used=attempts.size();if(prev>0)lastWall=Math.max(lastWall,prev);}catch(Exception ignored){}}
    String saveWindow(){StringBuilder b=new StringBuilder();for(long v:attempts){if(b.length()>0)b.append(',');b.append(v);}return b.toString();}
    int currentUsed(long wall){while(!attempts.isEmpty()&&wall>=attempts.peekFirst()&&wall-attempts.peekFirst()>=DAY)attempts.removeFirst();used=attempts.size();return used;}
    void resetTransient(){eventAt=eventUntil=idleAt=lastInteraction=-1;}
    private long idleDelay(){long min=Math.max(60000,cooldown*5/3),max=Math.max(min+30000,cooldown*3);return min+random.nextInt((int)(max-min+1));}
    void observeInteraction(long now){if(now!=lastInteraction){lastInteraction=now;idleAt=now+idleDelay();}}
    void event(long now){observeInteraction(now);if(eventAt<0&&random.nextInt(4)==0){eventAt=now+1500+random.nextInt(4001);eventUntil=now+EVENT_EXPIRES;}}
    void day(int today){day=today;}
    String poll(boolean eligible,long now,long wall,int today){
        day(today);currentUsed(wall);if(idleAt<0)observeInteraction(now);
        if(eventUntil>=0&&now>eventUntil){eventAt=eventUntil=-1;}
        if(!eligible||used>=limit||(lastWall>0&&(wall<lastWall||wall-lastWall<cooldown)))return null;
        if(eventAt>=0&&now>=eventAt){eventAt=eventUntil=-1;return "interaction";}
        if(idleAt>=0&&now>=idleAt)return "idle";
        return null;
    }
    void attempted(long now,long wall,int today){day(today);currentUsed(wall);if(used<limit){attempts.add(wall);used=attempts.size();}lastWall=wall;eventAt=eventUntil=-1;idleAt=now+idleDelay();}
}
