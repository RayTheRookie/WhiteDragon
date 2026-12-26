package com.peachice.whitedragon;

import java.util.ArrayDeque;
import java.util.concurrent.Executor;

public final class PerformanceTest {
    static void check(boolean ok){if(!ok)throw new AssertionError();}
    public static void main(String[] args){
        ArrayDeque<Runnable> q=new ArrayDeque<>();
        Executor worker=q::add;
        AtlasCache<String> c=new AtlasCache<>(6,worker,new AtlasCache.Loader<String>(){
            public String read(String name){
                if(name.equals("err"))throw new IllegalStateException();
                return name;
            }
            public int bytes(String name){ return name.length(); }
        });
        for(int i=0;i<200;i++)check(c.request("aaa")==null);
        check(q.size()==1);q.remove().run();
        check(c.request("bbb")==null);q.remove().run();
        check(c.request("aaa").equals("aaa"));
        check(c.request("ccc")==null);q.remove().run();
        check(c.request("aaa")!=null&&c.request("bbb")==null);
        c.clear();c.request("bbb");check(q.size()==2);q.remove().run();
        check(c.request("bbb")==null&&q.size()==1);q.remove().run();
        check(c.request("bbb")!=null);
        for(String bad:new String[]{"err","oversized"}){
            c.request(bad);q.remove().run();check(c.request(bad)==null&&q.isEmpty());
        }
        check(c.request("bbb")!=null);
        // Late decode must never jump from fallback to HD within an animation.
        AtlasCache.Selection<String> pick=new AtlasCache.Selection<>();
        c.clear();
        check(pick.select(c,"abc",1)==null);
        check(q.size()==1);q.remove().run();
        check(pick.select(c,"abc",1)==null);
        check("abc".equals(pick.select(c,"abc",2)));
        // Ready art remains pinned across eviction and memory-pressure clears.
        c.clear();check("abc".equals(pick.select(c,"abc",2)));
        check(pick.select(c,null,2)==null);
        check(pick.select(c,"abc",3)==null);q.remove().run();
        pick.pin("abc",4,c.request("abc"));c.clear();
        check("abc".equals(pick.select(c,"abc",4)));
        check(c.failed("missing")==false);
        check(FramePolicy.delay(true,true,false,false)==65);
        check(FramePolicy.delay(false,true,true,true)==16);
        check(FramePolicy.delay(false,false,false,false)==16);
        check(FramePolicy.delay(false,true,false,false)==32);
        check(FramePolicy.delay(false,true,false,true)==40);
        System.out.println("PerformanceTest passed");
    }
}
