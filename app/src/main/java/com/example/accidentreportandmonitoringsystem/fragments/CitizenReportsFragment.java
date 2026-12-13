package com.example.accidentreportandmonitoringsystem.fragments;

import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.os.Bundle;
import android.util.Base64;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import com.example.accidentreportandmonitoringsystem.CitizenReportDetailsActivity;
import com.example.accidentreportandmonitoringsystem.R;
import com.example.accidentreportandmonitoringsystem.remote.SessionManager;
import com.example.accidentreportandmonitoringsystem.remote.ValenciaGlobalIncidentStore;
import com.example.accidentreportandmonitoringsystem.utils.ResponderAgencyConfig;
import org.json.JSONArray;
import org.json.JSONObject;

import java.util.HashSet;
import java.util.Set;

public class CitizenReportsFragment extends Fragment {

    private SessionManager sessionManager;
    private LinearLayout containerReports;
    private TextView tabAll, tabActive, tabResolved;
    private JSONArray allReportsCache = new JSONArray();
    private String currentFilter = "ALL"; // ALL, ACTIVE, RESOLVED
    private long lastClickTime = 0;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_citizen_reports, container, false);

        sessionManager = new SessionManager(requireContext());
        containerReports = view.findViewById(R.id.containerReports);
        tabAll = view.findViewById(R.id.tabAll);
        tabActive = view.findViewById(R.id.tabActive);
        tabResolved = view.findViewById(R.id.tabResolved);

        setupFilterTabs();
        setupClearLocalReports(view);

        // Load local persistent reports immediately
        loadAndDisplayReports();

        return view;
    }

    private void setupClearLocalReports(View view) {
        com.google.android.material.button.MaterialButton btnClearLocalReports =
                view.findViewById(R.id.btnClearLocalReports);
        if (btnClearLocalReports == null) return;

        btnClearLocalReports.setOnClickListener(v -> new androidx.appcompat.app.AlertDialog.Builder(requireContext())
                .setTitle("Reset Local Reports?")
                .setMessage("This deletes reports saved on this device and pending unsent reports. Reports already saved on the server are not deleted and may appear again.")
                .setPositiveButton("Reset Local Reports", (dialog, which) -> {
                    sessionManager.clearLocalReportsAndPendingSync();
                    allReportsCache = new JSONArray();
                    displayReports(allReportsCache, currentFilter);
                    android.widget.Toast.makeText(requireContext(), "Local reports were reset.", android.widget.Toast.LENGTH_SHORT).show();
                })
                .setNegativeButton("Cancel", null)
                .show());
    }

    @Override
    public void onResume() {
        super.onResume();
        loadAndDisplayReports();
    }

    private void loadAndDisplayReports() {
        // Render local and global store reports instantly with zero network delay
        mergeAndDisplayReports(null);

        String token = sessionManager.getAuthToken();
        if (token != null && !token.startsWith("arms_instant_token_") && !token.startsWith("arms_fallback_token_")) {
            com.example.accidentreportandmonitoringsystem.remote.ApiClient.get("/incidents/my-reports", token,
                    new com.example.accidentreportandmonitoringsystem.remote.ApiClient.ApiCallback() {
                        @Override
                        public void onSuccess(JSONObject response) {
                            if (!isAdded()) return;
                            JSONArray apiReports = response.optJSONArray("reports");
                            if (apiReports == null) apiReports = response.optJSONArray("incidents");
                            mergeAndDisplayReports(apiReports);
                        }

                        @Override
                        public void onError(int statusCode, String errorMessage) {}
                    });
        }
    }

    private void mergeAndDisplayReports(@Nullable JSONArray apiReports) {
        try {
            JSONArray local = sessionManager.getLocalReportsForCurrentUser();
            JSONArray globalStore = ValenciaGlobalIncidentStore.getReports();

            JSONArray merged = new JSONArray();
            Set<String> seenRefs = new HashSet<>();

            if (globalStore != null) {
                for (int i = 0; i < globalStore.length(); i++) {
                    JSONObject r = globalStore.getJSONObject(i);
                    String ref = r.optString("incident_reference", "");
                    if (!ref.isEmpty() && !seenRefs.contains(ref)) {
                        seenRefs.add(ref);
                        merged.put(r);
                    }
                }
            }

            if (apiReports != null) {
                for (int i = 0; i < apiReports.length(); i++) {
                    JSONObject r = apiReports.getJSONObject(i);
                    String ref = r.optString("incident_reference", "");
                    if (!ref.isEmpty() && !seenRefs.contains(ref)) {
                        seenRefs.add(ref);
                        merged.put(r);
                    }
                }
            }

            if (local != null) {
                for (int i = 0; i < local.length(); i++) {
                    JSONObject r = local.getJSONObject(i);
                    String ref = r.optString("incident_reference", "");
                    if (!ref.isEmpty() && seenRefs.contains(ref)) {
                        mergeLocalEvidenceIntoApiReport(merged, ref, r);
                    } else if (!ref.isEmpty()) {
                        seenRefs.add(ref);
                        merged.put(r);
                    }
                }
            }

            allReportsCache = merged;
            displayReports(allReportsCache, currentFilter);
        } catch (Exception e) {
            allReportsCache = sessionManager.getLocalReportsForCurrentUser();
            displayReports(allReportsCache, currentFilter);
        }
    }

    private void mergeLocalEvidenceIntoApiReport(JSONArray merged, String reference, JSONObject localReport) {
        for (int i = 0; i < merged.length(); i++) {
            JSONObject apiReport = merged.optJSONObject(i);
            if (apiReport == null || !reference.equals(apiReport.optString("incident_reference", ""))) continue;
            try {
                JSONArray localMedia = localReport.optJSONArray("evidence_media");
                if (localMedia != null && localMedia.length() > 0
                        && (apiReport.optJSONArray("evidence_media") == null
                        || apiReport.optJSONArray("evidence_media").length() == 0)) {
                    apiReport.put("evidence_media", new JSONArray(localMedia.toString()));
                }
                String localPhoto = localReport.optString("photo_base64", "");
                if (apiReport.optString("photo_base64", "").isEmpty() && !localPhoto.isEmpty()) {
                    apiReport.put("photo_base64", localPhoto);
                }
                if (localReport.optBoolean("has_video", false)) {
                    apiReport.put("has_video", true);
                }
                String localVideoUri = localReport.optString("video_uri", "");
                if (apiReport.optString("video_uri", "").isEmpty() && !localVideoUri.isEmpty()) {
                    apiReport.put("video_uri", localVideoUri);
                }
            } catch (Exception e) {
                android.util.Log.e("CitizenReportsFragment", "Could not merge saved local report evidence.", e);
            }
            return;
        }
    }

    private void setupFilterTabs() {
        if (tabAll != null) {
            tabAll.setOnClickListener(v -> {
                currentFilter = "ALL";
                updateTabStyles();
                displayReports(allReportsCache, currentFilter);
            });
        }
        if (tabActive != null) {
            tabActive.setOnClickListener(v -> {
                currentFilter = "ACTIVE";
                updateTabStyles();
                displayReports(allReportsCache, currentFilter);
            });
        }
        if (tabResolved != null) {
            tabResolved.setOnClickListener(v -> {
                currentFilter = "RESOLVED";
                updateTabStyles();
                displayReports(allReportsCache, currentFilter);
            });
        }
    }

    private void updateTabStyles() {
        int activeBg = R.drawable.bg_primary_button;
        int activeTextColor = Color.parseColor("#FFFFFF");
        int inactiveTextColor = Color.parseColor("#64748B");

        if (tabAll != null) {
            tabAll.setBackgroundResource(currentFilter.equals("ALL") ? activeBg : 0);
            tabAll.setTextColor(currentFilter.equals("ALL") ? activeTextColor : inactiveTextColor);
        }
        if (tabActive != null) {
            tabActive.setBackgroundResource(currentFilter.equals("ACTIVE") ? activeBg : 0);
            tabActive.setTextColor(currentFilter.equals("ACTIVE") ? activeTextColor : inactiveTextColor);
        }
        if (tabResolved != null) {
            tabResolved.setBackgroundResource(currentFilter.equals("RESOLVED") ? activeBg : 0);
            tabResolved.setTextColor(currentFilter.equals("RESOLVED") ? activeTextColor : inactiveTextColor);
        }
    }

    private void displayReports(JSONArray reports, String filter) {
        if (!isAdded() || containerReports == null) return;

        try {
            containerReports.removeAllViews();

            JSONArray filteredReports = new JSONArray();
            if (reports != null) {
                for (int i = 0; i < reports.length(); i++) {
                    JSONObject rep = reports.getJSONObject(i);
                    String status = rep.optString("current_status", "SUBMITTED").toUpperCase();

                    boolean isResolved = status.contains("RESOLVED") || status.contains("CLOSED");
                    boolean isActive = !isResolved;

                    if (filter.equals("ALL")) {
                        filteredReports.put(rep);
                    } else if (filter.equals("ACTIVE") && isActive) {
                        filteredReports.put(rep);
                    } else if (filter.equals("RESOLVED") && isResolved) {
                        filteredReports.put(rep);
                    }
                }
            }

            if (filteredReports.length() == 0) {
                View emptyCard = LayoutInflater.from(requireContext()).inflate(R.layout.layout_empty_state, containerReports, false);
                TextView tvEmptyTitle = emptyCard.findViewById(R.id.tvEmptyTitle);
                TextView tvEmptySub = emptyCard.findViewById(R.id.tvEmptySubtitle);
                if (tvEmptyTitle != null) tvEmptyTitle.setText("No Reports Found");
                if (tvEmptySub != null) tvEmptySub.setText("Submitted road accident reports and their live responder status will appear here.");
                containerReports.addView(emptyCard);
                return;
            }

            for (int i = 0; i < filteredReports.length(); i++) {
                JSONObject rep = filteredReports.getJSONObject(i);
                String ref = rep.optString("incident_reference", "ARMS-VAL");
                String type = rep.optString("incident_type", "EMERGENCY");
                String status = rep.optString("current_status", "SUBMITTED");
                String address = rep.optString("landmark_address", "Valencia City");
                String desc = rep.optString("description", "");
                String date = rep.optString("created_at", "Just now");
                String photoBase64 = rep.optString("photo_base64", "");
                String imageUrl = ResponderAgencyConfig.extractFirstImageUrl(rep);

                View cardView = LayoutInflater.from(requireContext()).inflate(R.layout.item_recent_report, containerReports, false);

                TextView tvRef = cardView.findViewById(R.id.tvReportRef);
                TextView tvStatus = cardView.findViewById(R.id.tvReportStatus);
                TextView tvLocation = cardView.findViewById(R.id.tvReportLocation);
                TextView tvTime = cardView.findViewById(R.id.tvReportTime);
                ImageView ivThumb = cardView.findViewById(R.id.ivReportThumb);

                if (tvRef != null) tvRef.setText(ResponderAgencyConfig.formatIncidentType(type) + " • #" + ref);
                ResponderAgencyConfig.styleStatusPill(tvStatus, status);
                if (tvLocation != null) tvLocation.setText(address);
                if (tvTime != null) tvTime.setText(date.isEmpty() ? "Recent" : date);

                if (ivThumb != null && photoBase64 != null && !photoBase64.trim().isEmpty()) {
                    new Thread(() -> {
                        try {
                            byte[] decoded = Base64.decode(photoBase64, Base64.DEFAULT | Base64.NO_WRAP);
                            Bitmap bmp = BitmapFactory.decodeByteArray(decoded, 0, decoded.length);
                            if (bmp != null && isAdded() && getActivity() != null) {
                                requireActivity().runOnUiThread(() -> {
                                    ivThumb.setPadding(0, 0, 0, 0);
                                    ivThumb.setImageTintList(null);
                                    ivThumb.setScaleType(ImageView.ScaleType.CENTER_CROP);
                                    ivThumb.setImageBitmap(bmp);
                                });
                            }
                        } catch (Exception ignored) {}
                    }).start();
                } else if (ivThumb != null && !imageUrl.isEmpty()) {
                    com.example.accidentreportandmonitoringsystem.remote.ApiClient.fetchAuthenticatedBitmap(
                            imageUrl,
                            sessionManager.getAuthToken(),
                            new com.example.accidentreportandmonitoringsystem.remote.ApiClient.BitmapCallback() {
                                @Override
                                public void onBitmapLoaded(Bitmap bmp) {
                                    if (!isAdded()) return;
                                    ivThumb.setPadding(0, 0, 0, 0);
                                    ivThumb.setImageTintList(null);
                                    ivThumb.setScaleType(ImageView.ScaleType.CENTER_CROP);
                                    ivThumb.setImageBitmap(bmp);
                                }

                                @Override
                                public void onError(String errorMessage) {}
                            }
                    );
                }

                cardView.setOnClickListener(v -> {
                    if (System.currentTimeMillis() - lastClickTime < 1000) return;
                    lastClickTime = System.currentTimeMillis();

                    Intent intent = new Intent(requireContext(), CitizenReportDetailsActivity.class);
                    intent.putExtra("incident_type", type);
                    intent.putExtra("incident_ref", ref);
                    intent.putExtra("status", status);
                    intent.putExtra("location", address);
                    intent.putExtra("description", desc);
                    intent.putExtra("image_url", imageUrl);
                    JSONArray evidenceMedia = rep.optJSONArray("evidence_media");
                    intent.putExtra("evidence_media_json", evidenceMedia != null ? evidenceMedia.toString() : "");
                    intent.putExtra("has_video", rep.optBoolean("has_video", false));
                    intent.putExtra("video_uri", rep.optString("video_uri", ""));
                    intent.putExtra("incident_lat", rep.optDouble("latitude", 7.9064));
                    intent.putExtra("incident_lng", rep.optDouble("longitude", 125.0942));
                    startActivity(intent);
                });

                if (containerReports != null) {
                    containerReports.addView(cardView);
                }
            }
        } catch (Exception ignored) {}
    }
}
