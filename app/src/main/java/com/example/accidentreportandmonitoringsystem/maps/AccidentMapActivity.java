package com.example.accidentreportandmonitoringsystem.maps;

import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.Drawable;
import android.os.Bundle;
import android.preference.PreferenceManager;
import android.widget.ImageButton;
import android.widget.TextView;
import android.widget.Toast;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import com.example.accidentreportandmonitoringsystem.IncidentLocationActivity;
import com.example.accidentreportandmonitoringsystem.R;
import com.example.accidentreportandmonitoringsystem.location.LocationHelper;
import com.example.accidentreportandmonitoringsystem.remote.ApiClient;
import com.example.accidentreportandmonitoringsystem.remote.SessionManager;
import com.example.accidentreportandmonitoringsystem.remote.ValenciaGlobalIncidentStore;
import com.google.android.material.button.MaterialButton;
import org.json.JSONArray;
import org.json.JSONObject;
import org.osmdroid.config.Configuration;
import org.osmdroid.tileprovider.tilesource.OnlineTileSourceBase;
import org.osmdroid.tileprovider.tilesource.TileSourceFactory;
import org.osmdroid.util.GeoPoint;
import org.osmdroid.util.MapTileIndex;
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
 * 100% Free Native Pure Java Map Activity powered by OSMDroid (`org.osmdroid:osmdroid-android`).
 * Features:
 * - Zero API key & zero credit card required forever
 * - Automatic offline disk tile caching for low-signal Bukidnon highways
 * - Road Map <-> Satellite Imagery instant layer toggle
 * - Official Valencia City Emergency Agency Station pins (PNP, Red Cross, Fire Station, Medical Center)
 * - Live color-coded incident markers + native OSRM road route polyline + Voice Navigation launcher
 */
public class AccidentMapActivity extends AppCompatActivity {

    private static final int REQ_LOCATION_PERM = 4102;
    private static final GeoPoint VALENCIA_CENTER = new GeoPoint(7.9064, 125.0942);

    private static final OnlineTileSourceBase ESRI_SATELLITE = new OnlineTileSourceBase(
            "EsriWorldImagery",
            0,
            18,
            256,
            "",
            new String[]{"https://server.arcgisonline.com/ArcGIS/rest/services/World_Imagery/MapServer/tile/"}
    ) {
        @Override
        public String getTileURLString(long pMapTileIndex) {
            return getBaseUrl()
                    + MapTileIndex.getZoom(pMapTileIndex) + "/"
                    + MapTileIndex.getY(pMapTileIndex) + "/"
                    + MapTileIndex.getX(pMapTileIndex);
        }
    };

    private MapView mapView;
    private SessionManager sessionManager;
    private TextView tvSubtitle, tvSelectedTitle, tvSelectedDetails;
    private MaterialButton btnToggleLayer;
    private boolean isSatelliteMode = false;

    private final List<Marker> dynamicIncidentMarkers = new ArrayList<>();
    private Marker userGpsMarker = null;
    private Polyline activeRouteLine = null;
    private final ExecutorService routeExecutor = Executors.newSingleThreadExecutor();

    private double currentUserLat = VALENCIA_CENTER.getLatitude();
    private double currentUserLng = VALENCIA_CENTER.getLongitude();
    private double selectedLat = VALENCIA_CENTER.getLatitude();
    private double selectedLng = VALENCIA_CENTER.getLongitude();
    private String selectedRef = "";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        // Configure OSMDroid user-agent and automatic local tile cache
        Configuration.getInstance().load(getApplicationContext(), PreferenceManager.getDefaultSharedPreferences(getApplicationContext()));
        Configuration.getInstance().setUserAgentValue(getPackageName() + "/ARMS-ValenciaCity");

        setContentView(R.layout.activity_accident_map);

        sessionManager = new SessionManager(this);
        mapView = findViewById(R.id.osmMapView);
        tvSubtitle = findViewById(R.id.tvAccidentMapSubtitle);
        tvSelectedTitle = findViewById(R.id.tvSelectedPinTitle);
        tvSelectedDetails = findViewById(R.id.tvSelectedPinDetails);
        btnToggleLayer = findViewById(R.id.btnToggleMapLayer);

        setupNativeMap();

        ImageButton ibBack = findViewById(R.id.ibAccidentMapBack);
        if (ibBack != null) ibBack.setOnClickListener(v -> finish());

        if (btnToggleLayer != null) {
            btnToggleLayer.setOnClickListener(v -> toggleMapTileLayer());
        }

        MaterialButton btnRefresh = findViewById(R.id.btnRefreshMapPins);
        if (btnRefresh != null) btnRefresh.setOnClickListener(v -> loadIncidentPinsFromApi());

        MaterialButton btnCenterGps = findViewById(R.id.btnCenterMyGps);
        if (btnCenterGps != null) btnCenterGps.setOnClickListener(v -> centerOnDeviceLocation(true));

        MaterialButton btnOpenRoute = findViewById(R.id.btnOpenTurnByTurn);
        if (btnOpenRoute != null) {
            btnOpenRoute.setOnClickListener(v -> {
                Intent intent = new Intent(this, IncidentLocationActivity.class);
                intent.putExtra("is_dispatcher_map", true);
                intent.putExtra("incident_lat", selectedLat);
                intent.putExtra("incident_lng", selectedLng);
                intent.putExtra("station_lat", currentUserLat);
                intent.putExtra("station_lng", currentUserLng);
                if (!selectedRef.isEmpty()) {
                    intent.putExtra("incident_ref", selectedRef);
                }
                startActivity(intent);
            });
        }

        plotValenciaAgencyStations();
        centerOnDeviceLocation(false);
        loadIncidentPinsFromApi();
    }

    private void setupNativeMap() {
        if (mapView == null) return;
        mapView.setTileSource(TileSourceFactory.MAPNIK);
        mapView.setMultiTouchControls(true);
        mapView.getController().setZoom(14.5);
        mapView.getController().setCenter(VALENCIA_CENTER);

        RotationGestureOverlay rotationOverlay = new RotationGestureOverlay(mapView);
        rotationOverlay.setEnabled(true);
        mapView.getOverlays().add(rotationOverlay);

        CompassOverlay compassOverlay = new CompassOverlay(this, new InternalCompassOrientationProvider(this), mapView);
        compassOverlay.enableCompass();
        mapView.getOverlays().add(compassOverlay);
    }

    private void toggleMapTileLayer() {
        if (mapView == null) return;
        isSatelliteMode = !isSatelliteMode;
        mapView.setTileSource(isSatelliteMode ? ESRI_SATELLITE : TileSourceFactory.MAPNIK);
        if (btnToggleLayer != null) {
            btnToggleLayer.setText(isSatelliteMode ? "Road Map" : "Satellite");
        }
        mapView.invalidate();
    }

    private void plotValenciaAgencyStations() {
        if (mapView == null) return;
        addStationPin("PNP Valencia City Police Station", "Law Enforcement • (088) 828-1221", 7.9048, 125.0978, "#1E3A8A");
        addStationPin("Philippine Red Cross – Bukidnon Chapter", "Emergency Medical • (088) 828-1234", 7.9018, 125.0912, "#B91C1C");
        addStationPin("Valencia City Fire Station", "Rescue & Hazard Mitigation • (088) 828-1119", 7.9118, 125.0926, "#C2410C");
        addStationPin("Valencia Medical Center", "Receiving ER Hospital • (088) 828-5555", 7.9162, 125.0904, "#047857");
    }

    private void addStationPin(String name, String subtitle, double lat, double lng, String hexColor) {
        Marker m = new Marker(mapView);
        m.setPosition(new GeoPoint(lat, lng));
        m.setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER);
        m.setTitle(name);
        m.setSnippet(subtitle);
        m.setIcon(buildPinDrawable(Color.parseColor(hexColor), true));
        m.setOnMarkerClickListener((marker, mv) -> {
            selectedRef = "";
            selectedLat = lat;
            selectedLng = lng;
            if (tvSelectedTitle != null) tvSelectedTitle.setText(name);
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
            currentUserLat = nearValencia ? lat : VALENCIA_CENTER.getLatitude();
            currentUserLng = nearValencia ? lng : VALENCIA_CENTER.getLongitude();

            if (mapView == null) return;
            GeoPoint pt = new GeoPoint(currentUserLat, currentUserLng);
            if (userGpsMarker == null) {
                userGpsMarker = new Marker(mapView);
                userGpsMarker.setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER);
                userGpsMarker.setTitle("My Current Location");
                userGpsMarker.setIcon(buildPinDrawable(Color.parseColor("#2563EB"), false));
                mapView.getOverlays().add(userGpsMarker);
            }
            userGpsMarker.setPosition(pt);
            if (animateToUser) {
                mapView.getController().animateTo(pt, 16.0, 600L);
                Toast.makeText(this, "Centered on GPS (" + String.format(Locale.US, "%.4f, %.4f", currentUserLat, currentUserLng) + ")", Toast.LENGTH_SHORT).show();
            }
            mapView.invalidate();
        });
    }

    private void loadIncidentPinsFromApi() {
        String role = sessionManager.getUserRole();
        String token = sessionManager.getAuthToken();
        String endpoint = "CITIZEN".equalsIgnoreCase(role) ? "/reports/mine" : "/reports";

        ApiClient.get(endpoint, token, new ApiClient.ApiCallback() {
            @Override
            public void onSuccess(JSONObject response) {
                JSONArray arr = response.optJSONArray("reports");
                if (arr == null) arr = response.optJSONArray("incidents");
                if (arr == null || arr.length() == 0) {
                    JSONArray fallback = "CITIZEN".equalsIgnoreCase(role)
                            ? sessionManager.getLocalReports()
                            : ValenciaGlobalIncidentStore.getReports();
                    renderIncidentMarkers(fallback);
                } else {
                    renderIncidentMarkers(arr);
                }
            }

            @Override
            public void onError(int statusCode, String errorMessage) {
                JSONArray fallback = "CITIZEN".equalsIgnoreCase(role)
                        ? sessionManager.getLocalReports()
                        : ValenciaGlobalIncidentStore.getReports();
                renderIncidentMarkers(fallback);
            }
        });
    }

    private void renderIncidentMarkers(JSONArray reports) {
        if (mapView == null) return;

        for (Marker old : dynamicIncidentMarkers) {
            mapView.getOverlays().remove(old);
        }
        dynamicIncidentMarkers.clear();

        int count = 0;
        if (reports != null) {
            for (int i = 0; i < reports.length(); i++) {
                JSONObject r = reports.optJSONObject(i);
                if (r == null) continue;
                double lat = r.optDouble("latitude", Double.NaN);
                double lng = r.optDouble("longitude", Double.NaN);
                if (Double.isNaN(lat) || Double.isNaN(lng)) continue;

                final String ref = r.optString("incident_reference", r.optString("report_id", "RPT"));
                final String type = r.optString("incident_type", "ROAD_ACCIDENT").replace("_", " ");
                final String status = r.optString("current_status", r.optString("status", "PENDING")).toUpperCase(Locale.ROOT);
                final String addr = r.optString("landmark_address", "Valencia City, Bukidnon");
                final int injured = r.optInt("number_of_injured", 0);

                int pinColor;
                if ("RESOLVED".equals(status) || "COMPLETED".equals(status)) {
                    pinColor = Color.parseColor("#16865C");
                } else if ("SUBMITTED".equals(status) || "PENDING".equals(status) || "UNDER_REVIEW".equals(status)) {
                    pinColor = Color.parseColor("#D97706");
                } else {
                    pinColor = Color.parseColor("#DC2626");
                }

                Marker m = new Marker(mapView);
                m.setPosition(new GeoPoint(lat, lng));
                m.setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER);
                m.setTitle("#" + ref + " — " + type);
                m.setSnippet(status + " • " + addr + " (Injured: " + injured + ")");
                m.setIcon(buildPinDrawable(pinColor, false));
                m.setOnMarkerClickListener((marker, mv) -> {
                    selectedRef = ref;
                    selectedLat = lat;
                    selectedLng = lng;
                    if (tvSelectedTitle != null) {
                        tvSelectedTitle.setText("#" + ref + " • " + type + " [" + status + "]");
                    }
                    if (tvSelectedDetails != null) {
                        tvSelectedDetails.setText(String.format(
                                Locale.US, "%s • Injured: %d • (%.4f, %.4f)", addr, injured, lat, lng
                        ));
                    }
                    marker.showInfoWindow();
                    drawRoadRoutePolyline(currentUserLat, currentUserLng, lat, lng);
                    return true;
                });

                mapView.getOverlays().add(m);
                dynamicIncidentMarkers.add(m);
                count++;
            }
        }

        if (tvSubtitle != null) {
            tvSubtitle.setText(count + " incident pin(s) + 4 stations • Valencia City");
        }
        mapView.invalidate();
    }

    /**
     * Fetches a 100% free driving road geometry from OSRM and renders a blue Polyline on OSMDroid.
     */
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

    @Override
    protected void onResume() {
        super.onResume();
        if (mapView != null) mapView.onResume();
    }

    @Override
    protected void onPause() {
        super.onPause();
        if (mapView != null) mapView.onPause();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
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
