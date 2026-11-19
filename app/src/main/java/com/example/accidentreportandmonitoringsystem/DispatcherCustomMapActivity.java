package com.example.accidentreportandmonitoringsystem;

import android.annotation.SuppressLint;
import android.graphics.Color;
import android.os.Bundle;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.ImageButton;
import androidx.appcompat.app.AppCompatActivity;
import com.example.accidentreportandmonitoringsystem.remote.SessionManager;
import com.example.accidentreportandmonitoringsystem.remote.ValenciaGlobalIncidentStore;
import org.json.JSONArray;
import org.json.JSONObject;

public class DispatcherCustomMapActivity extends AppCompatActivity {

    private WebView mapWebViewCustom;
    private SessionManager sessionManager;

    @SuppressLint("SetJavaScriptEnabled")
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(Color.parseColor("#142B4A")));
        setContentView(R.layout.activity_dispatcher_custom_map);

        sessionManager = new SessionManager(this);

        ImageButton ibBack = findViewById(R.id.ibBack);
        if (ibBack != null) {
            ibBack.setOnClickListener(v -> finish());
        }

        mapWebViewCustom = findViewById(R.id.mapWebViewCustom);
        if (mapWebViewCustom != null) {
            mapWebViewCustom.setLayerType(android.view.View.LAYER_TYPE_HARDWARE, null);
            mapWebViewCustom.setBackgroundColor(Color.parseColor("#142B4A"));
            WebSettings webSettings = mapWebViewCustom.getSettings();
            webSettings.setJavaScriptEnabled(true);
            webSettings.setDomStorageEnabled(true);
            webSettings.setLoadWithOverviewMode(true);
            webSettings.setUseWideViewPort(true);
            webSettings.setCacheMode(WebSettings.LOAD_CACHE_ELSE_NETWORK);
            webSettings.setMixedContentMode(WebSettings.MIXED_CONTENT_ALWAYS_ALLOW);
            mapWebViewCustom.setWebViewClient(new WebViewClient());

            loadOpenStreetMapHtml();
        }
    }

    private void loadOpenStreetMapHtml() {
        new Thread(() -> {
            try {
                JSONArray globalReports = ValenciaGlobalIncidentStore.getReports();
                JSONArray localReports = sessionManager.getLocalReports();

                StringBuilder markersJs = new StringBuilder();
                markersJs.append("var map = L.map('map').setView([7.9064, 125.0942], 14);\n");
                markersJs.append("L.tileLayer('https://{s}.tile.openstreetmap.org/{z}/{x}/{y}.png', { maxZoom: 20, attribution: '&copy; OpenStreetMap' }).addTo(map);\n");
                markersJs.append("var radarIcon = L.divIcon({className: 'custom-radar', html: '<div style=\"position:relative; width:28px; height:28px;\"><div style=\"position:absolute; top:6px; left:6px; width:16px; height:16px; background:#D92D39; border-radius:50%; border:2px solid white; box-shadow:0 0 10px #D92D39;\"></div><div style=\"position:absolute; top:0; left:0; width:28px; height:28px; border:2px solid #D92D39; border-radius:50%; animation: radarPulse 2s infinite;\"></div></div>', iconSize: [28, 28], iconAnchor: [14, 14]});\n");

                long now = System.currentTimeMillis();
                long oneMonthMillis = 30L * 24 * 60 * 60 * 1000L;
                int index = 0;

                if (globalReports != null) {
                    for (int i = 0; i < globalReports.length(); i++) {
                        JSONObject rep = globalReports.getJSONObject(i);
                        String ref = rep.optString("incident_reference", "ARMS-VAL");
                        long t = rep.optLong("timestamp_millis", now);
                        if (now - t <= oneMonthMillis) {
                            double lat = rep.optDouble("latitude", 7.9064) + (index * 0.00008);
                            double lng = rep.optDouble("longitude", 125.0942) + (index * 0.00008);
                            index++;
                            String type = rep.optString("incident_type", "EMERGENCY");
                            String address = rep.optString("landmark_address", "Valencia City");
                            String createdAt = rep.optString("created_at", "Just now");

                            markersJs.append("L.marker([").append(lat).append(", ").append(lng).append("], {icon: radarIcon}).addTo(map)")
                                     .append(".bindPopup('<b>🚨 ").append(type.replace("_", " ")).append("</b><br>")
                                     .append("📍 ").append(address.replace("'", "\\'")).append("<br>")
                                     .append("🕒 ").append(createdAt).append("<br>")
                                     .append("Ref: #").append(ref).append("');\n");
                        }
                    }
                }
                if (localReports != null) {
                    for (int i = 0; i < localReports.length(); i++) {
                        JSONObject rep = localReports.getJSONObject(i);
                        String ref = rep.optString("incident_reference", "ARMS-VAL");
                        long t = rep.optLong("timestamp_millis", now);
                        if (now - t <= oneMonthMillis) {
                            double lat = rep.optDouble("latitude", 7.9064) + (index * 0.00008);
                            double lng = rep.optDouble("longitude", 125.0942) + (index * 0.00008);
                            index++;
                            String type = rep.optString("incident_type", "EMERGENCY");
                            String address = rep.optString("landmark_address", "Valencia City");
                            String createdAt = rep.optString("created_at", "Just now");

                            markersJs.append("L.marker([").append(lat).append(", ").append(lng).append("], {icon: radarIcon}).addTo(map)")
                                     .append(".bindPopup('<b>🚨 ").append(type.replace("_", " ")).append("</b><br>")
                                     .append("📍 ").append(address.replace("'", "\\'")).append("<br>")
                                     .append("🕒 ").append(createdAt).append("<br>")
                                     .append("Ref: #").append(ref).append("');\n");
                        }
                    }
                }

                String mapHtml = "<!DOCTYPE html><html><head>" +
                        "<meta name=\"viewport\" content=\"width=device-width, initial-scale=1.0\">" +
                        "<link rel=\"stylesheet\" href=\"https://unpkg.com/leaflet@1.9.4/dist/leaflet.css\" />" +
                        "<script src=\"https://unpkg.com/leaflet@1.9.4/dist/leaflet.js\"></script>" +
                        "<style>" +
                        "body { margin:0; padding:0; background:#142B4A; }" +
                        "#map { width:100%; height:100vh; }" +
                        "@keyframes radarPulse { 0% { transform: scale(0.4); opacity: 1; } 100% { transform: scale(2.5); opacity: 0; } }" +
                        "</style>" +
                        "</head><body>" +
                        "<div id=\"map\"></div>" +
                        "<script>" +
                        markersJs.toString() +
                        "</script>" +
                        "</body></html>";

                runOnUiThread(() -> {
                    if (mapWebViewCustom != null) {
                        mapWebViewCustom.loadDataWithBaseURL("https://example.com", mapHtml, "text/html", "UTF-8", null);
                    }
                });
            } catch (Exception ignored) {}
        }).start();
    }
}
