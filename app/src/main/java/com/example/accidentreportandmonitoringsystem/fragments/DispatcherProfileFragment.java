package com.example.accidentreportandmonitoringsystem.fragments;

import android.content.Intent;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import android.widget.Toast;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.fragment.app.Fragment;
import com.example.accidentreportandmonitoringsystem.R;
import com.example.accidentreportandmonitoringsystem.WelcomeActivity;
import com.example.accidentreportandmonitoringsystem.remote.SessionManager;
import com.google.android.material.button.MaterialButton;

public class DispatcherProfileFragment extends Fragment {

    private SessionManager sessionManager;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_dispatcher_profile, container, false);
        sessionManager = new SessionManager(requireContext());

        TextView tvProfileName = view.findViewById(R.id.tvProfileName);
        TextView tvProfileFullName = view.findViewById(R.id.tvProfileFullName);
        TextView tvProfileEmail = view.findViewById(R.id.tvProfileEmail);
        TextView tvProfileAgency = view.findViewById(R.id.tvProfileAgency);
        TextView tvProfilePhone = view.findViewById(R.id.tvProfilePhone);

        String name = sessionManager.getUserName();
        String email = sessionManager.getUserEmail();
        String agency = sessionManager.getUserAgency();
        String phone = sessionManager.getUserPhone();

        if (tvProfileName != null) tvProfileName.setText(name);
        if (tvProfileFullName != null) tvProfileFullName.setText(name);
        if (tvProfileEmail != null) tvProfileEmail.setText(email.isEmpty() ? "dispatcher@arms.gov.ph" : email);
        if (tvProfileAgency != null) tvProfileAgency.setText(agency.isEmpty() ? "CDRRMO Valencia" : agency);
        if (tvProfilePhone != null) tvProfilePhone.setText(phone.isEmpty() ? "+63 917 123 4567" : phone);

        // Menu click listeners
        View menuChangePassword = view.findViewById(R.id.menuChangePassword);
        if (menuChangePassword != null) {
            menuChangePassword.setOnClickListener(v -> Toast.makeText(requireContext(), "🔑 Password update feature is managed by Admin.", Toast.LENGTH_SHORT).show());
        }

        View menuAccountSecurity = view.findViewById(R.id.menuAccountSecurity);
        if (menuAccountSecurity != null) {
            menuAccountSecurity.setOnClickListener(v -> Toast.makeText(requireContext(), "🛡️ Account Security: Active session encrypted (PostgreSQL).", Toast.LENGTH_SHORT).show());
        }

        View menuAbout = view.findViewById(R.id.menuAbout);
        if (menuAbout != null) {
            menuAbout.setOnClickListener(v -> Toast.makeText(requireContext(), "ℹ️ ARMS v1.0.0 - Emergency Operations", Toast.LENGTH_SHORT).show());
        }

        View menuPrivacy = view.findViewById(R.id.menuPrivacy);
        if (menuPrivacy != null) {
            menuPrivacy.setOnClickListener(v -> Toast.makeText(requireContext(), "🔒 Privacy Policy: Government data compliance active.", Toast.LENGTH_SHORT).show());
        }

        View menuTerms = view.findViewById(R.id.menuTerms);
        if (menuTerms != null) {
            menuTerms.setOnClickListener(v -> Toast.makeText(requireContext(), "📜 Terms and Conditions apply for emergency dispatchers.", Toast.LENGTH_SHORT).show());
        }

        MaterialButton btnLogout = view.findViewById(R.id.btnAdminLogout);
        if (btnLogout != null) {
            btnLogout.setOnClickListener(v -> {
                new AlertDialog.Builder(requireContext())
                    .setTitle("Sign Out")
                    .setMessage("Are you sure you want to sign out from the Dispatcher portal?")
                    .setPositiveButton("Sign Out", (dialog, which) -> {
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
}
