package com.example.accidentreportandmonitoringsystem;

import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.widget.ImageButton;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import com.google.android.material.button.MaterialButton;

public class HelpSupportActivity extends AppCompatActivity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_help_support);

        ImageButton ibBack = findViewById(R.id.ibBack);
        if (ibBack != null) {
            ibBack.setOnClickListener(v -> finish());
        }

        MaterialButton btnCall = findViewById(R.id.btnCallCommandCenter);
        if (btnCall != null) {
            btnCall.setOnClickListener(v -> {
                try {
                    startActivity(new Intent(Intent.ACTION_DIAL, Uri.parse("tel:0888281234")));
                } catch (Exception ignored) {}
            });
        }

        bindGuideButton(R.id.btnGuideSpineSafety,
                "🦴 Neck, Head & Spine Injury Safety",
                "• DO NOT move an injured rider or passenger unless there is immediate fire or explosion danger.\n"
                        + "• DO NOT remove a motorcycle helmet—wait for Red Cross / EMS paramedics.\n"
                        + "• Keep the victim still, talk calmly to keep them awake, and warn oncoming vehicles at least 20 meters away.");

        bindGuideButton(R.id.btnGuideBleeding,
                "🩸 Severe Bleeding Control",
                "• Apply firm, direct pressure over the wound using a clean cloth, shirt, or sterile gauze.\n"
                        + "• Do NOT pull out embedded glass or metal objects—pad around them.\n"
                        + "• Keep pressure steady until Red Cross or Valencia Medical Center EMS arrives.");

        bindGuideButton(R.id.btnGuideFireHazard,
                "🔥 Vehicle Smoke & Fuel Leak Safety",
                "• Turn off vehicle ignitions immediately if safe to reach.\n"
                        + "• Keep all bystanders at least 30–50 meters back; strictly NO smoking or open flames.\n"
                        + "• Use a dry-chemical fire extinguisher aimed at the base of flames only if the fire is small.");

        bindGuideButton(R.id.btnGuideCpr,
                "💓 Unresponsive Victim & Hands-Only CPR",
                "• Tap the shoulder and shout 'Are you okay?' Check for normal breathing for 5–10 seconds.\n"
                        + "• If unresponsive and NOT breathing normally, place the heel of your hand in the center of the chest.\n"
                        + "• Push hard and fast (100–120 compressions per minute, ~2 inches deep) without stopping until paramedics take over.");
    }

    private void bindGuideButton(int id, String title, String message) {
        MaterialButton btn = findViewById(id);
        if (btn != null) {
            btn.setOnClickListener(v -> new AlertDialog.Builder(this)
                    .setTitle(title)
                    .setMessage(message)
                    .setPositiveButton("Got It", null)
                    .show());
        }
    }
}
