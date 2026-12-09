package com.example.accidentreportandmonitoringsystem;

import android.app.Application;
import android.os.Handler;
import android.os.Looper;
import android.preference.PreferenceManager;
import android.widget.Toast;
import androidx.appcompat.app.AppCompatDelegate;
import org.osmdroid.config.Configuration;
import org.osmdroid.config.IConfigurationProvider;

import java.io.File;

public class App extends Application {

    @Override
    public void onCreate() {
        super.onCreate();

        // Enable vector drawables support for BottomNavigationView and image views on API 23+ devices
        AppCompatDelegate.setCompatVectorFromResourcesEnabled(true);

        // Force Light Mode globally so ARMS design colors render correctly on all devices regardless of system dark mode
        AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_NO);

        // Configure 100% Free Native OpenStreetMap (OSMDroid) with internal app cache (zero API key & zero storage permission needed)
        try {
            IConfigurationProvider osmConfig = Configuration.getInstance();
            osmConfig.load(this, PreferenceManager.getDefaultSharedPreferences(this));
            osmConfig.setUserAgentValue(getPackageName() + "/ARMS-ValenciaCity-1.0");
            File osmBase = new File(getCacheDir(), "osmdroid");
            File osmTiles = new File(osmBase, "tiles");
            if (!osmTiles.exists()) {
                //noinspection ResultOfMethodCallIgnored
                osmTiles.mkdirs();
            }
            osmConfig.setOsmdroidBasePath(osmBase);
            osmConfig.setOsmdroidTileCache(osmTiles);
        } catch (Exception ignored) {
        }

        // Initialize Retrofit + OkHttp client (with JWT interceptor) and Notification Channel
        com.example.accidentreportandmonitoringsystem.network.RetrofitClient.init(this);
        com.example.accidentreportandmonitoringsystem.notifications.ArmsNotificationHelper.ensureChannel(this);

        // Global crash handler to catch unhandled exceptions, log them, show toast, and delegate to default handler
        final Thread.UncaughtExceptionHandler existingHandler = Thread.getDefaultUncaughtExceptionHandler();
        Thread.setDefaultUncaughtExceptionHandler(new Thread.UncaughtExceptionHandler() {
            @Override
            public void uncaughtException(Thread t, Throwable e) {
                e.printStackTrace();
                try {
                    new Handler(Looper.getMainLooper()).post(() -> {
                        Toast.makeText(getApplicationContext(), "ARMS Error: " + e.getClass().getSimpleName() + " - " + e.getMessage(), Toast.LENGTH_LONG).show();
                    });
                } catch (Exception ignored) {
                }
                if (existingHandler != null) {
                    existingHandler.uncaughtException(t, e);
                }
            }
        });
    }
}
