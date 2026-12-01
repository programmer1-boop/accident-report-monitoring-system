package com.example.accidentreportandmonitoringsystem.fragments;

import android.content.Intent;
<<<<<<< HEAD
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.drawable.GradientDrawable;
=======
import android.graphics.Color;
>>>>>>> origin/main
import android.os.Bundle;
import android.view.Gravity;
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
<<<<<<< HEAD
import com.google.android.material.card.MaterialCardView;
=======
import com.example.accidentreportandmonitoringsystem.utils.ResponderAgencyConfig;
import com.google.android.material.bottomnavigation.BottomNavigationView;
>>>>>>> origin/main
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
<<<<<<< HEAD
    private TextView tvAdminName;
    private TextView tvStatTotalUsers, tvStatStaffAccounts, tvStatTotalIncidents, tvStatResolvedIncidents;
    private MaterialCardView cardCreateResponder, cardManageUsers, cardIncidentRecords, cardAnalytics, cardCategoryAnalytics;
    private FrameLayout ibAdminNotification;
    private TextView tvViewAllActivities;
=======
    private TextView tvAdminGreeting, tvAdminName;
    private TextView tvStatTotalUsers, tvStatTotalIncidents, tvStatPendingIncidents, tvStatActiveIncidents, tvStatResolvedIncidents;
    private TextView tvPeriodSummary, tvHotspotSummary;
    private TextView tvHealthApiStatus, tvHealthDbStatus;
    private LinearLayout containerAdminRecentReports;
>>>>>>> origin/main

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

<<<<<<< HEAD
        cardCreateResponder = view.findViewById(R.id.cardQuickCreateResponder);
        cardManageUsers = view.findViewById(R.id.cardQuickManageUsers);
        cardIncidentRecords = view.findViewById(R.id.cardQuickIncidentRecords);
        cardAnalytics = view.findViewById(R.id.cardQuickAnalytics);
        cardCategoryAnalytics = view.findViewById(R.id.cardCategoryAnalytics);
        ibAdminNotification = view.findViewById(R.id.ibAdminNotification);
        tvViewAllActivities = view.findViewById(R.id.tvViewAllActivities);
=======
        updateGreeting();
>>>>>>> origin/main

        bindClick(view, R.id.cardQuickCreateResponder, v ->
                startActivity(new Intent(requireContext(), AdminCreateResponderActivity.class)));

        bindClick(view, R.id.cardQuickManageUsers, v -> selectAdminTab(R.id.nav_admin_users));
        bindClick(view, R.id.cardQuickRespondentMonitoring, v -> selectAdminTab(R.id.nav_admin_teams));
        bindClick(view, R.id.cardQuickAuditLogs, v -> selectAdminTab(R.id.nav_admin_activity));

<<<<<<< HEAD
        View lineChartContainer = view.findViewById(R.id.containerLineChart);
        if (lineChartContainer != null) {
            lineChartContainer.post(() -> buildLineChart(view));
        }

        View barChartContainer = view.findViewById(R.id.containerGroupedBarChart);
        if (barChartContainer != null) {
            barChartContainer.post(() -> buildGroupedBarChart(view));
        }

        if (cardCreateResponder != null) {
            cardCreateResponder.setOnClickListener(v -> {
                Intent intent = new Intent(requireContext(), AdminCreateResponderActivity.class);
                startActivity(intent);
            });
        }

        if (cardManageUsers != null) {
            cardManageUsers.setOnClickListener(v -> {
                if (getActivity() instanceof AdminDashboardActivity) {
                    ((AdminDashboardActivity) getActivity()).switchToTab(1);
                }
            });
        }

        if (cardCategoryAnalytics != null) {
            cardCategoryAnalytics.setOnClickListener(v -> showCategoryAnalyticsDialog());
        }

        if (cardIncidentRecords != null) {
            cardIncidentRecords.setOnClickListener(v -> {
                Toast.makeText(requireContext(), "📋 Opening All Incident Records...", Toast.LENGTH_SHORT).show();
            });
        }

        if (cardAnalytics != null) {
            cardAnalytics.setOnClickListener(v -> showCategoryAnalyticsDialog());
        }
=======
        View.OnClickListener openIncidentRecords = v ->
                startActivity(new Intent(requireContext(), AdminIncidentRecordsActivity.class));
        bindClick(view, R.id.cardQuickIncidentRecords, openIncidentRecords);
        bindClick(view, R.id.tvAdminViewAllIncidents, openIncidentRecords);

        bindClick(view, R.id.cardQuickAccidentMap, v ->
                startActivity(new Intent(requireContext(), AccidentMapActivity.class)));

        bindClick(view, R.id.cardQuickSystemSettings, v ->
                startActivity(new Intent(requireContext(), SettingsActivity.class)));

        bindClick(view, R.id.cardQuickBroadcastAlert, v -> showSendBroadcastDialog());
>>>>>>> origin/main

        FrameLayout ibAdminNotification = view.findViewById(R.id.ibAdminNotification);
        if (ibAdminNotification != null) {
<<<<<<< HEAD
            ibAdminNotification.setOnClickListener(v -> {
                Toast.makeText(requireContext(), "🔔 No new system notifications.", Toast.LENGTH_SHORT).show();
            });
        }

        if (tvViewAllActivities != null) {
            tvViewAllActivities.setOnClickListener(v -> {
                if (getActivity() instanceof AdminDashboardActivity) {
                    ((AdminDashboardActivity) getActivity()).switchToTab(3);
                }
            });
=======
            ibAdminNotification.setOnClickListener(v -> showSendBroadcastDialog());
>>>>>>> origin/main
        }

        refreshAllStats();
        return view;
    }

<<<<<<< HEAD
    private void showCategoryAnalyticsDialog() {
        new Thread(() -> {
            try {
                JSONArray globalReports = ValenciaGlobalIncidentStore.getReports();
                JSONArray localReports = sessionManager.getLocalReports();

                int accident = 0, fire = 0, medical = 0, crime = 0, disaster = 0, other = 0;

                JSONArray all = new JSONArray();
                if (globalReports != null) {
                    for (int i = 0; i < globalReports.length(); i++) all.put(globalReports.getJSONObject(i));
                }
                if (localReports != null) {
                    for (int i = 0; i < localReports.length(); i++) all.put(localReports.getJSONObject(i));
                }

                for (int i = 0; i < all.length(); i++) {
                    String type = all.getJSONObject(i).optString("incident_type", "").toUpperCase();
                    if (type.contains("ACCIDENT") || type.contains("ROAD")) accident++;
                    else if (type.contains("FIRE")) fire++;
                    else if (type.contains("MEDICAL") || type.contains("HEALTH")) medical++;
                    else if (type.contains("CRIME") || type.contains("POLICE")) crime++;
                    else if (type.contains("DISASTER") || type.contains("NATURAL")) disaster++;
                    else other++;
                }

                String summary = "📊 Incident Category Breakdown:\n\n" +
                        "🚗 Road Accidents: " + accident + "\n" +
                        "🔥 Fire Incidents: " + fire + "\n" +
                        "🏥 Medical Emergencies: " + medical + "\n" +
                        "🛡️ Crime Incidents: " + crime + "\n" +
                        "🌪️ Natural Disasters: " + disaster + "\n" +
                        "📌 Other Incidents: " + other + "\n\n" +
                        "Total Recorded: " + all.length();

                if (isAdded() && getActivity() != null) {
                    getActivity().runOnUiThread(() -> {
                        new AlertDialog.Builder(requireContext())
                            .setTitle("Incidents by Category")
                            .setMessage(summary)
                            .setPositiveButton("Close", null)
                            .show();
                    });
                }
            } catch (Exception e) {
                if (isAdded() && getActivity() != null) {
                    getActivity().runOnUiThread(() -> 
                        Toast.makeText(requireContext(), "Error loading category analytics", Toast.LENGTH_SHORT).show()
                    );
                }
            }
        }).start();
    }

    private void buildLineChart(View view) {
        FrameLayout container = view.findViewById(R.id.containerLineChart);
        if (container == null) return;
        container.removeAllViews();

        View curveView = new View(requireContext()) {
            @Override
            protected void onDraw(Canvas canvas) {
                super.onDraw(canvas);
                int w = getWidth();
                int h = getHeight();

                Paint linePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
                linePaint.setColor(Color.parseColor("#2563EB"));
                linePaint.setStrokeWidth(6f);
                linePaint.setStyle(Paint.Style.STROKE);

                Paint pointPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
                pointPaint.setColor(Color.parseColor("#FFFFFF"));
                pointPaint.setStyle(Paint.Style.FILL);

                Paint pointStroke = new Paint(Paint.ANTI_ALIAS_FLAG);
                pointStroke.setColor(Color.parseColor("#2563EB"));
                pointStroke.setStrokeWidth(4f);
                pointStroke.setStyle(Paint.Style.STROKE);

                Paint textPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
                textPaint.setColor(Color.parseColor("#142B4A"));
                textPaint.setTextSize(24f);
                textPaint.setTextAlign(Paint.Align.CENTER);

                float[] values = {120f, 189f, 78f, 160f, 210f, 208f, 137f, 175f, 290f, 350f, 240f, 342f};
                float maxVal = 400f;

                Path path = new Path();
                float stepX = (float) w / 11f;

                for (int i = 0; i < values.length; i++) {
                    float cx = i * stepX;
                    float cy = h - (values[i] / maxVal) * (h - 40f) - 20f;

                    if (i == 0) {
                        path.moveTo(cx, cy);
                    } else {
                        float prevCx = (i - 1) * stepX;
                        float prevCy = h - (values[i - 1] / maxVal) * (h - 40f) - 20f;
                        float controlX = (prevCx + cx) / 2f;
                        path.cubicTo(controlX, prevCy, controlX, cy, cx, cy);
                    }
                }

                canvas.drawPath(path, linePaint);

                for (int i = 0; i < values.length; i++) {
                    float cx = i * stepX;
                    float cy = h - (values[i] / maxVal) * (h - 40f) - 20f;

                    if (i == 1 || i == 2 || i == 5 || i == 6 || i == 9 || i == 11) {
                        canvas.drawCircle(cx, cy, 8f, pointPaint);
                        canvas.drawCircle(cx, cy, 8f, pointStroke);
                        canvas.drawText(String.valueOf((int) values[i]), cx, cy - 14f, textPaint);
                    }
                }
            }
        };

        curveView.setLayoutParams(new ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        container.addView(curveView);
    }

    private void buildGroupedBarChart(View view) {
        LinearLayout container = view.findViewById(R.id.containerGroupedBarChart);
        if (container == null) return;
        container.removeAllViews();

        int[] activeValues = {33, 19, 13, 10, 16};
        int[] resolvedValues = {32, 28, 10, 18, 18};
        int maxVal = 65;

        for (int i = 0; i < 5; i++) {
            LinearLayout col = new LinearLayout(requireContext());
            LinearLayout.LayoutParams colParams = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f);
            colParams.setMargins(8, 0, 8, 0);
            col.setLayoutParams(colParams);
            col.setGravity(Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
            col.setOrientation(LinearLayout.VERTICAL);

            LinearLayout barStack = new LinearLayout(requireContext());
            barStack.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            barStack.setOrientation(LinearLayout.VERTICAL);
            barStack.setGravity(Gravity.BOTTOM);

            View resolvedBar = new View(requireContext());
            int resH = (int) (110f * resolvedValues[i] / maxVal * getResources().getDisplayMetrics().density);
            LinearLayout.LayoutParams resParams = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Math.max(12, resH));
            resolvedBar.setLayoutParams(resParams);
            GradientDrawable resGd = new GradientDrawable();
            resGd.setShape(GradientDrawable.RECTANGLE);
            resGd.setCornerRadii(new float[]{6f, 6f, 6f, 6f, 0f, 0f, 0f, 0f});
            resGd.setColor(Color.parseColor("#2563EB"));
            resolvedBar.setBackground(resGd);

            View activeBar = new View(requireContext());
            int actH = (int) (110f * activeValues[i] / maxVal * getResources().getDisplayMetrics().density);
            LinearLayout.LayoutParams actParams = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Math.max(12, actH));
            actParams.setMargins(0, 4, 0, 0);
            activeBar.setLayoutParams(actParams);
            GradientDrawable actGd = new GradientDrawable();
            actGd.setShape(GradientDrawable.RECTANGLE);
            actGd.setCornerRadii(new float[]{0f, 0f, 0f, 0f, 6f, 6f, 6f, 6f});
            actGd.setColor(Color.parseColor("#16865C"));
            activeBar.setBackground(actGd);

            barStack.addView(resolvedBar);
            barStack.addView(activeBar);

            col.addView(barStack);
            container.addView(col);
        }
    }

    private void updateDynamicStats() {
        new Thread(() -> {
            try {
                JSONArray globalReports = ValenciaGlobalIncidentStore.getReports();
                JSONArray localReports = sessionManager.getLocalReports();
                JSONArray resolvedHistory = ValenciaGlobalIncidentStore.getResolvedHistory();
                JSONArray users = ValenciaGlobalUserStore.getUsers();
=======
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
>>>>>>> origin/main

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
