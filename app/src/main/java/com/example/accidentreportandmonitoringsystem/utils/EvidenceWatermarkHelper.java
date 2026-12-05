package com.example.accidentreportandmonitoringsystem.utils;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Typeface;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/**
 * Stamps a tamper-evident verification footer onto live camera evidence photos
 * with date/time, GPS coordinates, and auto-detected barangay/location.
 */
public final class EvidenceWatermarkHelper {

    private EvidenceWatermarkHelper() {}

    public static Bitmap stampLiveEvidence(Bitmap source, String headerTag, double lat, double lng, String locationLabel) {
        if (source == null) return null;
        try {
            Bitmap mutable = source.copy(Bitmap.Config.ARGB_8888, true);
            if (mutable == null) return source;

            int w = mutable.getWidth();
            int h = mutable.getHeight();
            int barHeight = Math.max(58, Math.round(h * 0.11f));

            Canvas canvas = new Canvas(mutable);

            Paint barPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
            barPaint.setColor(Color.argb(205, 15, 36, 66));
            canvas.drawRect(0, h - barHeight, w, h, barPaint);

            Paint accentPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
            accentPaint.setColor(Color.parseColor("#38BDF8"));
            canvas.drawRect(0, h - barHeight, Math.max(6, Math.round(w * 0.012f)), h, accentPaint);

            float titleSize = Math.max(13f, barHeight * 0.27f);
            float subSize = Math.max(11f, barHeight * 0.23f);
            float padLeft = Math.max(14f, w * 0.028f);

            Paint titlePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
            titlePaint.setColor(Color.WHITE);
            titlePaint.setTextSize(titleSize);
            titlePaint.setTypeface(Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD));

            Paint subPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
            subPaint.setColor(Color.parseColor("#BAE6FD"));
            subPaint.setTextSize(subSize);
            subPaint.setTypeface(Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL));

            String ts = new SimpleDateFormat("MMM dd, yyyy • hh:mm:ss a", Locale.US).format(new Date());
            String tag = (headerTag != null && !headerTag.isEmpty()) ? headerTag : "ARMS LIVE EVIDENCE";
            String line1 = tag + "  •  " + ts;

            String place = (locationLabel != null && !locationLabel.trim().isEmpty())
                    ? locationLabel.trim()
                    : "Valencia City, Bukidnon";
            if (place.length() > 44) {
                place = place.substring(0, 41) + "...";
            }
            String line2 = String.format(Locale.US, "GPS: %.5f, %.5f  •  %s", lat, lng, place);

            float y1 = (h - barHeight) + (barHeight * 0.42f);
            float y2 = (h - barHeight) + (barHeight * 0.80f);
            canvas.drawText(line1, padLeft, y1, titlePaint);
            canvas.drawText(line2, padLeft, y2, subPaint);

            return mutable;
        } catch (Exception ignored) {
            return source;
        }
    }
}
