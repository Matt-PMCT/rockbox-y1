package org.rockbox;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.DialogInterface;
import android.os.Bundle;
import android.view.View;
import android.view.Window;
import android.view.WindowManager;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

public class Y2BootSettingsActivity extends Activity {
    private static final String[] ACTION_LABELS = {
        "Rockbox",
        "Y2 Stock",
        "Boot Settings"
    };
    private static final String[] ACTION_VALUES = {
        Y2BootState.BOOT_ROCKBOX,
        Y2BootState.BOOT_STOCK,
        Y2BootState.BOOT_SETTINGS
    };
    private Spinner noButtonSpinner;
    private Spinner volumeUpSpinner;
    private Spinner volumeDownSpinner;
    private String initialNoButton;
    private String initialVolumeUp;
    private String initialVolumeDown;
    private Button saveButton;
    private boolean routeShieldReadySent;
    private boolean saveInProgress;

    @Override
    public void onCreate(Bundle savedInstanceState) {
        Y2Marker.installUncaughtExceptionHandler();
        super.onCreate(savedInstanceState);
        requestWindowFeature(Window.FEATURE_NO_TITLE);
        getWindow().setFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN,
                             WindowManager.LayoutParams.FLAG_FULLSCREEN);

        Y2BootState.ensureV26Defaults(this);
        Y2BootState.blockRockboxLaunch(this, Y2BootState.BOOT_SETTINGS,
                "boot-settings-open");
        Y2BootState.setBootSettingsActive(this, true);
        Y2Marker.write(this, "BootSettings:onCreate " + Y2BootState.describe(this));

        setContentView(createContentView());
    }

    @Override
    public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        if (!hasFocus || routeShieldReadySent)
            return;
        routeShieldReadySent = true;
        try {
            android.content.Intent ready = new android.content.Intent(
                    this, Y2RouteShieldService.class);
            ready.setAction(Y2RouteShieldService.ACTION_SETTINGS_READY);
            startService(ready);
            Y2Marker.write(this,
                    "BootSettings:first focused window signalled to route shield");
        } catch (Throwable t) {
            Y2Marker.write(this,
                    "BootSettings:route shield readiness signal failed", t);
        }
    }

    private View createContentView() {
        ScrollView scroll = new ScrollView(this);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(24, 18, 24, 18);
        scroll.addView(root);

        TextView title = new TextView(this);
        title.setText("Boot Settings");
        title.setTextSize(22);
        root.addView(title);

        ArrayAdapter<String> adapter = new ArrayAdapter<String>(this,
                android.R.layout.simple_spinner_item, ACTION_LABELS);
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);

        initialNoButton = Y2BootState.getNoButtonAction(this);
        initialVolumeUp = Y2BootState.getVolumeUpAction(this);
        initialVolumeDown = Y2BootState.getVolumeDownAction(this);

        noButtonSpinner = addRow(root, adapter, "No button", initialNoButton);
        volumeUpSpinner = addRow(root, adapter, "Volume Up", initialVolumeUp);
        volumeDownSpinner = addRow(root, adapter, "Volume Down", initialVolumeDown);

        LinearLayout buttons = new LinearLayout(this);
        buttons.setOrientation(LinearLayout.HORIZONTAL);
        buttons.setPadding(0, 14, 0, 0);
        root.addView(buttons);

        saveButton = new Button(this);
        saveButton.setText("Save & Exit");
        saveButton.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                saveAndExit();
            }
        });
        buttons.addView(saveButton);

        return scroll;
    }

    private Spinner addRow(LinearLayout root, ArrayAdapter<String> adapter,
            String label, String selectedAction) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setPadding(0, 8, 0, 0);
        root.addView(row);

        TextView text = new TextView(this);
        text.setText(label);
        text.setTextSize(18);
        text.setWidth(150);
        row.addView(text);

        /*
         * This Android 4 build's theme defaults Spinner to MODE_DIALOG. On
         * the Y2 that dialog measures its list at zero height, leaving all
         * three real choices invisible. The explicit dropdown implementation
         * is correctly measured and remains fully usable with the D-pad.
         */
        Spinner spinner = new Spinner(this, Spinner.MODE_DROPDOWN);
        spinner.setAdapter(adapter);
        spinner.setSelection(indexForAction(selectedAction));
        row.addView(spinner);
        return spinner;
    }

    private void saveAndExit() {
        final String noButton = actionFor(noButtonSpinner);
        final String volumeUp = actionFor(volumeUpSpinner);
        final String volumeDown = actionFor(volumeDownSpinner);
        if (noButton.equals(volumeUp) || noButton.equals(volumeDown)
                || volumeUp.equals(volumeDown)) {
            Toast.makeText(this,
                    "Each boot input must use a different option.",
                    Toast.LENGTH_LONG).show();
            Y2Marker.write(this,
                    "BootSettings:save rejected duplicate assignments");
            return;
        }
        if (!Y2BootState.BOOT_SETTINGS.equals(noButton)
                && !Y2BootState.BOOT_SETTINGS.equals(volumeUp)
                && !Y2BootState.BOOT_SETTINGS.equals(volumeDown)) {
            Toast.makeText(this,
                    "One boot input must launch Boot Settings.",
                    Toast.LENGTH_LONG).show();
            Y2Marker.write(this,
                    "BootSettings:save rejected missing Boot Settings assignment");
            return;
        }
        saveInProgress = true;
        saveButton.setText("Saving...");
        saveButton.setEnabled(false);
        new Thread(new Runnable() {
            public void run() {
                final boolean persisted = Y2SystemControl.persistBootRouteMap(
                        Y2BootSettingsActivity.this,
                        noButton, volumeUp, volumeDown);
                runOnUiThread(new Runnable() {
                    public void run() {
                        if (!persisted) {
                            saveInProgress = false;
                            saveButton.setText("Save & Exit");
                            saveButton.setEnabled(true);
                            Toast.makeText(Y2BootSettingsActivity.this,
                                    "Save timed out. Nothing was changed; please try again.",
                                    Toast.LENGTH_LONG).show();
                            Y2Marker.write(Y2BootSettingsActivity.this,
                                    "BootSettings:save failed or timed out; controls restored");
                            return;
                        }
                        Y2BootState.setVolumeBootActions(
                                Y2BootSettingsActivity.this,
                                noButton, volumeUp, volumeDown);
                        Y2BootState.blockRockboxLaunch(Y2BootSettingsActivity.this,
                                Y2BootState.BOOT_SETTINGS, "boot-settings-save");
                        Y2Marker.write(Y2BootSettingsActivity.this,
                                "BootSettings:saved noButton=" + noButton
                                + " volumeUp=" + volumeUp
                                + " volumeDown=" + volumeDown
                                + " " + Y2BootState.describe(
                                        Y2BootSettingsActivity.this));
                        saveButton.setText("Saved - restarting...");
                        Y2Marker.write(Y2BootSettingsActivity.this,
                                "BootSettings:root verified save; waiting for root reboot");
                    }
                });
            }
        }, "y2-save-boot-routes").start();
    }

    private static int indexForAction(String action) {
        for (int i = 0; i < ACTION_VALUES.length; i++) {
            if (ACTION_VALUES[i].equals(action))
                return i;
        }
        return 0;
    }

    private static String actionFor(Spinner spinner) {
        int index = spinner.getSelectedItemPosition();
        if (index < 0 || index >= ACTION_VALUES.length)
            return Y2BootState.BOOT_ROCKBOX;
        return ACTION_VALUES[index];
    }

    private boolean hasUnsavedChanges() {
        return !initialNoButton.equals(actionFor(noButtonSpinner))
                || !initialVolumeUp.equals(actionFor(volumeUpSpinner))
                || !initialVolumeDown.equals(actionFor(volumeDownSpinner));
    }

    @Override
    public void onBackPressed() {
        if (saveInProgress) {
            Toast.makeText(this, "Saving boot settings...",
                    Toast.LENGTH_SHORT).show();
            return;
        }
        if (!hasUnsavedChanges()) {
            Y2Marker.write(this, "BootSettings:back no-unsaved "
                    + Y2BootState.describe(this));
            finish();
            return;
        }
        Y2Marker.write(this, "BootSettings:back unsaved-prompt "
                + Y2BootState.describe(this));
        new AlertDialog.Builder(this)
                .setTitle("Unsaved boot settings")
                .setMessage("Save changes and restart?")
                .setPositiveButton("Save & Exit", new DialogInterface.OnClickListener() {
                    public void onClick(DialogInterface dialog, int which) {
                        saveAndExit();
                    }
                })
                .setNegativeButton("Cancel", new DialogInterface.OnClickListener() {
                    public void onClick(DialogInterface dialog, int which) {
                        Y2Marker.write(Y2BootSettingsActivity.this,
                                "BootSettings:back prompt cancel "
                                + Y2BootState.describe(Y2BootSettingsActivity.this));
                        dialog.dismiss();
                    }
                })
                .show();
    }

    @Override
    protected void onDestroy() {
        Y2BootState.setBootSettingsActive(this, false);
        Y2Marker.write(this, "BootSettings:finish " + Y2BootState.describe(this));
        super.onDestroy();
    }
}
