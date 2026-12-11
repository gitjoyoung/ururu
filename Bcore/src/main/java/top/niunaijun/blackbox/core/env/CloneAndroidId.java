package top.niunaijun.blackbox.core.env;

import android.content.Context;
import android.content.SharedPreferences;

import java.security.SecureRandom;

import top.niunaijun.blackbox.BlackBoxCore;
import top.niunaijun.blackbox.app.BActivityThread;

/**
 * One random Android ID per clone space, created on first use. Real Android also hands each
 * user space its own ID, so clones do not look like the same install to each other.
 */
public final class CloneAndroidId {
    private static final String PREFS = "CloneAndroidIds";

    private CloneAndroidId() {
    }

    @SuppressWarnings("deprecation")
    public static synchronized String current() {
        int userId;
        try {
            userId = BActivityThread.getUserId();
        } catch (Throwable e) {
            userId = 0;
        }
        SharedPreferences prefs = BlackBoxCore.getContext()
                .getSharedPreferences(PREFS, Context.MODE_PRIVATE | Context.MODE_MULTI_PROCESS);
        String id = prefs.getString("user_" + userId, null);
        if (id == null) {
            id = String.format("%016x", new SecureRandom().nextLong());
            prefs.edit().putString("user_" + userId, id).commit();
        }
        return id;
    }
}
