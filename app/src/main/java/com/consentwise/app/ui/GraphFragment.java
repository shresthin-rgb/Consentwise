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

        if (getArguments() != null && getArguments().getBoolean("outgoing"))
            currentFilter = VisibilityGraphView.FilterMode.OUTGOING;
        graphView = view.findViewById(R.id.visibility_graph_view);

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

                        if (app.getPackageName().equals(edgeAdapter.selected)) {
                            ((MainActivity) requireActivity()).navigateToTab(R.id.nav_details);
                            return;
                        }
                        var scan = viewModel.getCurrentScan().getValue();
                        var id = app.getPackageName();
                        StringBuilder body = new StringBuilder();
                        for (var o : scan.getObservations())
                            if ((id.equals(o.getSourcePackage()) || id.equals(o.getTargetPackage()))
                                    && o.getStatus()
                                            == com.consentwise.app.model.VisibilityStatus.VISIBLE)
                                body.append(edgeAdapter.explain(o)).append(" ");
                        Ui.sheet(
                                requireContext(),
                                app.getLabel(),
                                body + "This doesn’t confirm access to private data.",
                                id + " · " + app.getCategory());
                    }

                    @Override
                    public void onEdgeSelected(VisibilityObservation obs) {
                        edgeAdapter.show(requireContext(), obs);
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
        var root = requireView();
        TextView label = root.findViewById(R.id.tv_graph_selection),
                hint = root.findViewById(R.id.map_hint),
                group = root.findViewById(R.id.group_title);
        for (int id :
                new int[] {
                    R.id.filters, R.id.visibility_graph_view, R.id.map_hint, R.id.group_title
                }) root.findViewById(id).setVisibility(scan == null ? View.GONE : View.VISIBLE);
        if (scan == null) {
            label.setText("Choose an app on Home to see its connections.");
            graphView.setGraphData(null, null, null, currentFilter);
            edgeAdapter.submitData(null);
            return;
        }
        String focus = viewModel.getSelectedPackage().getValue();
        if (focus == null) return;
        edgeAdapter.selected = focus;
        edgeAdapter.names.clear();
        for (var app : scan.getApps()) edgeAdapter.names.put(app.getPackageName(), app.getLabel());
        String name = edgeAdapter.names.getOrDefault(focus, focus);
        label.setText(name + " · " + Ui.time(scan.getScanRecord().getTimestamp()));
        int[] ids = {R.id.btn_filter_all, R.id.btn_filter_outgoing, R.id.btn_filter_incoming};
        for (int i = 0; i < ids.length; i++) {
            Button button = root.findViewById(ids[i]);
            boolean active = i == currentFilter.ordinal();
            button.setSelected(active);
            button.setBackgroundTintList(
                    android.content.res.ColorStateList.valueOf(active ? 0xff31dfb7 : 0xff14372e));
            button.setTextColor(active ? 0xff06261d : 0xffc0dbd2);
        }
        if (name.length() <= 12) {
            ((Button) root.findViewById(R.id.btn_filter_outgoing)).setText(name + " sees");
            ((Button) root.findViewById(R.id.btn_filter_incoming)).setText("See " + name);
        } else {
            ((Button) root.findViewById(R.id.btn_filter_outgoing)).setText("It can see");
            ((Button) root.findViewById(R.id.btn_filter_incoming)).setText("Can see it");
        }
        group.setText(
                switch (currentFilter) {
                    case ALL -> "All checks";
                    case OUTGOING -> "What can " + name + " see?";
                    case INCOMING -> "Who can see " + name + "?";
                });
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
        hint.setText(
                visible.isEmpty()
                        ? "No confirmed connections in this view."
                        : "Arrows point to apps that can be found. Tap a bubble for details, pinch"
                              + " to zoom or drag to move. Up to six apps are shown.");
        all.sort(
                java.util.Comparator.comparingInt(
                        o ->
                                o.getStatus() == com.consentwise.app.model.VisibilityStatus.VISIBLE
                                        ? 0
                                        : 1));
        edgeAdapter.submitData(all);
        ((RecyclerView) root.findViewById(R.id.rv_edges)).scrollToPosition(0);
    }
}
