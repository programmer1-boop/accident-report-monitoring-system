package com.example.accidentreportandmonitoringsystem.remote;

import android.content.Context;
import org.json.JSONArray;
import org.json.JSONObject;

import java.util.HashSet;
import java.util.Set;

public class ValenciaGlobalIncidentStore {
    private static final JSONArray globalReports = new JSONArray();
    private static final JSONArray resolvedHistory = new JSONArray();
    private static final JSONArray globalNotifications = new JSONArray();
    private static final java.util.Map<String, JSONObject> responderLiveLocations = new java.util.HashMap<>();
    private static final java.util.Map<String, JSONArray> responderNotesByRef = new java.util.HashMap<>();

    public static synchronized void updateResponderLocation(String ref, double lat, double lng, String agency) {
        if (ref == null || ref.trim().isEmpty()) return;
        try {
            JSONObject loc = new JSONObject();
            loc.put("incident_reference", ref);
            loc.put("latitude", lat);
            loc.put("longitude", lng);
            loc.put("agency_type", agency != null ? agency : "RESPONDER");
            loc.put("updated_at", System.currentTimeMillis());
            responderLiveLocations.put(ref, loc);
        } catch (Exception ignored) {}
    }

    public static synchronized JSONObject getResponderLocation(String ref) {
        if (ref == null) return null;
        return responderLiveLocations.get(ref);
    }

    public static synchronized void clearAll() {
        while (globalReports.length() > 0) globalReports.remove(0);
        while (resolvedHistory.length() > 0) resolvedHistory.remove(0);
        while (globalNotifications.length() > 0) globalNotifications.remove(0);
    }

    public static synchronized void addReport(JSONObject report) {
        try {
            String ref = report.optString("incident_reference", "");
            if (!ref.isEmpty()) {
                for (int i = 0; i < globalReports.length(); i++) {
                    if (globalReports.getJSONObject(i).optString("incident_reference", "").equals(ref)) {
                        return; // Already exists, prevent duplicate!
                    }
                }
            }

            JSONArray newArr = new JSONArray();
            newArr.put(report);
            for (int i = 0; i < globalReports.length(); i++) {
                newArr.put(globalReports.getJSONObject(i));
            }
            while (globalReports.length() > 0) {
                globalReports.remove(0);
            }
            for (int i = 0; i < newArr.length(); i++) {
                globalReports.put(newArr.getJSONObject(i));
            }
        } catch (Exception ignored) {}
    }

    public static synchronized JSONArray getReports() {
        return globalReports;
    }

    public static synchronized JSONArray getAllReportsCombined(Context context) {
        JSONArray combined = new JSONArray();
        Set<String> seenRefs = new HashSet<>();

        try {
            JSONArray globals = getReports();
            for (int i = 0; i < globals.length(); i++) {
                JSONObject r = globals.optJSONObject(i);
                if (r != null) {
                    String ref = r.optString("incident_reference", "");
                    if (!ref.isEmpty() && !seenRefs.contains(ref)) {
                        seenRefs.add(ref);
                        combined.put(r);
                    }
                }
            }

            if (context != null) {
                SessionManager sm = new SessionManager(context);
                JSONArray locals = sm.getLocalReports();
                for (int i = 0; i < locals.length(); i++) {
                    JSONObject r = locals.optJSONObject(i);
                    if (r != null) {
                        String ref = r.optString("incident_reference", "");
                        if (!ref.isEmpty() && !seenRefs.contains(ref)) {
                            seenRefs.add(ref);
                            combined.put(r);
                        }
                    }
                }

                JSONArray resolved = sm.getResolvedHistory();
                for (int i = 0; i < resolved.length(); i++) {
                    JSONObject r = resolved.optJSONObject(i);
                    if (r != null) {
                        String ref = r.optString("incident_reference", "");
                        if (!ref.isEmpty() && !seenRefs.contains(ref)) {
                            seenRefs.add(ref);
                            combined.put(r);
                        }
                    }
                }
            }
        } catch (Exception ignored) {}

        return combined;
    }

    public static synchronized void addNotification(JSONObject notif) {
        try {
            JSONArray newArr = new JSONArray();
            newArr.put(notif);
            for (int i = 0; i < globalNotifications.length(); i++) {
                newArr.put(globalNotifications.getJSONObject(i));
            }
            while (globalNotifications.length() > 0) {
                globalNotifications.remove(0);
            }
            for (int i = 0; i < newArr.length(); i++) {
                globalNotifications.put(newArr.getJSONObject(i));
            }
        } catch (Exception ignored) {}
    }

    public static synchronized JSONArray getNotifications() {
        return globalNotifications;
    }

    public static synchronized void resolveReport(String ref) {
        for (int i = 0; i < globalReports.length(); i++) {
            try {
                JSONObject obj = globalReports.getJSONObject(i);
                if (obj.optString("incident_reference").equals(ref)) {
                    obj.put("current_status", "RESOLVED");
                    resolvedHistory.put(obj);
                }
            } catch (Exception ignored) {}
        }
    }

    public static synchronized JSONArray getResolvedHistory() {
        return resolvedHistory;
    }

    public static synchronized void updateStatus(String ref, String newStatus) {
        for (int i = 0; i < globalReports.length(); i++) {
            try {
                JSONObject obj = globalReports.getJSONObject(i);
                if (obj.optString("incident_reference").equals(ref)) {
                    obj.put("current_status", newStatus);
                    if (newStatus.equalsIgnoreCase("RESOLVED")) {
                        resolvedHistory.put(obj);
                    }
                }
            } catch (Exception ignored) {}
        }
    }

    public static synchronized void updateAssignedResponders(String ref, String assignedResponders) {
        for (int i = 0; i < globalReports.length(); i++) {
            try {
                JSONObject obj = globalReports.getJSONObject(i);
                if (obj.optString("incident_reference").equals(ref)) {
                    obj.put("assigned_responders", assignedResponders);
                }
            } catch (Exception ignored) {}
        }
    }

    public static synchronized void appendResponderNote(String ref, JSONObject noteEntry) {
        if (ref == null || ref.trim().isEmpty() || noteEntry == null) return;
        try {
            JSONArray existing = responderNotesByRef.get(ref);
            JSONArray updated = new JSONArray();
            updated.put(noteEntry);
            if (existing != null) {
                for (int i = 0; i < existing.length(); i++) {
                    updated.put(existing.getJSONObject(i));
                }
            }
            responderNotesByRef.put(ref, updated);
        } catch (Exception ignored) {}
    }

    public static synchronized JSONArray getResponderNotes(String ref) {
        if (ref == null) return new JSONArray();
        JSONArray existing = responderNotesByRef.get(ref);
        return existing != null ? existing : new JSONArray();
    }

    public static synchronized void referReport(String ref, String fromAgency, String toAgency, String referralNote) {
        if (ref == null || ref.trim().isEmpty()) return;
        for (int i = 0; i < globalReports.length(); i++) {
            try {
                JSONObject obj = globalReports.getJSONObject(i);
                if (obj.optString("incident_reference").equals(ref)) {
                    obj.put("current_status", "REFERRED");
                    obj.put("referred_from", fromAgency != null ? fromAgency : "RED_CROSS");
                    obj.put("referred_to", toAgency != null ? toAgency : "Valencia Medical Center");
                    if (referralNote != null && !referralNote.trim().isEmpty()) {
                        obj.put("referral_note", referralNote.trim());
                    }
                    String assigned = obj.optString("assigned_responders", "");
                    if (!assigned.toUpperCase().contains("MEDICAL")) {
                        obj.put("assigned_responders", assigned.isEmpty() ? "MEDICAL_EMS" : assigned + ", MEDICAL_EMS");
                    }
                    resolvedHistory.put(obj);
                }
            } catch (Exception ignored) {}
        }
    }
}
