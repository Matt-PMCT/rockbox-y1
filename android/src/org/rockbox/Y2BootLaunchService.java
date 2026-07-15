package org.rockbox;

import android.app.Service;
import android.content.Intent;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;

public class Y2BootLaunchService extends Service {
    public static final String ACTION_BOOT_COMPLETED = "org.rockbox.y2.BOOT_COMPLETED";
    public static final String ACTION_REASSERT_ROCKBOX = "org.rockbox.y2.REASSERT_ROCKBOX";
    private static final long BOOT_LAUNCH_DELAY_MS = 1500L;
    private static final long REASSERT_DELAY_MS = 1000L;
    private static final long REASSERT_DEBOUNCE_MS = 5000L;
    private static long lastReassertRequestAt = 0L;
    private static long lastLaunchAt = 0L;

    private final Handler handler = new Handler(Looper.getMainLooper());

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        Y2Marker.installUncaughtExceptionHandler();
        Y2Marker.write(this, "Y2BootLaunchService:onStartCommand action="
                + (intent == null ? "null" : intent.getAction())
                + " flags=" + flags + " startId=" + startId
                + " " + Y2BootState.describe(this));
        Y2Marker.writeDebugSnapshot(this, "Y2BootLaunchService:onStartCommand");
        String action = intent == null ? null : intent.getAction();
        if (ACTION_REASSERT_ROCKBOX.equals(action)) {
            long now = System.currentTimeMillis();
            if (now - lastReassertRequestAt < REASSERT_DEBOUNCE_MS) {
                Y2Marker.write(this,
                        "Y2BootLaunchService:skip duplicate reassert deltaMs="
                        + (now - lastReassertRequestAt));
                return START_NOT_STICKY;
            }
            lastReassertRequestAt = now;
            handler.postDelayed(new Runnable() {
                @Override
                public void run() {
                    reassertRockbox();
                }
            }, REASSERT_DELAY_MS);
            return START_NOT_STICKY;
        }

        handler.postDelayed(new Runnable() {
            @Override
            public void run() {
                dispatchBootDefault();
            }
        }, BOOT_LAUNCH_DELAY_MS);
        return START_NOT_STICKY;
    }

    private void dispatchBootDefault() {
        Y2BootState.ensureV25Defaults(this);
        Y2Marker.write(this, "Y2BootLaunchService:dispatchBootDefault "
                + Y2BootState.describe(this));
        Y2Marker.writeDebugSnapshot(this, "Y2BootLaunchService:dispatchBootDefault");
        Intent activity = new Intent(this, Y2BootKeyCaptureActivity.class);
        activity.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        startActivity(activity);
        Y2Marker.write(this,
                "Y2BootLaunchService:launched Y2BootKeyCaptureActivity mode=forced-router-no-chooser");
        stopSelf();
    }

    private void reassertRockbox() {
        Y2Marker.write(this, "Y2BootLaunchService:reassertRockbox "
                + Y2BootState.describe(this));
        if (Y2BootState.isBootKeyCaptureActive(this)) {
            Y2Marker.write(this,
                    "Y2BootLaunchService:skip reassert reason=boot-key-active "
                    + Y2BootState.describe(this));
            stopSelf();
            return;
        }
        if (Y2BootState.isBootSettingsActive(this)) {
            Y2Marker.write(this,
                    "Y2BootLaunchService:skip reassert reason=boot-settings-active "
                    + Y2BootState.describe(this));
            stopSelf();
            return;
        }
        if (Y2BootState.canLaunchRockbox(this, "storage-reassert"))
            launchRockbox("storage-reassert");
        else
            stopSelf();
    }

    private void launchRockbox(String reason) {
        RockboxService service = RockboxService.getInstance();
        if (service != null && service.isRockboxRunning()
                && service.getActivity() != null) {
            Y2Marker.write(this,
                    "Y2BootLaunchService:skip launch reason=" + reason
                    + " already-active");
            stopSelf();
            return;
        }
        long now = System.currentTimeMillis();
        if (now - lastLaunchAt < REASSERT_DEBOUNCE_MS) {
            Y2Marker.write(this,
                    "Y2BootLaunchService:skip launch reason=" + reason
                    + " duplicate deltaMs=" + (now - lastLaunchAt));
            stopSelf();
            return;
        }
        lastLaunchAt = now;
        if (!Y2BootState.canLaunchRockbox(this, reason)) {
            Y2Marker.write(this, "Y2BootLaunchService:deny launch reason="
                    + reason + " " + Y2BootState.describe(this));
            stopSelf();
            return;
        }
        Y2BootState.prepareRockboxLaunch(this, reason);
        Y2SystemControl.suppressStockForRockbox(this, reason);
        Y2Marker.write(this, "Y2BootLaunchService:launchRockbox reason=" + reason);
        Intent activity = new Intent(this, RockboxActivity.class);
        activity.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        startActivity(activity);
        Y2SystemControl.requestRockboxForeground(this, reason);
        stopSelf();
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }
}
