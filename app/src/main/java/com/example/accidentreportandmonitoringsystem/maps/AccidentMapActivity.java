package com.example.accidentreportandmonitoringsystem.maps;

import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.res.ColorStateList;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.Drawable;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.preference.PreferenceManager;
import android.view.View;
import android.widget.ImageButton;
import android.widget.TextView;
import android.widget.Toast;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.content.res.AppCompatResources;
import androidx.core.app.ActivityCompat;
import androidx.core.graphics.drawable.DrawableCompat;
import com.example.accidentreportandmonitoringsystem.IncidentLocationActivity;
import com.example.accidentreportandmonitoringsystem.R;
import com.example.accidentreportandmonitoringsystem.ResponderStatusUpdateActivity;
import com.example.accidentreportandmonitoringsystem.data.repository.IncidentRepository;
import com.example.accidentreportandmonitoringsystem.location.LocationHelper;
import com.example.accidentreportandmonitoringsystem.remote.ApiClient;
import com.example.accidentreportandmonitoringsystem.remote.SessionManager;
import com.example.accidentreportandmonitoringsystem.utils.ResponderAgencyConfig;
import com.example.accidentreportandmonitoringsystem.utils.ResponderMemberAssignmentHelper;
import com.google.android.material.button.MaterialButton;
import org.json.JSONArray;
import org.json.JSONObject;
import org.osmdroid.config.Configuration;
import org.osmdroid.util.BoundingBox;
import org.osmdroid.util.GeoPoint;
import org.osmdroid.views.MapView;
import org.osmdroid.views.overlay.Marker;
import org.osmdroid.views.overlay.Polyline;
import org.osmdroid.views.overlay.compass.CompassOverlay;
import org.osmdroid.views.overlay.compass.InternalCompassOrientationProvider;
import org.osmdroid.views.overlay.gestures.RotationGestureOverlay;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Full-Screen All-Accidents Command & Monitoring Map powered by OSMDroid.
 * Used by all 4 Head Responders (PNP, Red Cross, Fire Station, Medical Center), Responders, and Super Admin
 * to monitor all Valencia City accidents in real time, filter by status, assign field members, open cases, and navigate.
 */
public class AccidentMapActivity extends AppCompatActivity {

    private static final int REQ_LOCATION_PERM = 4102;
    private static final GeoPoint VALENCIA_CENTER = new GeoPoint(7.9064, 125.0942);

    private static final String FILTER_ALL = "ALL";
    private static final String FILTER_PENDING = "PENDING";
    private static final String FILTER_ACTIVE = "ACTIVE";
    private static final String FILTER_RESOLVED = "RESOLVED";
    private static final String FILTER_MY_AGENCY = "MY_AGENCY";

    private MapView mapView;
    private SessionManager sessionManager;
    private ResponderAgencyConfig agencyConfig;
    private boolean isCitizenRole = false;
    private boolean isResponderRole = false;
    private boolean isMemberResponder = false;

    private View rlHeader;
    private TextView tvTitle, tvSubtitle, tvSelectedTitle, tvSelectedStatusPill, tvSelectedDetails, tvSelectedAssignee;
    private TextView chipAll, chipPending, chipActive, chipResolved, chipMyAgency;
    private MaterialButton btnOpenCase, btnAssignMember, btnOpenRoute;
    private String activeFilter = FILTER_ALL;

    private final List<Marker> dynamicIncidentMarkers = new ArrayList<>();
    private final List<JSONObject> cachedAllIncidents = new ArrayList<>();
    private JSONArray latestApiReports = null;
    private JSONArray latestApiDispatches = null;

    private Marker userGpsMarker = null;
    private Polyline activeRouteLine = null;
    private final ExecutorService routeExecutor = Executors.newSingleThreadExecutor();
    private final Handler liveRefreshHandler = new Handler(Looper.getMainLooper());
    private final Runnable liveRefreshRunnable = new Runnable() {
        @Override
        public void run() {
            loadIncidentPinsFromApi(false);
            liveRefreshHandler.postDelayed(this, 12000);
        }
    };

    private double currentUserLat = VALENCIA_CENTER.getLatitude();
    private double currentUserLng = VALENCIA_CENTER.getLongitude();
    private double selectedLat = VALENCIA_CENTER.getLatitude();
    private double selectedLng = VALENCIA_CENTER.getLongitude();
    private String selectedRef = "";
    private JSONObject selectedIncidentObj = null;
    private boolean hasAutoSelectedInitialPin = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        Configuration.getInstance().load(getApplicationContext(), PreferenceManager.getDefaultSharedPreferences(getApplicationContext()));
        Configuration.getInstance().setUserAgentValue(getPackageName() + "/ARMS-ValenciaCity-1.0");
        java.io.File osmBase = new java.io.File(getCacheDir(), "osmdroid");
        java.io.File osmTiles = new java.io.File(osmBase, "tiles");
        if (!osmTiles.exists()) {
            //noinspection ResultOfMethodCallIgnored
            osmTiles.mkdirs();
        }
        Configuration.getInstance().setOsmdroidBasePath(osmBase);
        Configuration.getInstance().setOsmdroidTileCache(osmTiles);

        setContentView(R.layout.activity_accident_map);

        sessionManager = new SessionManager(this);
        agencyConfig = ResponderAgencyConfig.resolve(this);
        String role = sessionManager.getUserRole();
        isCitizenRole = "CITIZEN".equalsIgnoreCase(role);
        boolean isAdminRole = "SUPER_ADMIN".equalsIgnoreCase(role) || "ADMIN".equalsIgnoreCase(role);
        isResponderRole = !isCitizenRole && !isAdminRole;
        isMemberResponder = isResponderRole && !sessionManager.isAgencyHead();

        if (isResponderRole) {
            currentUserLat = agencyConfig.stationLat;
            currentUserLng = agencyConfig.stationLng;
        }

        rlHeader = findViewById(R.id.rlAccidentMapHeader);
        mapView = findViewById(R.id.osmMapView);
        tvTitle = findViewById(R.id.tvAccidentMapTitle);
        tvSubtitle = findViewById(R.id.tvAccidentMapSubtitle);
        tvSelectedTitle = findViewById(R.id.tvSelectedPinTitle);
        tvSelectedStatusPill = findViewById(R.id.tvSelectedPinStatusPill);
        tvSelectedDetails = findViewById(R.id.tvSelectedPinDetails);
        tvSelectedAssignee = findViewById(R.id.tvSelectedPinAssignee);

        chipAll = findViewById(R.id.chipFilterAll);
        chipPending = findViewById(R.id.chipFilterPending);
        chipActive = findViewById(R.id.chipFilterActive);
        chipResolved = findViewById(R.id.chipFilterResolved);
        chipMyAgency = findViewById(R.id.chipFilterMyAgency);

        btnOpenCase = findViewById(R.id.btnMapOpenCase);
        btnAssignMember = findViewById(R.id.btnMapAssignMember);
        btnOpenRoute = findViewById(R.id.btnOpenTurnByTurn);

        applyRoleBranding();
        setupNativeMap();
        setupFilterChips();

        ImageButton ibBack = findViewById(R.id.ibAccidentMapBack);
        if (ibBack != null) ibBack.setOnClickListener(v -> finish());

        MaterialButton btnRefresh = findViewById(R.id.btnRefreshMapPins);
        if (btnRefresh != null) {
            btnRefresh.setOnClickListener(v -> {
                Toast.makeText(this, "Refreshing live Valencia City accident pins...", Toast.LENGTH_SHORT).show();
                loadIncidentPinsFromApi(true);
            });
        }

        MaterialButton btnFitAll = findViewById(R.id.btnFitAllPins);
        if (btnFitAll != null) {
            btnFitAll.setOnClickListener(v -> fitAllMarkersInView());
        }

        MaterialButton btnCenterGps = findViewById(R.id.btnCenterMyGps);
        if (btnCenterGps != null) {
            btnCenterGps.setOnClickListener(v -> centerOnDeviceLocation(true));
        }

        if (btnOpenCase != null) {
            btnOpenCase.setOnClickListener(v -> {
                if (selectedIncidentObj != null) {
                    openResponderCaseWorkbench(selectedIncidentObj);
                }
            });
        }

        if (btnAssignMember != null) {
            btnAssignMember.setOnClickListener(v -> {
                if (selectedIncidentObj != null && !selectedRef.isEmpty()) {
                    ResponderMemberAssignmentHelper.showAssignMemberDialog(
                            this,
                            selectedRef,
                            agencyConfig,
                            (mName, mEmail) -> bindSelectedIncidentSheet(selectedIncidentObj)
                    );
                }
            });
        }

        if (btnOpenRoute != null) {
            btnOpenRoute.setOnClickListener(v -> {
                Intent intent = new Intent(this, IncidentLocationActivity.class);
                intent.putExtra("is_dispatcher_map", true);
                intent.putExtra("auto_start_navigation", true);
                intent.putExtra("incident_lat", selectedLat);
                intent.putExtra("incident_lng", selectedLng);
                intent.putExtra("station_lat", currentUserLat);
                intent.putExtra("station_lng", currentUserLng);
                if (!selectedRef.isEmpty()) {
                    intent.putExtra("incident_ref", selectedRef);
                }
                if (selectedIncidentObj != null) {
                    intent.putExtra("incident_type", selectedIncidentObj.optString("incident_type", "EMERGENCY"));
                    intent.putExtra("address", selectedIncidentObj.optString("landmark_address", "Valencia City, Bukidnon"));
                }
                startActivity(intent);
            });
        }

        plotValenciaAgencyStations();
        centerOnDeviceLocation(false);
        loadIncidentPinsFromApi(true);
    }

    private void applyRoleBranding() {
        int headerColor = isResponderRole ? agencyConfig.primaryColor : Color.parseColor("#0F2442");
        if (rlHeader != null) {
            rlHeader.setBackgroundColor(headerColor);
        }
        getWindow().setStatusBarColor(headerColor);

        if (tvTitle != null) {
            if (isCitizenRole) {
                tvTitle.setText("Community Incidents Map");
            } else if (isMemberResponder) {
                tvTitle.setText(agencyConfig.agencyCode + " • My Assigned Map");
            } else if (isResponderRole) {
                tvTitle.setText(agencyConfig.agencyCode + " • All-Accidents Monitor");
            } else {
                tvTitle.setText("All-Accidents Monitoring Map");
            }
        }

        if (chipMyAgency != null && isResponderRole) {
            if (isMemberResponder) {
                chipMyAgency.setVisibility(View.GONE);
            } else {
                chipMyAgency.setVisibility(View.VISIBLE);
                chipMyAgency.setText(agencyConfig.agencyCode + " Cases");
            }
        }

        if (btnOpenCase != null && isResponderRole) {
            btnOpenCase.setBackgroundTintList(ColorStateList.valueOf(agencyConfig.primaryColor));
            btnOpenCase.setText(agencyConfig.primaryCardActionLabel);
        }
        if (btnAssignMember != null && isResponderRole) {
            btnAssignMember.setTextColor(agencyConfig.primaryColor);
            btnAssignMember.setStrokeColor(ColorStateList.valueOf(agencyConfig.softBorderColor));
        }
    }

    private void setupFilterChips() {
        View.OnClickListener listener = v -> {
            int id = v.getId();
            if (id == R.id.chipFilterPending) activeFilter = FILTER_PENDING;
            else if (id == R.id.chipFilterActive) activeFilter = FILTER_ACTIVE;
            else if (id == R.id.chipFilterResolved) activeFilter = FILTER_RESOLVED;
            else if (id == R.id.chipFilterMyAgency) activeFilter = FILTER_MY_AGENCY;
            else activeFilter = FILTER_ALL;

            updateFilterChipStyles();
            renderFilteredMarkers();
        };

        if (chipAll != null) chipAll.setOnClickListener(listener);
        if (chipPending != null) chipPending.setOnClickListener(listener);
        if (chipActive != null) chipActive.setOnClickListener(listener);
        if (chipResolved != null) chipResolved.setOnClickListener(listener);
        if (chipMyAgency != null) chipMyAgency.setOnClickListener(listener);
        updateFilterChipStyles();
    }

    private void updateFilterChipStyles() {
        int primaryActive = isResponderRole ? agencyConfig.primaryColor : Color.parseColor("#0F2442");
        styleChip(chipAll, FILTER_ALL.equals(activeFilter), primaryActive, Color.parseColor("#F1F5F9"), Color.parseColor("#334155"));
        styleChip(chipPending, FILTER_PENDING.equals(activeFilter), Color.parseColor("#D97706"), Color.parseColor("#FFFBEB"), Color.parseColor("#B45309"));
        styleChip(chipActive, FILTER_ACTIVE.equals(activeFilter), Color.parseColor("#DC2626"), Color.parseColor("#FEF2F2"), Color.parseColor("#DC2626"));
        styleChip(chipResolved, FILTER_RESOLVED.equals(activeFilter), Color.parseColor("#16865C"), Color.parseColor("#ECFDF5"), Color.parseColor("#15803D"));
        styleChip(chipMyAgency, FILTER_MY_AGENCY.equals(activeFilter), primaryActive, Color.parseColor("#EFF6FF"), primaryActive);
    }

    private void styleChip(@Nullable TextView chip, boolean selected, int activeBg, int idleBg, int idleText) {
        if (chip == null) return;
        chip.setBackgroundTintList(ColorStateList.valueOf(selected ? activeBg : idleBg));
        chip.setTextColor(selected ? Color.WHITE : idleText);
    }

    private void setupNativeMap() {
        if (mapView == null) return;
        mapView.setTileSource(ArmsMapTileSources.satellite());
        mapView.setMultiTouchControls(true);
        mapView.getController().setZoom(14.5);
        mapView.getController().setCenter(new GeoPoint(currentUserLat, currentUserLng));

        RotationGestureOverlay rotationOverlay = new RotationGestureOverlay(mapView);
        rotationOverlay.setEnabled(true);
        mapView.getOverlays().add(rotationOverlay);

        CompassOverlay compassOverlay = new CompassOverlay(this, new InternalCompassOrientationProvider(this), mapView);
        compassOverlay.enableCompass();
        mapView.getOverlays().add(compassOverlay);
    }

    private void plotValenciaAgencyStations() {
        if (mapView == null) return;
        addStationPin("PNP Valencia City Police Station", "Law Enforcement • (088) 828-1221", 7.9048, 125.0978, "#1E3A8A", R.drawable.ic_shield);
        addStationPin("Philippine Red Cross – Bukidnon Chapter", "Emergency Medical • (088) 828-1234", 7.9018, 125.0912, "#B91C1C", R.drawable.ic_responder_medical);
        addStationPin("Valencia City Fire Station (BFP)", "Rescue & Hazard Mitigation • (088) 828-1119", 7.9118, 125.0926, "#C2410C", R.drawable.ic_responder_fire);
        addStationPin("Valencia Medical Center", "Receiving ER Hospital • (088) 828-5555", 7.9162, 125.0904, "#047857", R.drawable.ic_responder_hospital);
    }

    private void addStationPin(String name, String subtitle, double lat, double lng, String hexColor, int iconRes) {
        Marker m = new Marker(mapView);
        m.setPosition(new GeoPoint(lat, lng));
        m.setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER);
        m.setTitle(name);
        m.setSnippet(subtitle);
        m.setIcon(buildAgencyPinDrawable(Color.parseColor(hexColor), iconRes));
        m.setOnMarkerClickListener((marker, mv) -> {
            selectedRef = "";
            selectedIncidentObj = null;
            selectedLat = lat;
            selectedLng = lng;
            if (tvSelectedTitle != null) tvSelectedTitle.setText("■ " + name);
            if (tvSelectedStatusPill != null) tvSelectedStatusPill.setVisibility(View.GONE);
            if (tvSelectedAssignee != null) tvSelectedAssignee.setVisibility(View.GONE);
            if (btnOpenCase != null) btnOpenCase.setVisibility(View.GONE);
            if (btnAssignMember != null) btnAssignMember.setVisibility(View.GONE);
            if (tvSelectedDetails != null) {
                tvSelectedDetails.setText(String.format(Locale.US, "%s • (%.4f, %.4f)", subtitle, lat, lng));
            }
            marker.showInfoWindow();
            drawRoadRoutePolyline(currentUserLat, currentUserLng, lat, lng);
            return true;
        });
        mapView.getOverlays().add(m);
    }

    private void centerOnDeviceLocation(boolean animateToUser) {
        if (!LocationHelper.hasLocationPermission(this)) {
            if (animateToUser) {
                ActivityCompat.requestPermissions(
                        this,
                        new String[]{Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION},
                        REQ_LOCATION_PERM
                );
            }
            return;
        }
        LocationHelper.acquireCurrentLocation(this, (lat, lng, acc) -> {
            boolean nearValencia = (lat >= 7.75 && lat <= 8.05 && lng >= 124.95 && lng <= 125.25);
            if (nearValencia) {
                currentUserLat = lat;
                currentUserLng = lng;
            } else if (!isResponderRole) {
                currentUserLat = VALENCIA_CENTER.getLatitude();
                currentUserLng = VALENCIA_CENTER.getLongitude();
            }

            if (mapView == null) return;
            GeoPoint pt = new GeoPoint(currentUserLat, currentUserLng);
            if (userGpsMarker == null) {
                userGpsMarker = new Marker(mapView);
                userGpsMarker.setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER);
                userGpsMarker.setTitle(isResponderRole ? agencyConfig.agencyCode + " Unit Location" : "My Current Location");
                userGpsMarker.setIcon(isResponderRole
                        ? buildAgencyPinDrawable(agencyConfig.primaryColor, getAgencyMapIcon(agencyConfig.agencyType))
                        : buildPinDrawable(Color.parseColor("#2563EB"), false));
                mapView.getOverlays().add(userGpsMarker);
            }
            userGpsMarker.setPosition(pt);
            if (animateToUser) {
                mapView.getController().animateTo(pt, 16.0, 600L);
                Toast.makeText(this, "Centered (" + String.format(Locale.US, "%.4f, %.4f", currentUserLat, currentUserLng) + ")", Toast.LENGTH_SHORT).show();
            }
            mapView.invalidate();
        });
    }

    private void loadIncidentPinsFromApi(boolean allowFitCamera) {
        String token = sessionManager.getAuthToken();

        // Immediately render merged local/global cache so pins appear with 0ms latency
        rebuildIncidentCacheAndRender(allowFitCamera);

        if (token == null || token.trim().isEmpty() || token.startsWith("arms_offline_")
                || token.startsWith("arms_instant_token_") || token.startsWith("arms_fallback_token_")) {
            return;
        }

        if (!isMemberResponder) {
            String primaryEndpoint = isCitizenRole ? "/reports/public-map" : "/reports";
            ApiClient.get(primaryEndpoint, token, new ApiClient.ApiCallback() {
                @Override
                public void onSuccess(JSONObject response) {
                    if (isFinishing() || isDestroyed()) return;
                    JSONArray arr = response.optJSONArray("reports");
                    if (arr == null) arr = response.optJSONArray("incidents");
                    latestApiReports = arr;
                    rebuildIncidentCacheAndRender(false);
                }

                @Override
                public void onError(int statusCode, String errorMessage) {
                    if (isCitizenRole && !isFinishing() && !isDestroyed()) {
                        Toast.makeText(AccidentMapActivity.this,
                                "Could not load community incidents: " + errorMessage,
                                Toast.LENGTH_LONG).show();
                    }
                }
            });
        }

        if (isResponderRole) {
            new IncidentRepository().getResponderDispatches(token, true, new ApiClient.ApiCallback() {
                @Override
                public void onSuccess(JSONObject response) {
                    if (isFinishing() || isDestroyed()) return;
                    latestApiDispatches = response.optJSONArray("dispatches");
                    rebuildIncidentCacheAndRender(false);
                }

                @Override
                public void onError(int statusCode, String errorMessage) {}
            });
        }
    }

    private void rebuildIncidentCacheAndRender(boolean allowFitCamera) {
        cachedAllIncidents.clear();
        if (isCitizenRole) {
            JSONArray[] citizenSources = new JSONArray[]{latestApiReports, sessionManager.getLocalReportsForCurrentUser()};
            java.util.Set<String> seen = new java.util.HashSet<>();
            for (JSONArray arr : citizenSources) {
                if (arr == null) continue;
                for (int i = 0; i < arr.length(); i++) {
                    JSONObject r = arr.optJSONObject(i);
                    if (r == null) continue;
                    String ref = r.optString("incident_reference", r.optString("report_id", "")).trim();
                    if (!ref.isEmpty() && !seen.contains(ref)) {
                        seen.add(ref);
                        cachedAllIncidents.add(r);
                    }
                }
            }
        } else if (isMemberResponder) {
            cachedAllIncidents.addAll(
                    agencyConfig.collectVisibleReports(sessionManager, latestApiDispatches, true)
            );
        } else {
            cachedAllIncidents.addAll(
                    ResponderAgencyConfig.collectAllCityAccidents(sessionManager, latestApiReports, latestApiDispatches)
            );
        }

        int pendingCount = 0;
        int activeCount = 0;
        int resolvedCount = 0;
        for (JSONObject r : cachedAllIncidents) {
            String st = classifyBucket(r);
            if (FILTER_RESOLVED.equals(st)) resolvedCount++;
            else if (FILTER_PENDING.equals(st)) pendingCount++;
            else if (FILTER_ACTIVE.equals(st)) activeCount++;
        }

        int totalValid = pendingCount + activeCount + resolvedCount;
        if (chipAll != null) chipAll.setText("All (" + totalValid + ")");
        if (chipPending != null) chipPending.setText("● Pending (" + pendingCount + ")");
        if (chipActive != null) chipActive.setText("● Active (" + activeCount + ")");
        if (chipResolved != null) chipResolved.setText("● Resolved (" + resolvedCount + ")");

        renderFilteredMarkers();

        if (allowFitCamera && !dynamicIncidentMarkers.isEmpty() && !hasAutoSelectedInitialPin) {
            hasAutoSelectedInitialPin = true;
            fitAllMarkersInView();
        }
    }

    private String classifyBucket(JSONObject r) {
        String status = ResponderAgencyConfig.normalizeStatus(r.optString("current_status", r.optString("status", "PENDING")));
        if ("REJECTED".equals(status) || "CANCELLED".equals(status)) {
            return "IGNORED";
        }
        if ("RESOLVED".equals(status) || "COMPLETED".equals(status) || "ARCHIVED".equals(status)) {
            return FILTER_RESOLVED;
        }
        if ("PENDING".equals(status) || "SUBMITTED".equals(status) || "UNDER_REVIEW".equals(status)) {
            return FILTER_PENDING;
        }
        return FILTER_ACTIVE;
    }

    private boolean matchesActiveMapFilter(JSONObject r) {
        String bucket = classifyBucket(r);
        if ("IGNORED".equals(bucket)) return false;
        if (FILTER_ALL.equals(activeFilter)) return true;
        if (FILTER_MY_AGENCY.equals(activeFilter)) {
            return agencyConfig.belongsToAgency(r, false);
        }
        return activeFilter.equals(bucket);
    }

    private void renderFilteredMarkers() {
        if (mapView == null) return;

        for (Marker old : dynamicIncidentMarkers) {
            mapView.getOverlays().remove(old);
        }
        dynamicIncidentMarkers.clear();

        int shown = 0;
        JSONObject firstPriorityIncident = null;

        for (final JSONObject r : cachedAllIncidents) {
            if (!matchesActiveMapFilter(r)) continue;

            double lat = r.optDouble("latitude", Double.NaN);
            double lng = r.optDouble("longitude", Double.NaN);
            if (Double.isNaN(lat) || Double.isNaN(lng)) {
                lat = VALENCIA_CENTER.getLatitude();
                lng = VALENCIA_CENTER.getLongitude();
            }

            final double finalLat = lat;
            final double finalLng = lng;
            final String ref = r.optString("incident_reference", r.optString("report_id", "RPT"));
            final String type = ResponderAgencyConfig.formatIncidentType(r.optString("incident_type", "ROAD_ACCIDENT"));
            final String status = ResponderAgencyConfig.normalizeStatus(r.optString("current_status", r.optString("status", "PENDING")));
            final String addr = r.optString("landmark_address", "Valencia City, Bukidnon");
            final int injured = ResponderAgencyConfig.extractInjuredCount(r);

            String bucket = classifyBucket(r);
            int pinColor;
            if (FILTER_RESOLVED.equals(bucket)) {
                pinColor = Color.parseColor("#16865C");
            } else if (FILTER_PENDING.equals(bucket)) {
                pinColor = Color.parseColor("#D97706");
                if (firstPriorityIncident == null) firstPriorityIncident = r;
            } else {
                pinColor = Color.parseColor("#DC2626");
                if (firstPriorityIncident == null) firstPriorityIncident = r;
            }
            if (firstPriorityIncident == null) firstPriorityIncident = r;

            Marker m = new Marker(mapView);
            double markerLat = isCitizenRole ? Math.round(finalLat * 1000.0) / 1000.0 : finalLat;
            double markerLng = isCitizenRole ? Math.round(finalLng * 1000.0) / 1000.0 : finalLng;
            m.setPosition(new GeoPoint(markerLat, markerLng));
            m.setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER);
            m.setTitle(isCitizenRole ? type : "#" + ref + " — " + type);
            m.setSnippet(isCitizenRole
                    ? status.replace("_", " ") + " • Approximate location"
                    : status.replace("_", " ") + " • " + addr + " (Injured: " + injured + ")");
            m.setIcon(buildPinDrawable(pinColor, false));
            m.setOnMarkerClickListener((marker, mv) -> {
                selectedRef = ref;
                selectedLat = markerLat;
                selectedLng = markerLng;
                selectedIncidentObj = r;
                bindSelectedIncidentSheet(r);
                marker.showInfoWindow();
                drawRoadRoutePolyline(currentUserLat, currentUserLng, markerLat, markerLng);
                return true;
            });

            mapView.getOverlays().add(m);
            dynamicIncidentMarkers.add(m);
            shown++;
        }

        if (tvSubtitle != null) {
            if (isCitizenRole) {
                tvSubtitle.setText("Community incidents + your reports • " + shown + " approximate pin(s)");
            } else if (isMemberResponder) {
                tvSubtitle.setText("Assigned to you • " + shown + " report pin(s) • 4 stations");
            } else {
                tvSubtitle.setText("Satellite imagery • " + shown + " accident pin(s) • 4 stations");
            }
        }

        if (shown == 0 && isMemberResponder) {
            selectedIncidentObj = null;
            selectedRef = "";
            if (tvSelectedTitle != null) tvSelectedTitle.setText("No Assigned Reports Yet");
            if (tvSelectedStatusPill != null) tvSelectedStatusPill.setVisibility(View.GONE);
            if (tvSelectedAssignee != null) tvSelectedAssignee.setVisibility(View.GONE);
            if (btnOpenCase != null) btnOpenCase.setVisibility(View.GONE);
            if (btnAssignMember != null) btnAssignMember.setVisibility(View.GONE);
            if (tvSelectedDetails != null) {
                tvSelectedDetails.setText("Only accident reports assigned to your responder account appear on your map.");
            }
        } else if (selectedIncidentObj == null && firstPriorityIncident != null) {
            selectedIncidentObj = firstPriorityIncident;
            selectedRef = firstPriorityIncident.optString("incident_reference", firstPriorityIncident.optString("report_id", ""));
            double latitude = firstPriorityIncident.optDouble("latitude", VALENCIA_CENTER.getLatitude());
            double longitude = firstPriorityIncident.optDouble("longitude", VALENCIA_CENTER.getLongitude());
            selectedLat = isCitizenRole ? Math.round(latitude * 1000.0) / 1000.0 : latitude;
            selectedLng = isCitizenRole ? Math.round(longitude * 1000.0) / 1000.0 : longitude;
            bindSelectedIncidentSheet(firstPriorityIncident);
        }

        mapView.invalidate();
    }

    private void bindSelectedIncidentSheet(JSONObject r) {
        if (r == null) return;
        String ref = r.optString("incident_reference", r.optString("report_id", "RPT"));
        String type = ResponderAgencyConfig.formatIncidentType(r.optString("incident_type", "ROAD_ACCIDENT"));
        String status = ResponderAgencyConfig.normalizeStatus(r.optString("current_status", r.optString("status", "PENDING")));
        String addr = r.optString("landmark_address", "Valencia City, Bukidnon");
        int vehicles = ResponderAgencyConfig.extractVehiclesCount(r);
        int people = ResponderAgencyConfig.extractPeopleCount(r);
        int injured = ResponderAgencyConfig.extractInjuredCount(r);

        if (tvSelectedTitle != null) {
            tvSelectedTitle.setText(isCitizenRole ? type : "#" + ref + " • " + type);
        }
        if (tvSelectedStatusPill != null) {
            tvSelectedStatusPill.setVisibility(View.VISIBLE);
            ResponderAgencyConfig.styleStatusPill(tvSelectedStatusPill, status);
        }
        if (tvSelectedDetails != null) {
            if (isCitizenRole) {
                tvSelectedDetails.setText("Approximate incident location (rounded to about 100 m).");
            } else {
                tvSelectedDetails.setText(String.format(
                        Locale.US,
                        "%s\nVehicles: %d  •  People: %d  •  Injured: %d",
                        addr, vehicles, people, injured
                ));
            }
        }

        if (tvSelectedAssignee != null) {
            if (isResponderRole) {
                tvSelectedAssignee.setVisibility(View.VISIBLE);
                String memberName = ResponderMemberAssignmentHelper.extractAssignedMemberName(r, sessionManager, agencyConfig.agencyCode);
                if (!memberName.isEmpty()) {
                    tvSelectedAssignee.setText("✓ Assigned Officer: " + memberName);
                    tvSelectedAssignee.setTextColor(Color.parseColor("#166534"));
                } else {
                    tvSelectedAssignee.setText(sessionManager.isAgencyHead()
                            ? "Assigned Officer: Unassigned — tap Assign below"
                            : "Assigned Officer: Unassigned");
                    tvSelectedAssignee.setTextColor(Color.parseColor("#475569"));
                }
            } else {
                tvSelectedAssignee.setVisibility(View.GONE);
            }
        }

        if (btnOpenCase != null) {
            btnOpenCase.setVisibility(isResponderRole ? View.VISIBLE : View.GONE);
        }
        if (btnAssignMember != null) {
            btnAssignMember.setVisibility((isResponderRole && sessionManager.isAgencyHead()) ? View.VISIBLE : View.GONE);
        }
    }

    private void openResponderCaseWorkbench(JSONObject rep) {
        Intent intent = new Intent(this, ResponderStatusUpdateActivity.class);
        intent.putExtra("incident_lat", rep.optDouble("latitude", 7.9064));
        intent.putExtra("incident_lng", rep.optDouble("longitude", 125.0942));
        intent.putExtra("incident_ref", rep.optString("incident_reference", rep.optString("report_id", "ARMS-VAL")));
        intent.putExtra("incident_type", rep.optString("incident_type", "EMERGENCY"));
        intent.putExtra("status", rep.optString("current_status", rep.optString("status", "DISPATCHED")));
        intent.putExtra("address", rep.optString("landmark_address", "Valencia City, Bukidnon, Philippines"));
        intent.putExtra("description", rep.optString("description", ""));
        intent.putExtra("created_at", rep.optString("created_at", "Just now"));
        intent.putExtra("reporter_name", rep.optString("reporter_name", "Valencia Citizen"));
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

    private void fitAllMarkersInView() {
        if (mapView == null) return;
        List<GeoPoint> pts = new ArrayList<>();
        for (Marker m : dynamicIncidentMarkers) {
            pts.add(m.getPosition());
        }
        if (pts.isEmpty()) {
            mapView.getController().animateTo(VALENCIA_CENTER, 14.2, 500L);
            return;
        }
        if (pts.size() == 1) {
            mapView.getController().animateTo(pts.get(0), 15.8, 500L);
            return;
        }
        pts.add(new GeoPoint(7.9048, 125.0978));
        pts.add(new GeoPoint(7.9162, 125.0904));
        try {
            BoundingBox box = BoundingBox.fromGeoPoints(pts);
            mapView.post(() -> mapView.zoomToBoundingBox(box, true, 96));
        } catch (Exception ignored) {
            mapView.getController().animateTo(pts.get(0), 14.5, 500L);
        }
    }

    private void drawRoadRoutePolyline(double sLat, double sLng, double eLat, double eLng) {
        routeExecutor.execute(() -> {
            List<GeoPoint> routePts = new ArrayList<>();
            HttpURLConnection conn = null;
            try {
                String routeUrl = "https://router.project-osrm.org/route/v1/driving/"
                        + sLng + "," + sLat + ";" + eLng + "," + eLat
                        + "?overview=full&geometries=geojson";
                conn = (HttpURLConnection) new URL(routeUrl).openConnection();
                conn.setRequestMethod("GET");
                conn.setRequestProperty("User-Agent", "ARMS-ValenciaCity/1.0");
                conn.setConnectTimeout(5000);
                conn.setReadTimeout(5000);

                if (conn.getResponseCode() == 200) {
                    StringBuilder sb = new StringBuilder();
                    try (BufferedReader br = new BufferedReader(new InputStreamReader(conn.getInputStream(), StandardCharsets.UTF_8))) {
                        String line;
                        while ((line = br.readLine()) != null) sb.append(line);
                    }
                    JSONObject root = new JSONObject(sb.toString());
                    JSONArray routes = root.optJSONArray("routes");
                    if (routes != null && routes.length() > 0) {
                        JSONObject geom = routes.getJSONObject(0).optJSONObject("geometry");
                        JSONArray coords = geom != null ? geom.optJSONArray("coordinates") : null;
                        if (coords != null) {
                            for (int i = 0; i < coords.length(); i++) {
                                JSONArray pt = coords.getJSONArray(i);
                                routePts.add(new GeoPoint(pt.getDouble(1), pt.getDouble(0)));
                            }
                        }
                    }
                }
            } catch (Exception ignored) {
            } finally {
                if (conn != null) conn.disconnect();
            }

            if (routePts.size() < 2) {
                routePts.clear();
                routePts.add(new GeoPoint(sLat, sLng));
                routePts.add(new GeoPoint(eLat, eLng));
            }

            runOnUiThread(() -> {
                if (mapView == null || isFinishing()) return;
                if (activeRouteLine != null) {
                    mapView.getOverlays().remove(activeRouteLine);
                }
                activeRouteLine = new Polyline();
                activeRouteLine.setPoints(routePts);
                activeRouteLine.getOutlinePaint().setColor(Color.parseColor("#2563EB"));
                activeRouteLine.getOutlinePaint().setStrokeWidth(10f);
                mapView.getOverlays().add(0, activeRouteLine);
                mapView.invalidate();
            });
        });
    }

    private Drawable buildPinDrawable(int fillColor, boolean isSquareStation) {
        float density = getResources().getDisplayMetrics().density;
        int sizePx = Math.round((isSquareStation ? 26 : 28) * density);
        Bitmap bmp = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bmp);

        Paint borderPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        borderPaint.setColor(Color.WHITE);
        borderPaint.setStyle(Paint.Style.FILL);

        Paint fillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        fillPaint.setColor(fillColor);
        fillPaint.setStyle(Paint.Style.FILL);

        float stroke = 3f * density;
        if (isSquareStation) {
            float r = 6f * density;
            canvas.drawRoundRect(0, 0, sizePx, sizePx, r, r, borderPaint);
            canvas.drawRoundRect(stroke, stroke, sizePx - stroke, sizePx - stroke, r / 1.5f, r / 1.5f, fillPaint);
        } else {
            float half = sizePx / 2f;
            canvas.drawCircle(half, half, half, borderPaint);
            canvas.drawCircle(half, half, half - stroke, fillPaint);
        }
        return new BitmapDrawable(getResources(), bmp);
    }

    private Drawable buildAgencyPinDrawable(int fillColor, int iconRes) {
        float density = getResources().getDisplayMetrics().density;
        int sizePx = Math.round(36 * density);
        Bitmap bitmap = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bitmap);

        Paint haloPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        haloPaint.setColor(Color.argb(55, Color.red(fillColor), Color.green(fillColor), Color.blue(fillColor)));
        Paint borderPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        borderPaint.setColor(Color.WHITE);
        Paint fillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        fillPaint.setColor(fillColor);

        float center = sizePx / 2f;
        canvas.drawCircle(center, center, center, haloPaint);
        canvas.drawCircle(center, center, center - density, borderPaint);
        canvas.drawCircle(center, center, center - 3.5f * density, fillPaint);

        Drawable icon = AppCompatResources.getDrawable(this, iconRes);
        if (icon == null) {
            throw new IllegalStateException("Missing responder map icon resource: " + iconRes);
        }
        icon = DrawableCompat.wrap(icon.mutate());
        DrawableCompat.setTint(icon, Color.WHITE);
        int iconSize = Math.round(20 * density);
        int iconInset = (sizePx - iconSize) / 2;
        icon.setBounds(iconInset, iconInset, iconInset + iconSize, iconInset + iconSize);
        icon.draw(canvas);

        return new BitmapDrawable(getResources(), bitmap);
    }

    private int getAgencyMapIcon(ResponderAgencyConfig.AgencyType agencyType) {
        switch (agencyType) {
            case PNP:
                return R.drawable.ic_shield;
            case RED_CROSS:
                return R.drawable.ic_responder_medical;
            case FIRE_STATION:
                return R.drawable.ic_responder_fire;
            case MEDICAL_CENTER:
                return R.drawable.ic_responder_hospital;
            default:
                return R.drawable.ic_responder_map;
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (mapView != null) mapView.onResume();
        loadIncidentPinsFromApi(false);
        liveRefreshHandler.removeCallbacks(liveRefreshRunnable);
        liveRefreshHandler.postDelayed(liveRefreshRunnable, 12000);
    }

    @Override
    protected void onPause() {
        super.onPause();
        liveRefreshHandler.removeCallbacks(liveRefreshRunnable);
        if (mapView != null) mapView.onPause();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        liveRefreshHandler.removeCallbacks(liveRefreshRunnable);
        routeExecutor.shutdownNow();
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, @NonNull String[] permissions, @NonNull int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == REQ_LOCATION_PERM && grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
            centerOnDeviceLocation(true);
        }
    }
}
