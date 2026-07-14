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

public class Y2BootSettingsActivity extends Activity {
    private static final String[] ACTION_LABELS = {
        "Rockbox",
        "Stock",
        "Boot Settings",
        "Default"
    };
    private static final String[] ACTION_VALUES = {
        Y2BootState.BOOT_ROCKBOX,
        Y2BootState.BOOT_STOCK,
        Y2BootState.BOOT_SETTINGS,
        Y2BootState.BOOT_DEFAULT
    };
    private Spinner noButtonSpinner;
    private Spinner menuSpinner;
    private Spinner centerSpinner;
    private Spinner leftSpinner;
    private Spinner rightSpinner;
    private Spinner playSpinner;
    private String initialNoButton;
    private String initialMenu;
    private String initialCenter;
    private String initialLeft;
    private String initialRight;
    private String initialPlay;

    @Override
    public void onCreate(Bundle savedInstanceState) {
        Y2Marker.installUncaughtExceptionHandler();
        super.onCreate(savedInstanceState);
        requestWindowFeature(Window.FEATURE_NO_TITLE);
        getWindow().setFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN,
                             WindowManager.LayoutParams.FLAG_FULLSCREEN);

        Y2BootState.ensureV25Defaults(this);
        Y2BootState.blockRockboxLaunch(this, Y2BootState.BOOT_SETTINGS,
                "boot-settings-open");
        Y2BootState.setBootSettingsActive(this, true);
        Y2Marker.write(this, "BootSettings:onCreate " + Y2BootState.describe(this));

        setContentView(createContentView());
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
        initialMenu = Y2BootState.getMenuAction(this);
        initialCenter = Y2BootState.getCenterAction(this);
        initialLeft = Y2BootState.getLeftAction(this);
        initialRight = Y2BootState.getRightAction(this);
        initialPlay = Y2BootState.getPlayAction(this);

        noButtonSpinner = addRow(root, adapter, "No button", initialNoButton);
        menuSpinner = addRow(root, adapter, "MENU", initialMenu);
        centerSpinner = addRow(root, adapter, "Center", initialCenter);
        leftSpinner = addRow(root, adapter, "Left", initialLeft);
        rightSpinner = addRow(root, adapter, "Right", initialRight);
        playSpinner = addRow(root, adapter, "Play/Pause", initialPlay);

        LinearLayout buttons = new LinearLayout(this);
        buttons.setOrientation(LinearLayout.HORIZONTAL);
        buttons.setPadding(0, 14, 0, 0);
        root.addView(buttons);

        Button save = new Button(this);
        save.setText("Save & Exit");
        save.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                saveAndExit();
            }
        });
        buttons.addView(save);

        Button cancel = new Button(this);
        cancel.setText("Cancel");
        cancel.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                Y2BootState.blockRockboxLaunch(Y2BootSettingsActivity.this,
                        Y2BootState.BOOT_SETTINGS, "boot-settings-cancel");
                Y2Marker.write(Y2BootSettingsActivity.this,
                        "BootSettings:cancel " + Y2BootState.describe(Y2BootSettingsActivity.this));
                finish();
            }
        });
        buttons.addView(cancel);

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

        Spinner spinner = new Spinner(this);
        spinner.setAdapter(adapter);
        spinner.setSelection(indexForAction(selectedAction));
        row.addView(spinner);
        return spinner;
    }

    private void saveAndExit() {
        Y2BootState.setBootActions(this,
                actionFor(noButtonSpinner),
                actionFor(menuSpinner),
                actionFor(centerSpinner),
                actionFor(leftSpinner),
                actionFor(rightSpinner),
                actionFor(playSpinner));
        Y2BootState.blockRockboxLaunch(this, Y2BootState.BOOT_SETTINGS,
                "boot-settings-save");
        Y2Marker.write(this, "BootSettings:saved noButton="
                + actionFor(noButtonSpinner)
                + " menu=" + actionFor(menuSpinner)
                + " center=" + actionFor(centerSpinner)
                + " left=" + actionFor(leftSpinner)
                + " right=" + actionFor(rightSpinner)
                + " play=" + actionFor(playSpinner)
                + " " + Y2BootState.describe(this));
        finish();
        Y2SystemControl.requestReboot(this, "boot-settings-save");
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
            return Y2BootState.BOOT_DEFAULT;
        return ACTION_VALUES[index];
    }

    private boolean hasUnsavedChanges() {
        return !initialNoButton.equals(actionFor(noButtonSpinner))
                || !initialMenu.equals(actionFor(menuSpinner))
                || !initialCenter.equals(actionFor(centerSpinner))
                || !initialLeft.equals(actionFor(leftSpinner))
                || !initialRight.equals(actionFor(rightSpinner))
                || !initialPlay.equals(actionFor(playSpinner));
    }

    @Override
    public void onBackPressed() {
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
