package org.rockbox;

import android.content.ContentProvider;
import android.content.ContentValues;
import android.content.SharedPreferences;
import android.content.UriMatcher;
import android.database.Cursor;
import android.database.MatrixCursor;
import android.net.Uri;
import android.os.Binder;
import android.os.Process;

/**
 * Single-purpose Binder mailbox between the Rockbox Boot Settings UI and the
 * root-owned route guard.
 *
 * Requests are accepted only from this package UID. The root guard can read
 * and consume a request and can publish only a matching acknowledgement.
 * Unrelated applications can resolve the exported provider but every
 * operation is rejected by the caller-UID checks below.
 */
public final class Y2BootRouteProvider extends ContentProvider {
    public static final String AUTHORITY = "org.rockbox.y2.bootroutes";
    public static final Uri REQUEST_URI =
            Uri.parse("content://" + AUTHORITY + "/request");
    public static final Uri RESPONSE_URI =
            Uri.parse("content://" + AUTHORITY + "/response");

    public static final String REQUEST_VERSION = "request_version";
    public static final String REQUEST_ID = "request_id";
    public static final String NO_BUTTON = "no_button";
    public static final String VOLUME_UP = "volume_up";
    public static final String VOLUME_DOWN = "volume_down";
    public static final String REBOOT = "reboot";
    public static final String STATUS = "status";

    private static final int REQUEST = 1;
    private static final int RESPONSE = 2;
    private static final String STORE = "y2_boot_route_ipc";
    private static final String KIND = "kind";
    private static final String KIND_REQUEST = "request";
    private static final String KIND_RESPONSE = "response";
    private static final int SHELL_UID = 2000;

    private static final UriMatcher URI_MATCHER = new UriMatcher(
            UriMatcher.NO_MATCH);
    static {
        URI_MATCHER.addURI(AUTHORITY, "request", REQUEST);
        URI_MATCHER.addURI(AUTHORITY, "response", RESPONSE);
    }

    private SharedPreferences store;

    @Override
    public boolean onCreate() {
        store = getContext().getSharedPreferences(STORE, 0);
        return true;
    }

    @Override
    public synchronized Uri insert(Uri uri, ContentValues values) {
        int match = URI_MATCHER.match(uri);
        if (match == REQUEST) {
            requireAppCaller();
            String version = stringValue(values, REQUEST_VERSION);
            String requestId = stringValue(values, REQUEST_ID);
            String noButton = stringValue(values, NO_BUTTON);
            String volumeUp = stringValue(values, VOLUME_UP);
            String volumeDown = stringValue(values, VOLUME_DOWN);
            String reboot = stringValue(values, REBOOT);
            if (!"1".equals(version) || !isRequestId(requestId)
                    || !isValidPermutation(noButton, volumeUp, volumeDown)
                    || !"1".equals(reboot)) {
                throw new IllegalArgumentException("invalid boot route request");
            }
            boolean committed = store.edit().clear()
                    .putString(KIND, KIND_REQUEST)
                    .putString(REQUEST_VERSION, version)
                    .putString(REQUEST_ID, requestId)
                    .putString(NO_BUTTON, noButton)
                    .putString(VOLUME_UP, volumeUp)
                    .putString(VOLUME_DOWN, volumeDown)
                    .putString(REBOOT, reboot)
                    .commit();
            if (!committed)
                throw new IllegalStateException("request commit failed");
            getContext().getContentResolver().notifyChange(REQUEST_URI, null);
            return Uri.withAppendedPath(REQUEST_URI, requestId);
        }
        if (match == RESPONSE) {
            requireBrokerCaller();
            String requestId = stringValue(values, REQUEST_ID);
            String status = stringValue(values, STATUS);
            if (!KIND_REQUEST.equals(store.getString(KIND, null))
                    || !isRequestId(requestId)
                    || !requestId.equals(store.getString(REQUEST_ID, null))
                    || !isStatus(status)) {
                throw new IllegalArgumentException(
                        "response does not match active request");
            }
            boolean committed = store.edit().clear()
                    .putString(KIND, KIND_RESPONSE)
                    .putString(REQUEST_ID, requestId)
                    .putString(STATUS, status)
                    .commit();
            if (!committed)
                throw new IllegalStateException("response commit failed");
            getContext().getContentResolver().notifyChange(RESPONSE_URI, null);
            return Uri.withAppendedPath(RESPONSE_URI, requestId);
        }
        throw new IllegalArgumentException("unsupported URI " + uri);
    }

    @Override
    public synchronized Cursor query(Uri uri, String[] projection,
            String selection, String[] selectionArgs, String sortOrder) {
        int match = URI_MATCHER.match(uri);
        if (match == REQUEST) {
            requireBrokerCaller();
            String[] columns = {
                REQUEST_VERSION, REQUEST_ID, NO_BUTTON,
                VOLUME_UP, VOLUME_DOWN, REBOOT
            };
            MatrixCursor cursor = new MatrixCursor(columns);
            if (KIND_REQUEST.equals(store.getString(KIND, null))) {
                cursor.addRow(new Object[] {
                    store.getString(REQUEST_VERSION, null),
                    store.getString(REQUEST_ID, null),
                    store.getString(NO_BUTTON, null),
                    store.getString(VOLUME_UP, null),
                    store.getString(VOLUME_DOWN, null),
                    store.getString(REBOOT, null)
                });
            }
            cursor.setNotificationUri(
                    getContext().getContentResolver(), REQUEST_URI);
            return cursor;
        }
        if (match == RESPONSE) {
            requireAppCaller();
            String[] columns = {REQUEST_ID, STATUS};
            MatrixCursor cursor = new MatrixCursor(columns);
            if (KIND_RESPONSE.equals(store.getString(KIND, null))) {
                cursor.addRow(new Object[] {
                    store.getString(REQUEST_ID, null),
                    store.getString(STATUS, null)
                });
            }
            cursor.setNotificationUri(
                    getContext().getContentResolver(), RESPONSE_URI);
            return cursor;
        }
        throw new IllegalArgumentException("unsupported URI " + uri);
    }

    @Override
    public synchronized int delete(Uri uri, String selection,
            String[] selectionArgs) {
        int match = URI_MATCHER.match(uri);
        if (match == REQUEST) {
            requireAppOrBrokerCaller();
            if (!KIND_REQUEST.equals(store.getString(KIND, null)))
                return 0;
        } else if (match == RESPONSE) {
            requireAppCaller();
            if (!KIND_RESPONSE.equals(store.getString(KIND, null)))
                return 0;
        } else {
            throw new IllegalArgumentException("unsupported URI " + uri);
        }
        if (!store.edit().clear().commit())
            throw new IllegalStateException("mailbox clear failed");
        getContext().getContentResolver().notifyChange(uri, null);
        return 1;
    }

    @Override
    public int update(Uri uri, ContentValues values, String selection,
            String[] selectionArgs) {
        throw new UnsupportedOperationException("update is not supported");
    }

    @Override
    public String getType(Uri uri) {
        int match = URI_MATCHER.match(uri);
        if (match == REQUEST)
            return "vnd.android.cursor.item/vnd.rockbox.y2.bootroute-request";
        if (match == RESPONSE)
            return "vnd.android.cursor.item/vnd.rockbox.y2.bootroute-response";
        throw new IllegalArgumentException("unsupported URI " + uri);
    }

    private void requireAppCaller() {
        if (Binder.getCallingUid() != Process.myUid())
            throw new SecurityException("Rockbox caller required");
    }

    private void requireBrokerCaller() {
        int uid = Binder.getCallingUid();
        if (uid != 0 && uid != Process.SYSTEM_UID && uid != SHELL_UID)
            throw new SecurityException("root/system/shell broker required");
    }

    private void requireAppOrBrokerCaller() {
        int uid = Binder.getCallingUid();
        if (uid != Process.myUid() && uid != 0
                && uid != Process.SYSTEM_UID && uid != SHELL_UID) {
            throw new SecurityException("Rockbox or broker caller required");
        }
    }

    private static String stringValue(ContentValues values, String key) {
        return values == null ? null : values.getAsString(key);
    }

    private static boolean isRequestId(String value) {
        if (value == null || value.length() < 1 || value.length() > 20)
            return false;
        for (int i = 0; i < value.length(); i++) {
            if (!Character.isDigit(value.charAt(i)))
                return false;
        }
        return true;
    }

    private static boolean isRoute(String value) {
        return Y2BootState.BOOT_ROCKBOX.equals(value)
                || Y2BootState.BOOT_STOCK.equals(value)
                || Y2BootState.BOOT_SETTINGS.equals(value);
    }

    private static boolean isValidPermutation(String noButton,
            String volumeUp, String volumeDown) {
        return isRoute(noButton) && isRoute(volumeUp) && isRoute(volumeDown)
                && !noButton.equals(volumeUp)
                && !noButton.equals(volumeDown)
                && !volumeUp.equals(volumeDown);
    }

    private static boolean isStatus(String value) {
        if ("ok".equals(value))
            return true;
        if (value == null || !value.startsWith("error-")
                || value.length() > 64) {
            return false;
        }
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            if (!(Character.isLetterOrDigit(c) || c == '-'))
                return false;
        }
        return true;
    }
}
