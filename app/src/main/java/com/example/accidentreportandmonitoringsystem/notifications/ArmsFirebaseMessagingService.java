package com.example.accidentreportandmonitoringsystem.notifications;

import android.content.Context;
import androidx.annotation.NonNull;
import com.example.accidentreportandmonitoringsystem.remote.ApiClient;
import com.example.accidentreportandmonitoringsystem.remote.SessionManager;
import com.google.firebase.messaging.FirebaseMessaging;
import com.google.firebase.messaging.FirebaseMessagingService;
import com.google.firebase.messaging.RemoteMessage;
import org.json.JSONObject;

/**
 * Pure Java Firebase Cloud Messaging (FCM) receiver (Section 17).
 * Delivers real-time emergency dispatch and incident status alerts sent by the Node.js backend.
 */
public class ArmsFirebaseMessagingService extends FirebaseMessagingService {

    @Override
    public void onNewToken(@NonNull String token) {
        super.onNewToken(token);
        SessionManager sm = new SessionManager(getApplicationContext());
        sm.saveFcmToken(token);
        if (sm.isLoggedIn()) {
            uploadTokenToBackend(getApplicationContext(), token);
        }
    }

    @Override
    public void onMessageReceived(@NonNull RemoteMessage remoteMessage) {
        super.onMessageReceived(remoteMessage);

        String title = "ARMS Emergency Alert";
        String body = "You have a new accident report update.";

        if (remoteMessage.getNotification() != null) {
            if (remoteMessage.getNotification().getTitle() != null) {
                title = remoteMessage.getNotification().getTitle();
            }
            if (remoteMessage.getNotification().getBody() != null) {
                body = remoteMessage.getNotification().getBody();
            }
        } else if (!remoteMessage.getData().isEmpty()) {
            if (remoteMessage.getData().containsKey("title")) {
                title = remoteMessage.getData().get("title");
            }
            if (remoteMessage.getData().containsKey("message")) {
                body = remoteMessage.getData().get("message");
            }
        }

        try {
            SessionManager sm = new SessionManager(getApplicationContext());
            JSONObject notif = new JSONObject();
            notif.put("title", title);
            notif.put("message", body);
            notif.put("timestamp", "Just now");
            sm.saveAlertNotification(notif);
        } catch (Exception ignored) {}

        ArmsNotificationHelper.showEmergencyNotification(getApplicationContext(), title, body);
    }

    /**
     * Fetches the device FCM token (when Firebase is configured) and registers it with Node.js.
     * Fails gracefully if `google-services.json` is not yet configured in the build.
     */
    public static void syncCurrentTokenIfAvailable(Context context) {
        if (context == null) return;
        final Context appCtx = context.getApplicationContext();
        SessionManager sm = new SessionManager(appCtx);
        String cached = sm.getFcmToken();
        if (cached != null && !cached.trim().isEmpty() && sm.isLoggedIn()) {
            uploadTokenToBackend(appCtx, cached);
        }
        try {
            FirebaseMessaging.getInstance().getToken().addOnCompleteListener(task -> {
                if (task.isSuccessful() && task.getResult() != null) {
                    String token = task.getResult();
                    sm.saveFcmToken(token);
                    if (sm.isLoggedIn()) {
                        uploadTokenToBackend(appCtx, token);
                    }
                }
            });
        } catch (Throwable ignored) {
            // FirebaseApp not initialized yet (until google-services.json is placed in app/)
        }
    }

    private static void uploadTokenToBackend(Context context, String fcmToken) {
        try {
            SessionManager sm = new SessionManager(context);
            String jwt = sm.getAuthToken();
            if (jwt == null || jwt.trim().isEmpty()) return;

            JSONObject payload = new JSONObject();
            payload.put("fcm_token", fcmToken);
            payload.put("agency_type", sm.getUserAgency());
            ApiClient.post("/users/fcm-token", payload, jwt, new ApiClient.ApiCallback() {
                @Override
                public void onSuccess(JSONObject response) {}

                @Override
                public void onError(int statusCode, String errorMessage) {}
            });
        } catch (Exception ignored) {}
    }
}
