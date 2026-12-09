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
import com.example.accidentreportandmonitoringsystem.utils.ResponderAgencyConfig;
import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

public class ResponderHistoryFragment extends Fragment {

    public static final String ARG_SHOW_BACK = "arg_history_show_back";

    private SessionManager sessionManager;
    private ResponderAgencyConfig agencyConfig;
    private LinearLayout containerHistory;
    private TextView tabAll, tabResolved, tabReferred, tvHistoryTotalBadge;
    private String currentFilter = "ALL"; // ALL, COMPLETED, REFERRED
    private JSONArray cachedHistoryDispatches = null;

    public static ResponderHistoryFragment newInstance(boolean showBack) {
        ResponderHistoryFragment f = new ResponderHistoryFragment();
        Bundle args = new Bundle();
        args.putBoolean(ARG_SHOW_BACK, showBack);
        f.setArguments(args);
        return f;
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_responder_history, container, false);

        sessionManager = new SessionManager(requireContext());
        agencyConfig = ResponderAgencyConfig.resolve(requireContext());

        View header = view.findViewById(R.id.layoutHistoryHeader);
        TextView tvTitle = view.findViewById(R.id.tvHistoryTitle);
        TextView tvSub = view.findViewById(R.id.tvHistorySubtitle);
        ImageButton ibBack = view.findViewById(R.id.ibHistoryBack);
        tvHistoryTotalBadge = view.findViewById(R.id.tvHistoryTotalBadge);

        if (header != null) header.setBackgroundColor(agencyConfig.primaryColor);
        if (tvTitle != null) tvTitle.setText(agencyConfig.historyScreenTitle);
        if (tvSub != null) tvSub.setText(agencyConfig.fullAgencyName);

        boolean showBack = getArguments() != null && getArguments().getBoolean(ARG_SHOW_BACK, false);
        if (ibBack != null) {
            ibBack.setVisibility(showBack ? View.VISIBLE : View.GONE);
            ibBack.setOnClickListener(v -> {
                if (getActivity() != null) getActivity().finish();
            });
        }

        containerHistory = view.findViewById(R.id.containerHistory);
        tabAll = view.findViewById(R.id.tabAll);
        tabResolved = view.findViewById(R.id.tabResolved);
        tabReferred = view.findViewById(R.id.tabReferred);

        setupFilterTabs();
        updateTabStyles();
        loadHistory();

        return view;
    }

    @Override
    public void onResume() {
        super.onResume();
        agencyConfig = ResponderAgencyConfig.resolve(requireContext());
        loadHistory();
    }

    private void setupFilterTabs() {
        if (tabAll != null) {
            tabAll.setOnClickListener(v -> {
                currentFilter = "ALL";
                updateTabStyles();
                loadHistory();
            });
        }
        if (tabResolved != null) {
            tabResolved.setOnClickListener(v -> {
                currentFilter = "COMPLETED";
                updateTabStyles();
                loadHistory();
            });
        }
        if (tabReferred != null) {
            tabReferred.setOnClickListener(v -> {
                currentFilter = "REFERRED";
                updateTabStyles();
                loadHistory();
            });
        }
    }

    private void updateTabStyles() {
        styleTab(tabAll, "ALL".equals(currentFilter));
        styleTab(tabResolved, "COMPLETED".equals(currentFilter));
        styleTab(tabReferred, "REFERRED".equals(currentFilter));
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

    private void loadHistory() {
        renderHistoryList(cachedHistoryDispatches);
        String token = sessionManager.getAuthToken();
        if (token == null || token.trim().isEmpty() || token.startsWith("arms_offline_")
                || token.startsWith("arms_instant_token_") || token.startsWith("arms_fallback_token_")) {
            return;
        }
        new IncidentRepository().getResponderDispatches(token, true, new ApiClient.ApiCallback() {
            @Override
            public void onSuccess(JSONObject response) {
                if (!isAdded()) return;
                cachedHistoryDispatches = response.optJSONArray("dispatches");
                renderHistoryList(cachedHistoryDispatches);
            }

            @Override
            public void onError(int statusCode, String errorMessage) {}
        });
    }

    private void renderHistoryList(@Nullable JSONArray apiDispatches) {
        if (containerHistory == null || !isAdded()) return;
        containerHistory.removeAllViews();

        List<JSONObject> allVisible = agencyConfig.collectVisibleReports(sessionManager, apiDispatches, true);
        List<JSONObject> filtered = new ArrayList<>();

        for (JSONObject rep : allVisible) {
            String status = rep.optString("current_status", "RESOLVED");
            boolean isCompleted = agencyConfig.isCompletedStatus(status);
            boolean isReferred = agencyConfig.isReferredStatus(status);
            if (!isCompleted && !isReferred) continue;

            if ("ALL".equals(currentFilter)
                    || ("COMPLETED".equals(currentFilter) && isCompleted)
                    || ("REFERRED".equals(currentFilter) && isReferred)) {
                filtered.add(rep);
            }
        }

        if (tvHistoryTotalBadge != null) {
            tvHistoryTotalBadge.setText(filtered.size() + (filtered.size() == 1 ? " record" : " records"));
        }

        LayoutInflater inflater = LayoutInflater.from(requireContext());
        if (filtered.isEmpty()) {
            View empty = inflater.inflate(R.layout.layout_empty_state, containerHistory, false);
            TextView tvTitle = empty.findViewById(R.id.tvEmptyTitle);
            TextView tvSub = empty.findViewById(R.id.tvEmptySubtitle);
            if (tvTitle != null) tvTitle.setText("No History Records Yet");
            if (tvSub != null) {
                tvSub.setText(sessionManager.isAgencyHead()
                        ? "Completed and referred cases for " + agencyConfig.fullAgencyName + " will appear here."
                        : "Completed and referred cases assigned to your responder account will appear here.");
            }
            containerHistory.addView(empty);
            return;
        }

        for (JSONObject rep : filtered) {
            View card = inflater.inflate(R.layout.item_responder_history_card, containerHistory, false);
            String ref = rep.optString("incident_reference", "ARMS-VAL");
            String type = rep.optString("incident_type", "EMERGENCY");
            String status = rep.optString("current_status", "COMPLETED");
            String address = rep.optString("landmark_address", "Valencia City, Bukidnon");
            String date = rep.optString("created_at", "Today");

            View accent = card.findViewById(R.id.viewHistoryAccent);
            TextView tvType = card.findViewById(R.id.tvHistoryType);
            TextView tvStatus = card.findViewById(R.id.tvHistoryStatus);
            TextView tvRefTime = card.findViewById(R.id.tvHistoryRefTime);
            TextView tvLocation = card.findViewById(R.id.tvHistoryLocation);
            TextView tvNote = card.findViewById(R.id.tvHistoryNoteSnippet);
            TextView tvCasualty = card.findViewById(R.id.tvHistoryCasualtySummary);

            if (accent != null) accent.setBackgroundColor(ResponderAgencyConfig.statusAccentColor(status));
            if (tvType != null) tvType.setText(ResponderAgencyConfig.formatIncidentType(type));
            ResponderAgencyConfig.styleStatusPill(tvStatus, status);
            if (tvRefTime != null) tvRefTime.setText("#" + ref + " • " + date);
            if (tvLocation != null) tvLocation.setText(address);

            int vehicles = ResponderAgencyConfig.extractVehiclesCount(rep);
            int people = ResponderAgencyConfig.extractPeopleCount(rep);
            int injured = ResponderAgencyConfig.extractInjuredCount(rep);
            if (tvCasualty != null) {
                tvCasualty.setText(vehicles + " vehicle(s) • " + people + " person(s) • " + injured + " injured");
            }

            if (tvNote != null) {
                JSONArray notes = sessionManager.getResponderNotes(ref);
                if (notes != null && notes.length() > 0) {
                    JSONObject latest = notes.optJSONObject(0);
                    if (latest != null) {
                        tvNote.setVisibility(View.VISIBLE);
                        tvNote.setText("Case Note: " + latest.optString("note", ""));
                    }
                } else {
                    tvNote.setVisibility(View.GONE);
                }
            }

            card.setOnClickListener(v -> {
                Intent intent = new Intent(requireContext(), ResponderStatusUpdateActivity.class);
                intent.putExtra("incident_lat", rep.optDouble("latitude", 7.9064));
                intent.putExtra("incident_lng", rep.optDouble("longitude", 125.0942));
                intent.putExtra("incident_ref", ref);
                intent.putExtra("incident_type", type);
                intent.putExtra("status", status);
                intent.putExtra("address", address);
                intent.putExtra("description", rep.optString("description", ""));
                intent.putExtra("created_at", date);
                intent.putExtra("number_of_vehicles", vehicles);
                intent.putExtra("number_of_people", people);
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
                startActivity(intent);
            });

            containerHistory.addView(card);
        }
    }
}
