package com.consentwise.app.ui;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ProgressBar;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.consentwise.app.R;
import com.consentwise.app.viewmodel.PrivacyViewModel;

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
        TextView count = requireView().findViewById(R.id.count);
        count.setText(apps.size() + " apps found on this device");
        TextView empty = requireView().findViewById(R.id.no_match);
        empty.setText(filter.isEmpty() ? "No apps found yet." : "No matching apps");
        empty.setVisibility(result.isEmpty() ? View.VISIBLE : View.GONE);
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
        View btnScan = view.findViewById(R.id.btn_run_scan);
        View busy = view.findViewById(R.id.busy);
        TextView tvStatus = view.findViewById(R.id.tv_scan_status);
        View cancel = view.findViewById(R.id.cancel_home);
        cancel.setOnClickListener(v -> viewModel.cancel());
        ProgressBar progress = view.findViewById(R.id.progress_scan);
        progress.setIndeterminate(true);
        View wiz = view.findViewById(R.id.wiz);
        if (getResources().getConfiguration().screenHeightDp < 500
                || getResources().getConfiguration().fontScale > 1.5f)
            view.findViewById(R.id.hero).setVisibility(View.GONE);
        if (android.animation.ValueAnimator.areAnimatorsEnabled()) {
            var floatUp =
                    android.animation.ObjectAnimator.ofFloat(
                            wiz, "translationY", 0f, -Ui.dp(requireContext(), 6));
            floatUp.setDuration(1900);
            floatUp.setRepeatCount(-1);
            floatUp.setRepeatMode(android.animation.ValueAnimator.REVERSE);
            getViewLifecycleOwner()
                    .getLifecycle()
                    .addObserver(
                            (androidx.lifecycle.LifecycleEventObserver)
                                    (owner, event) -> {
                                        if (event == androidx.lifecycle.Lifecycle.Event.ON_START)
                                            floatUp.start();
                                        if (event == androidx.lifecycle.Lifecycle.Event.ON_STOP)
                                            floatUp.cancel();
                                    });
        }
        RecyclerView rvApps = view.findViewById(R.id.rv_apps);

        adapter =
                new AppListAdapter(
                        app -> {
                            if (viewModel.getUiState().getValue()
                                    == PrivacyViewModel.UiState.PENDING) return;
                            requireContext()
                                    .getSystemService(
                                            android.view.inputmethod.InputMethodManager.class)
                                    .hideSoftInputFromWindow(view.getWindowToken(), 0);
                            viewModel.scan(app.getPackageName());
                            if (getActivity() instanceof MainActivity) {
                                ((MainActivity) getActivity()).navigateToTab(R.id.nav_details);
                            }
                        });
        rvApps.setLayoutManager(new LinearLayoutManager(requireContext()));
        rvApps.setAdapter(adapter);

        btnScan.setOnClickListener(v -> viewModel.refresh(false));
        android.widget.EditText search = view.findViewById(R.id.search);
        view.findViewById(R.id.explore)
                .setOnClickListener(
                        v -> {
                            search.requestFocus();
                            requireContext()
                                    .getSystemService(
                                            android.view.inputmethod.InputMethodManager.class)
                                    .showSoftInput(search, 0);
                        });
        view.findViewById(R.id.hero)
                .setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        view.addOnLayoutChangeListener(
                (v, left, top, right, bottom, oldLeft, oldTop, oldRight, oldBottom) -> {
                    int visibility =
                            bottom - top < Ui.dp(v.getContext(), 405)
                                            || v.getResources().getConfiguration().fontScale > 1.5f
                                    ? View.GONE
                                    : View.VISIBLE;
                    View hero = v.findViewById(R.id.hero);
                    if (hero.getVisibility() != visibility) hero.setVisibility(visibility);
                });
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
                getViewLifecycleOwner(), msg -> tvStatus.setText(Ui.progress(msg)));
        viewModel.getCurrentScan().observe(getViewLifecycleOwner(), scan -> showInventory());
        viewModel
                .getUiState()
                .observe(
                        getViewLifecycleOwner(),
                        state -> {
                            boolean pending = state == PrivacyViewModel.UiState.PENDING;
                            btnScan.setEnabled(!pending);
                            busy.setVisibility(
                                    pending || state == PrivacyViewModel.UiState.ERROR
                                            ? View.VISIBLE
                                            : View.GONE);
                            progress.setVisibility(pending ? View.VISIBLE : View.GONE);
                            cancel.setVisibility(progress.getVisibility());
                            if (state == PrivacyViewModel.UiState.ERROR)
                                tvStatus.setText(
                                        "We couldn’t check your apps. Tap refresh to try again.");
                        });
    }
}
