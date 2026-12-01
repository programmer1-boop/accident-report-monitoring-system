package com.example.accidentreportandmonitoringsystem;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.graphics.Color;
import android.os.Bundle;
<<<<<<< HEAD
import android.widget.ImageButton;
import android.widget.TextView;
import android.widget.Toast;
import androidx.appcompat.app.AlertDialog;
=======
import android.view.View;
import android.widget.TextView;
>>>>>>> origin/main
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

<<<<<<< HEAD
            MaterialButton btnContinueGuest = findViewById(R.id.btnContinueGuest);
            ImageButton btnWelcomeHotlines = findViewById(R.id.btnWelcomeHotlines);
            MaterialButton btnSignIn = findViewById(R.id.btnSignIn);
            TextView tvSignUpLink = findViewById(R.id.tvSignUpLink);
=======
        MaterialButton btnSignIn = findViewById(R.id.btnSignIn);
        MaterialButton btnResponderPortal = findViewById(R.id.btnResponderPortal);
        TextView tvPendingSync = findViewById(R.id.tvWelcomePendingSync);
>>>>>>> origin/main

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
<<<<<<< HEAD

            if (btnWelcomeHotlines != null) {
                btnWelcomeHotlines.setOnClickListener(v -> showHotlinesDialog());
            }

            if (btnSignIn != null) {
                btnSignIn.setOnClickListener(v -> {
                    Intent intent = new Intent(WelcomeActivity.this, CitizenLoginActivity.class);
                    startActivity(intent);
                });
            }

            if (tvSignUpLink != null) {
                tvSignUpLink.setOnClickListener(v -> {
                    Intent intent = new Intent(WelcomeActivity.this, CitizenRegisterActivity.class);
                    startActivity(intent);
                });
            }
        } catch (Throwable t) {
            Toast.makeText(this, "Welcome Error: " + t.getMessage(), Toast.LENGTH_LONG).show();
            t.printStackTrace();
=======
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
>>>>>>> origin/main
        }
    }

    private void showHotlinesDialog() {
        String hotlines = "📞 Valencia City Emergency Responders:\n\n" +
                "🏢 CDRRMO (Disaster Response):\n(088) 828-1234\n\n" +
                "🔥 BFP (Fire Protection):\n(088) 828-1119\n\n" +
                "🛡️ PNP (Police Station):\n(088) 828-1221\n\n" +
                "🏥 HEMS / City Health Office:\n(088) 828-5555";

        new AlertDialog.Builder(this)
            .setTitle("Valencia Emergency Hotlines")
            .setMessage(hotlines)
            .setPositiveButton("Copy All", (dialog, which) -> {
                ClipboardManager clipboard = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
                ClipData clip = ClipData.newPlainText("Emergency Hotlines", hotlines);
                if (clipboard != null) {
                    clipboard.setPrimaryClip(clip);
                    Toast.makeText(this, "📋 Emergency hotlines copied to clipboard!", Toast.LENGTH_SHORT).show();
                }
            })
            .setNegativeButton("Close", null)
            .show();
    }
}
