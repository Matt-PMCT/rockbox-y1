package org.rockbox;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** Executes a fixed route selected by LK and the boot ramdisk. */
public class Y2FirmwareRouteReceiver extends BroadcastReceiver {
    public static final String ACTION_FIRMWARE_ROUTE = "org.rockbox.y2.FIRMWARE_ROUTE";
    public static final String EXTRA_ROUTE = "route";

    @Override
    public void onReceive(Context context, Intent intent) {
        Y2Marker.installUncaughtExceptionHandler();
        if (intent == null || !ACTION_FIRMWARE_ROUTE.equals(intent.getAction()))
            return;

        String route = intent.getStringExtra(EXTRA_ROUTE);
        String selectedByRamdisk = Y2FirmwareRouteProperty.read();
        Y2Marker.write(context, "FirmwareRoute:received route=" + route
                + " earlyInitRoute=" + selectedByRamdisk);
        if (selectedByRamdisk.length() == 0 || !selectedByRamdisk.equals(route)) {
            Y2Marker.write(context,
                    "FirmwareRoute:ignored route mismatch route=" + route
                    + " earlyInitRoute=" + selectedByRamdisk);
            return;
        }

        Y2BootState.beginFirmwareRouteSession(
                context, route, "FirmwareRoute:validated-broadcast");

        if (Y2BootState.BOOT_ROCKBOX.equals(route)) {
            Y2BootState.prepareRockboxLaunch(context, "firmware-route");
            Intent activity = new Intent(context, RockboxActivity.class);
            activity.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            context.startActivity(activity);
            Y2Marker.write(context,
                    "FirmwareRoute:started pre-HOME RockboxActivity before guarded stock cleanup");
            return;
        }

        if (Y2BootState.BOOT_SETTINGS.equals(route)) {
            Y2BootState.blockRockboxLaunch(context, Y2BootState.BOOT_SETTINGS,
                    "firmware-route");
            Intent activity = new Intent(context, Y2BootSettingsActivity.class);
            activity.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            context.startActivity(activity);
            Y2Marker.write(context, "FirmwareRoute:started Y2BootSettingsActivity");
            return;
        }

        Y2BootState.blockRockboxLaunch(context, Y2BootState.BOOT_STOCK,
                "firmware-route");
        Y2Marker.write(context, "FirmwareRoute:stock route, no activity launched");
    }
}
