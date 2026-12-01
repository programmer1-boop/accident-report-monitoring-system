package com.example.accidentreportandmonitoringsystem.fragments;

import android.graphics.Color;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import com.example.accidentreportandmonitoringsystem.R;
import com.example.accidentreportandmonitoringsystem.remote.ApiClient;
import com.example.accidentreportandmonitoringsystem.remote.SessionManager;
import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

/**
 * Notifications & Advisories Tab (Section 5 & Section 17).
 * Fetches real-time status updates, dispatch notices, and broadcasts from `GET /api/notifications`.
 */
public class CitizenAlertsFragment extends Fragment {

    private SessionManager sessionManager;
    private LinearLayout containerAlerts;
    private TextView tabAllAlerts, tabSystemAlerts, tabUpdatesAlerts;
    private String currentAlertFilter = "ALL";
    private final List<AlertItem> allAlertsList = new ArrayList<>();

    private static class AlertItem {
        String title;
        String message;
        String time;
        boolean isSystem;
        boolean isRead;

        AlertItem(String title, String message, String time, boolean isSystem, boolean isRead) {
            this.title = title;
            this.message = message;
            this.time = time;
            this.isSystem = isSystem;
            this.isRead = isRead;
        }
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_citizen_alerts, container, false);

        sessionManager = new SessionManager(requireContext());
        containerAlerts = view.findViewById(R.id.containerAlerts);
        tabAllAlerts = view.findViewById(R.id.tabAllAlerts);
        tabSystemAlerts = view.findViewById(R.id.tabSystemAlerts);
        tabUpdatesAlerts = view.findViewById(R.id.tabUpdatesAlerts);

        setupFilterTabs();
        loadLiveAlerts();

        return view;
    }

    @Override
    public void onResume() {
        super.onResume();
        loadLiveAlerts();
    }

    private void setupFilterTabs() {
        if (tabAllAlerts != null) {
            tabAllAlerts.setOnClickListener(v -> {
                currentAlertFilter = "ALL";
                updateTabStyles();
                renderAlerts();
            });
        }
        if (tabSystemAlerts != null) {
            tabSystemAlerts.setOnClickListener(v -> {
                currentAlertFilter = "SYSTEM";
                updateTabStyles();
                renderAlerts();
            });
        }
        if (tabUpdatesAlerts != null) {
            tabUpdatesAlerts.setOnClickListener(v -> {
                currentAlertFilter = "UPDATES";
                updateTabStyles();
                renderAlerts();
            });
        }
    }

    private void updateTabStyles() {
        int activeBg = R.drawable.bg_primary_button;
        int activeTextColor = Color.parseColor("#FFFFFF");
        int inactiveTextColor = Color.parseColor("#64748B");

        if (tabAllAlerts != null) {
            tabAllAlerts.setBackgroundResource(currentAlertFilter.equals("ALL") ? activeBg : 0);
            tabAllAlerts.setTextColor(currentAlertFilter.equals("ALL") ? activeTextColor : inactiveTextColor);
        }
        if (tabSystemAlerts != null) {
            tabSystemAlerts.setBackgroundResource(currentAlertFilter.equals("SYSTEM") ? activeBg : 0);
            tabSystemAlerts.setTextColor(currentAlertFilter.equals("SYSTEM") ? activeTextColor : inactiveTextColor);
        }
        if (tabUpdatesAlerts != null) {
            tabUpdatesAlerts.setBackgroundResource(currentAlertFilter.equals("UPDATES") ? activeBg : 0);
            tabUpdatesAlerts.setTextColor(currentAlertFilter.equals("UPDATES") ? activeTextColor : inactiveTextColor);
        }
    }

    private void loadLiveAlerts() {
        populateBaseAndLocalAlerts();
        renderAlerts();

        String token = sessionManager.getAuthToken();
        if (token == null || token.trim().isEmpty() || token.startsWith("arms_offline_")) return;

        ApiClient.get("/notifications", token, new ApiClient.ApiCallback() {
            @Override
            public void onSuccess(JSONObject response) {
                if (!isAdded()) return;
                populateBaseAndLocalAlerts();
                JSONArray arr = response.optJSONArray("notifications");
                if (arr != null) {
                    for (int i = arr.length() - 1; i >= 0; i--) {
                        JSONObject n = arr.optJSONObject(i);
                        if (n == null) continue;
                        String type = n.optString("type", "status_update");
                        boolean isBroadcast = "broadcast".equalsIgnoreCase(type);
                        allAlertsList.add(0, new AlertItem(
                                n.optString("title", "ARMS Notification"),
                                n.optString("message", ""),
                                n.optString("created_at", "Just now").replace("T", " ").replaceAll("\\.\\d+Z$", ""),
                                isBroadcast,
                                n.optBoolean("is_read", false)
                        ));
                    }
                }
                renderAlerts();
            }

            @Override
            public void onError(int statusCode, String errorMessage) {}
        });
    }

    private void populateBaseAndLocalAlerts() {
        allAlertsList.clear();
        JSONArray localAlerts = sessionManager.getNotificationHistory();
        if (localAlerts != null) {
            for (int i = 0; i < localAlerts.length(); i++) {
                JSONObject a = localAlerts.optJSONObject(i);
                if (a == null) continue;
                allAlertsList.add(new AlertItem(
                        a.optString("title", "Report Update"),
                        a.optString("message", ""),
                        a.optString("timestamp", "Recent"),
                        false,
                        false
                ));
            }
        }
        allAlertsList.add(new AlertItem(
                "Valencia City Emergency Response Network",
                "PNP, Philippine Red Cross, Valencia City Fire Station, and Valencia Medical Center are active 24/7 for coordinated dispatch.",
                "Official Advisory",
                true,
                true
        ));
    }

    private void renderAlerts() {
        if (!isAdded() || containerAlerts == null) return;
        containerAlerts.removeAllViews();

        List<AlertItem> displayList = new ArrayList<>();
        for (AlertItem item : allAlertsList) {
            if (currentAlertFilter.equals("ALL")) {
                displayList.add(item);
            } else if (currentAlertFilter.equals("SYSTEM") && item.isSystem) {
                displayList.add(item);
            } else if (currentAlertFilter.equals("UPDATES") && !item.isSystem) {
                displayList.add(item);
            }
        }

        if (displayList.isEmpty()) {
            View emptyCard = LayoutInflater.from(requireContext()).inflate(R.layout.layout_empty_state, containerAlerts, false);
            TextView tvEmptyTitle = emptyCard.findViewById(R.id.tvEmptyTitle);
            TextView tvEmptySub = emptyCard.findViewById(R.id.tvEmptySubtitle);
            if (tvEmptyTitle != null) tvEmptyTitle.setText("No Notifications");
            if (tvEmptySub != null) tvEmptySub.setText("Status updates and emergency broadcasts will appear here.");
            containerAlerts.addView(emptyCard);
            return;
        }

        for (AlertItem item : displayList) {
            View cardView = LayoutInflater.from(requireContext()).inflate(R.layout.item_recent_report, containerAlerts, false);
            TextView tvRef = cardView.findViewById(R.id.tvReportRef);
            TextView tvStatus = cardView.findViewById(R.id.tvReportStatus);
            TextView tvLocation = cardView.findViewById(R.id.tvReportLocation);
            TextView tvTime = cardView.findViewById(R.id.tvReportTime);
            android.widget.ImageView ivThumb = cardView.findViewById(R.id.ivReportThumb);

            if (ivThumb != null) {
                ivThumb.setImageResource(item.isSystem ? R.drawable.ic_alert : R.drawable.ic_bell);
            }
            if (tvRef != null) tvRef.setText(item.title);
            if (tvStatus != null) {
                android.graphics.drawable.GradientDrawable pill = new android.graphics.drawable.GradientDrawable();
                pill.setCornerRadius(24f);
                pill.setColor(Color.parseColor(item.isSystem ? "#FEE2E2" : "#DBEAFE"));
                tvStatus.setBackground(pill);
                tvStatus.setText(item.isSystem ? "ADVISORY" : "UPDATE");
                tvStatus.setTextColor(Color.parseColor(item.isSystem ? "#B91C1C" : "#1D4ED8"));
            }
            if (tvLocation != null) tvLocation.setText(item.message);
            if (tvTime != null) tvTime.setText(item.time);

            containerAlerts.addView(cardView);
        }
    }
}
