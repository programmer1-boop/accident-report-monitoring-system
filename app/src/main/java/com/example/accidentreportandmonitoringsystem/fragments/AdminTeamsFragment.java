package com.example.accidentreportandmonitoringsystem.fragments;

import android.content.Intent;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.fragment.app.Fragment;
import com.example.accidentreportandmonitoringsystem.AdminCreateResponderActivity;
import com.example.accidentreportandmonitoringsystem.R;
import com.example.accidentreportandmonitoringsystem.remote.ApiClient;
import com.example.accidentreportandmonitoringsystem.remote.SessionManager;
import org.json.JSONArray;
import org.json.JSONObject;

import java.util.Locale;

/**
 * Super Admin Respondent Monitoring Fragment (Sections 3, 6-10).
 * Monitors the 4 official Valencia City emergency respondent agencies:
 * PNP, Philippine Red Cross, Valencia City Fire Station, and Valencia Medical Center.
 */
public class AdminTeamsFragment extends Fragment {

    private LinearLayout containerAdminTeamsList;
    private EditText etSearchTeams;
    private TextView tvTotalTeamsCount, tvTotalMembersCount;
    private SessionManager sessionManager;
    private String searchQuery = "";
    private JSONArray liveUsersCache = null;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_admin_teams, container, false);

        sessionManager = new SessionManager(requireContext());
        containerAdminTeamsList = view.findViewById(R.id.containerAdminTeamsList);
        etSearchTeams = view.findViewById(R.id.etSearchTeams);
        tvTotalTeamsCount = view.findViewById(R.id.tvTotalTeamsCount);
        tvTotalMembersCount = view.findViewById(R.id.tvTotalMembersCount);

        setupSearch();
        renderAgencies();
        fetchLiveResponderCounts();

        return view;
    }

    @Override
    public void onResume() {
        super.onResume();
        renderAgencies();
        fetchLiveResponderCounts();
    }

    private void setupSearch() {
        if (etSearchTeams != null) {
            etSearchTeams.addTextChangedListener(new TextWatcher() {
                @Override
                public void beforeTextChanged(CharSequence s, int start, int count, int after) {}

                @Override
                public void onTextChanged(CharSequence s, int start, int before, int count) {
                    searchQuery = s != null ? s.toString().trim().toLowerCase(Locale.ROOT) : "";
                    renderAgencies();
                }

                @Override
                public void afterTextChanged(Editable s) {}
            });
        }
    }

    private void fetchLiveResponderCounts() {
        String token = sessionManager.getAuthToken();
        if (token == null || token.trim().isEmpty() || token.startsWith("arms_offline_")) return;

        ApiClient.get("/users", token, new ApiClient.ApiCallback() {
            @Override
            public void onSuccess(JSONObject response) {
                if (!isAdded()) return;
                liveUsersCache = response.optJSONArray("users");
                renderAgencies();
            }

            @Override
            public void onError(int statusCode, String errorMessage) {}
        });
    }

    private int countAgencyMembers(String key, int fallbackCount) {
        if (liveUsersCache == null) return fallbackCount;
        int c = 0;
        for (int i = 0; i < liveUsersCache.length(); i++) {
            JSONObject u = liveUsersCache.optJSONObject(i);
            if (u == null) continue;
            String combined = (u.optString("role", "") + " " + u.optString("agency_type", "")
                    + " " + u.optString("agency", "") + " " + u.optString("email", "")).toUpperCase(Locale.ROOT);
            if ("CITIZEN".equalsIgnoreCase(u.optString("role", "")) || "SUPER_ADMIN".equalsIgnoreCase(u.optString("role", ""))) {
                continue;
            }
            if (combined.contains(key)) c++;
        }
        return Math.max(1, c);
    }

    private void renderAgencies() {
        if (!isAdded() || containerAdminTeamsList == null) return;
        containerAdminTeamsList.removeAllViews();

        try {
            JSONArray agencies = new JSONArray();
            agencies.put(new JSONObject()
                    .put("acronym", "PNP")
                    .put("name", "Philippine National Police – Valencia Station")
                    .put("role_desc", "Law enforcement, verification & traffic accident investigation")
                    .put("hotline", "(088) 828-1221")
                    .put("members", countAgencyMembers("PNP", 1))
                    .put("status", "Active"));

            agencies.put(new JSONObject()
                    .put("acronym", "RED CROSS")
                    .put("name", "Philippine Red Cross – Emergency Medical")
                    .put("role_desc", "Field triage, emergency medical care & hospital referral")
                    .put("hotline", "(088) 828-1234")
                    .put("members", countAgencyMembers("RED", 1))
                    .put("status", "Active"));

            agencies.put(new JSONObject()
                    .put("acronym", "FIRE STN")
                    .put("name", "Valencia City Fire Station (BFP)")
                    .put("role_desc", "Vehicle extraction, rescue operations & fire hazard mitigation")
                    .put("hotline", "(088) 828-1119")
                    .put("members", countAgencyMembers("FIRE", countAgencyMembers("BFP", 1)))
                    .put("status", "Active"));

            agencies.put(new JSONObject()
                    .put("acronym", "MED CTR")
                    .put("name", "Valencia Medical Center")
                    .put("role_desc", "Receiving health institution, ER coordination & casualty intake")
                    .put("hotline", "(088) 828-5555")
                    .put("members", countAgencyMembers("MED", 1))
                    .put("status", "Active"));

            int totalMembers = 0;

            for (int i = 0; i < agencies.length(); i++) {
                JSONObject t = agencies.getJSONObject(i);
                String acronym = t.optString("acronym", "");
                String name = t.optString("name", "");
                String roleDesc = t.optString("role_desc", "");
                String hotline = t.optString("hotline", "");
                int members = t.optInt("members", 1);
                String status = t.optString("status", "Active");
                totalMembers += members;

                boolean matches = searchQuery.isEmpty()
                        || acronym.toLowerCase(Locale.ROOT).contains(searchQuery)
                        || name.toLowerCase(Locale.ROOT).contains(searchQuery);

                if (matches) {
                    View cardView = LayoutInflater.from(requireContext()).inflate(R.layout.item_admin_team, containerAdminTeamsList, false);
                    TextView tvAcronym = cardView.findViewById(R.id.tvTeamAcronym);
                    TextView tvFullName = cardView.findViewById(R.id.tvTeamFullName);
                    TextView tvMembers = cardView.findViewById(R.id.tvTeamMembersCount);
                    TextView tvStatus = cardView.findViewById(R.id.tvTeamStatus);

                    if (tvAcronym != null) tvAcronym.setText(acronym);
                    if (tvFullName != null) tvFullName.setText(name);
                    if (tvMembers != null) {
                        tvMembers.setText(members + (members == 1 ? " Provisioned Officer" : " Provisioned Officers") + " • " + hotline);
                    }
                    if (tvStatus != null) tvStatus.setText(status);

                    cardView.setOnClickListener(v -> new AlertDialog.Builder(requireContext())
                            .setTitle(name)
                            .setMessage("Operational Scope:\n" + roleDesc + "\n\nStation Hotline: " + hotline + "\nProvisioned Accounts: " + members)
                            .setPositiveButton("Add Responder", (d, w) ->
                                    startActivity(new Intent(requireContext(), AdminCreateResponderActivity.class)))
                            .setNegativeButton("Close", null)
                            .show());

                    containerAdminTeamsList.addView(cardView);
                }
            }

            if (tvTotalTeamsCount != null) tvTotalTeamsCount.setText(String.valueOf(agencies.length()));
            if (tvTotalMembersCount != null) tvTotalMembersCount.setText(String.valueOf(totalMembers));

        } catch (Exception ignored) {}
    }
}
