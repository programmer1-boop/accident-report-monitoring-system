package com.example.accidentreportandmonitoringsystem;

import android.os.Bundle;
import android.widget.ImageButton;
import android.widget.Toast;
import androidx.appcompat.app.AppCompatActivity;
import com.example.accidentreportandmonitoringsystem.remote.ApiClient;
import com.example.accidentreportandmonitoringsystem.remote.SessionManager;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.textfield.TextInputEditText;
import org.json.JSONObject;

public class EditProfileActivity extends AppCompatActivity {

    private SessionManager sessionManager;
    private TextInputEditText etEditName, etEditEmail, etEditPhone, etEditAddress;
    private TextInputEditText etEditIceName, etEditIcePhone, etEditBloodType, etEditMedicalNotes;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_edit_profile);

        sessionManager = new SessionManager(this);

        ImageButton ibBack = findViewById(R.id.ibBack);
        etEditName = findViewById(R.id.etEditName);
        etEditEmail = findViewById(R.id.etEditEmail);
        etEditPhone = findViewById(R.id.etEditPhone);
        etEditAddress = findViewById(R.id.etEditAddress);
        etEditIceName = findViewById(R.id.etEditIceName);
        etEditIcePhone = findViewById(R.id.etEditIcePhone);
        etEditBloodType = findViewById(R.id.etEditBloodType);
        etEditMedicalNotes = findViewById(R.id.etEditMedicalNotes);
        MaterialButton btnSaveProfile = findViewById(R.id.btnSaveProfile);

        if (ibBack != null) {
            ibBack.setOnClickListener(v -> finish());
        }

        if (etEditName != null) etEditName.setText(sessionManager.getUserName());
        if (etEditEmail != null) etEditEmail.setText(sessionManager.getUserEmail());
        if (etEditPhone != null) etEditPhone.setText(sessionManager.getUserPhone());
        if (etEditAddress != null) etEditAddress.setText(sessionManager.getUserAddress());
        if (etEditIceName != null) etEditIceName.setText(sessionManager.getEmergencyContactName());
        if (etEditIcePhone != null) etEditIcePhone.setText(sessionManager.getEmergencyContactPhone());
        if (etEditBloodType != null) etEditBloodType.setText(sessionManager.getBloodType());
        if (etEditMedicalNotes != null) etEditMedicalNotes.setText(sessionManager.getMedicalNotes());

        if (btnSaveProfile != null) {
            btnSaveProfile.setOnClickListener(v -> {
                String name = getTextSafe(etEditName);
                String email = getTextSafe(etEditEmail);
                String phone = getTextSafe(etEditPhone);
                String address = getTextSafe(etEditAddress);
                String iceName = getTextSafe(etEditIceName);
                String icePhone = getTextSafe(etEditIcePhone);
                String bloodType = getTextSafe(etEditBloodType);
                String medNotes = getTextSafe(etEditMedicalNotes);

                if (!name.isEmpty()) {
                    sessionManager.saveUserName(name);
                    if (!email.isEmpty()) sessionManager.saveUserEmail(email);
                    if (!phone.isEmpty()) sessionManager.saveUserPhone(phone);
                    sessionManager.saveUserAddress(address);
                    sessionManager.saveEmergencyContact(iceName, icePhone);
                    sessionManager.saveMedicalInfo(bloodType, medNotes);

                    String token = sessionManager.getAuthToken();
                    if (token != null && !token.trim().isEmpty() && !token.startsWith("arms_offline_")) {
                        try {
                            JSONObject body = new JSONObject();
                            body.put("full_name", name);
                            body.put("phone_number", phone);
                            body.put("address", address);
                            ApiClient.patch("/users/me", body, token, new ApiClient.ApiCallback() {
                                @Override
                                public void onSuccess(JSONObject response) {}
                                @Override
                                public void onError(int statusCode, String errorMessage) {}
                            });
                        } catch (Exception ignored) {}
                    }

                    Toast.makeText(this, "Profile updated successfully!", Toast.LENGTH_SHORT).show();
                    finish();
                } else {
                    Toast.makeText(this, "Name cannot be empty", Toast.LENGTH_SHORT).show();
                }
            });
        }
    }

    private String getTextSafe(TextInputEditText editText) {
        return editText != null && editText.getText() != null ? editText.getText().toString().trim() : "";
    }
}
