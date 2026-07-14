package org.rockbox;

import android.content.Context;

public final class Y2SystemControl {
    private static final String STOCK_PACKAGE = "com.innioasis.y2";
    private static final String STOCK_SPLASH = "com.innioasis.y2/com.innioasis.y1.activity.SplashActivity";

    private Y2SystemControl() {
    }

    public static void suppressStockForBootCapture(Context context, String reason) {
        Y2Marker.write(context, "SystemControl:suppressStockForBootCapture begin reason="
                + reason);
        forceStopStock(context, reason);
    }

    public static void suppressStockForRockbox(Context context, String reason) {
        Y2Marker.write(context, "SystemControl:suppressStockForRockbox begin reason="
                + reason);
        runCommandAsync(context, reason, "root-pm-disable-stock",
                new String[] {"su", "-c", "pm disable " + STOCK_PACKAGE});
        runCommandAsync(context, reason, "normal-pm-disable-stock",
                new String[] {"pm", "disable", STOCK_PACKAGE});
        forceStopStock(context, reason);
    }

    public static void enableStockForStockRoute(Context context, String reason) {
        Y2Marker.write(context, "SystemControl:enableStockForStockRoute begin reason="
                + reason);
        runCommandAsync(context, reason, "root-pm-enable-stock",
                new String[] {"su", "-c", "pm enable " + STOCK_PACKAGE});
        runCommandAsync(context, reason, "normal-pm-enable-stock",
                new String[] {"pm", "enable", STOCK_PACKAGE});
        runCommandAsync(context, reason, "root-am-start-stock",
                new String[] {"su", "-c", "am start -n " + STOCK_SPLASH});
        runCommandAsync(context, reason, "normal-am-start-stock",
                new String[] {"am", "start", "-n", STOCK_SPLASH});
    }

    public static void requestRockboxForeground(Context context, String reason) {
        Y2Marker.write(context, "SystemControl:rockboxForeground begin reason="
                + reason);
        runCommandAsync(context, reason, "normal-am-start",
                new String[] {"am", "start", "-n", "org.rockbox/.RockboxActivity"});
        runCommandAsync(context, reason, "root-am-start",
                new String[] {"su", "-c", "am start -n org.rockbox/.RockboxActivity"});
    }

    public static void requestReboot(Context context, String reason) {
        Y2Marker.write(context, "SystemControl:reboot begin reason=" + reason);
        runRebootAsync(context, reason);
    }

    private static void runCommandAsync(final Context context, final String reason,
            final String label, final String[] command) {
        new Thread(new Runnable() {
            public void run() {
                runCommand(context, reason, label, command);
            }
        }, "y2-system-" + label).start();
    }

    private static void runRebootAsync(final Context context, final String reason) {
        new Thread(new Runnable() {
            public void run() {
                boolean root = runCommand(context, reason, "root-reboot",
                        new String[] {"su", "-c", "reboot"});
                if (!root) {
                    runCommand(context, reason, "normal-reboot",
                            new String[] {"reboot"});
                }
            }
        }, "y2-system-reboot").start();
    }

    private static void forceStopStock(Context context, String reason) {
        runCommandAsync(context, reason, "root-am-force-stop-stock",
                new String[] {"su", "-c", "am force-stop " + STOCK_PACKAGE});
        runCommandAsync(context, reason, "normal-am-force-stop-stock",
                new String[] {"am", "force-stop", STOCK_PACKAGE});
    }

    private static boolean runCommand(Context context, String reason, String label,
            String[] command) {
        try {
            Process process = Runtime.getRuntime().exec(command);
            int result = process.waitFor();
            Y2Marker.write(context, "SystemControl:" + label
                    + " reason=" + reason + " exitCode=" + result);
            return result == 0;
        } catch (Throwable t) {
            Y2Marker.write(context, "SystemControl:" + label
                    + " reason=" + reason + " exception", t);
            return false;
        }
    }
}
