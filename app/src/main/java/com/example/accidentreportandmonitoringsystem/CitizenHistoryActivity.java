package com.example.accidentreportandmonitoringsystem;

import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.os.Bundle;
import android.util.Base64;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import androidx.appcompat.app.AppCompatActivity;
import com.example.accidentreportandmonitoringsystem.remote.SessionManager;
import org.json.JSONArray;
import org.json.JSONObject;

public class CitizenHistoryActivity extends AppCompatActivity {

    private SessionManager sessionManager;
    private LinearLayout containerReports;
    private long lastClickTime = 0;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_citizen_history);

        sessionManager = new SessionManager(this);
        containerReports = findViewById(R.id.containerReports);

        ImageButton ibBack = findViewById(R.id.ibBack);
        if (ibBack != null) {
            ibBack.setOnClickListener(v -> finish());
        }

        loadCategorizedHistoryAsync();
    }

    @Override
    protected void onResume() {
        super.onResume();
        loadCategorizedHistoryAsync();
    }

    private void loadCategorizedHistoryAsync() {
        if (containerReports == null) return;

        new Thread(() -> {
            try {
                JSONArray reports = sessionManager.getLocalReports();

                runOnUiThread(() -> {
                    if (containerReports == null) return;
                    containerReports.removeAllViews();

                    if (reports == null || reports.length() == 0) {
                        TextView tvEmpty = new TextView(this);
                        tvEmpty.setText("No incident history found yet.");
                        tvEmpty.setTextColor(getResources().getColor(R.color.arms_secondary_text, null));
                        tvEmpty.setPadding(24, 48, 24, 48);
                        containerReports.addView(tvEmpty);
                        return;
                    }

                    try {
                        // Categorize into Time Buckets: New Reports (1 Day / 24 Hours), Last 7 Days, 1 Month Ago, Older / Past Year
                        JSONArray bucket1Day = new JSONArray();
                        JSONArray bucket7Days = new JSONArray();
                        JSONArray bucket1Month = new JSONArray();
                        JSONArray bucketOlder = new JSONArray();

                        long now = System.currentTimeMillis();
                        long dayMillis = 24L * 60 * 60 * 1000L;

                        for (int i = 0; i < reports.length(); i++) {
                            JSONObject rep = reports.getJSONObject(i);
                            long timestamp = rep.optLong("timestamp_millis", now);
                            long diffMillis = now - timestamp;

                            if (diffMillis <= dayMillis) {
                                bucket1Day.put(rep);
                            } else if (diffMillis <= 7L * dayMillis) {
                                bucket7Days.put(rep);
                            } else if (diffMillis <= 30L * dayMillis) {
                                bucket1Month.put(rep);
                            } else {
                                bucketOlder.put(rep);
                            }
                        }

                        // Render Section: New Reports (1 Day / 24 Hours)
                        if (bucket1Day.length() > 0) {
                            addSectionHeader("⚡ New Reports (Last 24 Hours)");
                            for (int i = 0; i < bucket1Day.length(); i++) {
                                renderReportCard(bucket1Day.getJSONObject(i));
                            }
                        }

                        // Render Section: Last 7 Days
                        if (bucket7Days.length() > 0) {
                            addSectionHeader("🔥 Last 7 Days");
                            for (int i = 0; i < bucket7Days.length(); i++) {
                                renderReportCard(bucket7Days.getJSONObject(i));
                            }
                        }

                        // Render Section: 1 Month Ago
                        if (bucket1Month.length() > 0) {
                            addSectionHeader("📅 1 Month Ago");
                            for (int i = 0; i < bucket1Month.length(); i++) {
                                renderReportCard(bucket1Month.getJSONObject(i));
                            }
                        }

                        // Render Section: Older / Past Year
                        if (bucketOlder.length() > 0) {
                            addSectionHeader("📂 Older / Past Year");
                            for (int i = 0; i < bucketOlder.length(); i++) {
                                renderReportCard(bucketOlder.getJSONObject(i));
                            }
                        }
                    } catch (Exception ignored) {}
                });
            } catch (Exception ignored) {}
        }).start();
    }

    private void addSectionHeader(String title) {
        TextView tvHeader = new TextView(this);
        tvHeader.setText(title);
        tvHeader.setTextColor(Color.parseColor("#142B4A"));
        tvHeader.setTextSize(15f);
        tvHeader.setTypeface(null, android.graphics.Typeface.BOLD);
        tvHeader.setPadding(4, 28, 4, 8);
        containerReports.addView(tvHeader);
    }

    private void renderReportCard(JSONObject rep) {
        try {
            String ref = rep.optString("incident_reference", "ARMS-VAL");
            String type = rep.optString("incident_type", "EMERGENCY");
            String status = rep.optString("current_status", "SUBMITTED");
            String address = rep.optString("landmark_address", "Valencia City");
            String desc = rep.optString("description", "");
            String date = rep.optString("created_at", "Just now");
            String photoBase64 = rep.optString("photo_base64", "");

            View cardView = LayoutInflater.from(this).inflate(R.layout.item_recent_report, containerReports, false);

            TextView tvRef = cardView.findViewById(R.id.tvReportRef);
            TextView tvStatus = cardView.findViewById(R.id.tvReportStatus);
            TextView tvLocation = cardView.findViewById(R.id.tvReportLocation);
            TextView tvTime = cardView.findViewById(R.id.tvReportTime);
            ImageView ivThumb = cardView.findViewById(R.id.ivReportThumb);

            if (tvRef != null) tvRef.setText("#" + ref);
            if (tvStatus != null) {
                String displayStatus = status;
                if (displayStatus.toUpperCase().contains("DISPATCHED")) {
                    displayStatus = "DISPATCHED";
                }
                tvStatus.setText("● " + displayStatus);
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
                        ivThumb.setPadding(0, 0, 0, 0);
                        ivThumb.setImageTintList(null);
                        ivThumb.setScaleType(ImageView.ScaleType.CENTER_CROP);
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

            cardView.setOnClickListener(v -> {
                if (System.currentTimeMillis() - lastClickTime < 1000) return;
                lastClickTime = System.currentTimeMillis();

                Intent intent = new Intent(this, CitizenReportDetailsActivity.class);
                intent.putExtra("incident_type", type);
                intent.putExtra("incident_ref", ref);
                intent.putExtra("status", status);
                intent.putExtra("location", address);
                intent.putExtra("description", desc);
                intent.putExtra("photo_base64", photoBase64);
                startActivity(intent);
            });

            containerReports.addView(cardView);
        } catch (Exception ignored) {}
    }
}
