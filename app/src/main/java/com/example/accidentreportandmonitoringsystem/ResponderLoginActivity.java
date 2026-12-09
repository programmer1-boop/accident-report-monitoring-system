package com.example.accidentreportandmonitoringsystem;

import android.content.Intent;
import android.os.Bundle;
import android.widget.TextView;
import android.widget.Toast;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import com.example.accidentreportandmonitoringsystem.data.repository.AuthRepository;
import com.example.accidentreportandmonitoringsystem.notifications.ArmsFirebaseMessagingService;
import com.example.accidentreportandmonitoringsystem.remote.ApiClient;
import com.example.accidentreportandmonitoringsystem.remote.SessionManager;
import com.example.accidentreportandmonitoringsystem.remote.ValenciaGlobalUserStore;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.textfield.TextInputEditText;
import org.json.JSONArray;
import org.json.JSONObject;

import java.util.Locale;

/**
 * Emergency Responder & Super Admin Login Portal (Section 4.2 & Section 20).
 * No self-registration. Authenticates via `POST /api/auth/responder/login`, rejects citizen accounts,
 * and opens the agency-specific dashboard (PNP, Red Cross, Fire Station, Medical Center, or Super Admin).
 */
public class ResponderLoginActivity extends AppCompatActivity {

    private TextInputEditText etEmail, etPassword;
    private MaterialButton btnSubmit;
    private SessionManager sessionManager;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_responder_login);

        sessionManager = new SessionManager(this);

        android.view.View ibBack = findViewById(R.id.ibResponderLoginBack);
        if (ibBack != null) ibBack.setOnClickListener(v -> finish());

        etEmail = findViewById(R.id.etResponderEmail);
        etPassword = findViewById(R.id.etResponderPassword);
        btnSubmit = findViewById(R.id.btnResponderLoginSubmit);

        String prefill = getIntent().getStringExtra("prefill_identifier");
        if (prefill != null && !prefill.isEmpty() && etEmail != null) {
            etEmail.setText(prefill);
            if (etPassword != null) etPassword.requestFocus();
        }

        if (btnSubmit != null) {
            btnSubmit.setOnClickListener(v -> performResponderLogin(null, null, null));
        }

        TextView tvForgot = findViewById(R.id.tvResponderForgotPassword);
        if (tvForgot != null) {
            tvForgot.setOnClickListener(v -> startActivity(new Intent(this, ForgotPasswordActivity.class)));
        }

        MaterialButton btnChooseCitizen = findViewById(R.id.btnChooseCitizenPortal);
        if (btnChooseCitizen != null) {
            btnChooseCitizen.setOnClickListener(v -> {
                startActivity(new Intent(this, CitizenLoginActivity.class));
                finish();
            });
        }

        MaterialButton btnChooseResponder = findViewById(R.id.btnChooseResponderPortal);
        if (btnChooseResponder != null) {
            btnChooseResponder.setOnClickListener(v -> {
                if (etEmail != null) etEmail.requestFocus();
            });
        }

        bindQuickAccount(R.id.btnQuickPnp, "pnp@arms.gov.ph", "PNP Station Head Commander", "RESPONDER", "PNP", "HEAD");
        bindQuickAccount(R.id.btnQuickRedCross, "redcross@arms.gov.ph", "Red Cross Chapter Head", "RESPONDER", "RED_CROSS", "HEAD");
        bindQuickAccount(R.id.btnQuickFire, "fire@arms.gov.ph", "Valencia Fire Marshal (Head)", "RESPONDER", "BFP", "HEAD");
        bindQuickAccount(R.id.btnQuickMedical, "medical@arms.gov.ph", "Medical Center ER Head", "RESPONDER", "MEDICAL_EMS", "HEAD");
        bindQuickAccount(R.id.btnQuickSuperAdmin, "admin@arms.gov.ph", "System Super Admin", "SUPER_ADMIN", "SUPER_ADMIN", "HEAD");
    }

    private void bindQuickAccount(int btnId, String email, String fallbackName, String fallbackRole, String fallbackAgency, String fallbackRank) {
        MaterialButton btn = findViewById(btnId);
        if (btn == null) return;
        if (!BuildConfig.DEBUG) {
            btn.setVisibility(android.view.View.GONE);
            return;
        }
        btn.setOnClickListener(v -> {
            if (etEmail != null) etEmail.setText(email);
            if (etPassword != null) etPassword.setText("password123");
            performResponderLogin(fallbackName, fallbackRole, fallbackAgency, fallbackRank);
        });
    }

    private void performResponderLogin(String fallbackName, String fallbackRole, String fallbackAgency) {
        performResponderLogin(fallbackName, fallbackRole, fallbackAgency, null);
    }

    private void performResponderLogin(String fallbackName, String fallbackRole, String fallbackAgency, String fallbackRank) {
        String rawUser = etEmail != null && etEmail.getText() != null ? etEmail.getText().toString().trim() : "";
        String password = etPassword != null && etPassword.getText() != null ? etPassword.getText().toString().trim() : "";

        if (rawUser.isEmpty() || password.isEmpty()) {
            Toast.makeText(this, "Please enter your agency email/ID and password.", Toast.LENGTH_SHORT).show();
            return;
        }

        String lowerRaw = rawUser.toLowerCase(Locale.ROOT);
        if ("citizen".equals(lowerRaw) || lowerRaw.startsWith("citizen@")) {
            promptSwitchToCitizenLogin(rawUser);
            return;
        }

        String loginEmail = rawUser.contains("@") ? rawUser : rawUser + "@arms.gov.ph";
        if (btnSubmit != null) {
            btnSubmit.setEnabled(false);
            btnSubmit.setText("Verifying Agency Credentials...");
        }

        new AuthRepository().loginResponder(
                loginEmail,
                password,
                sessionManager.getFcmToken(),
                new ApiClient.ApiCallback() {
                    @Override
                    public void onSuccess(JSONObject response) {
                        resetButton();
                        try {
                            String token = response.optString("token", "");
                            JSONObject userObj = response.optJSONObject("user");
                            String role = userObj != null ? userObj.optString("role", "RESPONDER") : "RESPONDER";
                            if ("CITIZEN".equalsIgnoreCase(role)) {
                                promptSwitchToCitizenLogin(rawUser);
                                return;
                            }
                            String userId = userObj != null ? userObj.optString("id", "") : "";
                            String fullName = userObj != null ? userObj.optString("full_name", loginEmail) : loginEmail;
                            String email = userObj != null ? userObj.optString("email", loginEmail) : loginEmail;
                            String agencyType = userObj != null ? userObj.optString("agency_type", role) : role;
                            String responderRank = userObj != null ? userObj.optString("responder_rank", "HEAD") : "HEAD";
                            routeToAgencyDashboard(token, userId, email, fullName, role, agencyType, responderRank);
                        } catch (Exception e) {
                            Toast.makeText(ResponderLoginActivity.this, "Login error: " + e.getMessage(), Toast.LENGTH_LONG).show();
                        }
                    }

                    @Override
                    public void onError(int statusCode, String errorMessage) {
                        resetButton();
                        if (BuildConfig.DEBUG && (statusCode == 503 || statusCode >= 500)) {
                            if (fallbackRole != null) {
                                routeToAgencyDashboard("arms_offline_responder_jwt", loginEmail, fallbackName, fallbackRole, fallbackAgency, fallbackRank != null ? fallbackRank : "HEAD");
                                return;
                            }
                            attemptOfflineResponderLogin(rawUser, loginEmail, password);
                        } else {
                            Toast.makeText(ResponderLoginActivity.this, errorMessage, Toast.LENGTH_LONG).show();
                        }
                    }
                }
        );
    }

    private void attemptOfflineResponderLogin(String rawUser, String loginEmail, String password) {
        // 1. Check any responder Head or Member account provisioned in local stores
        JSONArray[] sources = new JSONArray[]{
                sessionManager.getRegisteredUsers(),
                ValenciaGlobalUserStore.getUsers()
        };
        for (JSONArray arr : sources) {
            if (arr == null) continue;
            for (int i = 0; i < arr.length(); i++) {
                JSONObject u = arr.optJSONObject(i);
                if (u == null) continue;
                String role = u.optString("role", "");
                if ("CITIZEN".equalsIgnoreCase(role)) continue;

                String email = u.optString("email", "");
                String uName = u.optString("username", "");
                String savedPwd = u.optString("password", "");
                if (email.equalsIgnoreCase(loginEmail) || email.equalsIgnoreCase(rawUser)
                        || (!uName.isEmpty() && uName.equalsIgnoreCase(rawUser))) {
                    if (savedPwd.isEmpty() || !savedPwd.equals(password)) {
                        Toast.makeText(this, "Invalid responder password.", Toast.LENGTH_LONG).show();
                        return;
                    }
                    String agency = u.optString("agency_type", u.optString("office_name", role));
                    String rank = u.optString("responder_rank", "HEAD");
                    routeToAgencyDashboard("arms_offline_responder_jwt", u.optString("id", ""), email.isEmpty() ? loginEmail : email, u.optString("full_name", u.optString("name", rawUser)), role, agency, rank);
                    return;
                }
            }
        }

        // 2. Match seeded agency Head and Member accounts when typed manually
        String lower = loginEmail.toLowerCase(Locale.ROOT);
        String inferredRank = lower.contains(".member@") ? "MEMBER" : "HEAD";
        if (lower.contains("admin")) {
            routeToAgencyDashboard("arms_offline_responder_jwt", loginEmail, "System Super Admin", "SUPER_ADMIN", "SUPER_ADMIN", "HEAD");
        } else if (lower.contains("pnp") || lower.contains("police")) {
            String nm = "MEMBER".equals(inferredRank) ? "Patrolman Marco Reyes (PNP)" : "PNP Station Head Commander";
            routeToAgencyDashboard("arms_offline_responder_jwt", loginEmail, nm, "RESPONDER", "PNP", inferredRank);
        } else if (lower.contains("redcross") || lower.contains("red_cross")) {
            String nm = "MEMBER".equals(inferredRank) ? "EMT Sofia Cruz (Red Cross)" : "Red Cross Chapter Head";
            routeToAgencyDashboard("arms_offline_responder_jwt", loginEmail, nm, "RESPONDER", "RED_CROSS", inferredRank);
        } else if (lower.contains("fire") || lower.contains("bfp")) {
            String nm = "MEMBER".equals(inferredRank) ? "FO1 Carlo Mendoza (Fire Station)" : "Valencia Fire Marshal (Head)";
            routeToAgencyDashboard("arms_offline_responder_jwt", loginEmail, nm, "RESPONDER", "BFP", inferredRank);
        } else if (lower.contains("med") || lower.contains("hospital") || lower.contains("hems")) {
            String nm = "MEMBER".equals(inferredRank) ? "Dr. Elena Santos (ER Member)" : "Medical Center ER Head";
            routeToAgencyDashboard("arms_offline_responder_jwt", loginEmail, nm, "RESPONDER", "MEDICAL_EMS", inferredRank);
        } else {
            Toast.makeText(this,
                    "Responder account not recognized offline. Use pnp@arms.gov.ph, redcross@arms.gov.ph, fire@arms.gov.ph, medical@arms.gov.ph, or admin@arms.gov.ph (password123).",
                    Toast.LENGTH_LONG).show();
        }
    }

    private void resetButton() {
        if (btnSubmit != null) {
            btnSubmit.setEnabled(true);
            btnSubmit.setText("Sign In to Agency Dashboard");
        }
    }

    private void promptSwitchToCitizenLogin(String identifier) {
        new AlertDialog.Builder(this)
                .setTitle("Citizen Account Detected")
                .setMessage("This account is registered as a Citizen. Switch to Citizen Sign-In with your email/phone pre-filled?")
                .setPositiveButton("Open Citizen Login", (d, w) -> {
                    Intent intent = new Intent(this, CitizenLoginActivity.class);
                    intent.putExtra("prefill_identifier", identifier);
                    startActivity(intent);
                    finish();
                })
                .setNegativeButton("Stay Here", null)
                .show();
    }

    private void routeToAgencyDashboard(String token, String email, String fullName, String role, String agencyType, String responderRank) {
        routeToAgencyDashboard(token, "", email, fullName, role, agencyType, responderRank);
    }

    private void routeToAgencyDashboard(String token, String userId, String email, String fullName, String role, String agencyType, String responderRank) {
        sessionManager.clearSession();
        sessionManager.saveAuthToken(token);
        sessionManager.saveUserId(userId);
        sessionManager.saveUserRole(role);
        sessionManager.saveUserName(fullName);
        sessionManager.saveUserEmail(email);
        sessionManager.saveUserAgency(agencyType);
        sessionManager.saveResponderRank(responderRank != null ? responderRank : "HEAD");

        ArmsFirebaseMessagingService.syncCurrentTokenIfAvailable(this);

        String upperRole = role != null ? role.toUpperCase(Locale.ROOT) : "";
        String upperAgency = agencyType != null ? agencyType.toUpperCase(Locale.ROOT) : "";

        Intent intent;
        if ("SUPER_ADMIN".equals(upperRole) || "ADMIN".equals(upperRole) || "SUPER_ADMIN".equals(upperAgency)) {
            intent = new Intent(this, AdminDashboardActivity.class);
        } else if (upperAgency.contains("PNP") || upperRole.contains("PNP")) {
            intent = new Intent(this, PnpDashboardActivity.class);
        } else if (upperAgency.contains("RED_CROSS") || upperAgency.contains("REDCROSS") || upperAgency.contains("RED CROSS") || upperRole.contains("RED_CROSS")) {
            intent = new Intent(this, RedCrossDashboardActivity.class);
        } else if (upperAgency.contains("BFP") || upperAgency.contains("FIRE") || upperRole.contains("FIRE")) {
            intent = new Intent(this, BfpDashboardActivity.class);
        } else if (upperAgency.contains("MED") || upperAgency.contains("HOSPITAL") || upperRole.contains("MEDICAL")) {
            intent = new Intent(this, MedicalDashboardActivity.class);
        } else {
            intent = new Intent(this, RedCrossDashboardActivity.class);
        }

        Toast.makeText(this, "Signed in: " + fullName, Toast.LENGTH_SHORT).show();
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
        finish();
    }
}
