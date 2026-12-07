package com.example.accidentreportandmonitoringsystem;

import android.Manifest;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.Uri;
import android.os.Bundle;
import android.os.Environment;
import android.provider.MediaStore;
import android.util.Base64;
import android.widget.ImageButton;
import android.widget.Toast;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;
import androidx.core.content.FileProvider;
import com.google.android.material.button.MaterialButton;

import java.io.ByteArrayOutputStream;
import java.io.File;

/**
 * Emergency Media Capture Activity allowing citizens to choose between capturing photo evidence
 * or recording video evidence before proceeding to the live GPS incident map.
 */
public class CameraCaptureActivity extends AppCompatActivity {

    private static final int CAMERA_PERMISSION_CODE = 1001;
    private ActivityResultLauncher<Intent> cameraLauncher;
    private File currentPhotoFile;
    private boolean isVideoRequest = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_camera_capture);

        ImageButton ibBack = findViewById(R.id.ibBack);
        if (ibBack != null) {
            ibBack.setOnClickListener(v -> finish());
        }

        MaterialButton btnPhoto = findViewById(R.id.btnCapturePhotoEvidence);
        MaterialButton btnVideo = findViewById(R.id.btnCaptureVideoEvidence);

        if (btnPhoto != null) {
            btnPhoto.setOnClickListener(v -> checkAndLaunchNativeCamera(false));
        }
        if (btnVideo != null) {
            btnVideo.setOnClickListener(v -> checkAndLaunchNativeCamera(true));
        }

        cameraLauncher = registerForActivityResult(
                new ActivityResultContracts.StartActivityForResult(),
                result -> {
                    if (result.getResultCode() == RESULT_OK) {
                        Toast.makeText(this, isVideoRequest ? "🎥 Video recorded! Opening live GPS map..." : "📸 Photo captured! Opening live GPS map...", Toast.LENGTH_SHORT).show();

                        String photoBase64 = "";
                        String videoUriStr = "";
                        boolean hasVideo = isVideoRequest;

                        try {
                            if (hasVideo && result.getData() != null && result.getData().getData() != null) {
                                videoUriStr = result.getData().getData().toString();
                            }

                            Bitmap bmp = null;
                            if (!hasVideo && currentPhotoFile != null && currentPhotoFile.exists()) {
                                Bitmap fullBmp = BitmapFactory.decodeFile(currentPhotoFile.getAbsolutePath());
                                if (fullBmp != null) {
                                    int maxDim = 1024;
                                    int w = fullBmp.getWidth();
                                    int h = fullBmp.getHeight();
                                    bmp = (w > maxDim || h > maxDim)
                                            ? Bitmap.createScaledBitmap(fullBmp,
                                                    Math.round(w * Math.min((float) maxDim / w, (float) maxDim / h)),
                                                    Math.round(h * Math.min((float) maxDim / w, (float) maxDim / h)),
                                                    true)
                                            : fullBmp;
                                }
                            }
                            if (bmp == null && result.getData() != null && result.getData().getExtras() != null) {
                                Object obj = result.getData().getExtras().get("data");
                                if (obj instanceof Bitmap) {
                                    bmp = (Bitmap) obj;
                                }
                            }
                            if (bmp != null) {
                                double sLat = 7.9064;
                                double sLng = 125.0942;
                                try {
                                    if (ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION)
                                            == PackageManager.PERMISSION_GRANTED) {
                                        android.location.LocationManager lm =
                                                (android.location.LocationManager) getSystemService(Context.LOCATION_SERVICE);
                                        if (lm != null) {
                                            android.location.Location g = lm.getLastKnownLocation(android.location.LocationManager.GPS_PROVIDER);
                                            android.location.Location n = lm.getLastKnownLocation(android.location.LocationManager.NETWORK_PROVIDER);
                                            android.location.Location best = g != null ? g : n;
                                            if (best != null && best.getLatitude() >= 4.5 && best.getLatitude() <= 21.5) {
                                                sLat = best.getLatitude();
                                                sLng = best.getLongitude();
                                            }
                                        }
                                    }
                                } catch (Exception ignored) {}
                                Bitmap stamped = com.example.accidentreportandmonitoringsystem.utils.EvidenceWatermarkHelper
                                        .stampLiveEvidence(bmp, "ARMS LIVE CAPTURE", sLat, sLng, "Valencia City, Bukidnon");
                                ByteArrayOutputStream baos = new ByteArrayOutputStream();
                                stamped.compress(Bitmap.CompressFormat.JPEG, 85, baos);
                                photoBase64 = Base64.encodeToString(baos.toByteArray(), Base64.NO_WRAP);
                            }
                        } catch (Exception ignored) {}

                        Intent intent = new Intent(CameraCaptureActivity.this, IncidentLocationActivity.class);
                        intent.putExtra("photo_base64", hasVideo ? "" : photoBase64);
                        intent.putExtra("has_video", hasVideo);
                        intent.putExtra("video_uri", videoUriStr);
                        attachLastKnownGps(intent);
                        startActivity(intent);
                        finish();
                    } else {
                        promptContinueWithoutPhoto();
                    }
                }
        );
    }

    private void promptContinueWithoutPhoto() {
        new AlertDialog.Builder(this)
                .setTitle("Report Without Media?")
                .setMessage("No photo or video was captured. Do you still want to auto-locate and send an emergency GPS report right away?")
                .setPositiveButton("Auto-Locate & Send Now", (d, w) -> {
                    Intent intent = new Intent(CameraCaptureActivity.this, IncidentLocationActivity.class);
                    intent.putExtra("photo_base64", "");
                    intent.putExtra("has_video", false);
                    attachLastKnownGps(intent);
                    startActivity(intent);
                    finish();
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    @android.annotation.SuppressLint("MissingPermission")
    private void attachLastKnownGps(Intent intent) {
        try {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION)
                    == PackageManager.PERMISSION_GRANTED) {
                android.location.LocationManager lm =
                        (android.location.LocationManager) getSystemService(Context.LOCATION_SERVICE);
                if (lm != null) {
                    android.location.Location gps = lm.getLastKnownLocation(android.location.LocationManager.GPS_PROVIDER);
                    android.location.Location net = lm.getLastKnownLocation(android.location.LocationManager.NETWORK_PROVIDER);
                    android.location.Location best = gps != null ? gps : net;
                    if (best != null) {
                        double lat = best.getLatitude();
                        double lng = best.getLongitude();
                        if (lat >= 4.5 && lat <= 21.5 && lng >= 116.0 && lng <= 127.0) {
                            intent.putExtra("captured_lat", lat);
                            intent.putExtra("captured_lng", lng);
                            intent.putExtra("captured_accuracy", best.hasAccuracy() ? best.getAccuracy() : 5.0f);
                        }
                    }
                }
            }
        } catch (Exception ignored) {}
    }

    private void checkAndLaunchNativeCamera(boolean isVideo) {
        isVideoRequest = isVideo;
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) {
            launchNativeCameraApp(isVideo);
        } else {
            ActivityCompat.requestPermissions(this, new String[]{Manifest.permission.CAMERA}, CAMERA_PERMISSION_CODE);
        }
    }

    private void launchNativeCameraApp(boolean isVideo) {
        try {
            Intent cameraIntent = new Intent(isVideo ? MediaStore.ACTION_VIDEO_CAPTURE : MediaStore.ACTION_IMAGE_CAPTURE);
            if (!isVideo) {
                File storageDir = getExternalFilesDir(Environment.DIRECTORY_PICTURES);
                currentPhotoFile = File.createTempFile("ARMS_EVIDENCE_", ".jpg", storageDir);
                Uri photoURI = FileProvider.getUriForFile(this, getPackageName() + ".fileprovider", currentPhotoFile);
                cameraIntent.putExtra(MediaStore.EXTRA_OUTPUT, photoURI);
                cameraIntent.addFlags(Intent.FLAG_GRANT_WRITE_URI_PERMISSION | Intent.FLAG_GRANT_READ_URI_PERMISSION);
            }
            cameraLauncher.launch(cameraIntent);
        } catch (Exception e) {
            try {
                cameraLauncher.launch(new Intent(isVideo ? MediaStore.ACTION_VIDEO_CAPTURE : MediaStore.ACTION_IMAGE_CAPTURE));
            } catch (Exception ex) {
                Toast.makeText(this, "Unable to launch camera/video: " + ex.getMessage(), Toast.LENGTH_LONG).show();
            }
        }
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, @NonNull String[] permissions, @NonNull int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == CAMERA_PERMISSION_CODE) {
            if (grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                launchNativeCameraApp(isVideoRequest);
            } else {
                promptContinueWithoutPhoto();
            }
        }
    }
}
