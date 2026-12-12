package com.example.accidentreportandmonitoringsystem;

import android.content.Intent;
import android.graphics.Color;
import android.net.Uri;
import android.os.Bundle;
import android.view.View;
import android.widget.TextView;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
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

        View dialogView = getLayoutInflater().inflate(R.layout.dialog_welcome_emergency_help, null);
        AlertDialog dialog = new AlertDialog.Builder(this)
                .setView(dialogView)
                .setCancelable(true)
                .create();
        if (dialog.getWindow() != null) {
            dialog.getWindow().setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(Color.TRANSPARENT));
        }

        TextView tvReportAction = dialogView.findViewById(R.id.tvHelpReportActionTitle);
        View cardReportAction = dialogView.findViewById(R.id.cardHelpReportAction);
        if (tvReportAction != null) {
            tvReportAction.setText(isCitizenLoggedIn ? "🚨 Send GPS Accident Report Now" : "🚨 Sign In as Citizen to Send GPS Accident Report");
        }
        if (cardReportAction != null) {
            cardReportAction.setOnClickListener(v -> {
                dialog.dismiss();
                if (isCitizenLoggedIn) {
                    startActivity(new Intent(this, ReportAccidentActivity.class));
                } else {
                    startActivity(new Intent(this, CitizenLoginActivity.class));
                }
            });
        }

        View rowPnp = dialogView.findViewById(R.id.rowHelpPnp);
        if (rowPnp != null) {
            rowPnp.setOnClickListener(v -> {
                dialog.dismiss();
                startActivity(new Intent(Intent.ACTION_DIAL, Uri.parse("tel:0888281221")));
            });
        }

        View rowRedCross = dialogView.findViewById(R.id.rowHelpRedCross);
        if (rowRedCross != null) {
            rowRedCross.setOnClickListener(v -> {
                dialog.dismiss();
                startActivity(new Intent(Intent.ACTION_DIAL, Uri.parse("tel:0888281234")));
            });
        }

        View rowBfp = dialogView.findViewById(R.id.rowHelpBfp);
        if (rowBfp != null) {
            rowBfp.setOnClickListener(v -> {
                dialog.dismiss();
                startActivity(new Intent(Intent.ACTION_DIAL, Uri.parse("tel:0888281119")));
            });
        }

        View rowMed = dialogView.findViewById(R.id.rowHelpMed);
        if (rowMed != null) {
            rowMed.setOnClickListener(v -> {
                dialog.dismiss();
                startActivity(new Intent(Intent.ACTION_DIAL, Uri.parse("tel:0888285555")));
            });
        }

        View btnClose = dialogView.findViewById(R.id.ibHelpDialogClose);
        if (btnClose != null) {
            btnClose.setOnClickListener(v -> dialog.dismiss());
        }

        dialog.show();
    }
}
