package org.rockbox;

import android.content.Context;
import android.os.Environment;
import android.os.Process;
import android.os.SystemClock;
import java.io.File;
import java.io.FileWriter;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.util.HashSet;

public final class Y2Marker {
    private static final String BUILD_VERSION = "25";
    private static final String MARKER_NAME = "y2_rockbox_v25_usb_bootkey_marker.txt";
    private static boolean exceptionHandlerInstalled = false;

    private Y2Marker() {
    }

    public static synchronized void installUncaughtExceptionHandler() {
        if (exceptionHandlerInstalled)
            return;

        final Thread.UncaughtExceptionHandler previous =
                Thread.getDefaultUncaughtExceptionHandler();
        Thread.setDefaultUncaughtExceptionHandler(new Thread.UncaughtExceptionHandler() {
            public void uncaughtException(Thread thread, Throwable throwable) {
                write(null, "UNCAUGHT_EXCEPTION thread=" + thread.getName(), throwable);
                if (previous != null)
                    previous.uncaughtException(thread, throwable);
            }
        });
        exceptionHandlerInstalled = true;
    }

    public static void write(Context context, String event) {
        write(context, event, null);
    }

    public static void write(Context context, String event, Throwable throwable) {
        StringBuilder line = new StringBuilder();
        line.append("wallMs=");
        line.append(System.currentTimeMillis());
        line.append(" elapsedMs=");
        line.append(SystemClock.elapsedRealtime());
        line.append(" buildVersion=");
        line.append(BUILD_VERSION);
        line.append(" pid=");
        line.append(Process.myPid());
        line.append(" externalState=");
        line.append(Environment.getExternalStorageState());
        line.append(" ");
        line.append(event);
        line.append("\n");

        if (throwable != null) {
            StringWriter stack = new StringWriter();
            throwable.printStackTrace(new PrintWriter(stack));
            line.append(stack.toString());
            line.append("\n");
        }

        writeToKnownLocations(context, line.toString());
    }

    private static void writeToKnownLocations(Context context, String text) {
        HashSet<String> written = new HashSet<String>();
        appendOnce(written, new File("/storage/sdcard0", MARKER_NAME), text);
        appendOnce(written, new File("/sdcard", MARKER_NAME), text);

        File external = Environment.getExternalStorageDirectory();
        if (external != null)
            appendOnce(written, new File(external, MARKER_NAME), text);

        if (context != null) {
            File externalFiles = context.getExternalFilesDir(null);
            if (externalFiles != null)
                appendOnce(written, new File(externalFiles, MARKER_NAME), text);

            appendOnce(written, new File(context.getFilesDir(), MARKER_NAME), text);
        }
    }

    private static void appendOnce(HashSet<String> written, File file, String text) {
        try {
            String key = file.getCanonicalPath();
            if (written.contains(key))
                return;
            written.add(key);
        } catch (Throwable ignored) {
            String key = file.getAbsolutePath();
            if (written.contains(key))
                return;
            written.add(key);
        }
        append(file, text);
    }

    private static void append(File file, String text) {
        FileWriter writer = null;
        try {
            File parent = file.getParentFile();
            if (parent != null && !parent.exists())
                parent.mkdirs();

            writer = new FileWriter(file, true);
            writer.write(text);
        } catch (Throwable ignored) {
        } finally {
            if (writer != null) {
                try {
                    writer.close();
                } catch (Throwable ignored) {
                }
            }
        }
    }
}
