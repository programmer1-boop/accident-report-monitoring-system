package com.example.accidentreportandmonitoringsystem;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.net.Uri;
import android.os.Bundle;
import android.util.Base64;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.MediaController;
import android.widget.TextView;
import android.widget.VideoView;
import androidx.appcompat.app.AppCompatActivity;
import com.example.accidentreportandmonitoringsystem.data.repository.IncidentRepository;
import com.example.accidentreportandmonitoringsystem.remote.ApiClient;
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
        String imageUrl = getIntent().getStringExtra("image_url");
        boolean hasVideo = getIntent().getBooleanExtra("has_video", false);
        String videoUri = getIntent().getStringExtra("video_uri");

        if (incidentType == null || incidentType.isEmpty()) incidentType = "EMERGENCY";
        if (reference == null || reference.isEmpty()) reference = "ARMS-VAL";
        if (status == null || status.isEmpty()) status = "DISPATCHED";
        if (location == null || location.isEmpty()) location = "Valencia City";

        JSONObject storedReport = findStoredReport(reference);
        if (storedReport != null) {
            hasVideo = hasVideo || storedReport.optBoolean("has_video", false);
            if (videoUri == null || videoUri.trim().isEmpty()) {
                videoUri = storedReport.optString("video_uri", "");
            }
        }
        hasVideo = hasVideo || (videoUri != null && !videoUri.trim().isEmpty());

        JSONArray intentMedia = null;
        String mediaJson = getIntent().getStringExtra("evidence_media_json");
        if (mediaJson != null && !mediaJson.trim().isEmpty()) {
            try {
                intentMedia = new JSONArray(mediaJson);
            } catch (Exception e) {
                android.util.Log.e("CitizenReportDetailsActivity", "Invalid evidence media passed to report details.", e);
            }
        }

        // Bind text details immediately on main thread for instant zero-lag response
        bindTextDetails(reference, incidentType, status, location, description);
        setupEvidenceMedia(hasVideo, videoUri, storedReport, intentMedia);

        // Wire Live Responder GPS Tracking button for Citizens
        com.google.android.material.button.MaterialButton btnTrackResponder = findViewById(R.id.btnTrackLiveResponder);
        if (btnTrackResponder != null) {
            final String finalRef = reference;
            final String finalType = incidentType;
            final String finalLoc = location;
            btnTrackResponder.setOnClickListener(v -> {
                double lat = getIntent().getDoubleExtra("incident_lat", 7.9064);
                double lng = getIntent().getDoubleExtra("incident_lng", 125.0942);
                try {
                    SessionManager sm = new SessionManager(this);
                    JSONArray[] sources = new JSONArray[]{sm.getLocalReportsForCurrentUser()};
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
        loadEvidencePhotoAsync(reference, imageUrl);
        setupCitizenActionsAndResolutionProof(reference, status);
    }

    private JSONObject findStoredReport(String reference) {
        if (reference == null || reference.trim().isEmpty()) return null;
        JSONArray reports = new SessionManager(this).getLocalReportsForCurrentUser();
        for (int i = 0; i < reports.length(); i++) {
            JSONObject report = reports.optJSONObject(i);
            if (report != null && reference.equals(report.optString("incident_reference", ""))) {
                return report;
            }
        }
        return null;
    }

    private void setupEvidenceMedia(boolean hasVideo, String videoUri, JSONObject storedReport, JSONArray intentMedia) {
        com.google.android.material.button.MaterialButton btnPlayVideo = findViewById(R.id.btnPlayCitizenVideo);
        TextView tvVideoUnavailable = findViewById(R.id.tvCitizenVideoUnavailable);
        LinearLayout additionalMediaActions = findViewById(R.id.layoutAdditionalEvidenceActions);
        if (additionalMediaActions != null) additionalMediaActions.removeAllViews();

        JSONArray mediaItems = storedReport != null ? storedReport.optJSONArray("evidence_media") : null;
        if ((mediaItems == null || mediaItems.length() == 0) && intentMedia != null) {
            mediaItems = intentMedia;
        }
        if (mediaItems == null || mediaItems.length() == 0) {
            boolean hasPlayableUri = videoUri != null && !videoUri.trim().isEmpty();
            if (btnPlayVideo != null) {
                btnPlayVideo.setText("Play Accident Video");
                btnPlayVideo.setVisibility(hasVideo && hasPlayableUri ? View.VISIBLE : View.GONE);
                if (hasVideo && hasPlayableUri) {
                    Uri capturedUri = Uri.parse(videoUri);
                    btnPlayVideo.setOnClickListener(v -> playVideoEvidence(capturedUri));
                }
            }
            if (tvVideoUnavailable != null) {
                tvVideoUnavailable.setVisibility(hasVideo && !hasPlayableUri ? View.VISIBLE : View.GONE);
            }
            return;
        }

        int imageCount = 0;
        int videoCount = 0;
        boolean hasUnavailableVideo = false;
        for (int i = 0; i < mediaItems.length(); i++) {
            JSONObject item = mediaItems.optJSONObject(i);
            if (item == null) continue;
            String type = item.optString("media_type", "");
            String uriValue = item.optString("uri", "").trim();
            if ("IMAGE".equals(type)) {
                imageCount++;
                if (!uriValue.isEmpty()) {
                    final int photoNumber = imageCount;
                    addEvidenceAction(additionalMediaActions, "View Photo " + photoNumber, true,
                            Uri.parse(uriValue), () -> showPhotoEvidence(Uri.parse(uriValue), photoNumber));
                }
            } else if ("VIDEO".equals(type)) {
                videoCount++;
                if (uriValue.isEmpty()) {
                    hasUnavailableVideo = true;
                } else {
                    Uri capturedUri = Uri.parse(uriValue);
                    addEvidenceAction(additionalMediaActions, "Play Video " + videoCount, false,
                            capturedUri, () -> playVideoEvidence(capturedUri));
                }
            }
        }

        if (btnPlayVideo != null) btnPlayVideo.setVisibility(View.GONE);
        if (tvVideoUnavailable != null) {
            tvVideoUnavailable.setVisibility(hasUnavailableVideo || (hasVideo && videoCount == 0)
                    ? View.VISIBLE : View.GONE);
        }
        if (additionalMediaActions != null) {
            additionalMediaActions.setVisibility(additionalMediaActions.getChildCount() > 0 ? View.VISIBLE : View.GONE);
        }
    }

    private void addEvidenceAction(LinearLayout container, String label, boolean isPhoto, Uri uri, Runnable action) {
        if (container == null) return;
        int margin = (int) (8 * getResources().getDisplayMetrics().density);
        int previewSize = (int) (72 * getResources().getDisplayMetrics().density);
        LinearLayout row = new LinearLayout(this);
        row.setGravity(android.view.Gravity.CENTER_VERTICAL);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setPadding(margin, margin / 2, margin, margin / 2);
        row.setBackgroundResource(R.drawable.bg_status_pill);
        row.setOnClickListener(v -> action.run());

        ImageView preview = new ImageView(this);
        preview.setLayoutParams(new LinearLayout.LayoutParams(previewSize, previewSize));
        preview.setScaleType(ImageView.ScaleType.CENTER_CROP);
        if (isPhoto && "file".equalsIgnoreCase(uri.getScheme()) && uri.getPath() != null) {
            Bitmap thumbnail = decodePhotoThumbnail(uri.getPath(), previewSize);
            if (thumbnail != null) preview.setImageBitmap(thumbnail);
        } else if (isPhoto) {
            preview.setImageURI(uri);
        } else {
            preview.setImageResource(android.R.drawable.ic_media_play);
        }
        row.addView(preview);

        TextView title = new TextView(this);
        title.setText(label);
        title.setTextColor(getResources().getColor(R.color.arms_navy));
        title.setTextSize(14);
        LinearLayout.LayoutParams titleParams = new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        titleParams.setMargins(margin, 0, margin, 0);
        row.addView(title, titleParams);
        container.addView(row);
    }

    private Bitmap decodePhotoThumbnail(String path, int targetSize) {
        BitmapFactory.Options options = new BitmapFactory.Options();
        options.inJustDecodeBounds = true;
        BitmapFactory.decodeFile(path, options);
        int sampleSize = 1;
        while (options.outWidth / sampleSize > targetSize * 2
                || options.outHeight / sampleSize > targetSize * 2) {
            sampleSize *= 2;
        }
        options.inJustDecodeBounds = false;
        options.inSampleSize = sampleSize;
        return BitmapFactory.decodeFile(path, options);
    }

    private void showPhotoEvidence(Uri photoUri, int photoNumber) {
        ImageView photoView = new ImageView(this);
        if ("file".equalsIgnoreCase(photoUri.getScheme()) && photoUri.getPath() != null) {
            Bitmap bitmap = BitmapFactory.decodeFile(photoUri.getPath());
            if (bitmap != null) photoView.setImageBitmap(bitmap);
        } else {
            photoView.setImageURI(photoUri);
        }
        photoView.setAdjustViewBounds(true);
        photoView.setPadding(16, 16, 16, 16);
        new androidx.appcompat.app.AlertDialog.Builder(this)
                .setTitle("Accident Photo " + photoNumber)
                .setView(photoView)
                .setPositiveButton("Close", null)
                .show();
    }

    private void playVideoEvidence(Uri videoUri) {
        VideoView videoView = new VideoView(this);
        int height = (int) (240 * getResources().getDisplayMetrics().density);
        videoView.setLayoutParams(new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, height));
        MediaController mediaController = new MediaController(this);
        mediaController.setAnchorView(videoView);
        videoView.setMediaController(mediaController);

        androidx.appcompat.app.AlertDialog dialog = new androidx.appcompat.app.AlertDialog.Builder(this)
                .setTitle("Accident Video Evidence")
                .setView(videoView)
                .setPositiveButton("Close", (d, which) -> videoView.stopPlayback())
                .create();
        dialog.setOnDismissListener(d -> videoView.stopPlayback());
        dialog.show();
        videoView.setVideoURI(videoUri);
        videoView.setOnErrorListener((player, what, extra) -> {
            android.widget.Toast.makeText(this, "Unable to play the recorded video.", android.widget.Toast.LENGTH_LONG).show();
            return true;
        });
        videoView.start();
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
                            String token = sm.getAuthToken();
                            if (token != null && !token.trim().isEmpty() && !token.startsWith("arms_offline_")) {
                                new IncidentRepository().addIncidentNote(reference, msg, token, new ApiClient.ApiCallback() {
                                    @Override
                                    public void onSuccess(JSONObject response) {
                                        android.widget.Toast.makeText(CitizenReportDetailsActivity.this,
                                                "✅ Scene update sent to responders!", android.widget.Toast.LENGTH_SHORT).show();
                                    }

                                    @Override
                                    public void onError(int statusCode, String errorMessage) {
                                        android.widget.Toast.makeText(CitizenReportDetailsActivity.this,
                                                "Saved update locally (" + errorMessage + ")", android.widget.Toast.LENGTH_SHORT).show();
                                    }
                                });
                            } else {
                                android.widget.Toast.makeText(this, "✅ Scene update saved!", android.widget.Toast.LENGTH_SHORT).show();
                            }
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
                        String token = sm.getAuthToken();
                        if (token != null && !token.trim().isEmpty() && !token.startsWith("arms_offline_")) {
                            new IncidentRepository().cancelCitizenReport(reference, "Cancelled by reporting citizen", token,
                                    new ApiClient.ApiCallback() {
                                        @Override
                                        public void onSuccess(JSONObject response) {
                                            android.widget.Toast.makeText(CitizenReportDetailsActivity.this,
                                                    "Report #" + reference + " cancelled.", android.widget.Toast.LENGTH_SHORT).show();
                                            finish();
                                        }

                                        @Override
                                        public void onError(int statusCode, String errorMessage) {
                                            android.widget.Toast.makeText(CitizenReportDetailsActivity.this,
                                                    "Report #" + reference + " cancelled locally (" + errorMessage + ")", android.widget.Toast.LENGTH_SHORT).show();
                                            finish();
                                        }
                                    });
                        } else {
                            android.widget.Toast.makeText(this, "Report #" + reference + " cancelled.", android.widget.Toast.LENGTH_SHORT).show();
                            finish();
                        }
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

        TextView tvDetailDesc = findViewById(R.id.tvDetailDescription);
        if (tvDetailDesc != null) {
            if (description != null && !description.trim().isEmpty()) {
                tvDetailDesc.setText("Details: " + description.trim());
                tvDetailDesc.setVisibility(View.VISIBLE);
            } else {
                tvDetailDesc.setVisibility(View.GONE);
            }
        }

        updateSequentialTimeline(status);
    }

    private void loadEvidencePhotoAsync(String reference, final String fallbackImageUrl) {
        final ImageView ivEvidencePhoto = findViewById(R.id.ivEvidencePhoto);
        final View cardEvidenceCard = findViewById(R.id.cardEvidenceCard);

        if (ivEvidencePhoto != null) ivEvidencePhoto.setVisibility(View.GONE);
        if (cardEvidenceCard != null) cardEvidenceCard.setVisibility(View.GONE);

        String intentPhoto = getIntent().getStringExtra("photo_base64");
        if (intentPhoto != null && !intentPhoto.trim().isEmpty()) {
            try {
                byte[] decodedBytes = Base64.decode(intentPhoto, Base64.DEFAULT | Base64.NO_WRAP);
                Bitmap bitmap = BitmapFactory.decodeByteArray(decodedBytes, 0, decodedBytes.length);
                if (bitmap != null) {
                    if (ivEvidencePhoto != null) {
                        ivEvidencePhoto.setImageBitmap(bitmap);
                        ivEvidencePhoto.setVisibility(View.VISIBLE);
                    }
                    if (cardEvidenceCard != null) {
                        cardEvidenceCard.setVisibility(View.VISIBLE);
                    }
                    return;
                }
            } catch (Exception ignored) {}
        }

        if (reference == null || reference.trim().isEmpty()) return;

        final SessionManager sm = new SessionManager(this);
        new Thread(() -> {
            try {
                String photoBase64 = "";
                String storedImageUrl = fallbackImageUrl != null ? fallbackImageUrl : "";
                JSONArray reports = sm.getLocalReportsForCurrentUser();
                for (int i = 0; i < reports.length(); i++) {
                    JSONObject rep = reports.getJSONObject(i);
                    if (rep.optString("incident_reference", "").equals(reference)) {
                        photoBase64 = rep.optString("photo_base64", "");
                        if (storedImageUrl.isEmpty()) {
                            storedImageUrl = com.example.accidentreportandmonitoringsystem.utils.ResponderAgencyConfig.extractFirstImageUrl(rep);
                        }
                        break;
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
                        return;
                    }
                }

                if (!storedImageUrl.isEmpty()) {
                    ApiClient.fetchAuthenticatedBitmap(storedImageUrl, sm.getAuthToken(), new ApiClient.BitmapCallback() {
                        @Override
                        public void onBitmapLoaded(Bitmap bitmap) {
                            if (isFinishing() || isDestroyed()) return;
                            if (ivEvidencePhoto != null) {
                                ivEvidencePhoto.setImageBitmap(bitmap);
                                ivEvidencePhoto.setVisibility(View.VISIBLE);
                            }
                            if (cardEvidenceCard != null) {
                                cardEvidenceCard.setVisibility(View.VISIBLE);
                            }
                        }

                        @Override
                        public void onError(String errorMessage) {}
                    });
                }
            } catch (Exception ignored) {}
        }).start();
    }

    private void updateSequentialTimeline(String status) {
        String normalized = status != null ? status.trim().toUpperCase().replace("_", " ") : "SUBMITTED";
        if (tvDetailStatus != null) {
            tvDetailStatus.setText(normalized);
        }

        int green = Color.parseColor("#2E9D68");
        int blue = Color.parseColor("#2563EB");
        int red = Color.parseColor("#DC2626");
        int amber = Color.parseColor("#D97706");
        int gray = Color.parseColor("#64748B");

        if (normalized.contains("RESOLVED") || normalized.contains("COMPLETED") || normalized.contains("ARCHIVED")) {
            if (tvDetailStatus != null) {
                tvDetailStatus.setBackgroundColor(Color.parseColor("#E8F5E9"));
                tvDetailStatus.setTextColor(green);
            }
            activateStep(ivStepAccept, tvStepAccept, lineAcceptToEnRoute, green);
            activateStep(ivStepEnRoute, tvStepEnRoute, lineEnRouteToOnScene, green);
            activateStep(ivStepOnScene, tvStepOnScene, lineOnSceneToResolved, green);
            activateStep(ivStepResolved, tvStepResolved, null, green);
        } else if (normalized.contains("ON SCENE") || normalized.contains("REFERRED")) {
            if (tvDetailStatus != null) {
                tvDetailStatus.setBackgroundColor(Color.parseColor("#FFEBEE"));
                tvDetailStatus.setTextColor(red);
            }
            activateStep(ivStepAccept, tvStepAccept, lineAcceptToEnRoute, green);
            activateStep(ivStepEnRoute, tvStepEnRoute, lineEnRouteToOnScene, green);
            activateStep(ivStepOnScene, tvStepOnScene, lineOnSceneToResolved, green);
            deactivateStep(ivStepResolved, tvStepResolved, gray);
        } else if (normalized.contains("EN ROUTE") || normalized.contains("RESPONDING") || normalized.contains("IN PROGRESS")) {
            if (tvDetailStatus != null) {
                tvDetailStatus.setBackgroundColor(Color.parseColor("#FFEBEE"));
                tvDetailStatus.setTextColor(red);
            }
            activateStep(ivStepAccept, tvStepAccept, lineAcceptToEnRoute, green);
            activateStep(ivStepEnRoute, tvStepEnRoute, lineEnRouteToOnScene, green);
            deactivateStep(ivStepOnScene, tvStepOnScene, gray);
            deactivateStep(ivStepResolved, tvStepResolved, gray);
            if (lineOnSceneToResolved != null) lineOnSceneToResolved.setBackgroundColor(Color.parseColor("#E2E8F0"));
        } else if (normalized.contains("ACCEPTED") || normalized.contains("ASSIGNED") || normalized.contains("DISPATCHED") || normalized.contains("VERIFIED")) {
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
        } else if (normalized.contains("REJECTED") || normalized.contains("CANCELLED")) {
            if (tvDetailStatus != null) {
                tvDetailStatus.setBackgroundColor(Color.parseColor("#F1F5F9"));
                tvDetailStatus.setTextColor(gray);
            }
            deactivateStep(ivStepAccept, tvStepAccept, gray);
            deactivateStep(ivStepEnRoute, tvStepEnRoute, gray);
            deactivateStep(ivStepOnScene, tvStepOnScene, gray);
            deactivateStep(ivStepResolved, tvStepResolved, gray);
            if (lineAcceptToEnRoute != null) lineAcceptToEnRoute.setBackgroundColor(Color.parseColor("#E2E8F0"));
            if (lineEnRouteToOnScene != null) lineEnRouteToOnScene.setBackgroundColor(Color.parseColor("#E2E8F0"));
            if (lineOnSceneToResolved != null) lineOnSceneToResolved.setBackgroundColor(Color.parseColor("#E2E8F0"));
        } else {
            if (tvDetailStatus != null) {
                tvDetailStatus.setBackgroundColor(Color.parseColor("#FFF8E1"));
                tvDetailStatus.setTextColor(amber);
            }
            deactivateStep(ivStepAccept, tvStepAccept, gray);
            deactivateStep(ivStepEnRoute, tvStepEnRoute, gray);
            deactivateStep(ivStepOnScene, tvStepOnScene, gray);
            deactivateStep(ivStepResolved, tvStepResolved, gray);
            if (lineAcceptToEnRoute != null) lineAcceptToEnRoute.setBackgroundColor(Color.parseColor("#E2E8F0"));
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
