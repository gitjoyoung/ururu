package top.niunaijun.blackbox.utils.compat;

import android.Manifest;
import android.content.Context;
import android.os.Build;
import android.os.Environment;
import android.provider.Settings;

import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;

import top.niunaijun.blackbox.BlackBoxCore;

/**
 * Helper for checking host-level special permissions and extracting permission arguments
 * from hooked binder calls so cloned apps inherit the Ururu host app's grant state.
 */
public class HostPermissionCompat {

    private static final Set<String> MEDIA_PERMISSIONS = new HashSet<>(Arrays.asList(
            "android.permission.READ_MEDIA_IMAGES",
            "android.permission.READ_MEDIA_VIDEO",
            "android.permission.READ_MEDIA_AUDIO",
            "android.permission.READ_MEDIA_VISUAL",
            "android.permission.READ_MEDIA_AURAL",
            "android.permission.READ_MEDIA_IMAGES_USER_SELECTED",
            "android.permission.READ_MEDIA_VIDEO_USER_SELECTED",
            "android.permission.READ_MEDIA_AUDIO_USER_SELECTED",
            "android.permission.READ_MEDIA_VISUAL_USER_SELECTED",
            "android.permission.READ_MEDIA_AURAL_USER_SELECTED"
    ));

    /**
     * Returns true if {@code permission} is a special host-level permission currently granted
     * to the host app (e.g. MANAGE_EXTERNAL_STORAGE, SYSTEM_ALERT_WINDOW, WRITE_SETTINGS,
     * or READ_MEDIA_* when MANAGE_EXTERNAL_STORAGE is active).
     */
    public static boolean isSpecialHostPermissionGranted(String permission) {
        if (permission == null || permission.isEmpty()) {
            return false;
        }
        try {
            if ("android.permission.MANAGE_EXTERNAL_STORAGE".equals(permission)
                    || MEDIA_PERMISSIONS.contains(permission)) {
                return Build.VERSION.SDK_INT >= Build.VERSION_CODES.R
                        && Environment.isExternalStorageManager();
            }
            Context context = BlackBoxCore.getContext();
            if (context == null) {
                return false;
            }
            if (Manifest.permission.SYSTEM_ALERT_WINDOW.equals(permission)) {
                return Build.VERSION.SDK_INT >= Build.VERSION_CODES.M
                        && Settings.canDrawOverlays(context);
            }
            if (Manifest.permission.WRITE_SETTINGS.equals(permission)) {
                return Build.VERSION.SDK_INT >= Build.VERSION_CODES.M
                        && Settings.System.canWrite(context);
            }
        } catch (Throwable ignored) {
        }
        return false;
    }

    /**
     * Extracts the permission string from {@code args}, handling varying parameter orders
     * across Android framework versions.
     */
    public static String extractPermissionArg(Object[] args) {
        if (args == null) {
            return null;
        }
        for (Object arg : args) {
            if (arg instanceof String) {
                String value = (String) arg;
                if (value.startsWith("android.permission.") || value.contains(".permission.")) {
                    return value;
                }
            }
        }
        for (Object arg : args) {
            if (arg instanceof String) {
                String value = (String) arg;
                if (!value.isEmpty()
                        && !value.equals(BlackBoxCore.getHostPkg())
                        && !BlackBoxCore.get().isInstalled(value, BlackBoxCore.getUserId())) {
                    return value;
                }
            }
        }
        return null;
    }
}
