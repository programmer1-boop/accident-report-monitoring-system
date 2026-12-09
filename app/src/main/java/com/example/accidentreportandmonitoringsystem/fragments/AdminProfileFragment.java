package com.example.accidentreportandmonitoringsystem.fragments;

import android.content.Intent;
import android.os.Bundle;
import android.text.InputType;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.widget.SwitchCompat;
import androidx.fragment.app.Fragment;
import com.example.accidentreportandmonitoringsystem.R;
import com.example.accidentreportandmonitoringsystem.WelcomeActivity;
import com.example.accidentreportandmonitoringsystem.remote.ApiClient;
import com.example.accidentreportandmonitoringsystem.remote.SessionManager;
import com.google.android.material.button.MaterialButton;
import org.json.JSONObject;

public class AdminProfileFragment extends Fragment {

    private SessionManager sessionManager;
    private TextView tvAdminProfileName, tvAdminProfileEmail, tvProfileFullName;
    private MaterialButton btnAdminLogout;
    private TextView menuChangePassword;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_admin_profile, container, false);
        sessionManager = new SessionManager(requireContext());

        tvAdminProfileName = view.findViewById(R.id.tvAdminProfileName);
        tvAdminProfileEmail = view.findViewById(R.id.tvAdminProfileEmail);
        tvProfileFullName = view.findViewById(R.id.tvProfileFullName);
        TextView tvAdminPhone = view.findViewById(R.id.tvAdminProfilePhone);
        btnAdminLogout = view.findViewById(R.id.btnAdminLogout);
        menuChangePassword = view.findViewById(R.id.menuChangePassword);
        SwitchCompat switchPush = view.findViewById(R.id.switchAdminPushNotif);
        SwitchCompat switchSound = view.findViewById(R.id.switchAdminSoundAlerts);

        if (tvAdminProfileName != null) tvAdminProfileName.setText(sessionManager.getUserName());
        if (tvAdminProfileEmail != null) tvAdminProfileEmail.setText(sessionManager.getUserEmail());
        if (tvProfileFullName != null) tvProfileFullName.setText(sessionManager.getUserName());
        if (tvAdminPhone != null) tvAdminPhone.setText(sessionManager.getUserPhone());

        if (switchPush != null) {
            switchPush.setChecked(sessionManager.isPrefPushNotifications());
            switchPush.setOnCheckedChangeListener((b, checked) -> sessionManager.setPrefPushNotifications(checked));
        }
        if (switchSound != null) {
            switchSound.setChecked(sessionManager.isPrefSoundAlerts());
            switchSound.setOnCheckedChangeListener((b, checked) -> sessionManager.setPrefSoundAlerts(checked));
        }

        if (menuChangePassword != null) {
            menuChangePassword.setOnClickListener(v -> showChangePasswordDialog());
        }

        if (btnAdminLogout != null) {
            btnAdminLogout.setOnClickListener(v -> {
                new AlertDialog.Builder(requireContext())
                        .setTitle("Logout")
                        .setMessage("Are you sure you want to sign out of the ARMS Admin Portal?")
                        .setPositiveButton("Logout", (dialog, which) -> {
                            sessionManager.clearSession();
                            Toast.makeText(requireContext(), "🔒 Successfully signed out.", Toast.LENGTH_SHORT).show();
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

    private void showChangePasswordDialog() {
        LinearLayout container = new LinearLayout(requireContext());
        container.setOrientation(LinearLayout.VERTICAL);
        int pad = (int) (20 * getResources().getDisplayMetrics().density);
        container.setPadding(pad, pad / 2, pad, 0);

        EditText etCurrent = new EditText(requireContext());
        etCurrent.setHint("Current Password");
        etCurrent.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        container.addView(etCurrent);

        EditText etNew = new EditText(requireContext());
        etNew.setHint("New Password (min 6 characters)");
        etNew.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        container.addView(etNew);

        new AlertDialog.Builder(requireContext())
                .setTitle("Change Administrator Password")
                .setView(container)
                .setPositiveButton("Update Password", (d, w) -> {
                    String currentPwd = etCurrent.getText().toString().trim();
                    String newPwd = etNew.getText().toString().trim();
                    if (currentPwd.isEmpty() || newPwd.length() < 6) {
                        Toast.makeText(requireContext(), "Enter current password and a 6+ character new password.", Toast.LENGTH_LONG).show();
                        return;
                    }
                    String token = sessionManager.getAuthToken();
                    if (token == null || token.trim().isEmpty() || token.startsWith("arms_offline_")) {
                        Toast.makeText(requireContext(), "Sign in online to change administrator password.", Toast.LENGTH_LONG).show();
                        return;
                    }
                    try {
                        JSONObject payload = new JSONObject();
                        payload.put("current_password", currentPwd);
                        payload.put("new_password", newPwd);
                        ApiClient.post("/users/me/password", payload, token, new ApiClient.ApiCallback() {
                            @Override
                            public void onSuccess(JSONObject response) {
                                if (!isAdded()) return;
                                Toast.makeText(requireContext(), "Password updated successfully!", Toast.LENGTH_LONG).show();
                            }

                            @Override
                            public void onError(int statusCode, String errorMessage) {
                                if (!isAdded()) return;
                                Toast.makeText(requireContext(), errorMessage, Toast.LENGTH_LONG).show();
                            }
                        });
                    } catch (Exception ignored) {}
                })
                .setNegativeButton("Cancel", null)
                .show();
    }
}
