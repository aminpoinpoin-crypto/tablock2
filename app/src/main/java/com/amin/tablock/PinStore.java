package com.amin.tablock;

import android.content.Context;
import android.content.SharedPreferences;
import android.util.Base64;

import java.security.SecureRandom;
import java.security.spec.KeySpec;
import java.util.HashSet;
import java.util.Set;

import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;

/** PIN verifier and local lock settings. The PIN itself is never stored. */
public final class PinStore {
    private static final String PREFS = "tablock_settings";
    private static final String KEY_SALT = "pin_salt";
    private static final String KEY_HASH = "pin_hash";
    private static final String KEY_USER_LOCKS = "user_locked_packages";
    private static final String KEY_SESSION_UNLOCKED_PACKAGE = "session_unlocked_package";
    private static final String KEY_FAILED = "pin_failed_attempts";
    private static final String KEY_LOCKOUT_UNTIL = "pin_lockout_until";
    private static final int ITERATIONS = 120000;
    private static final int KEY_LENGTH = 256;

    private PinStore() { }

    private static SharedPreferences prefs(Context context) {
        return context.getApplicationContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    public static boolean isPinSet(Context context) {
        return prefs(context).contains(KEY_HASH) && prefs(context).contains(KEY_SALT);
    }

    public static void setPin(Context context, String pin) throws Exception {
        byte[] salt = new byte[16];
        new SecureRandom().nextBytes(salt);
        String saltText = Base64.encodeToString(salt, Base64.NO_WRAP);
        String hashText = derive(pin, salt);
        prefs(context).edit().putString(KEY_SALT, saltText).putString(KEY_HASH, hashText)
                .putInt(KEY_FAILED, 0).putLong(KEY_LOCKOUT_UNTIL, 0L).apply();
    }

    public static boolean verifyPin(Context context, String pin) {
        if (isLockedOut(context)) return false;
        SharedPreferences p = prefs(context);
        String saltText = p.getString(KEY_SALT, null);
        String expected = p.getString(KEY_HASH, null);
        if (saltText == null || expected == null) return false;
        try {
            String actual = derive(pin, Base64.decode(saltText, Base64.NO_WRAP));
            boolean valid = constantTimeEquals(expected, actual);
            if (valid) resetFailedAttempts(context); else recordFailedAttempt(context);
            return valid;
        } catch (Exception e) {
            recordFailedAttempt(context);
            return false;
        }
    }

    private static String derive(String pin, byte[] salt) throws Exception {
        KeySpec spec = new PBEKeySpec(pin.toCharArray(), salt, ITERATIONS, KEY_LENGTH);
        byte[] key = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA1").generateSecret(spec).getEncoded();
        return Base64.encodeToString(key, Base64.NO_WRAP);
    }

    private static boolean constantTimeEquals(String a, String b) {
        if (a == null || b == null) return false;
        int diff = a.length() ^ b.length();
        int max = Math.max(a.length(), b.length());
        for (int i = 0; i < max; i++) {
            char ca = i < a.length() ? a.charAt(i) : 0;
            char cb = i < b.length() ? b.charAt(i) : 0;
            diff |= ca ^ cb;
        }
        return diff == 0;
    }

    public static void recordFailedAttempt(Context context) {
        SharedPreferences p = prefs(context);
        int count = p.getInt(KEY_FAILED, 0) + 1;
        long delay = 0L;
        if (count >= 10) delay = 5L * 60L * 1000L;
        else if (count >= 7) delay = 2L * 60L * 1000L;
        else if (count >= 5) delay = 30L * 1000L;
        p.edit().putInt(KEY_FAILED, count)
                .putLong(KEY_LOCKOUT_UNTIL, delay == 0L ? 0L : System.currentTimeMillis() + delay)
                .apply();
    }

    public static void resetFailedAttempts(Context context) {
        prefs(context).edit().putInt(KEY_FAILED, 0).putLong(KEY_LOCKOUT_UNTIL, 0L).apply();
    }

    public static boolean isLockedOut(Context context) {
        return System.currentTimeMillis() < prefs(context).getLong(KEY_LOCKOUT_UNTIL, 0L);
    }

    public static long getLockoutRemainingMs(Context context) {
        return Math.max(0L, prefs(context).getLong(KEY_LOCKOUT_UNTIL, 0L) - System.currentTimeMillis());
    }

    public static Set<String> getUserLockedPackages(Context context) {
        Set<String> stored = prefs(context).getStringSet(KEY_USER_LOCKS, new HashSet<String>());
        return stored == null ? new HashSet<String>() : new HashSet<>(stored);
    }

    public static void setUserLockedPackages(Context context, Set<String> packages) {
        prefs(context).edit().putStringSet(KEY_USER_LOCKS, new HashSet<>(packages)).apply();
    }

    /** Unlocks exactly one package for the current foreground session, not for a duration. */
    public static void unlockPackageForSession(Context context, String packageName) {
        prefs(context).edit().putString(KEY_SESSION_UNLOCKED_PACKAGE,
                packageName == null ? "" : packageName).apply();
    }

    public static boolean isPackageUnlockedForSession(Context context, String packageName) {
        if (packageName == null) return false;
        return packageName.equals(prefs(context).getString(KEY_SESSION_UNLOCKED_PACKAGE, ""));
    }

    public static String getSessionUnlockedPackage(Context context) {
        return prefs(context).getString(KEY_SESSION_UNLOCKED_PACKAGE, "");
    }

    public static void clearSessionUnlock(Context context) {
        prefs(context).edit().putString(KEY_SESSION_UNLOCKED_PACKAGE, "").apply();
    }

    public static boolean isInstallAdminUnlockedForSession(Context context) {
        return AppPackages.isInstallManagerPackage(getSessionUnlockedPackage(context));
    }

}
