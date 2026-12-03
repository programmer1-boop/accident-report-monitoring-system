package com.example.accidentreportandmonitoringsystem.notifications;

import android.Manifest;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.content.Context;
import android.content.pm.PackageManager;
import android.media.AudioManager;
import android.media.ToneGenerator;
import android.os.Build;
import android.os.VibrationEffect;
import android.os.Vibrator;
import androidx.core.app.ActivityCompat;
import androidx.core.app.NotificationCompat;
import androidx.core.app.NotificationManagerCompat;
import com.example.accidentreportandmonitoringsystem.R;
import com.example.accidentreportandmonitoringsystem.remote.SessionManager;

public class ArmsNotificationHelper {

    public static final String CHANNEL_ID = "arms_emergency_alerts";
    private static final String CHANNEL_NAME = "ARMS Emergency Alerts";

    public static void ensureChannel(Context context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationChannel channel = new NotificationChannel(
                    CHANNEL_ID,
                    CHANNEL_NAME,
                    NotificationManager.IMPORTANCE_HIGH
            );
            channel.setDescription("Real-time emergency dispatch and incident status updates for Valencia City");
            channel.enableVibration(true);
            NotificationManager manager = context.getSystemService(NotificationManager.class);
            if (manager != null) {
                manager.createNotificationChannel(channel);
            }
        }
    }

    public static void showEmergencyNotification(Context context, String title, String message) {
        try {
            SessionManager sm = new SessionManager(context);
            if (!sm.isPrefPushNotifications()) return;

            ensureChannel(context);
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                if (ActivityCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS)
                        != PackageManager.PERMISSION_GRANTED) {
                    return;
                }
            }

            NotificationCompat.Builder builder = new NotificationCompat.Builder(context, CHANNEL_ID)
                    .setSmallIcon(R.drawable.ic_bell)
                    .setContentTitle(title)
                    .setContentText(message)
                    .setStyle(new NotificationCompat.BigTextStyle().bigText(message))
                    .setPriority(NotificationCompat.PRIORITY_HIGH)
                    .setAutoCancel(true);

            int notifId = (int) (System.currentTimeMillis() % 100000);
            NotificationManagerCompat.from(context).notify(notifId, builder.build());
        } catch (Exception ignored) {}
    }

    /**
     * Plays an urgent two-tone emergency dispatch siren beep + vibration for On-Duty responders.
     */
    public static void triggerUrgentResponderAlarm(Context context, String title, String message) {
        showEmergencyNotification(context, title, message);
        try {
            SessionManager sm = new SessionManager(context);
            if (!sm.isPrefSoundAlerts() || !sm.isResponderOnDuty()) return;

            Vibrator vibrator = (Vibrator) context.getSystemService(Context.VIBRATOR_SERVICE);
            if (vibrator != null && vibrator.hasVibrator()) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    vibrator.vibrate(VibrationEffect.createWaveform(new long[]{0, 350, 150, 350, 150, 500}, -1));
                } else {
                    vibrator.vibrate(800);
                }
            }

            new Thread(() -> {
                ToneGenerator tg = null;
                try {
                    tg = new ToneGenerator(AudioManager.STREAM_ALARM, 95);
                    tg.startTone(ToneGenerator.TONE_CDMA_EMERGENCY_RINGBACK, 450);
                    Thread.sleep(520);
                    tg.startTone(ToneGenerator.TONE_CDMA_HIGH_L, 450);
                    Thread.sleep(500);
                } catch (Exception ignored) {
                } finally {
                    if (tg != null) tg.release();
                }
            }).start();
        } catch (Exception ignored) {}
    }
}
