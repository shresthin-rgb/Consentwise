package com.consentwise.app.database;

import androidx.annotation.NonNull;
import androidx.room.*;

@Entity(tableName = "manifests")
public class ManifestRow {
    @PrimaryKey @NonNull public String pkg = "";
    public String label, stamp, status, body, baseline;
    public long checked, version, updated;

    public boolean current(long code, long time) {
        return version == code && updated == time && body != null;
    }
}
