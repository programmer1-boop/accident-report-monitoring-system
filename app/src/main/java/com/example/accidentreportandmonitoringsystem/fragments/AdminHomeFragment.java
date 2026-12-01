package com.example.accidentreportandmonitoringsystem.fragments;

import android.content.Intent;
import android.graphics.Color;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.fragment.app.Fragment;
import com.example.accidentreportandmonitoringsystem.AdminCreateResponderActivity;
import com.example.accidentreportandmonitoringsystem.AdminDashboardActivity;
import com.example.accidentreportandmonitoringsystem.AdminIncidentRecordsActivity;
import com.example.accidentreportandmonitoringsystem.R;
import com.example.accidentreportandmonitoringsystem.SettingsActivity;
import com.example.accidentreportandmonitoringsystem.data.repository.IncidentRepository;
import com.example.accidentreportandmonitoringsystem.maps.AccidentMapActivity;
import com.example.accidentreportandmonitoringsystem.remote.ApiClient;
import com.example.accidentreportandmonitoringsystem.remote.SessionManager;
import com.example.accidentreportandmonitoringsystem.remote.ValenciaGlobalIncidentStore;
import com.example.accidentreportandmonitoringsystem.remote.ValenciaGlobalUserStore;
import com.example.accidentreportandmonitoringsystem.utils.ResponderAgencyConfig;
import com.google.android.material.bottomnavigation.BottomNavigationView;
import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;

/**
 * Super Admin Dashboard Fragment (Sections 10 & 11).
 * Displays all 5 required KPIs (Total Users, Accident Reports, Pending, Active, Resolved),
 * Accident Monitoring Map, Recent Accident Reports with one-tap Verify/Dispatch, and all 6 Admin modules.
 */
public class AdminHomeFragment extends Fragment {

    private SessionManager sessionManager;
    private TextView tvAdminGreeting, tvAdminName;
    private TextView tvStatTotalUsers, tvStatTotalIncidents, tvStatPendingIncidents, tvStatActiveIncidents, tvStatResolvedIncidents;
    private TextView tvPeriodSummary, tvHotspotSummary;
    private TextView tvHealthApiStatus, tvHealthDbStatus;
    private LinearLayout containerAdminRecentReports;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_admin_home, container, false);
        sessionManager = new SessionManager(requireContext());

        tvAdminGreeting = view.findViewById(R.id.tvAdminGreeting);
        tvAdminName = view.findViewById(R.id.tvAdminName);
        tvStatTotalUsers = view.findViewById(R.id.tvStatTotalUsers);
        tvStatTotalIncidents = view.findViewById(R.id.tvStatTotalIncidents);
        tvStatPendingIncidents = view.findViewById(R.id.tvStatPendingIncidents);
        tvStatActiveIncidents = view.findViewById(R.id.tvStatActiveIncidents);
        tvStatResolvedIncidents = view.findViewById(R.id.tvStatResolvedIncidents);
        tvPeriodSummary = view.findViewById(R.id.tvAdminStatsPeriodSummary);
        tvHotspotSummary = view.findViewById(R.id.tvAdminStatsHotspotSummary);
        tvHealthApiStatus = view.findViewById(R.id.tvHealthApiStatus);
        tvHealthDbStatus = view.findViewById(R.id.tvHealthDbStatus);
        containerAdminRecentReports = view.findViewById(R.id.containerAdminRecentReports);

        updateGreeting();

        bindClick(view, R.id.cardQuickCreateResponder, v ->
                startActivity(new Intent(requireContext(), AdminCreateResponderActivity.class)));

        bindClick(view, R.id.cardQuickManageUsers, v -> selectAdminTab(R.id.nav_admin_users));
        bindClick(view, R.id.cardQuickRespondentMonitoring, v -> selectAdminTab(R.id.nav_admin_teams));
        bindClick(view, R.id.cardQuickAuditLogs, v -> selectAdminTab(R.id.nav_admin_activity));

        View.OnClickListener openIncidentRecords = v ->
                startActivity(new Intent(requireContext(), AdminIncidentRecordsActivity.class));
        bindClick(view, R.id.cardQuickIncidentRecords, openIncidentRecords);
        bindClick(view, R.id.tvAdminViewAllIncidents, openIncidentRecords);

        bindClick(view, R.id.cardQuickAccidentMap, v ->
                startActivity(new Intent(requireContext(), AccidentMapActivity.class)));

        bindClick(view, R.id.cardQuickSystemSettings, v ->
                startActivity(new Intent(requireContext(), SettingsActivity.class)));

        bindClick(view, R.id.cardQuickBroadcastAlert, v -> showSendBroadcastDialog());

        FrameLayout ibAdminNotification = view.findViewById(R.id.ibAdminNotification);
        if (ibAdminNotification != null) {
            ibAdminNotification.setOnClickListener(v -> showSendBroadcastDialog());
        }

        refreshAllStats();
        return view;
    }

    private void updateGreeting() {
        int hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY);
        String timeOfDay = hour < 12 ? "GOOD MORNING" : (hour < 18 ? "GOOD AFTERNOON" : "GOOD EVENING");
        if (tvAdminGreeting != null) {
            tvAdminGreeting.setText(timeOfDay + " • SUPER ADMIN");
        }
        if (tvAdminName != null) {
            tvAdminName.setText(sessionManager.getUserName());
        }
    }

    private void bindClick(View root, int id, View.OnClickListener listener) {
        View v = root.findViewById(id);
        if (v != null) v.setOnClickListener(listener);
    }

    private void selectAdminTab(int menuId) {
        if (getActivity() instanceof AdminDashboardActivity) {
            BottomNavigationView nav = getActivity().findViewById(R.id.adminBottomNavigation);
            if (nav != null) nav.setSelectedItemId(menuId);
        }
    }

    @Override
    public void onResume() {
        super.onResume();
        updateGreeting();
        refreshAllStats();
    }

    private void showSendBroadcastDialog() {
        LinearLayout box = new LinearLayout(requireContext());
        box.setOrientation(LinearLayout.VERTICAL);
        int pad = (int) (20 * getResources().getDisplayMetrics().density);
        box.setPadding(pad, pad / 2, pad, 0);

        EditText etTitle = new EditText(requireContext());
        etTitle.setHint("Broadcast Title (e.g. Heavy Rain Road Advisory)");
        box.addView(etTitle);

        EditText etMessage = new EditText(requireContext());
        etMessage.setHint("Message for Citizens & Emergency Agencies");
        box.addView(etMessage);

        new AlertDialog.Builder(requireContext())
                .setTitle("Send Emergency Push Broadcast")
                .setMessage("Dispatch an FCM & in-app alert across Valencia City.")
                .setView(box)
                .setPositiveButton("Send Broadcast", (d, w) -> {
                    String title = etTitle.getText().toString().trim();
                    String msg = etMessage.getText().toString().trim();
                    if (title.isEmpty() || msg.isEmpty()) {
                        Toast.makeText(requireContext(), "Title and message are required.", Toast.LENGTH_SHORT).show();
                        return;
                    }
                    try {
                        JSONObject payload = new JSONObject();
                        payload.put("title", title);
                        payload.put("message", msg);
                        ApiClient.post("/notifications/broadcast", payload, sessionManager.getAuthToken(), new ApiClient.ApiCallback() {
                            @Override
                            public void onSuccess(JSONObject response) {
                                if (!isAdded()) return;
                                Toast.makeText(requireContext(), "Broadcast pushed to all users & agencies.", Toast.LENGTH_LONG).show();
                            }

                            @Override
                            public void onError(int statusCode, String errorMessage) {
                                if (!isAdded()) return;
                                Toast.makeText(requireContext(), "Broadcast error: " + errorMessage, Toast.LENGTH_LONG).show();
                            }
                        });
                    } catch (Exception ignored) {}
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void refreshAllStats() {
        loadFallbackLocalStats();
        checkBackendHealth();

        String token = sessionManager.getAuthToken();
        if (token == null || token.trim().isEmpty() || token.startsWith("arms_offline_")) return;

        ApiClient.get("/users", token, new ApiClient.ApiCallback() {
            @Override
            public void onSuccess(JSONObject response) {
                if (!isAdded()) return;
                JSONArray users = response.optJSONArray("users");
                if (users != null && tvStatTotalUsers != null) {
                    tvStatTotalUsers.setText(String.valueOf(users.length()));
                }
            }

            @Override
            public void onError(int statusCode, String errorMessage) {}
        });

        ApiClient.get("/admin/incidents", token, new ApiClient.ApiCallback() {
            @Override
            public void onSuccess(JSONObject response) {
                if (!isAdded()) return;
                int total = response.optInt("total", 0);
                int pending = response.optInt("pending", 0);
                int active = response.optInt("active", 0);
                int resolved = response.optInt("resolved", 0);

                if (tvStatTotalIncidents != null) tvStatTotalIncidents.setText(String.valueOf(total));
                if (tvStatPendingIncidents != null) tvStatPendingIncidents.setText(String.valueOf(pending));
                if (tvStatActiveIncidents != null) tvStatActiveIncidents.setText(String.valueOf(active));
                if (tvStatResolvedIncidents != null) tvStatResolvedIncidents.setText(String.valueOf(resolved));

                JSONArray incidents = response.optJSONArray("incidents");
                renderRecentReports(incidents);

                JSONObject analytics = response.optJSONObject("analytics");
                if (analytics != null) {
                    JSONObject period = analytics.optJSONObject("by_period");
                    if (period != null && tvPeriodSummary != null) {
                        tvPeriodSummary.setText(
                                "Today: " + period.optInt("daily", 0)
                                        + "  •  Week: " + period.optInt("weekly", 0)
                                        + "  •  Month: " + period.optInt("monthly", 0)
                                        + "  •  Year: " + period.optInt("yearly", 0)
                        );
                    }
                    JSONObject byBrgy = analytics.optJSONObject("by_barangay");
                    String topHotspot = "Valencia City";
                    int maxCount = 0;
                    if (byBrgy != null) {
                        Iterator<String> keys = byBrgy.keys();
                        while (keys.hasNext()) {
                            String k = keys.next();
                            int c = byBrgy.optInt(k, 0);
                            if (c > maxCount) {
                                maxCount = c;
                                topHotspot = k;
                            }
                        }
                    }
                    if (tvHotspotSummary != null) {
                        tvHotspotSummary.setText("Top Hotspot: " + topHotspot + " • Tap to open live map");
                    }
                }
            }

            @Override
            public void onError(int statusCode, String errorMessage) {}
        });
    }

    private void checkBackendHealth() {
        ApiClient.get("/health", null, new ApiClient.ApiCallback() {
            @Override
            public void onSuccess(JSONObject response) {
                if (!isAdded()) return;
                if (tvHealthApiStatus != null) {
                    tvHealthApiStatus.setText("Online");
                    tvHealthApiStatus.setTextColor(Color.parseColor("#15803D"));
                }
                String db = response.optString("database", "NOT_CONNECTED");
                if (tvHealthDbStatus != null) {
                    boolean connected = "CONNECTED".equalsIgnoreCase(db);
                    tvHealthDbStatus.setText(connected ? "Connected" : "Fallback Store");
                    tvHealthDbStatus.setTextColor(Color.parseColor(connected ? "#15803D" : "#B45309"));
                }
            }

            @Override
            public void onError(int statusCode, String errorMessage) {
                if (!isAdded()) return;
                if (tvHealthApiStatus != null) {
                    tvHealthApiStatus.setText("Offline Mode");
                    tvHealthApiStatus.setTextColor(Color.parseColor("#B45309"));
                }
                if (tvHealthDbStatus != null) {
                    tvHealthDbStatus.setText("Local Cache");
                    tvHealthDbStatus.setTextColor(Color.parseColor("#64748B"));
                }
            }
        });
    }

    private void loadFallbackLocalStats() {
        JSONArray globalReports = ValenciaGlobalIncidentStore.getReports();
        JSONArray localReports = sessionManager.getLocalReports();
        JSONArray users = ValenciaGlobalUserStore.getUsers();

        List<JSONObject> combined = new ArrayList<>();
        if (globalReports != null) {
            for (int i = 0; i < globalReports.length(); i++) {
                JSONObject r = globalReports.optJSONObject(i);
                if (r != null) combined.add(r);
            }
        }
        if (localReports != null) {
            for (int i = 0; i < localReports.length(); i++) {
                JSONObject r = localReports.optJSONObject(i);
                if (r != null) combined.add(r);
            }
        }

        int pending = 0, active = 0, resolved = 0;
        JSONArray recentArr = new JSONArray();
        for (JSONObject r : combined) {
            recentArr.put(r);
            String st = r.optString("current_status", "PENDING").toUpperCase(Locale.ROOT);
            if ("RESOLVED".equals(st) || "COMPLETED".equals(st)) resolved++;
            else if ("PENDING".equals(st) || "SUBMITTED".equals(st)) pending++;
            else if (!"REJECTED".equals(st)) active++;
        }

        int totalUsers = Math.max(6, users != null ? users.length() : 0);
        if (tvStatTotalUsers != null) tvStatTotalUsers.setText(String.valueOf(totalUsers));
        if (tvStatTotalIncidents != null) tvStatTotalIncidents.setText(String.valueOf(combined.size()));
        if (tvStatPendingIncidents != null) tvStatPendingIncidents.setText(String.valueOf(pending));
        if (tvStatActiveIncidents != null) tvStatActiveIncidents.setText(String.valueOf(active));
        if (tvStatResolvedIncidents != null) tvStatResolvedIncidents.setText(String.valueOf(resolved));

        renderRecentReports(recentArr);
    }

    private void renderRecentReports(JSONArray arr) {
        if (!isAdded() || containerAdminRecentReports == null) return;
        containerAdminRecentReports.removeAllViews();

        int shown = 0;
        if (arr != null) {
            for (int i = 0; i < arr.length() && shown < 3; i++) {
                JSONObject rep = arr.optJSONObject(i);
                if (rep == null) continue;
                shown++;

                String ref = rep.optString("incident_reference", rep.optString("report_id", "RPT"));
                String type = rep.optString("incident_type", "ROAD_ACCIDENT");
                String addr = rep.optString("landmark_address", "Valencia City, Bukidnon");
                String status = rep.optString("current_status", "PENDING");
                String created = rep.optString("created_at", "Recent");

                View card = LayoutInflater.from(requireContext()).inflate(R.layout.item_recent_report, containerAdminRecentReports, false);
                TextView tvRef = card.findViewById(R.id.tvReportRef);
                TextView tvStatus = card.findViewById(R.id.tvReportStatus);
                TextView tvLoc = card.findViewById(R.id.tvReportLocation);
                TextView tvTime = card.findViewById(R.id.tvReportTime);

                if (tvRef != null) tvRef.setText(ResponderAgencyConfig.formatIncidentType(type) + " • #" + ref);
                ResponderAgencyConfig.styleStatusPill(tvStatus, status);
                if (tvLoc != null) tvLoc.setText(addr);
                if (tvTime != null) tvTime.setText(created + " • Tap to Verify / Dispatch");

                card.setOnClickListener(v -> showQuickDispatchDialog(ref));
                containerAdminRecentReports.addView(card);
            }
        }

        if (shown == 0) {
            View empty = LayoutInflater.from(requireContext()).inflate(R.layout.layout_empty_state, containerAdminRecentReports, false);
            TextView tvTitle = empty.findViewById(R.id.tvEmptyTitle);
            TextView tvSub = empty.findViewById(R.id.tvEmptySubtitle);
            if (tvTitle != null) tvTitle.setText("No Accident Reports Yet");
            if (tvSub != null) tvSub.setText("Incoming citizen accident reports will appear here for verification and dispatch.");
            containerAdminRecentReports.addView(empty);
        }
    }

    private void showQuickDispatchDialog(String reportRef) {
        final String[] agencyLabels = {
                "Philippine National Police (PNP)",
                "Philippine Red Cross – Emergency Medical",
                "Valencia City Fire Station",
                "Valencia Medical Center"
        };
        final String[] agencyCodes = {"PNP", "RED_CROSS", "BFP", "MEDICAL_EMS"};
        final boolean[] checked = {true, false, false, false};

        new AlertDialog.Builder(requireContext())
                .setTitle("Manage & Dispatch #" + reportRef)
                .setMultiChoiceItems(agencyLabels, checked, (d, which, isChecked) -> checked[which] = isChecked)
                .setPositiveButton("Dispatch Agencies", (d, w) -> {
                    List<String> selected = new ArrayList<>();
                    for (int i = 0; i < checked.length; i++) {
                        if (checked[i]) selected.add(agencyCodes[i]);
                    }
                    if (selected.isEmpty()) {
                        Toast.makeText(requireContext(), "Select at least one agency.", Toast.LENGTH_SHORT).show();
                        return;
                    }
                    new IncidentRepository().dispatchReportToAgencies(reportRef, selected, sessionManager.getAuthToken(), new ApiClient.ApiCallback() {
                        @Override
                        public void onSuccess(JSONObject response) {
                            if (!isAdded()) return;
                            Toast.makeText(requireContext(), response.optString("message", "Dispatched."), Toast.LENGTH_SHORT).show();
                            refreshAllStats();
                        }

                        @Override
                        public void onError(int statusCode, String errorMessage) {
                            if (!isAdded()) return;
                            Toast.makeText(requireContext(), errorMessage, Toast.LENGTH_LONG).show();
                        }
                    });
                })
                .setNeutralButton("Verify", (d, w) ->
                        new IncidentRepository().verifyOrRejectReport(reportRef, true, "Verified by Super Admin", sessionManager.getAuthToken(), new ApiClient.ApiCallback() {
                            @Override
                            public void onSuccess(JSONObject response) {
                                if (!isAdded()) return;
                                Toast.makeText(requireContext(), "Report #" + reportRef + " verified.", Toast.LENGTH_SHORT).show();
                                refreshAllStats();
                            }

                            @Override
                            public void onError(int statusCode, String errorMessage) {
                                if (!isAdded()) return;
                                Toast.makeText(requireContext(), errorMessage, Toast.LENGTH_LONG).show();
                            }
                        }))
                .setNegativeButton("Reject", (d, w) ->
                        new IncidentRepository().verifyOrRejectReport(reportRef, false, "Rejected by Super Admin", sessionManager.getAuthToken(), new ApiClient.ApiCallback() {
                            @Override
                            public void onSuccess(JSONObject response) {
                                if (!isAdded()) return;
                                Toast.makeText(requireContext(), "Report #" + reportRef + " rejected.", Toast.LENGTH_SHORT).show();
                                refreshAllStats();
                            }

                            @Override
                            public void onError(int statusCode, String errorMessage) {
                                if (!isAdded()) return;
                                Toast.makeText(requireContext(), errorMessage, Toast.LENGTH_LONG).show();
                            }
                        }))
                .show();
    }
}
