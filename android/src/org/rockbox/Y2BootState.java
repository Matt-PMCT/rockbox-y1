package org.rockbox;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.SystemClock;

public final class Y2BootState {
    public static final String BOOT_ASK = "ask";
    public static final String BOOT_ROCKBOX = "rockbox";
    public static final String BOOT_STOCK = "stock";
    public static final String SELECT_UNSET = "unset";

    private static final String PREFS = "y2_boot_state";
    private static final String KEY_DEFAULT_BOOT = "default_boot";
    private static final String KEY_SELECTED_FIRMWARE = "selected_firmware";
    private static final String KEY_BOOT_ELAPSED_MS = "boot_elapsed_ms";

    private Y2BootState() {
    }

    public static void resetSession(Context context) {
        prefs(context).edit()
                .putString(KEY_SELECTED_FIRMWARE, SELECT_UNSET)
                .putLong(KEY_BOOT_ELAPSED_MS, SystemClock.elapsedRealtime())
                .commit();
    }

    public static void setSelectedFirmware(Context context, String firmware) {
        prefs(context).edit()
                .putString(KEY_SELECTED_FIRMWARE, normalizeSelected(firmware))
                .commit();
    }

    public static String getSelectedFirmware(Context context) {
        return normalizeSelected(prefs(context).getString(KEY_SELECTED_FIRMWARE, SELECT_UNSET));
    }

    public static boolean isRockboxSelected(Context context) {
        return BOOT_ROCKBOX.equals(getSelectedFirmware(context));
    }

    public static String getDefaultBoot(Context context) {
        return normalizeDefault(prefs(context).getString(KEY_DEFAULT_BOOT, BOOT_ASK));
    }

    public static void setDefaultBoot(Context context, String boot) {
        prefs(context).edit()
                .putString(KEY_DEFAULT_BOOT, normalizeDefault(boot))
                .commit();
    }

    public static String describe(Context context) {
        return "default=" + getDefaultBoot(context)
                + " selected=" + getSelectedFirmware(context)
                + " bootElapsedMs=" + prefs(context).getLong(KEY_BOOT_ELAPSED_MS, 0L);
    }

    private static SharedPreferences prefs(Context context) {
        return context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    private static String normalizeDefault(String value) {
        if (BOOT_ROCKBOX.equals(value) || BOOT_STOCK.equals(value))
            return value;
        return BOOT_ASK;
    }

    private static String normalizeSelected(String value) {
        if (BOOT_ROCKBOX.equals(value) || BOOT_STOCK.equals(value))
            return value;
        return SELECT_UNSET;
    }
}
