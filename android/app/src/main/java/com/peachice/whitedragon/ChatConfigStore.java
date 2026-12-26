package com.peachice.whitedragon;

import android.content.Context;
import android.content.SharedPreferences;
import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;
import android.util.Base64;
import java.nio.charset.StandardCharsets;
import java.security.KeyStore;
import java.util.Arrays;
import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;

/** The API credential never enters plaintext SharedPreferences. Encrypted data is
 * bound to the selected provider and endpoint; AndroidKeyStore keeps a per-install key. */
final class ChatConfigStore {
    private static final String PREFS="pet_chat_credentials_v1";
    private static final String ALIAS="white_dragon_chat_credential_v1";
    private final SharedPreferences prefs;
    ChatConfigStore(Context c){prefs=c.getApplicationContext().getSharedPreferences(PREFS,Context.MODE_PRIVATE);}
    private static boolean valid(int p){return p>=0&&p<ChatApi.LABELS.length;}
    int activeProvider(){int p=prefs.getInt("active",-1);return valid(p)?p:-1;}
    String baseUrl(int p){return valid(p)?prefs.getString("url_"+p,ChatApi.DEFAULT_URLS[p]):"";}
    String model(int p){return valid(p)?prefs.getString("model_"+p,ChatApi.DEFAULT_MODELS[p]):"";}
    boolean hasKey(int p){return valid(p)&&prefs.contains("cipher_"+p);}
    private SecretKey secret(boolean create) throws Exception {
        KeyStore ks=KeyStore.getInstance("AndroidKeyStore");ks.load(null);
        java.security.Key key=ks.getKey(ALIAS,null);
        if(key instanceof SecretKey)return (SecretKey)key;
        if(!create)throw new IllegalStateException("密钥存储已失效");
        KeyGenerator gen=KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES,"AndroidKeyStore");
        gen.init(new KeyGenParameterSpec.Builder(ALIAS,KeyProperties.PURPOSE_ENCRYPT|KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256).setRandomizedEncryptionRequired(true).build());
        return gen.generateKey();
    }
    private byte[] aad(int p,String url){return ("white-dragon-chat/v1\n"+p+"\n"+url).getBytes(StandardCharsets.UTF_8);}
    private String encrypt(int p,String url,String key) throws Exception {
        Cipher cipher=Cipher.getInstance("AES/GCM/NoPadding");cipher.init(Cipher.ENCRYPT_MODE,secret(true));cipher.updateAAD(aad(p,url));
        byte[] plain=key.getBytes(StandardCharsets.UTF_8);
        try {return Base64.encodeToString(cipher.getIV(),Base64.NO_WRAP)+":"+Base64.encodeToString(cipher.doFinal(plain),Base64.NO_WRAP);}
        finally {Arrays.fill(plain,(byte)0);}
    }
    private String decrypt(int p,String url,String ciphertext) throws Exception {
        String[] pair=ciphertext.split(":",-1);if(pair.length!=2)throw new IllegalArgumentException();
        Cipher cipher=Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(Cipher.DECRYPT_MODE,secret(false),new GCMParameterSpec(128,Base64.decode(pair[0],Base64.NO_WRAP)));
        cipher.updateAAD(aad(p,url));byte[] plain=cipher.doFinal(Base64.decode(pair[1],Base64.NO_WRAP));
        try{return new String(plain,StandardCharsets.UTF_8);}finally{Arrays.fill(plain,(byte)0);}
    }
    ChatApi.Config loadProvider(int p){
        if(!hasKey(p))return null;
        try {
            String url=baseUrl(p),model=model(p);
            ChatApi.Config cfg=new ChatApi.Config(p,url,model,decrypt(p,url,prefs.getString("cipher_"+p,"")));
            ChatApi.validate(cfg);return cfg;
        }catch(Exception e){return null;}
    }
    ChatApi.Config load(){return loadProvider(activeProvider());}
    synchronized void save(ChatApi.Config cfg) throws Exception {
        ChatApi.validate(cfg);
        if(!valid(cfg.provider))throw new IllegalArgumentException("无效的服务商");
        String key=cfg.key;
        if(key==null||key.trim().isEmpty())throw new IllegalArgumentException("请输入 API Key");
        String encoded=encrypt(cfg.provider,cfg.baseUrl,key);
        if(!prefs.edit().putString("url_"+cfg.provider,cfg.baseUrl).putString("model_"+cfg.provider,cfg.model)
                .putString("cipher_"+cfg.provider,encoded).putInt("active",cfg.provider).commit())
            throw new IllegalStateException("无法保存配置");
    }
    void disable(){prefs.edit().remove("active").commit();}
    void clear(int p){
        if(!valid(p))return;
        SharedPreferences.Editor e=prefs.edit().remove("url_"+p).remove("model_"+p).remove("cipher_"+p);
        if(activeProvider()==p)e.remove("active");
        e.commit();
    }
}
