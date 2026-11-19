package com.example.accidentreportandmonitoringsystem.fragments;

import android.content.Intent;
import android.graphics.Color;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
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

public class DispatcherTeamsFragment extends Fragment {

    private SessionManager sessionManager;
    private LinearLayout containerTeamsList, containerActiveAssignments;
    private TextInputEditText etSearchTeams;
    private TextView tvStatAvailable, tvStatOnMission, tvStatOffline, tvStatTotalTeams;
    private TextView filterAllTeams, filterTeamAvailable, filterTeamOnMission, filterTeamOffline;
    private String currentFilter = "ALL";
    private String searchQuery = "";

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_dispatcher_teams, container, false);
        sessionManager = new SessionManager(requireContext());

        containerTeamsList = view.findViewById(R.id.containerTeamsList);
        containerActiveAssignments = view.findViewById(R.id.containerActiveAssignments);
        etSearchTeams = view.findViewById(R.id.etSearchTeams);

        tvStatAvailable = view.findViewById(R.id.tvStatAvailable);
        tvStatOnMission = view.findViewById(R.id.tvStatOnMission);
        tvStatOffline = view.findViewById(R.id.tvStatOffline);
        tvStatTotalTeams = view.findViewById(R.id.tvStatTotalTeams);

        filterAllTeams = view.findViewById(R.id.filterAllTeams);
        filterTeamAvailable = view.findViewById(R.id.filterTeamAvailable);
        filterTeamOnMission = view.findViewById(R.id.filterTeamOnMission);
        filterTeamOffline = view.findViewById(R.id.filterTeamOffline);

        setupFilters();
        setupSearch();
        loadTeamsData();

        return view;
    }

    @Override
    public void onResume() {
        super.onResume();
        loadTeamsData();
    }

    private void setupFilters() {
        TextView[] chips = {filterAllTeams, filterTeamAvailable, filterTeamOnMission, filterTeamOffline};
        String[] codes = {"ALL", "AVAILABLE", "ON_MISSION", "OFFLINE"};

        for (int i = 0; i < chips.length; i++) {
            final int idx = i;
            if (chips[i] != null) {
                chips[i].setOnClickListener(v -> {
                    currentFilter = codes[idx];
                    updateChipStyles(chips, idx);
                    loadTeamsData();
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
        if (etSearchTeams != null) {
            etSearchTeams.addTextChangedListener(new TextWatcher() {
                @Override
                public void beforeTextChanged(CharSequence s, int start, int count, int after) {}

                @Override
                public void onTextChanged(CharSequence s, int start, int before, int count) {
                    searchQuery = s != null ? s.toString().trim().toLowerCase() : "";
                    loadTeamsData();
                }

                @Override
                public void afterTextChanged(Editable s) {}
            });
        }
    }

    private void loadTeamsData() {
        if (containerTeamsList == null) return;

        new Thread(() -> {
            try {
                JSONArray globalReports = ValenciaGlobalIncidentStore.getReports();
                JSONArray localReports = sessionManager.getLocalReports();

                JSONArray allReports = new JSONArray();
                if (globalReports != null) {
                    for (int i = 0; i < globalReports.length(); i++) allReports.put(globalReports.getJSONObject(i));
                }
                if (localReports != null) {
                    for (int i = 0; i < localReports.length(); i++) allReports.put(localReports.getJSONObject(i));
                }

                int activeDeploymentsCount = 0;
                JSONArray activeDeployments = new JSONArray();
                for (int i = 0; i < allReports.length(); i++) {
                    JSONObject rep = allReports.getJSONObject(i);
                    String status = rep.optString("current_status", "SUBMITTED").toUpperCase();
                    if (!status.contains("RESOLVED") && !status.contains("CLOSED") && !status.contains("REJECTED")) {
                        activeDeploymentsCount++;
                        activeDeployments.put(rep);
                    }
                }

                final int fAvail = 18;
                final int fOnMission = Math.max(2, activeDeploymentsCount);
                final int fOffline = 3;
                final int fTotalTeams = 4;

                if (isAdded() && getActivity() != null) {
                    getActivity().runOnUiThread(() -> {
                        if (tvStatAvailable != null) tvStatAvailable.setText(String.valueOf(fAvail));
                        if (tvStatOnMission != null) tvStatOnMission.setText(String.valueOf(fOnMission));
                        if (tvStatOffline != null) tvStatOffline.setText(String.valueOf(fOffline));
                        if (tvStatTotalTeams != null) tvStatTotalTeams.setText(String.valueOf(fTotalTeams));

                        renderTeamsList();
                        renderActiveDeployments(activeDeployments);
                    });
                }
            } catch (Exception ignored) {}
        }).start();
    }

    private void renderTeamsList() {
        if (containerTeamsList == null) return;
        containerTeamsList.removeAllViews();

        String[][] teams = {
            {"CDRRMO", "Rescue and Disaster Response", "Available", "6", "1", "0"},
            {"BFP", "Fire and Rescue Operations", "Available", "5", "0", "1"},
            {"PNP", "Police and Security Operations", "On Mission", "4", "2", "1"},
            {"HEMS", "Medical Emergency Response", "Available", "3", "0", "0"}
        };

        for (String[] t : teams) {
            String name = t[0];
            String desc = t[1];
            String status = t[2];
            String total = t[3];
            String onMission = t[4];

            if (!searchQuery.isEmpty() && !name.toLowerCase().contains(searchQuery) && !desc.toLowerCase().contains(searchQuery)) {
                continue;
            }

            if (currentFilter.equals("AVAILABLE") && !status.equalsIgnoreCase("Available")) continue;
            if (currentFilter.equals("ON_MISSION") && !status.equalsIgnoreCase("On Mission")) continue;
            if (currentFilter.equals("OFFLINE") && !status.equalsIgnoreCase("Offline")) continue;

            View card = LayoutInflater.from(requireContext()).inflate(R.layout.item_recent_report, containerTeamsList, false);

            TextView tvRef = card.findViewById(R.id.tvReportRef);
            TextView tvStatus = card.findViewById(R.id.tvReportStatus);
            TextView tvLocation = card.findViewById(R.id.tvReportLocation);
            TextView tvTime = card.findViewById(R.id.tvReportTime);
            ImageView ivThumb = card.findViewById(R.id.ivReportThumb);

            if (tvRef != null) tvRef.setText(name + " • " + desc);
            if (tvStatus != null) {
                tvStatus.setText("● " + status);
                if (status.equalsIgnoreCase("Available")) {
                    tvStatus.setBackgroundColor(Color.parseColor("#E8F5E9"));
                    tvStatus.setTextColor(Color.parseColor("#2E9D68"));
                } else {
                    tvStatus.setBackgroundColor(Color.parseColor("#FFF8E1"));
                    tvStatus.setTextColor(Color.parseColor("#E6A23C"));
                }
            }
            if (tvLocation != null) tvLocation.setText("👥 Total Responders: " + total + " | Deployed: " + onMission);
            if (tvTime != null) tvTime.setText("🟢 Operational Readiness Active");

            if (ivThumb != null) {
                ivThumb.setImageResource(R.drawable.ic_shield);
            }

            containerTeamsList.addView(card);
        }
    }

    private void renderActiveDeployments(JSONArray deployments) {
        if (containerActiveAssignments == null) return;
        containerActiveAssignments.removeAllViews();

        if (deployments.length() == 0) {
            TextView tv = new TextView(requireContext());
            tv.setText("No active team deployments at this time.");
            tv.setTextColor(getResources().getColor(R.color.arms_secondary_text, null));
            tv.setTextSize(13f);
            tv.setPadding(4, 12, 4, 16);
            containerActiveAssignments.addView(tv);
            return;
        }

        int limit = Math.min(deployments.length(), 4);
        for (int i = 0; i < limit; i++) {
            try {
                JSONObject rep = deployments.getJSONObject(i);
                String ref = rep.optString("incident_reference", "ARMS-VAL");
                String type = rep.optString("incident_type", "EMERGENCY");
                String status = rep.optString("current_status", "ASSIGNED");
                String address = rep.optString("landmark_address", "Valencia City");
                String date = rep.optString("created_at", "Just now");
                String desc = rep.optString("description", "");

                View card = LayoutInflater.from(requireContext()).inflate(R.layout.item_recent_report, containerActiveAssignments, false);

                TextView tvRef = card.findViewById(R.id.tvReportRef);
                TextView tvStatus = card.findViewById(R.id.tvReportStatus);
                TextView tvLocation = card.findViewById(R.id.tvReportLocation);
                TextView tvTime = card.findViewById(R.id.tvReportTime);

                if (tvRef != null) tvRef.setText("#" + ref + " • " + type.replace("_", " "));
                if (tvStatus != null) {
                    tvStatus.setText("● " + status);
                    tvStatus.setBackgroundColor(Color.parseColor("#E3F2FD"));
                    tvStatus.setTextColor(Color.parseColor("#2563EB"));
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

                containerActiveAssignments.addView(card);
            } catch (Exception ignored) {}
        }
    }
}
