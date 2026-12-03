package com.example.accidentreportandmonitoringsystem;

import android.os.Bundle;
import android.widget.ImageButton;
import android.widget.Toast;
import androidx.appcompat.app.AppCompatActivity;
import com.example.accidentreportandmonitoringsystem.remote.SessionManager;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.textfield.TextInputEditText;

public class EditProfileActivity extends AppCompatActivity {

    private SessionManager sessionManager;
    private TextInputEditText etEditName, etEditEmail, etEditPhone;
    private TextInputEditText etIceContactName, etIceContactPhone, etBloodType, etMedicalNotes;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_edit_profile);

        sessionManager = new SessionManager(this);

        ImageButton ibBack = findViewById(R.id.ibBack);
        etEditName = findViewById(R.id.etEditName);
        etEditEmail = findViewById(R.id.etEditEmail);
        etEditPhone = findViewById(R.id.etEditPhone);
        etIceContactName = findViewById(R.id.etIceContactName);
        etIceContactPhone = findViewById(R.id.etIceContactPhone);
        etBloodType = findViewById(R.id.etBloodType);
        etMedicalNotes = findViewById(R.id.etMedicalNotes);
        MaterialButton btnSaveProfile = findViewById(R.id.btnSaveProfile);

        if (ibBack != null) {
            ibBack.setOnClickListener(v -> finish());
        }

        if (etEditName != null) etEditName.setText(sessionManager.getUserName());
        if (etEditEmail != null) etEditEmail.setText(sessionManager.getUserEmail());
        if (etEditPhone != null) etEditPhone.setText(sessionManager.getUserPhone());
        if (etIceContactName != null) etIceContactName.setText(sessionManager.getEmergencyContactName());
        if (etIceContactPhone != null) etIceContactPhone.setText(sessionManager.getEmergencyContactPhone());
        if (etBloodType != null) etBloodType.setText(sessionManager.getBloodType());
        if (etMedicalNotes != null) etMedicalNotes.setText(sessionManager.getMedicalNotes());

        if (btnSaveProfile != null) {
            btnSaveProfile.setOnClickListener(v -> {
                String name = textOf(etEditName);
                String email = textOf(etEditEmail);
                String phone = textOf(etEditPhone);
                String iceName = textOf(etIceContactName);
                String icePhone = textOf(etIceContactPhone);
                String blood = textOf(etBloodType);
                String medNotes = textOf(etMedicalNotes);

                if (!name.isEmpty()) {
                    sessionManager.saveUserName(name);
                    if (!email.isEmpty()) sessionManager.saveUserEmail(email);
                    if (!phone.isEmpty()) sessionManager.saveUserPhone(phone);
                    sessionManager.saveEmergencyContact(iceName, icePhone);
                    sessionManager.saveMedicalInfo(blood, medNotes);

                    Toast.makeText(this, "✅ Profile & Emergency Medical Info saved!", Toast.LENGTH_SHORT).show();
                    finish();
                } else {
                    Toast.makeText(this, "Name cannot be empty", Toast.LENGTH_SHORT).show();
                }
            });
        }
    }

    private String textOf(TextInputEditText et) {
        return et != null && et.getText() != null ? et.getText().toString().trim() : "";
    }
}
