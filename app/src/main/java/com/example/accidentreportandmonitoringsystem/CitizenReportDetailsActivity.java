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

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

public class CitizenReportDetailsActivity extends AppCompatActivity {

    private TextView tvDetailStatus;
    private ImageView ivStepAccept, ivStepEnRoute, ivStepOnScene, ivStepResolved;
    private TextView tvStepAccept, tvStepEnRoute, tvStepOnScene, tvStepResolved;
    private View lineAcceptToEnRoute, lineEnRouteToOnScene, lineOnSceneToResolved;
    private String currentIncidentRef, currentIncidentType, currentStatusVal, currentIncidentLocation;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_citizen_report_details);

        ImageButton ibBack = findViewById(R.id.ibBack);
        if (ibBack != null) {
            ibBack.setOnClickListener(v -> finish());
        }

        currentIncidentRef = getIntent().getStringExtra("incident_ref");
        currentIncidentType = getIntent().getStringExtra("incident_type");
        currentStatusVal = getIntent().getStringExtra("status");
        currentIncidentLocation = getIntent().getStringExtra("location");

        if (currentIncidentType == null || currentIncidentType.isEmpty()) currentIncidentType = "EMERGENCY";
        if (currentIncidentRef == null || currentIncidentRef.isEmpty()) currentIncidentRef = "ARMS-VAL";
        if (currentStatusVal == null || currentStatusVal.isEmpty()) currentStatusVal = "DISPATCHED";
        if (currentIncidentLocation == null || currentIncidentLocation.isEmpty()) currentIncidentLocation = "Valencia City";

<<<<<<< HEAD
        bindTextDetails(currentIncidentRef, currentIncidentType, currentStatusVal, currentIncidentLocation);
        loadEvidencePhotoAsync(currentIncidentRef);
        setupDispatcherActions();
=======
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
>>>>>>> origin/main
    }

    private void setupDispatcherActions() {
        SessionManager sm = new SessionManager(this);
        String role = sm.getUserRole();
        if ("DISPATCHER".equalsIgnoreCase(role) || "ADMIN".equalsIgnoreCase(role) || "SUPER_ADMIN".equalsIgnoreCase(role)) {
            View cardActions = findViewById(R.id.cardDispatcherActions);
            if (cardActions != null) {
                cardActions.setVisibility(View.VISIBLE);

                View btnVerify = findViewById(R.id.btnVerifyReport);
                if (btnVerify != null) {
                    btnVerify.setOnClickListener(v -> {
                        Toast.makeText(this, "✅ Report successfully verified by dispatcher!", Toast.LENGTH_SHORT).show();
                        currentStatusVal = "VERIFIED";
                        updateSequentialTimeline(currentStatusVal);
                        bindTimelineTimes(currentStatusVal, System.currentTimeMillis() - 10 * 60 * 1000L);
                        ValenciaGlobalIncidentStore.updateStatus(currentIncidentRef, "VERIFIED");
                    });
                }

                View btnAssign = findViewById(R.id.btnAssignTeam);
                if (btnAssign != null) {
                    btnAssign.setOnClickListener(v -> {
                        String[] teams = {"🏢 CDRRMO (Disaster Response)", "🔥 BFP (Fire Protection)", "🛡️ PNP (Police Station)", "🏥 HEMS (Medical Health Office)"};
                        new AlertDialog.Builder(this)
                            .setTitle("Assign Responder Team")
                            .setItems(teams, (dialog, which) -> {
                                String teamName = teams[which];
                                Toast.makeText(this, "🚨 Dispatched to " + teamName, Toast.LENGTH_LONG).show();
                                currentStatusVal = "ASSIGNED (" + teamName.split(" ")[1] + ")";
                                updateSequentialTimeline(currentStatusVal);
                                bindTimelineTimes(currentStatusVal, System.currentTimeMillis() - 10 * 60 * 1000L);
                                ValenciaGlobalIncidentStore.updateStatus(currentIncidentRef, "ASSIGNED");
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
                            .setMessage("Are you sure you want to reject this emergency incident report?")
                            .setPositiveButton("Reject", (dialog, which) -> {
                                Toast.makeText(this, "❌ Report rejected.", Toast.LENGTH_SHORT).show();
                                currentStatusVal = "REJECTED";
                                updateSequentialTimeline(currentStatusVal);
                                ValenciaGlobalIncidentStore.updateStatus(currentIncidentRef, "REJECTED");
                            })
                            .setNegativeButton("Cancel", null)
                            .show();
                    });
                }
            }
        }
    }

    private void bindTextDetails(String reference, String incidentType, String status, String location) {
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
        bindTimelineTimes(status, System.currentTimeMillis() - 15 * 60 * 1000L);
    }

    private void bindTimelineTimes(String status, long baseTimestamp) {
        TextView tvTimeSubmit = findViewById(R.id.tvTimeSubmit);
        TextView tvTimeAccept = findViewById(R.id.tvTimeAccept);
        TextView tvTimeEnRoute = findViewById(R.id.tvTimeEnRoute);
        TextView tvTimeOnScene = findViewById(R.id.tvTimeOnScene);
        TextView tvTimeResolved = findViewById(R.id.tvTimeResolved);

        SimpleDateFormat timeFormat = new SimpleDateFormat("hh:mm a", Locale.getDefault());

        long t1 = baseTimestamp > 0 ? baseTimestamp : System.currentTimeMillis();
        String submitTimeStr = timeFormat.format(new Date(t1));
        String clickTimeStr = timeFormat.format(new Date(System.currentTimeMillis()));

        if (tvTimeSubmit != null) tvTimeSubmit.setText(submitTimeStr);

        if (tvTimeAccept != null) tvTimeAccept.setText("");
        if (tvTimeEnRoute != null) tvTimeEnRoute.setText("");
        if (tvTimeOnScene != null) tvTimeOnScene.setText("");
        if (tvTimeResolved != null) tvTimeResolved.setText("");

        String upper = status != null ? status.toUpperCase() : "";

        if (upper.contains("ASSIGNED") || upper.contains("ACCEPTED") || upper.contains("VERIFIED") || upper.contains("DISPATCHED")) {
            if (tvTimeAccept != null) tvTimeAccept.setText(clickTimeStr);
        }
        if (upper.contains("EN ROUTE")) {
            if (tvTimeAccept != null) tvTimeAccept.setText(clickTimeStr);
            if (tvTimeEnRoute != null) tvTimeEnRoute.setText(clickTimeStr);
        }
        if (upper.contains("ON SCENE")) {
            if (tvTimeAccept != null) tvTimeAccept.setText(clickTimeStr);
            if (tvTimeEnRoute != null) tvTimeEnRoute.setText(clickTimeStr);
            if (tvTimeOnScene != null) tvTimeOnScene.setText(clickTimeStr);
        }
        if (upper.contains("RESOLVED") || upper.contains("CLOSED")) {
            if (tvTimeAccept != null) tvTimeAccept.setText(clickTimeStr);
            if (tvTimeEnRoute != null) tvTimeEnRoute.setText(clickTimeStr);
            if (tvTimeOnScene != null) tvTimeOnScene.setText(clickTimeStr);
            if (tvTimeResolved != null) tvTimeResolved.setText(clickTimeStr);
        }
    }

    private void loadEvidencePhotoAsync(String reference) {
        final ImageView ivEvidencePhoto = findViewById(R.id.ivEvidencePhoto);
        final View cardEvidenceCard = findViewById(R.id.cardEvidenceCard);
        final TextView tvDetailTimestamp = findViewById(R.id.tvDetailTimestamp);

        if (reference == null || reference.trim().isEmpty()) {
            if (cardEvidenceCard != null) cardEvidenceCard.setVisibility(View.GONE);
            return;
        }

        new Thread(() -> {
            try {
                String photoBase64 = "";
                String createdAt = "";
                long timestamp = 0;

                SessionManager sm = new SessionManager(this);
                JSONArray reports = sm.getLocalReports();
                for (int i = 0; i < reports.length(); i++) {
                    JSONObject rep = reports.getJSONObject(i);
                    if (rep.optString("incident_reference", "").equals(reference)) {
                        photoBase64 = rep.optString("photo_base64", "");
                        createdAt = rep.optString("created_at", "");
                        timestamp = rep.optLong("timestamp_millis", 0);
                        break;
                    }
                }

                if (photoBase64.isEmpty()) {
                    JSONArray globalReports = ValenciaGlobalIncidentStore.getReports();
                    for (int i = 0; i < globalReports.length(); i++) {
                        JSONObject rep = globalReports.getJSONObject(i);
                        if (rep.optString("incident_reference", "").equals(reference)) {
                            photoBase64 = rep.optString("photo_base64", "");
                            createdAt = rep.optString("created_at", "");
                            timestamp = rep.optLong("timestamp_millis", 0);
                            break;
                        }
                    }
                }

                final String finalPhoto = photoBase64;
                final long finalTimestamp = timestamp;
                final String finalTime;
                if (!createdAt.isEmpty()) {
                    finalTime = createdAt;
                } else if (timestamp > 0) {
                    finalTime = new SimpleDateFormat("MMM dd, yyyy • hh:mm a", Locale.getDefault()).format(new Date(timestamp));
                } else {
                    finalTime = new SimpleDateFormat("MMM dd, yyyy • hh:mm a", Locale.getDefault()).format(new Date());
                }

                runOnUiThread(() -> {
                    if (tvDetailTimestamp != null) {
                        tvDetailTimestamp.setText("Ref: #" + reference + " • " + finalTime);
                    }
                    if (finalTimestamp > 0) {
                        bindTimelineTimes(currentStatusVal, finalTimestamp);
                    }

                    if (finalPhoto != null && !finalPhoto.trim().isEmpty()) {
                        new Thread(() -> {
                            try {
                                byte[] decodedBytes = Base64.decode(finalPhoto, Base64.DEFAULT | Base64.NO_WRAP);
                                Bitmap bitmap = BitmapFactory.decodeByteArray(decodedBytes, 0, decodedBytes.length);
                                if (bitmap != null) {
                                    int bmpWidth = bitmap.getWidth();
                                    int bmpHeight = bitmap.getHeight();

                                    runOnUiThread(() -> {
                                        if (ivEvidencePhoto != null) {
                                            int screenWidth = getResources().getDisplayMetrics().widthPixels - dpToPx(40);
                                            int calculatedHeight = (int) (screenWidth * ((float) bmpHeight / bmpWidth));

                                            int minH = dpToPx(180);
                                            int maxH = dpToPx(600);
                                            if (calculatedHeight < minH) calculatedHeight = minH;
                                            if (calculatedHeight > maxH) calculatedHeight = maxH;

                                            Bitmap smoothBmp = Bitmap.createScaledBitmap(bitmap, screenWidth, calculatedHeight, true);
                                            android.graphics.drawable.BitmapDrawable smoothDrawable = new android.graphics.drawable.BitmapDrawable(getResources(), smoothBmp);
                                            smoothDrawable.setFilterBitmap(true);

                                            ivEvidencePhoto.setImageDrawable(smoothDrawable);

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
                        }).start();
                    } else {
                        if (cardEvidenceCard != null) cardEvidenceCard.setVisibility(View.GONE);
                    }
                });
            } catch (Exception ignored) {}
        }).start();
    }

    private int dpToPx(int dp) {
        return (int) (dp * getResources().getDisplayMetrics().density);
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

        if (upper.contains("RESOLVED") || upper.contains("CLOSED")) {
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
        } else if (upper.contains("ACCEPTED") || upper.contains("DISPATCHED") || upper.contains("VERIFIED") || upper.contains("ASSIGNED")) {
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
