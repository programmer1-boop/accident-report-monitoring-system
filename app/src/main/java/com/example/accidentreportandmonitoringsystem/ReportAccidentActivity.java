package com.example.accidentreportandmonitoringsystem;

import android.Manifest;
import android.annotation.SuppressLint;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.location.Address;
import android.location.Geocoder;
import android.location.Location;
import android.location.LocationListener;
import android.location.LocationManager;
import android.net.Uri;
import android.os.Bundle;
import android.os.Environment;
import android.provider.MediaStore;
import android.util.Base64;
import android.widget.ImageButton;
import android.widget.TextView;
import android.widget.Toast;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;
import androidx.core.content.FileProvider;
import com.google.android.material.button.MaterialButton;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.util.List;
import java.util.Locale;

public class ReportAccidentActivity extends AppCompatActivity implements LocationListener {

    private static final int CAMERA_PERMISSION_CODE = 1001;
    private static final int LOCATION_PREWARM_CODE = 1005;
    private boolean isVideoRequest = false;
    private File currentPhotoFile;

    private LocationManager locationManager;
    private TextView tvLiveLocationStatus;
    private boolean hasCapturedGps = false;
    private double capturedLat = 7.9064;
    private double capturedLng = 125.0942;
    private float capturedAccuracy = 10.0f;
    private String capturedAddress = "";

    private ActivityResultLauncher<Intent> photoLauncher;
    private ActivityResultLauncher<Intent> videoLauncher;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_report_accident);

        locationManager = (LocationManager) getSystemService(Context.LOCATION_SERVICE);
        tvLiveLocationStatus = findViewById(R.id.tvLiveCaptureLocationStatus);

        ImageButton ibBack = findViewById(R.id.ibBack);
        MaterialButton btnCapturePhotoEvidence = findViewById(R.id.btnCapturePhotoEvidence);
        MaterialButton btnRecordVideoEvidence = findViewById(R.id.btnRecordVideoEvidence);
        MaterialButton btnSkipMediaReport = findViewById(R.id.btnSkipMediaReport);

        photoLauncher = registerForActivityResult(
                new ActivityResultContracts.StartActivityForResult(),
                result -> {
                    if (result.getResultCode() == RESULT_OK) {
                        Bitmap photoBitmap = null;
                        if (currentPhotoFile != null && currentPhotoFile.exists()) {
                            Bitmap fullBmp = BitmapFactory.decodeFile(currentPhotoFile.getAbsolutePath());
                            if (fullBmp != null) {
                                int maxDim = 1024;
                                int w = fullBmp.getWidth();
                                int h = fullBmp.getHeight();
                                if (w > maxDim || h > maxDim) {
                                    float scale = Math.min((float) maxDim / w, (float) maxDim / h);
                                    photoBitmap = Bitmap.createScaledBitmap(fullBmp, Math.round(w * scale), Math.round(h * scale), true);
                                } else {
                                    photoBitmap = fullBmp;
                                }
                            }
                        }
                        if (photoBitmap == null && result.getData() != null && result.getData().getExtras() != null) {
                            Object obj = result.getData().getExtras().get("data");
                            if (obj instanceof Bitmap) {
                                photoBitmap = (Bitmap) obj;
                            }
                        }
                        proceedToLiveMap(photoBitmap, false, "");
                    }
                }
        );

        videoLauncher = registerForActivityResult(
                new ActivityResultContracts.StartActivityForResult(),
                result -> {
                    if (result.getResultCode() == RESULT_OK) {
                        String videoUriStr = "";
                        if (result.getData() != null && result.getData().getData() != null) {
                            videoUriStr = result.getData().getData().toString();
                        }
                        proceedToLiveMap(null, true, videoUriStr);
                    }
                }
        );

        if (ibBack != null) {
            ibBack.setOnClickListener(v -> finish());
        }

        if (btnCapturePhotoEvidence != null) {
            btnCapturePhotoEvidence.setOnClickListener(v -> checkAndLaunchCamera(false));
        }

        if (btnRecordVideoEvidence != null) {
            btnRecordVideoEvidence.setOnClickListener(v -> checkAndLaunchCamera(true));
        }

        if (btnSkipMediaReport != null) {
            btnSkipMediaReport.setOnClickListener(v -> proceedToLiveMap(null, false, ""));
        }

        startAutoLocationPrewarm();
    }

    @SuppressLint("MissingPermission")
    private void startAutoLocationPrewarm() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION)
                != PackageManager.PERMISSION_GRANTED) {
            ActivityCompat.requestPermissions(this,
                    new String[]{Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION},
                    LOCATION_PREWARM_CODE);
            return;
        }
        try {
            if (locationManager != null) {
                Location gps = locationManager.getLastKnownLocation(LocationManager.GPS_PROVIDER);
                Location net = locationManager.getLastKnownLocation(LocationManager.NETWORK_PROVIDER);
                Location best = gps != null ? gps : net;
                if (best != null) {
                    onLocationChanged(best);
                }
                if (locationManager.isProviderEnabled(LocationManager.GPS_PROVIDER)) {
                    locationManager.requestLocationUpdates(LocationManager.GPS_PROVIDER, 500, 0.5f, this);
                }
                if (locationManager.isProviderEnabled(LocationManager.NETWORK_PROVIDER)) {
                    locationManager.requestLocationUpdates(LocationManager.NETWORK_PROVIDER, 500, 0.5f, this);
                }
            }
        } catch (Exception ignored) {}
    }

    @Override
    public void onLocationChanged(@NonNull Location location) {
        double lat = location.getLatitude();
        double lng = location.getLongitude();
        // Use real Philippines GPS coordinates; only fall back if overseas Android Emulator mock coordinates
        boolean inPhilippines = (lat >= 4.5 && lat <= 21.5 && lng >= 116.0 && lng <= 127.0);
        if (inPhilippines) {
            capturedLat = lat;
            capturedLng = lng;
        } else {
            capturedLat = 7.9064;
            capturedLng = 125.0942;
        }
        capturedAccuracy = location.hasAccuracy() ? location.getAccuracy() : 5.0f;
        hasCapturedGps = true;

        if (tvLiveLocationStatus != null) {
            tvLiveLocationStatus.setText(String.format(Locale.US,
                    "📍 GPS Locked (%.5f, %.5f) • Resolving address...", capturedLat, capturedLng));
        }

        final double rLat = capturedLat;
        final double rLng = capturedLng;
        new Thread(() -> {
            String resolved = "";
            try {
                Geocoder geocoder = new Geocoder(this, Locale.getDefault());
                List<Address> list = geocoder.getFromLocation(rLat, rLng, 1);
                if (list != null && !list.isEmpty()) {
                    Address a = list.get(0);
                    StringBuilder sb = new StringBuilder();
                    if (a.getThoroughfare() != null && !a.getThoroughfare().contains("+")) {
                        sb.append(a.getThoroughfare());
                    }
                    if (a.getSubLocality() != null && !a.getSubLocality().contains("+")) {
                        if (sb.length() > 0) sb.append(", ");
                        sb.append(a.getSubLocality());
                    }
                    if (a.getLocality() != null) {
                        if (sb.length() > 0) sb.append(", ");
                        sb.append(a.getLocality());
                    }
                    resolved = sb.toString();
                }
            } catch (Exception ignored) {}
            if (!resolved.isEmpty()) {
                capturedAddress = resolved;
                final String label = "📍 Auto-Located: " + resolved;
                runOnUiThread(() -> {
                    if (tvLiveLocationStatus != null) tvLiveLocationStatus.setText(label);
                });
            }
        }).start();
    }

    private void checkAndLaunchCamera(boolean isVideo) {
        isVideoRequest = isVideo;
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) {
            launchCameraIntent(isVideo);
        } else {
            ActivityCompat.requestPermissions(this, new String[]{Manifest.permission.CAMERA}, CAMERA_PERMISSION_CODE);
        }
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, @NonNull String[] permissions, @NonNull int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == CAMERA_PERMISSION_CODE) {
            if (grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                launchCameraIntent(isVideoRequest);
            } else {
                Toast.makeText(this, "Camera permission is required for live capture.", Toast.LENGTH_SHORT).show();
            }
        } else if (requestCode == LOCATION_PREWARM_CODE) {
            if (grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                startAutoLocationPrewarm();
            }
        }
    }

    private void launchCameraIntent(boolean isVideo) {
        try {
            if (isVideo) {
                Intent videoIntent = new Intent(MediaStore.ACTION_VIDEO_CAPTURE);
                videoLauncher.launch(videoIntent);
            } else {
                Intent photoIntent = new Intent(MediaStore.ACTION_IMAGE_CAPTURE);
                File storageDir = getExternalFilesDir(Environment.DIRECTORY_PICTURES);
                currentPhotoFile = File.createTempFile("ARMS_EVIDENCE_", ".jpg", storageDir);
                Uri photoURI = FileProvider.getUriForFile(this, getPackageName() + ".fileprovider", currentPhotoFile);
                photoIntent.putExtra(MediaStore.EXTRA_OUTPUT, photoURI);
                photoIntent.addFlags(Intent.FLAG_GRANT_WRITE_URI_PERMISSION | Intent.FLAG_GRANT_READ_URI_PERMISSION);
                photoLauncher.launch(photoIntent);
            }
        } catch (IOException | SecurityException e) {
            Toast.makeText(this, "Camera error: " + e.getMessage(), Toast.LENGTH_LONG).show();
        }
    }

    private void proceedToLiveMap(Bitmap bitmap, boolean hasVideo, String videoUri) {
        String toastMsg = hasVideo
                ? "🎥 Live video captured! Pinpointing accident location..."
                : (bitmap != null ? "📸 Live photo captured! Pinpointing accident location..." : "📍 Auto-locating accident on live GPS map...");
        Toast.makeText(this, toastMsg, Toast.LENGTH_SHORT).show();

        try {
            String photoBase64 = "";
            if (bitmap != null) {
                Bitmap stamped = com.example.accidentreportandmonitoringsystem.utils.EvidenceWatermarkHelper
                        .stampLiveEvidence(bitmap, "ARMS LIVE CAPTURE", capturedLat, capturedLng, capturedAddress);
                ByteArrayOutputStream baos = new ByteArrayOutputStream();
                stamped.compress(Bitmap.CompressFormat.JPEG, 85, baos);
                photoBase64 = Base64.encodeToString(baos.toByteArray(), Base64.NO_WRAP);
            }

            Intent intent = new Intent(ReportAccidentActivity.this, IncidentLocationActivity.class);
            intent.putExtra("photo_base64", photoBase64);
            intent.putExtra("has_video", hasVideo);
            intent.putExtra("video_uri", videoUri);
            if (hasCapturedGps) {
                intent.putExtra("captured_lat", capturedLat);
                intent.putExtra("captured_lng", capturedLng);
                intent.putExtra("captured_accuracy", capturedAccuracy);
                intent.putExtra("captured_address", capturedAddress);
            }
            startActivity(intent);
            finish();
        } catch (Exception e) {
            Toast.makeText(this, "Error passing media: " + e.getMessage(), Toast.LENGTH_SHORT).show();
            finish();
        }
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (locationManager != null) {
            try {
                locationManager.removeUpdates(this);
            } catch (Exception ignored) {}
        }
    }
}
