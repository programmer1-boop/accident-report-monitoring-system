package com.example.accidentreportandmonitoringsystem;

import android.content.Intent;
import android.content.res.ColorStateList;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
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
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import com.example.accidentreportandmonitoringsystem.data.repository.IncidentRepository;
import com.example.accidentreportandmonitoringsystem.notifications.ArmsNotificationHelper;
import com.example.accidentreportandmonitoringsystem.remote.ApiClient;
import com.example.accidentreportandmonitoringsystem.remote.SessionManager;
import com.example.accidentreportandmonitoringsystem.remote.ValenciaGlobalIncidentStore;
import com.example.accidentreportandmonitoringsystem.utils.ResponderAgencyConfig;
import com.example.accidentreportandmonitoringsystem.utils.ResponderMemberAssignmentHelper;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.checkbox.MaterialCheckBox;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;
import org.json.JSONArray;
import org.json.JSONObject;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

public class ResponderStatusUpdateActivity extends AppCompatActivity {

    private SessionManager sessionManager;
    private ResponderAgencyConfig agencyConfig;
    private String incidentRef;
    private String currentStatus = "DISPATCHED";
    private Bitmap decodedEvidenceBitmap = null;

    private TextView tvCurrentStatus;
    private TextView stepDot1, stepDot2, stepDot3, stepDot4, stepDot5;
    private View stepLine1, stepLine2, stepLine3, stepLine4;
    private MaterialButton btnSmartNextStep, btnAccept, btnEnRoute, btnOnScene, btnResolve;
    private MaterialCheckBox cb1, cb2, cb3, cb4;
    private TextInputEditText etResponderNotes;
    private LinearLayout containerSavedNotes;
    private androidx.activity.result.ActivityResultLauncher<Intent> resolutionPhotoLauncher;
    private java.io.File resolutionPhotoFile;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_responder_status_update);

        sessionManager = new SessionManager(this);
        agencyConfig = ResponderAgencyConfig.resolve(this);

        incidentRef = getIntent().getStringExtra("incident_ref");
        String type = getIntent().getStringExtra("incident_type");
        String address = getIntent().getStringExtra("address");
        String description = getIntent().getStringExtra("description");
        String createdAt = getIntent().getStringExtra("created_at");
        String reporterName = getIntent().getStringExtra("reporter_name");
        String referredFrom = getIntent().getStringExtra("referred_from");
        String status = getIntent().getStringExtra("status");
        if (status != null && !status.trim().isEmpty()) {
            currentStatus = status.trim().toUpperCase(Locale.ROOT);
        }
        double lat = getIntent().getDoubleExtra("incident_lat", 7.9064);
        double lng = getIntent().getDoubleExtra("incident_lng", 125.0942);

        setupResolutionPhotoCapture(lat, lng, address);
        int vehicles = getIntent().getIntExtra("number_of_vehicles", 1);
        int people = getIntent().getIntExtra("number_of_people", 1);
        int injured = getIntent().getIntExtra("number_of_injured", 0);

        // Hydrate any missing fields from global/local incident store
        JSONObject stored = findStoredIncident(incidentRef);
        if (stored != null) {
            if (description == null || description.trim().isEmpty()) {
                description = stored.optString("description", "");
            }
            if (createdAt == null || createdAt.trim().isEmpty()) {
                createdAt = stored.optString("created_at", "Just now");
            }
            if (referredFrom == null || referredFrom.trim().isEmpty()) {
                referredFrom = stored.optString("referred_from", "");
            }
            String storedStatus = stored.optString("current_status", "");
            if (!storedStatus.isEmpty()) {
                currentStatus = storedStatus.toUpperCase(Locale.ROOT);
            }
            if (!getIntent().hasExtra("number_of_vehicles")) {
                vehicles = ResponderAgencyConfig.extractVehiclesCount(stored);
            }
            if (!getIntent().hasExtra("number_of_people")) {
                people = ResponderAgencyConfig.extractPeopleCount(stored);
            }
            if (!getIntent().hasExtra("number_of_injured")) {
                injured = ResponderAgencyConfig.extractInjuredCount(stored);
            }
        }

        // Top Bar Chrome
        View topBar = findViewById(R.id.layoutDetailTopBar);
        if (topBar != null) topBar.setBackgroundColor(agencyConfig.primaryColor);

        ImageButton ibBack = findViewById(R.id.ibBack);
        if (ibBack != null) ibBack.setOnClickListener(v -> finish());

        TextView tvHeaderTitle = findViewById(R.id.tvDetailHeaderTitle);
        TextView tvHeaderSub = findViewById(R.id.tvDetailHeaderSub);
        tvCurrentStatus = findViewById(R.id.tvResponderCurrentStatus);
        if (tvHeaderTitle != null) tvHeaderTitle.setText(agencyConfig.detailScreenTitle);
        if (tvHeaderSub != null) {
            tvHeaderSub.setText("#" + (incidentRef != null ? incidentRef : "ARMS-VAL") + " • " + agencyConfig.agencyCode);
        }

        // Stepper views
        stepDot1 = findViewById(R.id.stepDot1);
        stepDot2 = findViewById(R.id.stepDot2);
        stepDot3 = findViewById(R.id.stepDot3);
        stepDot4 = findViewById(R.id.stepDot4);
        stepDot5 = findViewById(R.id.stepDot5);
        stepLine1 = findViewById(R.id.stepLine1);
        stepLine2 = findViewById(R.id.stepLine2);
        stepLine3 = findViewById(R.id.stepLine3);
        stepLine4 = findViewById(R.id.stepLine4);

        // Incident Details
        TextView tvType = findViewById(R.id.tvResponderIncidentType);
        TextView tvRef = findViewById(R.id.tvResponderIncidentRef);
        TextView tvLoc = findViewById(R.id.tvResponderIncidentLocation);
        TextView tvCoords = findViewById(R.id.tvResponderIncidentCoords);
        TextView tvDesc = findViewById(R.id.tvDetailDescription);
        TextView tvReferralBanner = findViewById(R.id.tvDetailReferralBanner);
        TextView tvVehicles = findViewById(R.id.tvDetailVehicles);
        TextView tvPeople = findViewById(R.id.tvDetailPeople);
        TextView tvInjured = findViewById(R.id.tvDetailInjured);
        View layoutInjuredBox = findViewById(R.id.layoutDetailInjuredBox);

        if (tvType != null) tvType.setText(ResponderAgencyConfig.formatIncidentType(type));
        if (tvRef != null) {
            String repBy = (reporterName != null && !reporterName.trim().isEmpty()) ? reporterName : "Valencia Citizen";
            String timeStr = (createdAt != null && !createdAt.trim().isEmpty()) ? createdAt : "Just now";
            tvRef.setText("Ref: #" + (incidentRef != null ? incidentRef : "ARMS-VAL") + " • " + timeStr + " • " + repBy);
        }
        if (tvLoc != null) {
            tvLoc.setText(address != null && !address.trim().isEmpty() ? address : "Valencia City, Bukidnon, Philippines");
        }
        if (tvCoords != null) {
            tvCoords.setText(String.format(Locale.US, "GPS: %.5f, %.5f", lat, lng));
        }
        if (tvVehicles != null) tvVehicles.setText(String.valueOf(vehicles));
        if (tvPeople != null) tvPeople.setText(String.valueOf(people));
        if (tvInjured != null) {
            tvInjured.setText(String.valueOf(injured));
            tvInjured.setTextColor(Color.parseColor(injured > 0 ? "#B91C1C" : "#142B4A"));
        }
        if (layoutInjuredBox != null) {
            layoutInjuredBox.setBackgroundColor(Color.parseColor(injured > 0 ? "#FEE2E2" : "#F8FAFC"));
        }
        if (tvDesc != null && description != null && !description.trim().isEmpty()) {
            tvDesc.setText(description);
            tvDesc.setVisibility(View.VISIBLE);
        }
        if (tvReferralBanner != null && ((referredFrom != null && !referredFrom.isEmpty()) || "REFERRED".equalsIgnoreCase(currentStatus))) {
            tvReferralBanner.setVisibility(View.VISIBLE);
            tvReferralBanner.setText("Hospital Referral: " + (referredFrom != null && !referredFrom.isEmpty() ? referredFrom : "Red Cross") + " → Valencia Medical Center");
        }

        // Map Navigation & Call Reporter Buttons
        MaterialButton btnOpenMap = findViewById(R.id.btnOpenIncidentMap);
        if (btnOpenMap != null) {
            btnOpenMap.setBackgroundTintList(ColorStateList.valueOf(agencyConfig.accentColor));
            btnOpenMap.setOnClickListener(v -> {
                Intent intent = new Intent(this, IncidentLocationActivity.class);
                intent.putExtra("is_dispatcher_map", true);
                intent.putExtra("auto_start_navigation", true);
                intent.putExtra("incident_lat", lat);
                intent.putExtra("incident_lng", lng);
                intent.putExtra("station_lat", agencyConfig.stationLat);
                intent.putExtra("station_lng", agencyConfig.stationLng);
                intent.putExtra("incident_ref", incidentRef);
                intent.putExtra("incident_type", type);
                intent.putExtra("address", address);
                startActivity(intent);
            });
        }

        MaterialButton btnCallReporter = findViewById(R.id.btnCallCitizenReporter);
        if (btnCallReporter != null) {
            String rawPhone = getIntent().getStringExtra("reporter_phone");
            if ((rawPhone == null || rawPhone.trim().isEmpty()) && stored != null) {
                rawPhone = stored.optString("reporter_phone", "");
            }
            final String dialPhone = (rawPhone != null && !rawPhone.trim().isEmpty()) ? rawPhone.trim() : "09123456789";
            btnCallReporter.setOnClickListener(v -> {
                try {
                    startActivity(new Intent(Intent.ACTION_DIAL, Uri.parse("tel:" + dialPhone)));
                } catch (Exception ignored) {}
            });
        }

        bindMediaEvidence();
        setupMemberAssignmentPanel(stored);
        setupAgencySpecificPanels();
        setupStatusProgressionButtons();
        setupChecklistAndNotes();
        setupDeclineCard();

        updateLifecycleVisuals();
    }

    private void setupMemberAssignmentPanel(JSONObject stored) {
        TextView tvRankPill = findViewById(R.id.tvDetailAccountRankPill);
        TextView tvAssignedMember = findViewById(R.id.tvDetailAssignedMember);
        View layoutActions = findViewById(R.id.layoutHeadAssignActions);
        MaterialButton btnAssign = findViewById(R.id.btnDetailAssignMember);
        MaterialButton btnRoster = findViewById(R.id.btnDetailManageRoster);

        boolean isHead = sessionManager.isAgencyHead();
        if (tvRankPill != null) {
            tvRankPill.setText(isHead ? "HEAD ACCOUNT" : "MEMBER ACCOUNT");
            tvRankPill.setBackgroundTintList(ColorStateList.valueOf(agencyConfig.softSurfaceColor));
            tvRankPill.setTextColor(agencyConfig.primaryColor);
        }

        refreshAssignedMemberLabel(tvAssignedMember, stored);

        if (layoutActions != null) {
            layoutActions.setVisibility(isHead ? View.VISIBLE : View.GONE);
        }
        if (btnAssign != null && isHead) {
            btnAssign.setBackgroundTintList(ColorStateList.valueOf(agencyConfig.primaryColor));
            btnAssign.setOnClickListener(v -> {
                String refKey = incidentRef != null ? incidentRef : "ARMS-VAL";
                ResponderMemberAssignmentHelper.showAssignMemberDialog(
                        this,
                        refKey,
                        agencyConfig,
                        (mName, mEmail) -> {
                            refreshAssignedMemberLabel(tvAssignedMember, findStoredIncident(incidentRef));
                            renderSavedNotes();
                        }
                );
            });
        }
        if (btnRoster != null && isHead) {
            btnRoster.setTextColor(agencyConfig.primaryColor);
            btnRoster.setStrokeColor(ColorStateList.valueOf(agencyConfig.softBorderColor));
            btnRoster.setOnClickListener(v -> startActivity(new Intent(this, ResponderMembersActivity.class)));
        }
    }

    private void refreshAssignedMemberLabel(TextView tvAssignedMember, JSONObject stored) {
        if (tvAssignedMember == null) return;
        JSONObject probe = stored != null ? stored : new JSONObject();
        try {
            if (!probe.has("incident_reference") && incidentRef != null) {
                probe.put("incident_reference", incidentRef);
            }
        } catch (Exception ignored) {}
        String memberName = ResponderMemberAssignmentHelper.extractAssignedMemberName(probe, sessionManager, agencyConfig.agencyCode);
        if (!memberName.isEmpty()) {
            boolean isMe = memberName.equalsIgnoreCase(sessionManager.getUserName());
            tvAssignedMember.setText(isMe ? "★ Assigned to You: " + memberName : "Assigned Member: " + memberName);
            tvAssignedMember.setBackgroundColor(Color.parseColor(isMe ? "#DCFCE7" : "#EFF6FF"));
            tvAssignedMember.setTextColor(Color.parseColor(isMe ? "#166534" : "#1E3A8A"));
        } else {
            tvAssignedMember.setText(sessionManager.isAgencyHead()
                    ? "No field member assigned yet — tap Assign Member below"
                    : "Assigned Member: Unassigned (awaiting Head Account assignment)");
            tvAssignedMember.setBackgroundColor(Color.parseColor("#F8FAFC"));
            tvAssignedMember.setTextColor(Color.parseColor("#475569"));
        }
    }

    private JSONObject findStoredIncident(String ref) {
        if (ref == null || ref.trim().isEmpty()) return null;
        JSONArray[] sources = new JSONArray[]{
                ValenciaGlobalIncidentStore.getReports(),
                sessionManager.getLocalReports(),
                ValenciaGlobalIncidentStore.getResolvedHistory(),
                sessionManager.getResolvedHistory()
        };
        for (JSONArray arr : sources) {
            if (arr == null) continue;
            for (int i = 0; i < arr.length(); i++) {
                JSONObject obj = arr.optJSONObject(i);
                if (obj != null && ref.equals(obj.optString("incident_reference", ""))) {
                    return obj;
                }
            }
        }
        return null;
    }

    private void setupAgencySpecificPanels() {
        // PNP Incident Verification Card (MD Section 6)
        View cardPnpVerify = findViewById(R.id.cardPnpVerification);
        if (cardPnpVerify != null) {
            if (agencyConfig.agencyType == ResponderAgencyConfig.AgencyType.PNP) {
                cardPnpVerify.setVisibility(View.VISIBLE);
                MaterialButton btnVerify = findViewById(R.id.btnPnpVerifyIncident);
                MaterialButton btnReject = findViewById(R.id.btnPnpRejectIncident);

                if (btnVerify != null) {
                    btnVerify.setOnClickListener(v -> {
                        String noteMsg = "Incident officially VERIFIED by PNP Valencia Station.";
                        sessionManager.appendResponderNote(incidentRef, "PNP", sessionManager.getUserName(), noteMsg);
                        renderSavedNotes();
                        applyStatus("VERIFIED", false);
                        syncPnpVerifyToBackend(true, noteMsg);
                    });
                }
                if (btnReject != null) {
                    btnReject.setOnClickListener(v -> new MaterialAlertDialogBuilder(this)
                            .setTitle("Reject Incident Report")
                            .setMessage("Mark report #" + incidentRef + " as REJECTED (invalid or unverified)?")
                            .setPositiveButton("Reject Report", (d, w) -> {
                                String noteMsg = "Incident marked REJECTED after PNP verification check.";
                                sessionManager.appendResponderNote(incidentRef, "PNP", sessionManager.getUserName(), noteMsg);
                                applyStatus("REJECTED", false);
                                syncPnpVerifyToBackend(false, noteMsg);
                                finish();
                            })
                            .setNegativeButton("Cancel", null)
                            .show());
                }
            } else {
                cardPnpVerify.setVisibility(View.GONE);
            }
        }

        // Philippine Red Cross Hospital Referral Card (MD Section 7)
        View cardReferral = findViewById(R.id.cardHospitalReferral);
        if (cardReferral != null) {
            boolean canRefer = agencyConfig.agencyType == ResponderAgencyConfig.AgencyType.RED_CROSS;
            cardReferral.setVisibility(canRefer ? View.VISIBLE : View.GONE);

            MaterialButton btnRefer = findViewById(R.id.btnReferMedicalCenter);
            if (btnRefer != null && canRefer) {
                btnRefer.setOnClickListener(v -> {
                    String noteText = etResponderNotes != null && etResponderNotes.getText() != null
                            ? etResponderNotes.getText().toString().trim() : "";
                    String finalReferralNote = noteText.isEmpty()
                            ? "Severe casualty referred to Valencia Medical Center for immediate ER intake."
                            : "Referred to Valencia Medical Center: " + noteText;

                    new MaterialAlertDialogBuilder(this)
                            .setTitle("Refer to Valencia Medical Center")
                            .setMessage("Transfer and alert Valencia Medical Center for incoming patient intake?\n\nNote: " + finalReferralNote)
                            .setPositiveButton("Confirm Referral", (d, w) -> {
                                if (incidentRef != null) {
                                    sessionManager.appendResponderNote(incidentRef, agencyConfig.agencyCode, sessionManager.getUserName(), finalReferralNote);
                                    sessionManager.referIncidentToMedicalCenter(incidentRef, agencyConfig.fullAgencyName, finalReferralNote);
                                }
                                currentStatus = "REFERRED";
                                updateLifecycleVisuals();
                                renderSavedNotes();
                                postLocalAlert("Case #" + incidentRef + " Referred", "Referred to Valencia Medical Center by " + agencyConfig.fullAgencyName);
                                syncResponseOrNoteToBackend("REFERRED", finalReferralNote, null);
                                Toast.makeText(this, "Referred to Valencia Medical Center!", Toast.LENGTH_LONG).show();
                            })
                            .setNegativeButton("Cancel", null)
                            .show();
                });
            }
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (incidentRef != null) {
            JSONObject refreshed = findStoredIncident(incidentRef);
            if (refreshed != null) {
                String latest = refreshed.optString("current_status", "");
                if (!latest.isEmpty()) {
                    currentStatus = latest.toUpperCase(Locale.ROOT);
                    updateLifecycleVisuals();
                }
            }
        }
    }

    private void setupStatusProgressionButtons() {
        btnSmartNextStep = findViewById(R.id.btnSmartNextStep);
        btnAccept = findViewById(R.id.btnStatusAccept);
        btnEnRoute = findViewById(R.id.btnStatusEnRoute);
        btnOnScene = findViewById(R.id.btnStatusOnScene);
        btnResolve = findViewById(R.id.btnStatusResolve);

        if (btnSmartNextStep != null) {
            btnSmartNextStep.setOnClickListener(v -> triggerNextSmartLifecycleStep());
        }

        if (btnAccept != null) {
            btnAccept.setText(agencyConfig.step1Label);
            btnAccept.setOnClickListener(v -> applyStatus("ACCEPTED", true));
        }
        if (btnEnRoute != null) {
            btnEnRoute.setText(agencyConfig.step2Label);
            btnEnRoute.setOnClickListener(v -> applyStatus("RESPONDING", true));
        }
        if (btnOnScene != null) {
            btnOnScene.setText(agencyConfig.step3Label);
            btnOnScene.setOnClickListener(v -> applyStatus("ON_SCENE", true));
        }
        if (btnResolve != null) {
            btnResolve.setText(agencyConfig.step4Label);
            btnResolve.setOnClickListener(v -> completeAndResolveCase());
        }
    }

    private void triggerNextSmartLifecycleStep() {
        String s = ResponderAgencyConfig.normalizeStatus(currentStatus);
        if ("RESOLVED".equals(s) || "COMPLETED".equals(s) || "REFERRED".equals(s)) {
            Toast.makeText(this, "This case is already completed.", Toast.LENGTH_SHORT).show();
            return;
        }
        if ("ON_SCENE".equals(s)) {
            completeAndResolveCase();
        } else if ("RESPONDING".equals(s) || "EN_ROUTE".equals(s) || "IN_PROGRESS".equals(s)) {
            applyStatus("ON_SCENE", true);
        } else if ("ACCEPTED".equals(s)) {
            applyStatus("RESPONDING", true);
        } else {
            applyStatus("ACCEPTED", true);
        }
    }

    private void completeAndResolveCase() {
        String pendingNote = etResponderNotes != null && etResponderNotes.getText() != null
                ? etResponderNotes.getText().toString().trim() : "";
        if (!pendingNote.isEmpty() && incidentRef != null) {
            sessionManager.appendResponderNote(incidentRef, agencyConfig.agencyCode, sessionManager.getUserName(), pendingNote);
            etResponderNotes.setText("");
        }
        if (incidentRef != null) {
            sessionManager.markIncidentResolved(incidentRef);
        }
        applyStatus("COMPLETED", true);
        finish();
    }

    private void setupChecklistAndNotes() {
        TextView tvChecklistTitle = findViewById(R.id.tvChecklistTitle);
        TextView tvNotesTitle = findViewById(R.id.tvNotesSectionTitle);
        TextInputLayout tilFieldNotes = findViewById(R.id.tilFieldNotes);
        etResponderNotes = findViewById(R.id.etResponderNotes);
        MaterialButton btnSaveNote = findViewById(R.id.btnSaveResponderNote);
        containerSavedNotes = findViewById(R.id.containerSavedNotes);
        LinearLayout containerQuickChips = findViewById(R.id.containerQuickNoteChips);

        cb1 = findViewById(R.id.cbAgencyTask1);
        cb2 = findViewById(R.id.cbAgencyTask2);
        cb3 = findViewById(R.id.cbAgencyTask3);
        cb4 = findViewById(R.id.cbAgencyTask4);

        if (tvChecklistTitle != null) tvChecklistTitle.setText(agencyConfig.agencyCode + " Operational Checklist");
        if (tvNotesTitle != null) tvNotesTitle.setText(agencyConfig.notesSectionTitle);
        if (tilFieldNotes != null) tilFieldNotes.setHint(agencyConfig.notesHint);
        if (btnSaveNote != null) btnSaveNote.setBackgroundTintList(ColorStateList.valueOf(agencyConfig.primaryColor));

        if (containerQuickChips != null) {
            containerQuickChips.removeAllViews();
            String[] quickTemplates = resolveAgencyQuickNotes();
            float density = getResources().getDisplayMetrics().density;
            for (String tpl : quickTemplates) {
                TextView chip = new TextView(this);
                chip.setText("+ " + tpl);
                chip.setTextSize(11f);
                chip.setTextColor(agencyConfig.primaryColor);
                chip.setPadding((int) (12 * density), (int) (6 * density), (int) (12 * density), (int) (6 * density));
                GradientDrawable bg = new GradientDrawable();
                bg.setCornerRadius(999f);
                bg.setColor(agencyConfig.softSurfaceColor);
                bg.setStroke((int) density, agencyConfig.softBorderColor);
                chip.setBackground(bg);
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.WRAP_CONTENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                );
                lp.setMarginEnd((int) (6 * density));
                chip.setLayoutParams(lp);
                chip.setOnClickListener(v -> {
                    sessionManager.appendResponderNote(incidentRef, agencyConfig.agencyCode, sessionManager.getUserName(), tpl);
                    renderSavedNotes();
                    syncResponseOrNoteToBackend(null, tpl, null);
                    Toast.makeText(this, "✓ Quick note logged: " + tpl, Toast.LENGTH_SHORT).show();
                });
                containerQuickChips.addView(chip);
            }
        }

        MaterialCheckBox[] boxes = new MaterialCheckBox[]{cb1, cb2, cb3, cb4};
        JSONObject savedChecks = sessionManager.getResponderChecklist(incidentRef, agencyConfig.agencyCode);
        for (int i = 0; i < boxes.length; i++) {
            if (boxes[i] != null && i < agencyConfig.checklistItems.length) {
                boxes[i].setText(agencyConfig.checklistItems[i]);
                boxes[i].setChecked(savedChecks.optBoolean("c" + (i + 1), false));
                boxes[i].setButtonTintList(ColorStateList.valueOf(agencyConfig.primaryColor));
                boxes[i].setOnCheckedChangeListener((buttonView, isChecked) -> persistChecklist());
            }
        }

        if (btnSaveNote != null) {
            btnSaveNote.setOnClickListener(v -> {
                String text = etResponderNotes != null && etResponderNotes.getText() != null
                        ? etResponderNotes.getText().toString().trim() : "";
                if (text.isEmpty()) {
                    Toast.makeText(this, "Please enter a field or case note first.", Toast.LENGTH_SHORT).show();
                    return;
                }
                sessionManager.appendResponderNote(incidentRef, agencyConfig.agencyCode, sessionManager.getUserName(), text);
                if (etResponderNotes != null) etResponderNotes.setText("");
                renderSavedNotes();
                syncResponseOrNoteToBackend(null, text, null);
                Toast.makeText(this, "Note appended & synced to case log.", Toast.LENGTH_SHORT).show();
            });
        }

        renderSavedNotes();
    }

    private String[] resolveAgencyQuickNotes() {
        String code = agencyConfig != null && agencyConfig.agencyCode != null ? agencyConfig.agencyCode : "";
        if ("PNP".equalsIgnoreCase(code)) {
            return new String[]{
                    "Perimeter & traffic secured",
                    "Witness & driver details logged",
                    "Roadway cleared for traffic",
                    "Blotter report filed"
            };
        } else if ("BFP".equalsIgnoreCase(code)) {
            return new String[]{
                    "Fuel / fire hazard contained",
                    "Vehicle extraction completed",
                    "Debris cleared from highway",
                    "Turned over to PNP traffic"
            };
        } else if (code.toUpperCase(Locale.ROOT).contains("MED")) {
            return new String[]{
                    "ER trauma bay prepared",
                    "Patient admitted & triaged",
                    "Vitals stabilized by ER team",
                    "Treatment completed"
            };
        }
        return new String[]{
                "First aid & bleeding control done",
                "Patient vitals stabilized",
                "En route to Valencia Medical Center",
                "Minor injury treated on scene"
        };
    }

    private void persistChecklist() {
        sessionManager.saveResponderChecklist(
                incidentRef,
                agencyConfig.agencyCode,
                cb1 != null && cb1.isChecked(),
                cb2 != null && cb2.isChecked(),
                cb3 != null && cb3.isChecked(),
                cb4 != null && cb4.isChecked()
        );
    }

    private void renderSavedNotes() {
        if (containerSavedNotes == null) return;
        containerSavedNotes.removeAllViews();

        JSONArray mergedNotes = new JSONArray();
        java.util.Set<String> seenNotes = new java.util.HashSet<>();

        JSONArray localNotes = sessionManager.getResponderNotes(incidentRef);
        if (localNotes != null) {
            for (int i = 0; i < localNotes.length(); i++) {
                JSONObject n = localNotes.optJSONObject(i);
                if (n == null) continue;
                String key = n.optString("author", "") + "|" + n.optString("note", "").trim();
                if (!seenNotes.contains(key)) {
                    seenNotes.add(key);
                    mergedNotes.put(n);
                }
            }
        }

        String remoteNotesStr = getIntent().getStringExtra("remote_notes_json");
        if (remoteNotesStr != null && !remoteNotesStr.trim().isEmpty()) {
            try {
                JSONArray remoteArr = new JSONArray(remoteNotesStr);
                for (int i = 0; i < remoteArr.length(); i++) {
                    JSONObject n = remoteArr.optJSONObject(i);
                    if (n == null) continue;
                    String key = n.optString("author", "") + "|" + n.optString("note", "").trim();
                    if (!seenNotes.contains(key)) {
                        seenNotes.add(key);
                        mergedNotes.put(n);
                    }
                }
            } catch (Exception ignored) {}
        }

        JSONObject stored = findStoredIncident(incidentRef);
        if (stored != null) {
            JSONArray storedNotes = stored.optJSONArray("notes");
            if (storedNotes != null) {
                for (int i = 0; i < storedNotes.length(); i++) {
                    JSONObject n = storedNotes.optJSONObject(i);
                    if (n == null) continue;
                    String key = n.optString("author", "") + "|" + n.optString("note", "").trim();
                    if (!seenNotes.contains(key)) {
                        seenNotes.add(key);
                        mergedNotes.put(n);
                    }
                }
            }
        }

        if (mergedNotes.length() == 0) {
            TextView tvNone = new TextView(this);
            tvNone.setText("No field notes recorded yet for this case.");
            tvNone.setTextColor(Color.parseColor("#94A3B8"));
            tvNone.setTextSize(12f);
            containerSavedNotes.addView(tvNone);
            return;
        }

        float d = getResources().getDisplayMetrics().density;
        for (int i = 0; i < mergedNotes.length(); i++) {
            JSONObject entry = mergedNotes.optJSONObject(i);
            if (entry == null) continue;

            LinearLayout noteBox = new LinearLayout(this);
            noteBox.setOrientation(LinearLayout.VERTICAL);
            noteBox.setPadding((int) (12 * d), (int) (10 * d), (int) (12 * d), (int) (10 * d));
            GradientDrawable bg = new GradientDrawable();
            bg.setCornerRadius(12 * d);
            bg.setColor(Color.parseColor("#F8FAFC"));
            bg.setStroke((int) d, Color.parseColor("#E2E8F0"));
            noteBox.setBackground(bg);

            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
            );
            lp.bottomMargin = (int) (8 * d);
            noteBox.setLayoutParams(lp);

            TextView tvMeta = new TextView(this);
            tvMeta.setText(entry.optString("agency", agencyConfig.agencyCode) + " • "
                    + entry.optString("author", "Officer") + " • "
                    + entry.optString("timestamp", "Just now"));
            tvMeta.setTextColor(agencyConfig.primaryColor);
            tvMeta.setTextSize(11f);
            tvMeta.setTypeface(tvMeta.getTypeface(), android.graphics.Typeface.BOLD);

            TextView tvBody = new TextView(this);
            tvBody.setText(entry.optString("note", ""));
            tvBody.setTextColor(Color.parseColor("#1E293B"));
            tvBody.setTextSize(13f);
            tvBody.setPadding(0, (int) (4 * d), 0, 0);

            noteBox.addView(tvMeta);
            noteBox.addView(tvBody);
            containerSavedNotes.addView(noteBox);
        }
    }

    private void setupDeclineCard() {
        MaterialButton btnDecline = findViewById(R.id.btnStatusDecline);
        TextInputEditText etDeclineReason = findViewById(R.id.etDeclineReason);

        if (btnDecline != null) {
            btnDecline.setOnClickListener(v -> {
                String reason = etDeclineReason != null && etDeclineReason.getText() != null
                        ? etDeclineReason.getText().toString().trim() : "";
                if (reason.isEmpty()) {
                    Toast.makeText(this, "Please enter a decline reason.", Toast.LENGTH_SHORT).show();
                    return;
                }
                sessionManager.appendResponderNote(incidentRef, agencyConfig.agencyCode, sessionManager.getUserName(),
                        "Assignment declined: " + reason);
                applyStatus("DECLINED", true, reason);
                finish();
            });
        }
    }

    private void updateLifecycleVisuals() {
        ResponderAgencyConfig.styleStatusPill(tvCurrentStatus, currentStatus);

        int stage = 1; // 1=Pending, 2=Accepted, 3=Responding, 4=On Scene, 5=Completed/Referred
        String s = ResponderAgencyConfig.normalizeStatus(currentStatus);
        if ("RESOLVED".equals(s) || "COMPLETED".equals(s) || "REFERRED".equals(s)) {
            stage = 5;
        } else if ("ON_SCENE".equals(s)) {
            stage = 4;
        } else if ("RESPONDING".equals(s) || "EN_ROUTE".equals(s) || "IN_PROGRESS".equals(s)) {
            stage = 3;
        } else if ("ACCEPTED".equals(s)) {
            stage = 2;
        }

        int doneColor = Color.parseColor("#16865C");
        int activeColor = agencyConfig.primaryColor;
        int idleBg = Color.parseColor("#E2E8F0");
        int idleText = Color.parseColor("#64748B");

        TextView[] dots = new TextView[]{stepDot1, stepDot2, stepDot3, stepDot4, stepDot5};
        View[] lines = new View[]{stepLine1, stepLine2, stepLine3, stepLine4};

        for (int i = 0; i < dots.length; i++) {
            TextView dot = dots[i];
            if (dot == null) continue;
            int idx = i + 1;
            GradientDrawable circle = new GradientDrawable();
            circle.setShape(GradientDrawable.OVAL);
            if (idx < stage || (stage == 5 && idx == 5)) {
                circle.setColor(doneColor);
                dot.setText("✓");
                dot.setTextColor(Color.WHITE);
            } else if (idx == stage) {
                circle.setColor(activeColor);
                dot.setText(String.valueOf(idx));
                dot.setTextColor(Color.WHITE);
            } else {
                circle.setColor(idleBg);
                dot.setText(String.valueOf(idx));
                dot.setTextColor(idleText);
            }
            dot.setBackground(circle);
        }

        for (int i = 0; i < lines.length; i++) {
            if (lines[i] != null) {
                lines[i].setBackgroundColor((i + 1) < stage ? doneColor : idleBg);
            }
        }

        if (btnSmartNextStep != null) {
            if (stage == 1) {
                btnSmartNextStep.setEnabled(true);
                btnSmartNextStep.setText("⚡ Next Action: " + agencyConfig.step1Label);
                btnSmartNextStep.setBackgroundTintList(ColorStateList.valueOf(agencyConfig.primaryColor));
            } else if (stage == 2) {
                btnSmartNextStep.setEnabled(true);
                btnSmartNextStep.setText("⚡ Next Action: " + agencyConfig.step2Label);
                btnSmartNextStep.setBackgroundTintList(ColorStateList.valueOf(Color.parseColor("#1D4ED8")));
            } else if (stage == 3) {
                btnSmartNextStep.setEnabled(true);
                btnSmartNextStep.setText("⚡ Next Action: " + agencyConfig.step3Label);
                btnSmartNextStep.setBackgroundTintList(ColorStateList.valueOf(Color.parseColor("#DC2626")));
            } else if (stage == 4) {
                btnSmartNextStep.setEnabled(true);
                btnSmartNextStep.setText("✓ Final Step: " + agencyConfig.step4Label);
                btnSmartNextStep.setBackgroundTintList(ColorStateList.valueOf(doneColor));
            } else {
                btnSmartNextStep.setEnabled(false);
                btnSmartNextStep.setText("✓ Response Completed");
                btnSmartNextStep.setBackgroundTintList(ColorStateList.valueOf(doneColor));
            }
        }

        // Style step action buttons to highlight next action vs completed steps
        styleStepButton(btnAccept, agencyConfig.step1Label, stage >= 2, stage == 1, agencyConfig.primaryColor);
        styleStepButton(btnEnRoute, agencyConfig.step2Label, stage >= 3, stage == 2, agencyConfig.primaryColor);
        styleStepButton(btnOnScene, agencyConfig.step3Label, stage >= 4, stage == 3, agencyConfig.primaryColor);
        styleStepButton(btnResolve, agencyConfig.step4Label, stage >= 5, stage == 4, Color.parseColor("#16865C"));
    }

    private void styleStepButton(MaterialButton btn, String baseLabel, boolean completed, boolean isNext, int activeTint) {
        if (btn == null) return;
        if (completed) {
            btn.setText("✓  " + baseLabel);
            btn.setBackgroundTintList(ColorStateList.valueOf(Color.parseColor("#E2E8F0")));
            btn.setTextColor(Color.parseColor("#334155"));
        } else if (isNext) {
            btn.setText(baseLabel);
            btn.setBackgroundTintList(ColorStateList.valueOf(activeTint));
            btn.setTextColor(Color.WHITE);
        } else {
            btn.setText(baseLabel);
            btn.setBackgroundTintList(ColorStateList.valueOf(Color.parseColor("#334155")));
            btn.setTextColor(Color.WHITE);
        }
    }

    private void bindMediaEvidence() {
        ImageView ivPhoto = findViewById(R.id.ivResponderEvidencePhoto);
        View photoFrame = findViewById(R.id.cardEvidencePhotoFrame);
        TextView tvNoMedia = findViewById(R.id.tvNoMediaEvidence);
        MaterialButton btnPlayVideo = findViewById(R.id.btnPlayResponderVideo);

        String photoBase64 = getIntent().getStringExtra("photo_base64");
        String imageUrl = getIntent().getStringExtra("image_url");
        boolean hasVideo = getIntent().getBooleanExtra("has_video", false);
        String videoUri = getIntent().getStringExtra("video_uri");

        if (incidentRef != null) {
            JSONObject stored = findStoredIncident(incidentRef);
            if (stored != null) {
                if (photoBase64 == null || photoBase64.isEmpty()) {
                    photoBase64 = stored.optString("photo_base64", "");
                }
                if (imageUrl == null || imageUrl.isEmpty()) {
                    imageUrl = ResponderAgencyConfig.extractFirstImageUrl(stored);
                }
                if (!hasVideo) {
                    hasVideo = stored.optBoolean("has_video", false);
                    videoUri = stored.optString("video_uri", "");
                }
            }
        }

        boolean hasPhoto = false;
        if (ivPhoto != null && photoBase64 != null && !photoBase64.trim().isEmpty()) {
            try {
                byte[] decoded = Base64.decode(photoBase64, Base64.DEFAULT | Base64.NO_WRAP);
                Bitmap bmp = BitmapFactory.decodeByteArray(decoded, 0, decoded.length);
                if (bmp != null) {
                    decodedEvidenceBitmap = bmp;
                    ivPhoto.setImageBitmap(bmp);
                    ivPhoto.setVisibility(View.VISIBLE);
                    if (photoFrame != null) photoFrame.setVisibility(View.VISIBLE);
                    hasPhoto = true;

                    ivPhoto.setOnClickListener(v -> showFullPhotoDialog());
                }
            } catch (Exception ignored) {}
        }

        if (!hasPhoto) {
            if (ivPhoto != null) ivPhoto.setVisibility(View.GONE);
            if (photoFrame != null) photoFrame.setVisibility(View.GONE);
            if (imageUrl != null && !imageUrl.trim().isEmpty()) {
                ApiClient.fetchAuthenticatedBitmap(imageUrl, sessionManager.getAuthToken(), new ApiClient.BitmapCallback() {
                    @Override
                    public void onBitmapLoaded(Bitmap bmp) {
                        if (isFinishing() || isDestroyed()) return;
                        decodedEvidenceBitmap = bmp;
                        if (ivPhoto != null) {
                            ivPhoto.setImageBitmap(bmp);
                            ivPhoto.setVisibility(View.VISIBLE);
                            ivPhoto.setOnClickListener(v -> showFullPhotoDialog());
                        }
                        if (photoFrame != null) photoFrame.setVisibility(View.VISIBLE);
                        if (tvNoMedia != null) tvNoMedia.setVisibility(View.GONE);
                    }

                    @Override
                    public void onError(String errorMessage) {}
                });
            }
        }

        if (btnPlayVideo != null && hasVideo && videoUri != null && !videoUri.trim().isEmpty()) {
            final String finalVideoUri = videoUri;
            btnPlayVideo.setVisibility(View.VISIBLE);
            btnPlayVideo.setOnClickListener(v -> {
                try {
                    VideoView videoView = new VideoView(this);
                    videoView.setVideoURI(Uri.parse(finalVideoUri));
                    MediaController mc = new MediaController(this);
                    mc.setAnchorView(videoView);
                    videoView.setMediaController(mc);
                    videoView.setLayoutParams(new FrameLayout.LayoutParams(
                            FrameLayout.LayoutParams.MATCH_PARENT, 650));

                    new MaterialAlertDialogBuilder(this)
                            .setTitle("Captured Video Evidence")
                            .setView(videoView)
                            .setPositiveButton("Close", (d, w) -> {
                                videoView.stopPlayback();
                                d.dismiss();
                            })
                            .setOnDismissListener(d -> videoView.stopPlayback())
                            .show();
                    videoView.start();
                } catch (Exception e) {
                    try {
                        Intent videoIntent = new Intent(Intent.ACTION_VIEW);
                        videoIntent.setDataAndType(Uri.parse(finalVideoUri), "video/*");
                        videoIntent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
                        startActivity(videoIntent);
                    } catch (Exception ex) {
                        Toast.makeText(this, "Unable to play video: " + ex.getMessage(), Toast.LENGTH_SHORT).show();
                    }
                }
            });
        }

        if (tvNoMedia != null && !hasPhoto && (!hasVideo || videoUri == null || videoUri.trim().isEmpty())) {
            tvNoMedia.setVisibility(View.VISIBLE);
        }
    }

    private void showFullPhotoDialog() {
        if (decodedEvidenceBitmap == null) return;
        ImageView fullIv = new ImageView(this);
        fullIv.setImageBitmap(decodedEvidenceBitmap);
        fullIv.setAdjustViewBounds(true);
        fullIv.setPadding(16, 16, 16, 16);
        new MaterialAlertDialogBuilder(this)
                .setTitle("Evidence Photo • #" + incidentRef)
                .setView(fullIv)
                .setPositiveButton("Close", null)
                .show();
    }

    private void applyStatus(String newStatus, boolean syncToResponderApi) {
        applyStatus(newStatus, syncToResponderApi, null);
    }

    private void applyStatus(String newStatus, boolean syncToResponderApi, String declineReason) {
        currentStatus = newStatus;
        if (incidentRef != null) {
            sessionManager.updateLocalReportStatus(incidentRef, newStatus);
            ValenciaGlobalIncidentStore.updateStatus(incidentRef, newStatus);
        }
        updateLifecycleVisuals();

        postLocalAlert(
                "Incident #" + incidentRef + " → " + newStatus.replace("_", " "),
                agencyConfig.fullAgencyName + " updated status to " + newStatus.replace("_", " ")
        );

        String token = sessionManager.getAuthToken();
        String assignmentId = getIntent().getStringExtra("assignment_id");
        String targetId = (assignmentId != null && !assignmentId.trim().isEmpty()) ? assignmentId : incidentRef;
        if (syncToResponderApi && targetId != null && !targetId.isEmpty() && token != null && !token.startsWith("arms_offline_")) {
            String apiStatus = newStatus;
            if ("RESPONDING".equals(newStatus)) apiStatus = "EN_ROUTE";
            else if ("COMPLETED".equals(newStatus)) apiStatus = "RESOLVED";

            new IncidentRepository().updateResponderStatus(targetId, apiStatus, declineReason, token,
                    new ApiClient.ApiCallback() {
                        @Override
                        public void onSuccess(JSONObject response) {
                            Toast.makeText(ResponderStatusUpdateActivity.this,
                                    "Synced status: " + newStatus.replace("_", " "), Toast.LENGTH_SHORT).show();
                        }

                        @Override
                        public void onError(int statusCode, String errorMessage) {
                            Toast.makeText(ResponderStatusUpdateActivity.this,
                                    "Saved locally (" + errorMessage + ")", Toast.LENGTH_SHORT).show();
                        }
                    });
        } else {
            Toast.makeText(this, "Status updated to: " + newStatus.replace("_", " "), Toast.LENGTH_SHORT).show();
        }
    }

    private void syncPnpVerifyToBackend(boolean verified, String reason) {
        String token = sessionManager.getAuthToken();
        if (incidentRef == null || incidentRef.isEmpty() || token == null || token.startsWith("arms_offline_")) return;
        new IncidentRepository().verifyOrRejectReport(incidentRef, verified, reason, token, new ApiClient.ApiCallback() {
            @Override
            public void onSuccess(JSONObject response) {}

            @Override
            public void onError(int statusCode, String errorMessage) {}
        });
    }

    private void syncResponseOrNoteToBackend(String status, String note, String declineReason) {
        String token = sessionManager.getAuthToken();
        String assignmentId = getIntent().getStringExtra("assignment_id");
        String targetId = (assignmentId != null && !assignmentId.trim().isEmpty()) ? assignmentId : incidentRef;
        if (targetId == null || targetId.isEmpty() || token == null || token.startsWith("arms_offline_")) return;
        new IncidentRepository().updateResponderStatusWithNotes(targetId, status, note, declineReason, token, new ApiClient.ApiCallback() {
            @Override
            public void onSuccess(JSONObject response) {}

            @Override
            public void onError(int statusCode, String errorMessage) {}
        });
    }

    private void postLocalAlert(String title, String message) {
        try {
            JSONObject notif = new JSONObject();
            notif.put("title", title);
            notif.put("message", message);
            notif.put("timestamp", new SimpleDateFormat("MMM dd, yyyy • hh:mm a", Locale.getDefault()).format(new Date()));
            sessionManager.saveAlertNotification(notif);
            ValenciaGlobalIncidentStore.addNotification(notif);
            ArmsNotificationHelper.showEmergencyNotification(this, title, message);
        } catch (Exception ignored) {}
    }

    private void setupResolutionPhotoCapture(final double lat, final double lng, final String address) {
        final MaterialButton btnAttachRes = findViewById(R.id.btnAttachResolutionPhoto);
        final ImageView ivResPreview = findViewById(R.id.ivResponderResolutionPreview);

        if (incidentRef != null && ivResPreview != null) {
            String existingB64 = sessionManager.getResolutionPhoto(incidentRef);
            if (!existingB64.isEmpty()) {
                try {
                    byte[] bytes = Base64.decode(existingB64, Base64.DEFAULT | Base64.NO_WRAP);
                    Bitmap bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.length);
                    if (bmp != null) {
                        ivResPreview.setImageBitmap(bmp);
                        ivResPreview.setVisibility(View.VISIBLE);
                        if (btnAttachRes != null) btnAttachRes.setText("✓ Retake Proof-of-Resolution Photo");
                    }
                } catch (Exception ignored) {}
            }
        }

        resolutionPhotoLauncher = registerForActivityResult(
                new androidx.activity.result.contract.ActivityResultContracts.StartActivityForResult(),
                result -> {
                    if (result.getResultCode() == RESULT_OK) {
                        final Intent resultData = result.getData();
                        final java.io.File photoFileSnap = resolutionPhotoFile;
                        new Thread(() -> {
                            Bitmap bmp = null;
                            if (photoFileSnap != null && photoFileSnap.exists()) {
                                Bitmap full = BitmapFactory.decodeFile(photoFileSnap.getAbsolutePath());
                                if (full != null) {
                                    int maxDim = 1024;
                                    int w = full.getWidth();
                                    int h = full.getHeight();
                                    bmp = (w > maxDim || h > maxDim)
                                            ? Bitmap.createScaledBitmap(full,
                                                    Math.round(w * Math.min((float) maxDim / w, (float) maxDim / h)),
                                                    Math.round(h * Math.min((float) maxDim / w, (float) maxDim / h)),
                                                    true)
                                            : full;
                                }
                            }
                            if (bmp == null && resultData != null && resultData.getExtras() != null) {
                                Object d = resultData.getExtras().get("data");
                                if (d instanceof Bitmap) bmp = (Bitmap) d;
                            }
                            if (bmp != null && incidentRef != null) {
                                final Bitmap stamped = com.example.accidentreportandmonitoringsystem.utils.EvidenceWatermarkHelper
                                        .stampLiveEvidence(bmp, agencyConfig.agencyCode + " RESOLUTION PROOF", lat, lng, address);
                                java.io.ByteArrayOutputStream baos = new java.io.ByteArrayOutputStream();
                                stamped.compress(Bitmap.CompressFormat.JPEG, 85, baos);
                                String b64 = Base64.encodeToString(baos.toByteArray(), Base64.NO_WRAP);
                                sessionManager.saveResolutionPhoto(incidentRef, b64);
                                sessionManager.appendResponderNote(incidentRef, agencyConfig.agencyCode, sessionManager.getUserName(),
                                        "📸 Attached live watermarked Proof-of-Resolution scene photo.");
                                syncResponseOrNoteToBackend(null, "Attached Proof-of-Resolution scene photo.", null);
                                runOnUiThread(() -> {
                                    if (isFinishing() || isDestroyed()) return;
                                    renderSavedNotes();
                                    if (ivResPreview != null) {
                                        ivResPreview.setImageBitmap(stamped);
                                        ivResPreview.setVisibility(View.VISIBLE);
                                    }
                                    if (btnAttachRes != null) {
                                        btnAttachRes.setText("✓ Proof-of-Resolution Photo Attached");
                                    }
                                    Toast.makeText(this, "✓ Proof-of-Resolution photo stamped & saved!", Toast.LENGTH_SHORT).show();
                                });
                            }
                        }).start();
                    }
                }
        );

        if (btnAttachRes != null) {
            btnAttachRes.setOnClickListener(v -> {
                if (androidx.core.content.ContextCompat.checkSelfPermission(this, android.Manifest.permission.CAMERA)
                        != android.content.pm.PackageManager.PERMISSION_GRANTED) {
                    androidx.core.app.ActivityCompat.requestPermissions(this,
                            new String[]{android.Manifest.permission.CAMERA}, 3011);
                    return;
                }
                launchResolutionCamera();
            });
        }
    }

    private void launchResolutionCamera() {
        try {
            Intent camIntent = new Intent(android.provider.MediaStore.ACTION_IMAGE_CAPTURE);
            java.io.File storageDir = getExternalFilesDir(android.os.Environment.DIRECTORY_PICTURES);
            resolutionPhotoFile = java.io.File.createTempFile("ARMS_RESOLVED_", ".jpg", storageDir);
            Uri photoUri = androidx.core.content.FileProvider.getUriForFile(
                    this, getPackageName() + ".fileprovider", resolutionPhotoFile);
            camIntent.putExtra(android.provider.MediaStore.EXTRA_OUTPUT, photoUri);
            camIntent.addFlags(Intent.FLAG_GRANT_WRITE_URI_PERMISSION | Intent.FLAG_GRANT_READ_URI_PERMISSION);
            resolutionPhotoLauncher.launch(camIntent);
        } catch (Exception e) {
            try {
                resolutionPhotoLauncher.launch(new Intent(android.provider.MediaStore.ACTION_IMAGE_CAPTURE));
            } catch (Exception ex) {
                Toast.makeText(this, "Camera unavailable: " + ex.getMessage(), Toast.LENGTH_SHORT).show();
            }
        }
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, @androidx.annotation.NonNull String[] permissions, @androidx.annotation.NonNull int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == 3011 && grantResults.length > 0 && grantResults[0] == android.content.pm.PackageManager.PERMISSION_GRANTED) {
            launchResolutionCamera();
        }
    }
}
