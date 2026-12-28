package com.consentwise.app.database;

import androidx.room.*;

import java.util.List;

@Dao
public interface ManifestDao {
    @Query("SELECT * FROM manifests WHERE pkg=:pkg")
    ManifestRow get(String pkg);

    @Query("SELECT pkg FROM manifests")
    List<String> names();

    @Query("SELECT * FROM manifests ORDER BY label COLLATE NOCASE")
    List<ManifestRow> all();

    @Query("SELECT * FROM manifest_changes ORDER BY id DESC LIMIT 200")
    List<UpdateRow> changes();

    @Query("DELETE FROM manifests WHERE pkg=:pkg")
    void remove(String pkg);

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    void save(ManifestRow row);

    @Insert
    void log(UpdateRow row);

    @Query(
            "DELETE FROM manifest_changes WHERE id NOT IN (SELECT id FROM manifest_changes ORDER BY"
                + " id DESC LIMIT 200)")
    void trim();
}
