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

public class EmergencyContactActivity extends AppCompatActivity {

    private SessionManager sessionManager;
    private EditText etEditIceName, etEditIcePhone;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_emergency_contact);

        sessionManager = new SessionManager(this);

        ImageButton ibBack = findViewById(R.id.ibBack);
        etEditIceName = findViewById(R.id.etEditIceName);
        etEditIcePhone = findViewById(R.id.etEditIcePhone);
        MaterialButton btnSave = findViewById(R.id.btnSaveEmergencyContact);

        if (ibBack != null) {
            ibBack.setOnClickListener(v -> finish());
        }

        if (etEditIceName != null) etEditIceName.setText(sessionManager.getEmergencyContactName());
        if (etEditIcePhone != null) etEditIcePhone.setText(sessionManager.getEmergencyContactPhone());

        if (btnSave != null) {
            btnSave.setOnClickListener(v -> {
                String iceName = etEditIceName != null && etEditIceName.getText() != null ? etEditIceName.getText().toString().trim() : "";
                String icePhone = etEditIcePhone != null && etEditIcePhone.getText() != null ? etEditIcePhone.getText().toString().trim() : "";

                sessionManager.saveEmergencyContact(iceName, icePhone);

                String token = sessionManager.getAuthToken();
                if (token != null && !token.trim().isEmpty() && !token.startsWith("arms_offline_")) {
                    try {
                        JSONObject body = new JSONObject();
                        body.put("emergency_contact_name", iceName);
                        body.put("emergency_contact_phone", icePhone);
                        ApiClient.patch("/users/me", body, token, new ApiClient.ApiCallback() {
                            @Override
                            public void onSuccess(JSONObject response) {}
                            @Override
                            public void onError(int statusCode, String errorMessage) {}
                        });
                    } catch (Exception ignored) {}
                }

                Toast.makeText(this, "Emergency contact updated successfully!", Toast.LENGTH_SHORT).show();
                finish();
            });
        }
    }
}
