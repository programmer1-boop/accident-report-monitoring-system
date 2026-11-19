package com.example.accidentreportandmonitoringsystem;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.widget.ImageButton;
import android.widget.TextView;
import android.widget.Toast;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import com.google.android.material.button.MaterialButton;

public class WelcomeActivity extends AppCompatActivity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        try {
            getWindow().getDecorView().setBackgroundColor(android.graphics.Color.parseColor("#F4F6F9"));
            setContentView(R.layout.activity_welcome);

            MaterialButton btnContinueGuest = findViewById(R.id.btnContinueGuest);
            ImageButton btnWelcomeHotlines = findViewById(R.id.btnWelcomeHotlines);
            MaterialButton btnSignIn = findViewById(R.id.btnSignIn);
            TextView tvSignUpLink = findViewById(R.id.tvSignUpLink);

            if (btnContinueGuest != null) {
                btnContinueGuest.setOnClickListener(v -> {
                    Intent intent = new Intent(WelcomeActivity.this, GuestReportActivity.class);
                    startActivity(intent);
                });
            }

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
