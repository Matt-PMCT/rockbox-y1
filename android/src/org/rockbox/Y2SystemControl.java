package org.rockbox;

import android.content.Context;
import android.os.SystemClock;
import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.io.Writer;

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

    public static boolean persistBootRouteMap(Context context, String noButton,
            String volumeUp, String volumeDown) {
        if (!isRouteAction(noButton) || !isRouteAction(volumeUp)
                || !isRouteAction(volumeDown)) {
            Y2Marker.write(context,
                    "SystemControl:boot-route-map rejected invalid value");
            return false;
        }
        if (noButton.equals(volumeUp) || noButton.equals(volumeDown)
                || volumeUp.equals(volumeDown)
                || (!Y2BootState.BOOT_SETTINGS.equals(noButton)
                    && !Y2BootState.BOOT_SETTINGS.equals(volumeUp)
                    && !Y2BootState.BOOT_SETTINGS.equals(volumeDown))) {
            Y2Marker.write(context,
                    "SystemControl:boot-route-map rejected invalid permutation");
            return false;
        }

        /*
         * This vendor build denies applications permission to execute su.
         * The root init guard therefore owns the /data/system write and
         * reboot. The app submits an atomic request in its private files
         * directory and waits for the guard to replace that same file with a
         * status response.
         */
        String requestId = Long.toString(SystemClock.elapsedRealtime());
        File files = context.getFilesDir();
        File request = new File(files, "y2_boot_routes.request");
        File temporary = new File(files, "y2_boot_routes.request.tmp");
        Writer writer = null;
        try {
            writer = new OutputStreamWriter(
                    new FileOutputStream(temporary, false), "UTF-8");
            writer.write("request_version=1\n");
            writer.write("request_id=" + requestId + "\n");
            writer.write("no_button=" + noButton + "\n");
            writer.write("volume_up=" + volumeUp + "\n");
            writer.write("volume_down=" + volumeDown + "\n");
            writer.write("reboot=1\n");
            writer.flush();
            writer.close();
            writer = null;
            if (request.exists() && !request.delete()) {
                Y2Marker.write(context,
                        "SystemControl:boot-route request stale-file delete failed");
                temporary.delete();
                return false;
            }
            if (!temporary.renameTo(request)) {
                Y2Marker.write(context,
                        "SystemControl:boot-route request atomic rename failed");
                temporary.delete();
                return false;
            }
            Y2Marker.write(context,
                    "SystemControl:boot-route request submitted id=" + requestId);
        } catch (Throwable t) {
            Y2Marker.write(context,
                    "SystemControl:boot-route request write exception", t);
            temporary.delete();
            return false;
        } finally {
            if (writer != null) {
                try {
                    writer.close();
                } catch (Throwable ignored) {
                }
            }
        }

        long deadline = SystemClock.elapsedRealtime() + 15000L;
        while (SystemClock.elapsedRealtime() < deadline) {
            String responseId = readRequestValue(request, "request_id");
            String status = readRequestValue(request, "status");
            if (requestId.equals(responseId) && "ok".equals(status)) {
                Y2Marker.write(context,
                        "SystemControl:boot-route root broker confirmed id="
                        + requestId);
                return true;
            }
            if (requestId.equals(responseId) && status != null
                    && status.startsWith("error")) {
                Y2Marker.write(context,
                        "SystemControl:boot-route root broker rejected id="
                        + requestId + " status=" + status);
                return false;
            }
            SystemClock.sleep(100L);
        }
        Y2Marker.write(context,
                "SystemControl:boot-route root broker timeout id=" + requestId);
        return false;
    }

    private static String readRequestValue(File request, String key) {
        if (!request.isFile())
            return null;
        BufferedReader reader = null;
        try {
            reader = new BufferedReader(new InputStreamReader(
                    new FileInputStream(request), "UTF-8"));
            String prefix = key + "=";
            String line;
            while ((line = reader.readLine()) != null) {
                if (line.startsWith(prefix))
                    return line.substring(prefix.length());
            }
        } catch (Throwable ignored) {
        } finally {
            if (reader != null) {
                try {
                    reader.close();
                } catch (Throwable ignored) {
                }
            }
        }
        return null;
    }

    private static boolean isRouteAction(String action) {
        return Y2BootState.BOOT_ROCKBOX.equals(action)
                || Y2BootState.BOOT_STOCK.equals(action)
                || Y2BootState.BOOT_SETTINGS.equals(action);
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
