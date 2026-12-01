package com.example.accidentreportandmonitoringsystem;

import android.content.Intent;
import android.os.Bundle;
import android.text.TextUtils;
import android.widget.TextView;
import android.widget.Toast;
import androidx.appcompat.app.AppCompatActivity;
import com.example.accidentreportandmonitoringsystem.data.repository.AuthRepository;
import com.example.accidentreportandmonitoringsystem.notifications.ArmsFirebaseMessagingService;
import com.example.accidentreportandmonitoringsystem.remote.ApiClient;
import com.example.accidentreportandmonitoringsystem.remote.SessionManager;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;
import org.json.JSONObject;

/**
 * Citizen / Resident Self-Registration Activity (Section 4.1).
 * Captures Full Name, Email, Phone, Address, and Password; account is active immediately.
 */
public class CitizenRegisterActivity extends AppCompatActivity {

    private TextInputLayout tilFirstName, tilLastName, tilUsername, tilPhone, tilAddress, tilPassword, tilConfirmPassword;
    private TextInputEditText etFirstName, etMiddleName, etLastName, etUsername, etPhone, etAddress, etPassword, etConfirmPassword;
    private MaterialButton btnRegisterSubmit;
    private SessionManager sessionManager;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_citizen_register);

        sessionManager = new SessionManager(this);

        android.view.View ibBack = findViewById(R.id.ibRegisterBack);
        if (ibBack != null) ibBack.setOnClickListener(v -> finish());

        tilFirstName = findViewById(R.id.tilFirstName);
        tilLastName = findViewById(R.id.tilLastName);
        tilUsername = findViewById(R.id.tilUsername);
        tilPhone = findViewById(R.id.tilPhone);
        tilAddress = findViewById(R.id.tilAddress);
        tilPassword = findViewById(R.id.tilPassword);
        tilConfirmPassword = findViewById(R.id.tilConfirmPassword);

        etFirstName = findViewById(R.id.etFirstName);
        etMiddleName = findViewById(R.id.etMiddleName);
        etLastName = findViewById(R.id.etLastName);
        etUsername = findViewById(R.id.etUsername);
        etPhone = findViewById(R.id.etPhone);
        etAddress = findViewById(R.id.etAddress);
        etPassword = findViewById(R.id.etPassword);
        etConfirmPassword = findViewById(R.id.etConfirmPassword);

        btnRegisterSubmit = findViewById(R.id.btnRegisterSubmit);
        TextView tvLoginLink = findViewById(R.id.tvLoginLink);

        if (btnRegisterSubmit != null) {
            btnRegisterSubmit.setOnClickListener(v -> validateAndRegister());
        }

        if (tvLoginLink != null) {
            tvLoginLink.setOnClickListener(v -> {
                startActivity(new Intent(this, CitizenLoginActivity.class));
                finish();
            });
        }
    }

    private void validateAndRegister() {
        if (tilFirstName != null) tilFirstName.setError(null);
        if (tilLastName != null) tilLastName.setError(null);
        if (tilUsername != null) tilUsername.setError(null);
        if (tilPhone != null) tilPhone.setError(null);
        if (tilAddress != null) tilAddress.setError(null);
        if (tilPassword != null) tilPassword.setError(null);
        if (tilConfirmPassword != null) tilConfirmPassword.setError(null);

        String firstName = textOf(etFirstName);
        String middleName = textOf(etMiddleName);
        String lastName = textOf(etLastName);
        String rawEmail = textOf(etUsername);
        String phone = textOf(etPhone);
        String address = textOf(etAddress);
        String password = textOf(etPassword);
        String confirmPassword = textOf(etConfirmPassword);

        boolean isValid = true;
        if (TextUtils.isEmpty(firstName)) {
            if (tilFirstName != null) tilFirstName.setError("First name is required");
            isValid = false;
        }
        if (TextUtils.isEmpty(lastName)) {
            if (tilLastName != null) tilLastName.setError("Last name is required");
            isValid = false;
        }
<<<<<<< HEAD

        if (TextUtils.isEmpty(username)) {
            if (tilUsername != null) tilUsername.setError("Username or email is required");
=======
        if (TextUtils.isEmpty(rawEmail)) {
            if (tilUsername != null) tilUsername.setError("Email is required");
            isValid = false;
        }
        if (TextUtils.isEmpty(phone)) {
            if (tilPhone != null) tilPhone.setError("Phone number is required");
>>>>>>> origin/main
            isValid = false;
        }
        if (TextUtils.isEmpty(address)) {
            if (tilAddress != null) tilAddress.setError("Address is required");
            isValid = false;
        }
        if (TextUtils.isEmpty(password) || password.length() < 6) {
            if (tilPassword != null) tilPassword.setError("Password must be at least 6 characters");
            isValid = false;
        }
        if (!password.equals(confirmPassword)) {
            if (tilConfirmPassword != null) tilConfirmPassword.setError("Passwords do not match");
            isValid = false;
        }
        if (!isValid) return;

<<<<<<< HEAD
        if (isValid) {
            try {
                String fullName = firstName + (middleName.isEmpty() ? "" : " " + middleName) + " " + lastName;
                String email = username.contains("@") ? username : username.toLowerCase() + "@arms.gov.ph";

                JSONObject payload = new JSONObject();
                payload.put("full_name", fullName);
                payload.put("email", email);
                payload.put("password", password);
                payload.put("phone_number", address);
=======
        String fullName = firstName + (middleName.isEmpty() ? "" : " " + middleName) + " " + lastName;
        String emailValue = rawEmail.contains("@") ? rawEmail : rawEmail + "@arms.gov.ph";

        if (btnRegisterSubmit != null) {
            btnRegisterSubmit.setEnabled(false);
            btnRegisterSubmit.setText("Creating Citizen Account...");
        }
>>>>>>> origin/main

        new AuthRepository().registerCitizen(
                fullName,
                emailValue,
                phone,
                address,
                sessionManager.getFcmToken(),
                password,
                new ApiClient.ApiCallback() {
                    @Override
                    public void onSuccess(JSONObject response) {
                        resetRegisterButton();
                        try {
                            String token = response.optString("token", "");
                            sessionManager.clearSession();
                            sessionManager.saveAuthToken(token);
                            sessionManager.saveUserRole("CITIZEN");
                            sessionManager.saveUserName(fullName);
<<<<<<< HEAD
                            sessionManager.saveUserEmail(email);

                            JSONObject regUser = new JSONObject();
                            regUser.put("name", fullName);
                            regUser.put("username", username);
                            regUser.put("email", email);
                            regUser.put("password", password);
                            regUser.put("role", "CITIZEN");
                            regUser.put("status", "Active");
                            regUser.put("type", "CITIZEN");
                            sessionManager.saveRegisteredUser(regUser);
=======
                            sessionManager.saveUserEmail(emailValue);
                            sessionManager.saveUserPhone(phone);
                            sessionManager.saveUserAddress(address);
                            sessionManager.saveUserAgency("CITIZEN");

                            JSONObject localUser = new JSONObject();
                            localUser.put("name", fullName);
                            localUser.put("username", rawEmail);
                            localUser.put("email", emailValue);
                            localUser.put("phone", phone);
                            localUser.put("address", address);
                            localUser.put("password", password);
                            localUser.put("role", "CITIZEN");
                            localUser.put("status", "Active");
                            localUser.put("type", "CITIZEN");
                            sessionManager.saveRegisteredUser(localUser);
>>>>>>> origin/main

                            ArmsFirebaseMessagingService.syncCurrentTokenIfAvailable(CitizenRegisterActivity.this);

                            Toast.makeText(CitizenRegisterActivity.this, "Registration successful!", Toast.LENGTH_SHORT).show();
                            Intent intent = new Intent(CitizenRegisterActivity.this, CitizenDashboardActivity.class);
                            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
                            startActivity(intent);
                            finish();
                        } catch (Exception e) {
                            Toast.makeText(CitizenRegisterActivity.this, "Error: " + e.getMessage(), Toast.LENGTH_LONG).show();
                        }
                    }

                    @Override
                    public void onError(int statusCode, String errorMessage) {
<<<<<<< HEAD
                        try {
                            sessionManager.clearSession();
                            sessionManager.saveAuthToken("arms_fallback_token_" + System.currentTimeMillis());
                            sessionManager.saveUserRole("CITIZEN");
                            sessionManager.saveUserName(fullName);
                            sessionManager.saveUserEmail(email);

                            JSONObject regUser = new JSONObject();
                            regUser.put("name", fullName);
                            regUser.put("username", username);
                            regUser.put("email", email);
                            regUser.put("password", password);
                            regUser.put("role", "CITIZEN");
                            regUser.put("status", "Active");
                            regUser.put("type", "CITIZEN");
                            sessionManager.saveRegisteredUser(regUser);
=======
                        resetRegisterButton();
                        if (statusCode == 503 || statusCode >= 500) {
                            try {
                                sessionManager.clearSession();
                                sessionManager.saveAuthToken("arms_offline_citizen_jwt");
                                sessionManager.saveUserRole("CITIZEN");
                                sessionManager.saveUserName(fullName);
                                sessionManager.saveUserEmail(emailValue);
                                sessionManager.saveUserPhone(phone);
                                sessionManager.saveUserAddress(address);
                                sessionManager.saveUserAgency("CITIZEN");

                                JSONObject localUser = new JSONObject();
                                localUser.put("name", fullName);
                                localUser.put("username", rawEmail);
                                localUser.put("email", emailValue);
                                localUser.put("phone", phone);
                                localUser.put("address", address);
                                localUser.put("password", password);
                                localUser.put("role", "CITIZEN");
                                localUser.put("status", "Active");
                                localUser.put("type", "CITIZEN");
                                sessionManager.saveRegisteredUser(localUser);
>>>>>>> origin/main

                                Toast.makeText(CitizenRegisterActivity.this, "Account created (offline mode)!", Toast.LENGTH_SHORT).show();
                                Intent intent = new Intent(CitizenRegisterActivity.this, CitizenDashboardActivity.class);
                                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
                                startActivity(intent);
                                finish();
                            } catch (Exception e) {
                                Toast.makeText(CitizenRegisterActivity.this, errorMessage, Toast.LENGTH_LONG).show();
                            }
                        } else {
                            Toast.makeText(CitizenRegisterActivity.this, errorMessage, Toast.LENGTH_LONG).show();
                        }
                    }
                }
        );
    }

    private void resetRegisterButton() {
        if (btnRegisterSubmit != null) {
            btnRegisterSubmit.setEnabled(true);
            btnRegisterSubmit.setText("Create Account");
        }
    }

    private String textOf(TextInputEditText et) {
        return et != null && et.getText() != null ? et.getText().toString().trim() : "";
    }
}
