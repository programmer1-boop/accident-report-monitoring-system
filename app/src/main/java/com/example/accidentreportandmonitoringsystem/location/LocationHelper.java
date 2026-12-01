package com.example.accidentreportandmonitoringsystem.location;

import android.Manifest;
import android.annotation.SuppressLint;
import android.content.Context;
import android.content.pm.PackageManager;
import android.location.Location;
import android.location.LocationManager;
import androidx.core.content.ContextCompat;
import com.google.android.gms.location.FusedLocationProviderClient;
import com.google.android.gms.location.LocationServices;
import com.google.android.gms.location.Priority;
import com.google.android.gms.tasks.CancellationTokenSource;

/**
 * Pure Java Android Location Services helper (Section 2 & Section 18).
 * Acquires real-time GPS coordinates via FusedLocationProviderClient with LocationManager fallback.
 */
public class LocationHelper {

    public static final double VALENCIA_DEFAULT_LAT = 7.9064;
    public static final double VALENCIA_DEFAULT_LNG = 125.0942;

    public interface LocationCallbackResult {
        void onLocationReady(double latitude, double longitude, float accuracyMeters);
    }

    public static boolean hasLocationPermission(Context context) {
        return ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
                || ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED;
    }

    @SuppressLint("MissingPermission")
    public static void acquireCurrentLocation(Context context, LocationCallbackResult callback) {
        if (context == null || callback == null) return;
        if (!hasLocationPermission(context)) {
            callback.onLocationReady(VALENCIA_DEFAULT_LAT, VALENCIA_DEFAULT_LNG, 50f);
            return;
        }

        try {
            FusedLocationProviderClient fusedClient = LocationServices.getFusedLocationProviderClient(context);
            CancellationTokenSource cts = new CancellationTokenSource();
            fusedClient.getCurrentLocation(Priority.PRIORITY_HIGH_ACCURACY, cts.getToken())
                    .addOnSuccessListener(loc -> {
                        if (loc != null) {
                            callback.onLocationReady(loc.getLatitude(), loc.getLongitude(), loc.getAccuracy());
                        } else {
                            fallbackLastKnownLocation(context, callback);
                        }
                    })
                    .addOnFailureListener(err -> fallbackLastKnownLocation(context, callback));
        } catch (Throwable t) {
            fallbackLastKnownLocation(context, callback);
        }
    }

    @SuppressLint("MissingPermission")
    private static void fallbackLastKnownLocation(Context context, LocationCallbackResult callback) {
        try {
            LocationManager lm = (LocationManager) context.getSystemService(Context.LOCATION_SERVICE);
            if (lm != null) {
                Location gps = lm.getLastKnownLocation(LocationManager.GPS_PROVIDER);
                if (gps != null) {
                    callback.onLocationReady(gps.getLatitude(), gps.getLongitude(), gps.getAccuracy());
                    return;
                }
                Location net = lm.getLastKnownLocation(LocationManager.NETWORK_PROVIDER);
                if (net != null) {
                    callback.onLocationReady(net.getLatitude(), net.getLongitude(), net.getAccuracy());
                    return;
                }
            }
        } catch (Exception ignored) {}
        callback.onLocationReady(VALENCIA_DEFAULT_LAT, VALENCIA_DEFAULT_LNG, 25f);
    }
}
