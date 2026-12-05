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
        float density = getResources().getDisplayMetrics().density;
        int pad = (int) (20 * density);
        box.setPadding(pad, pad / 2, pad, 0);

        TextView tvPresetHint = new TextView(requireContext());
        tvPresetHint.setText("1-Tap Quick Broadcast Templates:");
        tvPresetHint.setTextSize(11f);
        tvPresetHint.setTextColor(Color.parseColor("#475569"));
        box.addView(tvPresetHint);

        LinearLayout chipRow = new LinearLayout(requireContext());
        chipRow.setOrientation(LinearLayout.HORIZONTAL);
        chipRow.setPadding(0, (int) (6 * density), 0, (int) (10 * density));

        final EditText etTitle = new EditText(requireContext());
        etTitle.setHint("Broadcast Title (e.g. Heavy Rain Road Advisory)");

        final EditText etMessage = new EditText(requireContext());
        etMessage.setHint("Message for Citizens & Emergency Agencies");

        String[][] presets = new String[][]{
                {"🌧️ Rain", "Heavy Rain Road Advisory", "Slippery roads along Sayre Highway, Valencia City. Drive slowly and keep safe distance."},
                {"🚧 Reroute", "Traffic Reroute Advisory", "Active accident response underway. Temporary lane closure in effect; follow PNP traffic guidance."},
                {"🚨 Emergency", "City Emergency Alert", "Emergency units are responding to an active incident in Valencia City. Keep emergency lanes clear."}
        };
        for (String[] preset : presets) {
            TextView chip = new TextView(requireContext());
            chip.setText(preset[0]);
            chip.setTextSize(11f);
            chip.setTextColor(Color.parseColor("#1D4ED8"));
            chip.setBackgroundColor(Color.parseColor("#EFF6FF"));
            chip.setPadding((int) (10 * density), (int) (6 * density), (int) (10 * density), (int) (6 * density));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
            );
            lp.setMarginEnd((int) (6 * density));
            chip.setLayoutParams(lp);
            chip.setOnClickListener(v -> {
                etTitle.setText(preset[1]);
                etMessage.setText(preset[2]);
            });
            chipRow.addView(chip);
        }

        box.addView(chipRow);
        box.addView(etTitle);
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
                String dupRef = findNearbyDuplicateRef(rep, arr);
                if (tvTime != null) {
                    tvTime.setText(created + (dupRef != null
                            ? " • ⚠️ Near #" + dupRef + " (Possible Duplicate)"
                            : " • Tap to Verify / Dispatch"));
                }

                final JSONObject clickedRep = rep;
                final String finalDupRef = dupRef;
                card.setOnClickListener(v -> showQuickDispatchDialog(ref, clickedRep, finalDupRef));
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

    private String findNearbyDuplicateRef(JSONObject target, JSONArray pool) {
        if (target == null || pool == null) return null;
        String myRef = target.optString("incident_reference", target.optString("report_id", ""));
        double lat1 = target.optDouble("latitude", Double.NaN);
        double lng1 = target.optDouble("longitude", Double.NaN);
        if (Double.isNaN(lat1) || Double.isNaN(lng1)) return null;

        for (int i = 0; i < pool.length(); i++) {
            JSONObject other = pool.optJSONObject(i);
            if (other == null || other == target) continue;
            String oRef = other.optString("incident_reference", other.optString("report_id", ""));
            if (oRef.isEmpty() || oRef.equals(myRef)) continue;
            String st = other.optString("current_status", "PENDING").toUpperCase(Locale.ROOT);
            if ("RESOLVED".equals(st) || "COMPLETED".equals(st) || "REJECTED".equals(st)) continue;
            double lat2 = other.optDouble("latitude", Double.NaN);
            double lng2 = other.optDouble("longitude", Double.NaN);
            if (Double.isNaN(lat2) || Double.isNaN(lng2)) continue;
            if (distanceMeters(lat1, lng1, lat2, lng2) <= 150.0) {
                return oRef;
            }
        }
        return null;
    }

    private double distanceMeters(double lat1, double lon1, double lat2, double lon2) {
        double R = 6371000.0;
        double dLat = Math.toRadians(lat2 - lat1);
        double dLon = Math.toRadians(lon2 - lon1);
        double a = Math.sin(dLat / 2) * Math.sin(dLat / 2)
                + Math.cos(Math.toRadians(lat1)) * Math.cos(Math.toRadians(lat2))
                * Math.sin(dLon / 2) * Math.sin(dLon / 2);
        return 2 * R * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a));
    }

    private boolean[] suggestAgenciesForReport(JSONObject rep) {
        String type = rep != null ? rep.optString("incident_type", "ROAD_ACCIDENT").toUpperCase(Locale.ROOT) : "ROAD_ACCIDENT";
        int injured = ResponderAgencyConfig.extractInjuredCount(rep);
        if (type.contains("FIRE") || type.contains("RESCUE") || type.contains("DISASTER")) {
            return new boolean[]{true, true, true, injured > 1};
        }
        if (type.contains("MED")) {
            return new boolean[]{false, true, false, true};
        }
        if (type.contains("CRIME") || type.contains("SECURITY")) {
            return new boolean[]{true, injured > 0, false, false};
        }
        return new boolean[]{true, injured > 0, false, injured > 2};
    }

    private void showQuickDispatchDialog(String reportRef, JSONObject rep, String duplicateRef) {
        final String[] agencyLabels = {
                "Philippine National Police (PNP)",
                "Philippine Red Cross – Emergency Medical",
                "Valencia City Fire Station",
                "Valencia Medical Center"
        };
        final String[] agencyCodes = {"PNP", "RED_CROSS", "BFP", "MEDICAL_EMS"};
        final boolean[] checked = suggestAgenciesForReport(rep);
        String dialogTitle = duplicateRef != null
                ? "Dispatch #" + reportRef + " (⚠️ Near #" + duplicateRef + ")"
                : "Smart Dispatch #" + reportRef + " (Recommended Pre-Selected)";

        new AlertDialog.Builder(requireContext())
                .setTitle(dialogTitle)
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
