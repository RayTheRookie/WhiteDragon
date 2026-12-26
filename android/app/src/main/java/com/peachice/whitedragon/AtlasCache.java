package com.peachice.whitedragon;

import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.concurrent.Executor;

/** Single-flight loads. A draw keeps its local reference even if the cache evicts it. */
final class AtlasCache<T> {
    interface Loader<T> {
        T read(String name);
        int bytes(T value);
    }
    private final LinkedHashMap<String,T> ready=new LinkedHashMap<>(16,.75f,true);
    private final HashSet<String> pending=new HashSet<>(), missing=new HashSet<>();
    private final Executor worker;
    private final Loader<T> loader;
    private final int limit;
    private int used,epoch;

    AtlasCache(int limit,Executor worker,Loader<T> loader){
        this.limit=limit;this.worker=worker;this.loader=loader;
    }
    synchronized T request(String name){
        T value=ready.get(name);
        if(value==null&&!missing.contains(name)&&pending.add(name)){
            int generation=epoch;
            worker.execute(()->decode(name,generation));
        }
        return value;
    }
    synchronized boolean failed(String name){return missing.contains(name);}
    /**
     * A logical animation chooses its atlas exactly once. A late completion or
     * memory-pressure eviction must not replace its artwork in mid-cycle.
     * Holding the selected reference is safe even if the LRU no longer owns it.
     */
    static final class Selection<T>{
        private String name;
        private long segment;
        private T value;
        T select(AtlasCache<T> cache,String next,long epoch){
            if(next==null||cache==null){clear();return null;}
            if(!next.equals(name)||segment!=epoch){
                pin(next,epoch,cache.request(next));
            }
            return value;
        }
        void pin(String next,long epoch,T readyValue){name=next;segment=epoch;value=readyValue;}
        void clear(){name=null;segment=0;value=null;}
    }
    private void decode(String name,int generation){
        synchronized(this){if(generation!=epoch)return;}
        T value;
        try{value=loader.read(name);}
        catch(RuntimeException ex){value=null;}
        synchronized(this){
            if(generation!=epoch)return;
            pending.remove(name);
            int cost=value==null?0:loader.bytes(value);
            if(cost<=0||cost>limit){missing.add(name);return;}
            while(used>limit-cost){
                String oldest=ready.keySet().iterator().next();
                used-=loader.bytes(ready.remove(oldest));
            }
            ready.put(name,value);used+=cost;
        }
    }
    synchronized void clear(){
        epoch++;ready.clear();pending.clear();missing.clear();used=0;
    }
}
