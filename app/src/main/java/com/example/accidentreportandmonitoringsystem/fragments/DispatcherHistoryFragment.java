package com.example.accidentreportandmonitoringsystem.fragments;

import android.content.Intent;
import android.graphics.Color;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import com.example.accidentreportandmonitoringsystem.CitizenReportDetailsActivity;
import com.example.accidentreportandmonitoringsystem.R;
import com.example.accidentreportandmonitoringsystem.remote.SessionManager;
import com.example.accidentreportandmonitoringsystem.remote.ValenciaGlobalIncidentStore;
import com.google.android.material.textfield.TextInputEditText;
import org.json.JSONArray;
import org.json.JSONObject;

public class DispatcherHistoryFragment extends Fragment {

    private SessionManager sessionManager;
    private LinearLayout containerHistoryTimeline;
    private TextInputEditText etSearchHistory;
    private TextView tvStatTotalActivities, tvStatResolved, tvStatRejected, tvStatAssignments;
    private TextView filterHistoryAll, filterHistoryIncidents, filterHistoryAssignments, filterHistoryStatus;
    private String currentFilter = "ALL";
    private String searchQuery = "";

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_dispatcher_history, container, false);
        sessionManager = new SessionManager(requireContext());

        containerHistoryTimeline = view.findViewById(R.id.containerHistoryTimeline);
        etSearchHistory = view.findViewById(R.id.etSearchHistory);

        tvStatTotalActivities = view.findViewById(R.id.tvStatTotalActivities);
        tvStatResolved = view.findViewById(R.id.tvStatResolved);
        tvStatRejected = view.findViewById(R.id.tvStatRejected);
        tvStatAssignments = view.findViewById(R.id.tvStatAssignments);

        filterHistoryAll = view.findViewById(R.id.filterHistoryAll);
        filterHistoryIncidents = view.findViewById(R.id.filterHistoryIncidents);
        filterHistoryAssignments = view.findViewById(R.id.filterHistoryAssignments);
        filterHistoryStatus = view.findViewById(R.id.filterHistoryStatus);

        setupFilters();
        setupSearch();
        loadHistoryData();

        return view;
    }

    @Override
    public void onResume() {
        super.onResume();
        loadHistoryData();
    }

    private void setupFilters() {
        TextView[] chips = {filterHistoryAll, filterHistoryIncidents, filterHistoryAssignments, filterHistoryStatus};
        String[] codes = {"ALL", "INCIDENTS", "ASSIGNMENTS", "STATUS"};

        for (int i = 0; i < chips.length; i++) {
            final int idx = i;
            if (chips[i] != null) {
                chips[i].setOnClickListener(v -> {
                    currentFilter = codes[idx];
                    updateChipStyles(chips, idx);
                    loadHistoryData();
                });
            }
        }
    }

    private void updateChipStyles(TextView[] chips, int selectedIndex) {
        int activeBg = R.drawable.bg_primary_button;
        int inactiveBg = R.drawable.bg_location_row;
        int activeText = Color.parseColor("#FFFFFF");
        int inactiveText = Color.parseColor("#64748B");

        for (int i = 0; i < chips.length; i++) {
            if (chips[i] != null) {
                chips[i].setBackgroundResource(i == selectedIndex ? activeBg : inactiveBg);
                chips[i].setTextColor(i == selectedIndex ? activeText : inactiveText);
            }
        }
    }

    private void setupSearch() {
        if (etSearchHistory != null) {
            etSearchHistory.addTextChangedListener(new TextWatcher() {
                @Override
                public void beforeTextChanged(CharSequence s, int start, int count, int after) {}

                @Override
                public void onTextChanged(CharSequence s, int start, int before, int count) {
                    searchQuery = s != null ? s.toString().trim().toLowerCase() : "";
                    loadHistoryData();
                }

                @Override
                public void afterTextChanged(Editable s) {}
            });
        }
    }

    private void loadHistoryData() {
        if (containerHistoryTimeline == null) return;

        new Thread(() -> {
            try {
                JSONArray globalReports = ValenciaGlobalIncidentStore.getReports();
                JSONArray localReports = sessionManager.getLocalReports();
                JSONArray resolvedHistory = ValenciaGlobalIncidentStore.getResolvedHistory();

                JSONArray allActivities = new JSONArray();
                if (globalReports != null) {
                    for (int i = 0; i < globalReports.length(); i++) allActivities.put(globalReports.getJSONObject(i));
                }
                if (localReports != null) {
                    for (int i = 0; i < localReports.length(); i++) allActivities.put(localReports.getJSONObject(i));
                }
                if (resolvedHistory != null) {
                    for (int i = 0; i < resolvedHistory.length(); i++) allActivities.put(resolvedHistory.getJSONObject(i));
                }

                int totalActivities = allActivities.length();
                int resolvedCount = 0;
                int rejectedCount = 0;
                int assignmentCount = 0;

                JSONArray filtered = new JSONArray();

                for (int i = 0; i < allActivities.length(); i++) {
                    JSONObject rep = allActivities.getJSONObject(i);
                    String status = rep.optString("current_status", "SUBMITTED").toUpperCase();
                    String ref = rep.optString("incident_reference", "").toLowerCase();
                    String type = rep.optString("incident_type", "").toLowerCase();
                    String address = rep.optString("landmark_address", "").toLowerCase();

                    if (status.contains("RESOLVED") || status.contains("CLOSED")) resolvedCount++;
                    else if (status.contains("REJECTED")) rejectedCount++;
                    else if (status.contains("ASSIGNED")) assignmentCount++;

                    boolean matchesFilter = true;
                    if (currentFilter.equals("INCIDENTS")) {
                        matchesFilter = status.contains("SUBMITTED") || status.contains("UNDER_REVIEW");
                    } else if (currentFilter.equals("ASSIGNMENTS")) {
                        matchesFilter = status.contains("ASSIGNED") || status.contains("EN_ROUTE") || status.contains("ON_SCENE");
                    } else if (currentFilter.equals("STATUS")) {
                        matchesFilter = status.contains("RESOLVED") || status.contains("REJECTED");
                    }

                    boolean matchesSearch = searchQuery.isEmpty() ||
                            ref.contains(searchQuery) ||
                            type.contains(searchQuery) ||
                            address.contains(searchQuery);

                    if (matchesFilter && matchesSearch) {
                        filtered.put(rep);
                    }
                }

                final int fTotal = totalActivities;
                final int fResolved = resolvedCount;
                final int fRejected = rejectedCount;
                final int fAssignments = assignmentCount;

                if (isAdded() && getActivity() != null) {
                    getActivity().runOnUiThread(() -> {
                        if (tvStatTotalActivities != null) tvStatTotalActivities.setText(String.valueOf(fTotal));
                        if (tvStatResolved != null) tvStatResolved.setText(String.valueOf(fResolved));
                        if (tvStatRejected != null) tvStatRejected.setText(String.valueOf(fRejected));
                        if (tvStatAssignments != null) tvStatAssignments.setText(String.valueOf(fAssignments));

                        renderTimeline(filtered);
                    });
                }
            } catch (Exception ignored) {}
        }).start();
    }

    private void renderTimeline(JSONArray reports) {
        if (containerHistoryTimeline == null) return;
        containerHistoryTimeline.removeAllViews();

        if (reports.length() == 0) {
            TextView tv = new TextView(requireContext());
            tv.setText("No historical operational records found matching your filters.");
            tv.setTextColor(getResources().getColor(R.color.arms_secondary_text, null));
            tv.setTextSize(13f);
            tv.setPadding(24, 48, 24, 48);
            containerHistoryTimeline.addView(tv);
            return;
        }

        for (int i = 0; i < reports.length(); i++) {
            try {
                JSONObject rep = reports.getJSONObject(i);
                String ref = rep.optString("incident_reference", "ARMS-VAL");
                String type = rep.optString("incident_type", "EMERGENCY");
                String status = rep.optString("current_status", "SUBMITTED");
                String address = rep.optString("landmark_address", "Valencia City");
                String date = rep.optString("created_at", "Just now");
                String desc = rep.optString("description", "");

                View card = LayoutInflater.from(requireContext()).inflate(R.layout.item_recent_report, containerHistoryTimeline, false);

                TextView tvRef = card.findViewById(R.id.tvReportRef);
                TextView tvStatus = card.findViewById(R.id.tvReportStatus);
                TextView tvLocation = card.findViewById(R.id.tvReportLocation);
                TextView tvTime = card.findViewById(R.id.tvReportTime);

                if (tvRef != null) tvRef.setText("Activity: #" + ref + " • " + type.replace("_", " "));
                if (tvStatus != null) {
                    tvStatus.setText("● " + status);
                    if (status.equalsIgnoreCase("RESOLVED")) {
                        tvStatus.setBackgroundColor(Color.parseColor("#E8F5E9"));
                        tvStatus.setTextColor(Color.parseColor("#2E9D68"));
                    } else if (status.equalsIgnoreCase("REJECTED")) {
                        tvStatus.setBackgroundColor(Color.parseColor("#FFEBEE"));
                        tvStatus.setTextColor(Color.parseColor("#DC2626"));
                    } else {
                        tvStatus.setBackgroundColor(Color.parseColor("#E3F2FD"));
                        tvStatus.setTextColor(Color.parseColor("#2563EB"));
                    }
                }
                if (tvLocation != null) tvLocation.setText("📍 " + address);
                if (tvTime != null) tvTime.setText("🕒 " + date);

                card.setOnClickListener(v -> {
                    Intent intent = new Intent(requireContext(), CitizenReportDetailsActivity.class);
                    intent.putExtra("incident_type", type);
                    intent.putExtra("incident_ref", ref);
                    intent.putExtra("status", status);
                    intent.putExtra("location", address);
                    intent.putExtra("description", desc);
                    startActivity(intent);
                });

                containerHistoryTimeline.addView(card);
            } catch (Exception ignored) {}
        }
    }
}
