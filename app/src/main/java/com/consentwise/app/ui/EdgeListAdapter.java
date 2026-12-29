package com.consentwise.app.ui;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.RecyclerView;

import com.consentwise.app.R;
import com.consentwise.app.model.VisibilityObservation;
import com.consentwise.app.model.VisibilityStatus;

import java.util.ArrayList;
import java.util.List;

/**
 * Accessible readable list alternative alongside VisibilityGraphView. Clearly distinguishes UNKNOWN
 * from NOT_VISIBLE using distinct colors and labels.
 */
public class EdgeListAdapter extends RecyclerView.Adapter<EdgeListAdapter.ViewHolder> {

    final java.util.Map<String, String> names = new java.util.HashMap<>();
    String selected;

    String explain(VisibilityObservation o) {
        String a = names.getOrDefault(o.getSourcePackage(), o.getSourcePackage()),
                b = names.getOrDefault(o.getTargetPackage(), o.getTargetPackage());
        return switch (o.getStatus()) {
            case VISIBLE -> a + " can discover that " + b + " is installed.";
            case NOT_VISIBLE -> a + " couldn’t discover " + b + " during this scan.";
            case UNKNOWN -> "We couldn’t verify whether " + a + " can discover " + b + ".";
            case NOT_CHECKED -> "This connection wasn’t checked.";
        };
    }

    void show(android.content.Context c, VisibilityObservation o) {
        Ui.sheet(
                c,
                "App connection",
                explain(o) + " Discovering an app doesn’t mean its contents were accessed.",
                o.getSourcePackage()
                        + " → "
                        + o.getTargetPackage()
                        + "\n"
                        + o.getMethod()
                        + " · "
                        + o.getReason());
    }

    private List<VisibilityObservation> items = new ArrayList<>();

    public void submitData(List<VisibilityObservation> list) {
        this.items = list == null ? new ArrayList<>() : list;
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View v =
                LayoutInflater.from(parent.getContext()).inflate(R.layout.item_edge, parent, false);
        return new ViewHolder(v);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        VisibilityObservation obs = items.get(position);
        String a = obs.getSourcePackage(), b = obs.getTargetPackage();
        holder.pair.setText(names.getOrDefault(a, a) + " → " + names.getOrDefault(b, b));
        holder.badge.setText(
                switch (obs.getStatus()) {
                    case VISIBLE -> "Can discover";
                    case NOT_VISIBLE -> "Not visible";
                    case UNKNOWN -> "Couldn’t verify";
                    case NOT_CHECKED -> "Not checked";
                });
        holder.icon.setImageDrawable(
                Ui.icon(holder.itemView.getContext(), a.equals(selected) ? b : a));
        holder.itemView.setOnClickListener(v -> show(v.getContext(), obs));

        int colorRes;
        VisibilityStatus s = obs.getStatus();
        if (s == VisibilityStatus.VISIBLE) {
            colorRes = R.color.status_visible;
        } else if (s == VisibilityStatus.NOT_VISIBLE) {
            colorRes = R.color.status_not_visible;
        } else if (s == VisibilityStatus.UNKNOWN) {
            colorRes = R.color.status_unknown;
        } else {
            colorRes = R.color.status_not_checked;
        }
        holder.badge.setTextColor(ContextCompat.getColor(holder.itemView.getContext(), colorRes));
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    private String shortPkg(String pkg) {
        int idx = pkg.lastIndexOf('.');
        return idx >= 0 ? pkg.substring(idx + 1) : pkg;
    }

    static class ViewHolder extends RecyclerView.ViewHolder {
        final TextView pair;
        final TextView badge;
        final android.widget.ImageView icon;

        ViewHolder(@NonNull View itemView) {
            super(itemView);
            pair = itemView.findViewById(R.id.tv_edge_pair);
            badge = itemView.findViewById(R.id.tv_edge_badge);
            icon = itemView.findViewById(R.id.edge_icon);
        }
    }
}
