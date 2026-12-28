package com.consentwise.app.updates;

import android.content.*;

import androidx.annotation.NonNull;
import androidx.work.*;

import com.consentwise.app.database.AppDatabase;
import com.consentwise.app.evidence.Intelligence;
import com.consentwise.app.manifest.ManifestIndex;
import com.consentwise.app.repository.LiveScanRepository;
import com.consentwise.app.scanner.DeviceScanner;

import java.util.concurrent.*;

public class UpdateWorker extends Worker {
    public UpdateWorker(@NonNull Context c, @NonNull WorkerParameters p) {
        super(c, p);
    }

    public static void schedule(Context c, boolean enabled) {
        var manager = WorkManager.getInstance(c);
        c.getSharedPreferences("monitor", 0).edit().putBoolean("background", enabled).apply();
        if (enabled) {
            var work =
                    new PeriodicWorkRequest.Builder(UpdateWorker.class, 12, TimeUnit.HOURS)
                            .setConstraints(
                                    new Constraints.Builder()
                                            .setRequiresBatteryNotLow(true)
                                            .build())
                            .build();
            manager.enqueueUniquePeriodicWork(
                    "manifest-sync", ExistingPeriodicWorkPolicy.KEEP, work);
        } else manager.cancelUniqueWork("manifest-sync");
    }

    /** Recompute both directions and exposure for the last selected app when its sample changes. */
    public static boolean refreshGraph(Context c, java.util.Set<String> changes) {
        if (changes.isEmpty()) return false;
        var scanner = new DeviceScanner(c, msg -> {});
        var repo = new LiveScanRepository(c, scanner, new Intelligence(c, scanner));
        var rows = repo.history();
        if (rows.isEmpty()) return false;
        scanner.focus = rows.get(0).scope.replaceFirst("^.* / ", "");
        try {
            repo.runDemoOrLiveScan(false);
            return true;
        } catch (IllegalStateException removed) {
            return false;
        }
    }

    @NonNull
    public Result doWork() {
        var c = getApplicationContext();
        var future =
                AppDatabase.DATABASE_EXECUTOR.submit(
                        () -> {
                            if (isStopped()
                                    || !c.getSharedPreferences("monitor", 0)
                                            .getBoolean("background", false)) return;
                            var changes = new ManifestIndex(c).sync(this::isStopped, x -> {}, null);
                            if (!isStopped()) refreshGraph(c, changes);
                        });
        try {
            future.get();
            return Result.success();
        } catch (InterruptedException e) {
            future.cancel(true);
            Thread.currentThread().interrupt();
            return Result.retry();
        } catch (ExecutionException e) {
            return getRunAttemptCount() < 3 ? Result.retry() : Result.failure();
        }
    }
}
