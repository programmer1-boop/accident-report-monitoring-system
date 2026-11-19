package com.example.accidentreportandmonitoringsystem.fragments;

import android.app.Activity;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.net.Uri;
import android.os.Bundle;
import android.provider.MediaStore;
import android.util.Base64;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.fragment.app.Fragment;
import com.example.accidentreportandmonitoringsystem.CitizenReportDetailsActivity;
import com.example.accidentreportandmonitoringsystem.R;
import com.example.accidentreportandmonitoringsystem.remote.SessionManager;
import com.google.android.material.button.MaterialButton;
import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;

public class CitizenHomeFragment extends Fragment {

    private SessionManager sessionManager;
    private LinearLayout containerHomeRecentReports;
    private ActivityResultLauncher<Intent> galleryLauncher;
    private AlertDialog activeProfileDialog = null;

    @Override
    public void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        galleryLauncher = registerForActivityResult(
            new ActivityResultContracts.StartActivityForResult(),
            result -> {
                if (result.getResultCode() == Activity.RESULT_OK && result.getData() != null) {
                    Uri imageUri = result.getData().getData();
                    if (imageUri != null) {
                        try {
                            InputStream inputStream = requireContext().getContentResolver().openInputStream(imageUri);
                            Bitmap bitmap = BitmapFactory.decodeStream(inputStream);
                            if (inputStream != null) inputStream.close();

                            if (bitmap != null) {
                                Bitmap scaledBitmap = scaleBitmap(bitmap, 300);
                                ByteArrayOutputStream baos = new ByteArrayOutputStream();
                                scaledBitmap.compress(Bitmap.CompressFormat.JPEG, 90, baos);
                                String encoded = Base64.encodeToString(baos.toByteArray(), Base64.DEFAULT | Base64.NO_WRAP);
                                sessionManager.saveProfileImageUri(encoded);

                                Toast.makeText(requireContext(), "🖼️ Profile picture added successfully!", Toast.LENGTH_SHORT).show();

                                requireActivity().runOnUiThread(() -> {
                                    if (activeProfileDialog != null && activeProfileDialog.isShowing()) {
                                        activeProfileDialog.dismiss();
                                    }
                                    checkProfilePicturePopup();
                                });
                            }
                        } catch (Exception e) {
                            Toast.makeText(requireContext(), "Error saving image: " + e.getMessage(), Toast.LENGTH_SHORT).show();
                        }
                    }
                }
            }
        );
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_citizen_home, container, false);

        sessionManager = new SessionManager(requireContext());
        containerHomeRecentReports = view.findViewById(R.id.containerHomeRecentReports);

        checkProfilePicturePopup();
        setupHotlineCopyButtons(view);
        loadRecentReportsInstantly();

        return view;
    }

    @Override
    public void onResume() {
        super.onResume();
        checkProfilePicturePopup();
        loadRecentReportsInstantly();
    }

    private void checkProfilePicturePopup() {
        if (isAdded() && getContext() != null) {
            String avatar = sessionManager.getProfileImageUri();
            boolean hasAvatar = (avatar != null && !avatar.trim().isEmpty() && !avatar.equals("null"));

            if (hasAvatar) {
                if (activeProfileDialog != null && activeProfileDialog.isShowing()) {
                    activeProfileDialog.dismiss();
                }
                return;
            }

            if (activeProfileDialog == null || !activeProfileDialog.isShowing()) {
                View dialogView = LayoutInflater.from(requireContext()).inflate(R.layout.dialog_profile_reminder, null);
                activeProfileDialog = new AlertDialog.Builder(requireContext())
                    .setView(dialogView)
                    .setCancelable(false)
                    .create();

                if (activeProfileDialog.getWindow() != null) {
                    activeProfileDialog.getWindow().setBackgroundDrawableResource(android.R.color.transparent);
                }

                MaterialButton btnAddPhoto = dialogView.findViewById(R.id.btnDialogAddPhoto);
                MaterialButton btnLater = dialogView.findViewById(R.id.btnDialogLater);

                if (btnAddPhoto != null) {
                    btnAddPhoto.setOnClickListener(v -> {
                        Intent pickIntent = new Intent(Intent.ACTION_PICK, MediaStore.Images.Media.EXTERNAL_CONTENT_URI);
                        galleryLauncher.launch(pickIntent);
                    });
                }

                if (btnLater != null) {
                    btnLater.setOnClickListener(v -> activeProfileDialog.dismiss());
                }

                activeProfileDialog.show();
            }
        }
    }

    private Bitmap scaleBitmap(Bitmap bm, int maxSize) {
        int width = bm.getWidth();
        int height = bm.getHeight();
        if (width <= maxSize && height <= maxSize) return bm;
        float bitmapRatio = (float) width / (float) height;
        if (bitmapRatio > 1) {
            width = maxSize;
            height = (int) (width / bitmapRatio);
        } else {
            height = maxSize;
            width = (int) (height * bitmapRatio);
        }
        return Bitmap.createScaledBitmap(bm, width, height, true);
    }

    private void setupHotlineCopyButtons(View view) {
        setupCopyButton(view, R.id.btnCopyCdrrmo, R.id.tvCdrrmoNum, "(088) 828-1234");
        setupCopyButton(view, R.id.btnCopyBfp, R.id.tvBfpNum, "(088) 828-1119");
        setupCopyButton(view, R.id.btnCopyPnp, R.id.tvPnpNum, "(088) 828-1221");
        setupCopyButton(view, R.id.btnCopyMed, R.id.tvMedNum, "(088) 828-5555");
    }

    private void setupCopyButton(View rootView, int buttonId, int textId, String defaultNumber) {
        View btn = rootView.findViewById(buttonId);
        TextView tv = rootView.findViewById(textId);
        String numberToCopy = tv != null ? tv.getText().toString() : defaultNumber;

        if (btn != null) {
            btn.setOnClickListener(v -> {
                ClipboardManager clipboard = (ClipboardManager) requireContext().getSystemService(Context.CLIPBOARD_SERVICE);
                ClipData clip = ClipData.newPlainText("Emergency Hotline", numberToCopy);
                if (clipboard != null) {
                    clipboard.setPrimaryClip(clip);
                    Toast.makeText(requireContext(), "📋 Hotline " + numberToCopy + " copied to clipboard!", Toast.LENGTH_SHORT).show();
                }
            });
        }
    }

    private void loadRecentReportsInstantly() {
        try {
            JSONArray localReports = sessionManager.getLocalReports();
            if (containerHomeRecentReports != null) {
                containerHomeRecentReports.removeAllViews();
            }

            int addedCount = 0;
            if (localReports != null) {
                for (int i = 0; i < localReports.length() && addedCount < 3; i++) {
                    JSONObject rep = localReports.getJSONObject(i);
                    addedCount++;
                    String ref = rep.optString("incident_reference", "ARMS-VAL");
                    String type = rep.optString("incident_type", "EMERGENCY");
                    String status = rep.optString("current_status", "SUBMITTED");
                    String address = rep.optString("landmark_address", "Valencia City");
                    String desc = rep.optString("description", "");
                    String dateStr = rep.optString("created_at", "Just now");
                    String photoBase64 = rep.optString("photo_base64", "");

                    View cardView = LayoutInflater.from(requireContext()).inflate(R.layout.item_recent_report, containerHomeRecentReports, false);

                    TextView tvRef = cardView.findViewById(R.id.tvReportRef);
                    TextView tvStatus = cardView.findViewById(R.id.tvReportStatus);
                    TextView tvLocation = cardView.findViewById(R.id.tvReportLocation);
                    TextView tvTime = cardView.findViewById(R.id.tvReportTime);
                    ImageView ivThumb = cardView.findViewById(R.id.ivReportThumb);

                    if (tvRef != null) tvRef.setText("#" + ref);
                    if (tvStatus != null) {
                        String displayStatus = status;
                        if (displayStatus.toUpperCase().contains("DISPATCHED")) {
                            displayStatus = "DISPATCHED";
                        }
                        tvStatus.setText("● " + displayStatus);
                        if (status.equalsIgnoreCase("RESOLVED")) {
                            tvStatus.setBackgroundColor(Color.parseColor("#E8F5E9"));
                            tvStatus.setTextColor(Color.parseColor("#2E9D68"));
                        } else {
                            tvStatus.setBackgroundColor(Color.parseColor("#FFEBEE"));
                            tvStatus.setTextColor(Color.parseColor("#DC2626"));
                        }
                    }
                    if (tvLocation != null) tvLocation.setText("📍 " + address);
                    if (tvTime != null) tvTime.setText("🕒 " + dateStr);

                    if (ivThumb != null) {
                        try {
                            if (photoBase64 != null && !photoBase64.trim().isEmpty()) {
                                new Thread(() -> {
                                    try {
                                        byte[] decoded = Base64.decode(photoBase64, Base64.DEFAULT | Base64.NO_WRAP);
                                        Bitmap bmp = BitmapFactory.decodeByteArray(decoded, 0, decoded.length);
                                        if (bmp != null && isAdded() && getActivity() != null) {
                                            requireActivity().runOnUiThread(() -> ivThumb.setImageBitmap(bmp));
                                        }
                                    } catch (Exception ignored) {}
                                }).start();
                            } else {
                                ivThumb.setImageResource(R.drawable.ic_reports);
                            }
                        } catch (Exception ignored) {
                            ivThumb.setImageResource(R.drawable.ic_reports);
                        }
                    }

                    cardView.setOnClickListener(v -> {
                        Intent intent = new Intent(requireContext(), CitizenReportDetailsActivity.class);
                        intent.putExtra("incident_type", type);
                        intent.putExtra("incident_ref", ref);
                        intent.putExtra("status", status);
                        intent.putExtra("location", address);
                        intent.putExtra("description", desc);
                        startActivity(intent);
                    });

                    if (containerHomeRecentReports != null) {
                        containerHomeRecentReports.addView(cardView);
                    }
                }
            }

            if (addedCount == 0 && containerHomeRecentReports != null) {
                TextView tvEmpty = new TextView(requireContext());
                tvEmpty.setText("No recent reports. Submit an emergency report to see it here.");
                tvEmpty.setTextColor(getResources().getColor(R.color.arms_secondary_text, null));
                tvEmpty.setPadding(16, 24, 16, 24);
                containerHomeRecentReports.addView(tvEmpty);
            }
        } catch (Exception ignored) {}
    }
}
