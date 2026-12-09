package com.example.accidentreportandmonitoringsystem.remote;

import org.json.JSONArray;
import org.json.JSONObject;

public class ValenciaGlobalUserStore {
    private static final JSONArray registeredUsers = new JSONArray();

    public static synchronized void clearAll() {
        while (registeredUsers.length() > 0) {
            registeredUsers.remove(0);
        }
    }

    public static synchronized void addUser(JSONObject user) {
        try {
            if (user == null) return;
            JSONObject safeUser = new JSONObject(user.toString());
            safeUser.remove("password");
            String email = safeUser.optString("email", "").toLowerCase();
            if (!email.isEmpty()) {
                for (int i = 0; i < registeredUsers.length(); i++) {
                    JSONObject existing = registeredUsers.getJSONObject(i);
                    if (existing.optString("email", "").toLowerCase().equals(email)) {
                        java.util.Iterator<String> keys = safeUser.keys();
                        while (keys.hasNext()) {
                            String k = keys.next();
                            Object val = safeUser.opt(k);
                            if (val != null && !String.valueOf(val).isEmpty()) {
                                existing.put(k, val);
                            }
                        }
                        return;
                    }
                }
            }
            registeredUsers.put(safeUser);
        } catch (Exception ignored) {}
    }

    public static synchronized void updateUserStatus(String email, String newStatus) {
        if (email == null || email.trim().isEmpty() || newStatus == null) return;
        try {
            String lower = email.trim().toLowerCase();
            for (int i = 0; i < registeredUsers.length(); i++) {
                JSONObject u = registeredUsers.optJSONObject(i);
                if (u != null && u.optString("email", "").toLowerCase().equals(lower)) {
                    u.put("status", newStatus);
                    u.put("account_status", newStatus.toUpperCase());
                }
            }
        } catch (Exception ignored) {}
    }

    public static synchronized void removeUser(String email) {
        if (email == null || email.trim().isEmpty()) return;
        try {
            String lower = email.trim().toLowerCase();
            for (int i = registeredUsers.length() - 1; i >= 0; i--) {
                JSONObject u = registeredUsers.optJSONObject(i);
                if (u != null && u.optString("email", "").toLowerCase().equals(lower)) {
                    registeredUsers.remove(i);
                }
            }
        } catch (Exception ignored) {}
    }

    public static synchronized boolean accountExists(String email) {
        try {
            String lowerEmail = email.trim().toLowerCase();
            for (int i = 0; i < registeredUsers.length(); i++) {
                if (registeredUsers.getJSONObject(i).optString("email", "").toLowerCase().equals(lowerEmail)) {
                    return true;
                }
            }
        } catch (Exception ignored) {}
        return false;
    }

    public static synchronized JSONArray getUsers() {
        for (int i = 0; i < registeredUsers.length(); i++) {
            JSONObject user = registeredUsers.optJSONObject(i);
            if (user != null) user.remove("password");
        }
        return registeredUsers;
    }
}
