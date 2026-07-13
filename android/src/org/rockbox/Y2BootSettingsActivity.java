package org.rockbox;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.DialogInterface;
import android.os.Bundle;
import android.view.Window;
import android.view.WindowManager;

public class Y2BootSettingsActivity extends Activity {
    private static final String[] LABELS = {
        "Ask every boot",
        "Boot Rockbox by default",
        "Boot Stock by default"
    };
    private static final String[] VALUES = {
        Y2BootState.BOOT_ASK,
        Y2BootState.BOOT_ROCKBOX,
        Y2BootState.BOOT_STOCK
    };

    private int selectedIndex = 0;

    @Override
    public void onCreate(Bundle savedInstanceState) {
        Y2Marker.installUncaughtExceptionHandler();
        super.onCreate(savedInstanceState);
        requestWindowFeature(Window.FEATURE_NO_TITLE);
        getWindow().setFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN,
                             WindowManager.LayoutParams.FLAG_FULLSCREEN);

        selectedIndex = indexForValue(Y2BootState.getDefaultBoot(this));
        Y2Marker.write(this, "Y2BootSettingsActivity:onCreate " + Y2BootState.describe(this));

        new AlertDialog.Builder(this)
                .setTitle("Boot Settings")
                .setSingleChoiceItems(LABELS, selectedIndex, new DialogInterface.OnClickListener() {
                    public void onClick(DialogInterface dialog, int which) {
                        selectedIndex = which;
                    }
                })
                .setPositiveButton("Save & Exit", new DialogInterface.OnClickListener() {
                    public void onClick(DialogInterface dialog, int which) {
                        Y2BootState.setDefaultBoot(Y2BootSettingsActivity.this, VALUES[selectedIndex]);
                        Y2Marker.write(Y2BootSettingsActivity.this,
                                "Y2BootSettingsActivity:saved " + Y2BootState.describe(Y2BootSettingsActivity.this));
                        finish();
                    }
                })
                .setNegativeButton("Cancel", new DialogInterface.OnClickListener() {
                    public void onClick(DialogInterface dialog, int which) {
                        Y2Marker.write(Y2BootSettingsActivity.this,
                                "Y2BootSettingsActivity:cancel");
                        finish();
                    }
                })
                .setOnCancelListener(new DialogInterface.OnCancelListener() {
                    public void onCancel(DialogInterface dialog) {
                        finish();
                    }
                })
                .show();
    }

    private static int indexForValue(String value) {
        for (int i = 0; i < VALUES.length; i++) {
            if (VALUES[i].equals(value))
                return i;
        }
        return 0;
    }
}
