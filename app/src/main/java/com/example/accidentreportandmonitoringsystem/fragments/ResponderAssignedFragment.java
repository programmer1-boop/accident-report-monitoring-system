package com.example.accidentreportandmonitoringsystem.fragments;

import android.content.Intent;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import com.example.accidentreportandmonitoringsystem.IncidentLocationActivity;
import com.example.accidentreportandmonitoringsystem.R;
import com.example.accidentreportandmonitoringsystem.ResponderStatusUpdateActivity;
import com.example.accidentreportandmonitoringsystem.data.repository.IncidentRepository;
import com.example.accidentreportandmonitoringsystem.maps.AccidentMapActivity;
import com.example.accidentreportandmonitoringsystem.remote.ApiClient;
import com.example.accidentreportandmonitoringsystem.remote.SessionManager;
import com.example.accidentreportandmonitoringsystem.utils.ResponderAgencyConfig;
import com.example.accidentreportandmonitoringsystem.utils.ResponderMemberAssignmentHelper;
import com.google.android.material.button.MaterialButton;
import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

public class ResponderAssignedFragment extends Fragment {

    public static final String ARG_FILTER = "arg_initial_filter";
    public static final String ARG_TITLE = "arg_screen_title";
    public static final String ARG_SHOW_BACK = "arg_show_back";

    private SessionManager sessionManager;
    private ResponderAgencyConfig agencyConfig;

    private View layoutAssignedHeader;
    private ImageButton ibAssignedBack, ibAssignedMap;
    private TextView tvAssignedScreenTitle, tvAssignedScreenSubtitle, tvAssignedCountPill;
    private EditText etAssignedSearch;
    private LinearLayout containerFilterChips, containerAssigned;

    private String currentFilter = ResponderAgencyConfig.FILTER_ALL;
    private String screenTitleOverride = null;
    private boolean showBackButton = false;
    private String searchQuery = "";
    private JSONArray latestApiDispatches = null;

    public static ResponderAssignedFragment newInstance(String initialFilter, @Nullable String title, boolean showBack) {
        ResponderAssignedFragment fragment = new ResponderAssignedFragment();
        Bundle args = new Bundle();
        args.putString(ARG_FILTER, initialFilter != null ? initialFilter : ResponderAgencyConfig.FILTER_ALL);
        if (title != null) args.putString(ARG_TITLE, title);
        args.putBoolean(ARG_SHOW_BACK, showBack);
        fragment.setArguments(args);
        return fragment;
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_responder_assigned, container, false);

        sessionManager = new SessionManager(requireContext());
        agencyConfig = ResponderAgencyConfig.resolve(requireContext());

        if (getArguments() != null) {
            currentFilter = getArguments().getString(ARG_FILTER, ResponderAgencyConfig.FILTER_ALL);
            screenTitleOverride = getArguments().getString(ARG_TITLE, null);
            showBackButton = getArguments().getBoolean(ARG_SHOW_BACK, false);
        }

        layoutAssignedHeader = view.findViewById(R.id.layoutAssignedHeader);
        ibAssignedBack = view.findViewById(R.id.ibAssignedBack);
        ibAssignedMap = view.findViewById(R.id.ibAssignedMap);
        tvAssignedScreenTitle = view.findViewById(R.id.tvAssignedScreenTitle);
        tvAssignedScreenSubtitle = view.findViewById(R.id.tvAssignedScreenSubtitle);
        tvAssignedCountPill = view.findViewById(R.id.tvAssignedCountPill);
        etAssignedSearch = view.findViewById(R.id.etAssignedSearch);
        containerFilterChips = view.findViewById(R.id.containerAssignedFilterChips);
        containerAssigned = view.findViewById(R.id.containerAssigned);

        bindHeader();
        setupSearch();
        renderFilterChips();
        loadIncidents();

        return view;
    }

    @Override
    public void onResume() {
        super.onResume();
        agencyConfig = ResponderAgencyConfig.resolve(requireContext());
        loadIncidents();
    }

    private void bindHeader() {
        if (layoutAssignedHeader != null) layoutAssignedHeader.setBackgroundColor(agencyConfig.primaryColor);
        if (tvAssignedScreenTitle != null) {
            tvAssignedScreenTitle.setText(screenTitleOverride != null && !screenTitleOverride.trim().isEmpty()
                    ? screenTitleOverride
                    : agencyConfig.casesScreenTitle);
        }
        if (tvAssignedScreenSubtitle != null) tvAssignedScreenSubtitle.setText(agencyConfig.fullAgencyName);

        if (ibAssignedBack != null) {
            ibAssignedBack.setVisibility(showBackButton ? View.VISIBLE : View.GONE);
            ibAssignedBack.setOnClickListener(v -> {
                if (getActivity() != null) getActivity().finish();
            });
        }

        if (ibAssignedMap != null) {
            ibAssignedMap.setOnClickListener(v -> {
                Intent intent = new Intent(requireContext(), AccidentMapActivity.class);
                intent.putExtra("monitor_all_accidents", true);
                startActivity(intent);
            });
        }
    }

    private void setupSearch() {
        if (etAssignedSearch == null) return;
        etAssignedSearch.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {}

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                searchQuery = s != null ? s.toString().trim().toLowerCase(Locale.ROOT) : "";
                renderIncidentList();
            }

            @Override
            public void afterTextChanged(Editable s) {}
        });
    }

    private void renderFilterChips() {
        if (containerFilterChips == null || !isAdded()) return;
        containerFilterChips.removeAllViews();

        float density = getResources().getDisplayMetrics().density;
        int hPad = (int) (14 * density);
        int vPad = (int) (7 * density);
        int marginEnd = (int) (8 * density);

        for (ResponderAgencyConfig.FilterTab tab : agencyConfig.filterTabs) {
            TextView chip = new TextView(requireContext());
            chip.setText(tab.label);
            chip.setTextSize(12f);
            chip.setPadding(hPad, vPad, hPad, vPad);
            chip.setClickable(true);
            chip.setFocusable(true);

            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
            );
            lp.setMarginEnd(marginEnd);
            chip.setLayoutParams(lp);

            boolean selected = tab.filterKey.equals(currentFilter);
            GradientDrawable bg = new GradientDrawable();
            bg.setShape(GradientDrawable.RECTANGLE);
            bg.setCornerRadius(999f);
            if (selected) {
                bg.setColor(agencyConfig.primaryColor);
                chip.setTextColor(Color.WHITE);
                chip.setTypeface(chip.getTypeface(), android.graphics.Typeface.BOLD);
            } else {
                bg.setColor(Color.parseColor("#F8FAFC"));
                bg.setStroke((int) (1 * density), Color.parseColor("#CBD5E1"));
                chip.setTextColor(Color.parseColor("#475569"));
            }
            chip.setBackground(bg);

            chip.setOnClickListener(v -> {
                currentFilter = tab.filterKey;
                renderFilterChips();
                renderIncidentList();
            });

            containerFilterChips.addView(chip);
        }
    }

    private void loadIncidents() {
        if (containerAssigned == null || !isAdded()) return;
        containerAssigned.removeAllViews();

        android.widget.ProgressBar progressBar = new android.widget.ProgressBar(requireContext());
        progressBar.setPadding(0, 32, 0, 32);
        containerAssigned.addView(progressBar);

        String token = sessionManager.getAuthToken();
        if (token != null && !token.startsWith("arms_instant_token_") && !token.startsWith("arms_fallback_token_")) {
            new IncidentRepository().getResponderDispatches(token, true, new ApiClient.ApiCallback() {
                @Override
                public void onSuccess(JSONObject response) {
                    if (!isAdded()) return;
                    latestApiDispatches = response.optJSONArray("dispatches");
                    renderIncidentList();
                }

                @Override
                public void onError(int statusCode, String errorMessage) {
                    if (!isAdded()) return;
                    latestApiDispatches = null;
                    renderIncidentList();
                }
            });
        } else {
            latestApiDispatches = null;
            renderIncidentList();
        }
    }

    private void renderIncidentList() {
        if (containerAssigned == null || !isAdded()) return;
        containerAssigned.removeAllViews();

        boolean includeHistory = ResponderAgencyConfig.FILTER_COMPLETED.equals(currentFilter)
                || ResponderAgencyConfig.FILTER_REFERRED.equals(currentFilter);
        List<JSONObject> visible = agencyConfig.collectVisibleReports(sessionManager, latestApiDispatches, includeHistory);
        List<JSONObject> filtered = new ArrayList<>();

        for (JSONObject rep : visible) {
            if (!agencyConfig.matchesFilter(rep, currentFilter)) continue;

            if (!searchQuery.isEmpty()) {
                String ref = rep.optString("incident_reference", "").toLowerCase(Locale.ROOT);
                String type = rep.optString("incident_type", "").toLowerCase(Locale.ROOT);
                String addr = rep.optString("landmark_address", "").toLowerCase(Locale.ROOT);
                String desc = rep.optString("description", "").toLowerCase(Locale.ROOT);
                String member = ResponderMemberAssignmentHelper.extractAssignedMemberName(rep, sessionManager, agencyConfig.agencyCode).toLowerCase(Locale.ROOT);
                if (!ref.contains(searchQuery) && !type.contains(searchQuery)
                        && !addr.contains(searchQuery) && !desc.contains(searchQuery)
                        && !member.contains(searchQuery)) {
                    continue;
                }
            }
            filtered.add(rep);
        }

        // Pin incidents assigned directly to the signed-in field responder at the very top
        final String myName = sessionManager.getUserName();
        Collections.sort(filtered, (a, b) -> {
            String mA = ResponderMemberAssignmentHelper.extractAssignedMemberName(a, sessionManager, agencyConfig.agencyCode);
            String mB = ResponderMemberAssignmentHelper.extractAssignedMemberName(b, sessionManager, agencyConfig.agencyCode);
            boolean aMine = !mA.isEmpty() && mA.equalsIgnoreCase(myName);
            boolean bMine = !mB.isEmpty() && mB.equalsIgnoreCase(myName);
            if (aMine == bMine) return 0;
            return aMine ? -1 : 1;
        });

        if (tvAssignedCountPill != null) {
            tvAssignedCountPill.setText(filtered.size() + (filtered.size() == 1 ? " case" : " cases"));
        }

        LayoutInflater inflater = LayoutInflater.from(requireContext());
        if (filtered.isEmpty()) {
            View emptyCard = inflater.inflate(R.layout.layout_empty_state, containerAssigned, false);
            TextView tvTitle = emptyCard.findViewById(R.id.tvEmptyTitle);
            TextView tvSub = emptyCard.findViewById(R.id.tvEmptySubtitle);
            if (tvTitle != null) {
                tvTitle.setText(sessionManager.isAgencyHead() ? "No Matching Incidents" : "No Assigned Reports");
            }
            if (tvSub != null) {
                if (!searchQuery.isEmpty()) {
                    tvSub.setText("No incidents matched \"" + searchQuery + "\".");
                } else if (sessionManager.isAgencyHead()) {
                    tvSub.setText("No cases currently match this filter for " + agencyConfig.fullAgencyName + ".");
                } else {
                    tvSub.setText("Only reports assigned to your responder account are visible here.");
                }
            }
            containerAssigned.addView(emptyCard);
            return;
        }

        for (JSONObject rep : filtered) {
            View cardView = inflater.inflate(R.layout.item_responder_active_card, containerAssigned, false);
            bindIncidentCard(cardView, rep);
            containerAssigned.addView(cardView);
        }
    }

    private void bindIncidentCard(View cardView, JSONObject rep) {
        String ref = rep.optString("incident_reference", "ARMS-VAL");
        String type = rep.optString("incident_type", "EMERGENCY");
        String address = rep.optString("landmark_address", "Valencia City, Bukidnon, Philippines");
        String status = rep.optString("current_status", "DISPATCHED");
        String createdAt = rep.optString("created_at", "Just now");
        String desc = rep.optString("description", "");
        String referredFrom = rep.optString("referred_from", "");

        int vehicles = ResponderAgencyConfig.extractVehiclesCount(rep);
        int people = ResponderAgencyConfig.extractPeopleCount(rep);
        int injured = ResponderAgencyConfig.extractInjuredCount(rep);

        View stripe = cardView.findViewById(R.id.viewIncidentStatusStripe);
        TextView tvTitle = cardView.findViewById(R.id.tvIncidentTitle);
        TextView tvMeta = cardView.findViewById(R.id.tvIncidentMeta);
        TextView tvStatusBadge = cardView.findViewById(R.id.tvResponderStatusBadge);
        TextView tvReferralTag = cardView.findViewById(R.id.tvReferralTag);
        TextView tvLocation = cardView.findViewById(R.id.tvIncidentLocation);
        TextView tvVehicles = cardView.findViewById(R.id.tvMetricVehicles);
        TextView tvPeople = cardView.findViewById(R.id.tvMetricPeople);
        TextView tvInjured = cardView.findViewById(R.id.tvMetricInjured);
        TextView tvAssigned = cardView.findViewById(R.id.tvAssignedResponders);
        TextView tvAssignedMemberBadge = cardView.findViewById(R.id.tvAssignedMemberBadge);
        TextView tvDesc = cardView.findViewById(R.id.tvIncidentDescription);
        TextView tvNotePreview = cardView.findViewById(R.id.tvLatestNotePreview);
        MaterialButton btnManage = cardView.findViewById(R.id.btnCardManageCase);
        MaterialButton btnAssignMember = cardView.findViewById(R.id.btnCardAssignMember);
        MaterialButton btnNav = cardView.findViewById(R.id.btnCardStartNavigation);

        if (stripe != null) stripe.setBackgroundColor(ResponderAgencyConfig.statusAccentColor(status));
        if (tvTitle != null) tvTitle.setText(ResponderAgencyConfig.formatIncidentType(type));
        if (tvMeta != null) tvMeta.setText("#" + ref + " • " + createdAt);
        ResponderAgencyConfig.styleStatusPill(tvStatusBadge, status);
        if (tvLocation != null) tvLocation.setText(address);

        if (tvReferralTag != null) {
            if (!referredFrom.isEmpty() || "REFERRED".equalsIgnoreCase(status)) {
                tvReferralTag.setVisibility(View.VISIBLE);
                tvReferralTag.setText("Referral: " + (referredFrom.isEmpty() ? "Field Unit" : referredFrom) + " → Valencia Medical Center");
            } else {
                tvReferralTag.setVisibility(View.GONE);
            }
        }

        if (tvVehicles != null) tvVehicles.setText("Vehicles: " + vehicles);
        if (tvPeople != null) tvPeople.setText("People: " + people);
        if (tvInjured != null) {
            tvInjured.setText("Injured: " + injured);
            tvInjured.setBackgroundColor(Color.parseColor(injured > 0 ? "#FEE2E2" : "#F1F5F9"));
            tvInjured.setTextColor(Color.parseColor(injured > 0 ? "#B91C1C" : "#334155"));
        }

        if (tvAssigned != null) {
            String assignedUnits = rep.optString("assigned_responders", "").trim();
            tvAssigned.setText("Assigned Agency: " + (assignedUnits.isEmpty() ? agencyConfig.agencyCode : assignedUnits));
        }

        if (tvAssignedMemberBadge != null) {
            String memberName = ResponderMemberAssignmentHelper.extractAssignedMemberName(rep, sessionManager, agencyConfig.agencyCode);
            if (!memberName.isEmpty()) {
                boolean isMe = memberName.equalsIgnoreCase(sessionManager.getUserName());
                tvAssignedMemberBadge.setText(isMe ? "★ Assigned to You: " + memberName : "Assigned Member: " + memberName);
                tvAssignedMemberBadge.setBackgroundColor(Color.parseColor(isMe ? "#DCFCE7" : "#EFF6FF"));
                tvAssignedMemberBadge.setTextColor(Color.parseColor(isMe ? "#166534" : "#1E3A8A"));
            } else {
                tvAssignedMemberBadge.setText(sessionManager.isAgencyHead()
                        ? "Assigned Member: Unassigned (Tap Assign)"
                        : "Assigned Member: Unassigned");
                tvAssignedMemberBadge.setBackgroundColor(Color.parseColor("#F1F5F9"));
                tvAssignedMemberBadge.setTextColor(Color.parseColor("#475569"));
            }
        }

        if (btnAssignMember != null) {
            if (sessionManager.isAgencyHead()) {
                btnAssignMember.setVisibility(View.VISIBLE);
                btnAssignMember.setTextColor(agencyConfig.primaryColor);
                btnAssignMember.setStrokeColor(ColorStateList.valueOf(agencyConfig.softBorderColor));
                btnAssignMember.setOnClickListener(v ->
                        ResponderMemberAssignmentHelper.showAssignMemberDialog(
                                requireContext(),
                                ref,
                                agencyConfig,
                                (mName, mEmail) -> loadIncidents()
                        )
                );
            } else {
                btnAssignMember.setVisibility(View.GONE);
            }
        }

        if (tvDesc != null) {
            if (!desc.trim().isEmpty()) {
                tvDesc.setText(desc);
                tvDesc.setVisibility(View.VISIBLE);
            } else {
                tvDesc.setVisibility(View.GONE);
            }
        }

        if (tvNotePreview != null) {
            JSONArray notes = sessionManager.getResponderNotes(ref);
            if (notes != null && notes.length() > 0) {
                JSONObject latest = notes.optJSONObject(0);
                if (latest != null) {
                    tvNotePreview.setVisibility(View.VISIBLE);
                    tvNotePreview.setText("Latest Note (" + latest.optString("agency", agencyConfig.agencyCode) + "): " + latest.optString("note", ""));
                }
            } else {
                tvNotePreview.setVisibility(View.GONE);
            }
        }

        View.OnClickListener openDetail = v -> openWorkbench(rep);
        cardView.setOnClickListener(openDetail);

        if (btnManage != null) {
            btnManage.setText(agencyConfig.primaryCardActionLabel);
            btnManage.setBackgroundTintList(ColorStateList.valueOf(agencyConfig.primaryColor));
            btnManage.setOnClickListener(openDetail);
        }

        if (btnNav != null) {
            btnNav.setOnClickListener(v -> {
                Intent navIntent = new Intent(requireContext(), IncidentLocationActivity.class);
                navIntent.putExtra("is_dispatcher_map", true);
                navIntent.putExtra("auto_start_navigation", true);
                navIntent.putExtra("incident_lat", rep.optDouble("latitude", 7.9064));
                navIntent.putExtra("incident_lng", rep.optDouble("longitude", 125.0942));
                navIntent.putExtra("station_lat", agencyConfig.stationLat);
                navIntent.putExtra("station_lng", agencyConfig.stationLng);
                navIntent.putExtra("incident_ref", ref);
                navIntent.putExtra("incident_type", type);
                navIntent.putExtra("address", address);
                startActivity(navIntent);
            });
        }
    }

    private void openWorkbench(JSONObject rep) {
        Intent intent = new Intent(requireContext(), ResponderStatusUpdateActivity.class);
        intent.putExtra("incident_lat", rep.optDouble("latitude", 7.9064));
        intent.putExtra("incident_lng", rep.optDouble("longitude", 125.0942));
        intent.putExtra("incident_ref", rep.optString("incident_reference", "ARMS-VAL"));
        intent.putExtra("incident_type", rep.optString("incident_type", "EMERGENCY"));
        intent.putExtra("status", rep.optString("current_status", "DISPATCHED"));
        intent.putExtra("address", rep.optString("landmark_address", "Valencia City, Bukidnon, Philippines"));
        intent.putExtra("description", rep.optString("description", ""));
        intent.putExtra("created_at", rep.optString("created_at", "Just now"));
        intent.putExtra("reporter_name", rep.optString("reporter_name", "Valencia Citizen"));
        intent.putExtra("reporter_phone", rep.optString("reporter_phone", ""));
        intent.putExtra("number_of_vehicles", ResponderAgencyConfig.extractVehiclesCount(rep));
        intent.putExtra("number_of_people", ResponderAgencyConfig.extractPeopleCount(rep));
        intent.putExtra("number_of_injured", ResponderAgencyConfig.extractInjuredCount(rep));
        intent.putExtra("referred_from", rep.optString("referred_from", ""));
        intent.putExtra("photo_base64", rep.optString("photo_base64", ""));
        intent.putExtra("image_url", ResponderAgencyConfig.extractFirstImageUrl(rep));
        JSONArray remoteNotes = rep.optJSONArray("notes");
        if (remoteNotes != null) {
            intent.putExtra("remote_notes_json", remoteNotes.toString());
        }
        intent.putExtra("has_video", rep.optBoolean("has_video", false));
        intent.putExtra("video_uri", rep.optString("video_uri", ""));
        intent.putExtra("assignment_id", rep.optString("assignment_id", ""));
        startActivity(intent);
    }
}
