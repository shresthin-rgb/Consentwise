package com.consentwise.app.ui;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.consentwise.app.R;
import com.consentwise.app.model.ScanResult;
import com.consentwise.app.viewmodel.PrivacyViewModel;

public class HistoryFragment extends Fragment {

    private PrivacyViewModel viewModel;
    private HistoryChangeAdapter adapter;

    @Nullable
    @Override
    public View onCreateView(
            @NonNull LayoutInflater inflater,
            @Nullable ViewGroup container,
            @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_history, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        viewModel = new ViewModelProvider(requireActivity()).get(PrivacyViewModel.class);

        TextView tvSummary = view.findViewById(R.id.tv_history_summary);
        TextView tvEmpty = view.findViewById(R.id.tv_history_empty);
        Button btnCompareDemo = view.findViewById(R.id.btn_trigger_second_scan);
        RecyclerView rvChanges = view.findViewById(R.id.rv_history_changes);

        view.findViewById(R.id.manifest_log)
                .setOnClickListener(v -> DeviceReports.show(requireActivity(), true));
        view.findViewById(R.id.erase_local)
                .setOnClickListener(
                        v ->
                                new androidx.appcompat.app.AlertDialog.Builder(requireContext())
                                        .setTitle("Clear local data?")
                                        .setMessage(
                                                "This deletes saved scans, app reports and the"
                                                        + " change log. Future checks rebuild the"
                                                        + " app list.")
                                        .setNegativeButton("Cancel", null)
                                        .setPositiveButton("Clear", (d, i) -> viewModel.erase())
                                        .show());
        Button clear = view.findViewById(R.id.erase_local);
        clear.setTextColor(0xffffa599);
        clear.setBackgroundTintList(android.content.res.ColorStateList.valueOf(0xff352421));
        adapter = new HistoryChangeAdapter();
        rvChanges.setLayoutManager(new LinearLayoutManager(requireContext()));
        rvChanges.setAdapter(adapter);

        view.findViewById(R.id.saved_scans)
                .setOnClickListener(
                        v -> {
                            var history = viewModel.history.getValue();
                            if (history == null || history.isEmpty()) return;
                            String[] labels = new String[history.size()];
                            for (int i = 0; i < labels.length; i++) {
                                var row = history.get(i);
                                String id = row.scope.replaceFirst("^.* / ", "");
                                labels[i] =
                                        Ui.label(viewModel.inventory.getValue(), id)
                                                + " · "
                                                + Ui.status(row.completionStatus)
                                                + "\n"
                                                + Ui.time(row.timestamp);
                            }
                            new androidx.appcompat.app.AlertDialog.Builder(requireContext())
                                    .setTitle("Saved scans")
                                    .setItems(
                                            labels,
                                            (dialog, i) ->
                                                    viewModel.openSnapshot(history.get(i).scanId))
                                    .setNegativeButton("Close", null)
                                    .show();
                        });
        viewModel.history.observe(
                getViewLifecycleOwner(),
                items -> view.findViewById(R.id.saved_scans).setEnabled(!items.isEmpty()));
        viewModel
                .getErrorMessage()
                .observe(
                        getViewLifecycleOwner(),
                        msg -> {
                            if (msg != null) tvSummary.setText(msg);
                        });
        btnCompareDemo.setOnClickListener(
                v -> viewModel.scan(viewModel.getSelectedPackage().getValue()));
        viewModel
                .getUiState()
                .observe(
                        getViewLifecycleOwner(),
                        state ->
                                btnCompareDemo.setEnabled(
                                        state != PrivacyViewModel.UiState.PENDING
                                                && viewModel.getCurrentScan().getValue() != null));

        viewModel
                .getCurrentScan()
                .observe(getViewLifecycleOwner(), curr -> updateHeader(tvSummary));
        viewModel
                .getPreviousScan()
                .observe(getViewLifecycleOwner(), prev -> updateHeader(tvSummary));

        viewModel
                .getHistoryChanges()
                .observe(
                        getViewLifecycleOwner(),
                        changes -> {
                            var current = viewModel.getCurrentScan().getValue();
                            tvEmpty.setText(
                                    current == null
                                            ? "Select an app on Home to start your history."
                                            : viewModel.getPreviousScan().getValue() == null
                                                    ? "Scan this app again to compare results."
                                                    : "No changes found in comparable checks.");
                            if (changes == null || changes.isEmpty()) {
                                tvEmpty.setVisibility(View.VISIBLE);
                                rvChanges.setVisibility(View.GONE);
                            } else {
                                tvEmpty.setVisibility(View.GONE);
                                rvChanges.setVisibility(View.VISIBLE);
                                adapter.submitData(changes);
                            }
                        });
    }

    private void updateHeader(TextView tvSummary) {
        ScanResult curr = viewModel.getCurrentScan().getValue();
        ScanResult prev = viewModel.getPreviousScan().getValue();
        adapter.names.clear();
        if (curr == null) {
            tvSummary.setText("No scans saved yet.");
            return;
        }
        for (var app : curr.getApps()) adapter.names.put(app.getPackageName(), app.getLabel());
        var r = curr.getScanRecord();
        String id = r.getScope().replaceFirst("^.* / ", "");
        tvSummary.setText(
                Ui.label(curr.getApps(), id)
                        + " · "
                        + Ui.status(r.getCompletionStatus())
                        + "\n"
                        + Ui.time(r.getTimestamp())
                        + (prev == null
                                ? ""
                                : "\nCompared with "
                                        + Ui.time(prev.getScanRecord().getTimestamp())));
    }
}
