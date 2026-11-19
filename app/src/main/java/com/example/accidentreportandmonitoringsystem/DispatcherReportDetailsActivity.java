package com.example.accidentreportandmonitoringsystem;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.os.Bundle;
import android.util.Base64;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import com.example.accidentreportandmonitoringsystem.remote.SessionManager;
import com.example.accidentreportandmonitoringsystem.remote.ValenciaGlobalIncidentStore;
import org.json.JSONArray;
import org.json.JSONObject;

public class DispatcherReportDetailsActivity extends AppCompatActivity {

    private TextView tvDetailStatus;
    private String incidentRef, incidentType, currentStatus, location, description;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_dispatcher_report_details);

        ImageButton ibBack = findViewById(R.id.ibBack);
        if (ibBack != null) {
            ibBack.setOnClickListener(v -> finish());
        }

        incidentRef = getIntent().getStringExtra("incident_ref");
        incidentType = getIntent().getStringExtra("incident_type");
        currentStatus = getIntent().getStringExtra("status");
        location = getIntent().getStringExtra("location");
        description = getIntent().getStringExtra("description");

        if (incidentType == null || incidentType.isEmpty()) incidentType = "EMERGENCY";
        if (incidentRef == null || incidentRef.isEmpty()) incidentRef = "ARMS-VAL";
        if (currentStatus == null || currentStatus.isEmpty()) currentStatus = "SUBMITTED";
        if (location == null || location.isEmpty()) location = "Valencia City";

        bindDetails();
        setupDispatcherActions();
        loadEvidencePhotoAsync(incidentRef);
    }

    private void bindDetails() {
        TextView tvDetailTitle = findViewById(R.id.tvDetailTitle);
        TextView tvDetailTimestamp = findViewById(R.id.tvDetailTimestamp);
        tvDetailStatus = findViewById(R.id.tvDetailStatus);
        TextView tvDetailLocation = findViewById(R.id.tvDetailLocation);

        if (tvDetailTitle != null) tvDetailTitle.setText(incidentType.replace("_", " "));
        if (tvDetailTimestamp != null) tvDetailTimestamp.setText("Ref: #" + incidentRef);
        if (tvDetailLocation != null) tvDetailLocation.setText(location);
        if (tvDetailStatus != null) {
            tvDetailStatus.setText(currentStatus);
            if (currentStatus.toUpperCase().contains("RESOLVED")) {
                tvDetailStatus.setBackgroundColor(Color.parseColor("#E8F5E9"));
                tvDetailStatus.setTextColor(Color.parseColor("#2E9D68"));
            } else {
                tvDetailStatus.setBackgroundColor(Color.parseColor("#FFEBEE"));
                tvDetailStatus.setTextColor(Color.parseColor("#DC2626"));
            }
        }
    }

    private void setupDispatcherActions() {
        View btnAssign = findViewById(R.id.btnAssignTeam);
        if (btnAssign != null) {
            btnAssign.setOnClickListener(v -> {
                String[] teams = {"🏢 CDRRMO (Disaster Response)", "🔥 BFP (Fire Protection)", "🛡️ PNP (Police Station)", "🏥 HEMS (Medical Health Office)"};
                new AlertDialog.Builder(this)
                    .setTitle("Assign Responder Team")
                    .setItems(teams, (dialog, which) -> {
                        String teamName = teams[which];
                        currentStatus = "ASSIGNED (" + teamName.split(" ")[1] + ")";
                        if (tvDetailStatus != null) tvDetailStatus.setText(currentStatus);
                        Toast.makeText(this, "🚨 Dispatched to " + teamName, Toast.LENGTH_LONG).show();
                        ValenciaGlobalIncidentStore.updateStatus(incidentRef, "ASSIGNED");
                    })
                    .setNegativeButton("Cancel", null)
                    .show();
            });
        }

        View btnReject = findViewById(R.id.btnRejectReport);
        if (btnReject != null) {
            btnReject.setOnClickListener(v -> {
                new AlertDialog.Builder(this)
                    .setTitle("Reject Report")
                    .setMessage("Are you sure you want to reject this emergency report?")
                    .setPositiveButton("Reject", (dialog, which) -> {
                        currentStatus = "REJECTED";
                        if (tvDetailStatus != null) tvDetailStatus.setText(currentStatus);
                        Toast.makeText(this, "❌ Report rejected.", Toast.LENGTH_SHORT).show();
                        ValenciaGlobalIncidentStore.updateStatus(incidentRef, "REJECTED");
                    })
                    .setNegativeButton("Cancel", null)
                    .show();
            });
        }
    }

    private void loadEvidencePhotoAsync(String reference) {
        final ImageView ivEvidencePhoto = findViewById(R.id.ivEvidencePhoto);
        final View cardEvidenceCard = findViewById(R.id.cardEvidenceCard);

        if (reference == null || reference.trim().isEmpty()) {
            if (cardEvidenceCard != null) cardEvidenceCard.setVisibility(View.GONE);
            return;
        }

        new Thread(() -> {
            try {
                String photoBase64 = "";
                SessionManager sm = new SessionManager(this);
                JSONArray reports = sm.getLocalReports();
                for (int i = 0; i < reports.length(); i++) {
                    JSONObject rep = reports.optJSONObject(i);
                    if (rep != null && rep.optString("incident_reference", "").equals(reference)) {
                        photoBase64 = rep.optString("photo_base64", "");
                        break;
                    }
                }

                if (photoBase64.isEmpty()) {
                    JSONArray globalReports = ValenciaGlobalIncidentStore.getReports();
                    for (int i = 0; i < globalReports.length(); i++) {
                        JSONObject rep = globalReports.optJSONObject(i);
                        if (rep != null && rep.optString("incident_reference", "").equals(reference)) {
                            photoBase64 = rep.optString("photo_base64", "");
                            break;
                        }
                    }
                }

                final String finalPhoto = photoBase64;
                if (finalPhoto != null && !finalPhoto.trim().isEmpty()) {
                    try {
                        byte[] decodedBytes = Base64.decode(finalPhoto, Base64.DEFAULT | Base64.NO_WRAP);
                        Bitmap bitmap = BitmapFactory.decodeByteArray(decodedBytes, 0, decodedBytes.length);
                        if (bitmap != null) {
                            int bmpWidth = bitmap.getWidth();
                            int bmpHeight = bitmap.getHeight();

                            runOnUiThread(() -> {
                                if (ivEvidencePhoto != null) {
                                    ivEvidencePhoto.setImageBitmap(bitmap);

                                    int screenWidth = getResources().getDisplayMetrics().widthPixels - dpToPx(40);
                                    int calculatedHeight = (int) (screenWidth * ((float) bmpHeight / bmpWidth));

                                    int minH = dpToPx(160);
                                    int maxH = dpToPx(600);
                                    if (calculatedHeight < minH) calculatedHeight = minH;
                                    if (calculatedHeight > maxH) calculatedHeight = maxH;

                                    ViewGroup.LayoutParams lp = ivEvidencePhoto.getLayoutParams();
                                    lp.height = calculatedHeight;
                                    ivEvidencePhoto.setLayoutParams(lp);

                                    if (cardEvidenceCard != null) {
                                        ViewGroup.LayoutParams cardLp = cardEvidenceCard.getLayoutParams();
                                        cardLp.height = calculatedHeight;
                                        cardEvidenceCard.setLayoutParams(cardLp);
                                        cardEvidenceCard.setVisibility(View.VISIBLE);
                                    }

                                    ivEvidencePhoto.setVisibility(View.VISIBLE);
                                }
                            });
                        }
                    } catch (Exception ignored) {}
                } else {
                    runOnUiThread(() -> {
                        if (cardEvidenceCard != null) cardEvidenceCard.setVisibility(View.GONE);
                    });
                }
            } catch (Exception ignored) {}
        }).start();
    }

    private int dpToPx(int dp) {
        return (int) (dp * getResources().getDisplayMetrics().density);
    }
}
