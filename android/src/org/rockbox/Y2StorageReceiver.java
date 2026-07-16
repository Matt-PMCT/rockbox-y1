package org.rockbox;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.os.Environment;

public class Y2StorageReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context context, Intent intent) {
        Y2Marker.installUncaughtExceptionHandler();
        String action = intent == null ? "null" : intent.getAction();
        String route = Y2FirmwareRouteProperty.read();
        if (!Y2BootState.BOOT_ROCKBOX.equals(route))
            return;

        Y2Marker.write(context, "Y2StorageReceiver:onReceive action=" + action
                + " state=" + Environment.getExternalStorageState()
                + " route=" + route
                + " " + Y2BootState.describe(context));

        if (Intent.ACTION_MEDIA_MOUNTED.equals(action)
                || Intent.ACTION_MEDIA_SCANNER_FINISHED.equals(action)) {
            if (!Y2BootState.isUsbReturnPending(context)) {
                Y2Marker.write(context,
                        "Y2StorageReceiver:ignore mounted event without USB return"
                        + " action=" + action);
                return;
            }
            Y2BootState.noteUsbStorageWindow(context, action);
            Y2BootState.noteStorageEvent(context, action, true);
            if (!Y2BootState.canLaunchRockbox(context, "storage-mounted-reassert")) {
                Y2Marker.write(context,
                        "Y2StorageReceiver:skip reassert reason=route-not-rockbox "
                        + Y2BootState.describe(context));
                return;
            }

            Intent service = new Intent(context, Y2BootLaunchService.class);
            service.setAction(Y2BootLaunchService.ACTION_REASSERT_ROCKBOX);
            context.startService(service);
            Y2Marker.write(context,
                    "Y2StorageReceiver:requested reassert reason=storage-mounted "
                    + Y2BootState.describe(context));
            return;
        }

        if ("android.intent.action.UMS_DISCONNECTED".equals(action)) {
            Y2Marker.write(context,
                    "Y2StorageReceiver:neutral UMS_DISCONNECTED"
                    + " pending=" + Y2BootState.isUsbReturnPending(context)
                    + " returnCandidate="
                    + Y2BootState.isLatestStorageEventReturnCandidate(context));
            return;
        }

        if (Intent.ACTION_MEDIA_UNMOUNTED.equals(action)
                || Intent.ACTION_MEDIA_EJECT.equals(action)
                || "android.intent.action.MEDIA_SHARED".equals(action)
                || "android.intent.action.UMS_CONNECTED".equals(action)) {
            boolean mediaExport = Intent.ACTION_MEDIA_UNMOUNTED.equals(action)
                    || Intent.ACTION_MEDIA_EJECT.equals(action)
                    || "android.intent.action.MEDIA_SHARED".equals(action);
            if (mediaExport && !Y2BootState.isRockboxUsbSessionReady(context)
                    && !Y2BootState.isUsbReturnPending(context)) {
                Y2Marker.write(context,
                        "Y2StorageReceiver:ignore media hold before Rockbox session"
                        + " action=" + action);
                return;
            }
            Y2BootState.noteUsbStorageWindow(context, action);
            Y2BootState.noteStorageEvent(context, action, false);
            if (mediaExport) {
                Y2BootState.noteExpectedRockboxExit(context, action);
            }
            Intent cancel = new Intent(context, Y2BootLaunchService.class);
            cancel.setAction(Y2BootLaunchService.ACTION_CANCEL_USB_RETURN);
            context.startService(cancel);
            Y2Marker.write(context,
                    "Y2StorageReceiver:hold for usb-storage reason=" + action + " "
                    + Y2BootState.describe(context));
            return;
        }

        Y2Marker.write(context, "Y2StorageReceiver:ignore non-usb action=" + action
                + " " + Y2BootState.describe(context));
    }
}
