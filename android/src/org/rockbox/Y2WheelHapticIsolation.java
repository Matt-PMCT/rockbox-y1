package org.rockbox;

import android.content.ContentResolver;
import android.content.Context;
import android.provider.Settings;

/**
 * Keeps Stock's key-vibration switch independent from Rockbox intensity.
 *
 * MediaTek InputReader reads HAPTIC_FEEDBACK_ENABLED before Rockbox receives
 * each wheel key. Rockbox must therefore suppress that global vendor path
 * while its activity is foreground. The Stock value and an active-suppression
 * journal live in SettingsProvider, not Activity memory, so a forced power-off
 * cannot lose the Stock choice. Write ordering makes every interruption safe:
 * save Stock, arm the journal, then suppress; restore Stock, verify, then
 * disarm the journal.
 */
public final class Y2WheelHapticIsolation {
    private static final String STOCK_VALUE_KEY =
            "y2_rockbox_saved_stock_haptic";
    private static final String SUPPRESSION_ACTIVE_KEY =
            "y2_rockbox_haptic_suppression_active";

    private Y2WheelHapticIsolation() {
    }

    public static synchronized boolean enterRockbox(
            Context context, String reason) {
        ContentResolver resolver = context.getContentResolver();
        try {
            int current = normalized(Settings.System.getInt(
                    resolver, Settings.System.HAPTIC_FEEDBACK_ENABLED, 1));
            int saved = Settings.System.getInt(
                    resolver, STOCK_VALUE_KEY, -1);
            boolean savedKnown = isBooleanValue(saved);
            boolean activeBefore = Settings.System.getInt(
                    resolver, SUPPRESSION_ACTIVE_KEY, 0) == 1;
            boolean recoveredJournal = activeBefore && savedKnown;
            int stockValue = recoveredJournal ? saved : current;

            boolean savedWrite = Settings.System.putInt(
                    resolver, STOCK_VALUE_KEY, stockValue);
            int savedObserved = Settings.System.getInt(
                    resolver, STOCK_VALUE_KEY, -1);
            if (!savedWrite || savedObserved != stockValue) {
                Y2Marker.write(context,
                        "WheelIsolation:enter-rockbox save failed reason="
                        + sanitize(reason)
                        + " current=" + current
                        + " savedBefore=" + saved
                        + " activeBefore=" + activeBefore
                        + " wrote=" + savedWrite
                        + " observed=" + savedObserved);
                return false;
            }

            boolean armedWrite = Settings.System.putInt(
                    resolver, SUPPRESSION_ACTIVE_KEY, 1);
            int armedObserved = Settings.System.getInt(
                    resolver, SUPPRESSION_ACTIVE_KEY, -1);
            if (!armedWrite || armedObserved != 1) {
                Y2Marker.write(context,
                        "WheelIsolation:enter-rockbox arm failed reason="
                        + sanitize(reason)
                        + " stock=" + stockValue
                        + " wrote=" + armedWrite
                        + " observed=" + armedObserved);
                return false;
            }

            boolean suppressWrite = Settings.System.putInt(
                    resolver, Settings.System.HAPTIC_FEEDBACK_ENABLED, 0);
            int suppressObserved = Settings.System.getInt(
                    resolver, Settings.System.HAPTIC_FEEDBACK_ENABLED, -1);
            boolean suppressed = suppressWrite && suppressObserved == 0;
            if (!suppressed) {
                /* Fail safe: do not leave an armed journal around unless the
                 * Stock value is actually restored and observed. */
                restoreStock(context, "suppress-failed:" + sanitize(reason));
            }
            Y2Marker.write(context,
                    "WheelIsolation:enter-rockbox reason=" + sanitize(reason)
                    + " current=" + current
                    + " savedBefore=" + saved
                    + " stock=" + stockValue
                    + " activeBefore=" + activeBefore
                    + " recoveredJournal=" + recoveredJournal
                    + " suppressWrite=" + suppressWrite
                    + " suppressObserved=" + suppressObserved
                    + " activeAfter=" + isSuppressionActive(resolver));
            return suppressed;
        } catch (Throwable t) {
            Y2Marker.write(context,
                    "WheelIsolation:enter-rockbox failed reason="
                    + sanitize(reason), t);
            return false;
        }
    }

    public static synchronized boolean leaveRockbox(
            Context context, String reason) {
        return restoreStock(context, "leave-rockbox:" + sanitize(reason));
    }

    public static synchronized boolean enterExternalRoute(
            Context context, String route) {
        ContentResolver resolver = context.getContentResolver();
        try {
            boolean activeBefore = isSuppressionActive(resolver);
            if (activeBefore) {
                boolean restored = restoreStock(
                        context, "external-route:" + sanitize(route));
                Y2Marker.write(context,
                        "WheelIsolation:external-route recovered route="
                        + sanitize(route) + " restored=" + restored);
                return restored;
            }

            int current = normalized(Settings.System.getInt(
                    resolver, Settings.System.HAPTIC_FEEDBACK_ENABLED, 1));
            boolean savedWrite = Settings.System.putInt(
                    resolver, STOCK_VALUE_KEY, current);
            int savedObserved = Settings.System.getInt(
                    resolver, STOCK_VALUE_KEY, -1);
            boolean captured = savedWrite && savedObserved == current;
            Y2Marker.write(context,
                    "WheelIsolation:external-route captured route="
                    + sanitize(route)
                    + " stock=" + current
                    + " wrote=" + savedWrite
                    + " observed=" + savedObserved
                    + " active=false");
            return captured;
        } catch (Throwable t) {
            Y2Marker.write(context,
                    "WheelIsolation:external-route failed route="
                    + sanitize(route), t);
            return false;
        }
    }

    private static boolean restoreStock(Context context, String reason) {
        ContentResolver resolver = context.getContentResolver();
        try {
            boolean activeBefore = isSuppressionActive(resolver);
            int saved = Settings.System.getInt(resolver, STOCK_VALUE_KEY, -1);
            if (!activeBefore) {
                Y2Marker.write(context,
                        "WheelIsolation:restore not-needed reason="
                        + sanitize(reason)
                        + " saved=" + saved
                        + " activeBefore=false");
                return true;
            }
            if (!isBooleanValue(saved)) {
                Y2Marker.write(context,
                        "WheelIsolation:restore blocked reason="
                        + sanitize(reason)
                        + " saved=" + saved
                        + " activeBefore=true");
                return false;
            }

            boolean restoreWrite = Settings.System.putInt(
                    resolver, Settings.System.HAPTIC_FEEDBACK_ENABLED, saved);
            int restoreObserved = Settings.System.getInt(
                    resolver, Settings.System.HAPTIC_FEEDBACK_ENABLED, -1);
            boolean restored = restoreWrite && restoreObserved == saved;
            boolean disarmWrite = false;
            int disarmObserved = 1;
            if (restored) {
                disarmWrite = Settings.System.putInt(
                        resolver, SUPPRESSION_ACTIVE_KEY, 0);
                disarmObserved = Settings.System.getInt(
                        resolver, SUPPRESSION_ACTIVE_KEY, -1);
            }
            boolean complete = restored && disarmWrite && disarmObserved == 0;
            Y2Marker.write(context,
                    "WheelIsolation:restore reason=" + sanitize(reason)
                    + " requested=" + saved
                    + " restoreWrite=" + restoreWrite
                    + " restoreObserved=" + restoreObserved
                    + " disarmWrite=" + disarmWrite
                    + " disarmObserved=" + disarmObserved
                    + " activeAfter=" + isSuppressionActive(resolver)
                    + " complete=" + complete);
            return complete;
        } catch (Throwable t) {
            Y2Marker.write(context,
                    "WheelIsolation:restore failed reason="
                    + sanitize(reason), t);
            return false;
        }
    }

    private static boolean isSuppressionActive(ContentResolver resolver) {
        return Settings.System.getInt(
                resolver, SUPPRESSION_ACTIVE_KEY, 0) == 1;
    }

    private static boolean isBooleanValue(int value) {
        return value == 0 || value == 1;
    }

    private static int normalized(int value) {
        return value == 0 ? 0 : 1;
    }

    private static String sanitize(String value) {
        if (value == null || value.length() == 0)
            return "unspecified";
        StringBuilder result = new StringBuilder();
        for (int i = 0; i < value.length() && result.length() < 80; i++) {
            char c = value.charAt(i);
            result.append(Character.isLetterOrDigit(c) || c == '-'
                    || c == '_' || c == ':' ? c : '-');
        }
        return result.length() == 0 ? "unspecified" : result.toString();
    }
}
