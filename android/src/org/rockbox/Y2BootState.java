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
    private static final String KEY_FIRST_CHOICE_MADE = "first_choice_made";

    private Y2BootState() {
    }

    public static void resetSession(Context context) {
        prefs(context).edit()
                .putString(KEY_SELECTED_FIRMWARE, SELECT_UNSET)
                .putLong(KEY_BOOT_ELAPSED_MS, SystemClock.elapsedRealtime())
                .commit();
    }

    public static void noteBoot(Context context) {
        prefs(context).edit()
                .putLong(KEY_BOOT_ELAPSED_MS, SystemClock.elapsedRealtime())
                .commit();
    }

    public static void migrateV17Selection(Context context) {
        SharedPreferences p = prefs(context);
        String defaultBoot = normalizeDefault(p.getString(KEY_DEFAULT_BOOT, BOOT_ASK));
        String selected = normalizeSelected(p.getString(KEY_SELECTED_FIRMWARE, SELECT_UNSET));
        if (!BOOT_ASK.equals(defaultBoot) || SELECT_UNSET.equals(selected))
            return;

        p.edit()
                .putString(KEY_DEFAULT_BOOT, selected)
                .putBoolean(KEY_FIRST_CHOICE_MADE, true)
                .commit();
    }

    public static void setSelectedFirmware(Context context, String firmware) {
        prefs(context).edit()
                .putString(KEY_SELECTED_FIRMWARE, normalizeSelected(firmware))
                .commit();
    }

    public static void chooseDefaultFirmware(Context context, String firmware) {
        String normalized = normalizeSelected(firmware);
        SharedPreferences.Editor editor = prefs(context).edit()
                .putString(KEY_SELECTED_FIRMWARE, normalized)
                .putBoolean(KEY_FIRST_CHOICE_MADE, true);
        if (BOOT_ROCKBOX.equals(normalized) || BOOT_STOCK.equals(normalized))
            editor.putString(KEY_DEFAULT_BOOT, normalized);
        editor.commit();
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
        String normalized = normalizeDefault(boot);
        prefs(context).edit()
                .putString(KEY_DEFAULT_BOOT, normalized)
                .putString(KEY_SELECTED_FIRMWARE, normalized)
                .putBoolean(KEY_FIRST_CHOICE_MADE, true)
                .commit();
    }

    public static boolean hasFirstChoice(Context context) {
        return prefs(context).getBoolean(KEY_FIRST_CHOICE_MADE, false);
    }

    public static String describe(Context context) {
        return "default=" + getDefaultBoot(context)
                + " selected=" + getSelectedFirmware(context)
                + " firstChoice=" + hasFirstChoice(context)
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
