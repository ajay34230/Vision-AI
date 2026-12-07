package dev.vision.mobile;

import android.content.SharedPreferences;
import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;
import android.util.Base64;
import java.nio.charset.StandardCharsets;
import java.security.KeyStore;
import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;

/**
 * Opt-in storage for one secret (the GitHub token): encrypted with an AES-GCM key that lives in the Android Keystore and
 * never leaves it; only the ciphertext is in private preferences. App backups are disabled (allowBackup=false), so it is never copied off the device.
 * If the key is lost (e.g. device reset) the secret simply reads as empty and must be entered again.
 */
final class SecretStore {
 private static final String ALIAS="vision_secret_v1";private final String KEY;
 private final SharedPreferences prefs;SecretStore(SharedPreferences prefs){this(prefs,"vision.github.token");}
 /** Another secret under its own preference name (e.g. a LAN server's API key), same Keystore key. */
 SecretStore(SharedPreferences prefs,String name){this.prefs=prefs;this.KEY=name;}
 private static SecretKey key()throws Exception{KeyStore ks=KeyStore.getInstance("AndroidKeyStore");ks.load(null);if(ks.containsAlias(ALIAS))return ((KeyStore.SecretKeyEntry)ks.getEntry(ALIAS,null)).getSecretKey();
  KeyGenerator g=KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES,"AndroidKeyStore");g.init(new KeyGenParameterSpec.Builder(ALIAS,KeyProperties.PURPOSE_ENCRYPT|KeyProperties.PURPOSE_DECRYPT).setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).setKeySize(256).build());return g.generateKey();}
 boolean has(){return prefs.contains(KEY);}
 void put(String secret)throws Exception{Cipher c=Cipher.getInstance("AES/GCM/NoPadding");c.init(Cipher.ENCRYPT_MODE,key());byte[] iv=c.getIV(),ct=c.doFinal(secret.getBytes(StandardCharsets.UTF_8));prefs.edit().putString(KEY,Base64.encodeToString(iv,Base64.NO_WRAP)+":"+Base64.encodeToString(ct,Base64.NO_WRAP)).apply();}
 String get(){String v=prefs.getString(KEY,null);if(v==null||!v.contains(":"))return "";try{String[] p=v.split(":",2);Cipher c=Cipher.getInstance("AES/GCM/NoPadding");c.init(Cipher.DECRYPT_MODE,key(),new GCMParameterSpec(128,Base64.decode(p[0],Base64.NO_WRAP)));return new String(c.doFinal(Base64.decode(p[1],Base64.NO_WRAP)),StandardCharsets.UTF_8);}catch(Exception e){return "";}}
 void clear(){prefs.edit().remove(KEY).apply();}
}
