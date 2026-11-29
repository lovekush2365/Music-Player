package com.example.musicplayer2;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

import java.util.ArrayList;
import java.util.List;

public class DBHelper extends SQLiteOpenHelper {

    // Database Name & Version
    private static final String DATABASE_NAME = "MyDatabase.db";
    private static final int DATABASE_VERSION = 1;

    // Table Name
    public static final String TABLE_NAME = "recent_played";

    // Columns
    public static final String NAME = "name";

    public static final String COUNT = "count";
    public static final String TIMESTAMP = "time";

    // Constructor
    public DBHelper(Context context) {
        super(context, DATABASE_NAME, null, DATABASE_VERSION);
    }

    // Create Table
    @Override
    public void onCreate(SQLiteDatabase db) {
        String CREATE_TABLE = "CREATE TABLE " + TABLE_NAME + "("
                + NAME + " TEXT NOT NULL UNIQUE, "
                + COUNT + " INTEGER , "
                + TIMESTAMP + " INTEGER)";
        db.execSQL(CREATE_TABLE);
    }

    // Upgrade Database
    @Override
    public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
        db.execSQL("DROP TABLE IF EXISTS " + TABLE_NAME);
        onCreate(db);
    }

    public List<RecentModel> fetchRecents() {
        SQLiteDatabase db = this.getReadableDatabase();
        Cursor cursor =  db.rawQuery("SELECT * FROM " + TABLE_NAME, null);;

        List<RecentModel> list = new ArrayList<>();
        if (cursor.moveToFirst()) {
            do {
                String name = cursor.getString(cursor.getColumnIndexOrThrow(NAME));
                int count = cursor.getInt(cursor.getColumnIndexOrThrow(COUNT));
                int time = cursor.getInt(cursor.getColumnIndexOrThrow(TIMESTAMP));
                list.add(new RecentModel(name, count, time));
            } while (cursor.moveToNext());
        }
        cursor.close();
        return list;
    }

    public void upsertUser(String name) {  // name is audi path
        SQLiteDatabase db = this.getWritableDatabase();
        // Check if exists
        Cursor cursor = db.rawQuery("SELECT * FROM " + TABLE_NAME + " WHERE " + NAME + " = ?", new String[]{name});
        if (cursor.getCount() > 0) incrementCount(name); // Update
        else insertUser(name); // Insert
        cursor.close();
    }


    // Insert Method
    public boolean insertUser(String name) {
        SQLiteDatabase db = this.getWritableDatabase();

        ContentValues values = new ContentValues();
        values.put(NAME, name);
        values.put(COUNT, 1);
        values.put(TIMESTAMP, System.currentTimeMillis());

        long result = db.insert(TABLE_NAME, null, values);

        return result != -1; // true if success
    }

    public boolean incrementCount(String name) {
        SQLiteDatabase db = this.getWritableDatabase();

        int timestamp = (int) System.currentTimeMillis();

        String query = "UPDATE " + TABLE_NAME + " SET count = count + 1, time = " + timestamp + " WHERE " + NAME + " = ?";

        db.execSQL(query, new Object[]{name});

        return true; // SQLite execSQL doesn't return affected rows
    }

    // Inside your Database Helper class
    public boolean deleteRecord(String recordId) {
        SQLiteDatabase db = this.getWritableDatabase();
        int deletedRows = db.delete(TABLE_NAME, "name = ?", new String[]{recordId});
        db.close();
        return deletedRows > 0;
    }



    public void deleteAllRows() {
        SQLiteDatabase db = this.getWritableDatabase();
        // TABLE_NAME is the name of your table
        db.delete(TABLE_NAME, null, null);
        db.close();
    }
}