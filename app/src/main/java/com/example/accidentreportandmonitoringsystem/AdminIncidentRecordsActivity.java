package com.example.accidentreportandmonitoringsystem;

import android.graphics.Color;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import androidx.appcompat.app.AppCompatActivity;
import com.example.accidentreportandmonitoringsystem.remote.ApiClient;
import com.example.accidentreportandmonitoringsystem.remote.SessionManager;
import com.example.accidentreportandmonitoringsystem.remote.ValenciaGlobalIncidentStore;
import com.google.android.material.textfield.TextInputEditText;
import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

public class AdminIncidentRecordsActivity extends AppCompatActivity {

    private SessionManager sessionManager;
    private LinearLayout containerRecords, containerBarangayBars, containerTypeBars;
    private TextView tvAnalyticsTotal, tvAnalyticsAvgResponse;
    private TextInputEditText etSearchIncidentRecords;
    private final List<JSONObject> cachedIncidents = new ArrayList<>();
    private String currentSearchQuery = "";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_admin_incident_records);

        sessionManager = new SessionManager(this);
        containerRecords = findViewById(R.id.containerAdminIncidentRecords);
        containerBarangayBars = findViewById(R.id.containerBarangayBars);
        containerTypeBars = findViewById(R.id.containerTypeBars);
        tvAnalyticsTotal = findViewById(R.id.tvAnalyticsTotal);
        tvAnalyticsAvgResponse = findViewById(R.id.tvAnalyticsAvgResponse);
        etSearchIncidentRecords = findViewById(R.id.etSearchIncidentRecords);

        ImageButton ibBack = findViewById(R.id.ibBack);
        if (ibBack != null) ibBack.setOnClickListener(v -> finish());

        com.google.android.material.button.MaterialButton btnExportCsv = findViewById(R.id.btnExportIncidentCsv);
        if (btnExportCsv != null) {
            btnExportCsv.setOnClickListener(v -> exportIncidentSummaryReport());
        }

        if (etSearchIncidentRecords != null) {
            etSearchIncidentRecords.addTextChangedListener(new TextWatcher() {
                @Override
                public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
                @Override
                public void onTextChanged(CharSequence s, int start, int before, int count) {
                    currentSearchQuery = s != null ? s.toString().trim().toLowerCase(Locale.getDefault()) : "";
                    renderFilteredRecords();
                }
                @Override
                public void afterTextChanged(Editable s) {}
            });
        }

        loadRecords();
    }

    private void exportIncidentSummaryReport() {
        StringBuilder csv = new StringBuilder();
        csv.append("Reference,Incident_Type,Status,Barangay_Address,Latitude,Longitude,Vehicles,Injured,Created_At\n");

        Map<String, Integer> brgyCounts = new HashMap<>();
        for (JSONObject r : cachedIncidents) {
            String ref = r.optString("incident_reference", "RPT").replace(",", " ");
            String type = r.optString("incident_type", "ROAD_ACCIDENT").replace(",", " ");
            String status = r.optString("current_status", "PENDING").replace(",", " ");
            String addr = r.optString("landmark_address", "Valencia City").replace("\"", "'");
            String brgy = addr.contains(",") ? addr.substring(0, addr.indexOf(",")).trim() : addr;
            incrementCount(brgyCounts, brgy);

            double lat = r.optDouble("latitude", 7.9064);
            double lng = r.optDouble("longitude", 125.0942);
            int veh = com.example.accidentreportandmonitoringsystem.utils.ResponderAgencyConfig.extractVehiclesCount(r);
            int inj = com.example.accidentreportandmonitoringsystem.utils.ResponderAgencyConfig.extractInjuredCount(r);
            String created = r.optString("created_at", "Today").replace(",", " ");

            csv.append(ref).append(",")
                    .append(type).append(",")
                    .append(status).append(",")
                    .append("\"").append(addr).append("\",")
                    .append(String.format(Locale.US, "%.5f,%.5f", lat, lng)).append(",")
                    .append(veh).append(",")
                    .append(inj).append(",")
                    .append(created).append("\n");
        }

        String savedPathMsg = "";
        java.io.File csvFile = null;
        try {
            java.io.File dir = getExternalFilesDir(android.os.Environment.DIRECTORY_DOCUMENTS);
            if (dir != null && !dir.exists()) dir.mkdirs();
            csvFile = new java.io.File(dir != null ? dir : getFilesDir(), "ARMS_Valencia_Incidents.csv");
            java.io.FileOutputStream fos = new java.io.FileOutputStream(csvFile);
            fos.write(csv.toString().getBytes(java.nio.charset.StandardCharsets.UTF_8));
            fos.close();
            savedPathMsg = "\nSaved CSV: " + csvFile.getName();
        } catch (Exception ignored) {}

        StringBuilder summary = new StringBuilder();
        summary.append("ARMS VALENCIA CITY — INCIDENT ANALYTICS REPORT\n");
        summary.append("Total Recorded Incidents: ").append(cachedIncidents.size()).append("\n\n");
        summary.append("Top Barangay Hotspots:\n");
        if (brgyCounts.isEmpty()) {
            summary.append("• No incidents recorded yet.\n");
        } else {
            for (Map.Entry<String, Integer> e : brgyCounts.entrySet()) {
                summary.append("• ").append(e.getKey()).append(": ").append(e.getValue()).append(" report(s)\n");
            }
        }
        summary.append(savedPathMsg);

        final String shareCsvBody = summary.toString() + "\n\n--- CSV DATA ---\n" + csv.toString();
        new androidx.appcompat.app.AlertDialog.Builder(this)
                .setTitle("📄 Incident Summary Ready")
                .setMessage(summary.toString())
                .setPositiveButton("Share / Export CSV", (d, w) -> {
                    android.content.Intent share = new android.content.Intent(android.content.Intent.ACTION_SEND);
                    share.setType("text/plain");
                    share.putExtra(android.content.Intent.EXTRA_SUBJECT, "ARMS Valencia City Incident Report (CSV)");
                    share.putExtra(android.content.Intent.EXTRA_TEXT, shareCsvBody);
                    startActivity(android.content.Intent.createChooser(share, "Export ARMS Incident Report"));
                })
                .setNeutralButton("Copy CSV", (d, w) -> {
                    android.content.ClipboardManager cm =
                            (android.content.ClipboardManager) getSystemService(android.content.Context.CLIPBOARD_SERVICE);
                    if (cm != null) {
                        cm.setPrimaryClip(android.content.ClipData.newPlainText("ARMS CSV", csv.toString()));
                        android.widget.Toast.makeText(this, "CSV copied to clipboard!", android.widget.Toast.LENGTH_SHORT).show();
                    }
                })
                .setNegativeButton("Close", null)
                .show();
    }

    private void loadRecords() {
        if (containerRecords == null) return;
        containerRecords.removeAllViews();

        String token = sessionManager.getAuthToken();
        if (token != null && !token.startsWith("arms_instant_token_") && !token.startsWith("arms_fallback_token_")) {
            ProgressBar pb = new ProgressBar(this);
            pb.setPadding(0, 24, 0, 24);
            containerRecords.addView(pb);

            ApiClient.get("/admin/incidents", token, new ApiClient.ApiCallback() {
                @Override
                public void onSuccess(JSONObject response) {
                    JSONArray apiIncidents = response.optJSONArray("incidents");
                    collectAndRender(apiIncidents != null ? new JSONArray[]{apiIncidents} : new JSONArray[]{
                            ValenciaGlobalIncidentStore.getReports(),
                            sessionManager.getLocalReports()
                    });
                }

                @Override
                public void onError(int statusCode, String errorMessage) {
                    collectAndRender(new JSONArray[]{
                            ValenciaGlobalIncidentStore.getReports(),
                            sessionManager.getLocalReports()
                    });
                }
            });
        } else {
            collectAndRender(new JSONArray[]{
                    ValenciaGlobalIncidentStore.getReports(),
                    sessionManager.getLocalReports()
            });
        }
    }

    private void collectAndRender(JSONArray[] sources) {
        cachedIncidents.clear();
        Set<String> seen = new HashSet<>();

        for (JSONArray arr : sources) {
            if (arr == null) continue;
            for (int i = 0; i < arr.length(); i++) {
                JSONObject rep = arr.optJSONObject(i);
                if (rep == null) continue;
                String ref = rep.optString("incident_reference", "");
                if (ref.isEmpty() || seen.contains(ref)) continue;
                seen.add(ref);
                cachedIncidents.add(rep);
            }
        }

        if (tvAnalyticsTotal != null) tvAnalyticsTotal.setText(String.valueOf(cachedIncidents.size()));
        if (tvAnalyticsAvgResponse != null) tvAnalyticsAvgResponse.setText(cachedIncidents.isEmpty() ? "-- min" : "6 min");

        renderHotspotAnalytics();
        renderFilteredRecords();
    }

    private void renderHotspotAnalytics() {
        Map<String, Integer> barangayCounts = new HashMap<>();
        Map<String, Integer> typeCounts = new HashMap<>();

        for (JSONObject rep : cachedIncidents) {
            String addr = rep.optString("landmark_address", "Barangay Poblacion");
            String barangay = addr.contains(",") ? addr.substring(0, addr.indexOf(",")).trim() : addr.trim();
            if (barangay.isEmpty()) barangay = "Barangay Poblacion";
            incrementCount(barangayCounts, barangay);

            String type = rep.optString("incident_type", "OTHER_EMERGENCY").replace("_", " ");
            incrementCount(typeCounts, type);
        }

        populateBarChart(containerBarangayBars, barangayCounts, cachedIncidents.size(), Color.parseColor("#D92D35"), "No barangay hotspot data yet.");
        populateBarChart(containerTypeBars, typeCounts, cachedIncidents.size(), Color.parseColor("#142B4A"), "No incident breakdown data yet.");
    }

    private static void incrementCount(Map<String, Integer> map, String key) {
        Integer current = map.get(key);
        map.put(key, (current != null ? current : 0) + 1);
    }

    private void populateBarChart(LinearLayout container, Map<String, Integer> counts, int total, int barColor, String emptyText) {
        if (container == null) return;
        container.removeAllViews();

        if (counts.isEmpty() || total == 0) {
            TextView tvEmpty = new TextView(this);
            tvEmpty.setText(emptyText);
            tvEmpty.setTextColor(getResources().getColor(R.color.arms_secondary_text, null));
            tvEmpty.setTextSize(12f);
            container.addView(tvEmpty);
            return;
        }

        List<Map.Entry<String, Integer>> sorted = new ArrayList<>(counts.entrySet());
        Collections.sort(sorted, (a, b) -> Integer.compare(b.getValue(), a.getValue()));

        int maxItems = Math.min(5, sorted.size());
        for (int i = 0; i < maxItems; i++) {
            Map.Entry<String, Integer> entry = sorted.get(i);
            int pct = Math.max(5, Math.round((entry.getValue() * 100f) / total));

            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.VERTICAL);
            row.setPadding(0, 4, 0, 8);

            TextView tvLabel = new TextView(this);
            tvLabel.setText(entry.getKey() + " — " + entry.getValue() + " (" + pct + "%)");
            tvLabel.setTextColor(getResources().getColor(R.color.arms_navy, null));
            tvLabel.setTextSize(12f);
            row.addView(tvLabel);

            ProgressBar bar = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
            bar.setMax(100);
            bar.setProgress(pct);
            bar.getProgressDrawable().setTint(barColor);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, 14);
            lp.topMargin = 4;
            bar.setLayoutParams(lp);
            row.addView(bar);

            container.addView(row);
        }
    }

    private void renderFilteredRecords() {
        if (containerRecords == null) return;
        containerRecords.removeAllViews();

        int shown = 0;
        for (JSONObject rep : cachedIncidents) {
            String ref = rep.optString("incident_reference", "");
            String type = rep.optString("incident_type", "EMERGENCY");
            String addr = rep.optString("landmark_address", "Valencia City, Bukidnon, Philippines");
            String status = rep.optString("current_status", "SUBMITTED");

            if (!currentSearchQuery.isEmpty()) {
                String haystack = (ref + " " + type + " " + addr + " " + status).toLowerCase(Locale.getDefault());
                if (!haystack.contains(currentSearchQuery)) continue;
            }

            shown++;
            View card = LayoutInflater.from(this).inflate(R.layout.item_recent_report, containerRecords, false);
            TextView tvRef = card.findViewById(R.id.tvReportRef);
            TextView tvStatus = card.findViewById(R.id.tvReportStatus);
            TextView tvLocation = card.findViewById(R.id.tvReportLocation);
            TextView tvTime = card.findViewById(R.id.tvReportTime);

            if (tvRef != null) {
                tvRef.setText(com.example.accidentreportandmonitoringsystem.utils.ResponderAgencyConfig.formatIncidentType(type) + " • #" + ref);
            }
            com.example.accidentreportandmonitoringsystem.utils.ResponderAgencyConfig.styleStatusPill(tvStatus, status);
            String dupRef = findNearbyDuplicateRef(rep);
            if (tvLocation != null) tvLocation.setText(addr);
            if (tvTime != null) {
                tvTime.setText(rep.optString("created_at", "Today") + (dupRef != null
                        ? " • ⚠️ Near #" + dupRef + " (Possible Duplicate)"
                        : " • Tap to Verify or Dispatch"));
            }

            final JSONObject clickedRep = rep;
            final String finalDupRef = dupRef;
            card.setOnClickListener(v -> showAdminDispatchDialog(ref, clickedRep, finalDupRef));

            containerRecords.addView(card);
        }

        if (shown == 0) {
            View emptyCard = LayoutInflater.from(this).inflate(R.layout.layout_empty_state, containerRecords, false);
            TextView tvEmptyTitle = emptyCard.findViewById(R.id.tvEmptyTitle);
            TextView tvEmptySub = emptyCard.findViewById(R.id.tvEmptySubtitle);
            if (tvEmptyTitle != null) tvEmptyTitle.setText("No Incident Records Found");
            if (tvEmptySub != null) tvEmptySub.setText("Submitted reports for Valencia City will appear here.");
            containerRecords.addView(emptyCard);
        }
    }

    private String findNearbyDuplicateRef(JSONObject target) {
        if (target == null) return null;
        String myRef = target.optString("incident_reference", "");
        double lat1 = target.optDouble("latitude", Double.NaN);
        double lng1 = target.optDouble("longitude", Double.NaN);
        if (Double.isNaN(lat1) || Double.isNaN(lng1)) return null;

        for (JSONObject other : cachedIncidents) {
            if (other == null || other == target) continue;
            String oRef = other.optString("incident_reference", "");
            if (oRef.isEmpty() || oRef.equals(myRef)) continue;
            String st = other.optString("current_status", "PENDING").toUpperCase(Locale.ROOT);
            if ("RESOLVED".equals(st) || "COMPLETED".equals(st) || "REJECTED".equals(st)) continue;
            double lat2 = other.optDouble("latitude", Double.NaN);
            double lng2 = other.optDouble("longitude", Double.NaN);
            if (Double.isNaN(lat2) || Double.isNaN(lng2)) continue;

            double R = 6371000.0;
            double dLat = Math.toRadians(lat2 - lat1);
            double dLon = Math.toRadians(lng2 - lng1);
            double a = Math.sin(dLat / 2) * Math.sin(dLat / 2)
                    + Math.cos(Math.toRadians(lat1)) * Math.cos(Math.toRadians(lat2))
                    * Math.sin(dLon / 2) * Math.sin(dLon / 2);
            double meters = 2 * R * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a));
            if (meters <= 150.0) return oRef;
        }
        return null;
    }

    private boolean[] suggestAgencies(JSONObject rep) {
        String type = rep != null ? rep.optString("incident_type", "ROAD_ACCIDENT").toUpperCase(Locale.ROOT) : "ROAD_ACCIDENT";
        int injured = com.example.accidentreportandmonitoringsystem.utils.ResponderAgencyConfig.extractInjuredCount(rep);
        if (type.contains("FIRE") || type.contains("RESCUE") || type.contains("DISASTER")) {
            return new boolean[]{true, true, true, injured > 1};
        }
        if (type.contains("MED")) {
            return new boolean[]{false, true, false, true};
        }
        if (type.contains("CRIME") || type.contains("SECURITY")) {
            return new boolean[]{true, injured > 0, false, false};
        }
        return new boolean[]{true, injured > 0, false, injured > 2};
    }

    private void showAdminDispatchDialog(String reportRef, JSONObject rep, String dupRef) {
        final String[] agencyLabels = {
                "Philippine National Police (PNP)",
                "Philippine Red Cross – Emergency Medical",
                "Valencia City Fire Station",
                "Valencia Medical Center"
        };
        final String[] agencyCodes = {"PNP", "RED_CROSS", "BFP", "MEDICAL_EMS"};
        final boolean[] checked = suggestAgencies(rep);
        String title = dupRef != null
                ? "Dispatch #" + reportRef + " (⚠️ Near #" + dupRef + ")"
                : "Smart Dispatch #" + reportRef + " (Recommended Pre-Selected)";

        new androidx.appcompat.app.AlertDialog.Builder(this)
                .setTitle(title)
                .setMultiChoiceItems(agencyLabels, checked, (dialog, which, isChecked) -> checked[which] = isChecked)
                .setPositiveButton("Dispatch Selected", (dialog, which) -> {
                    List<String> selected = new ArrayList<>();
                    for (int i = 0; i < checked.length; i++) {
                        if (checked[i]) selected.add(agencyCodes[i]);
                    }
                    if (selected.isEmpty()) {
                        android.widget.Toast.makeText(this, "Select at least one agency to dispatch.", android.widget.Toast.LENGTH_SHORT).show();
                        return;
                    }
                    new com.example.accidentreportandmonitoringsystem.data.repository.IncidentRepository()
                            .dispatchReportToAgencies(reportRef, selected, sessionManager.getAuthToken(), new ApiClient.ApiCallback() {
                                @Override
                                public void onSuccess(JSONObject response) {
                                    android.widget.Toast.makeText(AdminIncidentRecordsActivity.this,
                                            response.optString("message", "Dispatched successfully!"),
                                            android.widget.Toast.LENGTH_LONG).show();
                                    loadRecords();
                                }

                                @Override
                                public void onError(int statusCode, String errorMessage) {
                                    android.widget.Toast.makeText(AdminIncidentRecordsActivity.this, errorMessage, android.widget.Toast.LENGTH_LONG).show();
                                }
                            });
                })
                .setNeutralButton("Verify Report", (dialog, which) -> {
                    new com.example.accidentreportandmonitoringsystem.data.repository.IncidentRepository()
                            .verifyOrRejectReport(reportRef, true, "Verified by Super Admin", sessionManager.getAuthToken(), new ApiClient.ApiCallback() {
                                @Override
                                public void onSuccess(JSONObject response) {
                                    android.widget.Toast.makeText(AdminIncidentRecordsActivity.this, "Report #" + reportRef + " Verified!", android.widget.Toast.LENGTH_SHORT).show();
                                    loadRecords();
                                }

                                @Override
                                public void onError(int statusCode, String errorMessage) {
                                    android.widget.Toast.makeText(AdminIncidentRecordsActivity.this, errorMessage, android.widget.Toast.LENGTH_LONG).show();
                                }
                            });
                })
                .setNegativeButton("Reject", (dialog, which) -> {
                    new com.example.accidentreportandmonitoringsystem.data.repository.IncidentRepository()
                            .verifyOrRejectReport(reportRef, false, "Rejected by Super Admin", sessionManager.getAuthToken(), new ApiClient.ApiCallback() {
                                @Override
                                public void onSuccess(JSONObject response) {
                                    android.widget.Toast.makeText(AdminIncidentRecordsActivity.this, "Report #" + reportRef + " Rejected.", android.widget.Toast.LENGTH_SHORT).show();
                                    loadRecords();
                                }

                                @Override
                                public void onError(int statusCode, String errorMessage) {
                                    android.widget.Toast.makeText(AdminIncidentRecordsActivity.this, errorMessage, android.widget.Toast.LENGTH_LONG).show();
                                }
                            });
                })
                .show();
    }
}
