package com.consentwise.app.ui;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.ProgressBar;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.consentwise.app.R;
import com.consentwise.app.model.ScanRecord;
import com.consentwise.app.viewmodel.PrivacyViewModel;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

public class DashboardFragment extends Fragment {

    private PrivacyViewModel viewModel;
    private AppListAdapter adapter;
    private String filter = "";

    private void showInventory() {
        var apps = viewModel.inventory.getValue();
        if (apps == null) return;
        var result = new java.util.ArrayList<com.consentwise.app.model.AppInfo>();
        for (var app : apps)
            if ((app.getLabel() + " " + app.getPackageName())
                    .toLowerCase(Locale.ROOT)
                    .contains(filter)) result.add(app);
        var scan = viewModel.getCurrentScan().getValue();
        adapter.submitData(
                result, scan == null ? java.util.Collections.emptyList() : scan.getAssessments());
    }

    @Nullable
    @Override
    public View onCreateView(
            @NonNull LayoutInflater inflater,
            @Nullable ViewGroup container,
            @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_dashboard, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        viewModel = new ViewModelProvider(requireActivity()).get(PrivacyViewModel.class);

        view.findViewById(R.id.reports)
                .setOnClickListener(v -> DeviceReports.menu(requireActivity()));
        Button btnScan = view.findViewById(R.id.btn_run_scan);
        ProgressBar progress = view.findViewById(R.id.progress_scan);
        TextView tvStatus = view.findViewById(R.id.tv_scan_status);
        TextView tvCoverage = view.findViewById(R.id.tv_scan_coverage);
        TextView tvScopeTime = view.findViewById(R.id.tv_scan_scope_time);
        RecyclerView rvApps = view.findViewById(R.id.rv_apps);

        adapter =
                new AppListAdapter(
                        app -> {
                            if (viewModel.getUiState().getValue()
                                    == PrivacyViewModel.UiState.PENDING) return;
                            viewModel.scan(app.getPackageName());
                            if (getActivity() instanceof MainActivity) {
                                ((MainActivity) getActivity()).navigateToTab(R.id.nav_details);
                            }
                        });
        rvApps.setLayoutManager(new LinearLayoutManager(requireContext()));
        rvApps.setAdapter(adapter);

        btnScan.setOnClickListener(
                v -> {
                    if (viewModel.getUiState().getValue() == PrivacyViewModel.UiState.PENDING)
                        viewModel.cancel();
                    else viewModel.refresh(false);
                });
        android.widget.EditText search = view.findViewById(R.id.search);
        search.addTextChangedListener(
                new android.text.TextWatcher() {
                    public void beforeTextChanged(CharSequence s, int a, int b, int c) {}

                    public void onTextChanged(CharSequence s, int a, int b, int c) {
                        filter = s.toString().trim().toLowerCase(Locale.ROOT);
                        showInventory();
                    }

                    public void afterTextChanged(android.text.Editable s) {}
                });
        viewModel.inventory.observe(getViewLifecycleOwner(), apps -> showInventory());
        viewModel.progress.observe(
                getViewLifecycleOwner(),
                msg -> {
                    if (viewModel.getUiState().getValue() == PrivacyViewModel.UiState.PENDING)
                        tvStatus.setText(msg);
                });

        viewModel
                .getUiState()
                .observe(
                        getViewLifecycleOwner(),
                        state -> {
                            if (state == PrivacyViewModel.UiState.PENDING) {
                                progress.setVisibility(View.VISIBLE);
                                btnScan.setText("Cancel");
                                tvStatus.setText("Scanning…");
                            } else if (state == PrivacyViewModel.UiState.ERROR) {
                                progress.setVisibility(View.GONE);
                                btnScan.setText("Refresh apps");
                                var last = viewModel.getCurrentScan().getValue();
                                tvStatus.setText(
                                        last == null
                                                ? "Choose an app below"
                                                : "Selected scan · "
                                                        + last.getScanRecord()
                                                                .getCompletionStatus());
                                tvStatus.setText("Status: ERROR");
                            } else {
                                progress.setVisibility(View.GONE);
                                btnScan.setText("Refresh apps");
                                var last = viewModel.getCurrentScan().getValue();
                                tvStatus.setText(
                                        last == null
                                                ? "Choose an app below"
                                                : "Selected scan · "
                                                        + last.getScanRecord()
                                                                .getCompletionStatus());
                            }
                        });

        viewModel
                .getErrorMessage()
                .observe(
                        getViewLifecycleOwner(),
                        msg -> {
                            if (msg != null && !msg.isEmpty()) {
                                tvStatus.setText("Error: " + msg);
                            }
                        });

        viewModel
                .getCurrentScan()
                .observe(
                        getViewLifecycleOwner(),
                        scanResult -> {
                            if (scanResult == null) {
                                tvCoverage.setText("");
                                tvScopeTime.setText("");
                                return;
                            }
                            ScanRecord r = scanResult.getScanRecord();
                            tvStatus.setText(
                                    "Status: "
                                            + r.getCompletionStatus()
                                            + (r.isSyntheticDemo() ? " (MOCK DEMO)" : ""));
                            tvCoverage.setText(
                                    String.format(
                                            Locale.US,
                                            "Resolved / Eligible pairs: %d / %d (%.1f%%)",
                                            r.getResolvedPairs(),
                                            r.getEligiblePairs(),
                                            r.getCoveragePercent()));

                            String formattedTime =
                                    new SimpleDateFormat("MMM dd, HH:mm:ss", Locale.US)
                                            .format(new Date(r.getTimestamp()));
                            tvScopeTime.setText(
                                    "Scope: "
                                            + r.getScope()
                                            + " | API "
                                            + r.getAndroidApi()
                                            + " | Updated: "
                                            + formattedTime);
                            if (r.getEligiblePairs() == 0)
                                tvCoverage.setText("Coverage unavailable · no other apps");
                        });
    }
}
