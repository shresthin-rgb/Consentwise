package com.consentwise.app.viewmodel;

import android.app.Application;

import androidx.annotation.NonNull;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.consentwise.app.database.AppDatabase;
import com.consentwise.app.evidence.Intelligence;
import com.consentwise.app.model.AppInfo;
import com.consentwise.app.model.ScanResult;
import com.consentwise.app.repository.HistoryComparator;
import com.consentwise.app.repository.LiveScanRepository;
import com.consentwise.app.scanner.DeviceScanner;

import java.util.Collections;
import java.util.List;

/**
 * Coordinates background repository execution and exposes LiveData states (PENDING, PARTIAL,
 * COMPLETE, UNAVAILABLE, ERROR) to the 4 UI screens.
 */
public class PrivacyViewModel extends AndroidViewModel {

    public enum UiState {
        IDLE,
        PENDING,
        READY,
        ERROR
    }

    private final LiveScanRepository repository;
    private final MutableLiveData<UiState> uiState = new MutableLiveData<>(UiState.IDLE);
    private final MutableLiveData<ScanResult> currentScan = new MutableLiveData<>();
    private final MutableLiveData<ScanResult> previousScan = new MutableLiveData<>();
    private final MutableLiveData<String> selectedPackage = new MutableLiveData<>();
    private final MutableLiveData<String> errorMessage = new MutableLiveData<>();
    private final MutableLiveData<List<HistoryComparator.HistoryChange>> historyChanges =
            new MutableLiveData<>(Collections.emptyList());

    private final DeviceScanner scanner;
    public final MutableLiveData<List<AppInfo>> inventory = new MutableLiveData<>();
    public final MutableLiveData<String> progress = new MutableLiveData<>();
    private final android.os.Handler ui = new android.os.Handler(android.os.Looper.getMainLooper());

    public PrivacyViewModel(@NonNull Application application) {
        super(application);
        scanner = new DeviceScanner(application, progress::postValue);
        repository =
                new LiveScanRepository(
                        application, scanner, new Intelligence(application, scanner));
        refresh(true);
    }

    public LiveData<UiState> getUiState() {
        return uiState;
    }

    public LiveData<ScanResult> getCurrentScan() {
        return currentScan;
    }

    public LiveData<ScanResult> getPreviousScan() {
        return previousScan;
    }

    public LiveData<String> getSelectedPackage() {
        return selectedPackage;
    }

    public LiveData<String> getErrorMessage() {
        return errorMessage;
    }

    public LiveData<List<HistoryComparator.HistoryChange>> getHistoryChanges() {
        return historyChanges;
    }

    private boolean recheck;

    public void onPackageChange() {
        if (uiState.getValue() == UiState.PENDING) {
            recheck = true;
            return;
        }
        refresh(true);
    }

    private void finished() {
        uiState.setValue(UiState.READY);
        if (recheck) {
            recheck = false;
            refresh(true);
        }
    }

    public void refresh(boolean restore) {
        if (uiState.getValue() == UiState.PENDING) return;
        uiState.setValue(UiState.PENDING);
        errorMessage.setValue(null);
        scanner.cancelled = false;
        progress.setValue("Loading available apps…");
        AppDatabase.DATABASE_EXECUTOR.execute(
                () -> {
                    try {
                        var apps = scanner.scanInstalledApps();
                        inventory.postValue(apps);
                        var changes =
                                new com.consentwise.app.manifest.ManifestIndex(getApplication())
                                        .sync(() -> scanner.cancelled, progress::postValue, null);
                        boolean recomputed =
                                !scanner.cancelled
                                        && com.consentwise.app.updates.UpdateWorker.refreshGraph(
                                                getApplication(), changes);
                        history.postValue(repository.history());
                        var saved =
                                (restore || recomputed)
                                        ? repository.getSavedScans()
                                        : Collections.<ScanResult>emptyList();
                        ui.post(
                                () -> {
                                    if (!saved.isEmpty()) publish(saved);
                                    inventory.setValue(apps);
                                    finished();
                                });
                    } catch (Exception e) {
                        fail(e);
                    }
                });
    }

    private void fail(Exception e) {
        ui.post(
                () -> {
                    uiState.setValue(UiState.ERROR);
                    errorMessage.setValue(
                            "Could not finish · "
                                    + e.getClass().getSimpleName()
                                    + ". Refresh and retry.");
                });
    }

    private void publish(List<ScanResult> saved) {
        ScanResult now = saved.get(0), prev = saved.size() > 1 ? saved.get(1) : null;
        selectedPackage.setValue(now.getScanRecord().getScope().replaceFirst("^.* / ", ""));
        previousScan.setValue(prev);
        currentScan.setValue(now);
        historyChanges.setValue(HistoryComparator.compare(prev, now));
    }

    public final MutableLiveData<List<com.consentwise.app.database.ScanEntity>> history =
            new MutableLiveData<>(Collections.emptyList());

    public void openSnapshot(String id) {
        if (uiState.getValue() == UiState.PENDING) return;
        uiState.setValue(UiState.PENDING);
        AppDatabase.DATABASE_EXECUTOR.execute(
                () -> {
                    try {
                        var saved = repository.load(id);
                        ui.post(
                                () -> {
                                    if (!saved.isEmpty()) publish(saved);
                                    inventory.setValue(inventory.getValue());
                                    finished();
                                });
                    } catch (Exception e) {
                        fail(e);
                    }
                });
    }

    public void erase() {
        if (uiState.getValue() == UiState.PENDING) return;
        uiState.setValue(UiState.PENDING);
        AppDatabase.DATABASE_EXECUTOR.execute(
                () -> {
                    try {
                        AppDatabase.getInstance(getApplication()).clearAllTables();
                        ui.post(
                                () -> {
                                    currentScan.setValue(null);
                                    previousScan.setValue(null);
                                    selectedPackage.setValue(null);
                                    historyChanges.setValue(Collections.emptyList());
                                    history.setValue(Collections.emptyList());
                                    inventory.setValue(inventory.getValue());
                                    finished();
                                });
                    } catch (Exception e) {
                        fail(e);
                    }
                });
    }

    public void cancel() {
        scanner.cancelled = true;
    }

    public void scan(String pkg) {
        if (pkg == null || uiState.getValue() == UiState.PENDING) return;
        scanner.focus = pkg;
        scanner.cancelled = false;
        errorMessage.setValue(null);
        uiState.setValue(UiState.PENDING);
        progress.setValue("Checking " + pkg + "…");
        AppDatabase.DATABASE_EXECUTOR.execute(
                () -> {
                    try {
                        new com.consentwise.app.manifest.ManifestIndex(getApplication())
                                .sync(() -> scanner.cancelled, progress::postValue, null);
                        var result = repository.runDemoOrLiveScan(false);
                        var saved = repository.load(result.getScanRecord().getId());
                        history.postValue(repository.history());
                        ui.post(
                                () -> {
                                    publish(saved);
                                    inventory.setValue(result.getApps());
                                    finished();
                                });
                    } catch (Exception e) {
                        fail(e);
                    }
                });
    }
}
