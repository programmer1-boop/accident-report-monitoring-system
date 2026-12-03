package com.example.accidentreportandmonitoringsystem;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.os.Bundle;
import android.util.Base64;
import android.view.View;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.TextView;
import androidx.appcompat.app.AppCompatActivity;
import com.example.accidentreportandmonitoringsystem.remote.SessionManager;
import com.example.accidentreportandmonitoringsystem.remote.ValenciaGlobalIncidentStore;
import org.json.JSONArray;
import org.json.JSONObject;

public class CitizenReportDetailsActivity extends AppCompatActivity {

    private TextView tvDetailStatus;
    private ImageView ivStepAccept, ivStepEnRoute, ivStepOnScene, ivStepResolved;
    private TextView tvStepAccept, tvStepEnRoute, tvStepOnScene, tvStepResolved;
    private View lineAcceptToEnRoute, lineEnRouteToOnScene, lineOnSceneToResolved;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_citizen_report_details);

        ImageButton ibBack = findViewById(R.id.ibBack);
        if (ibBack != null) {
            ibBack.setOnClickListener(v -> finish());
        }

        String reference = getIntent().getStringExtra("incident_ref");
        String incidentType = getIntent().getStringExtra("incident_type");
        String status = getIntent().getStringExtra("status");
        String location = getIntent().getStringExtra("location");
        String description = getIntent().getStringExtra("description");

        if (incidentType == null || incidentType.isEmpty()) incidentType = "EMERGENCY";
        if (reference == null || reference.isEmpty()) reference = "ARMS-VAL";
        if (status == null || status.isEmpty()) status = "DISPATCHED";
        if (location == null || location.isEmpty()) location = "Valencia City";

        // Bind text details immediately on main thread for instant zero-lag response
        bindTextDetails(reference, incidentType, status, location, description);

        // Wire Live Responder GPS Tracking button for Citizens
        com.google.android.material.button.MaterialButton btnTrackResponder = findViewById(R.id.btnTrackLiveResponder);
        if (btnTrackResponder != null) {
            final String finalRef = reference;
            final String finalType = incidentType;
            final String finalLoc = location;
            btnTrackResponder.setOnClickListener(v -> {
                double lat = 7.9064;
                double lng = 125.0942;
                try {
                    SessionManager sm = new SessionManager(this);
                    JSONArray[] sources = new JSONArray[]{ValenciaGlobalIncidentStore.getReports(), sm.getLocalReports()};
                    for (JSONArray arr : sources) {
                        if (arr == null) continue;
                        for (int i = 0; i < arr.length(); i++) {
                            JSONObject rep = arr.optJSONObject(i);
                            if (rep != null && finalRef.equals(rep.optString("incident_reference", ""))) {
                                lat = rep.optDouble("latitude", 7.9064);
                                lng = rep.optDouble("longitude", 125.0942);
                                break;
                            }
                        }
                    }
                } catch (Exception ignored) {}

                double responderLat = 7.9064;
                double responderLng = 125.0942;
                JSONObject liveLoc = ValenciaGlobalIncidentStore.getResponderLocation(finalRef);
                if (liveLoc != null) {
                    responderLat = liveLoc.optDouble("latitude", 7.9064);
                    responderLng = liveLoc.optDouble("longitude", 125.0942);
                }

                android.content.Intent mapIntent = new android.content.Intent(this, IncidentLocationActivity.class);
                mapIntent.putExtra("is_dispatcher_map", true);
                mapIntent.putExtra("is_citizen_tracking", true);
                mapIntent.putExtra("incident_lat", lat);
                mapIntent.putExtra("incident_lng", lng);
                mapIntent.putExtra("station_lat", responderLat);
                mapIntent.putExtra("station_lng", responderLng);
                mapIntent.putExtra("incident_ref", finalRef);
                mapIntent.putExtra("incident_type", finalType);
                mapIntent.putExtra("address", finalLoc);
                startActivity(mapIntent);
            });
        }

        // Load photo evidence asynchronously on background thread
        loadEvidencePhotoAsync(reference);
        setupCitizenActionsAndResolutionProof(reference, status);
    }

    private void setupCitizenActionsAndResolutionProof(final String reference, final String status) {
        final SessionManager sm = new SessionManager(this);

        com.google.android.material.button.MaterialButton btnFirstAid = findViewById(R.id.btnCitizenWaitingFirstAid);
        if (btnFirstAid != null) {
            btnFirstAid.setOnClickListener(v ->
                    startActivity(new android.content.Intent(this, HelpSupportActivity.class)));
        }

        com.google.android.material.button.MaterialButton btnSceneUpdate = findViewById(R.id.btnCitizenSendSceneUpdate);
        if (btnSceneUpdate != null) {
            btnSceneUpdate.setOnClickListener(v -> {
                android.widget.EditText input = new android.widget.EditText(this);
                input.setHint("e.g. Northbound lane blocked, 1 more injured passenger");
                int pad = (int) (20 * getResources().getDisplayMetrics().density);
                android.widget.FrameLayout wrap = new android.widget.FrameLayout(this);
                wrap.setPadding(pad, pad / 2, pad, 0);
                wrap.addView(input);

                new androidx.appcompat.app.AlertDialog.Builder(this)
                        .setTitle("Send Live Scene Update")
                        .setMessage("Responders and dispatchers will immediately see this update on #" + reference + ".")
                        .setView(wrap)
                        .setPositiveButton("Send Update", (d, w) -> {
                            String msg = input.getText() != null ? input.getText().toString().trim() : "";
                            if (msg.isEmpty()) return;
                            sm.appendResponderNote(reference, "CITIZEN UPDATE", sm.getUserName(), msg);
                            android.widget.Toast.makeText(this, "✅ Scene update sent to responders!", android.widget.Toast.LENGTH_SHORT).show();
                        })
                        .setNegativeButton("Cancel", null)
                        .show();
            });
        }

        com.google.android.material.button.MaterialButton btnCancel = findViewById(R.id.btnCancelMistakenReport);
        if (btnCancel != null) {
            String upper = status != null ? status.trim().toUpperCase() : "PENDING";
            boolean canCancel = "PENDING".equals(upper) || "SUBMITTED".equals(upper) || "UNDER_REVIEW".equals(upper);
            btnCancel.setVisibility(canCancel ? View.VISIBLE : View.GONE);
            btnCancel.setOnClickListener(v -> new androidx.appcompat.app.AlertDialog.Builder(this)
                    .setTitle("Cancel Mistaken Report?")
                    .setMessage("Are you sure #" + reference + " was sent by mistake? This will mark the report as CANCELLED.")
                    .setPositiveButton("Yes, Cancel Report", (d, w) -> {
                        sm.updateLocalReportStatus(reference, "CANCELLED");
                        ValenciaGlobalIncidentStore.updateStatus(reference, "CANCELLED");
                        android.widget.Toast.makeText(this, "Report #" + reference + " cancelled.", android.widget.Toast.LENGTH_SHORT).show();
                        finish();
                    })
                    .setNegativeButton("Keep Active", null)
                    .show());
        }

        final View cardResProof = findViewById(R.id.cardResolutionProof);
        final ImageView ivResProof = findViewById(R.id.ivResolutionProofPhoto);
        String resPhotoB64 = sm.getResolutionPhoto(reference);
        if (cardResProof != null && ivResProof != null && !resPhotoB64.isEmpty()) {
            try {
                byte[] bytes = Base64.decode(resPhotoB64, Base64.DEFAULT | Base64.NO_WRAP);
                Bitmap bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.length);
                if (bmp != null) {
                    ivResProof.setImageBitmap(bmp);
                    cardResProof.setVisibility(View.VISIBLE);
                }
            } catch (Exception ignored) {}
        }
    }

    private void bindTextDetails(String reference, String incidentType, String status, String location, String description) {
        TextView tvDetailTitle = findViewById(R.id.tvDetailTitle);
        TextView tvDetailTimestamp = findViewById(R.id.tvDetailTimestamp);
        tvDetailStatus = findViewById(R.id.tvDetailStatus);
        TextView tvDetailLocation = findViewById(R.id.tvDetailLocation);

        ivStepAccept = findViewById(R.id.ivStepAccept);
        tvStepAccept = findViewById(R.id.tvStepAccept);
        lineAcceptToEnRoute = findViewById(R.id.lineAcceptToEnRoute);

        ivStepEnRoute = findViewById(R.id.ivStepEnRoute);
        tvStepEnRoute = findViewById(R.id.tvStepEnRoute);
        lineEnRouteToOnScene = findViewById(R.id.lineEnRouteToOnScene);

        ivStepOnScene = findViewById(R.id.ivStepOnScene);
        tvStepOnScene = findViewById(R.id.tvStepOnScene);
        lineOnSceneToResolved = findViewById(R.id.lineOnSceneToResolved);

        ivStepResolved = findViewById(R.id.ivStepResolved);
        tvStepResolved = findViewById(R.id.tvStepResolved);

        if (tvDetailTitle != null) {
            tvDetailTitle.setText(incidentType.replace("_", " "));
        }
        if (reference != null && tvDetailTimestamp != null) {
            tvDetailTimestamp.setText("Ref: #" + reference);
        }

        if (tvDetailLocation != null) {
            String shortLocation = location;
            if (shortLocation.contains("(")) {
                shortLocation = shortLocation.substring(0, shortLocation.indexOf("(")).trim();
            }
            if (shortLocation.startsWith("Emergency Incident at ")) {
                shortLocation = shortLocation.replace("Emergency Incident at ", "").trim();
            }
            if (shortLocation.length() > 60) {
                shortLocation = shortLocation.substring(0, 57) + "...";
            }
            tvDetailLocation.setText(shortLocation);
        }

        updateSequentialTimeline(status);
    }

    private void loadEvidencePhotoAsync(String reference) {
        final ImageView ivEvidencePhoto = findViewById(R.id.ivEvidencePhoto);
        final View cardEvidenceCard = findViewById(R.id.cardEvidenceCard);

        if (ivEvidencePhoto != null) ivEvidencePhoto.setVisibility(View.GONE);
        if (cardEvidenceCard != null) cardEvidenceCard.setVisibility(View.GONE);

        if (reference == null || reference.trim().isEmpty()) return;

        new Thread(() -> {
            try {
                String photoBase64 = "";
                SessionManager sm = new SessionManager(this);
                JSONArray reports = sm.getLocalReports();
                for (int i = 0; i < reports.length(); i++) {
                    JSONObject rep = reports.getJSONObject(i);
                    if (rep.optString("incident_reference", "").equals(reference)) {
                        photoBase64 = rep.optString("photo_base64", "");
                        break;
                    }
                }

                if (photoBase64.isEmpty()) {
                    JSONArray globalReports = ValenciaGlobalIncidentStore.getReports();
                    for (int i = 0; i < globalReports.length(); i++) {
                        JSONObject rep = globalReports.getJSONObject(i);
                        if (rep.optString("incident_reference", "").equals(reference)) {
                            photoBase64 = rep.optString("photo_base64", "");
                            break;
                        }
                    }
                }

                if (!photoBase64.isEmpty()) {
                    byte[] decodedBytes = Base64.decode(photoBase64, Base64.DEFAULT | Base64.NO_WRAP);
                    Bitmap bitmap = BitmapFactory.decodeByteArray(decodedBytes, 0, decodedBytes.length);
                    if (bitmap != null) {
                        runOnUiThread(() -> {
                            if (ivEvidencePhoto != null) {
                                ivEvidencePhoto.setImageBitmap(bitmap);
                                ivEvidencePhoto.setVisibility(View.VISIBLE);
                            }
                            if (cardEvidenceCard != null) {
                                cardEvidenceCard.setVisibility(View.VISIBLE);
                            }
                        });
                    }
                }
            } catch (Exception ignored) {}
        }).start();
    }

    private void updateSequentialTimeline(String status) {
        if (tvDetailStatus != null) {
            tvDetailStatus.setText(status);
        }
        String upper = status.toUpperCase();

        int green = Color.parseColor("#2E9D68");
        int blue = Color.parseColor("#2563EB");
        int red = Color.parseColor("#DC2626");
        int gray = Color.parseColor("#64748B");

        if (upper.contains("RESOLVED")) {
            if (tvDetailStatus != null) {
                tvDetailStatus.setBackgroundColor(Color.parseColor("#E8F5E9"));
                tvDetailStatus.setTextColor(green);
            }
            activateStep(ivStepAccept, tvStepAccept, lineAcceptToEnRoute, green);
            activateStep(ivStepEnRoute, tvStepEnRoute, lineEnRouteToOnScene, green);
            activateStep(ivStepOnScene, tvStepOnScene, lineOnSceneToResolved, green);
            activateStep(ivStepResolved, tvStepResolved, null, green);
        } else if (upper.contains("ON SCENE")) {
            if (tvDetailStatus != null) {
                tvDetailStatus.setBackgroundColor(Color.parseColor("#FFEBEE"));
                tvDetailStatus.setTextColor(red);
            }
            activateStep(ivStepAccept, tvStepAccept, lineAcceptToEnRoute, green);
            activateStep(ivStepEnRoute, tvStepEnRoute, lineEnRouteToOnScene, green);
            activateStep(ivStepOnScene, tvStepOnScene, lineOnSceneToResolved, green);
            deactivateStep(ivStepResolved, tvStepResolved, gray);
        } else if (upper.contains("EN ROUTE")) {
            if (tvDetailStatus != null) {
                tvDetailStatus.setBackgroundColor(Color.parseColor("#FFEBEE"));
                tvDetailStatus.setTextColor(red);
            }
            activateStep(ivStepAccept, tvStepAccept, lineAcceptToEnRoute, green);
            activateStep(ivStepEnRoute, tvStepEnRoute, lineEnRouteToOnScene, green);
            deactivateStep(ivStepOnScene, tvStepOnScene, gray);
            deactivateStep(ivStepResolved, tvStepResolved, gray);
            if (lineOnSceneToResolved != null) lineOnSceneToResolved.setBackgroundColor(Color.parseColor("#E2E8F0"));
        } else if (upper.contains("ACCEPTED") || upper.contains("DISPATCHED")) {
            if (tvDetailStatus != null) {
                tvDetailStatus.setBackgroundColor(Color.parseColor("#E3F2FD"));
                tvDetailStatus.setTextColor(blue);
            }
            activateStep(ivStepAccept, tvStepAccept, lineAcceptToEnRoute, blue);
            deactivateStep(ivStepEnRoute, tvStepEnRoute, gray);
            deactivateStep(ivStepOnScene, tvStepOnScene, gray);
            deactivateStep(ivStepResolved, tvStepResolved, gray);
            if (lineEnRouteToOnScene != null) lineEnRouteToOnScene.setBackgroundColor(Color.parseColor("#E2E8F0"));
            if (lineOnSceneToResolved != null) lineOnSceneToResolved.setBackgroundColor(Color.parseColor("#E2E8F0"));
        }
    }

    private void activateStep(ImageView iv, TextView tv, View line, int color) {
        if (iv != null) iv.setColorFilter(color);
        if (tv != null) tv.setTextColor(color);
        if (line != null) line.setBackgroundColor(color);
    }

    private void deactivateStep(ImageView iv, TextView tv, int color) {
        if (iv != null) iv.setColorFilter(color);
        if (tv != null) tv.setTextColor(color);
    }
}
