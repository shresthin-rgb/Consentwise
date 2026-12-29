package com.consentwise.app.ui;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.consentwise.app.R;
import com.consentwise.app.assessment.Exposure;
import com.consentwise.app.model.AppInfo;
import com.consentwise.app.model.AssessmentResult;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class AppListAdapter extends RecyclerView.Adapter<AppListAdapter.ViewHolder> {

    public interface OnAppClickListener {
        void onAppClick(AppInfo app);
    }

    private final OnAppClickListener listener;
    private List<AppInfo> apps = new ArrayList<>();
    private Map<String, AssessmentResult> assessmentMap = new HashMap<>();

    public AppListAdapter(OnAppClickListener listener) {
        this.listener = listener;
    }

    public void submitData(List<AppInfo> newApps, List<AssessmentResult> assessments) {
        this.apps = newApps == null ? new ArrayList<>() : newApps;
        this.assessmentMap.clear();
        if (assessments != null) {
            for (AssessmentResult a : assessments) {
                assessmentMap.put(a.getSourcePackage(), a);
            }
        }
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View v = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_app, parent, false);
        return new ViewHolder(v);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        AppInfo app = apps.get(position);
        holder.label.setText(app.getLabel());
        holder.icon.setImageDrawable(Ui.icon(holder.label.getContext(), app.getPackageName()));
        var a = assessmentMap.get(app.getPackageName());
        boolean current =
                a != null && Exposure.VERSION.equals(a.getRulesVersion()) && a.getScore() != null;
        holder.category.setText(
                current
                        ? Math.round(a.getScore() * a.getResolvedCount() / 100)
                                + " of "
                                + a.getResolvedCount()
                                + " checked apps visible"
                                + (a.getResolvedCount() < a.getEligibleCount() ? " · partial" : "")
                        : "Tap to scan");
        holder.score.setText(current ? Exposure.percent(a.getScore()) : "");
        holder.bar.setVisibility(current ? View.VISIBLE : View.GONE);
        if (current) holder.bar.setProgress((int) Math.round(a.getScore() * 10));
        holder.itemView.setOnClickListener(
                v -> {
                    if (listener != null) listener.onAppClick(app);
                });
    }

    @Override
    public int getItemCount() {
        return apps.size();
    }

    static class ViewHolder extends RecyclerView.ViewHolder {
        final TextView label;
        final android.widget.ImageView icon;
        final android.widget.ProgressBar bar;
        final TextView category;
        final TextView score;

        ViewHolder(@NonNull View itemView) {
            super(itemView);
            label = itemView.findViewById(R.id.tv_app_label);
            icon = itemView.findViewById(R.id.app_icon);
            bar = itemView.findViewById(R.id.visibility_bar);
            category = itemView.findViewById(R.id.tv_app_category);
            score = itemView.findViewById(R.id.tv_app_score);
        }
    }
}
