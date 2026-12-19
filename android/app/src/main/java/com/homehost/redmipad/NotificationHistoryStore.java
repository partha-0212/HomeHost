package com.homehost.redmipad;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

import org.json.JSONArray;
import org.json.JSONObject;

/** Encrypted, local-only rolling notification history. */
public final class NotificationHistoryStore extends SQLiteOpenHelper {
    private static final String DB_NAME = "homehost_notification_history.db";
    private static final int DB_VERSION = 1;
    private static final long RETENTION_MS = 30L * 24L * 60L * 60L * 1000L;
    private static final int MAX_ROWS = 3000;

    public NotificationHistoryStore(Context context) { super(context.getApplicationContext(), DB_NAME, null, DB_VERSION); }

    @Override public void onCreate(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE history (_id INTEGER PRIMARY KEY AUTOINCREMENT, posted_at INTEGER NOT NULL, payload BLOB NOT NULL)");
        db.execSQL("CREATE INDEX history_posted_at ON history(posted_at)");
    }

    @Override public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
        if (oldVersion < 1) onCreate(db);
    }

    public synchronized void add(JSONObject notification) throws Exception {
        long postedAt = notification.optLong("postedAt", System.currentTimeMillis());
        byte[] encrypted = SecretStore.encrypt(notification.toString());
        ContentValues values = new ContentValues();
        values.put("posted_at", postedAt);
        values.put("payload", encrypted);
        SQLiteDatabase db = getWritableDatabase();
        db.insertOrThrow("history", null, values);
        db.delete("history", "posted_at < ?", new String[]{String.valueOf(System.currentTimeMillis() - RETENTION_MS)});
        db.execSQL("DELETE FROM history WHERE _id NOT IN (SELECT _id FROM history ORDER BY _id DESC LIMIT " + MAX_ROWS + ")");
    }

    public synchronized JSONArray latest(int requestedLimit) {
        int limit = Math.max(1, Math.min(50, requestedLimit));
        JSONArray result = new JSONArray();
        try (Cursor cursor = getReadableDatabase().rawQuery(
                "SELECT _id, posted_at, payload FROM history ORDER BY _id DESC LIMIT ?",
                new String[]{String.valueOf(limit)})) {
            while (cursor.moveToNext()) {
                try {
                    JSONObject item = new JSONObject(SecretStore.decrypt(cursor.getBlob(2)));
                    item.put("id", cursor.getLong(0));
                    item.put("postedAt", cursor.getLong(1));
                    result.put(item);
                } catch (Exception corrupt) {
                    android.util.Log.w("HomeHost", "Skipping unreadable notification record", corrupt);
                }
            }
        }
        return result;
    }
}
