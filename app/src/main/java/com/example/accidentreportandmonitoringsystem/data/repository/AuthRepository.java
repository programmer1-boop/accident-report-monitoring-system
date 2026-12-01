package com.example.accidentreportandmonitoringsystem.data.repository;

import com.example.accidentreportandmonitoringsystem.remote.ApiClient;
import org.json.JSONObject;

public class AuthRepository {

    public void login(String emailOrPhone, String password, ApiClient.ApiCallback callback) {
        loginCitizen(emailOrPhone, password, null, callback);
    }

    public void loginCitizen(String emailOrPhone, String password, String fcmToken, ApiClient.ApiCallback callback) {
        try {
            JSONObject payload = new JSONObject();
            payload.put("email", emailOrPhone);
            payload.put("password", password);
            if (fcmToken != null && !fcmToken.trim().isEmpty()) {
                payload.put("fcm_token", fcmToken.trim());
            }
            ApiClient.post("/auth/login", payload, null, callback);
        } catch (Exception e) {
            callback.onError(400, e.getMessage());
        }
    }

    public void loginResponder(String emailOrPhone, String password, String fcmToken, ApiClient.ApiCallback callback) {
        try {
            JSONObject payload = new JSONObject();
            payload.put("email", emailOrPhone);
            payload.put("password", password);
            if (fcmToken != null && !fcmToken.trim().isEmpty()) {
                payload.put("fcm_token", fcmToken.trim());
            }
            ApiClient.post("/auth/responder/login", payload, null, callback);
        } catch (Exception e) {
            callback.onError(400, e.getMessage());
        }
    }

    public void registerCitizen(String fullName, String email, String phone, String password, ApiClient.ApiCallback callback) {
        registerCitizen(fullName, email, phone, "", null, password, callback);
    }

    public void registerCitizen(
            String fullName,
            String email,
            String phone,
            String address,
            String fcmToken,
            String password,
            ApiClient.ApiCallback callback
    ) {
        try {
            JSONObject payload = new JSONObject();
            payload.put("full_name", fullName);
            payload.put("email", email);
            if (phone != null && !phone.trim().isEmpty()) {
                payload.put("phone_number", phone.trim());
                payload.put("phone", phone.trim());
            }
            if (address != null && !address.trim().isEmpty()) {
                payload.put("address", address.trim());
            }
            if (fcmToken != null && !fcmToken.trim().isEmpty()) {
                payload.put("fcm_token", fcmToken.trim());
            }
            payload.put("password", password);
            ApiClient.post("/auth/register", payload, null, callback);
        } catch (Exception e) {
            callback.onError(400, e.getMessage());
        }
    }
}
