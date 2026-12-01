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
import android.widget.Toast;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;
import androidx.core.content.FileProvider;

import java.io.ByteArrayOutputStream;
import java.io.File;

public class CameraCaptureActivity extends AppCompatActivity {

    private static final int CAMERA_PERMISSION_CODE = 1001;
    private ActivityResultLauncher<Intent> cameraLauncher;
    private File currentPhotoFile;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().getDecorView().setBackgroundColor(android.graphics.Color.TRANSPARENT);

        cameraLauncher = registerForActivityResult(
                new ActivityResultContracts.StartActivityForResult(),
                result -> {
                    if (result.getResultCode() == RESULT_OK) {
                        Toast.makeText(this, "📸 Media captured! Opening live GPS map...", Toast.LENGTH_SHORT).show();

                        String photoBase64 = "";
                        try {
                            Bitmap bmp = null;
                            if (currentPhotoFile != null && currentPhotoFile.exists()) {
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
                                ByteArrayOutputStream baos = new ByteArrayOutputStream();
                                bmp.compress(Bitmap.CompressFormat.JPEG, 85, baos);
                                photoBase64 = Base64.encodeToString(baos.toByteArray(), Base64.NO_WRAP);
                            }
                        } catch (Exception ignored) {}

                        Intent intent = new Intent(CameraCaptureActivity.this, IncidentLocationActivity.class);
                        intent.putExtra("photo_base64", photoBase64);
                        startActivity(intent);
                        finish();
                    } else {
                        Toast.makeText(this, "Capture cancelled.", Toast.LENGTH_SHORT).show();
                        finish();
                    }
                }
        );

        checkAndLaunchNativeCamera();
    }

    private void checkAndLaunchNativeCamera() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) {
            launchNativeCameraApp();
        } else {
            ActivityCompat.requestPermissions(this, new String[]{Manifest.permission.CAMERA}, CAMERA_PERMISSION_CODE);
        }
    }

    private void launchNativeCameraApp() {
        try {
            Intent cameraIntent = new Intent(MediaStore.ACTION_IMAGE_CAPTURE);
            File storageDir = getExternalFilesDir(Environment.DIRECTORY_PICTURES);
            currentPhotoFile = File.createTempFile("ARMS_EVIDENCE_", ".jpg", storageDir);
            Uri photoURI = FileProvider.getUriForFile(this, getPackageName() + ".fileprovider", currentPhotoFile);
            cameraIntent.putExtra(MediaStore.EXTRA_OUTPUT, photoURI);
            cameraIntent.addFlags(Intent.FLAG_GRANT_WRITE_URI_PERMISSION | Intent.FLAG_GRANT_READ_URI_PERMISSION);
            cameraLauncher.launch(cameraIntent);
        } catch (Exception e) {
            try {
                cameraLauncher.launch(new Intent(MediaStore.ACTION_IMAGE_CAPTURE));
            } catch (Exception ex) {
                Toast.makeText(this, "Unable to launch native camera: " + ex.getMessage(), Toast.LENGTH_LONG).show();
                finish();
            }
        }
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, @NonNull String[] permissions, @NonNull int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == CAMERA_PERMISSION_CODE) {
            if (grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                launchNativeCameraApp();
            } else {
                Toast.makeText(this, "Camera permission is required to capture evidence.", Toast.LENGTH_LONG).show();
                finish();
            }
        }
    }
}
