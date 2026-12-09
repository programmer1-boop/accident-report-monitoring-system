package com.example.accidentreportandmonitoringsystem.fragments;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.Uri;
import android.os.Bundle;
import android.util.Base64;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import com.example.accidentreportandmonitoringsystem.CitizenDashboardActivity;
import com.example.accidentreportandmonitoringsystem.CitizenReportDetailsActivity;
import com.example.accidentreportandmonitoringsystem.IncidentLocationActivity;
import com.example.accidentreportandmonitoringsystem.R;
import com.example.accidentreportandmonitoringsystem.ReportAccidentActivity;
import com.example.accidentreportandmonitoringsystem.maps.AccidentMapActivity;
import com.example.accidentreportandmonitoringsystem.remote.ApiClient;
import com.example.accidentreportandmonitoringsystem.remote.OfflineReportSyncManager;
import com.example.accidentreportandmonitoringsystem.remote.SessionManager;
import com.example.accidentreportandmonitoringsystem.remote.ValenciaGlobalIncidentStore;
import com.example.accidentreportandmonitoringsystem.utils.ResponderAgencyConfig;
import com.google.android.material.button.MaterialButton;
import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Citizen Dashboard Home Fragment (Section 5).
 * Displays My Reports, Pending, Verified, and Resolved counters, Report Accident CTA,
 * Accident Map, recent reports, and the 4 official Valencia City emergency agency hotlines.
 */
public class CitizenHomeFragment extends Fragment {

    private SessionManager sessionManager;
    private LinearLayout containerHomeRecentReports;
    private TextView tvKpiTotal, tvKpiPending, tvKpiVerified, tvKpiResolved;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_citizen_home, container, false);

        sessionManager = new SessionManager(requireContext());
        containerHomeRecentReports = view.findViewById(R.id.containerHomeRecentReports);
        tvKpiTotal = view.findViewById(R.id.tvCitizenKpiTotal);
        tvKpiPending = view.findViewById(R.id.tvCitizenKpiPending);
        tvKpiVerified = view.findViewById(R.id.tvCitizenKpiVerified);
        tvKpiResolved = view.findViewById(R.id.tvCitizenKpiResolved);

        MaterialButton btnReportAccident = view.findViewById(R.id.btnCitizenReportAccident);
        if (btnReportAccident != null) {
            btnReportAccident.setOnClickListener(v ->
                    startActivity(new Intent(requireContext(), ReportAccidentActivity.class)));
        }

        MaterialButton btnOpenMap = view.findViewById(R.id.btnCitizenOpenAccidentMap);
        if (btnOpenMap != null) {
            btnOpenMap.setOnClickListener(v ->
                    startActivity(new Intent(requireContext(), AccidentMapActivity.class)));
        }

        View.OnClickListener openMyReportsTab = v -> {
            if (getActivity() instanceof CitizenDashboardActivity) {
                ((CitizenDashboardActivity) getActivity()).openTab(1);
            }
        };
        bindClick(view, R.id.tvCitizenViewAllReports, openMyReportsTab);
        bindClick(view, R.id.cardCitizenKpiTotal, openMyReportsTab);
        bindClick(view, R.id.cardCitizenKpiPending, openMyReportsTab);
        bindClick(view, R.id.cardCitizenKpiVerified, openMyReportsTab);
        bindClick(view, R.id.cardCitizenKpiResolved, openMyReportsTab);

        View cardPendingSync = view.findViewById(R.id.cardPendingSyncBanner);
        if (cardPendingSync != null) {
            cardPendingSync.setOnClickListener(v -> checkAndSyncPendingReports(view));
        }

        setupHotlineButtons(view);
        loadCitizenReportsAndStats();
        checkAndSyncPendingReports(view);

        return view;
    }

    private void bindClick(View root, int id, View.OnClickListener listener) {
        View v = root.findViewById(id);
        if (v != null) v.setOnClickListener(listener);
    }

    @Override
    public void onResume() {
        super.onResume();
        loadCitizenReportsAndStats();
        if (getView() != null) {
            checkAndSyncPendingReports(getView());
        }
    }

    private void checkAndSyncPendingReports(View root) {
        if (!isAdded() || root == null) return;
        View cardBanner = root.findViewById(R.id.cardPendingSyncBanner);
        TextView tvBanner = root.findViewById(R.id.tvPendingSyncBanner);
        int count = sessionManager.getPendingSyncReports().length();
        if (cardBanner != null && tvBanner != null) {
            if (count > 0) {
                tvBanner.setText("Pending upload: " + count + " offline report(s) waiting for signal (Tap to sync)");
                cardBanner.setVisibility(View.VISIBLE);
            } else {
                cardBanner.setVisibility(View.GONE);
            }
        }
        if (count > 0) {
            OfflineReportSyncManager.syncPendingReports(requireContext(), remaining -> {
                if (!isAdded()) return;
                if (cardBanner != null && tvBanner != null) {
                    if (remaining > 0) {
                        tvBanner.setText("Pending upload: " + remaining + " offline report(s) waiting for signal (Tap to sync)");
                        cardBanner.setVisibility(View.VISIBLE);
                    } else {
                        cardBanner.setVisibility(View.GONE);
                        loadCitizenReportsAndStats();
                    }
                }
            });
        }
    }

    private void setupHotlineButtons(View view) {
        bindHotlineRow(view, R.id.btnCallPnp, R.id.btnCopyPnp, R.id.tvPnpNum, "(088) 828-1221", "0888281221");
        bindHotlineRow(view, R.id.btnCallRedCross, R.id.btnCopyRedCross, R.id.tvRedCrossNum, "(088) 828-1234", "0888281234");
        bindHotlineRow(view, R.id.btnCallBfp, R.id.btnCopyBfp, R.id.tvBfpNum, "(088) 828-1119", "0888281119");
        bindHotlineRow(view, R.id.btnCallMed, R.id.btnCopyMed, R.id.tvMedNum, "(088) 828-5555", "0888285555");
    }

    private void bindHotlineRow(View rootView, int callBtnId, int copyBtnId, int textId, String displayNumber, String dialNumber) {
        TextView tv = rootView.findViewById(textId);
        String numberToCopy = tv != null ? tv.getText().toString() : displayNumber;

        View btnCall = rootView.findViewById(callBtnId);
        if (btnCall != null) {
            btnCall.setOnClickListener(v -> {
                try {
                    startActivity(new Intent(Intent.ACTION_DIAL, Uri.parse("tel:" + dialNumber)));
                } catch (Exception ignored) {}
            });
        }

        View btnCopy = rootView.findViewById(copyBtnId);
        if (btnCopy != null) {
            btnCopy.setOnClickListener(v -> {
                ClipboardManager clipboard = (ClipboardManager) requireContext().getSystemService(Context.CLIPBOARD_SERVICE);
                if (clipboard != null) {
                    clipboard.setPrimaryClip(ClipData.newPlainText("Emergency Hotline", numberToCopy));
                    Toast.makeText(requireContext(), "Hotline " + numberToCopy + " copied.", Toast.LENGTH_SHORT).show();
                }
            });
        }
    }

    private void loadCitizenReportsAndStats() {
        JSONArray local = sessionManager.getLocalReportsForCurrentUser();
        renderReportsAndKpis(mergeReports(null, local));

        String token = sessionManager.getAuthToken();
        if (token == null || token.trim().isEmpty() || token.startsWith("arms_offline_")) return;

        ApiClient.get("/reports/mine", token, new ApiClient.ApiCallback() {
            @Override
            public void onSuccess(JSONObject response) {
                if (!isAdded()) return;
                JSONArray remote = response.optJSONArray("reports");
                renderReportsAndKpis(mergeReports(remote, sessionManager.getLocalReportsForCurrentUser()));
            }

            @Override
            public void onError(int statusCode, String errorMessage) {}
        });
    }

    private List<JSONObject> mergeReports(JSONArray remote, JSONArray local) {
        List<JSONObject> merged = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        JSONArray[] sources = new JSONArray[]{remote, local};
        for (JSONArray arr : sources) {
            if (arr == null) continue;
            for (int i = 0; i < arr.length(); i++) {
                JSONObject r = arr.optJSONObject(i);
                if (r == null) continue;
                String ref = r.optString("incident_reference", r.optString("report_id", "")).trim();
                if (ref.isEmpty() || seen.contains(ref)) continue;
                seen.add(ref);
                merged.add(r);
            }
        }
        return merged;
    }

    private void renderReportsAndKpis(List<JSONObject> reports) {
        if (!isAdded()) return;
        int total = reports.size();
        int pending = 0;
        int verified = 0;
        int resolved = 0;

        for (JSONObject r : reports) {
            String st = r.optString("current_status", r.optString("status", "PENDING")).toUpperCase(Locale.ROOT);
            if ("RESOLVED".equals(st) || "COMPLETED".equals(st) || "ARCHIVED".equals(st)) {
                resolved++;
            } else if ("SUBMITTED".equals(st) || "PENDING".equals(st) || "UNDER_REVIEW".equals(st)) {
                pending++;
            } else if (!"REJECTED".equals(st) && !"CANCELLED".equals(st)) {
                verified++;
            }
        }

        if (tvKpiTotal != null) tvKpiTotal.setText(String.valueOf(total));
        if (tvKpiPending != null) tvKpiPending.setText(String.valueOf(pending));
        if (tvKpiVerified != null) tvKpiVerified.setText(String.valueOf(verified));
        if (tvKpiResolved != null) tvKpiResolved.setText(String.valueOf(resolved));

        bindActiveTrackerBanner(reports);

        if (containerHomeRecentReports == null) return;
        containerHomeRecentReports.removeAllViews();

        int addedCount = 0;
        for (int i = 0; i < reports.size() && addedCount < 3; i++) {
            JSONObject rep = reports.get(i);
            addedCount++;
            String ref = rep.optString("incident_reference", rep.optString("report_id", "RPT"));
            String type = rep.optString("incident_type", "ROAD_ACCIDENT");
            String status = rep.optString("current_status", rep.optString("status", "PENDING"));
            String address = rep.optString("landmark_address", "Valencia City, Bukidnon");
            String desc = rep.optString("description", "");
            String dateStr = rep.optString("created_at", "Just now");
            String photoBase64 = rep.optString("photo_base64", "");
            String imageUrl = ResponderAgencyConfig.extractFirstImageUrl(rep);

            View cardView = LayoutInflater.from(requireContext()).inflate(R.layout.item_recent_report, containerHomeRecentReports, false);
            TextView tvRef = cardView.findViewById(R.id.tvReportRef);
            TextView tvStatus = cardView.findViewById(R.id.tvReportStatus);
            TextView tvLocation = cardView.findViewById(R.id.tvReportLocation);
            TextView tvTime = cardView.findViewById(R.id.tvReportTime);
            ImageView ivThumb = cardView.findViewById(R.id.ivReportThumb);

            if (tvRef != null) {
                tvRef.setText(ResponderAgencyConfig.formatIncidentType(type) + " • #" + ref);
            }
            ResponderAgencyConfig.styleStatusPill(tvStatus, status);
            if (tvLocation != null) tvLocation.setText(address);
            if (tvTime != null) tvTime.setText(dateStr);

            if (ivThumb != null && photoBase64 != null && !photoBase64.trim().isEmpty()) {
                new Thread(() -> {
                    try {
                        byte[] decoded = Base64.decode(photoBase64, Base64.DEFAULT | Base64.NO_WRAP);
                        Bitmap bmp = BitmapFactory.decodeByteArray(decoded, 0, decoded.length);
                        if (bmp != null && isAdded() && getActivity() != null) {
                            requireActivity().runOnUiThread(() -> {
                                ivThumb.setPadding(0, 0, 0, 0);
                                ivThumb.setImageTintList(null);
                                ivThumb.setScaleType(ImageView.ScaleType.CENTER_CROP);
                                ivThumb.setImageBitmap(bmp);
                            });
                        }
                    } catch (Exception ignored) {}
                }).start();
            } else if (ivThumb != null && !imageUrl.isEmpty()) {
                ApiClient.fetchAuthenticatedBitmap(imageUrl, sessionManager.getAuthToken(), new ApiClient.BitmapCallback() {
                    @Override
                    public void onBitmapLoaded(Bitmap bmp) {
                        if (!isAdded()) return;
                        ivThumb.setPadding(0, 0, 0, 0);
                        ivThumb.setImageTintList(null);
                        ivThumb.setScaleType(ImageView.ScaleType.CENTER_CROP);
                        ivThumb.setImageBitmap(bmp);
                    }

                    @Override
                    public void onError(String errorMessage) {}
                });
            }

            cardView.setOnClickListener(v -> {
                Intent intent = new Intent(requireContext(), CitizenReportDetailsActivity.class);
                intent.putExtra("incident_type", type);
                intent.putExtra("incident_ref", ref);
                intent.putExtra("status", status);
                intent.putExtra("location", address);
                intent.putExtra("description", desc);
                intent.putExtra("image_url", imageUrl);
                JSONArray evidenceMedia = rep.optJSONArray("evidence_media");
                intent.putExtra("evidence_media_json", evidenceMedia != null ? evidenceMedia.toString() : "");
                intent.putExtra("has_video", rep.optBoolean("has_video", false));
                intent.putExtra("video_uri", rep.optString("video_uri", ""));
                intent.putExtra("incident_lat", rep.optDouble("latitude", 7.9064));
                intent.putExtra("incident_lng", rep.optDouble("longitude", 125.0942));
                startActivity(intent);
            });

            containerHomeRecentReports.addView(cardView);
        }

        if (addedCount == 0) {
            View emptyView = LayoutInflater.from(requireContext()).inflate(R.layout.layout_empty_state, containerHomeRecentReports, false);
            TextView tvTitle = emptyView.findViewById(R.id.tvEmptyTitle);
            TextView tvSub = emptyView.findViewById(R.id.tvEmptySubtitle);
            if (tvTitle != null) tvTitle.setText("No Accident Reports Yet");
            if (tvSub != null) tvSub.setText("Tap Report Accident above to submit an incident with GPS and photo evidence.");
            containerHomeRecentReports.addView(emptyView);
        }
    }

    private void bindActiveTrackerBanner(List<JSONObject> reports) {
        View root = getView();
        if (root == null || !isAdded()) return;
        View cardTracker = root.findViewById(R.id.cardActiveReportTracker);
        if (cardTracker == null) return;

        JSONObject latestActive = null;
        for (JSONObject r : reports) {
            String st = r.optString("current_status", r.optString("status", "PENDING")).toUpperCase(Locale.ROOT);
            if (!"RESOLVED".equals(st) && !"COMPLETED".equals(st) && !"ARCHIVED".equals(st)
                    && !"REJECTED".equals(st) && !"CANCELLED".equals(st)) {
                latestActive = r;
                break;
            }
        }

        if (latestActive == null) {
            cardTracker.setVisibility(View.GONE);
            return;
        }

        cardTracker.setVisibility(View.VISIBLE);
        final String ref = latestActive.optString("incident_reference", latestActive.optString("report_id", "RPT"));
        final String type = latestActive.optString("incident_type", "ROAD_ACCIDENT");
        final String status = latestActive.optString("current_status", latestActive.optString("status", "PENDING"));
        final String address = latestActive.optString("landmark_address", "Valencia City, Bukidnon");
        final String desc = latestActive.optString("description", "");
        final double lat = latestActive.optDouble("latitude", 7.9064);
        final double lng = latestActive.optDouble("longitude", 125.0942);
        final String activeImageUrl = ResponderAgencyConfig.extractFirstImageUrl(latestActive);
        final JSONArray activeEvidenceMedia = latestActive.optJSONArray("evidence_media");
        final boolean activeHasVideo = latestActive.optBoolean("has_video", false);
        final String activeVideoUri = latestActive.optString("video_uri", "");

        TextView tvTitle = root.findViewById(R.id.tvActiveTrackerTitle);
        TextView tvSub = root.findViewById(R.id.tvActiveTrackerSubtitle);
        TextView tvStatus = root.findViewById(R.id.tvActiveTrackerStatus);
        MaterialButton btnTrack = root.findViewById(R.id.btnHomeTrackResponderLive);
        MaterialButton btnDetails = root.findViewById(R.id.btnHomeOpenActiveDetails);

        if (tvTitle != null) tvTitle.setText(ResponderAgencyConfig.formatIncidentType(type) + " • #" + ref);
        if (tvSub != null) tvSub.setText(address);
        ResponderAgencyConfig.styleStatusPill(tvStatus, status);

        if (btnTrack != null) {
            btnTrack.setOnClickListener(v -> {
                double rLat = 7.9064;
                double rLng = 125.0942;
                JSONObject liveLoc = ValenciaGlobalIncidentStore.getResponderLocation(ref);
                if (liveLoc != null) {
                    rLat = liveLoc.optDouble("latitude", 7.9064);
                    rLng = liveLoc.optDouble("longitude", 125.0942);
                }
                Intent mapIntent = new Intent(requireContext(), IncidentLocationActivity.class);
                mapIntent.putExtra("is_dispatcher_map", true);
                mapIntent.putExtra("is_citizen_tracking", true);
                mapIntent.putExtra("incident_lat", lat);
                mapIntent.putExtra("incident_lng", lng);
                mapIntent.putExtra("station_lat", rLat);
                mapIntent.putExtra("station_lng", rLng);
                mapIntent.putExtra("incident_ref", ref);
                mapIntent.putExtra("incident_type", type);
                mapIntent.putExtra("address", address);
                startActivity(mapIntent);
            });
        }

        if (btnDetails != null) {
            btnDetails.setOnClickListener(v -> {
                Intent intent = new Intent(requireContext(), CitizenReportDetailsActivity.class);
                intent.putExtra("incident_type", type);
                intent.putExtra("incident_ref", ref);
                intent.putExtra("status", status);
                intent.putExtra("location", address);
                intent.putExtra("description", desc);
                intent.putExtra("image_url", activeImageUrl);
                intent.putExtra("evidence_media_json", activeEvidenceMedia != null ? activeEvidenceMedia.toString() : "");
                intent.putExtra("has_video", activeHasVideo);
                intent.putExtra("video_uri", activeVideoUri);
                intent.putExtra("incident_lat", lat);
                intent.putExtra("incident_lng", lng);
                startActivity(intent);
            });
        }
    }
}
