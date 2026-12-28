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
import com.consentwise.app.model.ScanRecord;
import com.consentwise.app.model.ScanResult;
import com.consentwise.app.viewmodel.PrivacyViewModel;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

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
                                                "This deletes saved scans, manifest reports and the"
                                                    + " change log. Future checks rebuild the"
                                                    + " index.")
                                        .setNegativeButton("Cancel", null)
                                        .setPositiveButton("Clear", (d, i) -> viewModel.erase())
                                        .show());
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
                                labels[i] =
                                        row.scope
                                                + " · "
                                                + row.completionStatus
                                                + "\n"
                                                + new Date(row.timestamp);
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
        SimpleDateFormat fmt = new SimpleDateFormat("MMM dd, HH:mm:ss", Locale.US);

        if (curr == null) {
            tvSummary.setText("No scans recorded yet.");
            return;
        }
        ScanRecord cr = curr.getScanRecord();

        if (prev == null) {
            tvSummary.setText(
                    "Current scan: "
                            + cr.getScope()
                            + " ("
                            + fmt.format(new Date(cr.getTimestamp()))
                            + ")\n"
                            + "Scan the same app again to compare visibility changes.");
        } else {
            ScanRecord pr = prev.getScanRecord();

            tvSummary.setText(
                    "Comparing "
                            + fmt.format(new Date(pr.getTimestamp()))
                            + " -> "
                            + cr.getScope()
                            + "\nSelected: "
                            + fmt.format(new Date(cr.getTimestamp())));
        }
    }
}
