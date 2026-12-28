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
import com.consentwise.app.model.AppInfo;
import com.consentwise.app.model.ScanResult;
import com.consentwise.app.model.VisibilityObservation;
import com.consentwise.app.viewmodel.PrivacyViewModel;

public class GraphFragment extends Fragment {

    private PrivacyViewModel viewModel;
    private VisibilityGraphView graphView;
    private EdgeListAdapter edgeAdapter;
    private VisibilityGraphView.FilterMode currentFilter = VisibilityGraphView.FilterMode.ALL;

    @Nullable
    @Override
    public View onCreateView(
            @NonNull LayoutInflater inflater,
            @Nullable ViewGroup container,
            @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_graph, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        viewModel = new ViewModelProvider(requireActivity()).get(PrivacyViewModel.class);

        graphView = view.findViewById(R.id.visibility_graph_view);
        TextView tvSelection = view.findViewById(R.id.tv_graph_selection);
        Button btnAll = view.findViewById(R.id.btn_filter_all);
        Button btnOut = view.findViewById(R.id.btn_filter_outgoing);
        Button btnIn = view.findViewById(R.id.btn_filter_incoming);
        RecyclerView rvEdges = view.findViewById(R.id.rv_edges);

        edgeAdapter = new EdgeListAdapter();
        rvEdges.setLayoutManager(new LinearLayoutManager(requireContext()));
        rvEdges.setAdapter(edgeAdapter);

        graphView.setOnSelectionListener(
                new VisibilityGraphView.OnSelectionListener() {
                    @Override
                    public void onNodeSelected(AppInfo app) {

                        tvSelection.setText(
                                "Selected node: "
                                        + app.getLabel()
                                        + " ("
                                        + app.getCategory()
                                        + ")");
                    }

                    @Override
                    public void onEdgeSelected(VisibilityObservation obs) {
                        new androidx.appcompat.app.AlertDialog.Builder(requireContext())
                                .setTitle("Confirmed visibility")
                                .setMessage(
                                        obs.getSourcePackage()
                                                + " → "
                                                + obs.getTargetPackage()
                                                + "\n\n"
                                                + obs.getReason())
                                .setPositiveButton("Close", null)
                                .show();
                    }
                });

        btnAll.setOnClickListener(
                v -> {
                    currentFilter = VisibilityGraphView.FilterMode.ALL;
                    updateGraph();
                });
        btnOut.setOnClickListener(
                v -> {
                    currentFilter = VisibilityGraphView.FilterMode.OUTGOING;
                    updateGraph();
                });
        btnIn.setOnClickListener(
                v -> {
                    currentFilter = VisibilityGraphView.FilterMode.INCOMING;
                    updateGraph();
                });

        viewModel.getCurrentScan().observe(getViewLifecycleOwner(), scan -> updateGraph());
        viewModel.getSelectedPackage().observe(getViewLifecycleOwner(), pkg -> updateGraph());
    }

    private void updateGraph() {
        ScanResult scan = viewModel.getCurrentScan().getValue();
        if (scan == null) {
            graphView.setGraphData(null, null, null, currentFilter);
            edgeAdapter.submitData(null);
            return;
        }
        String focus = viewModel.getSelectedPackage().getValue();
        if (focus == null) return;
        java.util.List<VisibilityObservation> all = new java.util.ArrayList<>(),
                visible = new java.util.ArrayList<>();
        java.util.Set<String> nodes = new java.util.LinkedHashSet<>();
        nodes.add(focus);
        java.util.Map<String, String> links = new java.util.HashMap<>();
        for (var e : scan.getEvidenceList())
            links.merge(
                    e.getSourcePackage() + "→" + e.getTargetPackage(),
                    e.getMechanism() + " · " + e.getTargetCapability(),
                    (a, b) -> a + "; " + b);
        for (var obs : scan.getObservations()) {
            String a = obs.getSourcePackage(), b = obs.getTargetPackage();
            if (currentFilter == VisibilityGraphView.FilterMode.OUTGOING && !a.equals(focus))
                continue;
            if (currentFilter == VisibilityGraphView.FilterMode.INCOMING && !b.equals(focus))
                continue;
            String reasons = links.get(a + "→" + b);
            var row =
                    new VisibilityObservation(
                            obs.getScanId(),
                            a,
                            b,
                            obs.getStatus(),
                            obs.getMethod(),
                            obs.getReason()
                                    + (reasons == null
                                            ? " · Cause unknown"
                                            : " · Candidates only: " + reasons));
            all.add(row);
            if (obs.getStatus() != com.consentwise.app.model.VisibilityStatus.VISIBLE) continue;
            if (nodes.size() < 7 || (nodes.contains(a) && nodes.contains(b))) {
                nodes.add(a);
                nodes.add(b);
                visible.add(row);
            }
        }
        java.util.List<AppInfo> apps = new java.util.ArrayList<>();
        for (String key : nodes)
            for (var app : scan.getApps()) if (app.getPackageName().equals(key)) apps.add(app);
        graphView.setGraphData(apps, visible, focus, currentFilter);
        edgeAdapter.submitData(all);
    }
}
