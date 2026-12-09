package com.example.accidentreportandmonitoringsystem;

import android.graphics.Color;
import android.os.Bundle;
import android.widget.ArrayAdapter;
import android.widget.Spinner;
import android.widget.Toast;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import com.example.accidentreportandmonitoringsystem.remote.ApiClient;
import com.example.accidentreportandmonitoringsystem.remote.SessionManager;
import com.example.accidentreportandmonitoringsystem.remote.ValenciaGlobalUserStore;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.textfield.TextInputEditText;
import org.json.JSONObject;

/**
 * Super Admin Responder Account Creation (Section 4.3 & Section 10).
 * Creates verified accounts for PNP, Red Cross, Valencia City Fire Station, and Valencia Medical Center via `POST /api/users`.
 */
public class AdminCreateResponderActivity extends AppCompatActivity {

    private TextInputEditText etOfficeEmail, etContactNumber, etUsername, etPassword, etConfirmPassword;
    private Spinner spinnerOfficeName, spinnerResponderRank;
    private MaterialButton btnSubmitOfficeAccount;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().getDecorView().setBackgroundColor(Color.parseColor("#F8FAFC"));
        setContentView(R.layout.activity_admin_create_responder);

        android.view.View ibBack = findViewById(R.id.ibBack);
        if (ibBack != null) ibBack.setOnClickListener(v -> finish());

        spinnerOfficeName = findViewById(R.id.spinnerOfficeName);
        spinnerResponderRank = findViewById(R.id.spinnerResponderRank);
        etOfficeEmail = findViewById(R.id.etOfficeEmail);
        etContactNumber = findViewById(R.id.etContactNumber);
        etUsername = findViewById(R.id.etUsername);
        etPassword = findViewById(R.id.etPassword);
        etConfirmPassword = findViewById(R.id.etConfirmPassword);
        btnSubmitOfficeAccount = findViewById(R.id.btnSubmitOfficeAccount);

        setupSpinner();

        if (btnSubmitOfficeAccount != null) {
            btnSubmitOfficeAccount.setOnClickListener(v -> validateAndCreateOfficeAccount());
        }
    }

    private void setupSpinner() {
        String[] offices = {
                "Philippine National Police (PNP)",
                "Philippine Red Cross – Emergency Medical",
                "Valencia City Fire Station",
                "Valencia Medical Center"
        };
        ArrayAdapter<String> adapter = new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, offices);
        if (spinnerOfficeName != null) {
            spinnerOfficeName.setAdapter(adapter);
        }

        String[] ranks = {
                "HEAD — Agency Head Account",
                "MEMBER — Field Responder Account"
        };
        ArrayAdapter<String> rankAdapter = new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, ranks);
        if (spinnerResponderRank != null) {
            spinnerResponderRank.setAdapter(rankAdapter);
        }
    }

    private String resolveRoleCode(String selectedAgency) {
        String s = selectedAgency.toUpperCase();
        if (s.contains("PNP") || s.contains("POLICE")) return "pnp";
        if (s.contains("RED CROSS")) return "red_cross";
        if (s.contains("FIRE")) return "fire_station";
        if (s.contains("MEDICAL")) return "medical_center";
        return "red_cross";
    }

    private void validateAndCreateOfficeAccount() {
        String office = spinnerOfficeName != null && spinnerOfficeName.getSelectedItem() != null
                ? spinnerOfficeName.getSelectedItem().toString()
                : "Philippine National Police (PNP)";
        String email = etOfficeEmail != null && etOfficeEmail.getText() != null ? etOfficeEmail.getText().toString().trim() : "";
        String phone = etContactNumber != null && etContactNumber.getText() != null ? etContactNumber.getText().toString().trim() : "";
        String responderName = etUsername != null && etUsername.getText() != null ? etUsername.getText().toString().trim() : "";
        String password = etPassword != null && etPassword.getText() != null ? etPassword.getText().toString().trim() : "";
        String confirmPass = etConfirmPassword != null && etConfirmPassword.getText() != null ? etConfirmPassword.getText().toString().trim() : "";

        if (email.isEmpty() || phone.isEmpty() || responderName.isEmpty() || password.isEmpty() || confirmPass.isEmpty()) {
            Toast.makeText(this, "Please fill in all required fields.", Toast.LENGTH_SHORT).show();
            return;
        }
        if (password.length() < 6) {
            Toast.makeText(this, "Password must be at least 6 characters.", Toast.LENGTH_SHORT).show();
            return;
        }
        if (!password.equals(confirmPass)) {
            Toast.makeText(this, "Passwords do not match.", Toast.LENGTH_SHORT).show();
            return;
        }

        String roleCode = resolveRoleCode(office);
        String selectedRankStr = spinnerResponderRank != null && spinnerResponderRank.getSelectedItem() != null
                ? spinnerResponderRank.getSelectedItem().toString()
                : "HEAD";
        final String rankCode = selectedRankStr.toUpperCase().startsWith("MEMBER") ? "MEMBER" : "HEAD";
        SessionManager sm = new SessionManager(this);
        String token = sm.getAuthToken();

        if (btnSubmitOfficeAccount != null) {
            btnSubmitOfficeAccount.setEnabled(false);
            btnSubmitOfficeAccount.setText("Provisioning Responder...");
        }

        try {
            JSONObject apiPayload = new JSONObject();
            apiPayload.put("full_name", responderName);
            apiPayload.put("email", email);
            apiPayload.put("phone_number", phone);
            apiPayload.put("role", roleCode);
            apiPayload.put("responder_rank", rankCode);
            apiPayload.put("agency", office);
            apiPayload.put("password", password);

            ApiClient.post("/users", apiPayload, token, new ApiClient.ApiCallback() {
                @Override
                public void onSuccess(JSONObject response) {
                    resetButton();
                    cacheLocally(responderName, office, roleCode, rankCode, email, phone);
                    showSuccessDialog(office, email, rankCode);
                }

                @Override
                public void onError(int statusCode, String errorMessage) {
                    resetButton();
                    if (BuildConfig.DEBUG && (statusCode == 503 || statusCode >= 500)) {
                        cacheLocally(responderName, office, roleCode, rankCode, email, phone);
                        showSuccessDialog(office, email + " (Saved Locally)", rankCode);
                    } else {
                        Toast.makeText(AdminCreateResponderActivity.this, errorMessage, Toast.LENGTH_LONG).show();
                    }
                }
            });
        } catch (Exception e) {
            resetButton();
            Toast.makeText(this, "Error: " + e.getMessage(), Toast.LENGTH_LONG).show();
        }
    }

    private void resetButton() {
        if (btnSubmitOfficeAccount != null) {
            btnSubmitOfficeAccount.setEnabled(true);
            btnSubmitOfficeAccount.setText("Create Responder Account");
        }
    }

    private void cacheLocally(String responderName, String office, String roleCode, String rankCode, String email, String phone) {
        try {
            JSONObject officeAccount = new JSONObject();
            officeAccount.put("name", responderName);
            officeAccount.put("username", responderName);
            officeAccount.put("office_name", office);
            officeAccount.put("agency_type", roleCode.toUpperCase());
            officeAccount.put("email", email);
            officeAccount.put("phone", phone);
            officeAccount.put("role", "RESPONDER");
            officeAccount.put("responder_rank", rankCode);
            officeAccount.put("status", "Active");
            officeAccount.put("type", "STAFF");
            new SessionManager(this).saveRegisteredUser(officeAccount);
            ValenciaGlobalUserStore.addUser(officeAccount);
        } catch (Exception ignored) {}
    }

    private void showSuccessDialog(String office, String email, String rankCode) {
        boolean isHead = "HEAD".equalsIgnoreCase(rankCode);
        new AlertDialog.Builder(this)
                .setTitle(isHead ? "Agency Head Account Created" : "Agency Member Account Created")
                .setMessage("Verified " + rankCode + " Account for " + office + " (" + email + ") is now ACTIVE.\n\n"
                        + (isHead
                        ? "This Head Account can sign in at the Responder Portal to create Member accounts and assign members to any report."
                        : "This Member Account can sign in at the Responder Portal to receive assigned reports and update field status."))
                .setPositiveButton("Done", (dialog, which) -> finish())
                .setCancelable(false)
                .show();
    }
}
