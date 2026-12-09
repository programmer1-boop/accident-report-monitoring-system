package com.example.accidentreportandmonitoringsystem.fragments;

import android.app.Activity;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.Uri;
import android.os.Bundle;
import android.provider.MediaStore;
import android.util.Base64;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.fragment.app.Fragment;
import com.example.accidentreportandmonitoringsystem.EditProfileActivity;
import com.example.accidentreportandmonitoringsystem.HelpSupportActivity;
import com.example.accidentreportandmonitoringsystem.R;
import com.example.accidentreportandmonitoringsystem.ResponderMembersActivity;
import com.example.accidentreportandmonitoringsystem.SettingsActivity;
import com.example.accidentreportandmonitoringsystem.WelcomeActivity;
import com.example.accidentreportandmonitoringsystem.remote.SessionManager;
import com.example.accidentreportandmonitoringsystem.utils.ResponderAgencyConfig;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.card.MaterialCardView;
import com.google.android.material.materialswitch.MaterialSwitch;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.util.List;
import java.util.Locale;

public class ResponderProfileFragment extends Fragment {

    private SessionManager sessionManager;
    private ResponderAgencyConfig agencyConfig;
    private ImageView ivResponderAvatar;
    private ActivityResultLauncher<Intent> imagePickerLauncher;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_responder_profile, container, false);

        sessionManager = new SessionManager(requireContext());
        agencyConfig = ResponderAgencyConfig.resolve(requireContext());

        View header = view.findViewById(R.id.layoutResponderProfileHeader);
        TextView tvHeaderAgency = view.findViewById(R.id.tvResponderProfileHeaderAgency);
        ImageButton btnSettings = view.findViewById(R.id.btnResponderProfileSettings);
        MaterialCardView cardAvatarBg = view.findViewById(R.id.cardAvatarBg);
        FrameLayout frameAvatar = view.findViewById(R.id.frameResponderAvatar);
        ivResponderAvatar = view.findViewById(R.id.ivResponderAvatar);

        TextView tvName = view.findViewById(R.id.tvResponderOfficerName);
        TextView tvEmail = view.findViewById(R.id.tvResponderOfficerEmail);
        TextView tvAgencyPill = view.findViewById(R.id.tvResponderAgencyPill);
        TextView tvVerificationCaption = view.findViewById(R.id.tvProfileVerificationCaption);
        TextView tvActiveCount = view.findViewById(R.id.tvProfileActiveCount);
        TextView tvCompletedCount = view.findViewById(R.id.tvProfileCompletedCount);

        MaterialSwitch switchDuty = view.findViewById(R.id.switchResponderDuty);
        TextView tvDutyDesc = view.findViewById(R.id.tvDutySwitchDesc);
        TextView tvStationName = view.findViewById(R.id.tvProfileStationName);
        TextView tvStationAddr = view.findViewById(R.id.tvProfileStationAddress);
        MaterialButton btnCallHotline = view.findViewById(R.id.btnProfileCallHotline);

        View rowManageMembers = view.findViewById(R.id.rowManageAgencyMembers);
        View divManageMembers = view.findViewById(R.id.dividerManageAgencyMembers);
        View rowEdit = view.findViewById(R.id.rowEditOfficerProfile);
        View rowSettings = view.findViewById(R.id.rowAppSettings);
        View rowHelp = view.findViewById(R.id.rowResponderHelp);
        MaterialButton btnSignOut = view.findViewById(R.id.btnResponderSignOut);

        if (header != null) header.setBackgroundColor(agencyConfig.primaryColor);
        if (tvHeaderAgency != null) tvHeaderAgency.setText(agencyConfig.fullAgencyName);
        if (cardAvatarBg != null) cardAvatarBg.setCardBackgroundColor(agencyConfig.primaryColor);

        boolean isHead = sessionManager.isAgencyHead();
        if (tvName != null) tvName.setText(sessionManager.getUserName());
        if (tvEmail != null) tvEmail.setText(sessionManager.getUserEmail());
        if (tvAgencyPill != null) {
            tvAgencyPill.setText(agencyConfig.agencyCode + " • " + (isHead ? "HEAD ACCOUNT" : "MEMBER ACCOUNT"));
            tvAgencyPill.setBackgroundTintList(ColorStateList.valueOf(agencyConfig.softSurfaceColor));
            tvAgencyPill.setTextColor(agencyConfig.primaryColor);
        }
        if (tvVerificationCaption != null) {
            tvVerificationCaption.setText(isHead
                    ? "✓ Verified Agency Head Account • Can create accounts & assign reports"
                    : "✓ Verified Agency Member Account • Field Responder (RBAC Protected)");
        }
        if (rowManageMembers != null) {
            rowManageMembers.setVisibility(isHead ? View.VISIBLE : View.GONE);
            rowManageMembers.setOnClickListener(v -> startActivity(new Intent(requireContext(), ResponderMembersActivity.class)));
        }
        if (divManageMembers != null) {
            divManageMembers.setVisibility(isHead ? View.VISIBLE : View.GONE);
        }

        if (tvStationName != null) tvStationName.setText(agencyConfig.stationName);
        if (tvStationAddr != null) tvStationAddr.setText(agencyConfig.stationAddress);
        if (btnCallHotline != null) {
            btnCallHotline.setText("Call Hotline: " + agencyConfig.hotlineDisplay);
            btnCallHotline.setOnClickListener(v -> {
                Intent dialIntent = new Intent(Intent.ACTION_DIAL, Uri.parse(agencyConfig.hotlineTel));
                startActivity(dialIntent);
            });
        }

        // Compute live Active vs Completed stats for this agency
        List<JSONObject> allVisible = agencyConfig.collectVisibleReports(sessionManager, null, true);
        int active = 0;
        int completed = 0;
        for (JSONObject r : allVisible) {
            String st = r.optString("current_status", "DISPATCHED");
            if (agencyConfig.isCompletedStatus(st) || agencyConfig.isReferredStatus(st)) {
                completed++;
            } else if (agencyConfig.isActiveStatus(st)) {
                active++;
            }
        }
        if (tvActiveCount != null) tvActiveCount.setText(String.format(Locale.getDefault(), "%02d", active));
        if (tvCompletedCount != null) tvCompletedCount.setText(String.format(Locale.getDefault(), "%02d", completed));

        // Duty Status Toggle
        boolean onDuty = sessionManager.isResponderOnDuty();
        if (switchDuty != null) {
            switchDuty.setChecked(onDuty);
            if (tvDutyDesc != null) {
                tvDutyDesc.setText(onDuty
                        ? "On Duty — Actively receiving emergency dispatches"
                        : "Standby — Unit currently off active rotation");
            }
            switchDuty.setOnCheckedChangeListener((btn, isChecked) -> {
                sessionManager.saveResponderOnDuty(isChecked);
                if (tvDutyDesc != null) {
                    tvDutyDesc.setText(isChecked
                            ? "On Duty — Actively receiving emergency dispatches"
                            : "Standby — Unit currently off active rotation");
                }
                Toast.makeText(requireContext(),
                        isChecked ? "Unit set to ON DUTY" : "Unit set to STANDBY",
                        Toast.LENGTH_SHORT).show();
            });
        }

        loadSavedProfilePicture();

        imagePickerLauncher = registerForActivityResult(
                new ActivityResultContracts.StartActivityForResult(),
                result -> {
                    if (result.getResultCode() == Activity.RESULT_OK && result.getData() != null) {
                        final Uri imageUri = result.getData().getData();
                        if (imageUri != null && isAdded()) {
                            final android.content.Context appCtx = requireContext().getApplicationContext();
                            new Thread(() -> {
                                try (InputStream is = appCtx.getContentResolver().openInputStream(imageUri)) {
                                    Bitmap bmp = BitmapFactory.decodeStream(is);
                                    if (bmp != null) {
                                        final Bitmap scaled = scaleBitmap(bmp, 300);
                                        ByteArrayOutputStream baos = new ByteArrayOutputStream();
                                        scaled.compress(Bitmap.CompressFormat.JPEG, 90, baos);
                                        final String encoded = Base64.encodeToString(baos.toByteArray(), Base64.NO_WRAP);
                                        sessionManager.saveProfileImageUri(encoded);
                                        syncAvatarToBackend(encoded);
                                        Activity host = getActivity();
                                        if (host != null && isAdded()) {
                                            host.runOnUiThread(() -> {
                                                if (!isAdded()) return;
                                                if (ivResponderAvatar != null) {
                                                    ivResponderAvatar.setImageTintList(null);
                                                    ivResponderAvatar.setImageBitmap(scaled);
                                                }
                                                Toast.makeText(appCtx, "Profile photo updated.", Toast.LENGTH_SHORT).show();
                                            });
                                        }
                                    }
                                } catch (Exception e) {
                                    Activity host = getActivity();
                                    if (host != null && isAdded()) {
                                        host.runOnUiThread(() -> Toast.makeText(appCtx, "Unable to update photo.", Toast.LENGTH_SHORT).show());
                                    }
                                }
                            }).start();
                        }
                    }
                }
        );

        if (frameAvatar != null) {
            frameAvatar.setOnClickListener(v -> {
                Intent pickIntent = new Intent(Intent.ACTION_PICK, MediaStore.Images.Media.EXTERNAL_CONTENT_URI);
                imagePickerLauncher.launch(pickIntent);
            });
        }

        if (btnSettings != null) {
            btnSettings.setOnClickListener(v -> startActivity(new Intent(requireContext(), SettingsActivity.class)));
        }
        if (rowEdit != null) {
            rowEdit.setOnClickListener(v -> startActivity(new Intent(requireContext(), EditProfileActivity.class)));
        }
        if (rowSettings != null) {
            rowSettings.setOnClickListener(v -> startActivity(new Intent(requireContext(), SettingsActivity.class)));
        }
        if (rowHelp != null) {
            rowHelp.setOnClickListener(v -> startActivity(new Intent(requireContext(), HelpSupportActivity.class)));
        }

        if (btnSignOut != null) {
            btnSignOut.setOnClickListener(v -> new AlertDialog.Builder(requireContext())
                    .setTitle("Sign Out")
                    .setMessage("Sign out of " + agencyConfig.fullAgencyName + " responder portal?")
                    .setPositiveButton("Sign Out", (d, w) -> {
                        sessionManager.clearSession();
                        Intent intent = new Intent(requireContext(), WelcomeActivity.class);
                        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
                        startActivity(intent);
                        requireActivity().finish();
                    })
                    .setNegativeButton("Cancel", null)
                    .show());
        }

        return view;
    }

    @Override
    public void onResume() {
        super.onResume();
        loadSavedProfilePicture();
    }

    private void loadSavedProfilePicture() {
        try {
            String saved = sessionManager.getProfileImageUri();
            if (saved != null && !saved.trim().isEmpty() && ivResponderAvatar != null) {
                byte[] decoded = Base64.decode(saved, Base64.DEFAULT);
                Bitmap bmp = BitmapFactory.decodeByteArray(decoded, 0, decoded.length);
                if (bmp != null) {
                    ivResponderAvatar.setImageTintList(null);
                    ivResponderAvatar.setImageBitmap(bmp);
                }
            }
        } catch (Exception ignored) {}
    }

    private void syncAvatarToBackend(String base64Avatar) {
        String token = sessionManager.getAuthToken();
        if (token == null || token.trim().isEmpty() || token.startsWith("arms_offline_")) return;
        try {
            JSONObject body = new JSONObject();
            body.put("avatar_url", base64Avatar);
            com.example.accidentreportandmonitoringsystem.remote.ApiClient.post("/auth/avatar", body, token,
                    new com.example.accidentreportandmonitoringsystem.remote.ApiClient.ApiCallback() {
                        @Override
                        public void onSuccess(JSONObject response) {}
                        @Override
                        public void onError(int statusCode, String errorMessage) {}
                    });
        } catch (Exception ignored) {}
    }

    private Bitmap scaleBitmap(Bitmap bm, int maxSize) {
        int width = bm.getWidth();
        int height = bm.getHeight();
        if (width <= maxSize && height <= maxSize) return bm;
        float ratio = (float) width / (float) height;
        if (ratio > 1f) {
            width = maxSize;
            height = (int) (width / ratio);
        } else {
            height = maxSize;
            width = (int) (height * ratio);
        }
        return Bitmap.createScaledBitmap(bm, width, height, true);
    }
}
