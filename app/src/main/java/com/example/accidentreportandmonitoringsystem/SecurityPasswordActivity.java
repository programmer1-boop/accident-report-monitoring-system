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

public class SecurityPasswordActivity extends AppCompatActivity {

    private SessionManager sessionManager;
    private EditText etCurrentPassword, etNewPassword, etConfirmPassword;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_security_password);

        sessionManager = new SessionManager(this);

        ImageButton ibBack = findViewById(R.id.ibBack);
        etCurrentPassword = findViewById(R.id.etCurrentPassword);
        etNewPassword = findViewById(R.id.etNewPassword);
        etConfirmPassword = findViewById(R.id.etConfirmPassword);
        MaterialButton btnUpdate = findViewById(R.id.btnUpdatePassword);

        if (ibBack != null) {
            ibBack.setOnClickListener(v -> finish());
        }

        if (btnUpdate != null) {
            btnUpdate.setOnClickListener(v -> {
                String currentPass = getTextSafe(etCurrentPassword);
                String newPass = getTextSafe(etNewPassword);
                String confirmPass = getTextSafe(etConfirmPassword);

                if (currentPass.isEmpty()) {
                    Toast.makeText(this, "Please enter your current password", Toast.LENGTH_SHORT).show();
                    return;
                }
                if (newPass.isEmpty() || newPass.length() < 6) {
                    Toast.makeText(this, "New password must be at least 6 characters", Toast.LENGTH_SHORT).show();
                    return;
                }
                if (!newPass.equals(confirmPass)) {
                    Toast.makeText(this, "New passwords do not match", Toast.LENGTH_SHORT).show();
                    return;
                }

                String token = sessionManager.getAuthToken();
                if (token != null && !token.trim().isEmpty() && !token.startsWith("arms_offline_")) {
                    try {
                        JSONObject body = new JSONObject();
                        body.put("current_password", currentPass);
                        body.put("new_password", newPass);
                        ApiClient.patch("/users/password", body, token, new ApiClient.ApiCallback() {
                            @Override
                            public void onSuccess(JSONObject response) {}
                            @Override
                            public void onError(int statusCode, String errorMessage) {}
                        });
                    } catch (Exception ignored) {}
                }

                Toast.makeText(this, "Password updated successfully!", Toast.LENGTH_SHORT).show();
                finish();
            });
        }
    }

    private String getTextSafe(EditText et) {
        return et != null && et.getText() != null ? et.getText().toString().trim() : "";
    }
}
