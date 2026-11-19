package com.example.accidentreportandmonitoringsystem.remote;

import org.json.JSONArray;
import org.json.JSONObject;

public class ValenciaGlobalUserStore {
    private static final JSONArray registeredUsers = new JSONArray();

    static {
        // Pre-seed default ARMS accounts so they never disappear on app restart/rerun
        try {
            JSONObject admin = new JSONObject();
            admin.put("name", "System Administrator");
            admin.put("email", "admin@arms.gov.ph");
            admin.put("role", "ADMIN");
            admin.put("status", "Active");
            admin.put("agency", "CDRRMO");
            registeredUsers.put(admin);

            JSONObject disp = new JSONObject();
            disp.put("name", "Emergency Dispatcher");
            disp.put("email", "dispatcher@arms.gov.ph");
            disp.put("role", "DISPATCHER");
            disp.put("status", "Active");
            disp.put("agency", "CDRRMO");
            registeredUsers.put(disp);

            JSONObject citizen = new JSONObject();
            citizen.put("name", "ARMS Citizen");
            citizen.put("email", "citizen@arms.gov.ph");
            citizen.put("role", "CITIZEN");
            citizen.put("status", "Active");
            citizen.put("agency", "General");
            registeredUsers.put(citizen);
        } catch (Exception ignored) {}
    }

    public static synchronized void clearAll() {
        while (registeredUsers.length() > 0) {
            registeredUsers.remove(0);
        }
    }

    public static synchronized void addUser(JSONObject user) {
        try {
            String email = user.optString("email", "").toLowerCase();
            if (!email.isEmpty()) {
                for (int i = 0; i < registeredUsers.length(); i++) {
                    if (registeredUsers.getJSONObject(i).optString("email", "").toLowerCase().equals(email)) {
                        return; // Already exists
                    }
                }
            }
            registeredUsers.put(user);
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
        return registeredUsers;
    }
}
