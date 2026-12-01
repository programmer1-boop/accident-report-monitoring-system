package com.example.accidentreportandmonitoringsystem;

import android.content.Intent;
import android.graphics.Color;
import android.os.Bundle;
import android.view.View;
import android.widget.TextView;
import androidx.appcompat.app.AppCompatActivity;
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
                tvPendingSync.setText("Pending offline upload: " + pendingCount + " report(s) — Tap to retry sync");
                tvPendingSync.setVisibility(View.VISIBLE);
            } else {
                tvPendingSync.setVisibility(View.GONE);
            }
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
