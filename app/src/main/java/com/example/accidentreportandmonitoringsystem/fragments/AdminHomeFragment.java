package com.example.accidentreportandmonitoringsystem.fragments;

import android.content.Intent;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.fragment.app.Fragment;
import com.example.accidentreportandmonitoringsystem.AdminCreateResponderActivity;
import com.example.accidentreportandmonitoringsystem.AdminDashboardActivity;
import com.example.accidentreportandmonitoringsystem.R;
import com.example.accidentreportandmonitoringsystem.remote.SessionManager;
import com.example.accidentreportandmonitoringsystem.remote.ValenciaGlobalIncidentStore;
import com.example.accidentreportandmonitoringsystem.remote.ValenciaGlobalUserStore;
import com.google.android.material.card.MaterialCardView;
import org.json.JSONArray;
import org.json.JSONObject;

public class AdminHomeFragment extends Fragment {

    private SessionManager sessionManager;
    private TextView tvAdminName;
    private TextView tvStatTotalUsers, tvStatStaffAccounts, tvStatTotalIncidents, tvStatResolvedIncidents;
    private MaterialCardView cardCreateResponder, cardManageUsers, cardIncidentRecords, cardAnalytics, cardCategoryAnalytics;
    private FrameLayout ibAdminNotification;
    private TextView tvViewAllActivities;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_admin_home, container, false);
        sessionManager = new SessionManager(requireContext());

        tvAdminName = view.findViewById(R.id.tvAdminName);
        tvStatTotalUsers = view.findViewById(R.id.tvStatTotalUsers);
        tvStatStaffAccounts = view.findViewById(R.id.tvStatStaffAccounts);
        tvStatTotalIncidents = view.findViewById(R.id.tvStatTotalIncidents);
        tvStatResolvedIncidents = view.findViewById(R.id.tvStatResolvedIncidents);

        cardCreateResponder = view.findViewById(R.id.cardQuickCreateResponder);
        cardManageUsers = view.findViewById(R.id.cardQuickManageUsers);
        cardIncidentRecords = view.findViewById(R.id.cardQuickIncidentRecords);
        cardAnalytics = view.findViewById(R.id.cardQuickAnalytics);
        cardCategoryAnalytics = view.findViewById(R.id.cardCategoryAnalytics);
        ibAdminNotification = view.findViewById(R.id.ibAdminNotification);
        tvViewAllActivities = view.findViewById(R.id.tvViewAllActivities);

        if (tvAdminName != null) {
            tvAdminName.setText(sessionManager.getUserName());
        }

        updateDynamicStats();

        View lineChartContainer = view.findViewById(R.id.containerLineChart);
        if (lineChartContainer != null) {
            lineChartContainer.post(() -> buildLineChart(view));
        }

        View barChartContainer = view.findViewById(R.id.containerGroupedBarChart);
        if (barChartContainer != null) {
            barChartContainer.post(() -> buildGroupedBarChart(view));
        }

        if (cardCreateResponder != null) {
            cardCreateResponder.setOnClickListener(v -> {
                Intent intent = new Intent(requireContext(), AdminCreateResponderActivity.class);
                startActivity(intent);
            });
        }

        if (cardManageUsers != null) {
            cardManageUsers.setOnClickListener(v -> {
                if (getActivity() instanceof AdminDashboardActivity) {
                    ((AdminDashboardActivity) getActivity()).switchToTab(1);
                }
            });
        }

        if (cardCategoryAnalytics != null) {
            cardCategoryAnalytics.setOnClickListener(v -> showCategoryAnalyticsDialog());
        }

        if (cardIncidentRecords != null) {
            cardIncidentRecords.setOnClickListener(v -> {
                Toast.makeText(requireContext(), "📋 Opening All Incident Records...", Toast.LENGTH_SHORT).show();
            });
        }

        if (cardAnalytics != null) {
            cardAnalytics.setOnClickListener(v -> showCategoryAnalyticsDialog());
        }

        if (ibAdminNotification != null) {
            ibAdminNotification.setOnClickListener(v -> {
                Toast.makeText(requireContext(), "🔔 No new system notifications.", Toast.LENGTH_SHORT).show();
            });
        }

        if (tvViewAllActivities != null) {
            tvViewAllActivities.setOnClickListener(v -> {
                if (getActivity() instanceof AdminDashboardActivity) {
                    ((AdminDashboardActivity) getActivity()).switchToTab(3);
                }
            });
        }

        return view;
    }

    private void showCategoryAnalyticsDialog() {
        new Thread(() -> {
            try {
                JSONArray globalReports = ValenciaGlobalIncidentStore.getReports();
                JSONArray localReports = sessionManager.getLocalReports();

                int accident = 0, fire = 0, medical = 0, crime = 0, disaster = 0, other = 0;

                JSONArray all = new JSONArray();
                if (globalReports != null) {
                    for (int i = 0; i < globalReports.length(); i++) all.put(globalReports.getJSONObject(i));
                }
                if (localReports != null) {
                    for (int i = 0; i < localReports.length(); i++) all.put(localReports.getJSONObject(i));
                }

                for (int i = 0; i < all.length(); i++) {
                    String type = all.getJSONObject(i).optString("incident_type", "").toUpperCase();
                    if (type.contains("ACCIDENT") || type.contains("ROAD")) accident++;
                    else if (type.contains("FIRE")) fire++;
                    else if (type.contains("MEDICAL") || type.contains("HEALTH")) medical++;
                    else if (type.contains("CRIME") || type.contains("POLICE")) crime++;
                    else if (type.contains("DISASTER") || type.contains("NATURAL")) disaster++;
                    else other++;
                }

                String summary = "📊 Incident Category Breakdown:\n\n" +
                        "🚗 Road Accidents: " + accident + "\n" +
                        "🔥 Fire Incidents: " + fire + "\n" +
                        "🏥 Medical Emergencies: " + medical + "\n" +
                        "🛡️ Crime Incidents: " + crime + "\n" +
                        "🌪️ Natural Disasters: " + disaster + "\n" +
                        "📌 Other Incidents: " + other + "\n\n" +
                        "Total Recorded: " + all.length();

                if (isAdded() && getActivity() != null) {
                    getActivity().runOnUiThread(() -> {
                        new AlertDialog.Builder(requireContext())
                            .setTitle("Incidents by Category")
                            .setMessage(summary)
                            .setPositiveButton("Close", null)
                            .show();
                    });
                }
            } catch (Exception e) {
                if (isAdded() && getActivity() != null) {
                    getActivity().runOnUiThread(() -> 
                        Toast.makeText(requireContext(), "Error loading category analytics", Toast.LENGTH_SHORT).show()
                    );
                }
            }
        }).start();
    }

    private void buildLineChart(View view) {
        FrameLayout container = view.findViewById(R.id.containerLineChart);
        if (container == null) return;
        container.removeAllViews();

        View curveView = new View(requireContext()) {
            @Override
            protected void onDraw(Canvas canvas) {
                super.onDraw(canvas);
                int w = getWidth();
                int h = getHeight();

                Paint linePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
                linePaint.setColor(Color.parseColor("#2563EB"));
                linePaint.setStrokeWidth(6f);
                linePaint.setStyle(Paint.Style.STROKE);

                Paint pointPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
                pointPaint.setColor(Color.parseColor("#FFFFFF"));
                pointPaint.setStyle(Paint.Style.FILL);

                Paint pointStroke = new Paint(Paint.ANTI_ALIAS_FLAG);
                pointStroke.setColor(Color.parseColor("#2563EB"));
                pointStroke.setStrokeWidth(4f);
                pointStroke.setStyle(Paint.Style.STROKE);

                Paint textPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
                textPaint.setColor(Color.parseColor("#142B4A"));
                textPaint.setTextSize(24f);
                textPaint.setTextAlign(Paint.Align.CENTER);

                float[] values = {120f, 189f, 78f, 160f, 210f, 208f, 137f, 175f, 290f, 350f, 240f, 342f};
                float maxVal = 400f;

                Path path = new Path();
                float stepX = (float) w / 11f;

                for (int i = 0; i < values.length; i++) {
                    float cx = i * stepX;
                    float cy = h - (values[i] / maxVal) * (h - 40f) - 20f;

                    if (i == 0) {
                        path.moveTo(cx, cy);
                    } else {
                        float prevCx = (i - 1) * stepX;
                        float prevCy = h - (values[i - 1] / maxVal) * (h - 40f) - 20f;
                        float controlX = (prevCx + cx) / 2f;
                        path.cubicTo(controlX, prevCy, controlX, cy, cx, cy);
                    }
                }

                canvas.drawPath(path, linePaint);

                for (int i = 0; i < values.length; i++) {
                    float cx = i * stepX;
                    float cy = h - (values[i] / maxVal) * (h - 40f) - 20f;

                    if (i == 1 || i == 2 || i == 5 || i == 6 || i == 9 || i == 11) {
                        canvas.drawCircle(cx, cy, 8f, pointPaint);
                        canvas.drawCircle(cx, cy, 8f, pointStroke);
                        canvas.drawText(String.valueOf((int) values[i]), cx, cy - 14f, textPaint);
                    }
                }
            }
        };

        curveView.setLayoutParams(new ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        container.addView(curveView);
    }

    private void buildGroupedBarChart(View view) {
        LinearLayout container = view.findViewById(R.id.containerGroupedBarChart);
        if (container == null) return;
        container.removeAllViews();

        int[] activeValues = {33, 19, 13, 10, 16};
        int[] resolvedValues = {32, 28, 10, 18, 18};
        int maxVal = 65;

        for (int i = 0; i < 5; i++) {
            LinearLayout col = new LinearLayout(requireContext());
            LinearLayout.LayoutParams colParams = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f);
            colParams.setMargins(8, 0, 8, 0);
            col.setLayoutParams(colParams);
            col.setGravity(Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
            col.setOrientation(LinearLayout.VERTICAL);

            LinearLayout barStack = new LinearLayout(requireContext());
            barStack.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            barStack.setOrientation(LinearLayout.VERTICAL);
            barStack.setGravity(Gravity.BOTTOM);

            View resolvedBar = new View(requireContext());
            int resH = (int) (110f * resolvedValues[i] / maxVal * getResources().getDisplayMetrics().density);
            LinearLayout.LayoutParams resParams = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Math.max(12, resH));
            resolvedBar.setLayoutParams(resParams);
            GradientDrawable resGd = new GradientDrawable();
            resGd.setShape(GradientDrawable.RECTANGLE);
            resGd.setCornerRadii(new float[]{6f, 6f, 6f, 6f, 0f, 0f, 0f, 0f});
            resGd.setColor(Color.parseColor("#2563EB"));
            resolvedBar.setBackground(resGd);

            View activeBar = new View(requireContext());
            int actH = (int) (110f * activeValues[i] / maxVal * getResources().getDisplayMetrics().density);
            LinearLayout.LayoutParams actParams = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Math.max(12, actH));
            actParams.setMargins(0, 4, 0, 0);
            activeBar.setLayoutParams(actParams);
            GradientDrawable actGd = new GradientDrawable();
            actGd.setShape(GradientDrawable.RECTANGLE);
            actGd.setCornerRadii(new float[]{0f, 0f, 0f, 0f, 6f, 6f, 6f, 6f});
            actGd.setColor(Color.parseColor("#16865C"));
            activeBar.setBackground(actGd);

            barStack.addView(resolvedBar);
            barStack.addView(activeBar);

            col.addView(barStack);
            container.addView(col);
        }
    }

    private void updateDynamicStats() {
        new Thread(() -> {
            try {
                JSONArray globalReports = ValenciaGlobalIncidentStore.getReports();
                JSONArray localReports = sessionManager.getLocalReports();
                JSONArray resolvedHistory = ValenciaGlobalIncidentStore.getResolvedHistory();
                JSONArray users = ValenciaGlobalUserStore.getUsers();

                int totalIncidents = 0;
                if (globalReports != null) totalIncidents += globalReports.length();
                if (localReports != null) totalIncidents += localReports.length();

                int resolvedCount = 0;
                if (resolvedHistory != null) resolvedCount += resolvedHistory.length();
                if (globalReports != null) {
                    for (int i = 0; i < globalReports.length(); i++) {
                        if (globalReports.getJSONObject(i).optString("current_status", "").equalsIgnoreCase("RESOLVED")) {
                            resolvedCount++;
                        }
                    }
                }
                if (localReports != null) {
                    for (int i = 0; i < localReports.length(); i++) {
                        if (localReports.getJSONObject(i).optString("current_status", "").equalsIgnoreCase("RESOLVED")) {
                            resolvedCount++;
                        }
                    }
                }

                int staffCount = 0;
                int citizenCount = 0;
                if (users != null) {
                    for (int i = 0; i < users.length(); i++) {
                        JSONObject u = users.getJSONObject(i);
                        if (u.optString("type").equals("STAFF")) {
                            staffCount++;
                        } else {
                            citizenCount++;
                        }
                    }
                }
                int totalUsers = users != null ? users.length() : 0;

                final int finalUsers = totalUsers;
                final int finalStaff = staffCount;
                final int finalIncidents = Math.max(0, totalIncidents);
                final int finalResolved = Math.max(0, resolvedCount);

                if (isAdded() && getActivity() != null) {
                    getActivity().runOnUiThread(() -> {
                        if (tvStatTotalUsers != null) tvStatTotalUsers.setText(String.valueOf(finalUsers));
                        if (tvStatStaffAccounts != null) tvStatStaffAccounts.setText(String.valueOf(finalStaff));
                        if (tvStatTotalIncidents != null) tvStatTotalIncidents.setText(String.valueOf(finalIncidents));
                        if (tvStatResolvedIncidents != null) tvStatResolvedIncidents.setText(String.valueOf(finalResolved));
                    });
                }
            } catch (Exception ignored) {}
        }).start();
    }
}
