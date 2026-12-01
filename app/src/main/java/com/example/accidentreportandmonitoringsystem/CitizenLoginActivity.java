package com.example.accidentreportandmonitoringsystem;

import android.content.Intent;
import android.os.Bundle;
import android.widget.TextView;
import android.widget.Toast;
import androidx.appcompat.app.AppCompatActivity;
import com.example.accidentreportandmonitoringsystem.data.repository.AuthRepository;
import com.example.accidentreportandmonitoringsystem.notifications.ArmsFirebaseMessagingService;
import com.example.accidentreportandmonitoringsystem.remote.ApiClient;
import com.example.accidentreportandmonitoringsystem.remote.SessionManager;
import com.example.accidentreportandmonitoringsystem.remote.ValenciaGlobalUserStore;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.textfield.TextInputEditText;
import org.json.JSONObject;

import java.util.Locale;

/**
 * Citizen / Resident Login Activity (Section 4.1).
 * Strictly accepts accounts with the `citizen` role; responder and admin accounts are rejected.
 */
public class CitizenLoginActivity extends AppCompatActivity {

    private SessionManager sessionManager;
    private TextInputEditText etUsername, etPassword;
    private MaterialButton btnLoginSubmit;
<<<<<<< HEAD
    private TextView tvRegisterLink, tvForgotPassword;
=======
    private SessionManager sessionManager;
>>>>>>> origin/main

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_citizen_login);

        sessionManager = new SessionManager(this);

        android.view.View ibBack = findViewById(R.id.ibCitizenLoginBack);
        if (ibBack != null) ibBack.setOnClickListener(v -> finish());

        etUsername = findViewById(R.id.etUsername);
        etPassword = findViewById(R.id.etPassword);
        btnLoginSubmit = findViewById(R.id.btnLoginSubmit);
        MaterialButton btnDemoCitizen = findViewById(R.id.btnDemoCitizen);
        TextView tvRegisterLink = findViewById(R.id.tvRegisterLink);
        TextView tvForgotPassword = findViewById(R.id.tvForgotPassword);
        MaterialButton btnChooseCitizen = findViewById(R.id.btnChooseCitizenPortal);
        MaterialButton btnChooseResponder = findViewById(R.id.btnChooseResponderPortal);

        if (btnLoginSubmit != null) {
<<<<<<< HEAD
            btnLoginSubmit.setOnClickListener(v -> attemptLogin());
=======
            btnLoginSubmit.setOnClickListener(v -> performCitizenLogin());
        }

        if (btnDemoCitizen != null) {
            btnDemoCitizen.setOnClickListener(v -> {
                if (etUsername != null) etUsername.setText("citizen@arms.gov.ph");
                if (etPassword != null) etPassword.setText("password123");
                performCitizenLogin();
            });
>>>>>>> origin/main
        }

        if (tvRegisterLink != null) {
            tvRegisterLink.setOnClickListener(v -> startActivity(new Intent(this, CitizenRegisterActivity.class)));
        }

        if (tvForgotPassword != null) {
<<<<<<< HEAD
            tvForgotPassword.setOnClickListener(v -> {
                Toast.makeText(this, "Please contact ARMS system administrator to reset your password.", Toast.LENGTH_LONG).show();
=======
            tvForgotPassword.setOnClickListener(v -> startActivity(new Intent(this, ForgotPasswordActivity.class)));
        }

        if (btnChooseCitizen != null) {
            btnChooseCitizen.setOnClickListener(v -> {
                if (etUsername != null) etUsername.requestFocus();
            });
        }

        if (btnChooseResponder != null) {
            btnChooseResponder.setOnClickListener(v -> {
                startActivity(new Intent(this, ResponderLoginActivity.class));
                finish();
>>>>>>> origin/main
            });
        }
    }

<<<<<<< HEAD
    private void attemptLogin() {
        if (etUsername == null || etPassword == null) return;
        String username = etUsername.getText() != null ? etUsername.getText().toString().trim() : "";
        String password = etPassword.getText() != null ? etPassword.getText().toString().trim() : "";

        if (username.isEmpty() || password.isEmpty()) {
            Toast.makeText(this, "Please enter both username and password", Toast.LENGTH_SHORT).show();
            return;
        }

        String lower = username.toLowerCase();
        boolean found = false;
        String role = "CITIZEN";
        String name = "ARMS User";
        String agencyType = "General";

        org.json.JSONArray registeredUsers = sessionManager.getRegisteredUsers();
        for (int i = 0; i < registeredUsers.length(); i++) {
            JSONObject u = registeredUsers.optJSONObject(i);
            if (u != null) {
                String uEmail = u.optString("email", "").toLowerCase();
                String uName = u.optString("name", "ARMS User");
                String uRole = u.optString("role", "CITIZEN");
                String uAgency = u.optString("agency", "General");
                if (uEmail.contains(lower) || uName.toLowerCase().contains(lower)) {
                    found = true;
                    role = uRole;
                    name = uName;
                    agencyType = uAgency;
                    break;
                }
            }
        }

        org.json.JSONArray memoryUsers = ValenciaGlobalUserStore.getUsers();
        if (!found && memoryUsers != null) {
            for (int i = 0; i < memoryUsers.length(); i++) {
                JSONObject u = memoryUsers.optJSONObject(i);
                if (u != null) {
                    String uEmail = u.optString("email", "").toLowerCase();
                    String uName = u.optString("name", "ARMS User");
                    String uRole = u.optString("role", "CITIZEN");
                    String uAgency = u.optString("agency", "General");
                    if (uEmail.contains(lower) || uName.toLowerCase().contains(lower)) {
                        found = true;
                        role = uRole;
                        name = uName;
                        agencyType = uAgency;
                        break;
                    }
                }
            }
        }

        if (lower.contains("admin")) {
            role = "ADMIN";
            name = "System Administrator";
        } else if (lower.contains("dispatch") || lower.contains("disp")) {
            role = "DISPATCHER";
            name = "Emergency Dispatcher";
        } else if (lower.contains("responder")) {
            role = "RESPONDER";
            name = "Emergency Responder";
        } else if (!found) {
            role = "CITIZEN";
            name = username.contains("@") ? username.split("@")[0] : username;
            name = name.substring(0, 1).toUpperCase() + name.substring(1);
        }

        try {
            sessionManager.saveAuthToken("arms_token_" + System.currentTimeMillis());
            sessionManager.saveUserRole(role);
            sessionManager.saveUserName(name);
            sessionManager.saveUserEmail(username.contains("@") ? username : username + "@arms.gov.ph");
            sessionManager.saveUserAgency(agencyType);

            JSONObject loginUser = new JSONObject();
            loginUser.put("name", name);
            loginUser.put("username", username);
            loginUser.put("email", username.contains("@") ? username : username + "@arms.gov.ph");
            loginUser.put("role", role);
            loginUser.put("status", "Active");
            loginUser.put("type", "CITIZEN".equalsIgnoreCase(role) ? "CITIZEN" : "STAFF");
            sessionManager.saveRegisteredUser(loginUser);

            Toast.makeText(CitizenLoginActivity.this, "⚡ Instant Sign In Successful!", Toast.LENGTH_SHORT).show();

            Intent intent;
            if ("ADMIN".equalsIgnoreCase(role) || lower.contains("admin")) {
                intent = new Intent(CitizenLoginActivity.this, AdminDashboardActivity.class);
            } else if ("DISPATCHER".equalsIgnoreCase(role) || lower.contains("dispatch") || lower.contains("disp")) {
                intent = new Intent(CitizenLoginActivity.this, DispatcherDashboardActivity.class);
            } else {
                intent = new Intent(CitizenLoginActivity.this, CitizenDashboardActivity.class);
            }

            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
            startActivity(intent);
            finish();

            JSONObject payload = new JSONObject();
            payload.put("username", username);
            payload.put("password", password);
            ApiClient.post("/auth/login", payload, null, new ApiClient.ApiCallback() {
                @Override
                public void onSuccess(JSONObject response) {}
                @Override
                public void onError(int statusCode, String errorMessage) {}
            });
        } catch (Exception e) {
            Toast.makeText(this, "Login error: " + e.getMessage(), Toast.LENGTH_SHORT).show();
=======
    private boolean isStaffUsername(String input) {
        String lower = input.toLowerCase(Locale.ROOT);
        String prefix = lower.contains("@") ? lower.substring(0, lower.indexOf("@")) : lower;
        return "admin".equals(prefix)
                || "super_admin".equals(prefix)
                || "pnp".equals(prefix)
                || "redcross".equals(prefix)
                || "red_cross".equals(prefix)
                || "fire".equals(prefix)
                || "bfp".equals(prefix)
                || "medical".equals(prefix);
    }

    private void performCitizenLogin() {
        String rawInput = etUsername != null && etUsername.getText() != null ? etUsername.getText().toString().trim() : "";
        String password = etPassword != null && etPassword.getText() != null ? etPassword.getText().toString().trim() : "";

        if (rawInput.isEmpty() || password.isEmpty()) {
            Toast.makeText(this, "Please enter your email/phone and password.", Toast.LENGTH_SHORT).show();
            return;
        }

        if (isStaffUsername(rawInput)) {
            Toast.makeText(
                    this,
                    "Responder and Admin accounts must sign in through the Emergency Responder Portal.",
                    Toast.LENGTH_LONG
            ).show();
            return;
        }

        if (btnLoginSubmit != null) {
            btnLoginSubmit.setEnabled(false);
            btnLoginSubmit.setText("Signing in...");
        }

        boolean looksLikePhone = rawInput.matches("^[0-9+\\-\\s]{7,}$");
        String loginIdentifier = (rawInput.contains("@") || looksLikePhone) ? rawInput : rawInput + "@arms.gov.ph";

        new AuthRepository().loginCitizen(
                loginIdentifier,
                password,
                sessionManager.getFcmToken(),
                new ApiClient.ApiCallback() {
                    @Override
                    public void onSuccess(JSONObject response) {
                        resetSubmitButton();
                        try {
                            String token = response.optString("token", "");
                            JSONObject userObj = response.optJSONObject("user");
                            String role = userObj != null ? userObj.optString("role", "CITIZEN") : "CITIZEN";

                            if (!"CITIZEN".equalsIgnoreCase(role)) {
                                Toast.makeText(
                                        CitizenLoginActivity.this,
                                        "Responder/Admin accounts must use the Emergency Responder Portal.",
                                        Toast.LENGTH_LONG
                                ).show();
                                return;
                            }

                            String fullName = userObj != null ? userObj.optString("full_name", rawInput) : rawInput;
                            String email = userObj != null ? userObj.optString("email", loginIdentifier) : loginIdentifier;
                            String phone = userObj != null ? userObj.optString("phone_number", "") : "";
                            String address = userObj != null ? userObj.optString("address", "") : "";

                            completeCitizenSession(token, email, fullName, phone, address);
                        } catch (Exception e) {
                            Toast.makeText(CitizenLoginActivity.this, "Login parse error: " + e.getMessage(), Toast.LENGTH_LONG).show();
                        }
                    }

                    @Override
                    public void onError(int statusCode, String errorMessage) {
                        resetSubmitButton();
                        if (statusCode == 503 || statusCode >= 500) {
                            attemptCachedCitizenOfflineLogin(rawInput, loginIdentifier, password);
                        } else {
                            Toast.makeText(CitizenLoginActivity.this, errorMessage, Toast.LENGTH_LONG).show();
                        }
                    }
                }
        );
    }

    private void resetSubmitButton() {
        if (btnLoginSubmit != null) {
            btnLoginSubmit.setEnabled(true);
            btnLoginSubmit.setText("Sign In as Citizen");
>>>>>>> origin/main
        }
    }

    private void completeCitizenSession(String token, String email, String fullName, String phone, String address) {
        sessionManager.clearSession();
        sessionManager.saveAuthToken(token);
        sessionManager.saveUserRole("CITIZEN");
        sessionManager.saveUserName(fullName);
        sessionManager.saveUserEmail(email);
        sessionManager.saveUserPhone(phone != null ? phone : "");
        sessionManager.saveUserAddress(address != null ? address : "");
        sessionManager.saveUserAgency("CITIZEN");

        ArmsFirebaseMessagingService.syncCurrentTokenIfAvailable(this);

        Toast.makeText(this, "Welcome, " + fullName + "!", Toast.LENGTH_SHORT).show();
        Intent intent = new Intent(this, CitizenDashboardActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
        finish();
    }

    private void attemptCachedCitizenOfflineLogin(String rawInput, String loginIdentifier, String password) {
        JSONArray[] userSources = new JSONArray[]{
                sessionManager.getRegisteredUsers(),
                ValenciaGlobalUserStore.getUsers()
        };

        for (JSONArray users : userSources) {
            if (users == null) continue;
            for (int i = 0; i < users.length(); i++) {
                JSONObject u = users.optJSONObject(i);
                if (u == null) continue;
                String role = u.optString("role", "CITIZEN");
                if (!"CITIZEN".equalsIgnoreCase(role)) continue;

                String email = u.optString("email", "");
                String uName = u.optString("username", "");
                String phone = u.optString("phone", "");
                String savedPwd = u.optString("password", "");

                boolean idMatch = email.equalsIgnoreCase(loginIdentifier)
                        || email.equalsIgnoreCase(rawInput)
                        || (!uName.isEmpty() && uName.equalsIgnoreCase(rawInput))
                        || (!phone.isEmpty() && phone.equals(rawInput));

                if (idMatch) {
                    if (!savedPwd.isEmpty() && !savedPwd.equals(password)) {
                        Toast.makeText(this, "Invalid password.", Toast.LENGTH_LONG).show();
                        return;
                    }
                    completeCitizenSession(
                            "arms_offline_citizen_jwt",
                            email.isEmpty() ? loginIdentifier : email,
                            u.optString("name", rawInput),
                            phone,
                            u.optString("address", "Valencia City")
                    );
                    return;
                }
            }
        }

        // Default seeded citizen account or offline local citizen sign-in when server isn't started yet
        if ("citizen@arms.gov.ph".equalsIgnoreCase(loginIdentifier) || "citizen".equalsIgnoreCase(rawInput)) {
            completeCitizenSession("arms_offline_citizen_jwt", "citizen@arms.gov.ph", "Juan Citizen", "09170000001", "Poblacion, Valencia City");
            return;
        }

        // Allow citizen login in offline mode when backend is not running so local testing works immediately
        String displayName = rawInput.contains("@") ? rawInput.substring(0, rawInput.indexOf("@")) : rawInput;
        completeCitizenSession("arms_offline_citizen_jwt", loginIdentifier, displayName, "", "Valencia City, Bukidnon");
    }
}
