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
        Y2Marker.write(context, "Y2StorageReceiver:onReceive action=" + action
                + " state=" + Environment.getExternalStorageState()
                + " " + Y2BootState.describe(context));

        if (!Y2BootState.isRockboxSelected(context))
            return;

        if (Intent.ACTION_MEDIA_MOUNTED.equals(action)
                || Intent.ACTION_MEDIA_SCANNER_FINISHED.equals(action)
                || "android.intent.action.UMS_DISCONNECTED".equals(action)) {
            RockboxService serviceInstance = RockboxService.getInstance();
            if (serviceInstance != null && serviceInstance.isRockboxRunning()
                    && serviceInstance.getActivity() != null) {
                Y2Marker.write(context,
                        "Y2StorageReceiver:skip reassert reason=already-active");
                return;
            }
            Intent service = new Intent(context, Y2BootLaunchService.class);
            service.setAction(Y2BootLaunchService.ACTION_REASSERT_ROCKBOX);
            context.startService(service);
        }
    }
}
