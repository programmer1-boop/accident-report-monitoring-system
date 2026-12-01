package com.example.accidentreportandmonitoringsystem.network;

import android.content.Context;
import androidx.annotation.NonNull;
import com.example.accidentreportandmonitoringsystem.remote.SessionManager;
import java.io.IOException;
import okhttp3.Interceptor;
import okhttp3.Request;
import okhttp3.Response;

/**
 * OkHttp Interceptor that automatically attaches the stored JWT Bearer token
 * to outgoing REST API requests if an Authorization header is not already set.
 */
public class JwtAuthInterceptor implements Interceptor {

    private final Context appContext;

    public JwtAuthInterceptor(Context context) {
        this.appContext = context != null ? context.getApplicationContext() : null;
    }

    @NonNull
    @Override
    public Response intercept(@NonNull Chain chain) throws IOException {
        Request original = chain.request();
        if (original.header("Authorization") != null || appContext == null) {
            return chain.proceed(original);
        }

        SessionManager sessionManager = new SessionManager(appContext);
        String token = sessionManager.getAuthToken();
        if (token != null && !token.trim().isEmpty()) {
            Request authenticated = original.newBuilder()
                    .header("Authorization", "Bearer " + token.trim())
                    .header("Accept", "application/json")
                    .build();
            return chain.proceed(authenticated);
        }

        return chain.proceed(original);
    }
}
