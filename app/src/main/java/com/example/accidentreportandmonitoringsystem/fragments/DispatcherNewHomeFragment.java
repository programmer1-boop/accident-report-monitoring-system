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
import android.widget.Toast;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import com.example.accidentreportandmonitoringsystem.DispatcherCustomMapActivity;
import com.example.accidentreportandmonitoringsystem.DispatcherDashboardActivity;
import com.example.accidentreportandmonitoringsystem.DispatcherReportDetailsActivity;
import com.example.accidentreportandmonitoringsystem.R;
import com.example.accidentreportandmonitoringsystem.remote.SessionManager;
import com.example.accidentreportandmonitoringsystem.remote.ValenciaGlobalIncidentStore;
import com.google.android.material.card.MaterialCardView;
import org.json.JSONArray;
import org.json.JSONObject;

import java.util.HashSet;
import java.util.Set;

public class DispatcherNewHomeFragment extends Fragment {

    private SessionManager sessionManager;
    private TextView tvDispatcherName;
    private TextView tvStatNewReports, tvStatUnderReview, tvStatUnassignedIncidents, tvStatActiveResponses;
    private LinearLayout containerRecentReports;
    private TextView tvViewAllRecentReports, tvOpenFullMap;
    private MaterialCardView cardMapPreview;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_dispatcher_new_home, container, false);
        sessionManager = new SessionManager(requireContext());

        tvDispatcherName = view.findViewById(R.id.tvDispatcherName);
        tvStatNewReports = view.findViewById(R.id.tvStatNewReports);
        tvStatUnderReview = view.findViewById(R.id.tvStatUnderReview);
        tvStatUnassignedIncidents = view.findViewById(R.id.tvStatUnassignedIncidents);
        tvStatActiveResponses = view.findViewById(R.id.tvStatActiveResponses);

        containerRecentReports = view.findViewById(R.id.containerRecentReports);

        tvViewAllRecentReports = view.findViewById(R.id.tvViewAllRecentReports);
        tvOpenFullMap = view.findViewById(R.id.tvOpenFullMap);
        cardMapPreview = view.findViewById(R.id.cardMapPreview);

        if (tvDispatcherName != null) {
            tvDispatcherName.setText("Hello, " + sessionManager.getUserName());
        }

        loadDispatcherHomeData();

        if (tvViewAllRecentReports != null) {
            tvViewAllRecentReports.setOnClickListener(v -> {
                if (getActivity() instanceof DispatcherDashboardActivity) {
                    ((DispatcherDashboardActivity) getActivity()).switchToTab(1); // Incidents tab
                }
            });
        }

        if (tvOpenFullMap != null) {
            tvOpenFullMap.setOnClickListener(v -> openMapActivity());
        }

        if (cardMapPreview != null) {
            cardMapPreview.setOnClickListener(v -> openMapActivity());
        }

        View ibNotification = view.findViewById(R.id.ibDispatcherNotification);
        if (ibNotification != null) {
            ibNotification.setOnClickListener(v -> Toast.makeText(requireContext(), "🔔 No unread dispatch notifications.", Toast.LENGTH_SHORT).show());
        }

        return view;
    }

    private void openMapActivity() {
        Intent intent = new Intent(requireContext(), DispatcherCustomMapActivity.class);
        startActivity(intent);
    }

    private void loadDispatcherHomeData() {
        new Thread(() -> {
            try {
                JSONArray globalReports = ValenciaGlobalIncidentStore.getReports();
                JSONArray localReports = sessionManager.getLocalReports();
                JSONArray resolvedHistory = ValenciaGlobalIncidentStore.getResolvedHistory();

                JSONArray all = new JSONArray();
                if (globalReports != null) {
                    for (int i = 0; i < globalReports.length(); i++) all.put(globalReports.getJSONObject(i));
                }
                if (localReports != null) {
                    for (int i = 0; i < localReports.length(); i++) all.put(localReports.getJSONObject(i));
                }
                if (resolvedHistory != null) {
                    for (int i = 0; i < resolvedHistory.length(); i++) all.put(resolvedHistory.getJSONObject(i));
                }

                Set<String> seenRefs = new HashSet<>();
                JSONArray uniqueAll = new JSONArray();
                for (int i = 0; i < all.length(); i++) {
                    JSONObject rep = all.optJSONObject(i);
                    if (rep != null) {
                        String ref = rep.optString("incident_reference", "");
                        if (!ref.isEmpty() && !seenRefs.contains(ref)) {
                            seenRefs.add(ref);
                            uniqueAll.put(rep);
                        }
                    }
                }

                int newReports = 0;
                int underReview = 0;
                int unassigned = 0;
                int activeResponses = 0;

                JSONArray recentArray = new JSONArray();

                for (int i = 0; i < uniqueAll.length(); i++) {
                    JSONObject rep = uniqueAll.getJSONObject(i);
                    String status = rep.optString("current_status", "SUBMITTED").toUpperCase();

                    if (status.contains("SUBMITTED")) {
                        newReports++;
                    } else if (status.contains("UNDER_REVIEW")) {
                        underReview++;
                    }

                    if (status.contains("SUBMITTED") || status.contains("UNDER_REVIEW") || status.contains("VERIFIED")) {
                        unassigned++;
                    }

                    if (!status.contains("RESOLVED") && !status.contains("CLOSED") && !status.contains("REJECTED")) {
                        activeResponses++;
                    }

                    recentArray.put(rep);
                }

                final int fNew = newReports;
                final int fReview = underReview;
                final int fUnassigned = unassigned;
                final int fActive = activeResponses;

                if (isAdded() && getActivity() != null) {
                    getActivity().runOnUiThread(() -> {
                        if (tvStatNewReports != null) tvStatNewReports.setText(String.valueOf(fNew));
                        if (tvStatUnderReview != null) tvStatUnderReview.setText(String.valueOf(fReview));
                        if (tvStatUnassignedIncidents != null) tvStatUnassignedIncidents.setText(String.valueOf(fUnassigned));
                        if (tvStatActiveResponses != null) tvStatActiveResponses.setText(String.valueOf(fActive));

                        populateIncidentStream(containerRecentReports, recentArray, "No recent reports available.");
                    });
                }
            } catch (Exception ignored) {}
        }).start();
    }

    private void populateIncidentStream(LinearLayout container, JSONArray reports, String emptyMessage) {
        if (container == null) return;
        container.removeAllViews();

        if (reports.length() == 0) {
            TextView tv = new TextView(requireContext());
            tv.setText(emptyMessage);
            tv.setTextColor(getResources().getColor(R.color.arms_secondary_text, null));
            tv.setTextSize(13f);
            tv.setPadding(4, 12, 4, 16);
            container.addView(tv);
            return;
        }

        int limit = Math.min(reports.length(), 5);
        for (int i = 0; i < limit; i++) {
            try {
                JSONObject rep = reports.getJSONObject(i);
                String ref = rep.optString("incident_reference", "ARMS-VAL");
                String type = rep.optString("incident_type", "EMERGENCY");
                String status = rep.optString("current_status", "SUBMITTED");
                String address = rep.optString("landmark_address", "Valencia City");
                String date = rep.optString("created_at", "Just now");
                String desc = rep.optString("description", "");
                String photoBase64 = rep.optString("photo_base64", "");

                View card = LayoutInflater.from(requireContext()).inflate(R.layout.item_recent_report, container, false);

                TextView tvRef = card.findViewById(R.id.tvReportRef);
                TextView tvStatus = card.findViewById(R.id.tvReportStatus);
                TextView tvLocation = card.findViewById(R.id.tvReportLocation);
                TextView tvTime = card.findViewById(R.id.tvReportTime);
                ImageView ivThumb = card.findViewById(R.id.ivReportThumb);

                if (tvRef != null) tvRef.setText("#" + ref + " • " + type.replace("_", " "));
                if (tvStatus != null) {
                    tvStatus.setText("● " + status);
                    tvStatus.setBackgroundColor(Color.parseColor("#FFEBEE"));
                    tvStatus.setTextColor(Color.parseColor("#DC2626"));
                }
                if (tvLocation != null) tvLocation.setText("📍 " + address);
                if (tvTime != null) tvTime.setText("🕒 " + date);

                if (ivThumb != null) {
                    try {
                        if (photoBase64 != null && !photoBase64.trim().isEmpty()) {
                            byte[] decoded = Base64.decode(photoBase64, Base64.DEFAULT | Base64.NO_WRAP);
                            Bitmap bmp = BitmapFactory.decodeByteArray(decoded, 0, decoded.length);
                            if (bmp != null) {
                                ivThumb.setImageBitmap(bmp);
                            } else {
                                ivThumb.setImageResource(R.drawable.ic_reports);
                            }
                        } else {
                            ivThumb.setImageResource(R.drawable.ic_reports);
                        }
                    } catch (Exception e) {
                        ivThumb.setImageResource(R.drawable.ic_reports);
                    }
                }

                card.setOnClickListener(v -> {
                    Intent intent = new Intent(requireContext(), DispatcherReportDetailsActivity.class);
                    intent.putExtra("incident_type", type);
                    intent.putExtra("incident_ref", ref);
                    intent.putExtra("status", status);
                    intent.putExtra("location", address);
                    intent.putExtra("description", desc);
                    startActivity(intent);
                });

                container.addView(card);
            } catch (Exception ignored) {}
        }
    }
}
