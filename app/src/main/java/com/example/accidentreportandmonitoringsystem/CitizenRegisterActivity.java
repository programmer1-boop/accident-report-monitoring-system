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
import com.example.accidentreportandmonitoringsystem.location.LocationHelper;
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
    private boolean isUpdatingAddressProgrammatically = false;
    private boolean userManuallyEditedAddress = false;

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

        if (tilAddress != null) {
            tilAddress.setEndIconOnClickListener(v -> detectAndFillGpsAddress());
        }
        if (etAddress != null) {
            etAddress.addTextChangedListener(new android.text.TextWatcher() {
                @Override
                public void beforeTextChanged(CharSequence s, int start, int count, int after) {}

                @Override
                public void onTextChanged(CharSequence s, int start, int before, int count) {}

                @Override
                public void afterTextChanged(android.text.Editable s) {
                    if (!isUpdatingAddressProgrammatically) {
                        userManuallyEditedAddress = true;
                    }
                }
            });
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
                        if (BuildConfig.DEBUG && (statusCode == 503 || statusCode >= 500)) {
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
        if (!LocationHelper.hasLocationPermission(this)) {
            ActivityCompat.requestPermissions(this,
                    new String[]{Manifest.permission.ACCESS_FINE_LOCATION}, 2004);
            return;
        }
        Toast.makeText(this, "📍 Acquiring high-accuracy GPS location...", Toast.LENGTH_SHORT).show();
        LocationHelper.acquireCurrentLocation(this, (lat, lng, accuracyMeters) -> {
            String brgy = inferNearestValenciaBarangay(lat, lng);
            String detected = brgy + ", Valencia City, Bukidnon, Philippines";
            try {
                Geocoder geocoder = new Geocoder(this, java.util.Locale.getDefault());
                java.util.List<Address> list = geocoder.getFromLocation(lat, lng, 1);
                if (list != null && !list.isEmpty()) {
                    Address a = list.get(0);
                    String subLoc = a.getSubLocality();
                    String thoroughfare = a.getThoroughfare();
                    if (subLoc != null && !subLoc.trim().isEmpty() && !subLoc.contains("+")) {
                        detected = (subLoc.toLowerCase().contains("barangay") ? subLoc : "Barangay " + subLoc) + ", Valencia City, Bukidnon";
                    } else if (thoroughfare != null && !thoroughfare.trim().isEmpty() && !thoroughfare.contains("+")) {
                        detected = thoroughfare + ", " + brgy + ", Valencia City, Bukidnon";
                    }
                }
            } catch (Exception ignored) {}

            final String finalAddress = detected;
            runOnUiThread(() -> {
                if (etAddress != null) {
                    isUpdatingAddressProgrammatically = true;
                    etAddress.setText(finalAddress);
                    isUpdatingAddressProgrammatically = false;
                }
                Toast.makeText(CitizenRegisterActivity.this, "📍 GPS Barangay Locked: " + finalAddress, Toast.LENGTH_SHORT).show();
            });
        });
    }

    private String inferNearestValenciaBarangay(double lat, double lng) {
        final Object[][] barangays = new Object[][]{
                {"Barangay Poblacion", 7.9064, 125.0942},
                {"Barangay Bagontaas", 7.9438, 125.0967},
                {"Barangay Lumbo", 7.8825, 125.0853},
                {"Barangay Hagkol", 7.9032, 125.1095},
                {"Barangay Guinoyoran", 7.9125, 125.0612},
                {"Barangay Tongantongan", 7.9261, 125.1210},
                {"Barangay Batangan", 7.9189, 125.1114},
                {"Barangay Mailag", 7.9885, 125.0914},
                {"Barangay Colonia", 7.9650, 125.0975},
                {"Barangay Kahaponan", 7.8615, 125.1050},
                {"Barangay Sinayawan", 7.8325, 125.1140},
                {"Barangay San Isidro", 7.8935, 125.1215},
                {"Barangay Catumbalon", 7.8690, 125.0680},
                {"Barangay Nabag-o", 7.9210, 125.1345},
                {"Barangay Banlag", 7.9500, 125.0500},
                {"Barangay Botong", 7.8500, 125.1200},
                {"Barangay Concepcion", 7.8700, 125.1500},
                {"Barangay Dagat Kidavao", 7.8800, 125.0400},
                {"Barangay Dingiat", 7.9800, 125.1200},
                {"Barangay Lumbayao", 7.8900, 125.0700},
                {"Barangay Lilingayon", 7.8000, 125.0500},
                {"Barangay Lourdes", 7.9200, 125.0800},
                {"Barangay Mabuhay", 7.9100, 125.1300},
                {"Barangay Mount Nebo", 7.9500, 125.0300},
                {"Barangay New Nongnongan", 7.9600, 125.1100},
                {"Barangay Pinatilan", 7.9300, 125.0900},
                {"Barangay San Carlos", 7.9000, 125.1200},
                {"Barangay Sinabuagan", 7.8200, 125.0900},
                {"Barangay Sugod", 7.8400, 125.0800},
                {"Barangay Vintar", 7.9700, 125.0800},
                {"Barangay Lurugan", 7.8750, 125.1300}
        };
        String nearest = "Barangay Poblacion";
        double bestDist = Double.MAX_VALUE;
        for (Object[] b : barangays) {
            double d = haversineMeters(lat, lng, (Double) b[1], (Double) b[2]);
            if (d < bestDist) {
                bestDist = d;
                nearest = (String) b[0];
            }
        }
        return nearest;
    }

    private double haversineMeters(double lat1, double lng1, double lat2, double lng2) {
        double dLat = Math.toRadians(lat2 - lat1);
        double dLng = Math.toRadians(lng2 - lng1);
        double a = Math.sin(dLat / 2) * Math.sin(dLat / 2) +
                Math.cos(Math.toRadians(lat1)) * Math.cos(Math.toRadians(lat2)) *
                        Math.sin(dLng / 2) * Math.sin(dLng / 2);
        double c = 2 * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a));
        return 6371000.0 * c;
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, @NonNull String[] permissions, @NonNull int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == 2004 && grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
            detectAndFillGpsAddress();
        }
    }
}
