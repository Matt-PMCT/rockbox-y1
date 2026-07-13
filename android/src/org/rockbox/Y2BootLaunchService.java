package org.rockbox;

import android.app.Service;
import android.content.Intent;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;

public class Y2BootLaunchService extends Service {
    public static final String ACTION_BOOT_COMPLETED = "org.rockbox.y2.BOOT_COMPLETED";
    private static final long LAUNCH_DELAY_MS = 60000L;

    private final Handler handler = new Handler(Looper.getMainLooper());

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        Y2Marker.installUncaughtExceptionHandler();
        Y2Marker.write(this, "Y2BootLaunchService:onStartCommand action="
                + (intent == null ? "null" : intent.getAction())
                + " flags=" + flags + " startId=" + startId);
        handler.postDelayed(new Runnable() {
            @Override
            public void run() {
                Y2Marker.write(Y2BootLaunchService.this,
                        "Y2BootLaunchService:launching RockboxActivity");
                Intent activity = new Intent(Y2BootLaunchService.this, RockboxActivity.class);
                activity.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                startActivity(activity);
                Y2Marker.write(Y2BootLaunchService.this,
                        "Y2BootLaunchService:startActivity returned");
                stopSelf();
            }
        }, LAUNCH_DELAY_MS);
        return START_NOT_STICKY;
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }
}
