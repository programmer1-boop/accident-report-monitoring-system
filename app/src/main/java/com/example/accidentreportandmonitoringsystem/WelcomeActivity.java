package com.example.accidentreportandmonitoringsystem;

import android.content.Intent;
import android.graphics.Color;
import android.net.Uri;
import android.os.Bundle;
import android.view.View;
import android.widget.TextView;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import com.example.accidentreportandmonitoringsystem.CameraCaptureActivity;
import com.example.accidentreportandmonitoringsystem.remote.OfflineReportSyncManager;
import com.example.accidentreportandmonitoringsystem.remote.SessionManager;
import com.google.android.material.button.MaterialButton;

/**
 * Welcome Screen with strictly two separate entry points (Sections 4 & 21):
 * 1) Citizen / Resident (Login | Register)
 * 2) Emergency Responder & Super Admin (ResponderLoginActivity — Login only, no self-registration)
 */
public class WelcomeActivity extends AppCompatActivity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().getDecorView().setBackgroundColor(Color.parseColor("#0F2442"));
        setContentView(R.layout.activity_welcome);

        MaterialButton btnSignIn = findViewById(R.id.btnSignIn);
        MaterialButton btnResponderPortal = findViewById(R.id.btnResponderPortal);
        MaterialButton btnEmergencyHelp = findViewById(R.id.btnWelcomeEmergencyHelp);
        TextView tvPendingSync = findViewById(R.id.tvWelcomePendingSync);

        if (tvPendingSync != null) {
            tvPendingSync.setOnClickListener(v -> triggerPendingSync());
        }

        if (btnSignIn != null) {
            btnSignIn.setOnClickListener(v -> startActivity(new Intent(this, CitizenLoginActivity.class)));
        }

        if (btnResponderPortal != null) {
            btnResponderPortal.setOnClickListener(v -> startActivity(new Intent(this, ResponderLoginActivity.class)));
        }

        if (btnEmergencyHelp != null) {
            btnEmergencyHelp.setOnClickListener(v -> showQuickEmergencyHelpDialog());
        }
    }

    private void showQuickEmergencyHelpDialog() {
        final SessionManager sm = new SessionManager(this);
        final boolean isCitizenLoggedIn = sm.isLoggedIn() && "CITIZEN".equalsIgnoreCase(sm.getUserRole());
        final String[] options = new String[]{
                isCitizenLoggedIn
                        ? "🚨 Send GPS Accident Report Now"
                        : "🚨 Sign In as Citizen to Send GPS Accident Report",
                "🚓 Call PNP Valencia Police — (088) 828-1221",
                "🚑 Call Philippine Red Cross — (088) 828-1234",
                "🚒 Call Valencia Fire Station (BFP) — (088) 828-1119",
                "🏥 Call Valencia Medical Center — (088) 828-5555"
        };
        final String[] numbers = new String[]{
                "",
                "tel:0888281221",
                "tel:0888281234",
                "tel:0888281119",
                "tel:0888285555"
        };

        new AlertDialog.Builder(this)
                .setTitle("24/7 Valencia Emergency Help")
                .setItems(options, (dialog, which) -> {
                    if (which == 0) {
                        if (isCitizenLoggedIn) {
                            startActivity(new Intent(this, ReportAccidentActivity.class));
                        } else {
                            startActivity(new Intent(this, CitizenLoginActivity.class));
                        }
                    } else if (which > 0 && which < numbers.length) {
                        try {
                            startActivity(new Intent(Intent.ACTION_DIAL, Uri.parse(numbers[which])));
                        } catch (Exception ignored) {}
                    }
                })
                .setNegativeButton("Close", null)
                .show();
    }

    @Override
    protected void onResume() {
        super.onResume();
        triggerPendingSync();
    }

    private void triggerPendingSync() {
        TextView tvPendingSync = findViewById(R.id.tvWelcomePendingSync);
        SessionManager sm = new SessionManager(this);
        int pendingCount = sm.getPendingSyncReports().length();
        if (tvPendingSync != null) {
            if (pendingCount > 0) {
                boolean hasToken = sm.isLoggedIn() && "CITIZEN".equalsIgnoreCase(sm.getUserRole());
                tvPendingSync.setText(hasToken
                        ? "Pending offline upload: " + pendingCount + " report(s) — Tap to retry sync"
                        : "Pending offline upload: " + pendingCount + " report(s) — Sign in as Citizen to upload");
                tvPendingSync.setVisibility(View.VISIBLE);
            } else {
                tvPendingSync.setVisibility(View.GONE);
            }
        }
        if (pendingCount > 0 && !(sm.isLoggedIn() && "CITIZEN".equalsIgnoreCase(sm.getUserRole()))) {
            return;
        }
        if (pendingCount > 0) {
            OfflineReportSyncManager.syncPendingReports(this, remaining -> {
                if (tvPendingSync != null) {
                    if (remaining > 0) {
                        tvPendingSync.setText("Pending offline upload: " + remaining + " report(s) — Tap to retry sync");
                        tvPendingSync.setVisibility(View.VISIBLE);
                    } else {
                        tvPendingSync.setVisibility(View.GONE);
                    }
                }
            });
        }
    }
}
