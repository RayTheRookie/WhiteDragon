package com.peachice.whitedragon;
import android.content.Context;
import android.content.res.AssetManager;
import android.graphics.Bitmap;
import java.io.InputStream;
import java.io.IOException;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.atomic.AtomicInteger;

public final class CasinoSceneBitmapCacheTest {
    static void check(boolean b,String msg){if(!b)throw new AssertionError(msg);}
    static final class TestContext extends Context {
        final AtomicInteger reads=new AtomicInteger();
        final AssetManager assets=new AssetManager(){
            @Override public InputStream open(String name)throws IOException{
                int n=reads.incrementAndGet();
                if(name.equals("__transient_cache_test.png")&&n==1)throw new IOException("transient");
                return super.open("blackjack_button_normal.png");
            }
        };
        @Override public AssetManager getAssets(){return assets;}
    }
    public static void main(String[] args)throws Exception{
        Context c=new Context();Bitmap a=CasinoSceneBitmapCache.load(c,"poker_bg_wide.png");
        check(a!=null&&CasinoSceneBitmapCache.load(new Context(),"poker_bg_wide.png")==a,"same bitmap identity across contexts");
        check(new TownAssets(c).image("poker_bg_wide.png")==a,"stage and scene share source");
        TestContext flaky=new TestContext();
        check(CasinoSceneBitmapCache.load(flaky,"__transient_cache_test.png")==null,"expected missing");
        Bitmap b=CasinoSceneBitmapCache.load(flaky,"__transient_cache_test.png");
        check(b!=null&&flaky.reads.get()==2,"failed decode not cached");
        check(CasinoSceneBitmapCache.load(flaky,"__transient_cache_test.png")==b&&flaky.reads.get()==2,"reuse while live");
        b.recycle();Bitmap fresh=CasinoSceneBitmapCache.load(flaky,"__transient_cache_test.png");
        check(fresh!=b&&fresh!=null&&!fresh.isRecycled()&&flaky.reads.get()==3,"recycled entry discarded");
        TestContext concurrent=new TestContext();Bitmap[] results=new Bitmap[8];Thread[] threads=new Thread[8];CountDownLatch start=new CountDownLatch(1);
        for(int i=0;i<threads.length;i++){final int k=i;threads[i]=new Thread(()->{try{start.await();results[k]=CasinoSceneBitmapCache.load(concurrent,"__concurrent_cache_test.png");}catch(InterruptedException e){Thread.currentThread().interrupt();}});threads[i].start();}
        start.countDown();for(Thread t:threads)t.join();
        for(Bitmap im:results)check(im!=null&&im==results[0],"concurrent loader identity");
        check(concurrent.reads.get()==1,"one decode under concurrency");
        System.out.println("PASS casino shared bitmap identity, stage reuse, transient failure, recycled entry and concurrent decoding.");
    }
}