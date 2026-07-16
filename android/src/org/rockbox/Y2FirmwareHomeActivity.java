package org.rockbox;

import android.app.Activity;
import android.content.ComponentName;
import android.content.Intent;
import android.graphics.Color;
import android.os.Bundle;
import android.os.Environment;
import android.os.Handler;
import android.os.SystemClock;
import android.view.View;
import android.view.Window;
import android.view.WindowManager;
import java.io.File;

/**
 * High-priority HOME target used only as a black route shield.
 *
 * LK and the selected ramdisk remain the route authority. Each ramdisk publishes
 * y2.firmware.route during early-init. This activity only prevents the stock HOME
 * activity from becoming visible while the already-selected payload is started.
 */
public class Y2FirmwareHomeActivity extends Activity {
    private static final long POLL_MS = 250L;
    private static final long DISPATCH_DEBOUNCE_MS = 1500L;
    private static final String STOCK_PACKAGE = "com.innioasis.y2";
    private static final String STOCK_SPLASH =
            "com.innioasis.y1.activity.SplashActivity";

    private final Handler handler = new Handler();
    private long lastDispatchAt = 0L;
    private String lastDispatchedRoute = "";

    private final Runnable routePoll = new Runnable() {
        @Override
        public void run() {
            dispatchSelectedRoute();
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        Y2Marker.installUncaughtExceptionHandler();
        super.onCreate(savedInstanceState);
        requestWindowFeature(Window.FEATURE_NO_TITLE);
        getWindow().setFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN,
                WindowManager.LayoutParams.FLAG_FULLSCREEN);
        clearWakeWindowFlags("onCreate");

        View shield = new View(this);
        shield.setBackgroundColor(Color.BLACK);
        setContentView(shield);
        Y2Marker.write(this, "FirmwareHome:onCreate black-route-shield");
    }

    @Override
    protected void onResume() {
        super.onResume();
        clearWakeWindowFlags("onResume");
        Y2Marker.write(this, "FirmwareHome:onResume");
        handler.removeCallbacks(routePoll);
        handler.post(routePoll);
    }

    @Override
    protected void onPause() {
        handler.removeCallbacks(routePoll);
        clearWakeWindowFlags("onPause");
        Y2Marker.write(this, "FirmwareHome:onPause");
        super.onPause();
    }

    private void dispatchSelectedRoute() {
        String route = Y2FirmwareRouteProperty.read();
        Y2BootState.beginFirmwareRouteSession(
                this, route, "FirmwareHome:dispatchSelectedRoute");
        if (Y2BootState.BOOT_STOCK.equals(route)) {
            launchStock();
            return;
        }

        if (Y2BootState.BOOT_SETTINGS.equals(route)) {
            sendFirmwareRoute(route);
            return;
        }

        if (Y2BootState.BOOT_ROCKBOX.equals(route)) {
            if (Y2BootState.isRockboxRelaunchBlocked(this)) {
                Y2Marker.write(this,
                        "FirmwareHome:hold black shield reason=rapid-relaunch-blocked "
                        + Y2BootState.describe(this));
                return;
            }
            if (isStorageReady()) {
                sendFirmwareRoute(route);
            } else {
                Y2Marker.write(this,
                        "FirmwareHome:hold rockbox until storage mounted state="
                        + Environment.getExternalStorageState());
                handler.postDelayed(routePoll, POLL_MS);
            }
            return;
        }

        Y2Marker.write(this, "FirmwareHome:waiting for early-init route=" + route);
        handler.postDelayed(routePoll, POLL_MS);
    }

    private void launchStock() {
        clearWakeWindowFlags("launchStock");
        Y2BootState.blockRockboxLaunch(
                this, Y2BootState.BOOT_STOCK, "firmware-home-stock");
        boolean bootLaunchStopped = stopService(
                new Intent(this, Y2BootLaunchService.class));
        Y2Marker.write(this, "FirmwareHome:stock isolation"
                + " bootLaunchServiceStopped=" + bootLaunchStopped);
        if (!allowDispatch(Y2BootState.BOOT_STOCK)) {
            handler.postDelayed(routePoll, POLL_MS);
            return;
        }

        try {
            Intent stock = new Intent();
            stock.setComponent(new ComponentName(STOCK_PACKAGE, STOCK_SPLASH));
            stock.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK
                    | Intent.FLAG_ACTIVITY_CLEAR_TOP);
            startActivity(stock);
            Y2Marker.write(this, "FirmwareHome:started stock SplashActivity");
            boolean rockboxServiceStopped = stopService(
                    new Intent(this, RockboxService.class));
            Y2Marker.write(this, "FirmwareHome:stock isolation"
                    + " rockboxServiceStopped=" + rockboxServiceStopped);
            finish();
        } catch (Throwable t) {
            Y2Marker.write(this, "FirmwareHome:stock launch failed", t);
            handler.postDelayed(routePoll, POLL_MS);
        }
    }

    private void sendFirmwareRoute(String route) {
        if (!allowDispatch(route)) {
            handler.postDelayed(routePoll, POLL_MS);
            return;
        }

        Intent intent = new Intent(Y2FirmwareRouteReceiver.ACTION_FIRMWARE_ROUTE);
        intent.setPackage(getPackageName());
        intent.putExtra(Y2FirmwareRouteReceiver.EXTRA_ROUTE, route);
        sendBroadcast(intent);
        Y2Marker.write(this, "FirmwareHome:sent fixed firmware route=" + route);
    }

    private boolean allowDispatch(String route) {
        long now = SystemClock.elapsedRealtime();
        if (route.equals(lastDispatchedRoute)
                && now - lastDispatchAt < DISPATCH_DEBOUNCE_MS) {
            return false;
        }
        lastDispatchedRoute = route;
        lastDispatchAt = now;
        return true;
    }

    private boolean isStorageReady() {
        if (!Environment.MEDIA_MOUNTED.equals(Environment.getExternalStorageState()))
            return false;
        File directory = Environment.getExternalStorageDirectory();
        return directory != null && directory.isDirectory()
                && directory.canRead() && directory.canWrite();
    }

    private void clearWakeWindowFlags(String reason) {
        getWindow().clearFlags(WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED
                | WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON
                | WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        Y2Marker.write(this, "FirmwareHome:clear wake window flags reason=" + reason);
    }

}
