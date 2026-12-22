package dev.agentsphone;

import android.content.Context;
import android.content.SharedPreferences;
import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;
import android.util.Base64;

import java.nio.charset.StandardCharsets;
import java.security.KeyStore;
import java.util.HashSet;
import java.util.Set;

import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;

/** Настройки. API-ключи лежат зашифрованными ключом из Android Keystore. */
final class Prefs {
    private final SharedPreferences sp;

    Prefs(Context c) { sp = c.getSharedPreferences("agent", Context.MODE_PRIVATE); }

    Provider provider() {
        try { return Provider.valueOf(sp.getString("provider", Provider.CLAUDE.name())); }
        catch (IllegalArgumentException e) { return Provider.CLAUDE; }
    }
    void setProvider(Provider p) { sp.edit().putString("provider", p.name()).apply(); }

    String model(Provider p) {
        String m = sp.getString("model_" + p.name(), "");
        return m.isEmpty() ? p.defaultModel : m;
    }
    void setModel(Provider p, String m) { sp.edit().putString("model_" + p.name(), m.trim()).apply(); }

    String apiKey(Provider p) {
        String stored = sp.getString("key_" + p.name(), "");
        if (stored.isEmpty()) return "";
        try {
            byte[] all = Base64.decode(stored, Base64.NO_WRAP);
            Cipher c = Cipher.getInstance("AES/GCM/NoPadding");
            c.init(Cipher.DECRYPT_MODE, secret(), new GCMParameterSpec(128, all, 0, 12));
            return new String(c.doFinal(all, 12, all.length - 12), StandardCharsets.UTF_8);
        } catch (Exception e) {
            return "";
        }
    }

    boolean setApiKey(Provider p, String key) {
        key = key.trim();
        if (key.isEmpty()) { sp.edit().remove("key_" + p.name()).apply(); return true; }
        try {
            Cipher c = Cipher.getInstance("AES/GCM/NoPadding");
            c.init(Cipher.ENCRYPT_MODE, secret());
            byte[] iv = c.getIV();
            byte[] enc = c.doFinal(key.getBytes(StandardCharsets.UTF_8));
            byte[] all = new byte[iv.length + enc.length];
            System.arraycopy(iv, 0, all, 0, iv.length);
            System.arraycopy(enc, 0, all, iv.length, enc.length);
            sp.edit().putString("key_" + p.name(), Base64.encodeToString(all, Base64.NO_WRAP)).apply();
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    private static SecretKey secret() throws Exception {
        KeyStore ks = KeyStore.getInstance("AndroidKeyStore");
        ks.load(null);
        if (!ks.containsAlias("agent_keys")) {
            KeyGenerator g = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore");
            g.init(new KeyGenParameterSpec.Builder("agent_keys",
                    KeyProperties.PURPOSE_ENCRYPT | KeyProperties.PURPOSE_DECRYPT)
                    .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                    .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                    .build());
            return g.generateKey();
        }
        return (SecretKey) ks.getKey("agent_keys", null);
    }

    /** Самоуправление выключено, пока пользователь сам не включит. */
    boolean control() { return sp.getBoolean("control", false); }
    void setControl(boolean on) { sp.edit().putBoolean("control", on).apply(); }

    /** По умолчанию пусто: всё запрещено. */
    Set<String> allowed() { return new HashSet<>(sp.getStringSet("allowed", new HashSet<>())); }
    void setAllowed(String pkg, boolean on) {
        Set<String> s = allowed();
        if (on) s.add(pkg); else s.remove(pkg);
        sp.edit().putStringSet("allowed", s).apply();
    }
}
