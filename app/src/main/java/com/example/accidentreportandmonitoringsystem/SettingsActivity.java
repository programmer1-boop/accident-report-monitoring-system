package com.example.accidentreportandmonitoringsystem;

import android.os.Bundle;
import android.view.View;
import android.widget.ImageButton;
import android.widget.TextView;
import android.widget.Toast;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.SwitchCompat;
import com.example.accidentreportandmonitoringsystem.notifications.ArmsNotificationHelper;
import com.example.accidentreportandmonitoringsystem.remote.SessionManager;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.card.MaterialCardView;

public class SettingsActivity extends AppCompatActivity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_settings);

        final SessionManager sessionManager = new SessionManager(this);

        ImageButton ibBack = findViewById(R.id.ibBack);
        SwitchCompat switchPushNotifications = findViewById(R.id.switchPushNotifications);
        SwitchCompat switchSoundAlerts = findViewById(R.id.switchSoundAlerts);
        SwitchCompat switchLocationSharing = findViewById(R.id.switchLocationSharing);
        View rowLanguage = findViewById(R.id.rowLanguageSelector);
        final TextView tvSelectedLanguage = findViewById(R.id.tvSelectedLanguage);
        MaterialButton btnTestAlarm = findViewById(R.id.btnTestDispatchAlarm);
        MaterialCardView cardAboutArms = findViewById(R.id.cardAboutArms);

        if (ibBack != null) {
            ibBack.setOnClickListener(v -> finish());
        }

        if (switchPushNotifications != null) {
            switchPushNotifications.setChecked(sessionManager.isPrefPushNotifications());
            switchPushNotifications.setOnCheckedChangeListener((buttonView, isChecked) -> {
                sessionManager.setPrefPushNotifications(isChecked);
                Toast.makeText(this, "Saved Push Notifications: " + (isChecked ? "ON" : "OFF"), Toast.LENGTH_SHORT).show();
            });
        }

        if (switchSoundAlerts != null) {
            switchSoundAlerts.setChecked(sessionManager.isPrefSoundAlerts());
            switchSoundAlerts.setOnCheckedChangeListener((buttonView, isChecked) -> {
                sessionManager.setPrefSoundAlerts(isChecked);
                Toast.makeText(this, "Saved Dispatch Alarms: " + (isChecked ? "ON" : "OFF"), Toast.LENGTH_SHORT).show();
            });
        }

        if (switchLocationSharing != null) {
            switchLocationSharing.setChecked(sessionManager.isPrefLocationSharing());
            switchLocationSharing.setOnCheckedChangeListener((buttonView, isChecked) -> {
                sessionManager.setPrefLocationSharing(isChecked);
                Toast.makeText(this, "Saved GPS Location Sharing: " + (isChecked ? "ON" : "OFF"), Toast.LENGTH_SHORT).show();
            });
        }

        if (tvSelectedLanguage != null) {
            tvSelectedLanguage.setText(sessionManager.getAppLanguage());
        }

        if (rowLanguage != null) {
            final String[] languages = new String[]{"English", "Bisaya (Cebuano)", "Tagalog (Filipino)"};
            rowLanguage.setOnClickListener(v -> new AlertDialog.Builder(this)
                    .setTitle("Select Preferred Language")
                    .setItems(languages, (d, which) -> {
                        String chosen = languages[which];
                        sessionManager.setAppLanguage(chosen);
                        if (tvSelectedLanguage != null) tvSelectedLanguage.setText(chosen);
                        Toast.makeText(this, "Language set to " + chosen, Toast.LENGTH_SHORT).show();
                    })
                    .show());
        }

        if (btnTestAlarm != null) {
            btnTestAlarm.setOnClickListener(v -> {
                boolean prevDuty = sessionManager.isResponderOnDuty();
                sessionManager.saveResponderOnDuty(true);
                ArmsNotificationHelper.triggerUrgentResponderAlarm(
                        this,
                        "🔔 Test Urgent Dispatch Siren",
                        "Emergency alarm sound and vibration verified."
                );
                sessionManager.saveResponderOnDuty(prevDuty);
                Toast.makeText(this, "Playing emergency dispatch test alarm...", Toast.LENGTH_SHORT).show();
            });
        }

        if (cardAboutArms != null) {
            cardAboutArms.setOnClickListener(v -> {
                new AlertDialog.Builder(this)
                    .setTitle("About ARMS")
                    .setMessage("Mobile-Based Accident Reporting System\nVersion 1.1.0\n\nValencia City, Bukidnon\n\nConnecting Citizens with PNP, Philippine Red Cross, Valencia City Fire Station, and Valencia Medical Center through real-time GPS dispatch and verified live photo evidence.")
                    .setPositiveButton("OK", (dialog, which) -> dialog.dismiss())
                    .show();
            });
        }
    }
}
