package dev.goalpulse;

import android.content.SharedPreferences;
import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;
import android.util.Base64;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.KeyStore;
import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;

/** Only encrypted bytes and their IV go into the app's private preferences. */
final class TickToken {
    private static final String ALIAS="dev.goalpulse.inbox", SECRET="inboxCredential";
    static boolean saved(Store db) { return db.prefs.contains(SECRET); }

    private static KeyStore keys() throws Exception {
        KeyStore k=KeyStore.getInstance("AndroidKeyStore");
        k.load(null);
        return k;
    }

    static String seal(String token) throws Exception {
        KeyStore k=keys();
        SecretKey key=(SecretKey)k.getKey(ALIAS,null);
        if (key==null) {
            KeyGenerator generator=KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES,"AndroidKeyStore");
            generator.init(new KeyGenParameterSpec.Builder(ALIAS,
                    KeyProperties.PURPOSE_ENCRYPT | KeyProperties.PURPOSE_DECRYPT)
                    .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                    .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).build());
            key=generator.generateKey();
        }
        Cipher c=Cipher.getInstance("AES/GCM/NoPadding");
        c.init(Cipher.ENCRYPT_MODE,key);
        byte[] encrypted=c.doFinal(token.getBytes(StandardCharsets.UTF_8));
        return Base64.encodeToString(c.getIV(),Base64.NO_WRAP)+"."+Base64.encodeToString(encrypted,Base64.NO_WRAP);
    }

    static String read(Store db) throws Exception {
        String[] parts=db.prefs.getString(SECRET,"").split("[.]");
        if (parts.length!=2) throw new GeneralSecurityException();
        Cipher c=Cipher.getInstance("AES/GCM/NoPadding");
        c.init(Cipher.DECRYPT_MODE,keys().getKey(ALIAS,null),
                new GCMParameterSpec(128,Base64.decode(parts[0],Base64.NO_WRAP)));
        return new String(c.doFinal(Base64.decode(parts[1],Base64.NO_WRAP)),StandardCharsets.UTF_8);
    }

    static void save(SharedPreferences.Editor editor,String sealed) { editor.putString(SECRET,sealed); }
    static void forget(SharedPreferences.Editor editor) {
        editor.remove(SECRET);
        try { keys().deleteEntry(ALIAS); } catch(Exception ignored) { /* Ciphertext removed separately. */ }
    }
    private TickToken() {}
}
