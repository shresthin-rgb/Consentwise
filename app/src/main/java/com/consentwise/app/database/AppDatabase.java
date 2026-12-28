package com.consentwise.app.database;

import android.content.Context;

import androidx.room.Database;
import androidx.room.Room;
import androidx.room.RoomDatabase;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Local SQLite database powered by Room. Destructive migration is intentionally disabled to
 * preserve actual scan history.
 */
@Database(
        entities = {
            ScanEntity.class,
            ApplicationEntity.class,
            PermissionEntity.class,
            VisibilityCheckEntity.class,
            EvidenceEntity.class,
            AssessmentEntity.class,
            ManifestRow.class,
            UpdateRow.class
        },
        version = 2,
        exportSchema = false)
public abstract class AppDatabase extends RoomDatabase {

    private static volatile AppDatabase INSTANCE;
    public static final ExecutorService DATABASE_EXECUTOR = Executors.newSingleThreadExecutor();

    public abstract ManifestDao manifests();

    public static final androidx.room.migration.Migration UPGRADE =
            new androidx.room.migration.Migration(1, 2) {
                @Override
                public void migrate(androidx.sqlite.db.SupportSQLiteDatabase db) {
                    db.execSQL(
                            "CREATE TABLE manifests (pkg TEXT NOT NULL PRIMARY KEY, label TEXT,"
                                + " stamp TEXT, status TEXT, body TEXT, baseline TEXT, checked"
                                + " INTEGER NOT NULL, version INTEGER NOT NULL, updated INTEGER NOT"
                                + " NULL)");
                    db.execSQL(
                            "CREATE TABLE manifest_changes (id INTEGER PRIMARY KEY AUTOINCREMENT"
                                + " NOT NULL, occurred INTEGER NOT NULL, pkg TEXT, summary TEXT,"
                                + " details TEXT)");
                }
            };

    public abstract ConsentWiseDao consentWiseDao();

    public static AppDatabase getInstance(Context context) {
        if (INSTANCE == null) {
            synchronized (AppDatabase.class) {
                if (INSTANCE == null) {
                    INSTANCE =
                            Room.databaseBuilder(
                                            context.getApplicationContext(),
                                            AppDatabase.class,
                                            "consentwise_local.db")
                                    .addMigrations(UPGRADE)
                                    .build();
                }
            }
        }
        return INSTANCE;
    }
}
