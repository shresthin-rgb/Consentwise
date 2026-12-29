package com.consentwise.app.ui;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.consentwise.app.R;
import com.consentwise.app.assessment.Exposure;
import com.consentwise.app.model.AppInfo;
import com.consentwise.app.model.AssessmentResult;
import com.consentwise.app.model.PermissionInfo;
import com.consentwise.app.model.ScanResult;
import com.consentwise.app.viewmodel.PrivacyViewModel;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class AppDetailsFragment extends Fragment {

    private PrivacyViewModel viewModel;
    private PermissionListAdapter adapter;

    @Nullable
    @Override
    public View onCreateView(
            @NonNull LayoutInflater inflater,
            @Nullable ViewGroup container,
            @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_app_details, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        viewModel = new ViewModelProvider(requireActivity()).get(PrivacyViewModel.class);

        TextView tvTitle = view.findViewById(R.id.tv_detail_title);
        TextView tvMeta = view.findViewById(R.id.tv_detail_meta);
        TextView tvCounts = view.findViewById(R.id.tv_detail_counts);
        TextView tvExposure = view.findViewById(R.id.tv_detail_exposure);
        TextView tvCaveats = view.findViewById(R.id.tv_detail_caveats);
        RecyclerView rvPerms = view.findViewById(R.id.rv_permissions);

        adapter = new PermissionListAdapter();
        rvPerms.setLayoutManager(new LinearLayoutManager(requireContext()));
        rvPerms.setAdapter(adapter);

        viewModel
                .getUiState()
                .observe(
                        getViewLifecycleOwner(),
                        state -> {
                            boolean pending = state == PrivacyViewModel.UiState.PENDING;
                            tvCounts.setOnClickListener(pending ? v -> viewModel.cancel() : null);
                            if (pending || state == PrivacyViewModel.UiState.ERROR) {
                                tvTitle.setText(pending ? "Scanning…" : "Scan unavailable");
                                tvCounts.setText(
                                        pending
                                                ? "Tap here to cancel"
                                                : "Refresh the app list and retry.");
                                tvMeta.setText("");
                                tvExposure.setText("");
                                tvCaveats.setText("");
                                adapter.submitData(new ArrayList<>());
                            } else {
                                render(
                                        viewModel.getCurrentScan().getValue(),
                                        viewModel.getSelectedPackage().getValue(),
                                        tvTitle,
                                        tvMeta,
                                        tvCounts,
                                        tvExposure,
                                        tvCaveats);
                            }
                        });
        viewModel.progress.observe(
                getViewLifecycleOwner(),
                msg -> {
                    if (viewModel.getUiState().getValue() == PrivacyViewModel.UiState.PENDING)
                        tvTitle.setText(msg);
                });
    }

    private void render(
            ScanResult scan,
            String pkg,
            TextView tvTitle,
            TextView tvMeta,
            TextView tvCounts,
            TextView tvExposure,
            TextView tvCaveats) {
        if (scan == null || pkg == null) {
            tvTitle.setText("Select an app on Dashboard");
            tvMeta.setText("");
            tvCounts.setText("");
            tvCaveats.setText("");
            adapter.submitData(new ArrayList<>());
            tvExposure.setText("Unavailable");
            return;
        }

        AppInfo selectedApp = null;
        for (AppInfo a : scan.getApps()) {
            if (a.getPackageName().equals(pkg)) {
                selectedApp = a;
                break;
            }
        }
        if (selectedApp == null) {
            tvTitle.setText(pkg);
            return;
        }

        tvTitle.setText(
                selectedApp.getLabel() + " · " + scan.getScanRecord().getCompletionStatus());
        tvMeta.setText(
                selectedApp.getPackageName()
                        + " | v"
                        + selectedApp.getVersionCode()
                        + " | "
                        + selectedApp.getCategory());

        int out = scan.getGraphResult() != null ? scan.getGraphResult().getOutDegree(pkg) : 0;
        int in = scan.getGraphResult() != null ? scan.getGraphResult().getInDegree(pkg) : 0;
        tvCounts.setText(
                String.format(
                        Locale.US, "Confirmed outgoing: %d   |   Confirmed incoming: %d", out, in));

        AssessmentResult assessment = null;
        for (AssessmentResult ar : scan.getAssessments()) {
            if (ar.getSourcePackage().equals(pkg)) {
                assessment = ar;
                break;
            }
        }
        if (assessment != null) {
            boolean current = Exposure.VERSION.equals(assessment.getRulesVersion());
            tvExposure.setText(
                    (current ? "Outgoing visibility: " : "Legacy weighted score: ")
                            + (assessment.getScore() == null
                                    ? "Unavailable"
                                    : Exposure.percent(assessment.getScore()))
                            + "\n"
                            + assessment.getEvidenceSummary());
            tvCaveats.setText("Caveats: " + assessment.getCaveats());
        } else {
            tvExposure.setText("Visibility unavailable");
            tvCaveats.setText("Caveats: No assessment recorded yet.");
        }

        List<PermissionInfo> filtered = new ArrayList<>();
        for (PermissionInfo p : scan.getPermissions()) {
            if (p.getPackageName().equals(pkg)) filtered.add(p);
        }
        adapter.submitData(filtered);
        if (filtered.isEmpty())
            tvCaveats.append(
                    " · "
                            + ("CANCELLED".equals(scan.getScanRecord().getCompletionStatus())
                                    ? "Permission check incomplete"
                                    : "No listed permissions"));
    }
}
