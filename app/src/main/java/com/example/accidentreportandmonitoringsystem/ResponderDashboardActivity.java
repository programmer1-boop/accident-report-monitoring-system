package com.example.accidentreportandmonitoringsystem;

import android.content.Intent;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;
import com.example.accidentreportandmonitoringsystem.data.repository.IncidentRepository;
import com.example.accidentreportandmonitoringsystem.fragments.ResponderAlertsFragment;
import com.example.accidentreportandmonitoringsystem.fragments.ResponderAssignedFragment;
import com.example.accidentreportandmonitoringsystem.fragments.ResponderHistoryFragment;
import com.example.accidentreportandmonitoringsystem.fragments.ResponderHomeFragment;
import com.example.accidentreportandmonitoringsystem.fragments.ResponderProfileFragment;
import com.example.accidentreportandmonitoringsystem.maps.AccidentMapActivity;
import com.example.accidentreportandmonitoringsystem.notifications.ArmsNotificationHelper;
import com.example.accidentreportandmonitoringsystem.remote.ApiClient;
import com.example.accidentreportandmonitoringsystem.remote.SessionManager;
import com.example.accidentreportandmonitoringsystem.utils.ResponderAgencyConfig;
import com.google.android.material.badge.BadgeDrawable;
import com.google.android.material.bottomnavigation.BottomNavigationView;
import com.google.android.material.button.MaterialButton;
import org.json.JSONArray;
import org.json.JSONObject;

import java.util.List;

public class ResponderDashboardActivity extends AppCompatActivity {

    private SessionManager sessionManager;
    private ResponderAgencyConfig agencyConfig;
    private BottomNavigationView bottomNavigation;
    private final Handler pollHandler = new Handler(Looper.getMainLooper());
    private int lastKnownDispatchCount = -1;

    private final Runnable pollRunnable = new Runnable() {
        @Override
        public void run() {
            pollLiveDispatches();
            pollHandler.postDelayed(this, 15000);
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(Color.parseColor("#F8FAFC")));
        setContentView(R.layout.activity_bfp_dashboard);

        sessionManager = new SessionManager(this);
        agencyConfig = ResponderAgencyConfig.resolve(this);

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(this, android.Manifest.permission.POST_NOTIFICATIONS)
                    != android.content.pm.PackageManager.PERMISSION_GRANTED) {
                ActivityCompat.requestPermissions(this,
                        new String[]{android.Manifest.permission.POST_NOTIFICATIONS}, 1009);
            }
        }

        bottomNavigation = findViewById(R.id.bottomNavigation);
        applyAgencyNavTheme();

        if (savedInstanceState == null) {
            loadFragment(new ResponderHomeFragment());
        }

        if (bottomNavigation != null) {
            bottomNavigation.setSelectedItemId(R.id.nav_home);
            bottomNavigation.setOnItemSelectedListener(item -> {
                int itemId = item.getItemId();
                if (itemId == R.id.nav_home) {
                    loadFragment(new ResponderHomeFragment());
                    return true;
                } else if (itemId == R.id.nav_assigned) {
                    loadFragment(ResponderAssignedFragment.newInstance(ResponderAgencyConfig.FILTER_ALL, agencyConfig.casesScreenTitle, false));
                    return true;
                } else if (itemId == R.id.nav_history) {
                    loadFragment(new ResponderHistoryFragment());
                    return true;
                } else if (itemId == R.id.nav_notifications) {
                    loadFragment(new ResponderAlertsFragment());
                    return true;
                } else if (itemId == R.id.nav_profile) {
                    loadFragment(new ResponderProfileFragment());
                    return true;
                }
                return false;
            });
        }
    }

    private void applyAgencyNavTheme() {
        if (bottomNavigation == null || agencyConfig == null) return;
        int[][] states = new int[][]{
                new int[]{android.R.attr.state_checked},
                new int[]{-android.R.attr.state_checked}
        };
        int[] colors = new int[]{
                agencyConfig.primaryColor,
                Color.parseColor("#64748B")
        };
        ColorStateList navColorList = new ColorStateList(states, colors);
        bottomNavigation.setItemIconTintList(navColorList);
        bottomNavigation.setItemTextColor(navColorList);
        bottomNavigation.setItemActiveIndicatorColor(ColorStateList.valueOf(agencyConfig.softSurfaceColor));
    }

    @Override
    protected void onResume() {
        super.onResume();
        agencyConfig = ResponderAgencyConfig.resolve(this);
        updateBottomAlertBadge(null);
        pollHandler.removeCallbacks(pollRunnable);
        pollHandler.postDelayed(pollRunnable, 15000);
    }

    @Override
    protected void onPause() {
        super.onPause();
        pollHandler.removeCallbacks(pollRunnable);
    }

    public ResponderAgencyConfig getAgencyConfig() {
        if (agencyConfig == null) {
            agencyConfig = ResponderAgencyConfig.resolve(this);
        }
        return agencyConfig;
    }

    public void selectTab(int menuItemId) {
        if (bottomNavigation != null) {
            bottomNavigation.setSelectedItemId(menuItemId);
        }
    }

    public void openAgencyModule(String filterKey, String screenTitle) {
        if (ResponderAgencyConfig.ACTION_TEAM_MEMBERS.equals(filterKey)) {
            startActivity(new Intent(this, ResponderMembersActivity.class));
            return;
        }
        if (ResponderAgencyConfig.ACTION_MAP.equals(filterKey)) {
            openAccidentMap();
            return;
        }
        if (ResponderAgencyConfig.ACTION_HISTORY.equals(filterKey) || ResponderAgencyConfig.FILTER_COMPLETED.equals(filterKey)) {
            selectTab(R.id.nav_history);
            return;
        }
        if (ResponderAgencyConfig.ACTION_ALERTS.equals(filterKey)) {
            selectTab(R.id.nav_notifications);
            return;
        }
        Intent intent = new Intent(this, ResponderAssignedActivity.class);
        intent.putExtra(ResponderAssignedFragment.ARG_FILTER, filterKey);
        intent.putExtra(ResponderAssignedFragment.ARG_TITLE, screenTitle);
        startActivity(intent);
    }

    public void openAccidentMap() {
        Intent intent = new Intent(this, AccidentMapActivity.class);
        intent.putExtra("monitor_all_accidents", true);
        startActivity(intent);
    }

    public void openIncidentNavigation(JSONObject rep) {
        if (rep == null) {
            openAccidentMap();
            return;
        }
        ResponderAgencyConfig cfg = getAgencyConfig();
        Intent navIntent = new Intent(this, IncidentLocationActivity.class);
        navIntent.putExtra("is_dispatcher_map", true);
        navIntent.putExtra("auto_start_navigation", true);
        navIntent.putExtra("incident_lat", rep.optDouble("latitude", 7.9064));
        navIntent.putExtra("incident_lng", rep.optDouble("longitude", 125.0942));
        navIntent.putExtra("station_lat", cfg.stationLat);
        navIntent.putExtra("station_lng", cfg.stationLng);
        navIntent.putExtra("incident_ref", rep.optString("incident_reference", "ARMS-VAL"));
        navIntent.putExtra("incident_type", rep.optString("incident_type", "EMERGENCY"));
        navIntent.putExtra("address", rep.optString("landmark_address", "Valencia City, Bukidnon, Philippines"));
        startActivity(navIntent);
    }

    public void openIncidentWorkbench(JSONObject rep) {
        if (rep == null) return;
        Intent intent = new Intent(this, ResponderStatusUpdateActivity.class);
        intent.putExtra("incident_lat", rep.optDouble("latitude", 7.9064));
        intent.putExtra("incident_lng", rep.optDouble("longitude", 125.0942));
        intent.putExtra("incident_ref", rep.optString("incident_reference", "ARMS-VAL"));
        intent.putExtra("incident_type", rep.optString("incident_type", "EMERGENCY"));
        intent.putExtra("status", rep.optString("current_status", "DISPATCHED"));
        intent.putExtra("address", rep.optString("landmark_address", "Valencia City, Bukidnon, Philippines"));
        intent.putExtra("description", rep.optString("description", ""));
        intent.putExtra("created_at", rep.optString("created_at", "Just now"));
        intent.putExtra("reporter_name", rep.optString("reporter_name", "Valencia Citizen"));
        intent.putExtra("reporter_phone", rep.optString("reporter_phone", ""));
        intent.putExtra("number_of_vehicles", ResponderAgencyConfig.extractVehiclesCount(rep));
        intent.putExtra("number_of_people", ResponderAgencyConfig.extractPeopleCount(rep));
        intent.putExtra("number_of_injured", ResponderAgencyConfig.extractInjuredCount(rep));
        intent.putExtra("referred_from", rep.optString("referred_from", ""));
        intent.putExtra("photo_base64", rep.optString("photo_base64", ""));
        intent.putExtra("image_url", ResponderAgencyConfig.extractFirstImageUrl(rep));
        JSONArray remoteNotes = rep.optJSONArray("notes");
        if (remoteNotes != null) {
            intent.putExtra("remote_notes_json", remoteNotes.toString());
        }
        intent.putExtra("has_video", rep.optBoolean("has_video", false));
        intent.putExtra("video_uri", rep.optString("video_uri", ""));
        intent.putExtra("assignment_id", rep.optString("assignment_id", ""));
        startActivity(intent);
    }

    public void showResponderNotificationsDialog() {
        ResponderAgencyConfig cfg = getAgencyConfig();
        View dialogView = LayoutInflater.from(this).inflate(R.layout.dialog_responder_notifications, null);
        TextView tvTitle = dialogView.findViewById(R.id.tvDialogAlertsTitle);
        TextView tvSubtitle = dialogView.findViewById(R.id.tvDialogAlertsSubtitle);
        TextView tvOpenAll = dialogView.findViewById(R.id.tvDialogAlertsViewAll);
        LinearLayout container = dialogView.findViewById(R.id.containerResponderPopoverAlerts);
        MaterialButton btnClose = dialogView.findViewById(R.id.btnCloseResponderAlertsDialog);

        if (tvTitle != null) tvTitle.setText(cfg.alertsScreenTitle);
        if (tvSubtitle != null) tvSubtitle.setText(cfg.fullAgencyName);
        if (tvOpenAll != null) tvOpenAll.setTextColor(cfg.primaryColor);

        AlertDialog dialog = new AlertDialog.Builder(this)
                .setView(dialogView)
                .setCancelable(true)
                .create();
        if (dialog.getWindow() != null) {
            dialog.getWindow().setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(Color.TRANSPARENT));
        }

        if (container != null) {
            container.removeAllViews();
            List<JSONObject> activeReports = cfg.collectVisibleReports(sessionManager, null, false);
            int shown = 0;
            for (JSONObject rep : activeReports) {
                if (!cfg.isActiveStatus(rep.optString("current_status", "DISPATCHED"))) continue;
                View card = LayoutInflater.from(this).inflate(R.layout.item_responder_alert, container, false);
                TextView tvAlertTitle = card.findViewById(R.id.tvResponderAlertTitle);
                TextView tvAlertLoc = card.findViewById(R.id.tvResponderAlertLocation);
                TextView tvAlertTime = card.findViewById(R.id.tvResponderAlertTime);
                TextView tvAlertStatus = card.findViewById(R.id.tvResponderAlertStatus);
                View accent = card.findViewById(R.id.viewResponderAlertAccent);

                String ref = rep.optString("incident_reference", "ARMS-VAL");
                String status = rep.optString("current_status", "DISPATCHED");
                if (tvAlertTitle != null) {
                    tvAlertTitle.setText(ResponderAgencyConfig.formatIncidentType(rep.optString("incident_type", "EMERGENCY")) + " • #" + ref);
                }
                if (tvAlertLoc != null) {
                    tvAlertLoc.setText(rep.optString("landmark_address", "Valencia City, Bukidnon"));
                }
                if (tvAlertTime != null) {
                    tvAlertTime.setText(rep.optString("created_at", "Just now"));
                }
                ResponderAgencyConfig.styleStatusPill(tvAlertStatus, status);
                if (accent != null) accent.setBackgroundColor(ResponderAgencyConfig.statusAccentColor(status));

                card.setOnClickListener(v -> {
                    dialog.dismiss();
                    openIncidentWorkbench(rep);
                });
                container.addView(card);
                shown++;
                if (shown >= 6) break;
            }

            if (shown == 0) {
                TextView tvEmpty = new TextView(this);
                tvEmpty.setText(sessionManager.isAgencyHead()
                        ? "No active emergency dispatches for " + cfg.fullAgencyName + "."
                        : "No active emergency reports assigned to your account.");
                tvEmpty.setTextColor(Color.parseColor("#64748B"));
                tvEmpty.setPadding(8, 24, 8, 24);
                tvEmpty.setTextSize(12f);
                container.addView(tvEmpty);
            }
        }

        if (tvOpenAll != null) {
            tvOpenAll.setOnClickListener(v -> {
                dialog.dismiss();
                selectTab(R.id.nav_notifications);
            });
        }
        if (btnClose != null) {
            btnClose.setOnClickListener(v -> dialog.dismiss());
        }

        dialog.show();
    }

    public void updateBottomAlertBadge(JSONArray apiDispatches) {
        if (bottomNavigation == null) return;
        ResponderAgencyConfig cfg = getAgencyConfig();
        List<JSONObject> visible = cfg.collectVisibleReports(sessionManager, apiDispatches, false);
        int activeCount = 0;
        for (JSONObject r : visible) {
            if (cfg.isActiveStatus(r.optString("current_status", "DISPATCHED"))) {
                activeCount++;
            }
        }
        if (activeCount > 0) {
            BadgeDrawable badge = bottomNavigation.getOrCreateBadge(R.id.nav_notifications);
            badge.setVisible(true);
            badge.setNumber(activeCount);
            badge.setBackgroundColor(Color.parseColor("#D92D35"));
            badge.setBadgeTextColor(Color.WHITE);
        } else {
            bottomNavigation.removeBadge(R.id.nav_notifications);
        }
    }

    private void pollLiveDispatches() {
        String token = sessionManager.getAuthToken();
        if (token == null || token.startsWith("arms_instant_token_") || token.startsWith("arms_fallback_token_")) {
            return;
        }
        new IncidentRepository().getResponderDispatches(token, new ApiClient.ApiCallback() {
            @Override
            public void onSuccess(JSONObject response) {
                JSONArray dispatches = response.optJSONArray("dispatches");
                ResponderAgencyConfig cfg = getAgencyConfig();
                List<JSONObject> visible = cfg.collectVisibleReports(sessionManager, dispatches, false);
                int count = 0;
                for (JSONObject r : visible) {
                    if (cfg.isActiveStatus(r.optString("current_status", "DISPATCHED"))) {
                        count++;
                    }
                }
                if (lastKnownDispatchCount >= 0 && count > lastKnownDispatchCount) {
                    ArmsNotificationHelper.triggerUrgentResponderAlarm(
                            ResponderDashboardActivity.this,
                            "🚨 " + cfg.dashboardTitle + " Urgent Dispatch",
                            "New emergency incident assigned! You have " + count + " active case(s)."
                    );
                }
                lastKnownDispatchCount = count;
                updateBottomAlertBadge(dispatches);
            }

            @Override
            public void onError(int statusCode, String errorMessage) {}
        });
    }

    private void loadFragment(Fragment fragment) {
        getSupportFragmentManager()
                .beginTransaction()
                .replace(R.id.fragmentContainer, fragment)
                .commit();
    }
}
