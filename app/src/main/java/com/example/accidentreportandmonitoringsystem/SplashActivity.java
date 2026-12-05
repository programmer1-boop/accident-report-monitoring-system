package com.example.accidentreportandmonitoringsystem;

import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import androidx.appcompat.app.AppCompatActivity;
import com.example.accidentreportandmonitoringsystem.remote.SessionManager;

import java.util.Locale;

public class SplashActivity extends AppCompatActivity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().getDecorView().setBackgroundColor(android.graphics.Color.parseColor("#142B4A"));
        setContentView(R.layout.activity_splash);

        new Handler(Looper.getMainLooper()).postDelayed(() -> {
            SessionManager sessionManager = new SessionManager(SplashActivity.this);
            Intent intent = resolveStartDestination(sessionManager);
            startActivity(intent);
            finish();
        }, 700);
    }

    private Intent resolveStartDestination(SessionManager sm) {
        if (sm == null || !sm.isLoggedIn()) {
            return new Intent(this, WelcomeActivity.class);
        }

        String role = sm.getUserRole() != null ? sm.getUserRole().toUpperCase(Locale.ROOT) : "";
        String agency = sm.getUserAgency() != null ? sm.getUserAgency().toUpperCase(Locale.ROOT) : "";

        if ("CITIZEN".equals(role) || "CITIZEN".equals(agency)) {
            return new Intent(this, CitizenDashboardActivity.class);
        }
        if ("SUPER_ADMIN".equals(role) || "ADMIN".equals(role) || "SUPER_ADMIN".equals(agency)) {
            return new Intent(this, AdminDashboardActivity.class);
        }
        if (agency.contains("PNP") || role.contains("PNP")) {
            return new Intent(this, PnpDashboardActivity.class);
        }
        if (agency.contains("RED_CROSS") || agency.contains("REDCROSS") || agency.contains("RED CROSS") || role.contains("RED_CROSS")) {
            return new Intent(this, RedCrossDashboardActivity.class);
        }
        if (agency.contains("BFP") || agency.contains("FIRE") || role.contains("FIRE")) {
            return new Intent(this, BfpDashboardActivity.class);
        }
        if (agency.contains("MED") || agency.contains("HOSPITAL") || role.contains("MEDICAL")) {
            return new Intent(this, MedicalDashboardActivity.class);
        }
        return new Intent(this, WelcomeActivity.class);
    }
}
