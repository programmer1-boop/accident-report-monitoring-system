package com.example.accidentreportandmonitoringsystem.fragments;

import android.annotation.SuppressLint;
import android.content.res.ColorStateList;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.preference.PreferenceManager;
import android.view.LayoutInflater;
import android.view.MotionEvent;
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
import com.example.accidentreportandmonitoringsystem.maps.ArmsMapTileSources;
import com.example.accidentreportandmonitoringsystem.remote.ApiClient;
import com.example.accidentreportandmonitoringsystem.remote.SessionManager;
import com.example.accidentreportandmonitoringsystem.utils.ResponderAgencyConfig;
import com.example.accidentreportandmonitoringsystem.utils.ResponderMemberAssignmentHelper;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.card.MaterialCardView;
import org.json.JSONArray;
import org.json.JSONObject;
import org.osmdroid.config.Configuration;
import org.osmdroid.util.GeoPoint;
import org.osmdroid.views.MapView;
import org.osmdroid.views.overlay.Marker;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class ResponderHomeFragment extends Fragment {

    private static final GeoPoint VALENCIA_CENTER = new GeoPoint(7.9064, 125.0942);

    private SessionManager sessionManager;
    private ResponderAgencyConfig agencyConfig;

    private View rlHeader;
    private TextView tvAgencyRoleBadge, tvDutyStatusPill, tvResponderHeaderTitle, tvOfficeName;
    private TextView tvResponderHeaderAlertBadge, tvAgencyTagline, tvViewAll;
    private ImageButton ibResponderQuickMap, ibResponderHeaderBell;

    private MaterialCardView[] kpiCards;
    private TextView[] kpiLabels;
    private TextView[] kpiCounts;

    // Head Responder All-Accidents Monitoring Map Views
    private View cardHeadMonitoringMap;
    private FrameLayout flHeadMapBadge;
    private ImageView ivHeadMapBadgeIcon;
    private TextView tvHeadMapSubtitle, tvHeadMapRankBadge, tvHeadMapSelectedHint;
    private TextView tvHeadMapCountAll, tvHeadMapCountPending, tvHeadMapCountActive, tvHeadMapCountResolved;
    private MaterialButton btnOpenHeadFullMap;
    private MapView osmHeadMiniMap;
    private final List<Marker> headMiniMapIncidentMarkers = new ArrayList<>();
    private JSONArray latestCityApiReports = null;

    private LinearLayout containerAgencyOperationsMenu;
    private LinearLayout containerResponderActiveIncidents;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        Configuration.getInstance().load(
                requireContext().getApplicationContext(),
                PreferenceManager.getDefaultSharedPreferences(requireContext().getApplicationContext())
        );
        Configuration.getInstance().setUserAgentValue(requireContext().getPackageName() + "/ARMS-ValenciaCity-1.0");
        java.io.File osmBase = new java.io.File(requireContext().getCacheDir(), "osmdroid");
        java.io.File osmTiles = new java.io.File(osmBase, "tiles");
        if (!osmTiles.exists()) {
            //noinspection ResultOfMethodCallIgnored
            osmTiles.mkdirs();
        }
        Configuration.getInstance().setOsmdroidBasePath(osmBase);
        Configuration.getInstance().setOsmdroidTileCache(osmTiles);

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
        cardHeadMonitoringMap = view.findViewById(R.id.cardHeadMonitoringMap);
        flHeadMapBadge = view.findViewById(R.id.flHeadMapBadge);
        ivHeadMapBadgeIcon = view.findViewById(R.id.ivHeadMapBadgeIcon);
        tvHeadMapSubtitle = view.findViewById(R.id.tvHeadMapSubtitle);
        tvHeadMapRankBadge = view.findViewById(R.id.tvHeadMapRankBadge);
        tvHeadMapSelectedHint = view.findViewById(R.id.tvHeadMapSelectedHint);
        tvHeadMapCountAll = view.findViewById(R.id.tvHeadMapCountAll);
        tvHeadMapCountPending = view.findViewById(R.id.tvHeadMapCountPending);
        tvHeadMapCountActive = view.findViewById(R.id.tvHeadMapCountActive);
        tvHeadMapCountResolved = view.findViewById(R.id.tvHeadMapCountResolved);
        btnOpenHeadFullMap = view.findViewById(R.id.btnOpenHeadFullMap);
        osmHeadMiniMap = view.findViewById(R.id.osmHeadMiniMap);

        containerAgencyOperationsMenu = view.findViewById(R.id.containerAgencyOperationsMenu);
        containerResponderActiveIncidents = view.findViewById(R.id.containerResponderActiveIncidents);

        moveHeadMonitoringMapBelowMetrics(view);
        bindAgencyChrome();
        setupHeadMonitoringMapCard();
        setupHeaderActions();
        loadDashboardData();

        return view;
    }

    @Override
    public void onResume() {
        super.onResume();
        if (osmHeadMiniMap != null) {
            osmHeadMiniMap.onResume();
        }
        agencyConfig = ResponderAgencyConfig.resolve(requireContext());
        bindAgencyChrome();
        setupHeadMonitoringMapCard();
        updateDutyPillVisual();
        loadDashboardData();
    }

    @Override
    public void onPause() {
        super.onPause();
        if (osmHeadMiniMap != null) {
            osmHeadMiniMap.onPause();
        }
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
            if (kpiLabels[i] != null) kpiLabels[i].setTextColor(item.accentColor);
        }
    }

    private void moveHeadMonitoringMapBelowMetrics(View root) {
        if (cardHeadMonitoringMap == null || !(cardHeadMonitoringMap.getParent() instanceof LinearLayout)) return;
        TextView tvLiveQueueTitle = root.findViewById(R.id.tvLiveQueueTitle);
        if (tvLiveQueueTitle == null || !(tvLiveQueueTitle.getParent() instanceof LinearLayout)) return;

        LinearLayout dashboardContent = (LinearLayout) cardHeadMonitoringMap.getParent();
        LinearLayout queueSection = (LinearLayout) tvLiveQueueTitle.getParent();
        if (queueSection.getParent() != dashboardContent) return;
        int insertionIndex = dashboardContent.indexOfChild(queueSection);
        if (insertionIndex < 0) return;

        dashboardContent.removeView(cardHeadMonitoringMap);
        dashboardContent.addView(cardHeadMonitoringMap, insertionIndex);
    }

    @SuppressLint("ClickableViewAccessibility")
    private void setupHeadMonitoringMapCard() {
        if (cardHeadMonitoringMap == null) return;
        boolean isHead = sessionManager.isAgencyHead();
        cardHeadMonitoringMap.setVisibility(isHead ? View.VISIBLE : View.GONE);
        if (!isHead) return;

        if (flHeadMapBadge != null) {
            GradientDrawable circle = new GradientDrawable();
            circle.setShape(GradientDrawable.OVAL);
            circle.setColor(agencyConfig.softSurfaceColor);
            flHeadMapBadge.setBackground(circle);
        }
        if (ivHeadMapBadgeIcon != null) {
            ivHeadMapBadgeIcon.setColorFilter(agencyConfig.primaryColor);
        }
        if (tvHeadMapRankBadge != null) {
            tvHeadMapRankBadge.setText(agencyConfig.agencyCode + " HEAD");
            tvHeadMapRankBadge.setBackgroundTintList(ColorStateList.valueOf(agencyConfig.softSurfaceColor));
            tvHeadMapRankBadge.setTextColor(agencyConfig.primaryColor);
        }
        if (btnOpenHeadFullMap != null) {
            btnOpenHeadFullMap.setBackgroundTintList(ColorStateList.valueOf(agencyConfig.primaryColor));
            btnOpenHeadFullMap.setOnClickListener(v -> {
                if (getActivity() instanceof ResponderDashboardActivity) {
                    ((ResponderDashboardActivity) getActivity()).openAccidentMap();
                }
            });
        }

        if (osmHeadMiniMap != null && osmHeadMiniMap.getOverlays().isEmpty()) {
            osmHeadMiniMap.setTileSource(ArmsMapTileSources.satellite());
            osmHeadMiniMap.getZoomController().setVisibility(org.osmdroid.views.CustomZoomButtonsController.Visibility.NEVER);
            osmHeadMiniMap.setMultiTouchControls(true);
            osmHeadMiniMap.getController().setZoom(14.0);
            osmHeadMiniMap.getController().setCenter(new GeoPoint(agencyConfig.stationLat, agencyConfig.stationLng));

            // Allow smooth panning/zooming inside the parent ScrollView
            osmHeadMiniMap.setOnTouchListener((v, event) -> {
                int action = event.getActionMasked();
                if (action == MotionEvent.ACTION_DOWN || action == MotionEvent.ACTION_MOVE) {
                    v.getParent().requestDisallowInterceptTouchEvent(true);
                } else if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) {
                    v.getParent().requestDisallowInterceptTouchEvent(false);
                }
                return false;
            });

            plotMiniMapStations();
        }
    }

    private void plotMiniMapStations() {
        if (osmHeadMiniMap == null || !isAdded()) return;
        addMiniStationMarker("PNP Valencia Police Station", 7.9048, 125.0978, "#1E3A8A");
        addMiniStationMarker("Philippine Red Cross – Bukidnon", 7.9018, 125.0912, "#B91C1C");
        addMiniStationMarker("BFP Valencia Fire Station", 7.9118, 125.0926, "#C2410C");
        addMiniStationMarker("Valencia Medical Center", 7.9162, 125.0904, "#047857");
    }

    private void addMiniStationMarker(String title, double lat, double lng, String hexColor) {
        Marker m = new Marker(osmHeadMiniMap);
        m.setPosition(new GeoPoint(lat, lng));
        m.setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER);
        m.setTitle(title);
        m.setIcon(buildMiniPinDrawable(Color.parseColor(hexColor), true));
        m.setOnMarkerClickListener((marker, mv) -> {
            if (tvHeadMapSelectedHint != null) {
                tvHeadMapSelectedHint.setText("■ Station: " + title);
            }
            marker.showInfoWindow();
            return true;
        });
        osmHeadMiniMap.getOverlays().add(m);
    }

    private void updateHeadMiniMapIncidents(@Nullable JSONArray apiDispatches) {
        if (!isAdded() || !sessionManager.isAgencyHead() || osmHeadMiniMap == null) return;

        List<JSONObject> allCityAccidents = ResponderAgencyConfig.collectAllCityAccidents(
                sessionManager, latestCityApiReports, apiDispatches
        );

        for (Marker old : headMiniMapIncidentMarkers) {
            osmHeadMiniMap.getOverlays().remove(old);
        }
        headMiniMapIncidentMarkers.clear();

        int pendingCount = 0;
        int activeCount = 0;
        int resolvedCount = 0;
        GeoPoint firstActivePoint = null;

        for (JSONObject r : allCityAccidents) {
            double lat = r.optDouble("latitude", Double.NaN);
            double lng = r.optDouble("longitude", Double.NaN);
            if (Double.isNaN(lat) || Double.isNaN(lng)) {
                lat = VALENCIA_CENTER.getLatitude();
                lng = VALENCIA_CENTER.getLongitude();
            }

            final String ref = r.optString("incident_reference", "RPT");
            final String type = ResponderAgencyConfig.formatIncidentType(r.optString("incident_type", "ROAD_ACCIDENT"));
            final String status = ResponderAgencyConfig.normalizeStatus(r.optString("current_status", r.optString("status", "PENDING")));
            final String addr = r.optString("landmark_address", "Valencia City, Bukidnon");

            int pinColor;
            if ("RESOLVED".equals(status) || "COMPLETED".equals(status) || "ARCHIVED".equals(status)) {
                resolvedCount++;
                pinColor = Color.parseColor("#16865C");
            } else if ("PENDING".equals(status) || "SUBMITTED".equals(status) || "UNDER_REVIEW".equals(status)) {
                pendingCount++;
                pinColor = Color.parseColor("#D97706");
                if (firstActivePoint == null) firstActivePoint = new GeoPoint(lat, lng);
            } else if (!"REJECTED".equals(status) && !"CANCELLED".equals(status)) {
                activeCount++;
                pinColor = Color.parseColor("#DC2626");
                if (firstActivePoint == null) firstActivePoint = new GeoPoint(lat, lng);
            } else {
                continue;
            }

            Marker marker = new Marker(osmHeadMiniMap);
            marker.setPosition(new GeoPoint(lat, lng));
            marker.setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER);
            marker.setTitle("#" + ref + " • " + type);
            marker.setSnippet(status.replace("_", " ") + " • " + addr);
            marker.setIcon(buildMiniPinDrawable(pinColor, false));
            marker.setOnMarkerClickListener((mk, mv) -> {
                if (tvHeadMapSelectedHint != null) {
                    tvHeadMapSelectedHint.setText("📍 #" + ref + " • " + type + " [" + status.replace("_", " ") + "] — " + addr);
                }
                mk.showInfoWindow();
                return true;
            });

            osmHeadMiniMap.getOverlays().add(marker);
            headMiniMapIncidentMarkers.add(marker);
        }

        int totalMonitored = pendingCount + activeCount + resolvedCount;
        if (tvHeadMapCountAll != null) tvHeadMapCountAll.setText("All: " + totalMonitored);
        if (tvHeadMapCountPending != null) tvHeadMapCountPending.setText("Pending: " + pendingCount);
        if (tvHeadMapCountActive != null) tvHeadMapCountActive.setText("Active: " + activeCount);
        if (tvHeadMapCountResolved != null) tvHeadMapCountResolved.setText("Done: " + resolvedCount);
        if (tvHeadMapSubtitle != null) {
            tvHeadMapSubtitle.setText("Satellite imagery • " + totalMonitored + " accident(s) monitored");
        }

        if (firstActivePoint != null) {
            osmHeadMiniMap.getController().setCenter(firstActivePoint);
        }
        osmHeadMiniMap.invalidate();
    }

    private Drawable buildMiniPinDrawable(int fillColor, boolean isSquareStation) {
        float density = getResources().getDisplayMetrics().density;
        int sizePx = Math.round((isSquareStation ? 20 : 22) * density);
        Bitmap bmp = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bmp);

        Paint borderPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        borderPaint.setColor(Color.WHITE);
        borderPaint.setStyle(Paint.Style.FILL);

        Paint fillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        fillPaint.setColor(fillColor);
        fillPaint.setStyle(Paint.Style.FILL);

        float stroke = 2.5f * density;
        if (isSquareStation) {
            float r = 5f * density;
            canvas.drawRoundRect(0, 0, sizePx, sizePx, r, r, borderPaint);
            canvas.drawRoundRect(stroke, stroke, sizePx - stroke, sizePx - stroke, r / 1.5f, r / 1.5f, fillPaint);
        } else {
            float half = sizePx / 2f;
            canvas.drawCircle(half, half, half, borderPaint);
            canvas.drawCircle(half, half, half - stroke, fillPaint);
        }
        return new BitmapDrawable(getResources(), bmp);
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
        if (sessionManager.isAgencyHead() && token != null && !token.startsWith("arms_instant_token_") && !token.startsWith("arms_fallback_token_")) {
            ApiClient.get("/reports", token, new ApiClient.ApiCallback() {
                @Override
                public void onSuccess(JSONObject response) {
                    if (!isAdded()) return;
                    JSONArray arr = response.optJSONArray("reports");
                    if (arr == null) arr = response.optJSONArray("incidents");
                    latestCityApiReports = arr;
                    updateHeadMiniMapIncidents(null);
                }

                @Override
                public void onError(int statusCode, String errorMessage) {}
            });
        }

        if (token != null && !token.startsWith("arms_instant_token_") && !token.startsWith("arms_fallback_token_")) {
            new IncidentRepository().getResponderDispatches(token, true, new ApiClient.ApiCallback() {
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
                kpiCounts[i].setText(String.format(Locale.getDefault(), "%d", counts[i]));
            }
        }

        // 2. Update Head Responder All-Accidents Live Mini-Map
        updateHeadMiniMapIncidents(apiDispatches);

        // 3. Update Header Bell & Bottom Nav Badge
        int activeCount = activeList.size();
        if (tvResponderHeaderAlertBadge != null) {
            tvResponderHeaderAlertBadge.setText(activeCount > 99 ? "99" : String.valueOf(activeCount));
            tvResponderHeaderAlertBadge.setVisibility(activeCount > 0 ? View.VISIBLE : View.GONE);
        }
        if (getActivity() instanceof ResponderDashboardActivity) {
            ((ResponderDashboardActivity) getActivity()).updateBottomAlertBadge(apiDispatches);
        }

        // 4. Render Exact Agency Operational Menu (Sections 6-9)
        renderOperationsMenu(allWithHistory, activeCount, apiDispatches);

        // 5. Render Live Active Dispatches Feed
        renderActiveFeed(activeList);
    }

    private void renderOperationsMenu(List<JSONObject> allWithHistory, int activeAlertCount, @Nullable JSONArray apiDispatches) {
        if (containerAgencyOperationsMenu == null || !isAdded()) return;
        containerAgencyOperationsMenu.removeAllViews();

        List<ResponderAgencyConfig.MenuItemConfig> items = new ArrayList<>(agencyConfig.menuItems);
        if (sessionManager.isAgencyHead()) {
            // Upgrade the Accident Map row for Head Responders and place Team Roster + All-Accidents Map at top
            for (int idx = items.size() - 1; idx >= 0; idx--) {
                if (ResponderAgencyConfig.ACTION_MAP.equals(items.get(idx).actionOrFilter)) {
                    items.remove(idx);
                }
            }
            items.add(0, new ResponderAgencyConfig.MenuItemConfig(
                    "All-Accidents Monitoring Map",
                    "Monitor all Valencia City accidents, routes & team assignments",
                    ResponderAgencyConfig.ACTION_MAP,
                    R.drawable.ic_responder_map,
                    Color.parseColor("#E0F2FE"),
                    Color.parseColor("#0284C7")
            ));
            items.add(0, new ResponderAgencyConfig.MenuItemConfig(
                    "Team Members & Head Accounts",
                    "Create member or head accounts & assign reports",
                    ResponderAgencyConfig.ACTION_TEAM_MEMBERS,
                    R.drawable.ic_user,
                    agencyConfig.softSurfaceColor,
                    agencyConfig.primaryColor
            ));
        }

        int totalCityAccidentsCount = ResponderAgencyConfig.collectAllCityAccidents(
                sessionManager, latestCityApiReports, apiDispatches
        ).size();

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
            } else if (ResponderAgencyConfig.ACTION_MAP.equals(item.actionOrFilter)) {
                badgeCount = sessionManager.isAgencyHead() ? totalCityAccidentsCount : allWithHistory.size();
                showBadge = badgeCount > 0;
            } else if (ResponderAgencyConfig.ACTION_HISTORY.equals(item.actionOrFilter)) {
                badgeCount = agencyConfig.countForFilter(allWithHistory, ResponderAgencyConfig.FILTER_COMPLETED)
                        + agencyConfig.countForFilter(allWithHistory, ResponderAgencyConfig.FILTER_REFERRED);
                showBadge = badgeCount > 0;
            } else if (ResponderAgencyConfig.ACTION_ALERTS.equals(item.actionOrFilter)) {
                badgeCount = activeAlertCount;
                showBadge = badgeCount > 0;
            } else {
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
            if (tvEmptyTitle != null) {
                tvEmptyTitle.setText(sessionManager.isAgencyHead()
                        ? "All Clear • No Active Dispatches"
                        : "No Assigned Reports Yet");
            }
            if (tvEmptySub != null) {
                tvEmptySub.setText(sessionManager.isAgencyHead()
                        ? "No pending or ongoing incidents for " + agencyConfig.fullAgencyName + " right now."
                        : "Only accident reports assigned to your responder account appear here.");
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
            tvInjured.setBackgroundTintList(ColorStateList.valueOf(Color.parseColor(injured > 0 ? "#FEE2E2" : "#F1F5F9")));
            tvInjured.setTextColor(Color.parseColor(injured > 0 ? "#B91C1C" : "#334155"));
        }

        if (tvAssigned != null) {
            String assignedUnits = rep.optString("assigned_responders", "").trim();
            tvAssigned.setText("Agency: " + (assignedUnits.isEmpty() ? agencyConfig.agencyCode : assignedUnits));
        }

        if (tvAssignedMemberBadge != null) {
            String memberName = ResponderMemberAssignmentHelper.extractAssignedMemberName(rep, sessionManager, agencyConfig.agencyCode);
            if (!memberName.isEmpty()) {
                boolean isMe = memberName.equalsIgnoreCase(sessionManager.getUserName());
                tvAssignedMemberBadge.setText(isMe ? "★ You: " + memberName : memberName);
                tvAssignedMemberBadge.setBackgroundTintList(ColorStateList.valueOf(Color.parseColor(isMe ? "#DCFCE7" : "#EFF6FF")));
                tvAssignedMemberBadge.setTextColor(Color.parseColor(isMe ? "#166534" : "#1E3A8A"));
            } else {
                tvAssignedMemberBadge.setText(sessionManager.isAgencyHead() ? "Unassigned • Assign" : "Unassigned");
                tvAssignedMemberBadge.setBackgroundTintList(ColorStateList.valueOf(Color.parseColor("#F1F5F9")));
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
