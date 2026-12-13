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

public class PersonalDetailsActivity extends AppCompatActivity {

    private SessionManager sessionManager;
    private EditText etEditFirstName, etEditMiddleName, etEditLastName, etEditAge, etEditGender;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_personal_details);

        sessionManager = new SessionManager(this);

        ImageButton ibBack = findViewById(R.id.ibBack);
        etEditFirstName = findViewById(R.id.etEditFirstName);
        etEditMiddleName = findViewById(R.id.etEditMiddleName);
        etEditLastName = findViewById(R.id.etEditLastName);
        etEditAge = findViewById(R.id.etEditAge);
        etEditGender = findViewById(R.id.etEditGender);
        MaterialButton btnSave = findViewById(R.id.btnSavePersonalDetails);

        if (ibBack != null) {
            ibBack.setOnClickListener(v -> finish());
        }

        if (etEditFirstName != null) etEditFirstName.setText(sessionManager.getUserFirstName());
        if (etEditMiddleName != null) etEditMiddleName.setText(sessionManager.getUserMiddleName());
        if (etEditLastName != null) etEditLastName.setText(sessionManager.getUserLastName());
        if (etEditAge != null) etEditAge.setText(sessionManager.getUserAge());
        if (etEditGender != null) etEditGender.setText(sessionManager.getUserGender());

        // Fallback: if individual names aren't set yet but full name is set, try splitting full name
        if (isEmpty(etEditFirstName) && isEmpty(etEditLastName)) {
            String currentName = sessionManager.getUserName();
            if (currentName != null && !currentName.isEmpty()) {
                String[] parts = currentName.trim().split("\\s+");
                if (parts.length == 1) {
                    if (etEditFirstName != null) etEditFirstName.setText(parts[0]);
                } else if (parts.length == 2) {
                    if (etEditFirstName != null) etEditFirstName.setText(parts[0]);
                    if (etEditLastName != null) etEditLastName.setText(parts[1]);
                } else if (parts.length >= 3) {
                    if (etEditFirstName != null) etEditFirstName.setText(parts[0]);
                    StringBuilder middle = new StringBuilder();
                    for (int i = 1; i < parts.length - 1; i++) {
                        if (i > 1) middle.append(" ");
                        middle.append(parts[i]);
                    }
                    if (etEditMiddleName != null) etEditMiddleName.setText(middle.toString());
                    if (etEditLastName != null) etEditLastName.setText(parts[parts.length - 1]);
                }
            }
        }

        if (btnSave != null) {
            btnSave.setOnClickListener(v -> {
                String firstName = getTextSafe(etEditFirstName);
                String middleName = getTextSafe(etEditMiddleName);
                String lastName = getTextSafe(etEditLastName);
                String age = getTextSafe(etEditAge);
                String gender = getTextSafe(etEditGender);

                if (!firstName.isEmpty() || !lastName.isEmpty()) {
                    sessionManager.saveUserFirstName(firstName);
                    sessionManager.saveUserMiddleName(middleName);
                    sessionManager.saveUserLastName(lastName);
                    sessionManager.saveUserAge(age);
                    sessionManager.saveUserGender(gender);

                    StringBuilder fullName = new StringBuilder(firstName);
                    if (!middleName.isEmpty()) {
                        fullName.append(" ").append(middleName);
                    }
                    if (!lastName.isEmpty()) {
                        fullName.append(" ").append(lastName);
                    }
                    String combinedName = fullName.toString().trim();
                    if (!combinedName.isEmpty()) {
                        sessionManager.saveUserName(combinedName);
                    }

                    String token = sessionManager.getAuthToken();
                    if (token != null && !token.trim().isEmpty() && !token.startsWith("arms_offline_")) {
                        try {
                            JSONObject body = new JSONObject();
                            body.put("full_name", combinedName);
                            body.put("first_name", firstName);
                            body.put("middle_name", middleName);
                            body.put("last_name", lastName);
                            body.put("age", age);
                            body.put("gender", gender);
                            ApiClient.patch("/users/me", body, token, new ApiClient.ApiCallback() {
                                @Override
                                public void onSuccess(JSONObject response) {}
                                @Override
                                public void onError(int statusCode, String errorMessage) {}
                            });
                        } catch (Exception ignored) {}
                    }

                    Toast.makeText(this, "Personal details updated successfully!", Toast.LENGTH_SHORT).show();
                    finish();
                } else {
                    Toast.makeText(this, "Please enter at least First Name or Last Name", Toast.LENGTH_SHORT).show();
                }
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
