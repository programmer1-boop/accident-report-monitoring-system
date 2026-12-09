package com.example.accidentreportandmonitoringsystem;

import android.os.Bundle;
import android.text.InputType;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.Toast;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import com.example.accidentreportandmonitoringsystem.remote.ApiClient;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.textfield.TextInputEditText;
import org.json.JSONObject;

/**
 * Password Reset Flow (Section 4).
 * Requests a signed reset token via `/api/auth/forgot-password` and completes password update via `/api/auth/reset-password`.
 */
public class ForgotPasswordActivity extends AppCompatActivity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_forgot_password);

        android.view.View ibBack = findViewById(R.id.ibBack);
        if (ibBack != null) ibBack.setOnClickListener(v -> finish());

        TextInputEditText etForgotEmail = findViewById(R.id.etForgotEmail);
        MaterialButton btnResetPasswordSubmit = findViewById(R.id.btnResetPasswordSubmit);

        if (btnResetPasswordSubmit != null) {
            btnResetPasswordSubmit.setOnClickListener(v -> {
                String email = etForgotEmail != null && etForgotEmail.getText() != null
                        ? etForgotEmail.getText().toString().trim() : "";
                if (email.isEmpty()) {
                    Toast.makeText(this, "Please enter your registered email address.", Toast.LENGTH_SHORT).show();
                    return;
                }

                btnResetPasswordSubmit.setEnabled(false);
                btnResetPasswordSubmit.setText("Requesting Reset Token...");

                try {
                    JSONObject payload = new JSONObject();
                    payload.put("email", email);
                    ApiClient.post("/auth/forgot-password", payload, null, new ApiClient.ApiCallback() {
                        @Override
                        public void onSuccess(JSONObject response) {
                            btnResetPasswordSubmit.setEnabled(true);
                            btnResetPasswordSubmit.setText("Send Reset Code");
                            String previewToken = response.optString("reset_token", "");
                            showCompleteResetDialog(previewToken);
                        }

                        @Override
                        public void onError(int statusCode, String errorMessage) {
                            btnResetPasswordSubmit.setEnabled(true);
                            btnResetPasswordSubmit.setText("Send Reset Code");
                            Toast.makeText(ForgotPasswordActivity.this, errorMessage, Toast.LENGTH_LONG).show();
                        }
                    });
                } catch (Exception e) {
                    btnResetPasswordSubmit.setEnabled(true);
                    btnResetPasswordSubmit.setText("Send Reset Code");
                }
            });
        }
    }

    private void showCompleteResetDialog(String prefilledToken) {
        LinearLayout container = new LinearLayout(this);
        container.setOrientation(LinearLayout.VERTICAL);
        int pad = (int) (20 * getResources().getDisplayMetrics().density);
        container.setPadding(pad, pad / 2, pad, 0);

        EditText etToken = new EditText(this);
        etToken.setHint("Reset Token");
        if (prefilledToken != null && !prefilledToken.isEmpty() && !"null".equals(prefilledToken)) {
            etToken.setText(prefilledToken);
        }
        container.addView(etToken);

        EditText etNewPass = new EditText(this);
        etNewPass.setHint("New Password (min 6 characters)");
        etNewPass.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        container.addView(etNewPass);

        new AlertDialog.Builder(this)
                .setTitle("Set New Password")
                .setMessage("Enter the reset token and your new password.")
                .setView(container)
                .setPositiveButton("Update Password", (dialog, which) -> {
                    String token = etToken.getText().toString().trim();
                    String newPwd = etNewPass.getText().toString().trim();
                    if (token.isEmpty() || newPwd.length() < 6) {
                        Toast.makeText(this, "Valid token and 6+ character password required.", Toast.LENGTH_LONG).show();
                        return;
                    }
                    submitNewPassword(token, newPwd);
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void submitNewPassword(String resetToken, String newPassword) {
        try {
            JSONObject payload = new JSONObject();
            payload.put("reset_token", resetToken);
            payload.put("new_password", newPassword);
            ApiClient.post("/auth/reset-password", payload, null, new ApiClient.ApiCallback() {
                @Override
                public void onSuccess(JSONObject response) {
                    Toast.makeText(ForgotPasswordActivity.this,
                            response.optString("message", "Password updated successfully!"),
                            Toast.LENGTH_LONG).show();
                    finish();
                }

                @Override
                public void onError(int statusCode, String errorMessage) {
                    Toast.makeText(ForgotPasswordActivity.this, errorMessage, Toast.LENGTH_LONG).show();
                }
            });
        } catch (Exception e) {
            Toast.makeText(this, "Reset error: " + e.getMessage(), Toast.LENGTH_LONG).show();
        }
    }
}
