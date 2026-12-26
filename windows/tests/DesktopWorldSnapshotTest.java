package com.peachice.whitedragon;
import org.json.JSONObject;
import javax.swing.SwingUtilities;
import java.lang.reflect.Method;
import static com.peachice.whitedragon.DesktopNavigationTest.*;

/** Actual service envelope; no network, real saves or live screen access. */
public final class DesktopWorldSnapshotTest {
    static Object invoke(PetService p,String name,Class<?>[] types,Object... args)throws Exception{
        Method m=PetService.class.getDeclaredMethod(name,types);m.setAccessible(true);return m.invoke(p,args);
    }
    static JSONObject world(PetService p,CareModel c,String trigger)throws Exception{
        long wall=System.currentTimeMillis();
        String snapshot=new ChatContext().snapshot(c,"idle","idle",wall);
        String env=trigger.equals("manual")?ChatContext.userEnvelope("测试",snapshot):ChatContext.automaticEnvelope(trigger,snapshot);
        String encoded=(String)invoke(p,"phoneEnvelope",new Class<?>[]{String.class,boolean.class,String.class,String.class},env,!trigger.equals("manual"),null,null);
        JSONObject parsed=new JSONObject(encoded),pc=parsed.getJSONObject("pet_context");
        check(pc.getInt("schema_version")==2,"actual request context schema");
        check(pc.getJSONObject("stats").getInt("fullness")==c.fullness&&pc.getInt("game_tokens")==c.coins,"existing stats and wallet intact");
        check(!parsed.has("phone_context")&&!parsed.has("external_context"),"privacy fixture unapproved external data");
        JSONObject w=pc.getJSONObject("world");check(pc.getJSONObject("workshop").toString().equals(w.getJSONObject("workshop").toString()),"legacy workshop alias");
        return w;
    }
    static void run()throws Exception{
        PetService p=new PetService();p.onCreate();p.onStartCommand(new android.content.Intent(p,PetService.class),0,0);
        try{
            p.getSharedPreferences(MainActivity.PREFS,0).edit().putBoolean("phone_tools_enabled",false).putBoolean("phone_observe_enabled",false).commit();
            CareModel c=(CareModel)field(p,"care");WorkshopEconomy w=(WorkshopEconomy)field(p,"workshop");BankModel bank=(BankModel)field(p,"bank");LotteryModel lot=(LotteryModel)field(p,"lottery");Cosmetics co=(Cosmetics)field(p,"cosmetics");
            WorldSnapshotTest.fixture(c,w,bank,lot,co,System.currentTimeMillis());
            call(p,"showBank");JSONObject current=world(p,c,"manual");
            check(current.getJSONObject("location").getString("ui").equals("town_page")&&current.getJSONObject("location").getString("page").equals("小龙银行"),"actual bank route");
            check(current.getJSONObject("bank").getJSONArray("positions").length()==12&&current.getJSONObject("bank").getJSONArray("loans").length()==6,"bank holdings and actual active loans on envelope");
            invoke(p,"showBankSection",new Class<?>[]{String.class},"loans");current=world(p,c,"manual");check(current.getJSONObject("location").getString("scene_id").equals("bank")&&current.getJSONObject("location").getString("subscene_id").equals("loans"),"actual stable bank subscene");
            check(current.getJSONObject("lottery").getJSONArray("tickets").length()==80,"all tickets on actual envelope");
            for(String trigger:new String[]{"idle","interaction"})check(world(p,c,trigger).getJSONObject("inventory").getJSONArray("food").length()==CareModel.NAME.length,"automatic context "+trigger);
            call(p,"showWorkshop");current=world(p,c,"interaction");
            check(current.getJSONObject("active_activity").getString("kind").equals("workshop")&&current.getJSONObject("workshop").getBoolean("working"),"actual current workshop");
            c.fullness=100;c.energy=100;invoke(p,"startGame",new Class<?>[]{int.class},0);
            current=world(p,c,"manual");check(current.getJSONObject("location").getString("ui").equals("minigame")&&current.getJSONObject("location").getString("minigame_id").equals("basketball"),"actual minigame id");
            check(current.getJSONObject("active_activity").getString("kind").equals("game"),"actual active game");
            System.out.println("PASS actual PetService.phoneEnvelope manual/idle/interaction, bank/workshop/minigame routes, complete local world, no external context without permission.");
        }finally{p.onDestroy();}
    }
    public static void main(String[] args)throws Exception{
        try{SwingUtilities.invokeAndWait(()->{try{run();}catch(Exception ex){throw new RuntimeException(ex);}});System.exit(0);}
        catch(Throwable e){e.printStackTrace();System.exit(1);}
    }
}
