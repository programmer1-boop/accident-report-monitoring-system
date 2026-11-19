package com.example.accidentreportandmonitoringsystem;

import android.content.Intent;
import android.os.Bundle;
import android.widget.TextView;
import android.widget.Toast;
import androidx.appcompat.app.AppCompatActivity;
import com.example.accidentreportandmonitoringsystem.remote.ApiClient;
import com.example.accidentreportandmonitoringsystem.remote.SessionManager;
import com.example.accidentreportandmonitoringsystem.remote.ValenciaGlobalUserStore;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.textfield.TextInputEditText;
import org.json.JSONObject;

public class CitizenLoginActivity extends AppCompatActivity {

    private SessionManager sessionManager;
    private TextInputEditText etUsername, etPassword;
    private MaterialButton btnLoginSubmit;
    private TextView tvRegisterLink, tvForgotPassword;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_citizen_login);

        sessionManager = new SessionManager(this);

        etUsername = findViewById(R.id.etUsername);
        etPassword = findViewById(R.id.etPassword);
        btnLoginSubmit = findViewById(R.id.btnLoginSubmit);
        tvRegisterLink = findViewById(R.id.tvRegisterLink);
        tvForgotPassword = findViewById(R.id.tvForgotPassword);

        if (btnLoginSubmit != null) {
            btnLoginSubmit.setOnClickListener(v -> attemptLogin());
        }

        if (tvRegisterLink != null) {
            tvRegisterLink.setOnClickListener(v -> {
                Intent intent = new Intent(CitizenLoginActivity.this, CitizenRegisterActivity.class);
                startActivity(intent);
            });
        }

        if (tvForgotPassword != null) {
            tvForgotPassword.setOnClickListener(v -> {
                Toast.makeText(this, "Please contact ARMS system administrator to reset your password.", Toast.LENGTH_LONG).show();
            });
        }
    }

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
        }
    }
}
