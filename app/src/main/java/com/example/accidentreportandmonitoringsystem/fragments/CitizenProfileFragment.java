package com.example.accidentreportandmonitoringsystem.fragments;

import android.app.Activity;
import android.content.Intent;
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
import androidx.core.widget.ImageViewCompat;
import androidx.fragment.app.Fragment;
import com.example.accidentreportandmonitoringsystem.EditProfileActivity;
import com.example.accidentreportandmonitoringsystem.HelpSupportActivity;
import com.example.accidentreportandmonitoringsystem.R;
import com.example.accidentreportandmonitoringsystem.SettingsActivity;
import com.example.accidentreportandmonitoringsystem.WelcomeActivity;
import com.example.accidentreportandmonitoringsystem.remote.SessionManager;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.util.Locale;

public class CitizenProfileFragment extends Fragment {

    private SessionManager sessionManager;
    private ImageView ivProfileAvatar;
    private TextView tvProfileName, tvProfileEmail, tvProfileRole;
    private TextView tvSubPersonalDetails, tvSubAddress, tvSubContact, tvSubEmergencyContact, tvSubMedicalInfo;
    private ActivityResultLauncher<Intent> imagePickerLauncher;
    private long lastClickTime = 0;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_citizen_profile, container, false);

        sessionManager = new SessionManager(requireContext());

        tvProfileName = view.findViewById(R.id.tvProfileName);
        tvProfileEmail = view.findViewById(R.id.tvProfileEmail);
        tvProfileRole = view.findViewById(R.id.tvProfileRole);
        tvSubPersonalDetails = view.findViewById(R.id.tvSubPersonalDetails);
        tvSubAddress = view.findViewById(R.id.tvSubAddress);
        tvSubContact = view.findViewById(R.id.tvSubContact);
        tvSubEmergencyContact = view.findViewById(R.id.tvSubEmergencyContact);
        tvSubMedicalInfo = view.findViewById(R.id.tvSubMedicalInfo);

        MaterialButton btnSignOut = view.findViewById(R.id.btnSignOut);
        ImageButton btnQuickEdit = view.findViewById(R.id.btnQuickEditProfile);
        FrameLayout frameAvatarContainer = view.findViewById(R.id.frameAvatarContainer);
        ivProfileAvatar = view.findViewById(R.id.ivProfileAvatar);

        refreshProfileTexts();
        loadSavedProfilePicture();

        imagePickerLauncher = registerForActivityResult(
            new ActivityResultContracts.StartActivityForResult(),
            result -> {
                if (result.getResultCode() == Activity.RESULT_OK && result.getData() != null) {
                    final Uri imageUri = result.getData().getData();
                    if (imageUri != null && isAdded()) {
                        final android.content.Context appCtx = requireContext().getApplicationContext();
                        new Thread(() -> {
                            try (InputStream inputStream = appCtx.getContentResolver().openInputStream(imageUri)) {
                                Bitmap bitmap = BitmapFactory.decodeStream(inputStream);
                                if (bitmap != null) {
                                    final Bitmap scaledBitmap = scaleBitmap(bitmap, 300);
                                    saveImageLocally(scaledBitmap);
                                    Activity host = getActivity();
                                    if (host != null && isAdded()) {
                                        host.runOnUiThread(() -> {
                                            if (!isAdded()) return;
                                            applyCustomAvatarBitmap(scaledBitmap);
                                            Toast.makeText(appCtx, "Profile picture updated!", Toast.LENGTH_SHORT).show();
                                        });
                                    }
                                }
                            } catch (Exception e) {
                                Activity host = getActivity();
                                if (host != null && isAdded()) {
                                    host.runOnUiThread(() ->
                                            Toast.makeText(appCtx, "Error saving image: " + e.getMessage(), Toast.LENGTH_SHORT).show());
                                }
                            }
                        }).start();
                    }
                }
            }
        );

        if (frameAvatarContainer != null) {
            frameAvatarContainer.setOnClickListener(v -> {
                if (System.currentTimeMillis() - lastClickTime < 800) return;
                lastClickTime = System.currentTimeMillis();
                Intent pickIntent = new Intent(Intent.ACTION_PICK, MediaStore.Images.Media.EXTERNAL_CONTENT_URI);
                imagePickerLauncher.launch(pickIntent);
            });
        }

        if (btnQuickEdit != null) {
            btnQuickEdit.setOnClickListener(v -> {
                if (System.currentTimeMillis() - lastClickTime < 800) return;
                lastClickTime = System.currentTimeMillis();
                startActivity(new Intent(requireContext(), SettingsActivity.class));
            });
        }

        setupClickListeners(view);

        if (btnSignOut != null) {
            btnSignOut.setOnClickListener(v -> {
                if (System.currentTimeMillis() - lastClickTime < 800) return;
                lastClickTime = System.currentTimeMillis();
                new MaterialAlertDialogBuilder(requireContext())
                        .setTitle("Sign Out")
                        .setMessage("Are you sure you want to sign out of your ARMS Citizen account?")
                        .setPositiveButton("Sign Out", (d, w) -> {
                            sessionManager.clearSession();
                            Toast.makeText(requireContext(), "Signed out successfully", Toast.LENGTH_SHORT).show();
                            Intent intent = new Intent(requireContext(), WelcomeActivity.class);
                            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
                            startActivity(intent);
                            requireActivity().finish();
                        })
                        .setNegativeButton("Cancel", null)
                        .show();
            });
        }

        return view;
    }

    @Override
    public void onResume() {
        super.onResume();
        refreshProfileTexts();
        loadSavedProfilePicture();
    }

    @Override
    public void onHiddenChanged(boolean hidden) {
        super.onHiddenChanged(hidden);
        if (!hidden) {
            refreshProfileTexts();
            loadSavedProfilePicture();
        }
    }

    public void refreshProfileTexts() {
        if (sessionManager == null) return;
        String name = sessionManager.getUserName();
        String email = sessionManager.getUserEmail();
        String phone = sessionManager.getUserPhone();
        String role = sessionManager.getUserRole();
        String address = sessionManager.getUserAddress();
        String iceName = sessionManager.getEmergencyContactName();
        String icePhone = sessionManager.getEmergencyContactPhone();
        String bloodType = sessionManager.getBloodType();
        String medNotes = sessionManager.getMedicalNotes();

        if (tvProfileName != null) {
            tvProfileName.setText(name);
        }
        if (tvProfileEmail != null) {
            tvProfileEmail.setText(email != null && !email.trim().isEmpty() ? email : "Valencia City Citizen");
        }
        if (tvProfileRole != null) {
            String formattedRole = (role == null || role.trim().isEmpty() || "CITIZEN".equalsIgnoreCase(role.trim()))
                    ? "✓ VERIFIED CITIZEN"
                    : "✓ " + role.trim().toUpperCase(Locale.ROOT);
            tvProfileRole.setText(formattedRole);
        }

        if (tvSubPersonalDetails != null) {
            tvSubPersonalDetails.setText(name + " • Verified Account");
        }
        if (tvSubAddress != null) {
            tvSubAddress.setText(address != null && !address.trim().isEmpty()
                    ? address
                    : "Tap to add your Valencia City barangay & street");
        }
        if (tvSubContact != null) {
            String contactSummary = (phone != null && !phone.trim().isEmpty() ? phone : "No phone")
                    + (email != null && !email.trim().isEmpty() ? " • " + email : "");
            tvSubContact.setText(contactSummary);
        }
        if (tvSubEmergencyContact != null) {
            if (icePhone != null && !icePhone.trim().isEmpty()) {
                tvSubEmergencyContact.setText((iceName != null && !iceName.isEmpty() ? iceName + " • " : "ICE: ") + icePhone);
            } else {
                tvSubEmergencyContact.setText("Tap to set family / ICE emergency SMS number");
            }
        }
        if (tvSubMedicalInfo != null) {
            if ((bloodType != null && !bloodType.isEmpty()) || (medNotes != null && !medNotes.isEmpty())) {
                String medSummary = (bloodType != null && !bloodType.isEmpty() ? "Blood Type " + bloodType : "")
                        + ((bloodType != null && !bloodType.isEmpty() && medNotes != null && !medNotes.isEmpty()) ? " • " : "")
                        + (medNotes != null ? medNotes : "");
                tvSubMedicalInfo.setText(medSummary);
            } else {
                tvSubMedicalInfo.setText("Blood type, allergies & medical notes for EMS");
            }
        }
    }

    private void applyCustomAvatarBitmap(Bitmap bitmap) {
        if (ivProfileAvatar == null || bitmap == null) return;
        ivProfileAvatar.post(() -> {
            ImageViewCompat.setImageTintList(ivProfileAvatar, null);
            ivProfileAvatar.clearColorFilter();
            ivProfileAvatar.setPadding(0, 0, 0, 0);
            ivProfileAvatar.setImageBitmap(bitmap);
            ivProfileAvatar.setScaleType(ImageView.ScaleType.CENTER_CROP);
            ivProfileAvatar.requestLayout();
        });
    }

    private void loadSavedProfilePicture() {
        try {
            String savedAvatar = sessionManager.getProfileImageUri();
            if (savedAvatar != null && !savedAvatar.trim().isEmpty() && ivProfileAvatar != null) {
                byte[] decodedBytes = Base64.decode(savedAvatar, Base64.DEFAULT);
                Bitmap decodedBitmap = BitmapFactory.decodeByteArray(decodedBytes, 0, decodedBytes.length);
                if (decodedBitmap != null) {
                    applyCustomAvatarBitmap(decodedBitmap);
                }
            }
        } catch (Exception ignored) {}
    }

    private void saveImageLocally(Bitmap bitmap) {
        try {
            ByteArrayOutputStream baos = new ByteArrayOutputStream();
            bitmap.compress(Bitmap.CompressFormat.JPEG, 90, baos);
            String encoded = Base64.encodeToString(baos.toByteArray(), Base64.NO_WRAP);
            sessionManager.saveProfileImageUri(encoded);
            String token = sessionManager.getAuthToken();
            if (token != null && !token.trim().isEmpty() && !token.startsWith("arms_offline_")) {
                org.json.JSONObject body = new org.json.JSONObject();
                body.put("avatar_url", encoded);
                com.example.accidentreportandmonitoringsystem.remote.ApiClient.post("/auth/avatar", body, token,
                        new com.example.accidentreportandmonitoringsystem.remote.ApiClient.ApiCallback() {
                            @Override
                            public void onSuccess(org.json.JSONObject response) {}
                            @Override
                            public void onError(int statusCode, String errorMessage) {}
                        });
            }
        } catch (Exception ignored) {}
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

    private void setupClickListeners(View view) {
        View rowPersonal = view.findViewById(R.id.menuPersonalDetails);
        if (rowPersonal != null) {
            rowPersonal.setOnClickListener(v -> {
                if (System.currentTimeMillis() - lastClickTime < 800) return;
                lastClickTime = System.currentTimeMillis();
                startActivity(new Intent(requireContext(), com.example.accidentreportandmonitoringsystem.PersonalDetailsActivity.class));
            });
        }

        View rowAddress = view.findViewById(R.id.menuAddress);
        if (rowAddress != null) {
            rowAddress.setOnClickListener(v -> {
                if (System.currentTimeMillis() - lastClickTime < 800) return;
                lastClickTime = System.currentTimeMillis();
                startActivity(new Intent(requireContext(), com.example.accidentreportandmonitoringsystem.AddressActivity.class));
            });
        }

        View rowContact = view.findViewById(R.id.menuContact);
        if (rowContact != null) {
            rowContact.setOnClickListener(v -> {
                if (System.currentTimeMillis() - lastClickTime < 800) return;
                lastClickTime = System.currentTimeMillis();
                startActivity(new Intent(requireContext(), com.example.accidentreportandmonitoringsystem.ContactInfoActivity.class));
            });
        }

        View rowEmergency = view.findViewById(R.id.menuEmergencyContact);
        if (rowEmergency != null) {
            rowEmergency.setOnClickListener(v -> {
                if (System.currentTimeMillis() - lastClickTime < 800) return;
                lastClickTime = System.currentTimeMillis();
                startActivity(new Intent(requireContext(), com.example.accidentreportandmonitoringsystem.EmergencyContactActivity.class));
            });
        }

        View rowMedical = view.findViewById(R.id.menuMedicalInfo);
        if (rowMedical != null) {
            rowMedical.setOnClickListener(v -> {
                if (System.currentTimeMillis() - lastClickTime < 800) return;
                lastClickTime = System.currentTimeMillis();
                startActivity(new Intent(requireContext(), com.example.accidentreportandmonitoringsystem.MedicalInfoActivity.class));
            });
        }

        View rowSecurity = view.findViewById(R.id.menuSecurity);
        if (rowSecurity != null) {
            rowSecurity.setOnClickListener(v -> {
                if (System.currentTimeMillis() - lastClickTime < 800) return;
                lastClickTime = System.currentTimeMillis();
                startActivity(new Intent(requireContext(), com.example.accidentreportandmonitoringsystem.SecurityPasswordActivity.class));
            });
        }

        View menuNotif = view.findViewById(R.id.menuNotificationsSetting);
        if (menuNotif != null) {
            menuNotif.setOnClickListener(v -> {
                if (System.currentTimeMillis() - lastClickTime < 800) return;
                lastClickTime = System.currentTimeMillis();
                startActivity(new Intent(requireContext(), com.example.accidentreportandmonitoringsystem.NotificationPreferencesActivity.class));
            });
        }

        View menuPrivacy = view.findViewById(R.id.menuPrivacy);
        if (menuPrivacy != null) {
            menuPrivacy.setOnClickListener(v -> {
                if (System.currentTimeMillis() - lastClickTime < 800) return;
                lastClickTime = System.currentTimeMillis();
                startActivity(new Intent(requireContext(), com.example.accidentreportandmonitoringsystem.PrivacyPolicyActivity.class));
            });
        }

        View menuHelp = view.findViewById(R.id.menuHelp);
        if (menuHelp != null) {
            menuHelp.setOnClickListener(v -> {
                if (System.currentTimeMillis() - lastClickTime < 800) return;
                lastClickTime = System.currentTimeMillis();
                startActivity(new Intent(requireContext(), HelpSupportActivity.class));
            });
        }

        View menuAbout = view.findViewById(R.id.menuAbout);
        if (menuAbout != null) {
            menuAbout.setOnClickListener(v -> {
                if (System.currentTimeMillis() - lastClickTime < 800) return;
                lastClickTime = System.currentTimeMillis();
                startActivity(new Intent(requireContext(), com.example.accidentreportandmonitoringsystem.AboutArmsActivity.class));
            });
        }
    }

    private void setupMenuRow(View view, int id) {
        View row = view.findViewById(id);
        if (row != null) {
            row.setOnClickListener(v -> openEditProfile());
        }
    }

    private void openEditProfile() {
        if (System.currentTimeMillis() - lastClickTime < 800) return;
        lastClickTime = System.currentTimeMillis();
        startActivity(new Intent(requireContext(), EditProfileActivity.class));
    }
}
