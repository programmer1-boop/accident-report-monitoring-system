package com.example.accidentreportandmonitoringsystem.data.repository;

import android.util.Base64;
import com.example.accidentreportandmonitoringsystem.remote.ApiClient;
import org.json.JSONArray;
import org.json.JSONObject;

import java.util.List;
import java.util.Map;

public class IncidentRepository {

    public void submitCitizenReport(JSONObject payload, String authToken, ApiClient.ApiCallback callback) {
        byte[] photoBytes = extractPhotoBytes(payload);
        Map<String, String> fields = ApiClient.jsonToFormMap(payload);
        ApiClient.postMultipart("/reports", fields, photoBytes, null, authToken, callback);
    }

    public void getResponderDispatches(String authToken, ApiClient.ApiCallback callback) {
        getResponderDispatches(authToken, false, callback);
    }

    public void getResponderDispatches(String authToken, boolean includeHistory, ApiClient.ApiCallback callback) {
        String path = includeHistory ? "/responder/dispatches?include_history=true" : "/responder/dispatches";
        ApiClient.get(path, authToken, callback);
    }

    public void cancelCitizenReport(String reportId, String reason, String authToken, ApiClient.ApiCallback callback) {
        try {
            JSONObject payload = new JSONObject();
            if (reason != null && !reason.trim().isEmpty()) {
                payload.put("reason", reason.trim());
            }
            ApiClient.patch("/reports/" + reportId + "/cancel", payload, authToken, callback);
        } catch (Exception e) {
            callback.onError(400, e.getMessage());
        }
    }

    public void addIncidentNote(String reportId, String note, String authToken, ApiClient.ApiCallback callback) {
        try {
            JSONObject payload = new JSONObject();
            payload.put("note", note != null ? note.trim() : "");
            ApiClient.post("/reports/" + reportId + "/notes", payload, authToken, callback);
        } catch (Exception e) {
            callback.onError(400, e.getMessage());
        }
    }

    public void getAgencyMembers(String authToken, ApiClient.ApiCallback callback) {
        ApiClient.get("/responder/members", authToken, callback);
    }

    public void createAgencyMember(JSONObject payload, String authToken, ApiClient.ApiCallback callback) {
        ApiClient.post("/responder/members", payload, authToken, callback);
    }

    public void assignMemberToReport(
            String reportRef,
            String memberId,
            String memberName,
            String memberEmail,
            String authToken,
            ApiClient.ApiCallback callback
    ) {
        try {
            JSONObject payload = new JSONObject();
            payload.put("incident_reference", reportRef);
            payload.put("report_id", reportRef);
            if (memberId != null && !memberId.trim().isEmpty()) payload.put("member_id", memberId.trim());
            if (memberName != null && !memberName.trim().isEmpty()) payload.put("member_name", memberName.trim());
            if (memberEmail != null && !memberEmail.trim().isEmpty()) payload.put("member_email", memberEmail.trim());
            ApiClient.post("/responder/assign-member", payload, authToken, callback);
        } catch (Exception e) {
            callback.onError(400, e.getMessage());
        }
    }

    public void verifyOrRejectReport(String reportId, boolean verified, String reason, String authToken, ApiClient.ApiCallback callback) {
        try {
            JSONObject payload = new JSONObject();
            payload.put("verified", verified);
            if (reason != null && !reason.trim().isEmpty()) {
                payload.put("reason", reason.trim());
            }
            ApiClient.patch("/reports/" + reportId + "/verify", payload, authToken, callback);
        } catch (Exception e) {
            callback.onError(400, e.getMessage());
        }
    }

    public void dispatchReportToAgencies(String reportId, List<String> agencies, String authToken, ApiClient.ApiCallback callback) {
        try {
            JSONObject payload = new JSONObject();
            JSONArray arr = new JSONArray();
            if (agencies != null) {
                for (String a : agencies) arr.put(a);
            }
            payload.put("agencies", arr);
            ApiClient.post("/reports/" + reportId + "/dispatch", payload, authToken, callback);
        } catch (Exception e) {
            callback.onError(400, e.getMessage());
        }
    }

    public void updateResponderStatus(String assignmentOrReportId, String newStatus, String declineReason, String authToken, ApiClient.ApiCallback callback) {
        updateResponderStatusWithNotes(assignmentOrReportId, newStatus, null, declineReason, authToken, callback);
    }

    public void updateResponderStatusWithNotes(
            String assignmentOrReportId,
            String newStatus,
            String notes,
            String declineReason,
            String authToken,
            ApiClient.ApiCallback callback
    ) {
        try {
            JSONObject payload = new JSONObject();
            payload.put("assignment_id", assignmentOrReportId);
            if (newStatus != null && !newStatus.trim().isEmpty()) {
                payload.put("new_status", newStatus.trim());
            }
            if (notes != null && !notes.trim().isEmpty()) {
                payload.put("notes", notes.trim());
            }
            if (declineReason != null && !declineReason.trim().isEmpty()) {
                payload.put("decline_reason", declineReason.trim());
            }
            ApiClient.patch("/responses/" + assignmentOrReportId, payload, authToken, callback);
        } catch (Exception e) {
            callback.onError(400, e.getMessage());
        }
    }

    private byte[] extractPhotoBytes(JSONObject payload) {
        if (payload == null) return null;
        String b64 = payload.optString("photo_base64", "").trim();
        if (b64.isEmpty()) return null;
        try {
            String clean = b64.replaceFirst("^data:image/\\w+;base64,", "");
            return Base64.decode(clean, Base64.DEFAULT);
        } catch (Exception e) {
            return null;
        }
    }
}
