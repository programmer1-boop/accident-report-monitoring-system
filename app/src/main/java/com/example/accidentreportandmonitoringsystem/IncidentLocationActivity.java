package com.example.accidentreportandmonitoringsystem;

import android.Manifest;
import android.annotation.SuppressLint;
import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.res.ColorStateList;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.DashPathEffect;
import android.graphics.Paint;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.location.Address;
import android.location.Geocoder;
import android.location.Location;
import android.location.LocationListener;
import android.location.LocationManager;
import android.os.Bundle;
import android.preference.PreferenceManager;
import android.provider.Settings;
import android.speech.RecognizerIntent;
import android.text.TextUtils;
import android.util.Base64;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.AutoCompleteTextView;
import android.widget.ImageButton;
import android.widget.TextView;
import android.widget.Toast;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;
import com.example.accidentreportandmonitoringsystem.maps.ArmsMapTileSources;
import com.example.accidentreportandmonitoringsystem.remote.ApiClient;
import com.example.accidentreportandmonitoringsystem.remote.SessionManager;
import com.example.accidentreportandmonitoringsystem.remote.ValenciaGlobalIncidentStore;
import com.example.accidentreportandmonitoringsystem.utils.ResponderAgencyConfig;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.textfield.TextInputEditText;
import org.json.JSONArray;
import org.json.JSONObject;
import org.osmdroid.config.Configuration;
import org.osmdroid.events.MapEventsReceiver;
import org.osmdroid.util.BoundingBox;
import org.osmdroid.util.GeoPoint;
import org.osmdroid.views.MapView;
import org.osmdroid.views.overlay.MapEventsOverlay;
import org.osmdroid.views.overlay.Marker;
import org.osmdroid.views.overlay.Polygon;
import org.osmdroid.views.overlay.Polyline;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Live GPS incident and turn-by-turn navigation using OSMDroid, Esri satellite imagery,
 * OSRM routing, and Nominatim reverse geocoding.
 */
public class IncidentLocationActivity extends AppCompatActivity implements LocationListener {

    private static final int LOCATION_PERMISSION_REQUEST_CODE = 1002;

    private AutoCompleteTextView actvIncidentType;
    private TextInputEditText etLocation;
    private MapView osmMapView;
    private SessionManager sessionManager;
    private LocationManager locationManager;

    private View cardAutoLocHud;
    private TextView tvHudGpsCoords, tvHudAutoLocText, tvRouteInfoBadge;

    // Native OSMDroid Overlays
    private Marker citizenPinMarker;
    private Polygon citizenAccuracyCircle;
    private Marker responderUnitMarker;
    private Polyline activeRouteCasing;
    private Polyline activeRouteLine;
    private Polyline trackerTrailLine;
    private final List<GeoPoint> trackerTrailPoints = new ArrayList<>();

    private double currentLatitude = 7.9064; // Default Valencia City center fallback
    private double currentLongitude = 125.0942;
    private float currentAccuracy = 10.0f;
    private boolean hasReceivedLiveGps = false;
    private boolean userManuallyEditedPin = false;

    private boolean isResponderMode = false;
    private boolean isCitizenTrackingMode = false;
    private long lastTelemetryPushMs = 0L;
    private long lastRouteFetchMs = 0L;
    private double targetIncidentLat = 7.9064;
    private double targetIncidentLng = 125.0942;
    private double activeStartLat = 7.9096;
    private double activeStartLng = 125.0928;
    private final java.util.concurrent.ExecutorService routeExecutor = java.util.concurrent.Executors.newSingleThreadExecutor();
    private final android.os.Handler trackingPollHandler = new android.os.Handler(android.os.Looper.getMainLooper());
    private Runnable trackingPollRunnable;
    private String photoBase64 = "";
    private JSONArray evidenceMedia = new JSONArray();

    // Free OSRM Turn-by-Turn Navigation State
    private static class NavStep {
        String instruction;
        String turnIcon;
        double distanceMeters;
        double durationSeconds;
        double lat;
        double lng;
    }

    private final List<NavStep> navSteps = new ArrayList<>();
    private final List<double[]> routePolylinePoints = new ArrayList<>();
    private double totalRouteDistanceMeters = 0.0;
    private double totalRouteDurationSeconds = 0.0;
    private boolean isNavigating = false;
    private boolean isVoiceMuted = false;
    private int currentStepIndex = 0;
    private boolean isSimulatingDrive = false;
    private int simPointIndex = 0;
    private final android.os.Handler navSimHandler = new android.os.Handler(android.os.Looper.getMainLooper());
    private Runnable navSimRunnable;
    private android.speech.tts.TextToSpeech navTts;

    private View rlMapTopBar, cardNavBanner, cardNavPanel, layoutMapNavControls;
    private TextView tvNavTurnIcon, tvNavStepDistance, tvNavInstruction, tvNavNextStep, btnToggleNavVoice;
    private TextView tvNavEta, tvNavDistanceArrival, tvNavDestination;
    private MaterialButton btnStartNavigation, btnViewAllSteps, btnRecenterNav, btnSimulateNav, btnNavMarkOnScene, btnOpenGoogleMaps;
    private TextInputEditText etQuickDetails;
    private int selectedVehiclesCount = 1;
    private int selectedInjuredCount = 0;
    private ActivityResultLauncher<Intent> voiceInputLauncher;
    private boolean hasVideo = false;
    private String videoUri = "";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        Configuration.getInstance().load(getApplicationContext(), PreferenceManager.getDefaultSharedPreferences(getApplicationContext()));
        Configuration.getInstance().setUserAgentValue(getPackageName() + "/ARMS-ValenciaCity-1.0");
        File osmBase = new File(getCacheDir(), "osmdroid");
        File osmTiles = new File(osmBase, "tiles");
        if (!osmTiles.exists()) {
            //noinspection ResultOfMethodCallIgnored
            osmTiles.mkdirs();
        }
        Configuration.getInstance().setOsmdroidBasePath(osmBase);
        Configuration.getInstance().setOsmdroidTileCache(osmTiles);

        setContentView(R.layout.activity_incident_location);

        sessionManager = new SessionManager(this);
        locationManager = (LocationManager) getSystemService(Context.LOCATION_SERVICE);

        photoBase64 = getIntent().getStringExtra("photo_base64");
        if (photoBase64 == null || photoBase64.trim().isEmpty()) {
            photoBase64 = ValenciaGlobalIncidentStore.getPendingPhotoBase64();
        }
        if (photoBase64 == null) {
            photoBase64 = "";
        }

        hasVideo = getIntent().getBooleanExtra("has_video", false);
        videoUri = getIntent().getStringExtra("video_uri");
        if (videoUri == null) videoUri = "";
        String evidenceMediaJson = getIntent().getStringExtra("evidence_media_json");
        if (evidenceMediaJson == null || evidenceMediaJson.trim().isEmpty()) {
            evidenceMedia = ValenciaGlobalIncidentStore.getPendingEvidenceMedia();
        } else {
            try {
                evidenceMedia = new JSONArray(evidenceMediaJson);
            } catch (Exception e) {
                evidenceMedia = ValenciaGlobalIncidentStore.getPendingEvidenceMedia();
            }
        }

        isResponderMode = getIntent().hasExtra("incident_lat") && getIntent().hasExtra("station_lat");
        isCitizenTrackingMode = getIntent().getBooleanExtra("is_citizen_tracking", false);
        boolean isDispatcherMap = getIntent().getBooleanExtra("is_dispatcher_map", false) || isResponderMode;

        View cardBottomPanel = findViewById(R.id.cardBottomPanel);
        rlMapTopBar = findViewById(R.id.rlMapTopBar);
        cardNavBanner = findViewById(R.id.cardNavBanner);
        cardNavPanel = findViewById(R.id.cardNavPanel);
        layoutMapNavControls = findViewById(R.id.layoutMapNavControls);
        cardAutoLocHud = findViewById(R.id.cardAutoLocHud);
        tvHudGpsCoords = findViewById(R.id.tvHudGpsCoords);
        tvHudAutoLocText = findViewById(R.id.tvHudAutoLocText);
        tvRouteInfoBadge = findViewById(R.id.tvRouteInfoBadge);

        tvNavTurnIcon = findViewById(R.id.tvNavTurnIcon);
        tvNavStepDistance = findViewById(R.id.tvNavStepDistance);
        tvNavInstruction = findViewById(R.id.tvNavInstruction);
        tvNavNextStep = findViewById(R.id.tvNavNextStep);
        btnToggleNavVoice = findViewById(R.id.btnToggleNavVoice);
        tvNavEta = findViewById(R.id.tvNavEta);
        tvNavDistanceArrival = findViewById(R.id.tvNavDistanceArrival);
        tvNavDestination = findViewById(R.id.tvNavDestination);
        btnStartNavigation = findViewById(R.id.btnStartNavigation);
        btnViewAllSteps = findViewById(R.id.btnViewAllSteps);
        btnRecenterNav = findViewById(R.id.btnRecenterNav);
        btnSimulateNav = findViewById(R.id.btnSimulateNav);
        btnOpenGoogleMaps = findViewById(R.id.btnOpenGoogleMaps);
        btnNavMarkOnScene = findViewById(R.id.btnNavMarkOnScene);
        etQuickDetails = findViewById(R.id.etQuickDetails);
        TextView tvMapTopSubtitle = findViewById(R.id.tvMapTopSubtitle);

        voiceInputLauncher = registerForActivityResult(
                new ActivityResultContracts.StartActivityForResult(),
                result -> {
                    if (result.getResultCode() == RESULT_OK && result.getData() != null) {
                        ArrayList<String> matches = result.getData().getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS);
                        if (matches != null && !matches.isEmpty() && etQuickDetails != null) {
                            String existing = etQuickDetails.getText() != null ? etQuickDetails.getText().toString().trim() : "";
                            etQuickDetails.setText(existing.isEmpty() ? matches.get(0) : existing + " " + matches.get(0));
                        }
                    }
                }
        );

        if (isDispatcherMap) {
            if (cardBottomPanel != null) cardBottomPanel.setVisibility(View.GONE);
            if (cardAutoLocHud != null) cardAutoLocHud.setVisibility(View.GONE);
            if (tvMapTopSubtitle != null) {
                tvMapTopSubtitle.setText("Satellite imagery • Live road routing & incident pins");
            }
        }
        if (isResponderMode && cardNavPanel != null) {
            cardNavPanel.setVisibility(View.VISIBLE);
            String destAddr = getIntent().getStringExtra("address");
            if (tvNavDestination != null) {
                tvNavDestination.setText("Destination: " + (destAddr != null && !destAddr.isEmpty()
                        ? destAddr : "Valencia City, Bukidnon, Philippines"));
            }
            initFreeNavigationUi();
        }

        ImageButton ibBack = findViewById(R.id.ibBack);
        actvIncidentType = findViewById(R.id.actvIncidentType);
        etLocation = findViewById(R.id.etLocation);
        osmMapView = findViewById(R.id.osmIncidentMapView);
        MaterialButton btnSendEmergencyReport = findViewById(R.id.btnSendEmergencyReport);
        TextView tvAutoLocationBadge = findViewById(R.id.tvAutoLocationBadge);
        TextView btnRefreshGpsLocation = findViewById(R.id.btnRefreshGpsLocation);

        if (!isDispatcherMap) {
            double lat = getIntent().getDoubleExtra("captured_lat", 7.9064);
            double lng = getIntent().getDoubleExtra("captured_lng", 125.0942);
            currentLatitude = (lat != 0.0) ? lat : 7.9064;
            currentLongitude = (lng != 0.0) ? lng : 125.0942;
            currentAccuracy = getIntent().getFloatExtra("captured_accuracy", 5.0f);
            hasReceivedLiveGps = true;
            String preAddr = getIntent().getStringExtra("captured_address");
            if (preAddr != null && !preAddr.trim().isEmpty()) {
                if (etLocation != null) etLocation.setText(preAddr);
                if (tvHudAutoLocText != null) tvHudAutoLocText.setText(preAddr);
            }
            if (tvAutoLocationBadge != null) {
                tvAutoLocationBadge.setText(String.format(Locale.US,
                        "✓ GPS Locked (±%dm) • Drag pin to adjust", Math.max(3, Math.round(currentAccuracy))));
            }
        }

        if (btnRefreshGpsLocation != null) {
            btnRefreshGpsLocation.setOnClickListener(v -> {
                userManuallyEditedPin = false;
                if (tvAutoLocationBadge != null) {
                    tvAutoLocationBadge.setText("🛰️ Re-locking live accident GPS...");
                }
                checkGpsEnabledAndRequestLocation();
                updateCitizenPinOnMap(currentLatitude, currentLongitude, currentAccuracy, true);
                resolveAddressFromCoordinates(currentLatitude, currentLongitude);
            });
        }

        setupCitizenEasyReportControls();

        if (ibBack != null) {
            ibBack.setOnClickListener(v -> finish());
        }

        if (actvIncidentType != null) {
            String[] incidentTypes = new String[]{
                "Road Accident / Collision",
                "Fire Incident",
                "Medical Emergency",
                "Crime / Security Incident",
                "Disaster / Rescue Operation",
                "Other Emergency"
            };
            ArrayAdapter<String> adapter = new ArrayAdapter<>(this, android.R.layout.simple_dropdown_item_1line, incidentTypes);
            actvIncidentType.setAdapter(adapter);
        }

        setupFreeNativeMap(isDispatcherMap);

        if (btnSendEmergencyReport != null) {
            if (isDispatcherMap) {
                btnSendEmergencyReport.setVisibility(View.GONE);
            } else {
                btnSendEmergencyReport.setOnClickListener(v -> confirmAndSendReport());
            }
        }

        if (isCitizenTrackingMode) {
            startCitizenResponderLocationPolling();
        } else {
            checkGpsEnabledAndRequestLocation();
        }
    }

    private void setupFreeNativeMap(boolean isDispatcherMap) {
        if (osmMapView == null) return;
        osmMapView.setTileSource(ArmsMapTileSources.satellite());
        osmMapView.setMultiTouchControls(true);

        if (isDispatcherMap) {
            setupDispatcherAndRoutingMap();
        } else {
            setupCitizenPinpointMap(currentLatitude, currentLongitude);
            resolveAddressFromCoordinates(currentLatitude, currentLongitude);
        }
    }

    private void setupCitizenPinpointMap(double lat, double lng) {
        if (osmMapView == null) return;
        GeoPoint startPt = new GeoPoint(lat, lng);
        osmMapView.getController().setZoom(18.0);
        osmMapView.getController().setCenter(startPt);

        // Tap anywhere on the map to relocate the incident pin
        MapEventsOverlay tapOverlay = new MapEventsOverlay(new MapEventsReceiver() {
            @Override
            public boolean singleTapConfirmedHelper(GeoPoint p) {
                if (p == null) return false;
                userManuallyEditedPin = true;
                currentLatitude = p.getLatitude();
                currentLongitude = p.getLongitude();
                updateCitizenPinOnMap(currentLatitude, currentLongitude, currentAccuracy, false);
                resolveAddressFromCoordinates(currentLatitude, currentLongitude);
                return true;
            }

            @Override
            public boolean longPressHelper(GeoPoint p) {
                return singleTapConfirmedHelper(p);
            }
        });
        osmMapView.getOverlays().add(tapOverlay);

        citizenAccuracyCircle = new Polygon(osmMapView);
        citizenAccuracyCircle.getFillPaint().setColor(Color.argb(42, 220, 38, 38));
        citizenAccuracyCircle.getOutlinePaint().setColor(Color.parseColor("#DC2626"));
        citizenAccuracyCircle.getOutlinePaint().setStrokeWidth(3f);
        citizenAccuracyCircle.setPoints(Polygon.pointsAsCircle(startPt, Math.max(14.0, Math.min(55.0, currentAccuracy))));
        osmMapView.getOverlays().add(citizenAccuracyCircle);

        citizenPinMarker = new Marker(osmMapView);
        citizenPinMarker.setPosition(startPt);
        citizenPinMarker.setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER);
        citizenPinMarker.setDraggable(true);
        citizenPinMarker.setIcon(buildMarkerCircleDrawable(Color.parseColor("#DC2626"), 30));
        citizenPinMarker.setTitle("Accident Scene Pin");
        citizenPinMarker.setOnMarkerClickListener((marker, mapView) -> true); // Keep HUD clean without overlapping popup
        citizenPinMarker.setOnMarkerDragListener(new Marker.OnMarkerDragListener() {
            @Override
            public void onMarkerDrag(Marker marker) {
                if (citizenAccuracyCircle != null) {
                    citizenAccuracyCircle.setPoints(Polygon.pointsAsCircle(
                            marker.getPosition(), Math.max(14.0, Math.min(55.0, currentAccuracy))));
                    osmMapView.invalidate();
                }
            }

            @Override
            public void onMarkerDragEnd(Marker marker) {
                GeoPoint pos = marker.getPosition();
                userManuallyEditedPin = true;
                currentLatitude = pos.getLatitude();
                currentLongitude = pos.getLongitude();
                updateCitizenPinOnMap(currentLatitude, currentLongitude, currentAccuracy, false);
                resolveAddressFromCoordinates(currentLatitude, currentLongitude);
            }

            @Override
            public void onMarkerDragStart(Marker marker) {}
        });
        osmMapView.getOverlays().add(citizenPinMarker);
        updateHudCoordinatesText(lat, lng, currentAccuracy);
        osmMapView.invalidate();
    }

    private void updateCitizenPinOnMap(double lat, double lng, float accuracy, boolean animateCamera) {
        if (osmMapView == null) return;
        GeoPoint pt = new GeoPoint(lat, lng);
        if (citizenPinMarker != null) {
            citizenPinMarker.setPosition(pt);
        }
        if (citizenAccuracyCircle != null) {
            citizenAccuracyCircle.setPoints(Polygon.pointsAsCircle(pt, Math.max(14.0, Math.min(55.0, accuracy))));
        }
        if (animateCamera) {
            osmMapView.getController().animateTo(pt, 18.0, 450L);
        }
        updateHudCoordinatesText(lat, lng, accuracy);
        osmMapView.invalidate();
    }

    private void updateHudCoordinatesText(double lat, double lng, float acc) {
        if (tvHudGpsCoords != null) {
            tvHudGpsCoords.setText(String.format(Locale.US, "%.5f, %.5f (±%dm)", lat, lng, Math.max(3, Math.round(acc))));
        }
    }

    private static double[] getAgencyStationCoords(String agency) {
        String ag = agency != null ? agency.toUpperCase(Locale.ROOT) : "RED_CROSS";
        if (ag.contains("BFP") || ag.contains("FIRE")) return new double[]{7.9118, 125.0926};
        if (ag.contains("PNP") || ag.contains("POLICE")) return new double[]{7.9048, 125.0978};
        if (ag.contains("MED") || ag.contains("HOSPITAL")) return new double[]{7.9162, 125.0904};
        return new double[]{7.9018, 125.0912};
    }

    private void setupDispatcherAndRoutingMap() {
        if (osmMapView == null) return;
        double centerLat = getIntent().getDoubleExtra("incident_lat", 7.9064);
        double centerLng = getIntent().getDoubleExtra("incident_lng", 125.0942);
        if (centerLat < 7.75 || centerLat > 8.05 || centerLng < 124.95 || centerLng > 125.25) {
            centerLat = 7.9064;
            centerLng = 125.0942;
        }
        targetIncidentLat = centerLat;
        targetIncidentLng = centerLng;

        double[] defaultStation = getAgencyStationCoords(sessionManager.getUserAgency());
        double initialViewLat = centerLat;
        double initialViewLng = centerLng;
        double zoomLevel = getIntent().hasExtra("incident_lat") ? 16.0 : 14.2;

        boolean shouldFetchRoadRoute = false;
        if (getIntent().hasExtra("station_lat") && getIntent().hasExtra("station_lng")) {
            double sLat = getIntent().getDoubleExtra("station_lat", defaultStation[0]);
            double sLng = getIntent().getDoubleExtra("station_lng", defaultStation[1]);
            if (sLat < 7.75 || sLat > 8.05 || sLng < 124.95 || sLng > 125.25
                    || (Math.abs(sLat - centerLat) < 0.0004 && Math.abs(sLng - centerLng) < 0.0004)) {
                sLat = defaultStation[0];
                sLng = defaultStation[1];
                if (Math.abs(sLat - centerLat) < 0.0004 && Math.abs(sLng - centerLng) < 0.0004) {
                    sLat = 7.9118;
                    sLng = 125.0926;
                }
            }
            activeStartLat = sLat;
            activeStartLng = sLng;
            initialViewLat = sLat;
            initialViewLng = sLng;
            zoomLevel = 17.0;
            shouldFetchRoadRoute = true;
        }

        osmMapView.getController().setZoom(zoomLevel);
        osmMapView.getController().setCenter(new GeoPoint(initialViewLat, initialViewLng));

        Set<String> seenRefs = new HashSet<>();
        if (getIntent().hasExtra("incident_lat") && getIntent().hasExtra("incident_lng")) {
            String intentRef = getIntent().getStringExtra("incident_ref");
            String intentType = getIntent().getStringExtra("incident_type");
            String intentAddr = getIntent().getStringExtra("address");
            if (intentRef == null) intentRef = "ARMS-INCIDENT";
            if (intentType == null) intentType = "EMERGENCY";
            if (intentAddr == null) intentAddr = "Valencia City, Bukidnon, Philippines";

            seenRefs.add(intentRef);
            Marker targetMarker = new Marker(osmMapView);
            targetMarker.setPosition(new GeoPoint(centerLat, centerLng));
            targetMarker.setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER);
            targetMarker.setTitle("#" + intentRef + " • " + ResponderAgencyConfig.formatIncidentType(intentType));
            targetMarker.setSnippet(intentAddr);
            targetMarker.setIcon(buildMarkerCircleDrawable(Color.parseColor("#DC2626"), 30));
            osmMapView.getOverlays().add(targetMarker);

            if (shouldFetchRoadRoute) {
                GeoPoint unitPt = new GeoPoint(activeStartLat, activeStartLng);
                trackerTrailPoints.clear();
                trackerTrailPoints.add(unitPt);

                trackerTrailLine = new Polyline();
                trackerTrailLine.setPoints(trackerTrailPoints);
                trackerTrailLine.getOutlinePaint().setColor(Color.parseColor("#38BDF8"));
                trackerTrailLine.getOutlinePaint().setStrokeWidth(8f);
                trackerTrailLine.getOutlinePaint().setPathEffect(new DashPathEffect(new float[]{14f, 12f}, 0f));
                osmMapView.getOverlays().add(trackerTrailLine);

                String agencyLabel = sessionManager.getUserAgency() != null ? sessionManager.getUserAgency() : "Responder";
                responderUnitMarker = new Marker(osmMapView);
                responderUnitMarker.setPosition(unitPt);
                responderUnitMarker.setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER);
                responderUnitMarker.setTitle(agencyLabel + " Unit (Live GPS)");
                responderUnitMarker.setSnippet("Valencia City, Bukidnon");
                responderUnitMarker.setIcon(buildMarkerCircleDrawable(Color.parseColor("#2563EB"), 26));
                osmMapView.getOverlays().add(responderUnitMarker);
            }
        }

        List<JSONObject> cityReports = ResponderAgencyConfig.collectAllCityAccidents(sessionManager, null, null);
        for (JSONObject rep : cityReports) {
            String ref = rep.optString("incident_reference", "");
            if (ref.isEmpty() || seenRefs.contains(ref)) continue;
            seenRefs.add(ref);
            double lat = rep.optDouble("latitude", Double.NaN);
            double lng = rep.optDouble("longitude", Double.NaN);
            if (Double.isNaN(lat) || Double.isNaN(lng)) continue;

            String status = ResponderAgencyConfig.normalizeStatus(rep.optString("current_status", "PENDING"));
            if ("REJECTED".equals(status) || "CANCELLED".equals(status)) continue;

            int color = ("RESOLVED".equals(status) || "COMPLETED".equals(status))
                    ? Color.parseColor("#16865C")
                    : ("PENDING".equals(status) ? Color.parseColor("#D97706") : Color.parseColor("#DC2626"));

            Marker m = new Marker(osmMapView);
            m.setPosition(new GeoPoint(lat, lng));
            m.setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER);
            m.setTitle("#" + ref + " • " + ResponderAgencyConfig.formatIncidentType(rep.optString("incident_type", "EMERGENCY")));
            m.setSnippet(rep.optString("landmark_address", "Valencia City"));
            m.setIcon(buildMarkerCircleDrawable(color, 22));
            osmMapView.getOverlays().add(m);
        }

        osmMapView.invalidate();
        if (shouldFetchRoadRoute) {
            fetchRoadRouteNative(activeStartLat, activeStartLng, targetIncidentLat, targetIncidentLng, true);
        }
    }

    private Drawable buildMarkerCircleDrawable(int fillColor, int dpSize) {
        float density = getResources().getDisplayMetrics().density;
        int px = Math.round(dpSize * density);
        Bitmap bmp = Bitmap.createBitmap(px, px, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bmp);

        Paint haloPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        haloPaint.setColor(Color.argb(55, Color.red(fillColor), Color.green(fillColor), Color.blue(fillColor)));
        haloPaint.setStyle(Paint.Style.FILL);

        Paint borderPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        borderPaint.setColor(Color.WHITE);
        borderPaint.setStyle(Paint.Style.FILL);

        Paint fillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        fillPaint.setColor(fillColor);
        fillPaint.setStyle(Paint.Style.FILL);

        float half = px / 2f;
        float outerPinRadius = half * 0.78f;
        float stroke = 2.8f * density;
        canvas.drawCircle(half, half, half, haloPaint);
        canvas.drawCircle(half, half, outerPinRadius, borderPaint);
        canvas.drawCircle(half, half, outerPinRadius - stroke, fillPaint);
        return new BitmapDrawable(getResources(), bmp);
    }

    private void updateNativeResponderTracker(double newLat, double newLng, boolean focusCamera) {
        if (osmMapView == null) return;
        GeoPoint pt = new GeoPoint(newLat, newLng);
        if (responderUnitMarker != null) {
            responderUnitMarker.setPosition(pt);
        }
        trackerTrailPoints.add(pt);
        if (trackerTrailLine != null) {
            trackerTrailLine.setPoints(trackerTrailPoints);
        }
        if (focusCamera) {
            osmMapView.getController().animateTo(pt, 18.0, 400L);
        }
        osmMapView.invalidate();
    }

    private void renderNativeRoadRouteOnMap(List<double[]> points, String infoSummary, boolean focusResponder) {
        if (osmMapView == null) return;
        if (activeRouteCasing != null) osmMapView.getOverlays().remove(activeRouteCasing);
        if (activeRouteLine != null) osmMapView.getOverlays().remove(activeRouteLine);

        if (points != null && points.size() >= 2) {
            List<GeoPoint> geoPts = new ArrayList<>(points.size());
            for (double[] p : points) {
                geoPts.add(new GeoPoint(p[0], p[1]));
            }

            activeRouteCasing = new Polyline();
            activeRouteCasing.setPoints(geoPts);
            activeRouteCasing.getOutlinePaint().setColor(Color.parseColor("#1E3A8A"));
            activeRouteCasing.getOutlinePaint().setStrokeWidth(16f);
            activeRouteCasing.getOutlinePaint().setStrokeCap(Paint.Cap.ROUND);
            activeRouteCasing.getOutlinePaint().setStrokeJoin(Paint.Join.ROUND);

            activeRouteLine = new Polyline();
            activeRouteLine.setPoints(geoPts);
            activeRouteLine.getOutlinePaint().setColor(Color.parseColor("#2563EB"));
            activeRouteLine.getOutlinePaint().setStrokeWidth(10f);
            activeRouteLine.getOutlinePaint().setStrokeCap(Paint.Cap.ROUND);
            activeRouteLine.getOutlinePaint().setStrokeJoin(Paint.Join.ROUND);

            osmMapView.getOverlays().add(0, activeRouteLine);
            osmMapView.getOverlays().add(0, activeRouteCasing);

            if (responderUnitMarker != null) {
                osmMapView.getController().animateTo(responderUnitMarker.getPosition(), focusResponder ? 18.0 : 17.0, 450L);
            }
        }

        if (tvRouteInfoBadge != null) {
            if (!isNavigating && infoSummary != null && !infoSummary.isEmpty()) {
                tvRouteInfoBadge.setText(infoSummary);
                tvRouteInfoBadge.setVisibility(View.VISIBLE);
            } else {
                tvRouteInfoBadge.setVisibility(View.GONE);
            }
        }
        osmMapView.invalidate();
    }

    private void startCitizenResponderLocationPolling() {
        String ref = getIntent().getStringExtra("incident_ref");
        if (ref == null || ref.trim().isEmpty()) return;
        trackingPollRunnable = new Runnable() {
            @Override
            public void run() {
                JSONObject cachedLoc = ValenciaGlobalIncidentStore.getResponderLocation(ref);
                if (cachedLoc != null) {
                    double rLat = cachedLoc.optDouble("latitude", 7.9064);
                    double rLng = cachedLoc.optDouble("longitude", 125.0942);
                    updateNativeResponderTracker(rLat, rLng, false);
                    fetchRoadRouteNative(rLat, rLng, targetIncidentLat, targetIncidentLng, false);
                }
                ApiClient.get("/incidents/" + ref + "/responder-location", sessionManager.getAuthToken(), new ApiClient.ApiCallback() {
                    @Override
                    public void onSuccess(JSONObject response) {
                        if (isFinishing() || isDestroyed()) return;
                        if (response.optBoolean("live", false)) {
                            double rLat = response.optDouble("latitude", 7.9064);
                            double rLng = response.optDouble("longitude", 125.0942);
                            updateNativeResponderTracker(rLat, rLng, false);
                        }
                    }
                    @Override
                    public void onError(int statusCode, String errorMessage) {}
                });
                trackingPollHandler.postDelayed(this, 8000);
            }
        };
        trackingPollHandler.postDelayed(trackingPollRunnable, 2000);
    }

    private void fetchRoadRouteNative(double sLat, double sLng, double eLat, double eLng, boolean force) {
        long now = System.currentTimeMillis();
        if (!force && (now - lastRouteFetchMs < 4000)) return;
        lastRouteFetchMs = now;

        routeExecutor.execute(() -> {
            String[] urls = new String[]{
                    "https://router.project-osrm.org/route/v1/driving/" + sLng + "," + sLat + ";" + eLng + "," + eLat + "?overview=full&geometries=geojson&steps=true",
                    "https://routing.openstreetmap.de/routed-car/route/v1/driving/" + sLng + "," + sLat + ";" + eLng + "," + eLat + "?overview=full&geometries=geojson&steps=true"
            };

            String infoSummary = null;
            final List<NavStep> parsedSteps = new ArrayList<>();
            final List<double[]> parsedPoints = new ArrayList<>();
            double parsedTotalDist = 0.0;
            double parsedTotalDur = 0.0;

            for (String routeUrl : urls) {
                java.net.HttpURLConnection conn = null;
                try {
                    java.net.URL url = new java.net.URL(routeUrl);
                    conn = (java.net.HttpURLConnection) url.openConnection();
                    conn.setRequestMethod("GET");
                    conn.setRequestProperty("User-Agent", "ARMS-ValenciaCity/1.0");
                    conn.setConnectTimeout(6000);
                    conn.setReadTimeout(6000);

                    if (conn.getResponseCode() == 200) {
                        java.io.BufferedReader br = new java.io.BufferedReader(
                                new java.io.InputStreamReader(conn.getInputStream(), java.nio.charset.StandardCharsets.UTF_8));
                        StringBuilder sb = new StringBuilder();
                        String line;
                        while ((line = br.readLine()) != null) sb.append(line);
                        br.close();

                        JSONObject root = new JSONObject(sb.toString());
                        JSONArray routes = root.optJSONArray("routes");
                        if (routes != null && routes.length() > 0) {
                            JSONObject route = routes.getJSONObject(0);
                            parsedTotalDist = route.optDouble("distance", 0.0);
                            parsedTotalDur = route.optDouble("duration", 0.0);
                            String kmStr = String.format(Locale.US, "%.2f", parsedTotalDist / 1000.0);
                            int mins = Math.max(1, (int) Math.round(parsedTotalDur / 60.0));

                            parsedSteps.clear();
                            JSONArray legs = route.optJSONArray("legs");
                            if (legs != null && legs.length() > 0) {
                                JSONArray steps = legs.getJSONObject(0).optJSONArray("steps");
                                if (steps != null) {
                                    for (int s = 0; s < steps.length(); s++) {
                                        JSONObject st = steps.getJSONObject(s);
                                        NavStep ns = buildNavStepFromOsrm(st);
                                        parsedSteps.add(ns);
                                    }
                                }
                            }

                            JSONObject geom = route.optJSONObject("geometry");
                            JSONArray rawCoords = geom != null ? geom.optJSONArray("coordinates") : null;
                            if (rawCoords != null && rawCoords.length() >= 2) {
                                parsedPoints.clear();
                                for (int i = 0; i < rawCoords.length(); i++) {
                                    JSONArray pt = rawCoords.getJSONArray(i);
                                    parsedPoints.add(new double[]{pt.getDouble(1), pt.getDouble(0)});
                                }
                                String firstInstr = !parsedSteps.isEmpty() ? parsedSteps.get(0).instruction : "Follow blue road route";
                                infoSummary = kmStr + " km • " + mins + " min — " + firstInstr;
                                break;
                            }
                        }
                    }
                } catch (Exception ignored) {
                } finally {
                    if (conn != null) conn.disconnect();
                }
            }

            if (parsedPoints.size() < 2) {
                double directDist = haversineMeters(sLat, sLng, eLat, eLng);
                parsedTotalDist = directDist;
                parsedTotalDur = Math.max(60.0, (directDist / 1000.0) / 35.0 * 3600.0);
                parsedPoints.clear();
                parsedPoints.add(new double[]{sLat, sLng});
                parsedPoints.add(new double[]{eLat, eLng});
                NavStep directStep = new NavStep();
                directStep.instruction = "Head toward accident location in Valencia City";
                directStep.turnIcon = "↑";
                directStep.distanceMeters = directDist;
                directStep.durationSeconds = parsedTotalDur;
                directStep.lat = eLat;
                directStep.lng = eLng;
                parsedSteps.clear();
                parsedSteps.add(directStep);
                infoSummary = String.format(Locale.US, "%.2f km (Offline Direct Route)", directDist / 1000.0);
            }

            final String finalInfo = infoSummary;
            final double finalDist = parsedTotalDist;
            final double finalDur = parsedTotalDur;

            runOnUiThread(() -> {
                if (isFinishing() || isDestroyed()) return;
                totalRouteDistanceMeters = finalDist;
                totalRouteDurationSeconds = finalDur;
                navSteps.clear();
                navSteps.addAll(parsedSteps);
                routePolylinePoints.clear();
                routePolylinePoints.addAll(parsedPoints);

                updateBottomNavSummary(finalDist, finalDur);
                if (getIntent().getBooleanExtra("auto_start_navigation", false) && !isNavigating) {
                    startTurnByTurnNavigation();
                } else if (isNavigating) {
                    updateActiveTurnBanner();
                }

                renderNativeRoadRouteOnMap(routePolylinePoints, finalInfo, isNavigating);
            });
        });
    }

    private void checkGpsEnabledAndRequestLocation() {
        if (locationManager != null && !locationManager.isProviderEnabled(LocationManager.GPS_PROVIDER)) {
            new MaterialAlertDialogBuilder(this)
                .setTitle("GPS Location Required")
                .setMessage("Please enable device GPS / Location services to capture your precise live accident coordinates for emergency responders.")
                .setPositiveButton("Open Settings", (dialog, which) -> {
                    Intent intent = new Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS);
                    startActivity(intent);
                })
                .setNegativeButton("Continue with Default", (dialog, which) -> dialog.dismiss())
                .show();
        }

        if (ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED) {
            startLiveGpsUpdates();
        } else {
            ActivityCompat.requestPermissions(this, new String[]{Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION}, LOCATION_PERMISSION_REQUEST_CODE);
        }
    }

    @SuppressLint("MissingPermission")
    private void startLiveGpsUpdates() {
        try {
            if (locationManager != null) {
                Location gpsLoc = locationManager.getLastKnownLocation(LocationManager.GPS_PROVIDER);
                Location netLoc = locationManager.getLastKnownLocation(LocationManager.NETWORK_PROVIDER);
                Location best = gpsLoc != null ? gpsLoc : netLoc;
                if (best != null) {
                    onLocationChanged(best);
                }

                locationManager.requestLocationUpdates(LocationManager.GPS_PROVIDER, 500, 0.1f, this);
                locationManager.requestLocationUpdates(LocationManager.NETWORK_PROVIDER, 500, 0.1f, this);
            }
        } catch (Exception e) {
            Toast.makeText(this, "GPS error: " + e.getMessage(), Toast.LENGTH_SHORT).show();
        }
    }

    @Override
    public void onLocationChanged(@NonNull Location location) {
        if (isSimulatingDrive) return;

        double lat = location.getLatitude();
        double lng = location.getLongitude();
        boolean insideValencia = (lat >= 7.75 && lat <= 8.05 && lng >= 124.95 && lng <= 125.25);
        boolean inPhilippines = (lat >= 4.5 && lat <= 21.5 && lng >= 116.0 && lng <= 127.0);

        if (isResponderMode && !insideValencia) {
            return;
        }

        if (!isResponderMode && userManuallyEditedPin) {
            return;
        }

        if (inPhilippines) {
            currentLatitude = lat;
            currentLongitude = lng;
        } else {
            currentLatitude = 7.9064;
            currentLongitude = 125.0942;
        }
        currentAccuracy = location.hasAccuracy() ? location.getAccuracy() : 3.0f;
        hasReceivedLiveGps = true;

        if (isResponderMode && !isCitizenTrackingMode) {
            activeStartLat = currentLatitude;
            activeStartLng = currentLongitude;
            updateNativeResponderTracker(currentLatitude, currentLongitude, false);
            if (isNavigating && !isSimulatingDrive) {
                updateNavigationProgress(currentLatitude, currentLongitude);
            }
            fetchRoadRouteNative(currentLatitude, currentLongitude, targetIncidentLat, targetIncidentLng, false);
            pushLiveResponderLocation(currentLatitude, currentLongitude);
        } else if (!isResponderMode) {
            updateCitizenPinOnMap(currentLatitude, currentLongitude, currentAccuracy, true);
        }

        resolveAddressFromCoordinates(currentLatitude, currentLongitude);
    }

    private void pushLiveResponderLocation(double lat, double lng) {
        long now = System.currentTimeMillis();
        if (now - lastTelemetryPushMs < 8000) return;
        lastTelemetryPushMs = now;

        String ref = getIntent().getStringExtra("incident_ref");
        if (ref == null || ref.trim().isEmpty()) return;

        String agency = sessionManager.getUserAgency();
        ValenciaGlobalIncidentStore.updateResponderLocation(ref, lat, lng, agency);

        String token = sessionManager.getAuthToken();
        if (token != null && !token.startsWith("arms_instant_token_") && !token.startsWith("arms_fallback_token_")) {
            try {
                JSONObject locPayload = new JSONObject();
                locPayload.put("incident_reference", ref);
                locPayload.put("latitude", lat);
                locPayload.put("longitude", lng);
                locPayload.put("agency_type", agency != null ? agency : "RESPONDER");
                ApiClient.post("/responder/location", locPayload, token, new ApiClient.ApiCallback() {
                    @Override
                    public void onSuccess(JSONObject response) {}
                    @Override
                    public void onError(int statusCode, String errorMessage) {}
                });
            } catch (Exception ignored) {}
        }
    }

    @Override
    public void onProviderEnabled(@NonNull String provider) {}

    @Override
    public void onProviderDisabled(@NonNull String provider) {}

    private void resolveAddressFromCoordinates(final double lat, final double lng) {
        if (isResponderMode) return;

        if (etLocation != null && (etLocation.getText() == null || etLocation.getText().toString().trim().isEmpty())) {
            String instantEstimate = inferNearestValenciaBarangay(lat, lng) + ", Valencia City, Bukidnon, Philippines";
            etLocation.setText(instantEstimate);
            if (tvHudAutoLocText != null) tvHudAutoLocText.setText(instantEstimate);
        }

        routeExecutor.execute(() -> {
            String resolved = resolveViaAndroidGeocoder(lat, lng);
            if (resolved == null || resolved.isEmpty()) {
                resolved = resolveViaNominatim(lat, lng);
            }
            if (resolved == null || resolved.isEmpty()) {
                resolved = inferNearestValenciaBarangay(lat, lng) + ", Valencia City, Bukidnon, Philippines";
            }

            final String finalAddress = resolved;

            runOnUiThread(() -> {
                if (isFinishing() || isDestroyed()) return;
                if (etLocation != null) {
                    etLocation.setText(finalAddress);
                }
                if (tvHudAutoLocText != null) {
                    tvHudAutoLocText.setText(finalAddress);
                }
                updateHudCoordinatesText(lat, lng, currentAccuracy);
                TextView tvBadge = findViewById(R.id.tvAutoLocationBadge);
                if (tvBadge != null) {
                    String statusLabel = userManuallyEditedPin
                            ? String.format(Locale.US, "📌 Pin Adjusted (%.5f, %.5f)", lat, lng)
                            : String.format(Locale.US, "✓ Free OSM GPS Locked (±%dm) • Drag pin to adjust", Math.max(3, Math.round(currentAccuracy)));
                    tvBadge.setText(statusLabel);
                }
            });
        });
    }

    private String resolveViaAndroidGeocoder(double lat, double lng) {
        try {
            Geocoder geocoder = new Geocoder(this, Locale.getDefault());
            List<Address> addresses = geocoder.getFromLocation(lat, lng, 1);
            if (addresses != null && !addresses.isEmpty()) {
                Address address = addresses.get(0);
                String feature = address.getFeatureName();
                String street = address.getThoroughfare();
                String barangay = address.getSubLocality();
                String city = address.getLocality();
                String province = address.getSubAdminArea() != null ? address.getSubAdminArea() : address.getAdminArea();

                List<String> parts = new ArrayList<>();
                if (feature != null && !feature.trim().isEmpty() && !feature.contains("+") && !feature.matches("^[0-9\\-]+$")) {
                    parts.add(feature.trim());
                }
                if (street != null && !street.trim().isEmpty() && !street.contains("+") && !parts.contains(street.trim())) {
                    parts.add(street.trim());
                }
                if (barangay != null && !barangay.trim().isEmpty() && !barangay.contains("+")) {
                    parts.add(barangay.trim());
                } else if (lat >= 7.75 && lat <= 8.05 && lng >= 124.95 && lng <= 125.25) {
                    parts.add(inferNearestValenciaBarangay(lat, lng));
                }
                if (city != null && !city.trim().isEmpty()) {
                    parts.add(city.trim());
                } else if (lat >= 7.75 && lat <= 8.05 && lng >= 124.95 && lng <= 125.25) {
                    parts.add("Valencia City");
                }
                if (province != null && !province.trim().isEmpty() && !parts.contains(province.trim())) {
                    parts.add(province.trim());
                }
                if (!parts.isEmpty()) {
                    return TextUtils.join(", ", parts);
                }
            }
        } catch (Exception ignored) {}
        return null;
    }

    private String resolveViaNominatim(double lat, double lng) {
        java.net.HttpURLConnection conn = null;
        try {
            String urlStr = String.format(Locale.US,
                    "https://nominatim.openstreetmap.org/reverse?format=jsonv2&lat=%.6f&lon=%.6f&zoom=18&addressdetails=1",
                    lat, lng);
            java.net.URL url = new java.net.URL(urlStr);
            conn = (java.net.HttpURLConnection) url.openConnection();
            conn.setRequestMethod("GET");
            conn.setRequestProperty("User-Agent", "ARMS-ValenciaCity/1.0");
            conn.setConnectTimeout(4500);
            conn.setReadTimeout(4500);
            if (conn.getResponseCode() == 200) {
                java.io.BufferedReader br = new java.io.BufferedReader(
                        new java.io.InputStreamReader(conn.getInputStream(), java.nio.charset.StandardCharsets.UTF_8));
                StringBuilder sb = new StringBuilder();
                String line;
                while ((line = br.readLine()) != null) sb.append(line);
                br.close();

                JSONObject root = new JSONObject(sb.toString());
                JSONObject addr = root.optJSONObject("address");
                if (addr != null) {
                    List<String> parts = new ArrayList<>();
                    String amenity = addr.optString("amenity", addr.optString("building", "")).trim();
                    String road = addr.optString("road", addr.optString("highway", "")).trim();
                    String brgy = addr.optString("suburb", addr.optString("village", addr.optString("quarter", addr.optString("neighbourhood", "")))).trim();
                    if (!brgy.isEmpty()) {
                        if (!brgy.toLowerCase().contains("barangay")) {
                            brgy = "Barangay " + brgy;
                        }
                    } else {
                        brgy = inferNearestValenciaBarangay(lat, lng);
                    }
                    String city = addr.optString("city", addr.optString("town", addr.optString("municipality", ""))).trim();
                    String prov = addr.optString("state", addr.optString("province", addr.optString("county", ""))).trim();

                    if (!amenity.isEmpty()) parts.add(amenity);
                    if (!road.isEmpty() && !parts.contains(road)) parts.add(road);
                    if (!parts.contains(brgy)) parts.add(brgy);
                    if (city.isEmpty()) city = "Valencia City";
                    if (!parts.contains(city)) parts.add(city);
                    if (prov.isEmpty()) prov = "Bukidnon";
                    if (!parts.contains(prov)) parts.add(prov);

                    if (!parts.isEmpty()) {
                        return TextUtils.join(", ", parts);
                    }
                }
                String display = root.optString("display_name", "").trim();
                if (!display.isEmpty()) return display;
            }
        } catch (Exception ignored) {
        } finally {
            if (conn != null) conn.disconnect();
        }
        return null;
    }

    private String inferNearestValenciaBarangay(double lat, double lng) {
        final Object[][] barangays = new Object[][]{
                {"Barangay Poblacion", 7.9064, 125.0942},
                {"Barangay Bagontaas", 7.9438, 125.0967},
                {"Barangay Lumbo", 7.8825, 125.0853},
                {"Barangay Hagkol", 7.9032, 125.1095},
                {"Barangay Guinoyoran", 7.9125, 125.0612},
                {"Barangay Tongantongan", 7.9261, 125.1210},
                {"Barangay Batangan", 7.9189, 125.1114},
                {"Barangay Mailag", 7.9885, 125.0914},
                {"Barangay Colonia", 7.9650, 125.0975},
                {"Barangay Kahaponan", 7.8615, 125.1050},
                {"Barangay Sinayawan", 7.8325, 125.1140},
                {"Barangay San Isidro", 7.8935, 125.1215},
                {"Barangay Catumbalon", 7.8690, 125.0680},
                {"Barangay Nabag-o", 7.9210, 125.1345}
        };
        String nearest = "Barangay Poblacion";
        double bestDist = Double.MAX_VALUE;
        for (Object[] b : barangays) {
            double d = haversineMeters(lat, lng, (Double) b[1], (Double) b[2]);
            if (d < bestDist) {
                bestDist = d;
                nearest = (String) b[0];
            }
        }
        return nearest;
    }

    private void setupCitizenEasyReportControls() {
        MaterialButton btnChipCollision = findViewById(R.id.btnChipCollision);
        MaterialButton btnChipMedical = findViewById(R.id.btnChipMedical);
        MaterialButton btnChipFire = findViewById(R.id.btnChipFire);
        MaterialButton btnChipCrime = findViewById(R.id.btnChipCrime);
        MaterialButton btnChipRescue = findViewById(R.id.btnChipRescue);
        final MaterialButton[] allChips = new MaterialButton[]{
                btnChipCollision, btnChipMedical, btnChipFire, btnChipCrime, btnChipRescue
        };
        final String[] chipTypeLabels = new String[]{
                "Road Accident / Collision",
                "Medical Emergency",
                "Fire Incident",
                "Crime / Security Incident",
                "Disaster / Rescue Operation"
        };

        final TextView tvICount = findViewById(R.id.tvInjuredCount);

        for (int i = 0; i < allChips.length; i++) {
            final int idx = i;
            if (allChips[i] != null) {
                allChips[i].setOnClickListener(v -> {
                    if (actvIncidentType != null) actvIncidentType.setText(chipTypeLabels[idx], false);
                    for (int j = 0; j < allChips.length; j++) {
                        if (allChips[j] == null) continue;
                        boolean active = (j == idx);
                        allChips[j].setBackgroundTintList(ColorStateList.valueOf(
                                Color.parseColor(active ? "#0F2442" : "#FFFFFF")));
                        allChips[j].setTextColor(Color.parseColor(active ? "#FFFFFF" : "#0F2442"));
                    }
                    if (idx == 1 && selectedInjuredCount == 0) {
                        selectedInjuredCount = 1;
                        if (tvICount != null) tvICount.setText("1");
                    }
                });
            }
        }

        TextView btnVMinus = findViewById(R.id.btnVehiclesMinus);
        TextView btnVPlus = findViewById(R.id.btnVehiclesPlus);
        TextView tvVCount = findViewById(R.id.tvVehiclesCount);
        if (btnVMinus != null) {
            btnVMinus.setOnClickListener(v -> {
                selectedVehiclesCount = Math.max(0, selectedVehiclesCount - 1);
                if (tvVCount != null) tvVCount.setText(String.valueOf(selectedVehiclesCount));
            });
        }
        if (btnVPlus != null) {
            btnVPlus.setOnClickListener(v -> {
                selectedVehiclesCount = Math.min(20, selectedVehiclesCount + 1);
                if (tvVCount != null) tvVCount.setText(String.valueOf(selectedVehiclesCount));
            });
        }

        TextView btnIMinus = findViewById(R.id.btnInjuredMinus);
        TextView btnIPlus = findViewById(R.id.btnInjuredPlus);
        if (btnIMinus != null) {
            btnIMinus.setOnClickListener(v -> {
                selectedInjuredCount = Math.max(0, selectedInjuredCount - 1);
                if (tvICount != null) tvICount.setText(String.valueOf(selectedInjuredCount));
            });
        }
        if (btnIPlus != null) {
            btnIPlus.setOnClickListener(v -> {
                selectedInjuredCount = Math.min(50, selectedInjuredCount + 1);
                if (tvICount != null) tvICount.setText(String.valueOf(selectedInjuredCount));
            });
        }

        MaterialButton btnVoice = findViewById(R.id.btnVoiceInput);
        if (btnVoice != null) {
            btnVoice.setOnClickListener(v -> {
                try {
                    Intent speechIntent = new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
                    speechIntent.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);
                    speechIntent.putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale.getDefault());
                    speechIntent.putExtra(RecognizerIntent.EXTRA_PROMPT, "Speak landmark or what happened...");
                    voiceInputLauncher.launch(speechIntent);
                } catch (Exception e) {
                    Toast.makeText(this, "Voice input is not supported on this device.", Toast.LENGTH_SHORT).show();
                }
            });
        }
    }

    private void confirmAndSendReport() {
        String typeDisplay = actvIncidentType != null ? actvIncidentType.getText().toString().trim() : "Road Accident / Collision";
        String location = etLocation != null && etLocation.getText() != null && !etLocation.getText().toString().trim().isEmpty()
                ? etLocation.getText().toString().trim()
                : "Barangay Poblacion, Valencia City, Bukidnon, Philippines";
        String extraNotes = etQuickDetails != null && etQuickDetails.getText() != null
                ? etQuickDetails.getText().toString().trim() : "";
        boolean hasPhotoEvidence = photoBase64 != null && !photoBase64.isEmpty();
        String mediaSummary = evidenceMedia.length() > 0
                ? evidenceMedia.length() + " item(s)"
                : (hasVideo ? "Video" : (hasPhotoEvidence ? "Photo" : "GPS Only"));

        String icePhone = sessionManager.getEmergencyContactPhone();
        String iceName = sessionManager.getEmergencyContactName();
        String bloodType = sessionManager.getBloodType();

        View dialogView = LayoutInflater.from(this).inflate(R.layout.dialog_review_emergency_report, null);
        TextView tvType = dialogView.findViewById(R.id.tvReviewIncidentType);
        TextView tvLoc = dialogView.findViewById(R.id.tvReviewLocation);
        TextView tvCoords = dialogView.findViewById(R.id.tvReviewCoordinates);
        TextView tvVehicles = dialogView.findViewById(R.id.tvReviewVehicles);
        TextView tvInjured = dialogView.findViewById(R.id.tvReviewInjured);
        View boxInjured = dialogView.findViewById(R.id.boxReviewInjured);
        TextView tvEvidence = dialogView.findViewById(R.id.tvReviewEvidence);
        TextView tvExtra = dialogView.findViewById(R.id.tvReviewExtraInfo);
        MaterialButton btnConfirm = dialogView.findViewById(R.id.btnDialogConfirmSend);
        MaterialButton btnSendSms = dialogView.findViewById(R.id.btnDialogSendWithSms);
        MaterialButton btnEdit = dialogView.findViewById(R.id.btnDialogEditReport);

        if (tvType != null) tvType.setText(typeDisplay);
        if (tvLoc != null) tvLoc.setText(location);
        if (tvCoords != null) {
            tvCoords.setText(String.format(Locale.US, "GPS: %.5f, %.5f (±%dm)",
                    currentLatitude, currentLongitude, Math.max(3, Math.round(currentAccuracy))));
        }
        if (tvVehicles != null) tvVehicles.setText(String.valueOf(selectedVehiclesCount));
        if (tvInjured != null) {
            tvInjured.setText(String.valueOf(selectedInjuredCount));
            tvInjured.setTextColor(Color.parseColor(selectedInjuredCount > 0 ? "#B91C1C" : "#0F2442"));
        }
        if (boxInjured != null && selectedInjuredCount > 0) {
            boxInjured.setBackgroundTintList(ColorStateList.valueOf(Color.parseColor("#FEE2E2")));
        }
        if (tvEvidence != null) tvEvidence.setText(mediaSummary);

        android.widget.ImageView ivReviewPhoto = dialogView.findViewById(R.id.ivReviewEvidencePhoto);
        if (ivReviewPhoto != null && photoBase64 != null && !photoBase64.trim().isEmpty()) {
            try {
                byte[] decoded = Base64.decode(photoBase64, Base64.DEFAULT | Base64.NO_WRAP);
                android.graphics.Bitmap bmp = android.graphics.BitmapFactory.decodeByteArray(decoded, 0, decoded.length);
                if (bmp != null) {
                    ivReviewPhoto.setImageBitmap(bmp);
                    ivReviewPhoto.setVisibility(android.view.View.VISIBLE);
                }
            } catch (Exception e) {
                e.printStackTrace();
            }
        }

        StringBuilder extraBuilder = new StringBuilder();
        if (!extraNotes.isEmpty()) {
            extraBuilder.append("Notes: ").append(extraNotes);
        }
        if (!bloodType.isEmpty()) {
            if (extraBuilder.length() > 0) extraBuilder.append("  •  ");
            extraBuilder.append("Blood Type: ").append(bloodType);
        }
        if (tvExtra != null && extraBuilder.length() > 0) {
            tvExtra.setText(extraBuilder.toString());
            tvExtra.setVisibility(View.VISIBLE);
        }

        if (btnSendSms != null) {
            String smsLabel = (!icePhone.isEmpty() && !iceName.isEmpty())
                    ? "Send + SMS " + iceName
                    : "Send + SMS Family";
            btnSendSms.setText(smsLabel);
        }

        AlertDialog reviewDialog = new AlertDialog.Builder(this)
                .setView(dialogView)
                .create();

        if (reviewDialog.getWindow() != null) {
            reviewDialog.getWindow().setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
        }

        if (btnConfirm != null) {
            btnConfirm.setOnClickListener(v -> {
                reviewDialog.dismiss();
                sendEmergencyReportToResponders(false);
            });
        }
        if (btnSendSms != null) {
            btnSendSms.setOnClickListener(v -> {
                reviewDialog.dismiss();
                sendEmergencyReportToResponders(true);
            });
        }
        if (btnEdit != null) {
            btnEdit.setOnClickListener(v -> reviewDialog.dismiss());
        }

        reviewDialog.show();
    }

    private void sendEmergencyReportToResponders(boolean alsoOpenFamilySms) {
        String typeDisplay = actvIncidentType != null ? actvIncidentType.getText().toString() : "Road Accident / Collision";
        String location = etLocation != null && etLocation.getText() != null ? etLocation.getText().toString().trim() : "Barangay Poblacion, Valencia City";
        int vehiclesCount = selectedVehiclesCount;
        int injuredCount = selectedInjuredCount;
        int peopleCount = Math.max(1, Math.max(vehiclesCount, injuredCount + 1));
        String barangay = location.contains(",") ? location.split(",")[0].trim() : location;
        String extraNotes = etQuickDetails != null && etQuickDetails.getText() != null
                ? etQuickDetails.getText().toString().trim() : "";

        String bloodType = sessionManager.getBloodType();
        String medNotes = sessionManager.getMedicalNotes();
        String iceName = sessionManager.getEmergencyContactName();
        String icePhone = sessionManager.getEmergencyContactPhone();

        StringBuilder descBuilder = new StringBuilder();
        if (!extraNotes.isEmpty()) {
            descBuilder.append(extraNotes).append(" • ");
        }
        if (!bloodType.isEmpty() || !medNotes.isEmpty()) {
            descBuilder.append("[Medical: ")
                    .append(bloodType.isEmpty() ? "" : "Blood " + bloodType + " ")
                    .append(medNotes)
                    .append("] • ");
        }
        if (!icePhone.isEmpty()) {
            descBuilder.append("[ICE: ").append(iceName.isEmpty() ? icePhone : iceName + " " + icePhone).append("] • ");
        }
        descBuilder.append("GPS (")
                .append(String.format(Locale.US, "%.5f, %.5f", currentLatitude, currentLongitude)).append(").");
        if (photoBase64 != null && !photoBase64.isEmpty()) descBuilder.append(" [Photo Attached]");
        if (hasVideo) descBuilder.append(" [Video Attached]");
        String description = descBuilder.toString();

        final String incidentType;
        if (typeDisplay.contains("Fire")) incidentType = "FIRE";
        else if (typeDisplay.contains("Medical")) incidentType = "MEDICAL_EMERGENCY";
        else if (typeDisplay.contains("Crime") || typeDisplay.contains("Security")) incidentType = "CRIME_SECURITY";
        else if (typeDisplay.contains("Disaster") || typeDisplay.contains("Rescue")) incidentType = "DISASTER_RESCUE";
        else if (typeDisplay.contains("Other")) incidentType = "OTHER_EMERGENCY";
        else incidentType = "ROAD_ACCIDENT";

        String incidentRef = "RPT-" + (10000 + (System.currentTimeMillis() % 89999));

        sessionManager.saveLocalReportWithFullDetails(incidentType, incidentRef, location, description, "PENDING", currentLatitude, currentLongitude, photoBase64, hasVideo, videoUri, vehiclesCount, peopleCount, injuredCount, evidenceMedia);

        try {
            JSONObject globalObj = new JSONObject();
            globalObj.put("incident_reference", incidentRef);
            globalObj.put("incident_type", incidentType);
            globalObj.put("current_status", "PENDING");
            globalObj.put("landmark_address", location);
            globalObj.put("barangay", barangay);
            globalObj.put("description", description);
            globalObj.put("latitude", currentLatitude);
            globalObj.put("longitude", currentLongitude);
            globalObj.put("number_of_vehicles", vehiclesCount);
            globalObj.put("number_of_people", peopleCount);
            globalObj.put("number_of_injured", injuredCount);
            globalObj.put("reporter_name", sessionManager.getUserName());
            globalObj.put("reporter_phone", sessionManager.getUserPhone());
            globalObj.put("photo_base64", photoBase64);
            globalObj.put("has_video", hasVideo);
            globalObj.put("video_uri", videoUri);
            globalObj.put("evidence_media", evidenceMedia);
            globalObj.put("created_at", new SimpleDateFormat("MMM dd, yyyy • hh:mm a", Locale.getDefault()).format(new Date()));
            ValenciaGlobalIncidentStore.addReport(globalObj);

            JSONObject alertObj = new JSONObject();
            alertObj.put("title", "🚨 Accident Report Submitted: #" + incidentRef);
            alertObj.put("message", "Your " + incidentType.replace("_", " ").toLowerCase(Locale.ROOT) + " report has been submitted.");
            alertObj.put("timestamp", new SimpleDateFormat("MMM dd, yyyy • hh:mm a", Locale.getDefault()).format(new Date()));
            sessionManager.saveAlertNotification(alertObj);
            ValenciaGlobalIncidentStore.addNotification(alertObj);
            com.example.accidentreportandmonitoringsystem.notifications.ArmsNotificationHelper.showEmergencyNotification(
                    this,
                    "Accident Report Submitted: #" + incidentRef,
                    incidentType.replace("_", " ") + " at " + location
            );
        } catch (Exception ignored) {}

        Toast.makeText(this, "🚨 Accident report sent! Ref: " + incidentRef, Toast.LENGTH_LONG).show();

        String authToken = sessionManager.getAuthToken();
        boolean isLoggedInCitizen = (authToken != null && !authToken.trim().isEmpty());

        Intent intent;
        if (isLoggedInCitizen) {
            intent = new Intent(IncidentLocationActivity.this, CitizenDashboardActivity.class);
            intent.putExtra("open_tab", 1);
        } else {
            intent = new Intent(IncidentLocationActivity.this, WelcomeActivity.class);
        }
        intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);

        if (alsoOpenFamilySms) {
            try {
                String smsTarget = !icePhone.isEmpty() ? icePhone : "";
                String osmUrl = String.format(Locale.US,
                        "https://www.openstreetmap.org/?mlat=%.6f&mlon=%.6f#map=18/%.6f/%.6f",
                        currentLatitude, currentLongitude, currentLatitude, currentLongitude);
                String smsBody = "🚨 EMERGENCY SOS (" + incidentRef + "): I reported a "
                        + typeDisplay + " at " + location + ". Live Free Map: " + osmUrl;
                Intent smsIntent = new Intent(Intent.ACTION_SENDTO, android.net.Uri.parse("smsto:" + smsTarget));
                smsIntent.putExtra("sms_body", smsBody);
                startActivity(smsIntent);
            } catch (Exception ignored) {}
        }

        finish();

        try {
            JSONArray selResponders = new JSONArray();
            selResponders.put("PNP");
            if (injuredCount > 0 || "MEDICAL_EMERGENCY".equals(incidentType)) {
                selResponders.put("RED_CROSS");
            }
            if ("FIRE".equals(incidentType) || "DISASTER_RESCUE".equals(incidentType)) {
                selResponders.put("BFP");
            }

            final String idempotencyKey = java.util.UUID.randomUUID().toString();
            JSONObject payload = new JSONObject();
            payload.put("idempotency_key", idempotencyKey);
            payload.put("incident_type", incidentType);
            payload.put("accident_type", incidentType);
            payload.put("landmark_address", location);
            payload.put("location_description", location);
            payload.put("barangay", barangay);
            payload.put("description", description);
            payload.put("latitude", currentLatitude);
            payload.put("longitude", currentLongitude);
            payload.put("location_accuracy", (double) currentAccuracy);
            payload.put("number_of_vehicles", vehiclesCount);
            payload.put("number_of_people", peopleCount);
            payload.put("number_of_injured", injuredCount);
            payload.put("photo_base64", photoBase64);
            payload.put("has_video", hasVideo);
            payload.put("video_uri", videoUri);
            payload.put("evidence_media", evidenceMedia);
            payload.put("selected_responders", selResponders);

            final String fallbackEndpoint = "/reports";
            com.example.accidentreportandmonitoringsystem.data.repository.IncidentRepository repo =
                    new com.example.accidentreportandmonitoringsystem.data.repository.IncidentRepository();
            ApiClient.ApiCallback cb = new ApiClient.ApiCallback() {
                @Override
                public void onSuccess(JSONObject response) {
                    sessionManager.updateLocalReportSyncStatus(incidentRef, "SYNCED");
                }
                @Override
                public void onError(int statusCode, String errorMessage) {
                    sessionManager.enqueuePendingSyncReport(idempotencyKey, incidentRef, fallbackEndpoint, payload, authToken);
                }
            };
            repo.submitCitizenReport(payload, authToken, cb);
        } catch (Exception ignored) {}
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, @NonNull String[] permissions, @NonNull int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == LOCATION_PERMISSION_REQUEST_CODE) {
            if (grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                startLiveGpsUpdates();
            } else {
                Toast.makeText(this, "Location permission denied. Using default Valencia City coordinates.", Toast.LENGTH_LONG).show();
            }
        }
    }

    private void initFreeNavigationUi() {
        navTts = new android.speech.tts.TextToSpeech(this, status -> {
            if (status == android.speech.tts.TextToSpeech.SUCCESS && navTts != null) {
                navTts.setLanguage(Locale.US);
            }
        });

        if (btnStartNavigation != null) {
            btnStartNavigation.setOnClickListener(v -> {
                if (isNavigating) {
                    stopTurnByTurnNavigation();
                } else {
                    startTurnByTurnNavigation();
                }
            });
        }

        if (btnViewAllSteps != null) {
            btnViewAllSteps.setOnClickListener(v -> showAllTurnStepsDialog());
        }

        if (btnRecenterNav != null) {
            btnRecenterNav.setOnClickListener(v -> {
                if (osmMapView != null) {
                    osmMapView.getController().animateTo(new GeoPoint(activeStartLat, activeStartLng), 18.0, 400L);
                }
            });
        }

        if (btnSimulateNav != null) {
            btnSimulateNav.setOnClickListener(v -> toggleSimulatedDrive());
        }

        if (btnOpenGoogleMaps != null) {
            btnOpenGoogleMaps.setOnClickListener(v -> openDirectionsInGoogleMaps());
        }

        if (btnNavMarkOnScene != null) {
            if (isCitizenTrackingMode) {
                btnNavMarkOnScene.setVisibility(View.GONE);
            } else {
                btnNavMarkOnScene.setOnClickListener(v -> {
                    String ref = getIntent().getStringExtra("incident_ref");
                    if (ref != null && !ref.isEmpty()) {
                        sessionManager.updateLocalReportStatus(ref, "ON_SCENE");
                        ValenciaGlobalIncidentStore.updateStatus(ref, "ON_SCENE");
                        String token = sessionManager.getAuthToken();
                        if (token != null && !token.startsWith("arms_offline_")) {
                            new com.example.accidentreportandmonitoringsystem.data.repository.IncidentRepository()
                                    .updateResponderStatus(ref, "ON_SCENE", null, token, new ApiClient.ApiCallback() {
                                        @Override
                                        public void onSuccess(JSONObject response) {}
                                        @Override
                                        public void onError(int statusCode, String errorMessage) {}
                                    });
                        }
                    }

                    Toast.makeText(this, "✓ Marked ON SCENE! Opening case workbench...", Toast.LENGTH_SHORT).show();
                    finish();
                });
            }
        }

        if (btnToggleNavVoice != null) {
            btnToggleNavVoice.setOnClickListener(v -> {
                isVoiceMuted = !isVoiceMuted;
                btnToggleNavVoice.setText(isVoiceMuted ? "🔇" : "🔊");
                if (isVoiceMuted && navTts != null) {
                    navTts.stop();
                }
            });
        }
    }

    private void openDirectionsInGoogleMaps() {
        String appUrl = String.format(Locale.US, "google.navigation:q=%.6f,%.6f&mode=d",
                targetIncidentLat, targetIncidentLng);
        Intent googleMapsIntent = new Intent(Intent.ACTION_VIEW, android.net.Uri.parse(appUrl));
        googleMapsIntent.setPackage("com.google.android.apps.maps");
        try {
            startActivity(googleMapsIntent);
            return;
        } catch (ActivityNotFoundException ignored) {
            String webUrl = String.format(Locale.US,
                    "https://www.google.com/maps/dir/?api=1&destination=%.6f,%.6f&travelmode=driving",
                    targetIncidentLat, targetIncidentLng);
            try {
                startActivity(new Intent(Intent.ACTION_VIEW, android.net.Uri.parse(webUrl)));
            } catch (ActivityNotFoundException noMapHandler) {
                Toast.makeText(this, "No maps app or browser is available.", Toast.LENGTH_LONG).show();
            }
        }
    }

    private void startTurnByTurnNavigation() {
        isNavigating = true;
        currentStepIndex = 0;

        if (rlMapTopBar != null) rlMapTopBar.setVisibility(View.GONE);
        if (cardNavBanner != null) cardNavBanner.setVisibility(View.VISIBLE);
        if (layoutMapNavControls != null) layoutMapNavControls.setVisibility(View.VISIBLE);
        if (tvRouteInfoBadge != null) tvRouteInfoBadge.setVisibility(View.GONE);

        if (btnStartNavigation != null) {
            btnStartNavigation.setText("Exit Navigation");
            btnStartNavigation.setBackgroundTintList(ColorStateList.valueOf(Color.parseColor("#DC2626")));
        }

        if (osmMapView != null) {
            osmMapView.getController().animateTo(new GeoPoint(activeStartLat, activeStartLng), 18.0, 450L);
        }

        updateActiveTurnBanner();
        if (!navSteps.isEmpty()) {
            speakInstruction("Starting navigation. " + navSteps.get(0).instruction);
        } else {
            speakInstruction("Starting navigation toward the accident location in Valencia City.");
        }

        if (!isSimulatingDrive && routePolylinePoints.size() >= 2) {
            toggleSimulatedDrive();
        }
    }

    private void stopTurnByTurnNavigation() {
        isNavigating = false;
        stopSimulatedDrive();
        if (navTts != null) navTts.stop();

        if (rlMapTopBar != null) rlMapTopBar.setVisibility(View.VISIBLE);
        if (cardNavBanner != null) cardNavBanner.setVisibility(View.GONE);
        if (layoutMapNavControls != null) layoutMapNavControls.setVisibility(View.GONE);

        if (btnStartNavigation != null) {
            btnStartNavigation.setText("Start Navigation");
            btnStartNavigation.setBackgroundTintList(ColorStateList.valueOf(Color.parseColor("#1D4ED8")));
        }

        updateBottomNavSummary(totalRouteDistanceMeters, totalRouteDurationSeconds);
        if (osmMapView != null && activeRouteLine != null && activeRouteLine.getActualPoints().size() >= 2) {
            try {
                BoundingBox box = BoundingBox.fromGeoPoints(activeRouteLine.getActualPoints());
                osmMapView.zoomToBoundingBox(box, true, 80);
            } catch (Exception ignored) {}
        }
    }

    private void updateBottomNavSummary(double distMeters, double durSeconds) {
        int mins = Math.max(1, (int) Math.round(durSeconds / 60.0));
        String distText = distMeters >= 1000.0
                ? String.format(Locale.US, "%.1f km", distMeters / 1000.0)
                : String.format(Locale.US, "%d m", Math.max(10, (int) Math.round(distMeters)));
        String arrivalTime = new SimpleDateFormat("hh:mm a", Locale.getDefault())
                .format(new Date(System.currentTimeMillis() + (long) (durSeconds * 1000)));

        if (tvNavEta != null) {
            tvNavEta.setText(mins + (mins == 1 ? " min" : " mins"));
        }
        if (tvNavDistanceArrival != null) {
            tvNavDistanceArrival.setText(distText + " • Arrive " + arrivalTime);
        }
    }

    private void updateActiveTurnBanner() {
        if (navSteps.isEmpty()) {
            if (tvNavTurnIcon != null) tvNavTurnIcon.setText("↑");
            if (tvNavStepDistance != null) tvNavStepDistance.setText("Navigating");
            if (tvNavInstruction != null) tvNavInstruction.setText("Follow blue route to accident");
            if (tvNavNextStep != null) tvNavNextStep.setText("Valencia City, Bukidnon");
            return;
        }

        int idx = Math.min(currentStepIndex, navSteps.size() - 1);
        NavStep cur = navSteps.get(idx);
        if (tvNavTurnIcon != null) tvNavTurnIcon.setText(cur.turnIcon);
        if (tvNavStepDistance != null) tvNavStepDistance.setText(formatDistanceShort(cur.distanceMeters));
        if (tvNavInstruction != null) tvNavInstruction.setText(cur.instruction);

        if (tvNavNextStep != null) {
            if (idx + 1 < navSteps.size()) {
                NavStep next = navSteps.get(idx + 1);
                tvNavNextStep.setText("Then: " + next.instruction);
            } else {
                tvNavNextStep.setText("Destination ahead — Valencia City");
            }
        }
    }

    private void updateNavigationProgress(double curLat, double curLng) {
        activeStartLat = curLat;
        activeStartLng = curLng;

        updateNativeResponderTracker(curLat, curLng, true);

        double distToDest = haversineMeters(curLat, curLng, targetIncidentLat, targetIncidentLng);
        if (distToDest <= 30.0) {
            if (tvNavTurnIcon != null) tvNavTurnIcon.setText("🏁");
            if (tvNavStepDistance != null) tvNavStepDistance.setText("0 m");
            if (tvNavInstruction != null) tvNavInstruction.setText("You have arrived at the accident location");
            if (tvNavNextStep != null) tvNavNextStep.setText("Mark yourself On Scene when ready");
            if (tvNavEta != null) tvNavEta.setText("Arrived");
            if (tvNavDistanceArrival != null) tvNavDistanceArrival.setText("0 m remaining");
            speakInstruction("You have arrived at the accident location.");
            stopSimulatedDrive();
            return;
        }

        if (currentStepIndex + 1 < navSteps.size()) {
            NavStep nextStep = navSteps.get(currentStepIndex + 1);
            double distToNext = haversineMeters(curLat, curLng, nextStep.lat, nextStep.lng);
            if (tvNavStepDistance != null) {
                tvNavStepDistance.setText("In " + formatDistanceShort(distToNext));
            }
            if (distToNext <= 35.0) {
                currentStepIndex++;
                updateActiveTurnBanner();
                speakInstruction(navSteps.get(currentStepIndex).instruction);
            }
        }

        double estRemainingDur = totalRouteDistanceMeters > 1.0
                ? totalRouteDurationSeconds * Math.min(1.0, distToDest / totalRouteDistanceMeters)
                : Math.max(60.0, (distToDest / 1000.0) / 35.0 * 3600.0);
        updateBottomNavSummary(distToDest, Math.max(30.0, estRemainingDur));
    }

    private void toggleSimulatedDrive() {
        if (isSimulatingDrive) {
            stopSimulatedDrive();
            return;
        }
        if (routePolylinePoints.size() < 2) {
            Toast.makeText(this, "Waiting for road route to finish loading...", Toast.LENGTH_SHORT).show();
            return;
        }

        isSimulatingDrive = true;
        simPointIndex = 0;
        if (btnSimulateNav != null) btnSimulateNav.setText("Stop Drive");

        navSimRunnable = new Runnable() {
            @Override
            public void run() {
                if (!isSimulatingDrive || !isNavigating || simPointIndex >= routePolylinePoints.size()) {
                    stopSimulatedDrive();
                    return;
                }
                double[] pt = routePolylinePoints.get(simPointIndex);
                updateNavigationProgress(pt[0], pt[1]);
                pushLiveResponderLocation(pt[0], pt[1]);
                simPointIndex++;
                navSimHandler.postDelayed(this, 700);
            }
        };
        navSimHandler.post(navSimRunnable);
    }

    private void stopSimulatedDrive() {
        isSimulatingDrive = false;
        if (navSimRunnable != null) {
            navSimHandler.removeCallbacks(navSimRunnable);
        }
        if (btnSimulateNav != null) btnSimulateNav.setText("Preview Drive");
    }

    private void showAllTurnStepsDialog() {
        if (navSteps.isEmpty()) {
            Toast.makeText(this, "Route directions are still loading...", Toast.LENGTH_SHORT).show();
            return;
        }
        String[] items = new String[navSteps.size()];
        for (int i = 0; i < navSteps.size(); i++) {
            NavStep s = navSteps.get(i);
            items[i] = s.turnIcon + "  " + s.instruction + "  (" + formatDistanceShort(s.distanceMeters) + ")";
        }
        new MaterialAlertDialogBuilder(this)
                .setTitle("Turn-by-Turn Directions (Free OSRM)")
                .setItems(items, null)
                .setPositiveButton("Close", null)
                .show();
    }

    private void speakInstruction(String text) {
        if (isVoiceMuted || navTts == null || text == null || text.isEmpty()) return;
        try {
            navTts.speak(text, android.speech.tts.TextToSpeech.QUEUE_FLUSH, null, "arms_nav");
        } catch (Exception ignored) {}
    }

    private NavStep buildNavStepFromOsrm(JSONObject st) {
        NavStep ns = new NavStep();
        ns.distanceMeters = st.optDouble("distance", 0.0);
        ns.durationSeconds = st.optDouble("duration", 0.0);
        String roadName = st.optString("name", "").trim();
        JSONObject maneuver = st.optJSONObject("maneuver");
        String type = maneuver != null ? maneuver.optString("type", "continue") : "continue";
        String modifier = maneuver != null ? maneuver.optString("modifier", "") : "";
        JSONArray loc = maneuver != null ? maneuver.optJSONArray("location") : null;
        if (loc != null && loc.length() >= 2) {
            ns.lng = loc.optDouble(0, targetIncidentLng);
            ns.lat = loc.optDouble(1, targetIncidentLat);
        } else {
            ns.lat = targetIncidentLat;
            ns.lng = targetIncidentLng;
        }

        String streetSuffix = roadName.isEmpty() ? "" : " onto " + roadName;
        if ("arrive".equalsIgnoreCase(type)) {
            ns.turnIcon = "🏁";
            ns.instruction = "Arrive at accident location";
        } else if ("depart".equalsIgnoreCase(type)) {
            ns.turnIcon = "↑";
            ns.instruction = "Head " + (modifier.isEmpty() ? "forward" : modifier) + (roadName.isEmpty() ? "" : " on " + roadName);
        } else if ("roundabout".equalsIgnoreCase(type) || "rotary".equalsIgnoreCase(type)) {
            ns.turnIcon = "↻";
            ns.instruction = "Enter roundabout" + streetSuffix;
        } else if (modifier.contains("right")) {
            ns.turnIcon = modifier.contains("slight") ? "↗" : "↱";
            ns.instruction = (modifier.contains("slight") ? "Keep right" : "Turn right") + streetSuffix;
        } else if (modifier.contains("left")) {
            ns.turnIcon = modifier.contains("slight") ? "↖" : "↰";
            ns.instruction = (modifier.contains("slight") ? "Keep left" : "Turn left") + streetSuffix;
        } else if (modifier.contains("uturn")) {
            ns.turnIcon = "↺";
            ns.instruction = "Make a U-turn" + streetSuffix;
        } else {
            ns.turnIcon = "↑";
            ns.instruction = "Continue straight" + (roadName.isEmpty() ? "" : " on " + roadName);
        }
        return ns;
    }

    private String formatDistanceShort(double meters) {
        if (meters >= 1000.0) {
            return String.format(Locale.US, "%.1f km", meters / 1000.0);
        }
        return Math.max(10, (int) Math.round(meters)) + " m";
    }

    private double haversineMeters(double lat1, double lon1, double lat2, double lon2) {
        double R = 6371000.0;
        double dLat = Math.toRadians(lat2 - lat1);
        double dLon = Math.toRadians(lon2 - lon1);
        double a = Math.sin(dLat / 2) * Math.sin(dLat / 2)
                + Math.cos(Math.toRadians(lat1)) * Math.cos(Math.toRadians(lat2))
                * Math.sin(dLon / 2) * Math.sin(dLon / 2);
        return 2 * R * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a));
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (osmMapView != null) {
            osmMapView.onResume();
        }
    }

    @Override
    protected void onPause() {
        super.onPause();
        if (osmMapView != null) {
            osmMapView.onPause();
        }
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        stopSimulatedDrive();
        if (navTts != null) {
            try {
                navTts.stop();
                navTts.shutdown();
            } catch (Exception ignored) {}
        }
        routeExecutor.shutdownNow();
        if (trackingPollRunnable != null) {
            trackingPollHandler.removeCallbacks(trackingPollRunnable);
        }
        if (locationManager != null) {
            try {
                locationManager.removeUpdates(this);
            } catch (Exception ignored) {}
        }
    }
}
