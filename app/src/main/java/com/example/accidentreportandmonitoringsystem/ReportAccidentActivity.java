package com.example.accidentreportandmonitoringsystem;

import android.Manifest;
import android.annotation.SuppressLint;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.res.ColorStateList;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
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
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.MediaController;
import android.widget.TextView;
import android.widget.Toast;
import android.widget.VideoView;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import com.example.accidentreportandmonitoringsystem.remote.ValenciaGlobalIncidentStore;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;
import androidx.core.content.FileProvider;
import com.google.android.material.button.MaterialButton;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.List;
import java.util.Locale;
import org.json.JSONArray;
import org.json.JSONObject;

public class ReportAccidentActivity extends AppCompatActivity implements LocationListener {

    private static final int CAMERA_PERMISSION_CODE = 1001;
    private static final int LOCATION_PREWARM_CODE = 1005;
    private boolean isVideoRequest = false;
    private File currentPhotoFile;
    private final JSONArray attachedEvidence = new JSONArray();
    private String firstPhotoBase64 = "";
    private String pendingPhotoBase64 = "";
    private Uri pendingVideoUri;

    private LocationManager locationManager;
    private TextView tvLiveLocationStatus;
    private TextView tvEvidenceCount;
    private LinearLayout containerAttachedEvidence;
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
        tvEvidenceCount = findViewById(R.id.tvAttachedEvidenceCount);
        containerAttachedEvidence = findViewById(R.id.containerAttachedEvidence);

        ImageButton ibBack = findViewById(R.id.ibBack);
        MaterialButton btnCapturePhotoEvidence = findViewById(R.id.btnCapturePhotoEvidence);
        MaterialButton btnRecordVideoEvidence = findViewById(R.id.btnRecordVideoEvidence);

        photoLauncher = registerForActivityResult(
                new ActivityResultContracts.StartActivityForResult(),
                result -> {
                    if (result.getResultCode() == RESULT_OK) {
                        final Intent resultData = result.getData();
                        final File photoFileSnap = currentPhotoFile;
                        new Thread(() -> {
                            Bitmap photoBitmap = null;
                            if (photoFileSnap != null && photoFileSnap.exists()) {
                                Bitmap fullBmp = BitmapFactory.decodeFile(photoFileSnap.getAbsolutePath());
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
                            if (photoBitmap == null && resultData != null && resultData.getExtras() != null) {
                                Object obj = resultData.getExtras().get("data");
                                if (obj instanceof Bitmap) {
                                    photoBitmap = (Bitmap) obj;
                                }
                            }
                            String encodedPhoto = "";
                            Uri evidenceUri = null;
                            if (photoBitmap != null) {
                                Bitmap stamped = com.example.accidentreportandmonitoringsystem.utils.EvidenceWatermarkHelper
                                        .stampLiveEvidence(photoBitmap, "ARMS LIVE CAPTURE", capturedLat, capturedLng, capturedAddress);
                                ByteArrayOutputStream baos = new ByteArrayOutputStream();
                                stamped.compress(Bitmap.CompressFormat.JPEG, 85, baos);
                                encodedPhoto = Base64.encodeToString(baos.toByteArray(), Base64.NO_WRAP);
                                evidenceUri = persistCapturedPhoto(stamped);
                            }
                            final String finalPhotoB64 = encodedPhoto;
                            final Uri finalEvidenceUri = evidenceUri;
                            runOnUiThread(() -> {
                                if (finalEvidenceUri == null || finalPhotoB64.isEmpty()) {
                                    Toast.makeText(this, "Could not prepare the captured photo.", Toast.LENGTH_LONG).show();
                                    return;
                                }
                                pendingPhotoBase64 = finalPhotoB64;
                                showPhotoAddDialog(finalEvidenceUri);
                            });
                        }).start();
                    }
                }
        );

        videoLauncher = registerForActivityResult(
                new ActivityResultContracts.StartActivityForResult(),
                result -> {
                    if (result.getResultCode() == RESULT_OK) {
                        Uri capturedVideoUri = null;
                        if (result.getData() != null && result.getData().getData() != null) {
                            capturedVideoUri = result.getData().getData();
                        }
                        if (capturedVideoUri == null) {
                            Toast.makeText(this, "The camera did not return a video file.", Toast.LENGTH_LONG).show();
                            return;
                        }
                        String videoUriStr = persistCapturedVideo(capturedVideoUri);
                        if (videoUriStr == null) {
                            Toast.makeText(this, "Video was not added because it could not be saved.", Toast.LENGTH_LONG).show();
                            return;
                        }
                        pendingVideoUri = Uri.parse(videoUriStr);
                        showVideoAddDialog(pendingVideoUri);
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
                if (best != null && (System.currentTimeMillis() - best.getTime() < 300000)) {
                    onLocationChanged(best);
                } else {
                    capturedLat = 7.9064;
                    capturedLng = 125.0942;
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
                String inferredBrgy = inferNearestValenciaBarangay(rLat, rLng);
                if (list != null && !list.isEmpty()) {
                    Address a = list.get(0);
                    String thoroughfare = a.getThoroughfare();
                    String barangay = a.getSubLocality();
                    String city = a.getLocality();

                    String cleanBrgy = inferredBrgy;
                    if (barangay != null && !barangay.trim().isEmpty() && !barangay.contains("+")) {
                        cleanBrgy = barangay.toLowerCase().contains("barangay") ? barangay.trim() : "Barangay " + barangay.trim();
                    }

                    StringBuilder sb = new StringBuilder();
                    if (thoroughfare != null && !thoroughfare.trim().isEmpty() && !thoroughfare.contains("+")) {
                        sb.append(thoroughfare.trim()).append(", ");
                    }
                    sb.append(cleanBrgy);
                    if (city != null && !city.trim().isEmpty()) {
                        sb.append(", ").append(city.trim());
                    } else {
                        sb.append(", Valencia City, Bukidnon");
                    }
                    resolved = sb.toString();
                } else {
                    resolved = inferredBrgy + ", Valencia City, Bukidnon, Philippines";
                }
            } catch (Exception ignored) {
                resolved = inferNearestValenciaBarangay(rLat, rLng) + ", Valencia City, Bukidnon, Philippines";
            }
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

    private String persistCapturedVideo(Uri sourceUri) {
        File videoDirectory = getExternalFilesDir(Environment.DIRECTORY_MOVIES);
        if (videoDirectory == null) {
            videoDirectory = new File(getFilesDir(), "movies");
        }
        if (!videoDirectory.exists() && !videoDirectory.mkdirs()) {
            Toast.makeText(this, "Could not save the recorded video for this report.", Toast.LENGTH_LONG).show();
            return null;
        }

        File videoFile = new File(videoDirectory, "ARMS_VIDEO_" + System.currentTimeMillis() + ".mp4");
        try (InputStream input = getContentResolver().openInputStream(sourceUri);
             FileOutputStream output = new FileOutputStream(videoFile)) {
            if (input == null) {
                throw new IOException("Unable to read the recorded video.");
            }
            byte[] buffer = new byte[8192];
            int bytesRead;
            while ((bytesRead = input.read(buffer)) != -1) {
                output.write(buffer, 0, bytesRead);
            }
            return Uri.fromFile(videoFile).toString();
        } catch (IOException e) {
            if (videoFile.exists() && !videoFile.delete()) {
                android.util.Log.w("ReportAccidentActivity", "Could not remove incomplete video file.", e);
            }
            Toast.makeText(this, "Could not save the video locally; playback may not be available later.", Toast.LENGTH_LONG).show();
            return null;
        }
    }

    private Uri persistCapturedPhoto(Bitmap bitmap) {
        File photoDirectory = getExternalFilesDir(Environment.DIRECTORY_PICTURES);
        if (photoDirectory == null) {
            photoDirectory = new File(getFilesDir(), "pictures");
        }
        if (!photoDirectory.exists() && !photoDirectory.mkdirs()) {
            return null;
        }

        File photoFile = new File(photoDirectory, "ARMS_EVIDENCE_" + System.currentTimeMillis() + ".jpg");
        try (FileOutputStream output = new FileOutputStream(photoFile)) {
            if (!bitmap.compress(Bitmap.CompressFormat.JPEG, 85, output)) {
                throw new IOException("Unable to encode the captured photo.");
            }
            return Uri.fromFile(photoFile);
        } catch (IOException e) {
            if (photoFile.exists() && !photoFile.delete()) {
                android.util.Log.w("ReportAccidentActivity", "Could not remove incomplete photo file.", e);
            }
            return null;
        }
    }

    private void showPhotoAddDialog(Uri photoUri) {
        View dialogView = getLayoutInflater().inflate(R.layout.dialog_review_media_evidence, null);
        TextView tvTitle = dialogView.findViewById(R.id.tvMediaDialogTitle);
        FrameLayout container = dialogView.findViewById(R.id.containerMediaPreview);
        MaterialButton btnContinue = dialogView.findViewById(R.id.btnDialogContinueReport);
        MaterialButton btnRetake = dialogView.findViewById(R.id.btnDialogRetake);
        MaterialButton btnDiscard = dialogView.findViewById(R.id.btnDialogDiscard);

        if (tvTitle != null) tvTitle.setText("Add this photo to the report?");
        if (btnRetake != null) btnRetake.setText("Retake");

        ImageView preview = new ImageView(this);
        int previewHeight = (int) (getResources().getDisplayMetrics().density * 260);
        FrameLayout.LayoutParams imageLp = new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, previewHeight);
        imageLp.gravity = android.view.Gravity.CENTER;
        preview.setLayoutParams(imageLp);
        preview.setImageURI(photoUri);
        preview.setAdjustViewBounds(true);
        preview.setScaleType(ImageView.ScaleType.FIT_CENTER);
        if (container != null) container.addView(preview);

        AlertDialog dialog = new AlertDialog.Builder(this)
                .setView(dialogView)
                .setCancelable(true)
                .create();
        if (dialog.getWindow() != null) {
            dialog.getWindow().setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(Color.TRANSPARENT));
        }

        if (btnContinue != null) {
            btnContinue.setOnClickListener(v -> {
                dialog.dismiss();
                addEvidence("IMAGE", photoUri);
                continueToReport();
            });
        }
        if (btnRetake != null) {
            btnRetake.setOnClickListener(v -> {
                dialog.dismiss();
                launchCameraIntent(false);
            });
        }
        if (btnDiscard != null) {
            btnDiscard.setOnClickListener(v -> dialog.dismiss());
        }

        dialog.show();
    }

    private void showVideoAddDialog(Uri videoUri) {
        View dialogView = getLayoutInflater().inflate(R.layout.dialog_review_media_evidence, null);
        TextView tvTitle = dialogView.findViewById(R.id.tvMediaDialogTitle);
        FrameLayout container = dialogView.findViewById(R.id.containerMediaPreview);
        MaterialButton btnContinue = dialogView.findViewById(R.id.btnDialogContinueReport);
        MaterialButton btnRetake = dialogView.findViewById(R.id.btnDialogRetake);
        MaterialButton btnDiscard = dialogView.findViewById(R.id.btnDialogDiscard);

        if (tvTitle != null) tvTitle.setText("Add this video to the report?");
        if (btnRetake != null) btnRetake.setText("Record Again");

        VideoView preview = new VideoView(this);
        int videoHeight = (int) (getResources().getDisplayMetrics().density * 260);
        FrameLayout.LayoutParams videoLp = new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, videoHeight);
        videoLp.gravity = android.view.Gravity.CENTER;
        preview.setLayoutParams(videoLp);
        MediaController mediaController = new MediaController(this);
        mediaController.setAnchorView(preview);
        preview.setMediaController(mediaController);
        if (container != null) container.addView(preview);

        AlertDialog dialog = new AlertDialog.Builder(this)
                .setView(dialogView)
                .setCancelable(true)
                .create();
        if (dialog.getWindow() != null) {
            dialog.getWindow().setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(Color.TRANSPARENT));
        }

        dialog.setOnDismissListener(d -> preview.stopPlayback());

        if (btnContinue != null) {
            btnContinue.setOnClickListener(v -> {
                dialog.dismiss();
                addEvidence("VIDEO", videoUri);
                continueToReport();
            });
        }
        if (btnRetake != null) {
            btnRetake.setOnClickListener(v -> {
                dialog.dismiss();
                launchCameraIntent(true);
            });
        }
        if (btnDiscard != null) {
            btnDiscard.setOnClickListener(v -> dialog.dismiss());
        }

        dialog.show();
        preview.setVideoURI(videoUri);
        preview.start();
    }

    private void addEvidence(String mediaType, Uri mediaUri) {
        try {
            JSONObject item = new JSONObject();
            item.put("media_type", mediaType);
            item.put("uri", mediaUri.toString());
            attachedEvidence.put(item);

            if ("IMAGE".equals(mediaType) && firstPhotoBase64.isEmpty()) {
                firstPhotoBase64 = pendingPhotoBase64;
            }
            if ("VIDEO".equals(mediaType)) {
                pendingVideoUri = null;
            }
            pendingPhotoBase64 = "";

            if (tvEvidenceCount != null) {
                tvEvidenceCount.setText(attachedEvidence.length() + " item(s) added. You can add more or continue.");
                tvEvidenceCount.setVisibility(View.VISIBLE);
            }
            renderAttachedEvidence();
            Toast.makeText(this, mediaType.equals("IMAGE") ? "Photo added to report." : "Video added to report.",
                    Toast.LENGTH_SHORT).show();
        } catch (Exception e) {
            Toast.makeText(this, "Could not add this evidence to the report.", Toast.LENGTH_LONG).show();
        }
    }

    private void renderAttachedEvidence() {
        if (containerAttachedEvidence == null) return;
        containerAttachedEvidence.removeAllViews();
        int photoNumber = 0;
        int videoNumber = 0;
        for (int i = 0; i < attachedEvidence.length(); i++) {
            JSONObject item = attachedEvidence.optJSONObject(i);
            if (item == null) continue;

            String type = item.optString("media_type", "");
            String uriValue = item.optString("uri", "");
            boolean isPhoto = "IMAGE".equals(type);
            int itemNumber = isPhoto ? ++photoNumber : ++videoNumber;

            LinearLayout row = new LinearLayout(this);
            row.setGravity(android.view.Gravity.CENTER_VERTICAL);
            row.setOrientation(LinearLayout.HORIZONTAL);
            int padding = (int) (8 * getResources().getDisplayMetrics().density);
            row.setPadding(padding, padding, padding, padding);

            ImageView preview = new ImageView(this);
            int previewSize = (int) (64 * getResources().getDisplayMetrics().density);
            preview.setLayoutParams(new LinearLayout.LayoutParams(previewSize, previewSize));
            preview.setScaleType(ImageView.ScaleType.CENTER_CROP);
            if (isPhoto) {
                Uri photoUri = Uri.parse(uriValue);
                if ("file".equalsIgnoreCase(photoUri.getScheme()) && photoUri.getPath() != null) {
                    Bitmap thumbnail = decodePhotoThumbnail(photoUri.getPath(), previewSize);
                    if (thumbnail != null) preview.setImageBitmap(thumbnail);
                } else {
                    preview.setImageURI(photoUri);
                }
                preview.setContentDescription("Added photo " + itemNumber);
            } else {
                preview.setImageResource(android.R.drawable.ic_media_play);
                preview.setContentDescription("Added video " + itemNumber);
            }
            row.addView(preview);

            TextView label = new TextView(this);
            label.setText((isPhoto ? "Photo " : "Video ") + itemNumber + " added");
            label.setTextColor(getResources().getColor(R.color.arms_navy));
            label.setTextSize(14);
            LinearLayout.LayoutParams labelParams = new LinearLayout.LayoutParams(
                    0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
            labelParams.setMargins(padding, 0, 0, 0);
            row.addView(label, labelParams);

            int removeSize = (int) (40 * getResources().getDisplayMetrics().density);
            com.google.android.material.button.MaterialButton removeButton =
                    new com.google.android.material.button.MaterialButton(this);
            removeButton.setText("×");
            removeButton.setTextSize(20);
            removeButton.setTextColor(getResources().getColor(R.color.arms_red));
            removeButton.setBackgroundTintList(ColorStateList.valueOf(Color.parseColor("#FEE2E2")));
            removeButton.setMinWidth(0);
            removeButton.setMinimumWidth(0);
            removeButton.setInsetTop(0);
            removeButton.setInsetBottom(0);
            removeButton.setPadding(0, 0, 0, 0);
            removeButton.setContentDescription("Remove " + (isPhoto ? "photo " : "video ") + itemNumber);
            removeButton.setLayoutParams(new LinearLayout.LayoutParams(removeSize, removeSize));
            final int evidenceIndex = i;
            removeButton.setOnClickListener(v -> removeEvidence(evidenceIndex));
            row.addView(removeButton);

            containerAttachedEvidence.addView(row);
        }
        containerAttachedEvidence.setVisibility(attachedEvidence.length() > 0 ? View.VISIBLE : View.GONE);
        if (tvEvidenceCount != null) {
            int count = attachedEvidence.length();
            tvEvidenceCount.setText(count + (count == 1
                    ? " item added. You can add more or continue."
                    : " items added. You can add more or continue."));
            tvEvidenceCount.setVisibility(count > 0 ? View.VISIBLE : View.GONE);
        }
    }

    private void removeEvidence(int index) {
        JSONObject removed = attachedEvidence.optJSONObject(index);
        if (removed == null) return;
        try {
            deleteStoredEvidenceFile(removed.optString("uri", ""));
            attachedEvidence.remove(index);
            rebuildFirstPhotoBase64();
            renderAttachedEvidence();
        } catch (Exception e) {
            android.util.Log.e("ReportAccidentActivity", "Could not remove attached evidence.", e);
            Toast.makeText(this, "Could not remove this evidence item.", Toast.LENGTH_LONG).show();
        }
    }

    private void deleteStoredEvidenceFile(String uriValue) {
        Uri uri = Uri.parse(uriValue);
        if (!"file".equalsIgnoreCase(uri.getScheme()) || uri.getPath() == null) return;
        File file = new File(uri.getPath());
        File externalFiles = getExternalFilesDir(null);
        File[] allowedRoots = new File[]{
                externalFiles,
                getFilesDir()
        };
        try {
            String filePath = file.getCanonicalPath();
            for (File root : allowedRoots) {
                if (root == null) continue;
                String rootPath = root.getCanonicalPath() + File.separator;
                if (filePath.startsWith(rootPath)) {
                    if (file.exists() && !file.delete()) {
                        android.util.Log.w("ReportAccidentActivity", "Could not delete removed evidence file: " + filePath);
                    }
                    return;
                }
            }
        } catch (IOException e) {
            android.util.Log.w("ReportAccidentActivity", "Could not validate removed evidence file.", e);
        }
    }

    private void rebuildFirstPhotoBase64() {
        firstPhotoBase64 = "";
        for (int i = 0; i < attachedEvidence.length(); i++) {
            JSONObject item = attachedEvidence.optJSONObject(i);
            if (item == null || !"IMAGE".equals(item.optString("media_type", ""))) continue;
            Uri uri = Uri.parse(item.optString("uri", ""));
            if (!"file".equalsIgnoreCase(uri.getScheme()) || uri.getPath() == null) continue;
            Bitmap bitmap = BitmapFactory.decodeFile(uri.getPath());
            if (bitmap == null) continue;
            ByteArrayOutputStream output = new ByteArrayOutputStream();
            bitmap.compress(Bitmap.CompressFormat.JPEG, 85, output);
            firstPhotoBase64 = Base64.encodeToString(output.toByteArray(), Base64.NO_WRAP);
            return;
        }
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

    private void continueToReport() {
        boolean hasVideo = false;
        String firstVideoUri = "";
        for (int i = 0; i < attachedEvidence.length(); i++) {
            JSONObject item = attachedEvidence.optJSONObject(i);
            if (item != null && "VIDEO".equals(item.optString("media_type", ""))) {
                hasVideo = true;
                firstVideoUri = item.optString("uri", "");
                break;
            }
        }
        launchIncidentLocationScreen(firstPhotoBase64, hasVideo, firstVideoUri);
    }

    private void launchIncidentLocationScreen(String photoBase64, boolean hasVideo, String videoUri) {
        boolean hasPhoto = photoBase64 != null && !photoBase64.isEmpty();
        String toastMsg = hasVideo
                ? "🎥 Live video captured! Pinpointing accident location..."
                : (hasPhoto ? "📸 Live photo captured! Pinpointing accident location..." : "📍 Auto-locating accident on live GPS map...");
        Toast.makeText(this, toastMsg, Toast.LENGTH_SHORT).show();

        try {
            ValenciaGlobalIncidentStore.setPendingEvidence(photoBase64, attachedEvidence);
            Intent intent = new Intent(ReportAccidentActivity.this, IncidentLocationActivity.class);
            intent.putExtra("has_video", hasVideo);
            intent.putExtra("video_uri", videoUri != null ? videoUri : "");
            intent.putExtra("captured_lat", capturedLat);
            intent.putExtra("captured_lng", capturedLng);
            intent.putExtra("captured_accuracy", capturedAccuracy);
            intent.putExtra("captured_address", capturedAddress != null ? capturedAddress : "Valencia City, Bukidnon");
            startActivity(intent);
            finish();
        } catch (Exception e) {
            android.util.Log.e("ReportAccidentActivity", "Error launching IncidentLocationActivity", e);
            try {
                Intent fallbackIntent = new Intent(ReportAccidentActivity.this, IncidentLocationActivity.class);
                startActivity(fallbackIntent);
                finish();
            } catch (Exception ex) {
                finish();
            }
        }
    }

    private String inferNearestValenciaBarangay(double lat, double lng) {
        final Object[][] barangays = new Object[][]{
                {"Barangay Poblacion", 7.9064, 125.0942},
                {"Barangay Bagontaas", 7.9438, 125.0967},
                {"Barangay Lumbo", 7.8825, 125.0853},
                {"Barangay Hagkol", 7.9032, 125.1095},
                {"Barangay Guinoyoran", 7.9125, 125.0612},
                {"Barangay Tongantongan", 7.9261, 125.1210},
                {"Barangay Batangan", 7.9189, 125.1114},
                {"Barangay Mailag", 7.9885, 125.0914},
                {"Barangay Colonia", 7.9650, 125.0975},
                {"Barangay Kahaponan", 7.8615, 125.1050},
                {"Barangay Sinayawan", 7.8325, 125.1140},
                {"Barangay San Isidro", 7.8935, 125.1215},
                {"Barangay Catumbalon", 7.8690, 125.0680},
                {"Barangay Nabag-o", 7.9210, 125.1345},
                {"Barangay Banlag", 7.9500, 125.0500},
                {"Barangay Botong", 7.8500, 125.1200},
                {"Barangay Concepcion", 7.8700, 125.1500},
                {"Barangay Dagat Kidavao", 7.8800, 125.0400},
                {"Barangay Dingiat", 7.9800, 125.1200},
                {"Barangay Lumbayao", 7.8900, 125.0700},
                {"Barangay Lilingayon", 7.8000, 125.0500},
                {"Barangay Lourdes", 7.9200, 125.0800},
                {"Barangay Mabuhay", 7.9100, 125.1300},
                {"Barangay Mount Nebo", 7.9500, 125.0300},
                {"Barangay New Nongnongan", 7.9600, 125.1100},
                {"Barangay Pinatilan", 7.9300, 125.0900},
                {"Barangay San Carlos", 7.9000, 125.1200},
                {"Barangay Sinabuagan", 7.8200, 125.0900},
                {"Barangay Sugod", 7.8400, 125.0800},
                {"Barangay Vintar", 7.9700, 125.0800},
                {"Barangay Lurugan", 7.8750, 125.1300}
        };
        String nearest = "Barangay Poblacion";
        double bestDist = Double.MAX_VALUE;
        for (Object[] b : barangays) {
            double d = haversineMeters(lat, lng, (Double) b[1], (Double) b[2]);
            if (d < bestDist) {
                bestDist = d;
                nearest = (String) b[0];
            }
        }
        return nearest;
    }

    private double haversineMeters(double lat1, double lng1, double lat2, double lng2) {
        double dLat = Math.toRadians(lat2 - lat1);
        double dLng = Math.toRadians(lng2 - lng1);
        double a = Math.sin(dLat / 2) * Math.sin(dLat / 2) +
                Math.cos(Math.toRadians(lat1)) * Math.cos(Math.toRadians(lat2)) *
                        Math.sin(dLng / 2) * Math.sin(dLng / 2);
        double c = 2 * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a));
        return 6371000.0 * c;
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
