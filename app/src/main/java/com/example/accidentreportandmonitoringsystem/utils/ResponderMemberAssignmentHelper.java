package com.example.accidentreportandmonitoringsystem.utils;

import android.content.Context;
import android.content.Intent;
import android.widget.Toast;
import androidx.appcompat.app.AlertDialog;
import com.example.accidentreportandmonitoringsystem.ResponderMembersActivity;
import com.example.accidentreportandmonitoringsystem.data.repository.IncidentRepository;
import com.example.accidentreportandmonitoringsystem.remote.ApiClient;
import com.example.accidentreportandmonitoringsystem.remote.SessionManager;
import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Reusable UI helper allowing any Agency Head Account (PNP, Red Cross, Fire Station, Medical Center)
 * to assign an agency member to any accident report, online or offline.
 */
public class ResponderMemberAssignmentHelper {

    public interface AssignmentCompleteListener {
        void onAssigned(String memberName, String memberEmail);
    }

    public static String extractAssignedMemberName(JSONObject report, SessionManager sm, String agencyCode) {
        if (report != null) {
            JSONObject byAgency = report.optJSONObject("assigned_members_by_agency");
            if (byAgency != null && agencyCode != null) {
                JSONObject agObj = byAgency.optJSONObject(agencyCode.toUpperCase(Locale.ROOT));
                if (agObj != null && !agObj.optString("name", "").trim().isEmpty()) {
                    return agObj.optString("name", "").trim();
                }
            }
            String direct = report.optString("assigned_member_name", "").trim();
            if (!direct.isEmpty()) return direct;
        }
        if (sm != null && report != null) {
            String ref = report.optString("incident_reference", report.optString("report_id", ""));
            JSONObject local = sm.getMemberAssignment(ref, agencyCode);
            if (local != null) {
                return local.optString("name", "").trim();
            }
        }
        return "";
    }

    public static void showAssignMemberDialog(
            Context context,
            String reportRef,
            ResponderAgencyConfig agencyConfig,
            AssignmentCompleteListener listener
    ) {
        if (context == null || reportRef == null || reportRef.trim().isEmpty()) return;
        SessionManager sm = new SessionManager(context);
        if (!sm.isAgencyHead()) {
            Toast.makeText(context, "Only an Agency Head Account can assign members to reports.", Toast.LENGTH_SHORT).show();
            return;
        }

        String token = sm.getAuthToken();
        if (token != null && !token.trim().isEmpty() && !token.startsWith("arms_offline_")) {
            new IncidentRepository().getAgencyMembers(token, new ApiClient.ApiCallback() {
                @Override
                public void onSuccess(JSONObject response) {
                    presentPicker(context, sm, reportRef, agencyConfig, response.optJSONArray("members"), listener);
                }

                @Override
                public void onError(int statusCode, String errorMessage) {
                    presentPicker(context, sm, reportRef, agencyConfig, null, listener);
                }
            });
        } else {
            presentPicker(context, sm, reportRef, agencyConfig, null, listener);
        }
    }

    private static void presentPicker(
            Context context,
            SessionManager sm,
            String reportRef,
            ResponderAgencyConfig cfg,
            JSONArray remoteMembers,
            AssignmentCompleteListener listener
    ) {
        List<JSONObject> merged = new ArrayList<>();
        Set<String> seen = new HashSet<>();

        JSONArray[] sources = new JSONArray[]{remoteMembers, sm.getAgencyMembersWithSeeds(cfg.agencyCode)};
        for (JSONArray arr : sources) {
            if (arr == null) continue;
            for (int i = 0; i < arr.length(); i++) {
                JSONObject m = arr.optJSONObject(i);
                if (m == null) continue;
                String email = m.optString("email", "").toLowerCase(Locale.ROOT);
                if (email.isEmpty() || seen.contains(email)) continue;
                seen.add(email);
                merged.add(m);
            }
        }

        if (merged.isEmpty()) {
            new AlertDialog.Builder(context)
                    .setTitle("No Agency Members Found")
                    .setMessage("Create a member account for " + cfg.fullAgencyName + " first.")
                    .setPositiveButton("Create Member", (d, w) ->
                            context.startActivity(new Intent(context, ResponderMembersActivity.class)))
                    .setNegativeButton("Cancel", null)
                    .show();
            return;
        }

        String[] labels = new String[merged.size()];
        for (int i = 0; i < merged.size(); i++) {
            JSONObject m = merged.get(i);
            String name = m.optString("full_name", m.optString("name", "Officer"));
            String rank = m.optString("responder_rank", "MEMBER").toUpperCase(Locale.ROOT);
            String email = m.optString("email", "");
            labels[i] = name + " [" + rank + "]\n" + email;
        }

        new AlertDialog.Builder(context)
                .setTitle("Assign Member to #" + reportRef)
                .setItems(labels, (d, which) -> {
                    JSONObject chosen = merged.get(which);
                    String mId = chosen.optString("id", "");
                    String mName = chosen.optString("full_name", chosen.optString("name", "Officer"));
                    String mEmail = chosen.optString("email", "");

                    sm.saveMemberAssignment(reportRef, cfg.agencyCode, mName, mEmail);
                    sm.appendResponderNote(
                            reportRef,
                            cfg.agencyCode,
                            sm.getUserName(),
                            "Head Account assigned " + mName + " to handle this report."
                    );

                    String token = sm.getAuthToken();
                    if (token != null && !token.trim().isEmpty() && !token.startsWith("arms_offline_")) {
                        new IncidentRepository().assignMemberToReport(reportRef, mId, mName, mEmail, token, new ApiClient.ApiCallback() {
                            @Override
                            public void onSuccess(JSONObject response) {
                                Toast.makeText(context, "Assigned " + mName + " to #" + reportRef, Toast.LENGTH_SHORT).show();
                                if (listener != null) listener.onAssigned(mName, mEmail);
                            }

                            @Override
                            public void onError(int statusCode, String errorMessage) {
                                Toast.makeText(context, "Assigned " + mName + " locally (" + errorMessage + ")", Toast.LENGTH_SHORT).show();
                                if (listener != null) listener.onAssigned(mName, mEmail);
                            }
                        });
                    } else {
                        Toast.makeText(context, "Assigned " + mName + " to #" + reportRef, Toast.LENGTH_SHORT).show();
                        if (listener != null) listener.onAssigned(mName, mEmail);
                    }
                })
                .setNeutralButton("+ New Member", (d, w) ->
                        context.startActivity(new Intent(context, ResponderMembersActivity.class)))
                .setNegativeButton("Cancel", null)
                .show();
    }
}
