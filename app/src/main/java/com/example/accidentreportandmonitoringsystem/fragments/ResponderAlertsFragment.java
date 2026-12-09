package com.example.accidentreportandmonitoringsystem.fragments;

import android.content.Intent;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import com.example.accidentreportandmonitoringsystem.R;
import com.example.accidentreportandmonitoringsystem.ResponderStatusUpdateActivity;
import com.example.accidentreportandmonitoringsystem.data.repository.IncidentRepository;
import com.example.accidentreportandmonitoringsystem.remote.ApiClient;
import com.example.accidentreportandmonitoringsystem.remote.SessionManager;
import com.example.accidentreportandmonitoringsystem.remote.ValenciaGlobalIncidentStore;
import com.example.accidentreportandmonitoringsystem.utils.ResponderAgencyConfig;
import org.json.JSONArray;
import org.json.JSONObject;

import java.util.List;

public class ResponderAlertsFragment extends Fragment {

    public static final String ARG_SHOW_BACK = "arg_alerts_show_back";

    private SessionManager sessionManager;
    private ResponderAgencyConfig agencyConfig;

    private LinearLayout containerAlerts;
    private TextView tvTitle, tvSubtitle, tvAlertsCountPill;
    private TextView tabAll, tabDispatches, tabUpdates;

    private String activeFilter = "ALL"; // ALL, DISPATCHES, UPDATES
    private JSONArray cachedApiDispatches = null;
    private JSONArray cachedApiNotifications = null;

    public static ResponderAlertsFragment newInstance(boolean showBack) {
        ResponderAlertsFragment f = new ResponderAlertsFragment();
        Bundle args = new Bundle();
        args.putBoolean(ARG_SHOW_BACK, showBack);
        f.setArguments(args);
        return f;
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_responder_alerts, container, false);

        sessionManager = new SessionManager(requireContext());
        agencyConfig = ResponderAgencyConfig.resolve(requireContext());

        View header = view.findViewById(R.id.layoutAlertsHeader);
        ImageButton ibBack = view.findViewById(R.id.ibAlertsBack);
        tvTitle = view.findViewById(R.id.tvResponderAlertsTitle);
        tvSubtitle = view.findViewById(R.id.tvResponderAlertsSubtitle);
        tvAlertsCountPill = view.findViewById(R.id.tvAlertsCountPill);
        containerAlerts = view.findViewById(R.id.containerResponderAlertsList);
        tabAll = view.findViewById(R.id.tabAlertsAll);
        tabDispatches = view.findViewById(R.id.tabAlertsDispatches);
        tabUpdates = view.findViewById(R.id.tabAlertsUpdates);

        if (header != null) header.setBackgroundColor(agencyConfig.primaryColor);
        if (tvTitle != null) tvTitle.setText(agencyConfig.alertsScreenTitle);
        if (tvSubtitle != null) tvSubtitle.setText(agencyConfig.fullAgencyName);

        boolean showBack = getArguments() != null && getArguments().getBoolean(ARG_SHOW_BACK, false);
        if (ibBack != null) {
            ibBack.setVisibility(showBack ? View.VISIBLE : View.GONE);
            ibBack.setOnClickListener(v -> {
                if (getActivity() != null) getActivity().finish();
            });
        }

        setupTabs();
        updateTabVisuals();
        loadResponderAlerts();
        return view;
    }

    @Override
    public void onResume() {
        super.onResume();
        agencyConfig = ResponderAgencyConfig.resolve(requireContext());
        loadResponderAlerts();
    }

    private void setupTabs() {
        if (tabAll != null) {
            tabAll.setOnClickListener(v -> {
                activeFilter = "ALL";
                updateTabVisuals();
                renderAlerts(cachedApiDispatches);
            });
        }
        if (tabDispatches != null) {
            tabDispatches.setOnClickListener(v -> {
                activeFilter = "DISPATCHES";
                updateTabVisuals();
                renderAlerts(cachedApiDispatches);
            });
        }
        if (tabUpdates != null) {
            tabUpdates.setOnClickListener(v -> {
                activeFilter = "UPDATES";
                updateTabVisuals();
                renderAlerts(cachedApiDispatches);
            });
        }
    }

    private void updateTabVisuals() {
        styleTab(tabAll, "ALL".equals(activeFilter));
        styleTab(tabDispatches, "DISPATCHES".equals(activeFilter));
        styleTab(tabUpdates, "UPDATES".equals(activeFilter));
    }

    private void styleTab(@Nullable TextView tab, boolean selected) {
        if (tab == null) return;
        if (selected) {
            GradientDrawable pill = new GradientDrawable();
            pill.setShape(GradientDrawable.RECTANGLE);
            pill.setCornerRadius(999f);
            pill.setColor(agencyConfig.primaryColor);
            tab.setBackground(pill);
            tab.setTextColor(Color.WHITE);
        } else {
            tab.setBackground(null);
            tab.setTextColor(Color.parseColor("#64748B"));
        }
    }

    private void loadResponderAlerts() {
        if (containerAlerts == null || !isAdded()) return;
        String token = sessionManager.getAuthToken();
        if (token != null && !token.startsWith("arms_offline_")
                && !token.startsWith("arms_instant_token_") && !token.startsWith("arms_fallback_token_")) {
            new IncidentRepository().getResponderDispatches(token, new ApiClient.ApiCallback() {
                @Override
                public void onSuccess(JSONObject response) {
                    if (!isAdded()) return;
                    cachedApiDispatches = response.optJSONArray("dispatches");
                    renderAlerts(cachedApiDispatches);
                }

                @Override
                public void onError(int statusCode, String errorMessage) {
                    if (!isAdded()) return;
                    cachedApiDispatches = null;
                    renderAlerts(null);
                }
            });
            ApiClient.get("/notifications", token, new ApiClient.ApiCallback() {
                @Override
                public void onSuccess(JSONObject response) {
                    if (!isAdded()) return;
                    cachedApiNotifications = response.optJSONArray("notifications");
                    renderAlerts(cachedApiDispatches);
                }

                @Override
                public void onError(int statusCode, String errorMessage) {}
            });
        } else {
            cachedApiDispatches = null;
            renderAlerts(null);
        }
    }

    private void renderAlerts(@Nullable JSONArray apiDispatches) {
        if (containerAlerts == null || !isAdded()) return;
        containerAlerts.removeAllViews();

        LayoutInflater inflater = LayoutInflater.from(requireContext());
        int totalCount = 0;

        // 1. Agency Dispatch Alerts
        if ("ALL".equals(activeFilter) || "DISPATCHES".equals(activeFilter)) {
            List<JSONObject> dispatches = agencyConfig.collectVisibleReports(sessionManager, apiDispatches, false);
            for (JSONObject rep : dispatches) {
                String ref = rep.optString("incident_reference", "ARMS-VAL");
                String type = rep.optString("incident_type", "EMERGENCY");
                String status = rep.optString("current_status", "DISPATCHED");
                String address = rep.optString("landmark_address", "Valencia City, Bukidnon, Philippines");
                String createdAt = rep.optString("created_at", "Just now");
                int injured = ResponderAgencyConfig.extractInjuredCount(rep);

                View card = inflater.inflate(R.layout.item_responder_alert, containerAlerts, false);
                TextView tvAlertTitle = card.findViewById(R.id.tvResponderAlertTitle);
                TextView tvStatus = card.findViewById(R.id.tvResponderAlertStatus);
                TextView tvLoc = card.findViewById(R.id.tvResponderAlertLocation);
                TextView tvTime = card.findViewById(R.id.tvResponderAlertTime);
                View accent = card.findViewById(R.id.viewResponderAlertAccent);

                if (tvAlertTitle != null) {
                    tvAlertTitle.setText(ResponderAgencyConfig.formatIncidentType(type) + " • #" + ref);
                }
                ResponderAgencyConfig.styleStatusPill(tvStatus, status);
                if (accent != null) accent.setBackgroundColor(ResponderAgencyConfig.statusAccentColor(status));
                if (tvLoc != null) {
                    String injuryNote = injured > 0 ? " (" + injured + " injured)" : "";
                    tvLoc.setText(address + injuryNote);
                }
                if (tvTime != null) tvTime.setText("Dispatch Alert • " + createdAt);

                card.setOnClickListener(v -> {
                    Intent intent = new Intent(requireContext(), ResponderStatusUpdateActivity.class);
                    intent.putExtra("incident_lat", rep.optDouble("latitude", 7.9064));
                    intent.putExtra("incident_lng", rep.optDouble("longitude", 125.0942));
                    intent.putExtra("incident_ref", ref);
                    intent.putExtra("incident_type", type);
                    intent.putExtra("status", status);
                    intent.putExtra("address", address);
                    intent.putExtra("description", rep.optString("description", ""));
                    intent.putExtra("created_at", createdAt);
                    intent.putExtra("number_of_vehicles", ResponderAgencyConfig.extractVehiclesCount(rep));
                    intent.putExtra("number_of_people", ResponderAgencyConfig.extractPeopleCount(rep));
                    intent.putExtra("number_of_injured", injured);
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
                });

                containerAlerts.addView(card);
                totalCount++;
            }
        }

        // 2. Status & System Notification Updates
        if ("ALL".equals(activeFilter) || "UPDATES".equals(activeFilter)) {
            boolean isHead = sessionManager.isAgencyHead();
            String myUserId = sessionManager.getUserId() != null ? sessionManager.getUserId().trim() : "";
            java.util.Set<String> myAssignedRefs = new java.util.HashSet<>();
            if (!isHead) {
                List<JSONObject> allMine = agencyConfig.collectVisibleReports(sessionManager, apiDispatches, true);
                for (JSONObject r : allMine) {
                    String rRef = r.optString("incident_reference", r.optString("report_id", "")).trim();
                    if (!rRef.isEmpty()) myAssignedRefs.add(rRef);
                }
            }
            java.util.regex.Pattern refPattern = java.util.regex.Pattern.compile("#((?:RPT|ARMS)-[A-Za-z0-9-]+)");

            JSONArray[] notifSources = new JSONArray[]{
                    cachedApiNotifications,
                    ValenciaGlobalIncidentStore.getNotifications(),
                    sessionManager.getNotificationHistory()
            };
            java.util.Set<String> seenNotifKeys = new java.util.HashSet<>();

            for (JSONArray arr : notifSources) {
                if (arr == null) continue;
                for (int i = 0; i < arr.length(); i++) {
                    JSONObject notif = arr.optJSONObject(i);
                    if (notif == null) continue;
                    String title = notif.optString("title", "System Update");
                    String msg = notif.optString("message", "");

                    if (!isHead) {
                        String notifUserId = notif.optString("user_id", "").trim();
                        boolean directlyForMe = !myUserId.isEmpty() && myUserId.equals(notifUserId);
                        if (!directlyForMe) {
                            String relatedId = notif.optString("related_id", "").trim();
                            if (!relatedId.isEmpty() && !myAssignedRefs.contains(relatedId)) {
                                continue;
                            }
                            java.util.regex.Matcher matcher = refPattern.matcher(title + " " + msg);
                            if (matcher.find()) {
                                String mentionedRef = matcher.group(1);
                                if (mentionedRef != null && !myAssignedRefs.contains(mentionedRef)) {
                                    continue;
                                }
                            } else if (arr != cachedApiNotifications && !"broadcast".equalsIgnoreCase(notif.optString("type", ""))) {
                                continue;
                            }
                        }
                    }

                    String ts = notif.optString("timestamp",
                            notif.optString("created_at", "Today").replace("T", " ").replaceAll("\\.\\d+Z$", ""));
                    String key = title + "|" + ts;
                    if (seenNotifKeys.contains(key)) continue;
                    seenNotifKeys.add(key);

                    View card = inflater.inflate(R.layout.item_responder_alert, containerAlerts, false);
                    TextView tvAlertTitle = card.findViewById(R.id.tvResponderAlertTitle);
                    TextView tvStatus = card.findViewById(R.id.tvResponderAlertStatus);
                    TextView tvLoc = card.findViewById(R.id.tvResponderAlertLocation);
                    TextView tvTime = card.findViewById(R.id.tvResponderAlertTime);
                    View accent = card.findViewById(R.id.viewResponderAlertAccent);

                    if (tvAlertTitle != null) tvAlertTitle.setText(title);
                    if (tvStatus != null) {
                        ResponderAgencyConfig.styleStatusPill(tvStatus, "IN_PROGRESS");
                        tvStatus.setText("UPDATE");
                    }
                    if (accent != null) accent.setBackgroundColor(agencyConfig.primaryColor);
                    if (tvLoc != null) tvLoc.setText(msg);
                    if (tvTime != null) tvTime.setText("Status Update • " + ts);
                    containerAlerts.addView(card);
                    totalCount++;
                }
            }
        }

        if (tvAlertsCountPill != null) {
            tvAlertsCountPill.setText(totalCount + (totalCount == 1 ? " alert" : " alerts"));
        }

        if (totalCount == 0) {
            View emptyCard = inflater.inflate(R.layout.layout_empty_state, containerAlerts, false);
            TextView tvEmptyTitle = emptyCard.findViewById(R.id.tvEmptyTitle);
            TextView tvEmptySub = emptyCard.findViewById(R.id.tvEmptySubtitle);
            if (tvEmptyTitle != null) tvEmptyTitle.setText("No Emergency Alerts");
            if (tvEmptySub != null) {
                tvEmptySub.setText(sessionManager.isAgencyHead()
                        ? "No notifications or dispatches for " + agencyConfig.fullAgencyName + " yet."
                        : "Only alerts and dispatches assigned to your responder account appear here.");
            }
            containerAlerts.addView(emptyCard);
        }
    }
}
