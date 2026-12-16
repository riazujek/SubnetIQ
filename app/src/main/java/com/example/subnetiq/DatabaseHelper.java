package com.example.subnetiq;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

public class DatabaseHelper extends SQLiteOpenHelper {
    private static final String DATABASE_NAME = "SubnetIQ.db";
    private static final int DATABASE_VERSION = 3;

    private static final String TABLE_PROGRESS = "learner_progress";
    private static final String COL_ID = "id";
    private static final String COL_STREAK = "correct_streak";
    private static final String COL_ATTEMPTS = "total_attempts";
    private static final String COL_CORRECT = "total_correct";
    private static final String COL_TOTAL_TIME = "total_time_seconds";
    private static final String COL_TIMED_ATTEMPTS = "timed_attempts";
    private static final String COL_TIER = "current_tier";
    private static final String COL_WRONG_STREAK = "wrong_streak";

    private static final String TABLE_TOPOLOGY = "topology_progress";
    private static final String COL_SCENARIO_ID = "scenario_id";
    private static final String COL_COMPLETED = "completed";
    private static final String COL_COMPLETED_AT = "completed_at";

    public DatabaseHelper(Context context) {
        super(context, DATABASE_NAME, null, DATABASE_VERSION);
    }

    @Override
    public void onCreate(SQLiteDatabase db) {
        String createTable = "CREATE TABLE " + TABLE_PROGRESS + " (" +
                COL_ID + " INTEGER PRIMARY KEY AUTOINCREMENT, " +
                COL_STREAK + " INTEGER DEFAULT 0, " +
                COL_ATTEMPTS + " INTEGER DEFAULT 0, " +
                COL_CORRECT + " INTEGER DEFAULT 0, " +
                COL_TOTAL_TIME + " INTEGER DEFAULT 0, " +
                COL_TIMED_ATTEMPTS + " INTEGER DEFAULT 0, " +
                COL_TIER + " INTEGER DEFAULT 1, " +
                COL_WRONG_STREAK + " INTEGER DEFAULT 0)";
        db.execSQL(createTable);

        String createTopologyTable = "CREATE TABLE " + TABLE_TOPOLOGY + " (" +
                COL_SCENARIO_ID + " INTEGER PRIMARY KEY, " +
                COL_COMPLETED + " INTEGER DEFAULT 1, " +
                COL_COMPLETED_AT + " INTEGER DEFAULT 0)";
        db.execSQL(createTopologyTable);

        // Initialize single record for local user session
        ContentValues values = new ContentValues();
        values.put(COL_STREAK, 0);
        values.put(COL_ATTEMPTS, 0);
        values.put(COL_CORRECT, 0);
        values.put(COL_TOTAL_TIME, 0);
        values.put(COL_TIMED_ATTEMPTS, 0);
        values.put(COL_TIER, 1);
        values.put(COL_WRONG_STREAK, 0);
        db.insert(TABLE_PROGRESS, null, values);
    }

    @Override
    public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
        if (oldVersion < 2) {
            // Non-destructive migration: preserve existing user streak & accuracy
            db.execSQL("ALTER TABLE " + TABLE_PROGRESS + " ADD COLUMN " + COL_TOTAL_TIME + " INTEGER DEFAULT 0");
            db.execSQL("ALTER TABLE " + TABLE_PROGRESS + " ADD COLUMN " + COL_TIMED_ATTEMPTS + " INTEGER DEFAULT 0");
            db.execSQL("CREATE TABLE IF NOT EXISTS " + TABLE_TOPOLOGY + " (" +
                    COL_SCENARIO_ID + " INTEGER PRIMARY KEY, " +
                    COL_COMPLETED + " INTEGER DEFAULT 1, " +
                    COL_COMPLETED_AT + " INTEGER DEFAULT 0)");
        }
        if (oldVersion < 3) {
            // Store the tier explicitly so one mistake no longer drops a learner straight to Tier 1.
            db.execSQL("ALTER TABLE " + TABLE_PROGRESS + " ADD COLUMN " + COL_TIER + " INTEGER DEFAULT 1");
            db.execSQL("ALTER TABLE " + TABLE_PROGRESS + " ADD COLUMN " + COL_WRONG_STREAK + " INTEGER DEFAULT 0");
            // Preserve each existing learner's tier using the previous streak thresholds.
            db.execSQL("UPDATE " + TABLE_PROGRESS + " SET " + COL_TIER + " = CASE"
                    + " WHEN " + COL_STREAK + " >= 15 THEN 5"
                    + " WHEN " + COL_STREAK + " >= 10 THEN 4"
                    + " WHEN " + COL_STREAK + " >= 6 THEN 3"
                    + " WHEN " + COL_STREAK + " >= 3 THEN 2"
                    + " ELSE 1 END");
        }
    }

    public void updateProgress(boolean isCorrect) {
        updateProgress(isCorrect, 0);
    }

    private void ensureUserRowExists(SQLiteDatabase db) {
        Cursor c = db.rawQuery("SELECT 1 FROM " + TABLE_PROGRESS + " WHERE " + COL_ID + " = 1", null);
        boolean exists = c.moveToFirst();
        c.close();
        if (!exists) {
            ContentValues values = new ContentValues();
            values.put(COL_ID, 1);
            values.put(COL_STREAK, 0);
            values.put(COL_ATTEMPTS, 0);
            values.put(COL_CORRECT, 0);
            values.put(COL_TOTAL_TIME, 0);
            values.put(COL_TIMED_ATTEMPTS, 0);
            values.put(COL_TIER, 1);
            values.put(COL_WRONG_STREAK, 0);
            db.insertWithOnConflict(TABLE_PROGRESS, null, values, SQLiteDatabase.CONFLICT_IGNORE);
        }
    }

    public void updateProgress(boolean isCorrect, int elapsedSeconds) {
        SQLiteDatabase db = this.getWritableDatabase();
        ensureUserRowExists(db);
        Cursor cursor = db.rawQuery("SELECT * FROM " + TABLE_PROGRESS + " WHERE " + COL_ID + " = 1", null);

        if (cursor.moveToFirst()) {
            int streak = cursor.getInt(cursor.getColumnIndexOrThrow(COL_STREAK));
            int attempts = cursor.getInt(cursor.getColumnIndexOrThrow(COL_ATTEMPTS));
            int correct = cursor.getInt(cursor.getColumnIndexOrThrow(COL_CORRECT));
            int totalTime = cursor.getInt(cursor.getColumnIndexOrThrow(COL_TOTAL_TIME));
            int timedAttempts = cursor.getInt(cursor.getColumnIndexOrThrow(COL_TIMED_ATTEMPTS));
            int tier = cursor.getInt(cursor.getColumnIndexOrThrow(COL_TIER));
            int wrongStreak = cursor.getInt(cursor.getColumnIndexOrThrow(COL_WRONG_STREAK));

            int[] next = SubnetEngine.applyAdaptiveOutcome(tier, streak, wrongStreak, isCorrect);

            ContentValues values = new ContentValues();
            values.put(COL_ATTEMPTS, attempts + 1);
            values.put(COL_TIER, next[0]);
            values.put(COL_STREAK, next[1]);
            values.put(COL_WRONG_STREAK, next[2]);
            if (isCorrect) {
                values.put(COL_CORRECT, correct + 1);
            }

            if (elapsedSeconds > 0) {
                values.put(COL_TOTAL_TIME, totalTime + elapsedSeconds);
                values.put(COL_TIMED_ATTEMPTS, timedAttempts + 1);
            }

            db.update(TABLE_PROGRESS, values, COL_ID + "=?", new String[]{"1"});
        }
        cursor.close();
    }

    public void resetStreak() {
        SQLiteDatabase db = this.getWritableDatabase();
        ensureUserRowExists(db);
        ContentValues values = new ContentValues();
        values.put(COL_STREAK, 0);
        db.update(TABLE_PROGRESS, values, COL_ID + "=?", new String[]{"1"});
    }

    public int getCurrentTier() {
        return readIntColumn(COL_TIER, 1);
    }

    public int getWrongStreak() {
        return readIntColumn(COL_WRONG_STREAK, 0);
    }

    private int readIntColumn(String column, int fallback) {
        int value = fallback;
        SQLiteDatabase db = this.getReadableDatabase();
        Cursor cursor = db.rawQuery("SELECT " + column + " FROM " + TABLE_PROGRESS + " WHERE " + COL_ID + " = 1", null);
        if (cursor.moveToFirst()) {
            value = cursor.getInt(0);
        }
        cursor.close();
        return value;
    }

    public int getCorrectStreak() {
        int streak = 0;
        SQLiteDatabase db = this.getReadableDatabase();
        Cursor cursor = db.rawQuery("SELECT " + COL_STREAK + " FROM " + TABLE_PROGRESS + " WHERE " + COL_ID + " = 1", null);
        if (cursor.moveToFirst()) {
            streak = cursor.getInt(cursor.getColumnIndexOrThrow(COL_STREAK));
        }
        cursor.close();
        return streak;
    }

    /**
     * Returns average drill completion time in seconds, or -1 if no timed drills logged yet.
     */
    public int getAverageDrillSeconds() {
        int avg = -1;
        SQLiteDatabase db = this.getReadableDatabase();
        Cursor cursor = db.rawQuery(
                "SELECT " + COL_TOTAL_TIME + ", " + COL_TIMED_ATTEMPTS +
                        " FROM " + TABLE_PROGRESS + " WHERE " + COL_ID + " = 1", null);
        if (cursor.moveToFirst()) {
            int totalTime = cursor.getInt(0);
            int timedAttempts = cursor.getInt(1);
            if (timedAttempts > 0) {
                avg = Math.round((float) totalTime / timedAttempts);
            }
        }
        cursor.close();
        return avg;
    }

    public void recordTopologyCompletion(int scenarioId) {
        SQLiteDatabase db = this.getWritableDatabase();
        ContentValues values = new ContentValues();
        values.put(COL_SCENARIO_ID, scenarioId);
        values.put(COL_COMPLETED, 1);
        values.put(COL_COMPLETED_AT, System.currentTimeMillis());
        db.insertWithOnConflict(TABLE_TOPOLOGY, null, values, SQLiteDatabase.CONFLICT_REPLACE);
    }

    public boolean isTopologyScenarioCompleted(int scenarioId) {
        boolean completed = false;
        SQLiteDatabase db = this.getReadableDatabase();
        Cursor cursor = db.rawQuery(
                "SELECT " + COL_COMPLETED + " FROM " + TABLE_TOPOLOGY +
                        " WHERE " + COL_SCENARIO_ID + " = ?",
                new String[]{String.valueOf(scenarioId)});
        if (cursor.moveToFirst()) {
            completed = cursor.getInt(0) == 1;
        }
        cursor.close();
        return completed;
    }

    public int getCompletedTopologyCount() {
        int count = 0;
        SQLiteDatabase db = this.getReadableDatabase();
        Cursor cursor = db.rawQuery(
                "SELECT COUNT(*) FROM " + TABLE_TOPOLOGY + " WHERE " + COL_COMPLETED + " = 1", null);
        if (cursor.moveToFirst()) {
            count = cursor.getInt(0);
        }
        cursor.close();
        return count;
    }
}
