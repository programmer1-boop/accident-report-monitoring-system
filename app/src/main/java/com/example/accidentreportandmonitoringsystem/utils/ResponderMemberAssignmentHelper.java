package com.example.accidentreportandmonitoringsystem.utils;

import android.content.Context;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;
import androidx.appcompat.app.AlertDialog;
import com.example.accidentreportandmonitoringsystem.R;
import com.example.accidentreportandmonitoringsystem.ResponderMembersActivity;
import com.example.accidentreportandmonitoringsystem.data.repository.IncidentRepository;
import com.example.accidentreportandmonitoringsystem.remote.ApiClient;
import com.example.accidentreportandmonitoringsystem.remote.SessionManager;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Reusable UI helper allowing any Agency Head Account (PNP, Red Cross, Fire Station, Medical Center)
 * to assign an agency member to any accident report, online or offline.
 */
public class ResponderMemberAssignmentHelper {

    public interface AssignmentCompleteListener {
        void onAssigned(String memberName, String memberEmail);
    }

    private static JSONObject findAgencyAssignmentObject(JSONObject byAgency, String agencyCode) {
        if (byAgency == null || agencyCode == null) return null;
        String key = agencyCode.trim().toUpperCase(Locale.ROOT);
        JSONObject direct = byAgency.optJSONObject(key);
        if (direct != null) return direct;
        if ("BFP".equals(key) || "FIRE".equals(key)) return byAgency.optJSONObject("FIRE_STATION");
        if ("FIRE_STATION".equals(key)) return byAgency.optJSONObject("BFP");
        if ("MEDICAL_EMS".equals(key) || "HOSPITAL".equals(key)) return byAgency.optJSONObject("MEDICAL_CENTER");
        if ("MEDICAL_CENTER".equals(key)) return byAgency.optJSONObject("MEDICAL_EMS");
        return null;
    }

    public static String extractAssignedMemberName(JSONObject report, SessionManager sm, String agencyCode) {
        if (report != null) {
            JSONObject byAgency = report.optJSONObject("assigned_members_by_agency");
            JSONObject agObj = findAgencyAssignmentObject(byAgency, agencyCode);
            if (agObj != null && !agObj.optString("name", "").trim().isEmpty()) {
                return agObj.optString("name", "").trim();
            }
            if (byAgency == null || byAgency.length() == 0) {
                String direct = report.optString("assigned_member_name", "").trim();
                if (!direct.isEmpty()) return direct;
            }
        }
        if (sm != null && report != null) {
            String ref = report.optString("incident_reference", report.optString("report_id", ""));
            JSONObject local = sm.getMemberAssignment(ref, agencyCode);
            if (local != null) {
                return local.optString("name", "").trim();
            }
        }
        return "";
    }

    public static boolean isAssignedToCurrentMember(JSONObject report, SessionManager sm, String agencyCode) {
        if (report == null || sm == null) return false;
        String ref = report.optString("incident_reference", report.optString("report_id", ""));
        JSONObject local = sm.getMemberAssignment(ref, agencyCode);
        return isAssignedToMemberIdentity(
                report,
                local,
                agencyCode,
                sm.getUserId(),
                sm.getUserEmail(),
                sm.getUserName()
        );
    }

    public static boolean isAssignedToMemberIdentity(
            JSONObject report,
            JSONObject localAssignment,
            String agencyCode,
            String memberId,
            String memberEmail,
            String memberName
    ) {
        if (report == null) return false;

        String assignedId = "";
        String assignedEmail = "";
        String assignedName = "";

        JSONObject byAgency = report.optJSONObject("assigned_members_by_agency");
        JSONObject agObj = findAgencyAssignmentObject(byAgency, agencyCode);
        if (agObj != null) {
            assignedId = agObj.optString("id", "").trim();
            assignedEmail = agObj.optString("email", "").trim();
            assignedName = agObj.optString("name", "").trim();
        } else if (byAgency == null || byAgency.length() == 0) {
            assignedId = report.optString("assigned_member_id", "").trim();
            assignedEmail = report.optString("assigned_member_email", "").trim();
            assignedName = report.optString("assigned_member_name", "").trim();
        }

        if (assignedId.isEmpty() && assignedEmail.isEmpty() && assignedName.isEmpty() && localAssignment != null) {
            assignedId = localAssignment.optString("id", "").trim();
            assignedEmail = localAssignment.optString("email", "").trim();
            assignedName = localAssignment.optString("name", "").trim();
        }

        if (assignedId.isEmpty() && assignedEmail.isEmpty() && assignedName.isEmpty()) {
            return false;
        }

        String myId = memberId != null ? memberId.trim() : "";
        String myEmail = memberEmail != null ? memberEmail.trim() : "";
        String myName = memberName != null ? memberName.trim() : "";

        if (!assignedId.isEmpty() && !myId.isEmpty() && assignedId.equals(myId)) {
            return true;
        }
        if (!assignedEmail.isEmpty() && !myEmail.isEmpty() && assignedEmail.equalsIgnoreCase(myEmail)) {
            return true;
        }
        if (assignedId.isEmpty() && assignedEmail.isEmpty()
                && !assignedName.isEmpty() && !myName.isEmpty()
                && assignedName.equalsIgnoreCase(myName)) {
            return true;
        }
        return false;
    }

    public static void showAssignMemberDialog(
            Context context,
            String reportRef,
            ResponderAgencyConfig agencyConfig,
            AssignmentCompleteListener listener
    ) {
        if (context == null || reportRef == null || reportRef.trim().isEmpty()) return;
        SessionManager sm = new SessionManager(context);
        if (!sm.isAgencyHead()) {
            Toast.makeText(context, "Only an Agency Head Account can assign members to reports.", Toast.LENGTH_SHORT).show();
            return;
        }

        String token = sm.getAuthToken();
        if (token != null && !token.trim().isEmpty() && !token.startsWith("arms_offline_")) {
            new IncidentRepository().getAgencyMembers(token, new ApiClient.ApiCallback() {
                @Override
                public void onSuccess(JSONObject response) {
                    presentPicker(context, sm, reportRef, agencyConfig, response.optJSONArray("members"), listener);
                }

                @Override
                public void onError(int statusCode, String errorMessage) {
                    presentPicker(context, sm, reportRef, agencyConfig, null, listener);
                }
            });
        } else {
            presentPicker(context, sm, reportRef, agencyConfig, null, listener);
        }
    }

    private static void presentPicker(
            Context context,
            SessionManager sm,
            String reportRef,
            ResponderAgencyConfig cfg,
            JSONArray remoteMembers,
            AssignmentCompleteListener listener
    ) {
        List<JSONObject> merged = new ArrayList<>();
        Set<String> seen = new HashSet<>();

        JSONArray[] sources = new JSONArray[]{remoteMembers, sm.getAgencyMembersWithSeeds(cfg.agencyCode)};
        for (JSONArray arr : sources) {
            if (arr == null) continue;
            for (int i = 0; i < arr.length(); i++) {
                JSONObject m = arr.optJSONObject(i);
                if (m == null) continue;
                String email = m.optString("email", "").toLowerCase(Locale.ROOT);
                if (email.isEmpty() || seen.contains(email)) continue;
                seen.add(email);
                merged.add(m);
            }
        }

        if (merged.isEmpty()) {
            new MaterialAlertDialogBuilder(context)
                    .setTitle("No Agency Members Found")
                    .setMessage("Create a member account for " + cfg.fullAgencyName + " first.")
                    .setPositiveButton("Create Member", (d, w) ->
                            context.startActivity(new Intent(context, ResponderMembersActivity.class)))
                    .setNegativeButton("Cancel", null)
                    .show();
            return;
        }

        JSONObject existingAssignment = sm.getMemberAssignment(reportRef, cfg.agencyCode);
        String currentAssignedEmail = existingAssignment != null
                ? existingAssignment.optString("email", "").trim().toLowerCase(Locale.ROOT)
                : "";
        String currentAssignedName = existingAssignment != null
                ? existingAssignment.optString("name", "").trim()
                : "";

        View dialogView = LayoutInflater.from(context).inflate(R.layout.dialog_assign_member, null);
        FrameLayout flBadge = dialogView.findViewById(R.id.flAssignDialogBadge);
        ImageView ivIcon = dialogView.findViewById(R.id.ivAssignDialogIcon);
        TextView tvTitle = dialogView.findViewById(R.id.tvAssignDialogTitle);
        TextView tvSubtitle = dialogView.findViewById(R.id.tvAssignDialogSubtitle);
        View scrollView = dialogView.findViewById(R.id.scrollAssignMembers);
        LinearLayout listContainer = dialogView.findViewById(R.id.containerAssignMembersList);
        MaterialButton btnNewMember = dialogView.findViewById(R.id.btnAssignDialogNewMember);
        MaterialButton btnCancel = dialogView.findViewById(R.id.btnAssignDialogCancel);

        if (flBadge != null) {
            GradientDrawable badgeBg = new GradientDrawable();
            badgeBg.setShape(GradientDrawable.OVAL);
            badgeBg.setColor(cfg.softSurfaceColor);
            flBadge.setBackground(badgeBg);
        }
        if (ivIcon != null) {
            ivIcon.setColorFilter(cfg.primaryColor);
        }
        if (tvTitle != null) {
            tvTitle.setText("Assign Member");
        }
        if (tvSubtitle != null) {
            tvSubtitle.setText("Case #" + reportRef + " • " + cfg.agencyCode + " Roster");
        }
        if (btnNewMember != null) {
            btnNewMember.setTextColor(cfg.primaryColor);
            btnNewMember.setStrokeColor(ColorStateList.valueOf(cfg.softBorderColor));
        }

        AlertDialog dialog = new AlertDialog.Builder(context)
                .setView(dialogView)
                .create();

        if (dialog.getWindow() != null) {
            dialog.getWindow().setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
        }

        float density = context.getResources().getDisplayMetrics().density;
        if (scrollView != null && merged.size() > 4) {
            ViewGroup.LayoutParams svLp = scrollView.getLayoutParams();
            svLp.height = Math.round(310 * density);
            scrollView.setLayoutParams(svLp);
        }
        TypedValue rippleVal = new TypedValue();
        context.getTheme().resolveAttribute(android.R.attr.selectableItemBackground, rippleVal, true);

        for (int i = 0; i < merged.size(); i++) {
            final JSONObject member = merged.get(i);
            final String mId = member.optString("id", "");
            final String mName = member.optString("full_name", member.optString("name", "Officer"));
            final String mRank = member.optString("responder_rank", "MEMBER").toUpperCase(Locale.ROOT);
            final String mEmail = member.optString("email", "");
            final boolean isHeadRank = "HEAD".equalsIgnoreCase(mRank);
            final boolean isCurrentlyAssigned = (!currentAssignedEmail.isEmpty() && currentAssignedEmail.equalsIgnoreCase(mEmail))
                    || (!currentAssignedName.isEmpty() && currentAssignedName.equalsIgnoreCase(mName));

            LinearLayout cardRow = new LinearLayout(context);
            cardRow.setOrientation(LinearLayout.HORIZONTAL);
            cardRow.setGravity(Gravity.CENTER_VERTICAL);
            cardRow.setClickable(true);
            cardRow.setFocusable(true);
            int padH = Math.round(14 * density);
            int padV = Math.round(12 * density);
            cardRow.setPadding(padH, padV, padH, padV);

            GradientDrawable rowBg = new GradientDrawable();
            rowBg.setCornerRadius(14 * density);
            if (isCurrentlyAssigned) {
                rowBg.setColor(Color.parseColor("#F0FDF4"));
                rowBg.setStroke(Math.round(1.5f * density), Color.parseColor("#86EFAC"));
            } else {
                rowBg.setColor(Color.parseColor("#F8FAFC"));
                rowBg.setStroke(Math.round(1f * density), Color.parseColor("#E2E8F0"));
            }
            cardRow.setBackground(rowBg);
            if (rippleVal.resourceId != 0) {
                cardRow.setForeground(context.getDrawable(rippleVal.resourceId));
            }

            LinearLayout.LayoutParams rowLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
            );
            if (i < merged.size() - 1) {
                rowLp.bottomMargin = Math.round(8 * density);
            }
            cardRow.setLayoutParams(rowLp);

            // Initials Avatar Circle
            TextView tvInitials = new TextView(context);
            int avatarSize = Math.round(42 * density);
            LinearLayout.LayoutParams avatarLp = new LinearLayout.LayoutParams(avatarSize, avatarSize);
            tvInitials.setLayoutParams(avatarLp);
            tvInitials.setGravity(Gravity.CENTER);
            tvInitials.setText(extractInitials(mName));
            tvInitials.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
            tvInitials.setTypeface(null, Typeface.BOLD);

            GradientDrawable avatarCircle = new GradientDrawable();
            avatarCircle.setShape(GradientDrawable.OVAL);
            if (isHeadRank) {
                avatarCircle.setColor(cfg.primaryColor);
                tvInitials.setTextColor(Color.WHITE);
            } else {
                avatarCircle.setColor(cfg.softSurfaceColor);
                avatarCircle.setStroke(Math.round(1f * density), cfg.softBorderColor);
                tvInitials.setTextColor(cfg.primaryColor);
            }
            tvInitials.setBackground(avatarCircle);
            cardRow.addView(tvInitials);

            // Middle Text & Badges Column
            LinearLayout midCol = new LinearLayout(context);
            midCol.setOrientation(LinearLayout.VERTICAL);
            LinearLayout.LayoutParams midLp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            midLp.setMarginStart(Math.round(12 * density));
            midLp.setMarginEnd(Math.round(8 * density));
            midCol.setLayoutParams(midLp);

            TextView tvMemberName = new TextView(context);
            tvMemberName.setText(mName);
            tvMemberName.setTextColor(Color.parseColor("#0F172A"));
            tvMemberName.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
            tvMemberName.setTypeface(null, Typeface.BOLD);
            tvMemberName.setMaxLines(2);
            tvMemberName.setEllipsize(TextUtils.TruncateAt.END);
            midCol.addView(tvMemberName);

            LinearLayout pillsRow = new LinearLayout(context);
            pillsRow.setOrientation(LinearLayout.HORIZONTAL);
            pillsRow.setGravity(Gravity.CENTER_VERTICAL);
            LinearLayout.LayoutParams pillsLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
            );
            pillsLp.topMargin = Math.round(4 * density);
            pillsRow.setLayoutParams(pillsLp);

            TextView tvRankBadge = new TextView(context);
            tvRankBadge.setText(isHeadRank ? "HEAD COMMAND" : "FIELD MEMBER");
            tvRankBadge.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10);
            tvRankBadge.setTypeface(null, Typeface.BOLD);
            tvRankBadge.setPadding(
                    Math.round(8 * density),
                    Math.round(2 * density),
                    Math.round(8 * density),
                    Math.round(2 * density)
            );
            GradientDrawable rankPillBg = new GradientDrawable();
            rankPillBg.setCornerRadius(999 * density);
            if (isHeadRank) {
                rankPillBg.setColor(Color.parseColor("#FEF3C7"));
                tvRankBadge.setTextColor(Color.parseColor("#92400E"));
            } else {
                rankPillBg.setColor(cfg.softSurfaceColor);
                tvRankBadge.setTextColor(cfg.primaryColor);
            }
            tvRankBadge.setBackground(rankPillBg);
            pillsRow.addView(tvRankBadge);

            if (isCurrentlyAssigned) {
                TextView tvAssignedBadge = new TextView(context);
                tvAssignedBadge.setText("✓ ASSIGNED");
                tvAssignedBadge.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10);
                tvAssignedBadge.setTypeface(null, Typeface.BOLD);
                tvAssignedBadge.setTextColor(Color.parseColor("#166534"));
                tvAssignedBadge.setPadding(
                        Math.round(8 * density),
                        Math.round(2 * density),
                        Math.round(8 * density),
                        Math.round(2 * density)
                );
                GradientDrawable assignedPillBg = new GradientDrawable();
                assignedPillBg.setCornerRadius(999 * density);
                assignedPillBg.setColor(Color.parseColor("#DCFCE7"));
                tvAssignedBadge.setBackground(assignedPillBg);
                LinearLayout.LayoutParams assignedLp = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.WRAP_CONTENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT
                );
                assignedLp.setMarginStart(Math.round(6 * density));
                tvAssignedBadge.setLayoutParams(assignedLp);
                pillsRow.addView(tvAssignedBadge);
            }

            midCol.addView(pillsRow);

            if (!mEmail.isEmpty()) {
                TextView tvEmail = new TextView(context);
                tvEmail.setText(mEmail);
                tvEmail.setTextColor(Color.parseColor("#64748B"));
                tvEmail.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
                tvEmail.setMaxLines(1);
                tvEmail.setEllipsize(TextUtils.TruncateAt.END);
                LinearLayout.LayoutParams emailLp = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT
                );
                emailLp.topMargin = Math.round(3 * density);
                tvEmail.setLayoutParams(emailLp);
                midCol.addView(tvEmail);
            }

            cardRow.addView(midCol);

            // Right Arrow / Checkmark
            ImageView ivTrailing = new ImageView(context);
            int iconSize = Math.round(20 * density);
            ivTrailing.setLayoutParams(new LinearLayout.LayoutParams(iconSize, iconSize));
            ivTrailing.setImageResource(isCurrentlyAssigned ? R.drawable.ic_responder_check : R.drawable.ic_responder_arrow_right);
            ivTrailing.setColorFilter(Color.parseColor(isCurrentlyAssigned ? "#16A34A" : "#94A3B8"));
            cardRow.addView(ivTrailing);

            cardRow.setOnClickListener(v -> {
                dialog.dismiss();
                performMemberAssignment(context, sm, cfg, reportRef, mId, mName, mEmail, listener);
            });

            if (listContainer != null) {
                listContainer.addView(cardRow);
            }
        }

        if (btnNewMember != null) {
            btnNewMember.setOnClickListener(v -> {
                dialog.dismiss();
                context.startActivity(new Intent(context, ResponderMembersActivity.class));
            });
        }
        if (btnCancel != null) {
            btnCancel.setOnClickListener(v -> dialog.dismiss());
        }

        dialog.show();
    }

    private static void performMemberAssignment(
            Context context,
            SessionManager sm,
            ResponderAgencyConfig cfg,
            String reportRef,
            String mId,
            String mName,
            String mEmail,
            AssignmentCompleteListener listener
    ) {
        sm.saveMemberAssignment(reportRef, cfg.agencyCode, mId, mName, mEmail);
        sm.appendResponderNote(
                reportRef,
                cfg.agencyCode,
                sm.getUserName(),
                "Head Account assigned " + mName + " to handle this report."
        );

        String token = sm.getAuthToken();
        if (token != null && !token.trim().isEmpty() && !token.startsWith("arms_offline_")) {
            new IncidentRepository().assignMemberToReport(reportRef, mId, mName, mEmail, token, new ApiClient.ApiCallback() {
                @Override
                public void onSuccess(JSONObject response) {
                    Toast.makeText(context, "Assigned " + mName + " to #" + reportRef, Toast.LENGTH_SHORT).show();
                    if (listener != null) listener.onAssigned(mName, mEmail);
                }

                @Override
                public void onError(int statusCode, String errorMessage) {
                    Toast.makeText(context, "Assigned " + mName + " locally (" + errorMessage + ")", Toast.LENGTH_SHORT).show();
                    if (listener != null) listener.onAssigned(mName, mEmail);
                }
            });
        } else {
            Toast.makeText(context, "Assigned " + mName + " to #" + reportRef, Toast.LENGTH_SHORT).show();
            if (listener != null) listener.onAssigned(mName, mEmail);
        }
    }

    private static String extractInitials(String name) {
        if (name == null || name.trim().isEmpty()) return "OF";
        String cleaned = name.replaceAll("\\(.*?\\)", "").trim();
        String[] parts = cleaned.split("\\s+");
        if (parts.length >= 2) {
            char first = parts[0].charAt(0);
            char last = parts[parts.length - 1].charAt(0);
            return ("" + first + last).toUpperCase(Locale.ROOT);
        }
        return cleaned.substring(0, Math.min(2, cleaned.length())).toUpperCase(Locale.ROOT);
    }
}
