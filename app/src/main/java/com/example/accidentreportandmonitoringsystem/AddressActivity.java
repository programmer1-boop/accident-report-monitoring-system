package com.example.accidentreportandmonitoringsystem;

import android.os.Bundle;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.Toast;
import androidx.appcompat.app.AppCompatActivity;
import com.example.accidentreportandmonitoringsystem.remote.ApiClient;
import com.example.accidentreportandmonitoringsystem.remote.SessionManager;
import com.google.android.material.button.MaterialButton;
import org.json.JSONObject;

public class AddressActivity extends AppCompatActivity {

    private SessionManager sessionManager;
    private EditText etEditBarangay, etEditStreet, etEditCity, etEditRegion;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_address);

        sessionManager = new SessionManager(this);

        ImageButton ibBack = findViewById(R.id.ibBack);
        etEditBarangay = findViewById(R.id.etEditBarangay);
        etEditStreet = findViewById(R.id.etEditStreet);
        etEditCity = findViewById(R.id.etEditCity);
        etEditRegion = findViewById(R.id.etEditRegion);
        MaterialButton btnSave = findViewById(R.id.btnSaveAddress);

        if (ibBack != null) {
            ibBack.setOnClickListener(v -> finish());
        }

        if (etEditBarangay != null) etEditBarangay.setText(sessionManager.getUserBarangay());
        if (etEditStreet != null) etEditStreet.setText(sessionManager.getUserStreet());
        if (etEditCity != null) {
            String city = sessionManager.getUserCity();
            etEditCity.setText(city.isEmpty() ? "Valencia City" : city);
        }
        if (etEditRegion != null) {
            String region = sessionManager.getUserRegion();
            etEditRegion.setText(region.isEmpty() ? "Bukidnon (Region X)" : region);
        }

        // Fallback: if individual address fields aren't set yet but full address is set, try parsing it
        if (isEmpty(etEditBarangay) && isEmpty(etEditStreet)) {
            String fullAddress = sessionManager.getUserAddress();
            if (fullAddress != null && !fullAddress.isEmpty()) {
                if (etEditStreet != null) etEditStreet.setText(fullAddress);
            }
        }

        if (btnSave != null) {
            btnSave.setOnClickListener(v -> {
                String barangay = getTextSafe(etEditBarangay);
                String street = getTextSafe(etEditStreet);
                String city = getTextSafe(etEditCity);
                String region = getTextSafe(etEditRegion);

                sessionManager.saveUserBarangay(barangay);
                sessionManager.saveUserStreet(street);
                sessionManager.saveUserCity(city);
                sessionManager.saveUserRegion(region);

                StringBuilder fullAddr = new StringBuilder();
                if (!street.isEmpty()) fullAddr.append(street);
                if (!barangay.isEmpty()) {
                    if (fullAddr.length() > 0) fullAddr.append(", ");
                    fullAddr.append("Brgy. ").append(barangay);
                }
                if (!city.isEmpty()) {
                    if (fullAddr.length() > 0) fullAddr.append(", ");
                    fullAddr.append(city);
                }
                if (!region.isEmpty()) {
                    if (fullAddr.length() > 0) fullAddr.append(", ");
                    fullAddr.append(region);
                }
                String combinedAddress = fullAddr.toString().trim();
                sessionManager.saveUserAddress(combinedAddress);

                String token = sessionManager.getAuthToken();
                if (token != null && !token.trim().isEmpty() && !token.startsWith("arms_offline_")) {
                    try {
                        JSONObject body = new JSONObject();
                        body.put("address", combinedAddress);
                        body.put("barangay", barangay);
                        body.put("street", street);
                        body.put("city", city);
                        body.put("region", region);
                        ApiClient.patch("/users/me", body, token, new ApiClient.ApiCallback() {
                            @Override
                            public void onSuccess(JSONObject response) {}
                            @Override
                            public void onError(int statusCode, String errorMessage) {}
                        });
                    } catch (Exception ignored) {}
                }

                Toast.makeText(this, "Address updated successfully!", Toast.LENGTH_SHORT).show();
                finish();
            });
        }
    }

    private boolean isEmpty(EditText et) {
        return et == null || et.getText() == null || et.getText().toString().trim().isEmpty();
    }

    private String getTextSafe(EditText et) {
        return et != null && et.getText() != null ? et.getText().toString().trim() : "";
    }
}
