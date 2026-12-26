package com.peachice.whitedragon;
import android.content.Context;
import android.content.SharedPreferences;
import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;
import android.util.Base64;
import java.nio.charset.StandardCharsets;
import java.security.KeyStore;
import java.util.Arrays;
import javax.crypto.*;
import javax.crypto.spec.GCMParameterSpec;

/** Separate Android-keystore encrypted memory per exact provider/endpoint/model/API credential. */
final class ChatMemoryStore {
    private static final String ALIAS="white_dragon_memory_v1";
    private final SharedPreferences prefs;
    ChatMemoryStore(Context c){prefs=c.getApplicationContext().getSharedPreferences("pet_chat_memory_v1",Context.MODE_PRIVATE);}
    private SecretKey secret(boolean create)throws Exception{
        KeyStore ks=KeyStore.getInstance("AndroidKeyStore");ks.load(null);
        java.security.Key k=ks.getKey(ALIAS,null);if(k instanceof SecretKey)return (SecretKey)k;
        if(!create)throw new IllegalStateException("key missing");
        KeyGenerator gen=KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES,"AndroidKeyStore");
        gen.init(new KeyGenParameterSpec.Builder(ALIAS,KeyProperties.PURPOSE_ENCRYPT|KeyProperties.PURPOSE_DECRYPT).setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).setKeySize(256).setRandomizedEncryptionRequired(true).build());
        return gen.generateKey();
    }
    private static byte[] aad(String scope){return ("dragon-memory/v1\n"+scope).getBytes(StandardCharsets.UTF_8);}
    ChatMemory load(String scope){
        if(scope.isEmpty())return new ChatMemory();
        String stored=prefs.getString(scope,"");if(stored.isEmpty())return new ChatMemory();
        byte[] plain=null;try{
            String[] pair=stored.split(":",-1);if(pair.length!=2||stored.length()>ChatMemory.MAX_ENCODED_LENGTH)throw new IllegalArgumentException();
            Cipher cipher=Cipher.getInstance("AES/GCM/NoPadding");cipher.init(Cipher.DECRYPT_MODE,secret(false),new GCMParameterSpec(128,Base64.decode(pair[0],Base64.NO_WRAP)));cipher.updateAAD(aad(scope));
            plain=cipher.doFinal(Base64.decode(pair[1],Base64.NO_WRAP));return ChatMemory.restore(new String(plain,StandardCharsets.UTF_8));
        }catch(Exception e){ChatMemory m=new ChatMemory();m.loadFailed=true;return m;}finally{if(plain!=null)Arrays.fill(plain,(byte)0);}
    }
    boolean save(String scope,ChatMemory m){
        if(scope.isEmpty()||m.loadFailed)return false;byte[] plain=null;
        try{
            String serialized=m.save();if(serialized.isEmpty())return false;
            plain=serialized.getBytes(StandardCharsets.UTF_8);Cipher cipher=Cipher.getInstance("AES/GCM/NoPadding");cipher.init(Cipher.ENCRYPT_MODE,secret(true));cipher.updateAAD(aad(scope));
            String encoded=Base64.encodeToString(cipher.getIV(),Base64.NO_WRAP)+":"+Base64.encodeToString(cipher.doFinal(plain),Base64.NO_WRAP);
            return prefs.edit().putString(scope,encoded).commit();
        }catch(Exception e){return false;}finally{if(plain!=null)Arrays.fill(plain,(byte)0);}
    }
    boolean clear(String scope){return !scope.isEmpty()&&prefs.edit().remove(scope).commit();}
    long epoch(){return prefs.getLong("_epoch",0L);}
    boolean clearAll(){return prefs.edit().clear().putLong("_epoch",epoch()+1L).commit();}
}
