package com.kakaoquiet.app;

import android.content.Context;
import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;
import android.util.Base64;
import java.nio.charset.StandardCharsets;
import java.security.KeyStore;
import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;

/** AES-GCM encryption with an Android Keystore key; only ciphertext and IV are persisted. */
final class KeyVault {
    private static final String ALIAS="kakaoquiet-api-key-v2";
    private static KeyStore store() throws Exception {
        KeyStore s=KeyStore.getInstance("AndroidKeyStore"); s.load(null); return s;
    }
    static synchronized boolean has(Context c) {
        return Store.prefs(c).contains("api_cipher") && Store.prefs(c).contains("api_iv");
    }
    static synchronized void save(Context c,String secret) throws Exception {
        KeyStore s=store();
        if(!s.containsAlias(ALIAS)) {
            KeyGenerator g=KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES,"AndroidKeyStore");
            g.init(new KeyGenParameterSpec.Builder(ALIAS,KeyProperties.PURPOSE_ENCRYPT|KeyProperties.PURPOSE_DECRYPT)
                .setKeySize(256).setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).setRandomizedEncryptionRequired(true).build());
            g.generateKey();
        }
        SecretKey key=(SecretKey)s.getKey(ALIAS,null);
        Cipher cipher=Cipher.getInstance("AES/GCM/NoPadding"); cipher.init(Cipher.ENCRYPT_MODE,key);
        String encoded=Base64.encodeToString(cipher.doFinal(secret.getBytes(StandardCharsets.UTF_8)),Base64.NO_WRAP);
        String iv=Base64.encodeToString(cipher.getIV(),Base64.NO_WRAP);
        if(!Store.prefs(c).edit().putString("api_cipher",encoded).putString("api_iv",iv).commit()) throw new IllegalStateException();
    }
    static synchronized String read(Context c) throws Exception {
        if(!has(c)) return "";
        SecretKey key=(SecretKey)store().getKey(ALIAS,null);
        if(key==null) throw new IllegalStateException();
        Cipher cipher=Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(Cipher.DECRYPT_MODE,key,new GCMParameterSpec(128,Base64.decode(Store.prefs(c).getString("api_iv",""),Base64.NO_WRAP)));
        return new String(cipher.doFinal(Base64.decode(Store.prefs(c).getString("api_cipher",""),Base64.NO_WRAP)),StandardCharsets.UTF_8);
    }
    static synchronized void clear(Context c) throws Exception {
        if(!Store.prefs(c).edit().remove("api_cipher").remove("api_iv").putBoolean("ai",false).commit()) throw new IllegalStateException();
        store().deleteEntry(ALIAS);
    }
}
