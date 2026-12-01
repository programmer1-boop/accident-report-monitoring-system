package com.example.accidentreportandmonitoringsystem;

import android.Manifest;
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
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;
import androidx.core.content.FileProvider;
import com.google.android.material.button.MaterialButton;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;

public class ReportAccidentActivity extends AppCompatActivity {

    private static final int CAMERA_PERMISSION_CODE = 1001;
    private boolean isVideoRequest = false;
    private File currentPhotoFile;

    private ActivityResultLauncher<Intent> photoLauncher;
    private ActivityResultLauncher<Intent> videoLauncher;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_report_accident);

        ImageButton ibBack = findViewById(R.id.ibBack);
        MaterialButton btnCapturePhotoEvidence = findViewById(R.id.btnCapturePhotoEvidence);
        MaterialButton btnRecordVideoEvidence = findViewById(R.id.btnRecordVideoEvidence);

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
                Toast.makeText(this, "Camera permission is required.", Toast.LENGTH_SHORT).show();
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
        Toast.makeText(this, hasVideo
                ? "🎥 Video captured! Opening live GPS map..."
                : "📸 Photo captured! Opening live GPS map...", Toast.LENGTH_SHORT).show();

        try {
            String photoBase64 = "";
            if (bitmap != null) {
                ByteArrayOutputStream baos = new ByteArrayOutputStream();
                bitmap.compress(Bitmap.CompressFormat.JPEG, 85, baos);
                photoBase64 = Base64.encodeToString(baos.toByteArray(), Base64.NO_WRAP);
            }

            Intent intent = new Intent(ReportAccidentActivity.this, IncidentLocationActivity.class);
            intent.putExtra("photo_base64", photoBase64);
            intent.putExtra("has_video", hasVideo);
            intent.putExtra("video_uri", videoUri);
            startActivity(intent);
            finish();
        } catch (Exception e) {
            Toast.makeText(this, "Error passing media: " + e.getMessage(), Toast.LENGTH_SHORT).show();
            finish();
        }
    }
}
