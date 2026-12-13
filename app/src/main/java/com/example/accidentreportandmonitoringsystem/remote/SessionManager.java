package com.example.accidentreportandmonitoringsystem.remote;

import android.content.Context;
import android.content.SharedPreferences;
import android.net.Uri;
import android.os.Environment;
import com.example.accidentreportandmonitoringsystem.BuildConfig;
import org.json.JSONArray;
import org.json.JSONObject;

import java.io.File;
import java.io.IOException;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

public class SessionManager {

    private static final String PREF_NAME = "arms_secure_session";
    private static final String KEY_AUTH_TOKEN = "jwt_auth_token";
    private static final String KEY_USER_ID = "user_id";
    private static final String KEY_USER_ROLE = "user_role";
    private static final String KEY_USER_NAME = "user_full_name";
    private static final String KEY_USER_EMAIL = "user_email";
    private static final String KEY_USER_PHONE = "user_phone";
    private static final String KEY_USER_ADDRESS = "user_address";
    private static final String KEY_USER_AGENCY = "user_agency";
    private static final String KEY_FCM_TOKEN = "fcm_device_token";
    private static final String KEY_GUEST_TRACKING_TOKEN = "guest_tracking_token";
    private static final String KEY_PROFILE_IMAGE_URI = "profile_image_uri";
    private static final String KEY_LOCAL_REPORTS = "local_submitted_reports";
    private static final String KEY_RESOLVED_HISTORY = "resolved_response_history";
    private static final String KEY_RESOLVED_REFS = "resolved_incident_refs";
    private static final String KEY_HAS_READ_ALERTS = "has_read_alerts";
    private static final String KEY_ALERTS_HISTORY = "citizen_notifications_history";
    private static final String KEY_REGISTERED_USERS_JSON = "registered_users_json";
    private static final String KEY_PENDING_SYNC_REPORTS = "pending_sync_reports_queue";
    private static final String KEY_RESPONDER_ON_DUTY = "responder_on_duty";
    private static final String KEY_RESPONDER_RANK = "responder_rank";
    private static final String KEY_RESPONDER_NOTES_MAP = "responder_notes_map_json";
    private static final String KEY_RESPONDER_CHECKLIST_MAP = "responder_checklist_map_json";
    private static final String KEY_MEMBER_ASSIGNMENTS_MAP = "responder_member_assignments_json";
    private static final String KEY_ICE_NAME = "citizen_ice_contact_name";
    private static final String KEY_ICE_PHONE = "citizen_ice_contact_phone";
    private static final String KEY_BLOOD_TYPE = "citizen_blood_type";
    private static final String KEY_MEDICAL_NOTES = "citizen_medical_notes";
    private static final String KEY_USER_FIRST_NAME = "user_first_name";
    private static final String KEY_USER_MIDDLE_NAME = "user_middle_name";
    private static final String KEY_USER_LAST_NAME = "user_last_name";
    private static final String KEY_USER_AGE = "user_age";
    private static final String KEY_USER_GENDER = "user_gender";
    private static final String KEY_USER_BARANGAY = "user_barangay";
    private static final String KEY_USER_STREET = "user_street";
    private static final String KEY_USER_CITY = "user_city";
    private static final String KEY_USER_REGION = "user_region";

    private final Context context;
    private final SharedPreferences pref;
    private final SharedPreferences.Editor editor;

    public SessionManager(Context context) {
        this.context = context.getApplicationContext();
        this.pref = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE);
        this.editor = pref.edit();
        getRegisteredUsers();
    }

    public void saveRegisteredUser(JSONObject userObj) {
        try {
            if (userObj == null) return;
            JSONObject safeUser = new JSONObject(userObj.toString());
            safeUser.remove("password");
            JSONArray users = getRegisteredUsers();
            String email = safeUser.optString("email", "").toLowerCase();
            boolean exists = false;
            for (int i = 0; i < users.length(); i++) {
                JSONObject existing = users.getJSONObject(i);
                if (!email.isEmpty() && existing.optString("email", "").toLowerCase().equals(email)) {
                    java.util.Iterator<String> keys = safeUser.keys();
                    while (keys.hasNext()) {
                        String k = keys.next();
                        Object val = safeUser.opt(k);
                        if (val != null && !String.valueOf(val).isEmpty()) {
                            existing.put(k, val);
                        }
                    }
                    exists = true;
                    break;
                }
            }
            if (!exists) {
                users.put(safeUser);
            }
            editor.putString(KEY_REGISTERED_USERS_JSON, users.toString());
            editor.apply();
            ValenciaGlobalUserStore.addUser(safeUser);
        } catch (Exception ignored) {}
    }

    public void updateRegisteredUserStatus(String email, String newStatus) {
        if (email == null || email.trim().isEmpty() || newStatus == null) return;
        try {
            String lower = email.trim().toLowerCase(Locale.ROOT);
            JSONArray users = getRegisteredUsers();
            for (int i = 0; i < users.length(); i++) {
                JSONObject u = users.optJSONObject(i);
                if (u != null && u.optString("email", "").toLowerCase(Locale.ROOT).equals(lower)) {
                    u.put("status", newStatus);
                    u.put("account_status", newStatus.toUpperCase(Locale.ROOT));
                }
            }
            editor.putString(KEY_REGISTERED_USERS_JSON, users.toString());
            editor.apply();
            ValenciaGlobalUserStore.updateUserStatus(email, newStatus);
        } catch (Exception ignored) {}
    }

    public void removeRegisteredUser(String email) {
        if (email == null || email.trim().isEmpty()) return;
        try {
            String lower = email.trim().toLowerCase(Locale.ROOT);
            JSONArray users = getRegisteredUsers();
            JSONArray updated = new JSONArray();
            for (int i = 0; i < users.length(); i++) {
                JSONObject u = users.optJSONObject(i);
                if (u != null && !u.optString("email", "").toLowerCase(Locale.ROOT).equals(lower)) {
                    updated.put(u);
                }
            }
            editor.putString(KEY_REGISTERED_USERS_JSON, updated.toString());
            editor.apply();
            ValenciaGlobalUserStore.removeUser(email);
        } catch (Exception ignored) {}
    }

    public JSONArray getRegisteredUsers() {
        try {
            String json = pref.getString(KEY_REGISTERED_USERS_JSON, "[]");
            JSONArray arr = new JSONArray(json);
            boolean removedCachedPasswords = false;
            for (int i = 0; i < arr.length(); i++) {
                JSONObject user = arr.optJSONObject(i);
                if (user == null) continue;
                if (user.has("password")) {
                    user.remove("password");
                    removedCachedPasswords = true;
                }
                ValenciaGlobalUserStore.addUser(user);
            }
            if (removedCachedPasswords) {
                editor.putString(KEY_REGISTERED_USERS_JSON, arr.toString());
                editor.apply();
            }
            return arr;
        } catch (Exception e) {
            return new JSONArray();
        }
    }

    public boolean isLoggedIn() {
        String token = getAuthToken();
        return token != null && !token.trim().isEmpty();
    }

    public void saveAuthToken(String token) {
        if (!BuildConfig.DEBUG && token != null && token.startsWith("arms_offline_")) {
            editor.remove(KEY_AUTH_TOKEN).apply();
            return;
        }
        editor.putString(KEY_AUTH_TOKEN, token);
        editor.apply();
    }

    public String getAuthToken() {
        String token = pref.getString(KEY_AUTH_TOKEN, null);
        if (!BuildConfig.DEBUG && token != null && token.startsWith("arms_offline_")) {
            editor.remove(KEY_AUTH_TOKEN).apply();
            return null;
        }
        return token;
    }

    public void saveUserId(String userId) {
        editor.putString(KEY_USER_ID, userId != null ? userId.trim() : "");
        editor.apply();
    }

    public String getUserId() {
        return pref.getString(KEY_USER_ID, "");
    }

    public void saveUserRole(String role) {
        editor.putString(KEY_USER_ROLE, role);
        editor.apply();
    }

    public String getUserRole() {
        return pref.getString(KEY_USER_ROLE, "CITIZEN");
    }

    public void saveUserName(String name) {
        editor.putString(KEY_USER_NAME, name);
        editor.apply();
    }

    public String getUserName() {
        return pref.getString(KEY_USER_NAME, "ARMS User");
    }

    public void saveUserFirstName(String firstName) {
        editor.putString(KEY_USER_FIRST_NAME, firstName != null ? firstName.trim() : "").apply();
    }
    public String getUserFirstName() {
        return pref.getString(KEY_USER_FIRST_NAME, "");
    }

    public void saveUserMiddleName(String middleName) {
        editor.putString(KEY_USER_MIDDLE_NAME, middleName != null ? middleName.trim() : "").apply();
    }
    public String getUserMiddleName() {
        return pref.getString(KEY_USER_MIDDLE_NAME, "");
    }

    public void saveUserLastName(String lastName) {
        editor.putString(KEY_USER_LAST_NAME, lastName != null ? lastName.trim() : "").apply();
    }
    public String getUserLastName() {
        return pref.getString(KEY_USER_LAST_NAME, "");
    }

    public void saveUserAge(String age) {
        editor.putString(KEY_USER_AGE, age != null ? age.trim() : "").apply();
    }
    public String getUserAge() {
        return pref.getString(KEY_USER_AGE, "");
    }

    public void saveUserGender(String gender) {
        editor.putString(KEY_USER_GENDER, gender != null ? gender.trim() : "").apply();
    }
    public String getUserGender() {
        return pref.getString(KEY_USER_GENDER, "");
    }

    public void saveUserBarangay(String barangay) {
        editor.putString(KEY_USER_BARANGAY, barangay != null ? barangay.trim() : "").apply();
    }
    public String getUserBarangay() {
        return pref.getString(KEY_USER_BARANGAY, "");
    }

    public void saveUserStreet(String street) {
        editor.putString(KEY_USER_STREET, street != null ? street.trim() : "").apply();
    }
    public String getUserStreet() {
        return pref.getString(KEY_USER_STREET, "");
    }

    public void saveUserCity(String city) {
        editor.putString(KEY_USER_CITY, city != null ? city.trim() : "").apply();
    }
    public String getUserCity() {
        return pref.getString(KEY_USER_CITY, "Valencia City");
    }

    public void saveUserRegion(String region) {
        editor.putString(KEY_USER_REGION, region != null ? region.trim() : "").apply();
    }
    public String getUserRegion() {
        return pref.getString(KEY_USER_REGION, "Bukidnon (Region X)");
    }

    public void saveUserEmail(String email) {
        editor.putString(KEY_USER_EMAIL, email);
        editor.apply();
    }

    public String getUserEmail() {
        return pref.getString(KEY_USER_EMAIL, "user@arms.gov.ph");
    }

    public void saveUserPhone(String phone) {
        editor.putString(KEY_USER_PHONE, phone);
        editor.apply();
    }

    public void saveUserAddress(String address) {
        editor.putString(KEY_USER_ADDRESS, address);
        editor.apply();
    }

    public String getUserAddress() {
        return pref.getString(KEY_USER_ADDRESS, "");
    }

    public void saveEmergencyContact(String name, String phone) {
        editor.putString(KEY_ICE_NAME, name != null ? name.trim() : "");
        editor.putString(KEY_ICE_PHONE, phone != null ? phone.trim() : "");
        editor.apply();
    }

    public String getEmergencyContactName() {
        return pref.getString(KEY_ICE_NAME, "");
    }

    public String getEmergencyContactPhone() {
        return pref.getString(KEY_ICE_PHONE, "");
    }

    public void saveMedicalInfo(String bloodType, String medicalNotes) {
        editor.putString(KEY_BLOOD_TYPE, bloodType != null ? bloodType.trim() : "");
        editor.putString(KEY_MEDICAL_NOTES, medicalNotes != null ? medicalNotes.trim() : "");
        editor.apply();
    }

    public String getBloodType() {
        return pref.getString(KEY_BLOOD_TYPE, "");
    }

    public String getMedicalNotes() {
        return pref.getString(KEY_MEDICAL_NOTES, "");
    }

    public void saveFcmToken(String fcmToken) {
        editor.putString(KEY_FCM_TOKEN, fcmToken);
        editor.apply();
    }

    public String getFcmToken() {
        return pref.getString(KEY_FCM_TOKEN, null);
    }

    public String getUserPhone() {
        return pref.getString(KEY_USER_PHONE, "09123456789");
    }

    public void saveUserAgency(String agency) {
        editor.putString(KEY_USER_AGENCY, agency);
        editor.apply();
    }

    public String getUserAgency() {
        return pref.getString(KEY_USER_AGENCY, "General");
    }

    public void saveResponderRank(String rank) {
        String normalized = (rank != null && "MEMBER".equalsIgnoreCase(rank.trim())) ? "MEMBER" : "HEAD";
        editor.putString(KEY_RESPONDER_RANK, normalized);
        editor.apply();
    }

    public String getResponderRank() {
        return pref.getString(KEY_RESPONDER_RANK, "HEAD");
    }

    public boolean isAgencyHead() {
        String role = getUserRole();
        if ("SUPER_ADMIN".equalsIgnoreCase(role) || "ADMIN".equalsIgnoreCase(role)) return true;
        return !"MEMBER".equalsIgnoreCase(getResponderRank());
    }

    public void saveGuestTrackingToken(String token) {
        editor.putString(KEY_GUEST_TRACKING_TOKEN, token);
        editor.apply();
    }

    public String getGuestTrackingToken() {
        return pref.getString(KEY_GUEST_TRACKING_TOKEN, null);
    }

    public void saveProfileImageUri(String uri) {
        editor.putString(KEY_PROFILE_IMAGE_URI, uri);
        editor.apply();
    }

    public String getProfileImageUri() {
        return pref.getString(KEY_PROFILE_IMAGE_URI, null);
    }

    public void saveLocalReport(JSONObject report) {
        try {
            JSONArray reports = getLocalReports();
            JSONArray newReports = new JSONArray();
            JSONObject ownedReport = new JSONObject(report.toString());
            if (ownedReport.optString("reporter_email", "").trim().isEmpty()) {
                ownedReport.put("reporter_email", getUserEmail().trim());
            }
            newReports.put(ownedReport);
            for (int i = 0; i < reports.length(); i++) {
                newReports.put(reports.getJSONObject(i));
            }
            editor.putString(KEY_LOCAL_REPORTS, newReports.toString());
            editor.apply();
        } catch (Exception ignored) {}
    }

    public void saveLocalReportWithMedia(String type, String ref, String location, String desc, String status, double lat, double lng, String photoB64, boolean hasVideo, String videoUri) {
        saveLocalReportWithFullDetails(type, ref, location, desc, status, lat, lng, photoB64, hasVideo, videoUri, 1, 1, 0);
    }

    public void saveLocalReportWithFullDetails(String type, String ref, String location, String desc, String status, double lat, double lng, String photoB64, boolean hasVideo, String videoUri, int vehicles, int people, int injured) {
        saveLocalReportWithFullDetails(type, ref, location, desc, status, lat, lng, photoB64, hasVideo, videoUri, vehicles, people, injured, new JSONArray());
    }

    public void saveLocalReportWithFullDetails(String type, String ref, String location, String desc, String status, double lat, double lng, String photoB64, boolean hasVideo, String videoUri, int vehicles, int people, int injured, JSONArray evidenceMedia) {
        try {
            JSONObject rep = new JSONObject();
            rep.put("incident_type", type);
            rep.put("incident_reference", ref);
            rep.put("landmark_address", location);
            rep.put("description", desc);
            rep.put("current_status", status);
            rep.put("latitude", lat);
            rep.put("longitude", lng);
            rep.put("number_of_vehicles", vehicles);
            rep.put("number_of_people", people);
            rep.put("number_of_injured", injured);
            rep.put("reporter_name", getUserName());
            rep.put("reporter_email", getUserEmail().trim());
            rep.put("reporter_phone", getUserPhone());
            rep.put("photo_base64", photoB64);
            rep.put("has_video", hasVideo);
            rep.put("video_uri", videoUri);
            rep.put("evidence_media", evidenceMedia != null ? new JSONArray(evidenceMedia.toString()) : new JSONArray());
            rep.put("timestamp_millis", System.currentTimeMillis());
            rep.put("created_at", new SimpleDateFormat("hh:mm a", Locale.getDefault()).format(new Date()));
            saveLocalReport(rep);
            ValenciaGlobalIncidentStore.addReport(rep);
        } catch (Exception ignored) {}
    }

    public JSONArray getLocalReports() {
        try {
            String json = pref.getString(KEY_LOCAL_REPORTS, "[]");
            return new JSONArray(json);
        } catch (Exception e) {
            return new JSONArray();
        }
    }

    public JSONArray getLocalReportsForCurrentUser() {
        String email = getUserEmail();
        JSONArray allLocal = getLocalReports();
        if (email == null || email.trim().isEmpty()) {
            return allLocal;
        }
        JSONArray filtered = filterReportsByReporterEmail(allLocal, email);
        if (filtered.length() == 0 && allLocal.length() > 0) {
            return allLocal;
        }
        return filtered;
    }

    public void clearLocalReportsAndPendingSync() {
        JSONArray localReports = getLocalReports();
        for (int i = 0; i < localReports.length(); i++) {
            JSONObject report = localReports.optJSONObject(i);
            if (report == null) continue;
            JSONArray media = report.optJSONArray("evidence_media");
            if (media != null) {
                for (int j = 0; j < media.length(); j++) {
                    JSONObject item = media.optJSONObject(j);
                    if (item != null) deleteOwnedReportMedia(item.optString("uri", ""));
                }
            }
            deleteOwnedReportMedia(report.optString("video_uri", ""));
        }
        editor.putString(KEY_LOCAL_REPORTS, "[]");
        editor.putString(KEY_PENDING_SYNC_REPORTS, "[]");
        editor.apply();
        ValenciaGlobalIncidentStore.clearReports();
    }

    private void deleteOwnedReportMedia(String uriValue) {
        Uri uri = Uri.parse(uriValue);
        if (!"file".equalsIgnoreCase(uri.getScheme()) || uri.getPath() == null) return;
        File file = new File(uri.getPath());
        File[] ownedDirectories = new File[]{
                context.getExternalFilesDir(Environment.DIRECTORY_PICTURES),
                context.getExternalFilesDir(Environment.DIRECTORY_MOVIES),
                new File(context.getFilesDir(), "pictures"),
                new File(context.getFilesDir(), "movies")
        };
        try {
            String filePath = file.getCanonicalPath();
            for (File directory : ownedDirectories) {
                if (directory == null) continue;
                String directoryPath = directory.getCanonicalPath() + File.separator;
                if (filePath.startsWith(directoryPath)) {
                    if (file.exists() && !file.delete()) {
                        android.util.Log.w("SessionManager", "Could not delete report media file: " + filePath);
                    }
                    return;
                }
            }
        } catch (IOException e) {
            android.util.Log.w("SessionManager", "Could not validate report media file before clearing.", e);
        }
    }

    static JSONArray filterReportsByReporterEmail(JSONArray reports, String email) {
        JSONArray ownedReports = new JSONArray();
        if (reports == null || email == null || email.trim().isEmpty()) return ownedReports;

        String normalizedEmail = email.trim().toLowerCase(Locale.ROOT);
        for (int i = 0; i < reports.length(); i++) {
            JSONObject report = reports.optJSONObject(i);
            if (report != null && normalizedEmail.equals(
                    report.optString("reporter_email", "").trim().toLowerCase(Locale.ROOT))) {
                ownedReports.put(report);
            }
        }
        return ownedReports;
    }

    public void updateLocalReportStatus(String ref, String newStatus) {
        try {
            JSONArray reports = getLocalReports();
            JSONArray updated = new JSONArray();
            for (int i = 0; i < reports.length(); i++) {
                JSONObject obj = reports.getJSONObject(i);
                if (obj.optString("incident_reference").equals(ref)) {
                    obj.put("current_status", newStatus);
                }
                updated.put(obj);
            }
            editor.putString(KEY_LOCAL_REPORTS, updated.toString());
            editor.apply();
        } catch (Exception ignored) {}
    }

    public void updateLocalReportAssignedResponders(String ref, String assignedResponders) {
        try {
            JSONArray reports = getLocalReports();
            JSONArray updated = new JSONArray();
            for (int i = 0; i < reports.length(); i++) {
                JSONObject obj = reports.getJSONObject(i);
                if (obj.optString("incident_reference").equals(ref)) {
                    obj.put("assigned_responders", assignedResponders);
                }
                updated.put(obj);
            }
            editor.putString(KEY_LOCAL_REPORTS, updated.toString());
            editor.apply();
        } catch (Exception ignored) {}
    }

    public void saveResolvedReportToHistory(JSONObject report) {
        try {
            JSONArray history = getResolvedHistory();
            String ref = report.optString("incident_reference", "");
            JSONArray newHistory = new JSONArray();
            newHistory.put(report);
            for (int i = 0; i < history.length(); i++) {
                JSONObject item = history.getJSONObject(i);
                if (!item.optString("incident_reference", "").equals(ref)) {
                    newHistory.put(item);
                }
            }
            editor.putString(KEY_RESOLVED_HISTORY, newHistory.toString());
            editor.apply();
        } catch (Exception ignored) {}
    }

    public void saveResolvedHistory(JSONObject report) {
        saveResolvedReportToHistory(report);
    }

    public JSONArray getResolvedHistory() {
        try {
            String json = pref.getString(KEY_RESOLVED_HISTORY, "[]");
            return new JSONArray(json);
        } catch (Exception e) {
            return new JSONArray();
        }
    }

    public boolean isIncidentResolved(String ref) {
        try {
            JSONArray history = getResolvedHistory();
            for (int i = 0; i < history.length(); i++) {
                if (history.getJSONObject(i).optString("incident_reference", "").equals(ref)) {
                    return true;
                }
            }
        } catch (Exception ignored) {}
        return false;
    }

    public void markIncidentResolved(String ref) {
        try {
            JSONArray reports = getLocalReports();
            for (int i = 0; i < reports.length(); i++) {
                JSONObject obj = reports.getJSONObject(i);
                if (obj.optString("incident_reference", "").equals(ref)) {
                    obj.put("current_status", "RESOLVED");
                    saveResolvedHistory(obj);
                }
            }
            updateLocalReportStatus(ref, "RESOLVED");
            ValenciaGlobalIncidentStore.resolveReport(ref);
        } catch (Exception ignored) {}
    }

    public void saveHasReadAlerts(boolean read) {
        editor.putBoolean(KEY_HAS_READ_ALERTS, read);
        editor.apply();
    }

    public boolean getHasReadAlerts() {
        return pref.getBoolean(KEY_HAS_READ_ALERTS, false);
    }

    public boolean hasReadAlerts() {
        return getHasReadAlerts();
    }

    public void saveNotificationHistory(JSONArray alerts) {
        editor.putString(KEY_ALERTS_HISTORY, alerts.toString());
        editor.apply();
    }

    public void saveAlertNotification(JSONObject notif) {
        try {
            JSONArray history = getNotificationHistory();
            JSONArray newHistory = new JSONArray();
            newHistory.put(notif);
            for (int i = 0; i < history.length(); i++) {
                newHistory.put(history.getJSONObject(i));
            }
            editor.putString(KEY_ALERTS_HISTORY, newHistory.toString());
            editor.apply();
        } catch (Exception ignored) {}
    }

    public JSONArray getNotificationHistory() {
        try {
            String json = pref.getString(KEY_ALERTS_HISTORY, "[]");
            return new JSONArray(json);
        } catch (Exception e) {
            return new JSONArray();
        }
    }

    public JSONArray getAlertNotifications() {
        return getNotificationHistory();
    }

    public void updateLocalReportSyncStatus(String ref, String syncStatus) {
        try {
            JSONArray reports = getLocalReports();
            JSONArray updated = new JSONArray();
            for (int i = 0; i < reports.length(); i++) {
                JSONObject obj = reports.getJSONObject(i);
                if (obj.optString("incident_reference").equals(ref)) {
                    obj.put("sync_status", syncStatus);
                }
                updated.put(obj);
            }
            editor.putString(KEY_LOCAL_REPORTS, updated.toString());
            editor.apply();
        } catch (Exception ignored) {}
    }

    public void enqueuePendingSyncReport(String idempotencyKey, String ref, String endpoint, JSONObject payload, String authToken) {
        try {
            JSONArray queue = getPendingSyncReports();
            for (int i = 0; i < queue.length(); i++) {
                if (queue.getJSONObject(i).optString("idempotency_key", "").equals(idempotencyKey)) {
                    return;
                }
            }
            JSONObject item = new JSONObject();
            item.put("idempotency_key", idempotencyKey);
            item.put("incident_reference", ref);
            item.put("endpoint", endpoint);
            item.put("payload", payload);
            item.put("auth_token", authToken != null ? authToken : "");
            item.put("queued_at", System.currentTimeMillis());
            queue.put(item);
            editor.putString(KEY_PENDING_SYNC_REPORTS, queue.toString());
            editor.apply();
            updateLocalReportSyncStatus(ref, "PENDING_SYNC");
        } catch (Exception ignored) {}
    }

    public JSONArray getPendingSyncReports() {
        try {
            String json = pref.getString(KEY_PENDING_SYNC_REPORTS, "[]");
            return new JSONArray(json);
        } catch (Exception e) {
            return new JSONArray();
        }
    }

    public void removePendingSyncReport(String idempotencyKey) {
        try {
            JSONArray queue = getPendingSyncReports();
            JSONArray updated = new JSONArray();
            for (int i = 0; i < queue.length(); i++) {
                JSONObject obj = queue.getJSONObject(i);
                if (!obj.optString("idempotency_key", "").equals(idempotencyKey)) {
                    updated.put(obj);
                }
            }
            editor.putString(KEY_PENDING_SYNC_REPORTS, updated.toString());
            editor.apply();
        } catch (Exception ignored) {}
    }

    public void saveResponderOnDuty(boolean onDuty) {
        editor.putBoolean(KEY_RESPONDER_ON_DUTY, onDuty);
        editor.apply();
    }

    public boolean isResponderOnDuty() {
        return pref.getBoolean(KEY_RESPONDER_ON_DUTY, true);
    }

    public void appendResponderNote(String ref, String agency, String officerName, String noteText) {
        if (ref == null || ref.trim().isEmpty() || noteText == null || noteText.trim().isEmpty()) return;
        try {
            JSONObject map = new JSONObject(pref.getString(KEY_RESPONDER_NOTES_MAP, "{}"));
            JSONArray notesArr = map.optJSONArray(ref);
            if (notesArr == null) notesArr = new JSONArray();
            JSONObject entry = new JSONObject();
            entry.put("agency", agency != null ? agency : "RESPONDER");
            entry.put("author", officerName != null ? officerName : "Responder");
            entry.put("note", noteText.trim());
            entry.put("timestamp", new SimpleDateFormat("MMM dd, hh:mm a", Locale.getDefault()).format(new Date()));
            JSONArray updated = new JSONArray();
            updated.put(entry);
            for (int i = 0; i < notesArr.length(); i++) {
                updated.put(notesArr.getJSONObject(i));
            }
            map.put(ref, updated);
            editor.putString(KEY_RESPONDER_NOTES_MAP, map.toString());
            editor.apply();
            ValenciaGlobalIncidentStore.appendResponderNote(ref, entry);
        } catch (Exception ignored) {}
    }

    public JSONArray getResponderNotes(String ref) {
        if (ref == null || ref.trim().isEmpty()) return new JSONArray();
        try {
            JSONObject map = new JSONObject(pref.getString(KEY_RESPONDER_NOTES_MAP, "{}"));
            JSONArray localNotes = map.optJSONArray(ref);
            if (localNotes != null && localNotes.length() > 0) {
                return localNotes;
            }
        } catch (Exception ignored) {}
        return ValenciaGlobalIncidentStore.getResponderNotes(ref);
    }

    public void saveResponderChecklist(String ref, String agency, boolean item1, boolean item2, boolean item3, boolean item4) {
        if (ref == null || ref.trim().isEmpty()) return;
        try {
            JSONObject map = new JSONObject(pref.getString(KEY_RESPONDER_CHECKLIST_MAP, "{}"));
            JSONObject state = new JSONObject();
            state.put("c1", item1);
            state.put("c2", item2);
            state.put("c3", item3);
            state.put("c4", item4);
            map.put(ref + "_" + (agency != null ? agency : "GEN"), state);
            editor.putString(KEY_RESPONDER_CHECKLIST_MAP, map.toString());
            editor.apply();
        } catch (Exception ignored) {}
    }

    public JSONObject getResponderChecklist(String ref, String agency) {
        if (ref == null || ref.trim().isEmpty()) return new JSONObject();
        try {
            JSONObject map = new JSONObject(pref.getString(KEY_RESPONDER_CHECKLIST_MAP, "{}"));
            JSONObject state = map.optJSONObject(ref + "_" + (agency != null ? agency : "GEN"));
            return state != null ? state : new JSONObject();
        } catch (Exception e) {
            return new JSONObject();
        }
    }

    public void referIncidentToMedicalCenter(String ref, String fromAgency, String referralNote) {
        if (ref == null || ref.trim().isEmpty()) return;
        try {
            JSONArray reports = getLocalReports();
            JSONArray updated = new JSONArray();
            for (int i = 0; i < reports.length(); i++) {
                JSONObject obj = reports.getJSONObject(i);
                if (obj.optString("incident_reference").equals(ref)) {
                    obj.put("current_status", "REFERRED");
                    obj.put("referred_to", "Valencia Medical Center");
                    obj.put("referred_from", fromAgency != null ? fromAgency : "RED_CROSS");
                    String assigned = obj.optString("assigned_responders", "");
                    if (!assigned.toUpperCase(Locale.ROOT).contains("MEDICAL")) {
                        obj.put("assigned_responders", assigned.isEmpty() ? "MEDICAL_EMS" : assigned + ", MEDICAL_EMS");
                    }
                    saveResolvedReportToHistory(obj);
                }
                updated.put(obj);
            }
            editor.putString(KEY_LOCAL_REPORTS, updated.toString());
            editor.apply();
            ValenciaGlobalIncidentStore.referReport(ref, fromAgency, "Valencia Medical Center", referralNote);
        } catch (Exception ignored) {}
    }

    public void saveMemberAssignment(String ref, String agencyCode, String memberName, String memberEmail) {
        saveMemberAssignment(ref, agencyCode, "", memberName, memberEmail);
    }

    public void saveMemberAssignment(String ref, String agencyCode, String memberId, String memberName, String memberEmail) {
        if (ref == null || ref.trim().isEmpty()) return;
        try {
            String ag = agencyCode != null ? agencyCode.trim().toUpperCase(Locale.ROOT) : "PNP";
            JSONObject map = new JSONObject(pref.getString(KEY_MEMBER_ASSIGNMENTS_MAP, "{}"));
            JSONObject entry = new JSONObject();
            entry.put("id", memberId != null ? memberId.trim() : "");
            entry.put("name", memberName != null ? memberName : "Assigned Member");
            entry.put("email", memberEmail != null ? memberEmail : "");
            entry.put("agency", ag);
            map.put(ref.trim() + "_" + ag, entry);
            editor.putString(KEY_MEMBER_ASSIGNMENTS_MAP, map.toString());
            editor.apply();
        } catch (Exception ignored) {}
    }

    public JSONObject getMemberAssignment(String ref, String agencyCode) {
        if (ref == null || ref.trim().isEmpty()) return null;
        try {
            String ag = agencyCode != null ? agencyCode.trim().toUpperCase(Locale.ROOT) : "PNP";
            JSONObject map = new JSONObject(pref.getString(KEY_MEMBER_ASSIGNMENTS_MAP, "{}"));
            return map.optJSONObject(ref.trim() + "_" + ag);
        } catch (Exception e) {
            return null;
        }
    }

    public JSONArray getAgencyMembersWithSeeds(String agencyCode) {
        String ag = agencyCode != null ? agencyCode.trim().toUpperCase(Locale.ROOT) : "PNP";
        JSONArray out = new JSONArray();
        java.util.Set<String> seenEmails = new java.util.HashSet<>();

        try {
            JSONObject seedHead = new JSONObject();
            JSONObject seedMember = new JSONObject();
            if (ag.contains("PNP")) {
                seedHead.put("full_name", "PNP Station Head Commander").put("email", "pnp@arms.gov.ph").put("phone_number", "0888281221").put("responder_rank", "HEAD").put("agency_type", "PNP");
                seedMember.put("full_name", "Patrolman Marco Reyes (PNP)").put("email", "pnp.member@arms.gov.ph").put("phone_number", "09171001221").put("responder_rank", "MEMBER").put("agency_type", "PNP");
            } else if (ag.contains("FIRE") || ag.contains("BFP")) {
                seedHead.put("full_name", "Valencia Fire Marshal (Head)").put("email", "fire@arms.gov.ph").put("phone_number", "0888281119").put("responder_rank", "HEAD").put("agency_type", "BFP");
                seedMember.put("full_name", "FO1 Carlo Mendoza (Fire Station)").put("email", "fire.member@arms.gov.ph").put("phone_number", "09171001119").put("responder_rank", "MEMBER").put("agency_type", "BFP");
            } else if (ag.contains("MED")) {
                seedHead.put("full_name", "Medical Center ER Head").put("email", "medical@arms.gov.ph").put("phone_number", "0888285555").put("responder_rank", "HEAD").put("agency_type", "MEDICAL_EMS");
                seedMember.put("full_name", "Dr. Elena Santos (ER Member)").put("email", "medical.member@arms.gov.ph").put("phone_number", "09171005555").put("responder_rank", "MEMBER").put("agency_type", "MEDICAL_EMS");
            } else {
                seedHead.put("full_name", "Red Cross Chapter Head").put("email", "redcross@arms.gov.ph").put("phone_number", "0888281234").put("responder_rank", "HEAD").put("agency_type", "RED_CROSS");
                seedMember.put("full_name", "EMT Sofia Cruz (Red Cross)").put("email", "redcross.member@arms.gov.ph").put("phone_number", "09171001234").put("responder_rank", "MEMBER").put("agency_type", "RED_CROSS");
            }

            JSONArray localUsers = getRegisteredUsers();
            for (int i = 0; i < localUsers.length(); i++) {
                JSONObject u = localUsers.optJSONObject(i);
                if (u == null) continue;
                if ("CITIZEN".equalsIgnoreCase(u.optString("role", ""))) continue;
                String uAg = u.optString("agency_type", u.optString("office_name", "")).toUpperCase(Locale.ROOT);
                boolean match = (ag.contains("PNP") && uAg.contains("PNP"))
                        || ((ag.contains("FIRE") || ag.contains("BFP")) && (uAg.contains("FIRE") || uAg.contains("BFP")))
                        || (ag.contains("MED") && uAg.contains("MED"))
                        || (ag.contains("RED") && uAg.contains("RED"));
                if (!match) continue;
                String em = u.optString("email", "").toLowerCase(Locale.ROOT);
                if (!em.isEmpty() && !seenEmails.contains(em)) {
                    seenEmails.add(em);
                    JSONObject norm = new JSONObject();
                    norm.put("id", u.optString("id", ""));
                    norm.put("full_name", u.optString("full_name", u.optString("name", em)));
                    norm.put("email", em);
                    norm.put("phone_number", u.optString("phone_number", u.optString("phone", "")));
                    norm.put("responder_rank", u.optString("responder_rank", "MEMBER"));
                    norm.put("agency_type", ag);
                    out.put(norm);
                }
            }

            for (JSONObject seed : new JSONObject[]{seedMember, seedHead}) {
                String em = seed.optString("email", "").toLowerCase(Locale.ROOT);
                if (!seenEmails.contains(em)) {
                    seenEmails.add(em);
                    out.put(seed);
                }
            }
        } catch (Exception ignored) {}
        return out;
    }

    public void setPrefPushNotifications(boolean enabled) {
        editor.putBoolean("pref_push_notifications", enabled);
        editor.apply();
    }

    public boolean isPrefPushNotifications() {
        return pref.getBoolean("pref_push_notifications", true);
    }

    public void setPrefSoundAlerts(boolean enabled) {
        editor.putBoolean("pref_sound_alerts", enabled);
        editor.apply();
    }

    public boolean isPrefSoundAlerts() {
        return pref.getBoolean("pref_sound_alerts", true);
    }

    public void setPrefLocationSharing(boolean enabled) {
        editor.putBoolean("pref_location_sharing", enabled);
        editor.apply();
    }

    public boolean isPrefLocationSharing() {
        return pref.getBoolean("pref_location_sharing", true);
    }

    public void setAppLanguage(String lang) {
        editor.putString("pref_app_language", lang != null ? lang : "English");
        editor.apply();
    }

    public String getAppLanguage() {
        return pref.getString("pref_app_language", "English");
    }

    public void saveResolutionPhoto(String ref, String photoBase64) {
        if (ref == null || ref.trim().isEmpty() || photoBase64 == null) return;
        try {
            JSONObject map = new JSONObject(pref.getString("resolution_photos_map_json", "{}"));
            map.put(ref.trim(), photoBase64);
            editor.putString("resolution_photos_map_json", map.toString());
            editor.apply();
        } catch (Exception ignored) {}
    }

    public String getResolutionPhoto(String ref) {
        if (ref == null || ref.trim().isEmpty()) return "";
        try {
            JSONObject map = new JSONObject(pref.getString("resolution_photos_map_json", "{}"));
            return map.optString(ref.trim(), "");
        } catch (Exception e) {
            return "";
        }
    }

    public void clearSession() {
        String registeredUsersJson = pref.getString(KEY_REGISTERED_USERS_JSON, "[]");
        String pendingSyncJson = pref.getString(KEY_PENDING_SYNC_REPORTS, "[]");
        String notesMapJson = pref.getString(KEY_RESPONDER_NOTES_MAP, "{}");
        String checklistMapJson = pref.getString(KEY_RESPONDER_CHECKLIST_MAP, "{}");
        String memberAssignJson = pref.getString(KEY_MEMBER_ASSIGNMENTS_MAP, "{}");
        String localReportsJson = pref.getString(KEY_LOCAL_REPORTS, "[]");
        String resolvedHistoryJson = pref.getString(KEY_RESOLVED_HISTORY, "[]");
        String resPhotosJson = pref.getString("resolution_photos_map_json", "{}");
        boolean pushPref = isPrefPushNotifications();
        boolean soundPref = isPrefSoundAlerts();
        boolean locPref = isPrefLocationSharing();
        String langPref = getAppLanguage();
        editor.clear();
        editor.putString(KEY_REGISTERED_USERS_JSON, registeredUsersJson);
        editor.putString(KEY_PENDING_SYNC_REPORTS, pendingSyncJson);
        editor.putString(KEY_RESPONDER_NOTES_MAP, notesMapJson);
        editor.putString(KEY_RESPONDER_CHECKLIST_MAP, checklistMapJson);
        editor.putString(KEY_MEMBER_ASSIGNMENTS_MAP, memberAssignJson);
        editor.putString(KEY_LOCAL_REPORTS, localReportsJson);
        editor.putString(KEY_RESOLVED_HISTORY, resolvedHistoryJson);
        editor.putString("resolution_photos_map_json", resPhotosJson);
        editor.putBoolean("pref_push_notifications", pushPref);
        editor.putBoolean("pref_sound_alerts", soundPref);
        editor.putBoolean("pref_location_sharing", locPref);
        editor.putString("pref_app_language", langPref);
        editor.apply();
    }
}
