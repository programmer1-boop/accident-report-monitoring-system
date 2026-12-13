package com.example.accidentreportandmonitoringsystem;

import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.AutoCompleteTextView;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import com.example.accidentreportandmonitoringsystem.data.repository.IncidentRepository;
import com.example.accidentreportandmonitoringsystem.remote.ApiClient;
import com.example.accidentreportandmonitoringsystem.remote.SessionManager;
import com.example.accidentreportandmonitoringsystem.remote.ValenciaGlobalUserStore;
import com.example.accidentreportandmonitoringsystem.utils.ResponderAgencyConfig;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.textfield.TextInputEditText;
import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Agency Head Account Roster & Member Account Creation Screen.
 * Allows the Head Account of PNP, Red Cross, Fire Station, or Medical Center
 * to create Member (or Head) accounts for their agency and assign members to any report.
 */
public class ResponderMembersActivity extends AppCompatActivity {

    private SessionManager sessionManager;
    private ResponderAgencyConfig agencyConfig;
    private AutoCompleteTextView actvMemberRank;
    private TextInputEditText etMemberFullName, etMemberEmail, etMemberPhone, etMemberPassword;
    private MaterialButton btnCreateAgencyMember;
    private TextView tvMembersCountBadge;
    private LinearLayout containerAgencyRoster;
    private JSONArray latestRemoteDispatches = null;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_responder_members);

        sessionManager = new SessionManager(this);
        agencyConfig = ResponderAgencyConfig.resolve(this);

        if (!sessionManager.isAgencyHead()) {
            Toast.makeText(this, "Only Agency Head Accounts can manage team members.", Toast.LENGTH_LONG).show();
            finish();
            return;
        }

        View topBar = findViewById(R.id.layoutMembersTopBar);
        if (topBar != null) topBar.setBackgroundColor(agencyConfig.primaryColor);

        ImageButton ibBack = findViewById(R.id.ibMembersBack);
        if (ibBack != null) ibBack.setOnClickListener(v -> finish());

        TextView tvTitle = findViewById(R.id.tvMembersAgencyTitle);
        if (tvTitle != null) tvTitle.setText(agencyConfig.agencyCode + " Team & Accounts");

        TextView tvSub = findViewById(R.id.tvCreateMemberSubtitle);
        if (tvSub != null) {
            tvSub.setText("Create verified Member or Head accounts for " + agencyConfig.fullAgencyName + ".");
        }

        tvMembersCountBadge = findViewById(R.id.tvMembersCountBadge);
        actvMemberRank = findViewById(R.id.actvMemberRank);
        etMemberFullName = findViewById(R.id.etMemberFullName);
        etMemberEmail = findViewById(R.id.etMemberEmail);
        etMemberPhone = findViewById(R.id.etMemberPhone);
        etMemberPassword = findViewById(R.id.etMemberPassword);
        btnCreateAgencyMember = findViewById(R.id.btnCreateAgencyMember);
        containerAgencyRoster = findViewById(R.id.containerAgencyRoster);

        if (actvMemberRank != null) {
            String[] ranks = new String[]{
                    "Member Account (Field Responder)",
                    "Head Account (Team Commander)"
            };
            actvMemberRank.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_dropdown_item_1line, ranks));
        }

        if (btnCreateAgencyMember != null) {
            btnCreateAgencyMember.setBackgroundTintList(ColorStateList.valueOf(agencyConfig.primaryColor));
            btnCreateAgencyMember.setOnClickListener(v -> createAccountNow());
        }

        loadDispatchesAndRoster();
    }

    private void loadDispatchesAndRoster() {
        renderRoster(null);
        String token = sessionManager.getAuthToken();
        if (token == null || token.trim().isEmpty() || token.startsWith("arms_offline_")) return;

        IncidentRepository repo = new IncidentRepository();
        repo.getResponderDispatches(token, new ApiClient.ApiCallback() {
            @Override
            public void onSuccess(JSONObject response) {
                latestRemoteDispatches = response.optJSONArray("dispatches");
            }

            @Override
            public void onError(int statusCode, String errorMessage) {}
        });

        repo.getAgencyMembers(token, new ApiClient.ApiCallback() {
            @Override
            public void onSuccess(JSONObject response) {
                if (isFinishing()) return;
                renderRoster(response.optJSONArray("members"));
            }

            @Override
            public void onError(int statusCode, String errorMessage) {}
        });
    }

    private void createAccountNow() {
        String fullName = textOf(etMemberFullName);
        String rawEmail = textOf(etMemberEmail);
        String phone = textOf(etMemberPhone);
        String password = textOf(etMemberPassword);
        String rankLabel = actvMemberRank != null ? actvMemberRank.getText().toString() : "Member";
        final String rankCode = rankLabel.toUpperCase(Locale.ROOT).contains("HEAD") ? "HEAD" : "MEMBER";

        if (fullName.isEmpty()) {
            if (etMemberFullName != null) etMemberFullName.setError("Full name is required");
            return;
        }
        if (rawEmail.isEmpty()) {
            if (etMemberEmail != null) etMemberEmail.setError("Email is required");
            return;
        }
        if (password.length() < 6) {
            if (etMemberPassword != null) etMemberPassword.setError("Minimum 6 characters");
            return;
        }

        final String email = rawEmail.contains("@") ? rawEmail.toLowerCase(Locale.ROOT) : rawEmail.toLowerCase(Locale.ROOT) + "@arms.gov.ph";

        if (btnCreateAgencyMember != null) {
            btnCreateAgencyMember.setEnabled(false);
            btnCreateAgencyMember.setText("Creating Account...");
        }

        try {
            JSONObject payload = new JSONObject();
            payload.put("full_name", fullName);
            payload.put("email", email);
            payload.put("phone_number", phone);
            payload.put("password", password);
            payload.put("responder_rank", rankCode);
            payload.put("agency_type", agencyConfig.agencyCode);

            String token = sessionManager.getAuthToken();
            if (token != null && !token.trim().isEmpty() && !token.startsWith("arms_offline_")) {
                new IncidentRepository().createAgencyMember(payload, token, new ApiClient.ApiCallback() {
                    @Override
                    public void onSuccess(JSONObject response) {
                        resetForm();
                        saveMemberLocally(fullName, email, phone, rankCode);
                        Toast.makeText(ResponderMembersActivity.this,
                                agencyConfig.agencyCode + " " + rankCode + " account created for " + fullName,
                                Toast.LENGTH_LONG).show();
                        loadDispatchesAndRoster();
                    }

                    @Override
                    public void onError(int statusCode, String errorMessage) {
                        resetButtonOnly();
                        if (BuildConfig.DEBUG && (statusCode == 503 || statusCode >= 500)) {
                            resetForm();
                            saveMemberLocally(fullName, email, phone, rankCode);
                            Toast.makeText(ResponderMembersActivity.this,
                                    "Saved locally: " + fullName + " (" + rankCode + ")",
                                    Toast.LENGTH_LONG).show();
                            renderRoster(null);
                        } else {
                            Toast.makeText(ResponderMembersActivity.this, errorMessage, Toast.LENGTH_LONG).show();
                        }
                    }
                });
            } else {
                if (!BuildConfig.DEBUG) {
                    resetButtonOnly();
                    Toast.makeText(this, "Sign in online to create responder accounts.", Toast.LENGTH_LONG).show();
                    return;
                }
                resetForm();
                saveMemberLocally(fullName, email, phone, rankCode);
                Toast.makeText(this, "Created " + rankCode + " account: " + email, Toast.LENGTH_LONG).show();
                renderRoster(null);
            }
        } catch (Exception e) {
            resetButtonOnly();
            Toast.makeText(this, "Error: " + e.getMessage(), Toast.LENGTH_SHORT).show();
        }
    }

    private void saveMemberLocally(String fullName, String email, String phone, String rankCode) {
        try {
            JSONObject localUser = new JSONObject();
            localUser.put("name", fullName);
            localUser.put("full_name", fullName);
            localUser.put("username", email);
            localUser.put("email", email);
            localUser.put("phone", phone);
            localUser.put("phone_number", phone);
            localUser.put("role", "RESPONDER");
            localUser.put("responder_rank", rankCode);
            localUser.put("agency_type", agencyConfig.agencyCode);
            localUser.put("office_name", agencyConfig.fullAgencyName);
            localUser.put("status", "Active");
            sessionManager.saveRegisteredUser(localUser);
            ValenciaGlobalUserStore.addUser(localUser);
        } catch (Exception ignored) {}
    }

    private void resetForm() {
        resetButtonOnly();
        if (etMemberFullName != null) etMemberFullName.setText("");
        if (etMemberEmail != null) etMemberEmail.setText("");
        if (etMemberPhone != null) etMemberPhone.setText("");
        if (etMemberPassword != null) etMemberPassword.setText("");
    }

    private void resetButtonOnly() {
        if (btnCreateAgencyMember != null) {
            btnCreateAgencyMember.setEnabled(true);
            btnCreateAgencyMember.setText("Create Agency Account");
        }
    }

    private void renderRoster(JSONArray remoteMembers) {
        if (containerAgencyRoster == null) return;
        containerAgencyRoster.removeAllViews();

        List<JSONObject> merged = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        JSONArray[] sources = new JSONArray[]{remoteMembers, sessionManager.getAgencyMembersWithSeeds(agencyConfig.agencyCode)};
        for (JSONArray arr : sources) {
            if (arr == null) continue;
            for (int i = 0; i < arr.length(); i++) {
                JSONObject m = arr.optJSONObject(i);
                if (m == null) continue;
                String em = m.optString("email", "").toLowerCase(Locale.ROOT);
                if (em.isEmpty() || seen.contains(em)) continue;
                seen.add(em);
                merged.add(m);
            }
        }

        if (tvMembersCountBadge != null) {
            tvMembersCountBadge.setText(merged.size() + (merged.size() == 1 ? " Officer" : " Officers"));
        }

        LayoutInflater inflater = LayoutInflater.from(this);
        for (JSONObject m : merged) {
            View card = inflater.inflate(R.layout.item_responder_member, containerAgencyRoster, false);
            View flAvatarBg = card.findViewById(R.id.flMemberAvatarBg);
            ImageView ivRoleIcon = card.findViewById(R.id.ivMemberRoleIcon);
            TextView tvName = card.findViewById(R.id.tvMemberName);
            TextView tvRank = card.findViewById(R.id.tvMemberRankPill);
            TextView tvEmail = card.findViewById(R.id.tvMemberEmail);
            TextView tvHint = card.findViewById(R.id.tvMemberAssignHint);

            String mId = m.optString("id", "");
            String name = m.optString("full_name", m.optString("name", "Agency Officer"));
            String email = m.optString("email", "");
            String rank = m.optString("responder_rank", "MEMBER").toUpperCase(Locale.ROOT);
            boolean isHead = "HEAD".equals(rank);

            if (flAvatarBg != null) {
                GradientDrawable circle = new GradientDrawable();
                circle.setShape(GradientDrawable.OVAL);
                circle.setColor(isHead ? agencyConfig.primaryColor : agencyConfig.softSurfaceColor);
                flAvatarBg.setBackground(circle);
            }
            if (ivRoleIcon != null) {
                ivRoleIcon.setImageResource(isHead ? R.drawable.ic_shield : R.drawable.ic_user);
                ivRoleIcon.setColorFilter(isHead ? Color.WHITE : agencyConfig.primaryColor);
            }
            if (tvName != null) tvName.setText(name);
            if (tvRank != null) {
                GradientDrawable pill = new GradientDrawable();
                pill.setCornerRadius(999f);
                pill.setColor(Color.parseColor(isHead ? "#FEF3C7" : "#EFF6FF"));
                tvRank.setBackground(pill);
                tvRank.setText(isHead ? "HEAD" : "MEMBER");
                tvRank.setTextColor(Color.parseColor(isHead ? "#92400E" : "#1D4ED8"));
            }
            if (tvEmail != null) tvEmail.setText(email);
            if (tvHint != null) tvHint.setText("Tap to assign this officer to an active report");

            card.setOnClickListener(v -> showAssignReportPickerForMember(mId, name, email));
            containerAgencyRoster.addView(card);
        }
    }

    private void showAssignReportPickerForMember(String memberId, String memberName, String memberEmail) {
        List<JSONObject> activeReports = agencyConfig.collectVisibleReports(sessionManager, latestRemoteDispatches, false);
        if (activeReports.isEmpty()) {
            Toast.makeText(this, "No active reports currently queued for " + agencyConfig.fullAgencyName + ".", Toast.LENGTH_LONG).show();
            return;
        }

        String[] reportLabels = new String[activeReports.size()];
        for (int i = 0; i < activeReports.size(); i++) {
            JSONObject r = activeReports.get(i);
            String ref = r.optString("incident_reference", r.optString("report_id", "RPT"));
            String type = ResponderAgencyConfig.formatIncidentType(r.optString("incident_type", "ROAD_ACCIDENT"));
            String addr = r.optString("landmark_address", "Valencia City");
            reportLabels[i] = "#" + ref + " • " + type + "\n" + addr;
        }

        new AlertDialog.Builder(this)
                .setTitle("Assign " + memberName + " to Report")
                .setItems(reportLabels, (d, which) -> {
                    JSONObject chosen = activeReports.get(which);
                    String ref = chosen.optString("incident_reference", chosen.optString("report_id", "RPT"));
                    sessionManager.saveMemberAssignment(ref, agencyConfig.agencyCode, memberId, memberName, memberEmail);
                    sessionManager.appendResponderNote(ref, agencyConfig.agencyCode, sessionManager.getUserName(),
                            "Head Account assigned " + memberName + " to handle report #" + ref + ".");

                    String token = sessionManager.getAuthToken();
                    if (token != null && !token.trim().isEmpty() && !token.startsWith("arms_offline_")) {
                        new IncidentRepository().assignMemberToReport(ref, memberId, memberName, memberEmail, token, new ApiClient.ApiCallback() {
                            @Override
                            public void onSuccess(JSONObject response) {
                                Toast.makeText(ResponderMembersActivity.this,
                                        "Assigned " + memberName + " to #" + ref, Toast.LENGTH_LONG).show();
                            }

                            @Override
                            public void onError(int statusCode, String errorMessage) {
                                Toast.makeText(ResponderMembersActivity.this,
                                        "Assigned " + memberName + " locally (" + errorMessage + ")", Toast.LENGTH_LONG).show();
                            }
                        });
                    } else {
                        Toast.makeText(this, "Assigned " + memberName + " to #" + ref, Toast.LENGTH_LONG).show();
                    }
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private String textOf(TextInputEditText et) {
        return et != null && et.getText() != null ? et.getText().toString().trim() : "";
    }
}
