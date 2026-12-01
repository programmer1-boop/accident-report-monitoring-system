package com.example.accidentreportandmonitoringsystem.fragments;

import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import com.example.accidentreportandmonitoringsystem.R;
import com.example.accidentreportandmonitoringsystem.ResponderDashboardActivity;
import com.example.accidentreportandmonitoringsystem.data.repository.IncidentRepository;
import com.example.accidentreportandmonitoringsystem.remote.ApiClient;
import com.example.accidentreportandmonitoringsystem.remote.SessionManager;
import com.example.accidentreportandmonitoringsystem.utils.ResponderAgencyConfig;
import com.example.accidentreportandmonitoringsystem.utils.ResponderMemberAssignmentHelper;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.card.MaterialCardView;
import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class ResponderHomeFragment extends Fragment {

    private SessionManager sessionManager;
    private ResponderAgencyConfig agencyConfig;

    private View rlHeader;
    private TextView tvAgencyRoleBadge, tvDutyStatusPill, tvResponderHeaderTitle, tvOfficeName;
    private TextView tvResponderHeaderAlertBadge, tvAgencyTagline, tvViewAll;
    private ImageButton ibResponderQuickMap, ibResponderHeaderBell;

    private MaterialCardView[] kpiCards;
    private TextView[] kpiLabels;
    private TextView[] kpiCounts;
    private ImageView[] kpiIcons;

    private LinearLayout containerAgencyOperationsMenu;
    private LinearLayout containerResponderActiveIncidents;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_responder_home, container, false);

        sessionManager = new SessionManager(requireContext());
        agencyConfig = ResponderAgencyConfig.resolve(requireContext());

        rlHeader = view.findViewById(R.id.rlResponderHeader);
        tvAgencyRoleBadge = view.findViewById(R.id.tvAgencyRoleBadge);
        tvDutyStatusPill = view.findViewById(R.id.tvDutyStatusPill);
        tvResponderHeaderTitle = view.findViewById(R.id.tvResponderHeaderTitle);
        tvOfficeName = view.findViewById(R.id.tvOfficeName);
        tvResponderHeaderAlertBadge = view.findViewById(R.id.tvResponderHeaderAlertBadge);
        tvAgencyTagline = view.findViewById(R.id.tvAgencyTagline);
        tvViewAll = view.findViewById(R.id.tvViewAll);
        ibResponderQuickMap = view.findViewById(R.id.ibResponderQuickMap);
        ibResponderHeaderBell = view.findViewById(R.id.ibResponderHeaderBell);

        kpiCards = new MaterialCardView[]{
                view.findViewById(R.id.cardKpi1),
                view.findViewById(R.id.cardKpi2),
                view.findViewById(R.id.cardKpi3),
                view.findViewById(R.id.cardKpi4)
        };
        kpiLabels = new TextView[]{
                view.findViewById(R.id.tvKpiLabel1),
                view.findViewById(R.id.tvKpiLabel2),
                view.findViewById(R.id.tvKpiLabel3),
                view.findViewById(R.id.tvKpiLabel4)
        };
        kpiCounts = new TextView[]{
                view.findViewById(R.id.tvKpiCount1),
                view.findViewById(R.id.tvKpiCount2),
                view.findViewById(R.id.tvKpiCount3),
                view.findViewById(R.id.tvKpiCount4)
        };
        kpiIcons = new ImageView[]{
                view.findViewById(R.id.ivKpiIcon1),
                view.findViewById(R.id.ivKpiIcon2),
                view.findViewById(R.id.ivKpiIcon3),
                view.findViewById(R.id.ivKpiIcon4)
        };

        containerAgencyOperationsMenu = view.findViewById(R.id.containerAgencyOperationsMenu);
        containerResponderActiveIncidents = view.findViewById(R.id.containerResponderActiveIncidents);

        bindAgencyChrome();
        setupHeaderActions();
        loadDashboardData();

        return view;
    }

    @Override
    public void onResume() {
        super.onResume();
        agencyConfig = ResponderAgencyConfig.resolve(requireContext());
        updateDutyPillVisual();
        loadDashboardData();
    }

    private void bindAgencyChrome() {
        if (rlHeader != null) rlHeader.setBackgroundColor(agencyConfig.primaryColor);
        if (tvAgencyRoleBadge != null) {
            tvAgencyRoleBadge.setText(agencyConfig.roleBadgeText
                    + (sessionManager.isAgencyHead() ? " • HEAD ACCOUNT" : " • MEMBER"));
        }
        if (tvResponderHeaderTitle != null) tvResponderHeaderTitle.setText(agencyConfig.dashboardTitle);
        if (tvOfficeName != null) {
            tvOfficeName.setText(agencyConfig.fullAgencyName + " • " + sessionManager.getUserName());
        }
        if (tvAgencyTagline != null) tvAgencyTagline.setText("Valencia City, Bukidnon");
        if (tvViewAll != null) tvViewAll.setTextColor(agencyConfig.primaryColor);

        updateDutyPillVisual();

        for (int i = 0; i < 4 && i < agencyConfig.kpis.length; i++) {
            final ResponderAgencyConfig.KpiItem item = agencyConfig.kpis[i];
            if (kpiCards[i] != null) {
                kpiCards[i].setCardBackgroundColor(item.bgColor);
                kpiCards[i].setStrokeColor(item.strokeColor);
                kpiCards[i].setOnClickListener(v -> {
                    if (getActivity() instanceof ResponderDashboardActivity) {
                        ((ResponderDashboardActivity) getActivity()).openAgencyModule(item.filterKey, item.label);
                    }
                });
            }
            if (kpiLabels[i] != null) kpiLabels[i].setText(item.label);
            if (kpiCounts[i] != null) kpiCounts[i].setTextColor(item.accentColor);
            if (kpiIcons[i] != null) {
                kpiIcons[i].setImageResource(item.iconRes);
                kpiIcons[i].setColorFilter(item.accentColor);
            }
        }
    }

    private void updateDutyPillVisual() {
        if (tvDutyStatusPill == null) return;
        boolean onDuty = sessionManager.isResponderOnDuty();
        tvDutyStatusPill.setText(onDuty ? "● ON DUTY" : "● STANDBY");
        tvDutyStatusPill.setBackgroundTintList(ColorStateList.valueOf(
                Color.parseColor(onDuty ? "#DCFCE7" : "#FEF3C7")
        ));
        tvDutyStatusPill.setTextColor(Color.parseColor(onDuty ? "#166534" : "#92400E"));
    }

    private void setupHeaderActions() {
        if (tvDutyStatusPill != null) {
            tvDutyStatusPill.setOnClickListener(v -> {
                boolean next = !sessionManager.isResponderOnDuty();
                sessionManager.saveResponderOnDuty(next);
                updateDutyPillVisual();
                Toast.makeText(requireContext(),
                        next ? "Unit status set to ON DUTY" : "Unit status set to STANDBY",
                        Toast.LENGTH_SHORT).show();
            });
        }

        if (ibResponderQuickMap != null) {
            ibResponderQuickMap.setOnClickListener(v -> {
                if (getActivity() instanceof ResponderDashboardActivity) {
                    ((ResponderDashboardActivity) getActivity()).openAccidentMap();
                }
            });
        }

        if (ibResponderHeaderBell != null) {
            ibResponderHeaderBell.setOnClickListener(v -> {
                if (getActivity() instanceof ResponderDashboardActivity) {
                    ((ResponderDashboardActivity) getActivity()).showResponderNotificationsDialog();
                }
            });
        }

        if (tvViewAll != null) {
            tvViewAll.setOnClickListener(v -> {
                if (getActivity() instanceof ResponderDashboardActivity) {
                    ((ResponderDashboardActivity) getActivity()).selectTab(R.id.nav_assigned);
                }
            });
        }
    }

    private void loadDashboardData() {
        if (containerResponderActiveIncidents == null || !isAdded()) return;
        containerResponderActiveIncidents.removeAllViews();

        android.widget.ProgressBar progressBar = new android.widget.ProgressBar(requireContext());
        progressBar.setPadding(0, 28, 0, 28);
        containerResponderActiveIncidents.addView(progressBar);

        String token = sessionManager.getAuthToken();
        if (token != null && !token.startsWith("arms_instant_token_") && !token.startsWith("arms_fallback_token_")) {
            new IncidentRepository().getResponderDispatches(token, new ApiClient.ApiCallback() {
                @Override
                public void onSuccess(JSONObject response) {
                    if (!isAdded()) return;
                    renderDashboard(response.optJSONArray("dispatches"));
                }

                @Override
                public void onError(int statusCode, String errorMessage) {
                    if (!isAdded()) return;
                    renderDashboard(null);
                }
            });
        } else {
            renderDashboard(null);
        }
    }

    private void renderDashboard(@Nullable JSONArray apiDispatches) {
        if (!isAdded()) return;
        List<JSONObject> allWithHistory = agencyConfig.collectVisibleReports(sessionManager, apiDispatches, true);
        List<JSONObject> activeList = new ArrayList<>();
        for (JSONObject r : allWithHistory) {
            if (agencyConfig.isActiveStatus(r.optString("current_status", "DISPATCHED"))) {
                activeList.add(r);
            }
        }

        // 1. Update 4 MD KPI Cards
        int[] counts = agencyConfig.computeKpiCounts(allWithHistory);
        for (int i = 0; i < 4 && i < kpiCounts.length; i++) {
            if (kpiCounts[i] != null) {
                kpiCounts[i].setText(String.format(Locale.getDefault(), "%02d", counts[i]));
            }
        }

        // 2. Update Header Bell & Bottom Nav Badge
        int activeCount = activeList.size();
        if (tvResponderHeaderAlertBadge != null) {
            tvResponderHeaderAlertBadge.setText(activeCount > 99 ? "99" : String.valueOf(activeCount));
            tvResponderHeaderAlertBadge.setVisibility(activeCount > 0 ? View.VISIBLE : View.GONE);
        }
        if (getActivity() instanceof ResponderDashboardActivity) {
            ((ResponderDashboardActivity) getActivity()).updateBottomAlertBadge(apiDispatches);
        }

        // 3. Render Exact Agency Operational Menu (Sections 6-9)
        renderOperationsMenu(allWithHistory, activeCount);

        // 4. Render Live Active Dispatches Feed
        renderActiveFeed(activeList);
    }

    private void renderOperationsMenu(List<JSONObject> allWithHistory, int activeAlertCount) {
        if (containerAgencyOperationsMenu == null || !isAdded()) return;
        containerAgencyOperationsMenu.removeAllViews();

        List<ResponderAgencyConfig.MenuItemConfig> items = new ArrayList<>(agencyConfig.menuItems);
        if (sessionManager.isAgencyHead()) {
            items.add(0, new ResponderAgencyConfig.MenuItemConfig(
                    "Team Members & Head Accounts",
                    "Create member or head accounts & assign reports",
                    ResponderAgencyConfig.ACTION_TEAM_MEMBERS,
                    R.drawable.ic_user,
                    agencyConfig.softSurfaceColor,
                    agencyConfig.primaryColor
            ));
        }
        LayoutInflater inflater = LayoutInflater.from(requireContext());

        for (int i = 0; i < items.size(); i++) {
            final ResponderAgencyConfig.MenuItemConfig item = items.get(i);
            View row = inflater.inflate(R.layout.item_responder_menu_row, containerAgencyOperationsMenu, false);

            FrameLayout flIconBg = row.findViewById(R.id.flMenuIconBg);
            ImageView ivIcon = row.findViewById(R.id.ivMenuIcon);
            TextView tvTitle = row.findViewById(R.id.tvMenuTitle);
            TextView tvSub = row.findViewById(R.id.tvMenuSubtitle);
            TextView tvBadge = row.findViewById(R.id.tvMenuCountBadge);
            View divider = row.findViewById(R.id.viewMenuDivider);

            if (flIconBg != null) {
                GradientDrawable circle = new GradientDrawable();
                circle.setShape(GradientDrawable.OVAL);
                circle.setColor(item.iconBgColor);
                flIconBg.setBackground(circle);
            }
            if (ivIcon != null) {
                ivIcon.setImageResource(item.iconRes);
                ivIcon.setColorFilter(item.iconTintColor);
            }
            if (tvTitle != null) tvTitle.setText(item.title);
            if (tvSub != null) tvSub.setText(item.subtitle);

            int badgeCount = 0;
            boolean showBadge = false;
            if (ResponderAgencyConfig.ACTION_TEAM_MEMBERS.equals(item.actionOrFilter)) {
                badgeCount = sessionManager.getAgencyMembersWithSeeds(agencyConfig.agencyCode).length();
                showBadge = badgeCount > 0;
            } else if (ResponderAgencyConfig.ACTION_HISTORY.equals(item.actionOrFilter)) {
                badgeCount = agencyConfig.countForFilter(allWithHistory, ResponderAgencyConfig.FILTER_COMPLETED)
                        + agencyConfig.countForFilter(allWithHistory, ResponderAgencyConfig.FILTER_REFERRED);
                showBadge = badgeCount > 0;
            } else if (ResponderAgencyConfig.ACTION_ALERTS.equals(item.actionOrFilter)) {
                badgeCount = activeAlertCount;
                showBadge = badgeCount > 0;
            } else if (!ResponderAgencyConfig.ACTION_MAP.equals(item.actionOrFilter)) {
                badgeCount = agencyConfig.countForFilter(allWithHistory, item.actionOrFilter);
                showBadge = badgeCount > 0;
            }

            if (tvBadge != null) {
                if (showBadge) {
                    tvBadge.setVisibility(View.VISIBLE);
                    tvBadge.setText(String.valueOf(badgeCount));
                    tvBadge.setBackgroundTintList(ColorStateList.valueOf(item.iconBgColor));
                    tvBadge.setTextColor(item.iconTintColor);
                } else {
                    tvBadge.setVisibility(View.GONE);
                }
            }

            if (divider != null && i == items.size() - 1) {
                divider.setVisibility(View.GONE);
            }

            View root = row.findViewById(R.id.layoutMenuRowRoot);
            if (root != null) {
                root.setOnClickListener(v -> {
                    if (getActivity() instanceof ResponderDashboardActivity) {
                        ((ResponderDashboardActivity) getActivity()).openAgencyModule(item.actionOrFilter, item.title);
                    }
                });
            }

            containerAgencyOperationsMenu.addView(row);
        }
    }

    private void renderActiveFeed(List<JSONObject> activeList) {
        if (containerResponderActiveIncidents == null || !isAdded()) return;
        containerResponderActiveIncidents.removeAllViews();

        LayoutInflater inflater = LayoutInflater.from(requireContext());

        if (activeList.isEmpty()) {
            View emptyCard = inflater.inflate(R.layout.layout_empty_state, containerResponderActiveIncidents, false);
            TextView tvEmptyTitle = emptyCard.findViewById(R.id.tvEmptyTitle);
            TextView tvEmptySub = emptyCard.findViewById(R.id.tvEmptySubtitle);
            if (tvEmptyTitle != null) tvEmptyTitle.setText("All Clear • No Active Dispatches");
            if (tvEmptySub != null) {
                tvEmptySub.setText("No pending or ongoing incidents for " + agencyConfig.fullAgencyName + " right now.");
            }
            containerResponderActiveIncidents.addView(emptyCard);
            return;
        }

        int maxShown = Math.min(activeList.size(), 5);
        for (int i = 0; i < maxShown; i++) {
            final JSONObject rep = activeList.get(i);
            View card = bindActiveIncidentCard(inflater, containerResponderActiveIncidents, rep);
            containerResponderActiveIncidents.addView(card);
        }
    }

    private View bindActiveIncidentCard(LayoutInflater inflater, ViewGroup parent, JSONObject rep) {
        View cardView = inflater.inflate(R.layout.item_responder_active_card, parent, false);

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
                                (mName, mEmail) -> loadDashboardData()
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

        if (btnManage != null) {
            btnManage.setText(agencyConfig.primaryCardActionLabel);
            btnManage.setBackgroundTintList(ColorStateList.valueOf(agencyConfig.primaryColor));
            btnManage.setOnClickListener(v -> {
                if (getActivity() instanceof ResponderDashboardActivity) {
                    ((ResponderDashboardActivity) getActivity()).openIncidentWorkbench(rep);
                }
            });
        }

        if (btnNav != null) {
            btnNav.setOnClickListener(v -> {
                if (getActivity() instanceof ResponderDashboardActivity) {
                    ((ResponderDashboardActivity) getActivity()).openIncidentNavigation(rep);
                }
            });
        }

        cardView.setOnClickListener(v -> {
            if (getActivity() instanceof ResponderDashboardActivity) {
                ((ResponderDashboardActivity) getActivity()).openIncidentWorkbench(rep);
            }
        });

        return cardView;
    }
}
