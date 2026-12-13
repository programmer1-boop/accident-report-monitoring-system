package com.example.accidentreportandmonitoringsystem;

import android.os.Bundle;
import android.widget.ImageButton;
import android.widget.Toast;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.SwitchCompat;
import com.example.accidentreportandmonitoringsystem.remote.SessionManager;

public class NotificationPreferencesActivity extends AppCompatActivity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_notification_preferences);

        final SessionManager sessionManager = new SessionManager(this);

        ImageButton ibBack = findViewById(R.id.ibBack);
        SwitchCompat switchPushNotifications = findViewById(R.id.switchPushNotifications);
        SwitchCompat switchSoundAlerts = findViewById(R.id.switchSoundAlerts);
        SwitchCompat switchLocationSharing = findViewById(R.id.switchLocationSharing);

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
    }
}
