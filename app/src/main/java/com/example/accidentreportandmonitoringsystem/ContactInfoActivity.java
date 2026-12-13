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

public class ContactInfoActivity extends AppCompatActivity {

    private SessionManager sessionManager;
    private EditText etEditEmail, etEditPhone;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_contact_info);

        sessionManager = new SessionManager(this);

        ImageButton ibBack = findViewById(R.id.ibBack);
        etEditEmail = findViewById(R.id.etEditEmail);
        etEditPhone = findViewById(R.id.etEditPhone);
        MaterialButton btnSave = findViewById(R.id.btnSaveContact);

        if (ibBack != null) {
            ibBack.setOnClickListener(v -> finish());
        }

        if (etEditEmail != null) {
            etEditEmail.setText(sessionManager.getUserEmail());
        }
        if (etEditPhone != null) {
            etEditPhone.setText(sessionManager.getUserPhone());
        }

        if (btnSave != null) {
            btnSave.setOnClickListener(v -> {
                String email = etEditEmail != null && etEditEmail.getText() != null ? etEditEmail.getText().toString().trim() : "";
                String phone = etEditPhone != null && etEditPhone.getText() != null ? etEditPhone.getText().toString().trim() : "";

                if (!email.isEmpty()) sessionManager.saveUserEmail(email);
                if (!phone.isEmpty()) sessionManager.saveUserPhone(phone);

                String token = sessionManager.getAuthToken();
                if (token != null && !token.trim().isEmpty() && !token.startsWith("arms_offline_")) {
                    try {
                        JSONObject body = new JSONObject();
                        body.put("phone_number", phone);
                        ApiClient.patch("/users/me", body, token, new ApiClient.ApiCallback() {
                            @Override
                            public void onSuccess(JSONObject response) {}
                            @Override
                            public void onError(int statusCode, String errorMessage) {}
                        });
                    } catch (Exception ignored) {}
                }

                Toast.makeText(this, "Contact information updated successfully!", Toast.LENGTH_SHORT).show();
                finish();
            });
        }
    }
}
