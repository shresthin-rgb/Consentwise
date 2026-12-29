package com.consentwise.app.ui;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.consentwise.app.R;
import com.consentwise.app.model.PermissionInfo;

import java.util.ArrayList;
import java.util.List;

public class PermissionListAdapter extends RecyclerView.Adapter<PermissionListAdapter.ViewHolder> {

    private final java.util.Set<String> expanded = new java.util.HashSet<>();
    private List<PermissionInfo> items = new ArrayList<>();

    public void submitData(List<PermissionInfo> list) {
        expanded.clear();
        this.items = list == null ? new ArrayList<>() : list;
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View v =
                LayoutInflater.from(parent.getContext())
                        .inflate(R.layout.item_permission, parent, false);
        return new ViewHolder(v);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        PermissionInfo p = items.get(position);
        var c = holder.itemView.getContext();
        String key = p.getName();
        String name =
                switch (key) {
                    case "android.permission.CAMERA" -> "Camera";
                    case "android.permission.RECORD_AUDIO" -> "Microphone";
                    case "android.permission.READ_CONTACTS" -> "Read contacts";
                    case "android.permission.ACCESS_FINE_LOCATION" -> "Precise location";
                    case "android.permission.ACCESS_COARSE_LOCATION" -> "Approximate location";
                    case "android.permission.POST_NOTIFICATIONS" -> "Notifications";
                    default -> Ui.permission(c, key);
                };
        holder.name.setText(name);
        int icon =
                switch (key) {
                    case "android.permission.CAMERA" -> R.drawable.ic_camera;
                    case "android.permission.RECORD_AUDIO" -> R.drawable.ic_mic;
                    case "android.permission.READ_CONTACTS", "android.permission.WRITE_CONTACTS" ->
                            R.drawable.ic_person;
                    case "android.permission.ACCESS_FINE_LOCATION",
                                    "android.permission.ACCESS_COARSE_LOCATION",
                                    "android.permission.ACCESS_BACKGROUND_LOCATION" ->
                            R.drawable.ic_location;
                    default -> R.drawable.ic_details;
                };
        holder.name.setCompoundDrawablesRelativeWithIntrinsicBounds(icon, 0, 0, 0);
        holder.name.setCompoundDrawablePadding(Ui.dp(c, 10));
        holder.full.setText(key);
        int state =
                switch (p.getGrantStatus()) {
                    case "GRANTED" -> 0;
                    case "DENIED" -> 1;
                    default -> 2;
                };
        holder.status.setText(new String[] {"Allowed", "Not allowed", "Unverified"}[state]);
        holder.status.setBackgroundResource(
                new int[] {R.drawable.cw_soft, R.drawable.cw_muted, R.drawable.cw_warn}[state]);
        holder.status.setTextColor(new int[] {0xff64efc8, 0xffccdad5, 0xffffce89}[state]);
        String description =
                switch (key) {
                    case "android.permission.CAMERA" -> "Lets the app take photos or record video.";
                    case "android.permission.RECORD_AUDIO" ->
                            "Lets the app record sound, for example during voice calls.";
                    case "android.permission.READ_CONTACTS" ->
                            "Lets the app read contacts saved on your phone.";
                    case "android.permission.ACCESS_FINE_LOCATION" ->
                            "Lets the app use your precise location when Android permits it.";
                    case "android.permission.ACCESS_COARSE_LOCATION" ->
                            "Lets the app see your general area.";
                    case "android.permission.POST_NOTIFICATIONS" ->
                            "Lets the app send notifications.";
                    default ->
                            "This is a permission the app requests. Access may depend on your phone"
                                    + " settings.";
                };
        if (!p.isRequested()) description = "We couldn’t read the permissions. Try another scan.";
        holder.necessity.setText(
                description
                        + ("Unknown".equalsIgnoreCase(p.getNecessityLabel())
                                ? ""
                                : "\n" + p.getNecessityLabel()));
        View panel = holder.itemView.findViewById(R.id.permission_extra);
        TextView chevron = holder.itemView.findViewById(R.id.expand);
        Runnable update =
                () -> {
                    boolean show = expanded.contains(key);
                    panel.setVisibility(show ? View.VISIBLE : View.GONE);
                    chevron.setRotation(show ? 180 : 0);
                    holder.itemView.setStateDescription(show ? "Expanded" : "Collapsed");
                };
        update.run();
        holder.itemView.setOnClickListener(
                v -> {
                    if (!expanded.add(key)) expanded.remove(key);
                    update.run();
                });
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    static class ViewHolder extends RecyclerView.ViewHolder {
        final TextView name;
        final TextView full;
        final TextView status;
        final TextView necessity;

        ViewHolder(@NonNull View itemView) {
            super(itemView);
            name = itemView.findViewById(R.id.tv_perm_name);
            full = itemView.findViewById(R.id.tv_perm_full);
            status = itemView.findViewById(R.id.tv_perm_status);
            necessity = itemView.findViewById(R.id.tv_perm_necessity);
        }
    }
}
