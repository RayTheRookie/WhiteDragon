package com.peachice.whitedragon;
import android.content.Context;
import android.content.SharedPreferences;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import org.json.JSONObject;

/** Real desktop AES-GCM storage with the original DPAPI-protected key and AAD. */
public final class DesktopMemoryStoreTest{
    static void check(boolean v,String msg){if(!v)throw new AssertionError(msg);}
    public static void main(String[] args)throws Exception{
        if(!System.getProperty("os.name").startsWith("Windows")){System.out.println("SKIP DesktopMemoryStore: DPAPI requires Windows.");return;}
        String local=System.getenv("LOCALAPPDATA");
        check(local!=null&&!java.nio.file.Path.of(local).toAbsolutePath().normalize().equals(java.nio.file.Path.of(System.getProperty("user.home"),"AppData","Local").normalize()),"use disposable test LOCALAPPDATA");
        Context context=new Context();ChatMemoryStore store=new ChatMemoryStore(context);
        String scope=ChatMemory.scope(ChatMemoryTest.cfg(0,"test-isolated"));
        ChatMemory m=new ChatMemory();for(int i=1;i<=80;i++)ChatMemoryTest.add(m,i);
        check(m.acceptSummary("旧偏好草莓"),"compact");check(store.save(scope,m),"encrypted save");
        ChatMemory restored=store.load(scope);
        check(!restored.loadFailed&&restored.raw.size()==60&&restored.anchors()==40&&restored.summarized==20&&restored.raw.get(0).toString().equals(m.raw.get(0).toString()),"actual encrypted load");
        SharedPreferences prefs=context.getSharedPreferences("pet_chat_memory_v1",Context.MODE_PRIVATE);
        String stored=prefs.getString(scope,"");check(!stored.contains("草莓")&&!stored.contains("玩家原文")&&stored.contains(":"),"ciphertext, not raw text");
        String legacyScope=ChatMemory.scope(ChatMemoryTest.cfg(0,"legacy-isolated"));
        JSONObject legacy=new JSONObject(m.save()).put("version",1).put("summary","旧".repeat(2000));
        Cipher cipher=Cipher.getInstance("AES/GCM/NoPadding");cipher.init(Cipher.ENCRYPT_MODE,DesktopSecrets.key("white_dragon_memory_v1",false));cipher.updateAAD(("dragon-memory/v1\n"+legacyScope).getBytes(StandardCharsets.UTF_8));
        String encrypted=Base64.getEncoder().encodeToString(cipher.getIV())+":"+Base64.getEncoder().encodeToString(cipher.doFinal(legacy.toString().getBytes(StandardCharsets.UTF_8)));
        check(prefs.edit().putString(legacyScope,encrypted).commit(),"legacy v1 fixture encrypted by same original key");
        ChatMemory migrated=store.load(legacyScope);check(!migrated.loadFailed&&migrated.legacySummarized==20&&migrated.summary.length()==2000&&migrated.raw.size()==60,"legacy encrypted migration");
        check(store.save(legacyScope,migrated)&&store.load(legacyScope).legacySummarized==20,"v2 encrypted recovery");
        System.out.println("PASS DesktopMemoryStore: genuine encrypted v2 persistence, original encrypted v1 migration and no plaintext.");
    }
}
