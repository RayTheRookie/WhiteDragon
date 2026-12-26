package com.peachice.whitedragon;

import android.content.SharedPreferences;
import java.util.ArrayDeque;
import java.util.Random;
import java.util.StringJoiner;

/** Independent rolling budget shared across windows and restarts. Persist only times and limit. */
final class WatchBudget {
    static final long DAY=86_400_000L;
    static final int MAX=1440;
    private final SharedPreferences prefs;
    private final ArrayDeque<Long> times=new ArrayDeque<>();
    private final Random random;
    private volatile int limit,used;
    WatchBudget(SharedPreferences prefs, Random random,long now){
        this.prefs=prefs;this.random=random;
        limit=Math.max(1,Math.min(MAX,prefs.getInt("limit",12)));
        String saved=prefs.getString("frames","");
        if(!saved.isEmpty())for(String item:saved.split(","))times.add(Long.parseLong(item));
        prune(now);
    }
    int count(){return used;}
    int limit(){return limit;}
    boolean configure(int n){
        if(n<1||n>MAX||!prefs.edit().putInt("limit",n).commit())return false;
        limit=n;return true;
    }
    private void prune(long now){
        while(!times.isEmpty()&&now>=times.peekFirst()&&now-times.peekFirst()>=DAY)times.removeFirst();
        used=times.size();
    }
    boolean free(long now){prune(now);return used<limit&&(times.isEmpty()||now>=times.peekLast());}
    boolean record(long now){
        if(!free(now))return false;
        times.add(now);used=times.size();
        StringJoiner encoded=new StringJoiner(",");
        for(long time:times)encoded.add(Long.toString(time));
        return prefs.edit().putString("frames",encoded.toString()).commit();
    }
    long randomDelay(boolean first){
        long spacing=DAY/limit;
        long lower=first?20000:spacing/2;
        long upper=first?Math.min(300000,spacing):spacing+spacing/2;
        return lower+(long)(random.nextDouble()*(upper-lower));
    }
}
