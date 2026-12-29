package com.consentwise.app.ui;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.RecyclerView;

import com.consentwise.app.R;
import com.consentwise.app.repository.HistoryComparator;

import java.util.ArrayList;
import java.util.List;

public class HistoryChangeAdapter extends RecyclerView.Adapter<HistoryChangeAdapter.ViewHolder> {

    final java.util.Map<String, String> names = new java.util.HashMap<>();
    private List<HistoryComparator.HistoryChange> items = new ArrayList<>();

    public void submitData(List<HistoryComparator.HistoryChange> list) {
        this.items = list == null ? new ArrayList<>() : list;
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View v =
                LayoutInflater.from(parent.getContext())
                        .inflate(R.layout.item_history_change, parent, false);
        return new ViewHolder(v);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        HistoryComparator.HistoryChange c = items.get(position);
        String a = names.getOrDefault(c.getSourcePackage(), c.getSourcePackage()),
                b = names.getOrDefault(c.getTargetPackage(), c.getTargetPackage());
        String title = b.isEmpty() ? a : a + " → " + b;
        holder.pair.setText(title);
        ((android.widget.ImageView) holder.itemView.findViewById(R.id.event_icon))
                .setImageDrawable(Ui.icon(holder.itemView.getContext(), c.getSourcePackage()));
        String summary =
                switch (c.getChangeType()) {
                    case NEWLY_VISIBLE -> "Can now discover this app";
                    case REMOVED_VISIBILITY -> "Can no longer discover this app";
                    case NEWLY_RESOLVED -> "Previously unverified check completed";
                    case BECAME_UNKNOWN -> "Couldn’t verify this connection";
                    case PERMISSION_CHANGED -> "Permission changed";
                    case VERSION_CHANGED -> "App updated";
                };
        holder.type.setText(summary);
        String detail =
                switch (c.getChangeType()) {
                    case NEWLY_VISIBLE -> a + " can now tell that " + b + " is installed.";
                    case REMOVED_VISIBILITY -> a + " could find " + b + " in the earlier scan.";
                    case NEWLY_RESOLVED ->
                            c.getDetail().contains("-> NOT_VISIBLE")
                                    ? b + " was not visible to " + a + "."
                                    : b + " was visible to " + a + ".";
                    case BECAME_UNKNOWN -> "Try another scan to check this connection.";
                    case PERMISSION_CHANGED ->
                            Ui.permission(
                                            holder.itemView.getContext(),
                                            c.getDetail().split(" · ")[0])
                                    + " · "
                                    + c.getDetail()
                                            .substring(c.getDetail().indexOf(" · ") + 3)
                                            .replace("GRANTED", "Allowed")
                                            .replace("DENIED", "Not allowed")
                                            .replace("UNKNOWN", "Unverified");
                    case VERSION_CHANGED -> "The installed version changed between scans.";
                };
        holder.detail.setText(detail);
        holder.itemView.setOnClickListener(
                v -> Ui.sheet(v.getContext(), title, detail, c.getDetail()));
        int colorRes;
        switch (c.getChangeType()) {
            case NEWLY_VISIBLE:
                colorRes = R.color.status_visible;
                break;
            case REMOVED_VISIBILITY:
                colorRes = R.color.status_not_visible;
                break;
            case NEWLY_RESOLVED:
                colorRes = R.color.accent_teal;
                break;
            case BECAME_UNKNOWN:
                colorRes = R.color.status_unknown;
                break;
            default:
                colorRes = R.color.text_secondary;
                break;
        }
        holder.type.setTextColor(ContextCompat.getColor(holder.itemView.getContext(), colorRes));
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    static class ViewHolder extends RecyclerView.ViewHolder {
        final TextView pair;
        final TextView type;
        final TextView detail;

        ViewHolder(@NonNull View itemView) {
            super(itemView);
            pair = itemView.findViewById(R.id.tv_change_pair);
            type = itemView.findViewById(R.id.tv_change_type);
            detail = itemView.findViewById(R.id.tv_change_detail);
        }
    }
}
