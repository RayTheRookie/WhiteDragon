package com.peachice.whitedragon;

import android.content.Intent;
import android.content.SharedPreferences;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import javax.swing.SwingUtilities;
import javax.swing.Timer;
import org.json.JSONArray;

/** Real service manual dispatch/callback with a local deterministic fake transport.
 * Run against an isolated LOCALAPPDATA, never a real account or API. */
public final class DesktopGameActionTest {
    static void check(boolean yes,String why){if(!yes)throw new AssertionError(why);}
    static Field field(String name)throws Exception{Field f=PetService.class.getDeclaredField(name);f.setAccessible(true);return f;}
    static Object get(PetService p,String name)throws Exception{return field(name).get(p);}
    static Object call(PetService p,String name,Class<?>[] args,Object... values)throws Exception{
        Method m=PetService.class.getDeclaredMethod(name,args);m.setAccessible(true);return m.invoke(p,values);
    }
    static void waitReady(PetService p)throws Exception{
        if(!field("chatBusy").getBoolean(p))return;
        java.awt.SecondaryLoop loop=java.awt.Toolkit.getDefaultToolkit().getSystemEventQueue().createSecondaryLoop();
        long limit=System.nanoTime()+5_000_000_000L;
        Timer poll=new Timer(10,e->{try{if(!field("chatBusy").getBoolean(p)||System.nanoTime()>=limit)loop.exit();}catch(Exception ex){loop.exit();}});
        poll.start();loop.enter();poll.stop();check(!field("chatBusy").getBoolean(p),"async dispatch callback");
    }
    static void open(PetService p)throws Exception{call(p,"showChat",new Class<?>[]{boolean.class},false);}
    static void send(PetService p,String text)throws Exception{open(p);call(p,"sendChat",new Class<?>[]{String.class},text);waitReady(p);}
    static String answer(String action){return "{\"dialogue\":\"说谁傻呢！！！坏蛋\",\"action\":\"idle\",\"delta\":{},\"game_action\":"+action+"}";}
    static String item(String type,String item,int qty){return "{\"kind\":\""+type+"\",\"item_id\":\""+item+"\",\"quantity\":"+qty+"}";}
    static String activity(String type,String activity){return "{\"kind\":\""+type+"\",\"activity\":\""+activity+"\"}";}
    static boolean last(PetService p,String text)throws Exception{JSONArray h=(JSONArray)get(p,"chatHistory");return h.length()>0&&h.getJSONObject(h.length()-1).optString("content").contains(text);}
    static boolean receipt(PetService p,String text)throws Exception{JSONArray h=(JSONArray)get(p,"chatHistory");org.json.JSONObject row=h.getJSONObject(h.length()-1);org.json.JSONObject r=row.optJSONObject("game_action_result");return r!=null&&r.optBoolean("success")&&r.optString("result").contains(text)&&row.optString("content").contains("说谁傻呢");}
    public static void main(String[] args)throws Exception{
        final Throwable[] error={null};SwingUtilities.invokeAndWait(()->{
            PetService p=null;try{
                p=new PetService();p.onCreate();p.onStartCommand(new Intent(p,PetService.class),0,0);
                CareModel care=(CareModel)get(p,"care");WorkshopEconomy workshop=(WorkshopEconomy)get(p,"workshop");
                ChatConfigStore store=(ChatConfigStore)get(p,"chatStore");
                ChatApi.Config cfg=new ChatApi.Config(ChatApi.OPENAI,"https://example.invalid/v1","fixture","fixture-key");store.save(cfg);check(store.load()!=null,"isolated API fixture");
                AtomicInteger calls=new AtomicInteger();final String[] reply={answer(item("sell_item","food:0",0))};
                field("chatReplyTransport").set(p,(PetService.ChatReplyTransport)(config,system,history,envelope)->{calls.incrementAndGet();return ChatReply.parse(reply[0]);});
                care.coins=20_000;care.foodBag[0]=3;care.fullness=45;care.energy=95;care.fitness=90;int wallet=care.coins;
                send(p,"把背包里那几块饼干卖了吧");check(care.foodBag[0]==0&&care.coins>wallet&&receipt(p,"已经卖出"),"actual sell all and grounded memory");
                int soldWallet=care.coins;send(p,"把背包里那几块饼干卖了吧");check(care.coins==soldWallet&&last(p,"没有成交"),"empty inventory no repeat payout");
                care.foodBag[0]=2;send(p,"今天天气真不错");check(care.foodBag[0]==2&&care.coins==soldWallet&&last(p,"没有执行"),"unsolicited tool rejected");
                send(p,"不要卖饼干");check(care.foodBag[0]==2&&care.coins==soldWallet,"negated user rejected");
                reply[0]=answer(item("sell_item","food:0",1));send(p,"卖掉一块饼干");check(care.foodBag[0]==1&&receipt(p,"已经卖出"),"exact amount");
                reply[0]=answer(activity("start_activity","study"));send(p,"傻子龙要不你学点习吧");check(field("careTask").getInt(p)==CareModel.READ&&receipt(p,"学习"),"real timed study queued/active");
                reply[0]=answer(activity("stop_activity","study"));send(p,"停止学习吧");check(field("careTask").getInt(p)<0&&receipt(p,"结束"),"real activity stops");
                reply[0]=answer(item("buy_item","food:0",1));int buyWallet=care.coins;int owned=care.foodBag[0];send(p,"买一块饼干");check(care.foodBag[0]==owned+1&&care.coins<buyWallet&&receipt(p,"已经买好"),"real buy");
                reply[0]=answer(item("use_item","food:0",1));care.fullness=40;owned=care.foodBag[0];send(p,"吃一块饼干吧");check(care.foodBag[0]==owned-1&&care.fullness>40&&receipt(p,"已经使用"),"real feeding");
                ((PetView)get(p,"pet")).cancelAction();care.fullness=99;owned=care.foodBag[0];send(p,"吃一块饼干吧");check(care.foodBag[0]==owned&&last(p,"没有"),"force feeding not implicitly approved");
                int affection=care.affection;reply[0]="{\"dialogue\":\"虚假成功\",\"action\":\"happy\",\"delta\":{\"affection\":99},\"game_action\":{\"kind\":\"sell_item\",\"item_id\":\"food:0\",\"quantity\":1}}";
                send(p,"卖一块饼干");check(care.foodBag[0]==owned&&care.affection==affection&&last(p,"没有"),"malformed mixed delta/action cannot mutate");
                reply[0]=answer("{\"kind\":\"sell_item\",\"item_id\":\"food:0\",\"quantity\":-1}");
                send(p,"卖一块饼干");check(care.foodBag[0]==owned&&last(p,"没有"),"invalid quantity fails closed");
                // Changed inventory must never turn an earlier "all" into an enlarged sale.
                final CountDownLatch stockRelease=new CountDownLatch(1);
                field("chatReplyTransport").set(p,(PetService.ChatReplyTransport)(config,system,history,envelope)->{calls.incrementAndGet();check(stockRelease.await(4,TimeUnit.SECONDS),"stock release");return ChatReply.parse(answer(item("sell_item","food:0",0)));});
                open(p);call(p,"sendChat",new Class<?>[]{String.class},"把背包里那几块饼干卖了吧");
                call(p,"sendChat",new Class<?>[]{String.class},"再卖一块饼干"); // same pending request must not dispatch twice.
                care.foodBag[0]++;owned=care.foodBag[0];int beforeStockWallet=care.coins;stockRelease.countDown();waitReady(p);
                check(care.foodBag[0]==owned&&care.coins==beforeStockWallet&&last(p,"库存变了"),"stale all quantity fails atomically");
                // Closing/reopening the chat while the response is pending invalidates the action origin.
                final CountDownLatch release=new CountDownLatch(1);
                field("chatReplyTransport").set(p,(PetService.ChatReplyTransport)(config,system,history,envelope)->{calls.incrementAndGet();check(release.await(4,TimeUnit.SECONDS),"fixture release");return ChatReply.parse(answer(item("sell_item","food:0",1)));});
                open(p);call(p,"sendChat",new Class<?>[]{String.class},"卖一块饼干");call(p,"clearPanel",new Class<?>[0]);open(p);release.countDown();waitReady(p);check(care.foodBag[0]==owned,"stale closed conversation cannot sell");
                // Same request with memory cleared while pending must never resurrect the action.
                final CountDownLatch clearRelease=new CountDownLatch(1);
                field("chatReplyTransport").set(p,(PetService.ChatReplyTransport)(config,system,history,envelope)->{calls.incrementAndGet();check(clearRelease.await(4,TimeUnit.SECONDS),"fixture release");return ChatReply.parse(answer(item("sell_item","food:0",1)));});
                open(p);call(p,"sendChat",new Class<?>[]{String.class},"卖一块饼干");((ChatMemoryStore)get(p,"memoryStore")).clearAll();clearRelease.countDown();waitReady(p);check(care.foodBag[0]==owned,"memory epoch rejects stale action");
                field("chatReplyTransport").set(p,(PetService.ChatReplyTransport)(config,system,history,envelope)->{calls.incrementAndGet();return ChatReply.parse(answer(item("sell_item","food:0",1)));});
                // Actual private and automatic callback branches have no executable action origin.
                open(p);field("chatBusy").setBoolean(p,true);call(p,"dispatchChat",new Class<?>[]{ChatApi.Config.class,String.class,String.class,int.class,byte[].class,boolean.class},cfg,"{}","卖一块饼干",0,null,true);waitReady(p);check(care.foodBag[0]==owned,"private preview cannot execute town action");
                // Even malicious visual JSON cannot persist a fictitious sale in visual history.
                int historyBefore=((ChatMemory)get(p,"chatMemory")).display().length();
                field("visionReplyTransport").set(p,(PetService.VisionReplyTransport)(config,system,history,envelope,jpeg)->"{\"event\":\"虚假出售获利9999\",\"dialogue\":\"虚假出售获利9999\",\"action\":\"idle\",\"delta\":{},\"game_action\":"+item("sell_item","food:0",1)+"}");
                open(p);field("chatBusy").setBoolean(p,true);call(p,"dispatchChat",new Class<?>[]{ChatApi.Config.class,String.class,String.class,int.class,byte[].class,boolean.class},cfg,"{}","卖一块饼干",0,new byte[]{1,2,3},true);waitReady(p);
                check(care.foodBag[0]==owned&&((ChatMemory)get(p,"chatMemory")).display().length()==historyBefore&&last(p,"没有执行")&&!last(p,"9999"),"visual tool-bearing response never writes fabricated success");
                call(p,"clearPanel",new Class<?>[0]);((SharedPreferences)get(p,"prefs")).edit().putBoolean("auto_chat_enabled",true).apply();
                field("chatBusy").setBoolean(p,true);call(p,"dispatchChat",new Class<?>[]{ChatApi.Config.class,String.class,String.class,int.class,byte[].class,boolean.class},cfg,"{}","卖一块饼干",1,null,false);waitReady(p);check(care.foodBag[0]==owned,"automatic reply cannot execute town action");
                int priorCalls=calls.get();store.disable();send(p,"卖一块饼干");check(calls.get()==priorCalls&&care.foodBag[0]==owned,"disabled API no local command execution");
                System.out.println("PASS desktop actual manual chat dispatch: real sell/buy/use/study/stop, exact grounded history, denial, stale/key epoch, auto/private and disabled API.");
            }catch(Throwable t){t.printStackTrace();error[0]=t;}finally{if(p!=null)p.onDestroy();}
        });System.exit(error[0]==null?0:1);
    }
}
