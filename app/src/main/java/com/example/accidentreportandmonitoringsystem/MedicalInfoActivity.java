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

public class MedicalInfoActivity extends AppCompatActivity {

    private SessionManager sessionManager;
    private EditText etEditBloodType, etEditMedicalNotes;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_medical_info);

        sessionManager = new SessionManager(this);

        ImageButton ibBack = findViewById(R.id.ibBack);
        etEditBloodType = findViewById(R.id.etEditBloodType);
        etEditMedicalNotes = findViewById(R.id.etEditMedicalNotes);
        MaterialButton btnSave = findViewById(R.id.btnSaveMedicalInfo);

        if (ibBack != null) {
            ibBack.setOnClickListener(v -> finish());
        }

        if (etEditBloodType != null) etEditBloodType.setText(sessionManager.getBloodType());
        if (etEditMedicalNotes != null) etEditMedicalNotes.setText(sessionManager.getMedicalNotes());

        if (btnSave != null) {
            btnSave.setOnClickListener(v -> {
                String bloodType = etEditBloodType != null && etEditBloodType.getText() != null ? etEditBloodType.getText().toString().trim() : "";
                String medNotes = etEditMedicalNotes != null && etEditMedicalNotes.getText() != null ? etEditMedicalNotes.getText().toString().trim() : "";

                sessionManager.saveMedicalInfo(bloodType, medNotes);

                String token = sessionManager.getAuthToken();
                if (token != null && !token.trim().isEmpty() && !token.startsWith("arms_offline_")) {
                    try {
                        JSONObject body = new JSONObject();
                        body.put("blood_type", bloodType);
                        body.put("medical_notes", medNotes);
                        ApiClient.patch("/users/me", body, token, new ApiClient.ApiCallback() {
                            @Override
                            public void onSuccess(JSONObject response) {}
                            @Override
                            public void onError(int statusCode, String errorMessage) {}
                        });
                    } catch (Exception ignored) {}
                }

                Toast.makeText(this, "Medical information updated successfully!", Toast.LENGTH_SHORT).show();
                finish();
            });
        }
    }
}
