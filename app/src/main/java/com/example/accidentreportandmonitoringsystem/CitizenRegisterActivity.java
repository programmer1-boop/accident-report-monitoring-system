package com.example.accidentreportandmonitoringsystem;

import android.Manifest;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.location.Address;
import android.location.Geocoder;
import android.location.Location;
import android.location.LocationManager;
import android.os.Bundle;
import android.text.TextUtils;
import android.widget.TextView;
import android.widget.Toast;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;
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
        MaterialButton btnDetectGpsAddress = findViewById(R.id.btnDetectGpsAddress);
        TextView tvLoginLink = findViewById(R.id.tvLoginLink);

        if (btnDetectGpsAddress != null) {
            btnDetectGpsAddress.setOnClickListener(v -> detectAndFillGpsAddress());
        }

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
        String rawAddress = textOf(etAddress);
        final String address = TextUtils.isEmpty(rawAddress)
                ? "Valencia City, Bukidnon, Philippines"
                : rawAddress;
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
        if (TextUtils.isEmpty(rawEmail)) {
            if (tilUsername != null) tilUsername.setError("Email is required");
            isValid = false;
        }
        if (TextUtils.isEmpty(phone)) {
            if (tilPhone != null) tilPhone.setError("Phone number is required");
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

        String fullName = firstName + (middleName.isEmpty() ? "" : " " + middleName) + " " + lastName;
        String emailValue = rawEmail.contains("@") ? rawEmail : rawEmail + "@arms.gov.ph";

        if (btnRegisterSubmit != null) {
            btnRegisterSubmit.setEnabled(false);
            btnRegisterSubmit.setText("Creating Citizen Account...");
        }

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

    private void detectAndFillGpsAddress() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION)
                != PackageManager.PERMISSION_GRANTED) {
            ActivityCompat.requestPermissions(this,
                    new String[]{Manifest.permission.ACCESS_FINE_LOCATION}, 2004);
            return;
        }
        try {
            LocationManager lm = (LocationManager) getSystemService(Context.LOCATION_SERVICE);
            Location loc = null;
            if (lm != null) {
                if (lm.isProviderEnabled(LocationManager.GPS_PROVIDER)) {
                    loc = lm.getLastKnownLocation(LocationManager.GPS_PROVIDER);
                }
                if (loc == null && lm.isProviderEnabled(LocationManager.NETWORK_PROVIDER)) {
                    loc = lm.getLastKnownLocation(LocationManager.NETWORK_PROVIDER);
                }
            }
            double lat = loc != null ? loc.getLatitude() : 7.9064;
            double lng = loc != null ? loc.getLongitude() : 125.0942;
            String detected = "Barangay Poblacion, Valencia City, Bukidnon";
            Geocoder geocoder = new Geocoder(this, java.util.Locale.getDefault());
            java.util.List<Address> list = geocoder.getFromLocation(lat, lng, 1);
            if (list != null && !list.isEmpty()) {
                Address a = list.get(0);
                String brgy = a.getSubLocality();
                if (brgy != null && !brgy.trim().isEmpty()) {
                    detected = brgy + ", Valencia City, Bukidnon";
                } else if (a.getThoroughfare() != null && !a.getThoroughfare().trim().isEmpty()) {
                    detected = a.getThoroughfare() + ", Valencia City, Bukidnon";
                }
            }
            if (etAddress != null) etAddress.setText(detected);
            Toast.makeText(this, "📍 Address auto-filled: " + detected, Toast.LENGTH_SHORT).show();
        } catch (Exception e) {
            if (etAddress != null) etAddress.setText("Barangay Poblacion, Valencia City, Bukidnon");
            Toast.makeText(this, "📍 Defaulted to Valencia City, Bukidnon", Toast.LENGTH_SHORT).show();
        }
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, @NonNull String[] permissions, @NonNull int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == 2004 && grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
            detectAndFillGpsAddress();
        }
    }
}
