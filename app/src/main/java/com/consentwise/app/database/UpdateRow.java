package com.consentwise.app.database;

import androidx.room.*;

@Entity(tableName = "manifest_changes")
public class UpdateRow {
    @PrimaryKey(autoGenerate = true)
    public long id;

    public long occurred;
    public String pkg, summary, details;
}
