package org.rockbox;

import android.app.Service;
import android.content.Intent;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;

public class Y2BootLaunchService extends Service {
    public static final String ACTION_BOOT_COMPLETED = "org.rockbox.y2.BOOT_COMPLETED";
    public static final String ACTION_REASSERT_ROCKBOX = "org.rockbox.y2.REASSERT_ROCKBOX";
    private static final long BOOT_LAUNCH_DELAY_MS = 5000L;
    private static final long REASSERT_DELAY_MS = 2500L;

    private final Handler handler = new Handler(Looper.getMainLooper());

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        Y2Marker.installUncaughtExceptionHandler();
        Y2Marker.write(this, "Y2BootLaunchService:onStartCommand action="
                + (intent == null ? "null" : intent.getAction())
                + " flags=" + flags + " startId=" + startId
                + " " + Y2BootState.describe(this));
        String action = intent == null ? null : intent.getAction();
        if (ACTION_REASSERT_ROCKBOX.equals(action)) {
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
        String defaultBoot = Y2BootState.getDefaultBoot(this);
        Y2Marker.write(this, "Y2BootLaunchService:dispatchBootDefault default="
                + defaultBoot);
        if (Y2BootState.BOOT_ROCKBOX.equals(defaultBoot)) {
            launchRockbox("default");
        } else if (Y2BootState.BOOT_STOCK.equals(defaultBoot)) {
            Y2BootState.setSelectedFirmware(this, Y2BootState.BOOT_STOCK);
            Y2Marker.write(this, "Y2BootLaunchService:stock default selected");
            stopSelf();
        } else {
            Intent activity = new Intent(this, Y2BootChoiceActivity.class);
            activity.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(activity);
            Y2Marker.write(this, "Y2BootLaunchService:launched Y2BootChoiceActivity");
            stopSelf();
        }
    }

    private void reassertRockbox() {
        Y2Marker.write(this, "Y2BootLaunchService:reassertRockbox "
                + Y2BootState.describe(this));
        if (Y2BootState.isRockboxSelected(this))
            launchRockbox("storage-reassert");
        else
            stopSelf();
    }

    private void launchRockbox(String reason) {
        Y2BootState.setSelectedFirmware(this, Y2BootState.BOOT_ROCKBOX);
        Y2Marker.write(this, "Y2BootLaunchService:launchRockbox reason=" + reason);
        Intent activity = new Intent(this, RockboxActivity.class);
        activity.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        startActivity(activity);
        stopSelf();
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }
}
