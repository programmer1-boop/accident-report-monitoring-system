package com.example.accidentreportandmonitoringsystem.fragments;

import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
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
import com.example.accidentreportandmonitoringsystem.DispatcherReportDetailsActivity;
import com.example.accidentreportandmonitoringsystem.R;
import com.example.accidentreportandmonitoringsystem.remote.SessionManager;
import com.example.accidentreportandmonitoringsystem.remote.ValenciaGlobalIncidentStore;
import com.google.android.material.textfield.TextInputEditText;
import org.json.JSONArray;
import org.json.JSONObject;

public class DispatcherIncidentsFragment extends Fragment {

    private SessionManager sessionManager;
    private LinearLayout containerDispatcherIncidents;
    private TextInputEditText etSearchIncident;
    private TextView tvStatPending, tvStatActive, tvStatUnassigned, tvStatResolved;
    private TextView filterAll, filterPending, filterVerified, filterAssigned, filterResolved;
    private String currentStatusFilter = "ALL";
    private String searchQuery = "";

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_dispatcher_incidents, container, false);
        sessionManager = new SessionManager(requireContext());

        containerDispatcherIncidents = view.findViewById(R.id.containerDispatcherIncidents);
        etSearchIncident = view.findViewById(R.id.etSearchIncident);
        tvStatPending = view.findViewById(R.id.tvStatPending);
        tvStatActive = view.findViewById(R.id.tvStatActive);
        tvStatUnassigned = view.findViewById(R.id.tvStatUnassigned);
        tvStatResolved = view.findViewById(R.id.tvStatResolved);

        filterAll = view.findViewById(R.id.filterAll);
        filterPending = view.findViewById(R.id.filterPending);
        filterVerified = view.findViewById(R.id.filterVerified);
        filterAssigned = view.findViewById(R.id.filterAssigned);
        filterResolved = view.findViewById(R.id.filterResolved);

        setupFilters();
        setupSearch();
        loadIncidents();

        return view;
    }

    @Override
    public void onResume() {
        super.onResume();
        loadIncidents();
    }

    private void setupFilters() {
        TextView[] chips = {filterAll, filterPending, filterVerified, filterAssigned, filterResolved};
        String[] codes = {"ALL", "PENDING", "VERIFIED", "ASSIGNED", "RESOLVED"};

        for (int i = 0; i < chips.length; i++) {
            final int idx = i;
            if (chips[i] != null) {
                chips[i].setOnClickListener(v -> {
                    currentStatusFilter = codes[idx];
                    updateChipStyles(chips, idx);
                    loadIncidents();
                });
            }
        }
    }

    private void updateChipStyles(TextView[] chips, int selectedIndex) {
        int activeBg = R.drawable.bg_primary_button;
        int inactiveBg = R.drawable.bg_location_row;
        int activeText = Color.parseColor("#FFFFFF");
        int inactiveText = Color.parseColor("#64748B");

        for (int i = 0; i < chips.length; i++) {
            if (chips[i] != null) {
                chips[i].setBackgroundResource(i == selectedIndex ? activeBg : inactiveBg);
                chips[i].setTextColor(i == selectedIndex ? activeText : inactiveText);
            }
        }
    }

    private void setupSearch() {
        if (etSearchIncident != null) {
            etSearchIncident.addTextChangedListener(new TextWatcher() {
                @Override
                public void beforeTextChanged(CharSequence s, int start, int count, int after) {}

                @Override
                public void onTextChanged(CharSequence s, int start, int before, int count) {
                    searchQuery = s != null ? s.toString().trim().toLowerCase() : "";
                    loadIncidents();
                }

                @Override
                public void afterTextChanged(Editable s) {}
            });
        }
    }

    private void loadIncidents() {
        if (containerDispatcherIncidents == null || !isAdded()) return;

        new Thread(() -> {
            try {
                JSONArray allReports = ValenciaGlobalIncidentStore.getAllReportsCombined(requireContext());

                int pendingCount = 0;
                int activeCount = 0;
                int unassignedCount = 0;
                int resolvedCount = 0;

                JSONArray filtered = new JSONArray();

                for (int i = 0; i < allReports.length(); i++) {
                    JSONObject rep = allReports.optJSONObject(i);
                    if (rep == null) continue;
                    String status = rep.optString("current_status", "SUBMITTED").toUpperCase();
                    String ref = rep.optString("incident_reference", "").toLowerCase();
                    String type = rep.optString("incident_type", "").toLowerCase();
                    String address = rep.optString("landmark_address", "").toLowerCase();

                    boolean isPending = status.contains("SUBMITTED") || status.contains("UNDER_REVIEW");
                    boolean isResolved = status.contains("RESOLVED") || status.contains("CLOSED");
                    boolean isUnassigned = status.contains("VERIFIED") || status.contains("SUBMITTED");

                    if (isPending) pendingCount++;
                    else if (isResolved) resolvedCount++;
                    else activeCount++;

                    if (isUnassigned) unassignedCount++;

                    // Apply Status Filter
                    boolean matchesStatus = true;
                    if (currentStatusFilter.equals("PENDING")) {
                        matchesStatus = isPending;
                    } else if (currentStatusFilter.equals("VERIFIED")) {
                        matchesStatus = status.contains("VERIFIED");
                    } else if (currentStatusFilter.equals("ASSIGNED")) {
                        matchesStatus = status.contains("ASSIGNED");
                    } else if (currentStatusFilter.equals("RESOLVED")) {
                        matchesStatus = isResolved;
                    }

                    // Apply Search Filter
                    boolean matchesSearch = searchQuery.isEmpty() ||
                            ref.contains(searchQuery) ||
                            type.contains(searchQuery) ||
                            address.contains(searchQuery);

                    if (matchesStatus && matchesSearch) {
                        filtered.put(rep);
                    }
                }

                final int fPending = pendingCount;
                final int fActive = activeCount;
                final int fUnassigned = unassignedCount;
                final int fResolved = resolvedCount;

                if (isAdded() && getActivity() != null) {
                    getActivity().runOnUiThread(() -> {
                        if (tvStatPending != null) tvStatPending.setText(String.valueOf(fPending));
                        if (tvStatActive != null) tvStatActive.setText(String.valueOf(fActive));
                        if (tvStatUnassigned != null) tvStatUnassigned.setText(String.valueOf(fUnassigned));
                        if (tvStatResolved != null) tvStatResolved.setText(String.valueOf(fResolved));

                        renderIncidentCards(filtered);
                    });
                }
            } catch (Exception ignored) {}
        }).start();
    }

    private void renderIncidentCards(JSONArray reports) {
        if (containerDispatcherIncidents == null) return;
        containerDispatcherIncidents.removeAllViews();

        if (reports.length() == 0) {
            TextView tv = new TextView(requireContext());
            tv.setText("No emergency incidents found matching your filters.");
            tv.setTextColor(getResources().getColor(R.color.arms_secondary_text, null));
            tv.setTextSize(13f);
            tv.setPadding(24, 48, 24, 48);
            containerDispatcherIncidents.addView(tv);
            return;
        }

        for (int i = 0; i < reports.length(); i++) {
            try {
                JSONObject rep = reports.getJSONObject(i);
                String ref = rep.optString("incident_reference", "ARMS-VAL");
                String type = rep.optString("incident_type", "EMERGENCY");
                String status = rep.optString("current_status", "SUBMITTED");
                String address = rep.optString("landmark_address", "Valencia City");
                String date = rep.optString("created_at", "Just now");
                String desc = rep.optString("description", "");
                String photoBase64 = rep.optString("photo_base64", "");

                View card = LayoutInflater.from(requireContext()).inflate(R.layout.item_recent_report, containerDispatcherIncidents, false);

                TextView tvRef = card.findViewById(R.id.tvReportRef);
                TextView tvStatus = card.findViewById(R.id.tvReportStatus);
                TextView tvLocation = card.findViewById(R.id.tvReportLocation);
                TextView tvTime = card.findViewById(R.id.tvReportTime);
                ImageView ivThumb = card.findViewById(R.id.ivReportThumb);

                if (tvRef != null) tvRef.setText("#" + ref + " • " + type.replace("_", " "));
                if (tvStatus != null) {
                    tvStatus.setText("● " + status);
                    if (status.equalsIgnoreCase("RESOLVED")) {
                        tvStatus.setBackgroundColor(Color.parseColor("#E8F5E9"));
                        tvStatus.setTextColor(Color.parseColor("#2E9D68"));
                    } else {
                        tvStatus.setBackgroundColor(Color.parseColor("#FFEBEE"));
                        tvStatus.setTextColor(Color.parseColor("#DC2626"));
                    }
                }
                if (tvLocation != null) tvLocation.setText("📍 " + address);
                if (tvTime != null) tvTime.setText("🕒 " + date);

                if (ivThumb != null) {
                    try {
                        if (photoBase64 != null && !photoBase64.trim().isEmpty()) {
                            byte[] decoded = Base64.decode(photoBase64, Base64.DEFAULT | Base64.NO_WRAP);
                            Bitmap bmp = BitmapFactory.decodeByteArray(decoded, 0, decoded.length);
                            if (bmp != null) ivThumb.setImageBitmap(bmp);
                        } else {
                            ivThumb.setImageResource(R.drawable.ic_reports);
                        }
                    } catch (Exception ignored) {}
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

                containerDispatcherIncidents.addView(card);
            } catch (Exception ignored) {}
        }
    }
}
