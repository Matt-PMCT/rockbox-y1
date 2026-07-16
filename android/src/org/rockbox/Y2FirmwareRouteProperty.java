package org.rockbox;

import java.io.BufferedReader;
import java.io.InputStreamReader;

/** Reads the fixed route published by the init file selected by LK. */
public final class Y2FirmwareRouteProperty {
    private static final String PROPERTY = "y2.firmware.route";

    private Y2FirmwareRouteProperty() {
    }

    public static String read() {
        Process process = null;
        BufferedReader reader = null;
        try {
            process = Runtime.getRuntime().exec(new String[] {"getprop", PROPERTY});
            reader = new BufferedReader(new InputStreamReader(process.getInputStream()));
            String value = reader.readLine();
            process.waitFor();
            return value == null ? "" : value.trim();
        } catch (Throwable ignored) {
            return "";
        } finally {
            if (reader != null) {
                try {
                    reader.close();
                } catch (Throwable ignored) {
                }
            }
            if (process != null)
                process.destroy();
        }
    }
}
