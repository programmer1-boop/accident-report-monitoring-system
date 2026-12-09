package com.example.accidentreportandmonitoringsystem.remote;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.os.Handler;
import android.os.Looper;
import com.example.accidentreportandmonitoringsystem.BuildConfig;
import com.example.accidentreportandmonitoringsystem.network.RetrofitClient;
import org.json.JSONObject;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.util.Iterator;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import okhttp3.MediaType;
import okhttp3.MultipartBody;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.Response;
import okhttp3.ResponseBody;

/**
 * REST API client powered by OkHttp + RetrofitClient (with JWT Bearer authentication,
 * GET / POST / PATCH support, and Multer multipart/form-data image uploads).
 */
public class ApiClient {

    public static final String BASE_URL = BuildConfig.ARMS_API_BASE_URL;
    public static final String SERVER_ORIGIN = BASE_URL.endsWith("/api")
            ? BASE_URL.substring(0, BASE_URL.length() - "/api".length())
            : BASE_URL;

    private static final MediaType JSON_MEDIA = MediaType.parse("application/json; charset=UTF-8");
    private static final MediaType JPEG_MEDIA = MediaType.parse("image/jpeg");

    private static final ExecutorService executor = Executors.newCachedThreadPool();
    private static final Handler mainHandler = new Handler(Looper.getMainLooper());

    public interface ApiCallback {
        void onSuccess(JSONObject response);
        void onError(int statusCode, String errorMessage);
    }

    public interface BitmapCallback {
        void onBitmapLoaded(Bitmap bitmap);
        void onError(String errorMessage);
    }

    /**
     * Downloads a protected `/uploads/:filename` evidence image using the user's JWT Bearer token.
     */
    public static void fetchAuthenticatedBitmap(String imagePathOrUrl, String authToken, BitmapCallback callback) {
        if (callback == null) return;
        if (imagePathOrUrl == null || imagePathOrUrl.trim().isEmpty()) {
            mainHandler.post(() -> callback.onError("Empty image URL"));
            return;
        }
        executor.execute(() -> {
            try {
                String trimmed = imagePathOrUrl.trim();
                String fullUrl;
                if (trimmed.startsWith("http://") || trimmed.startsWith("https://")) {
                    fullUrl = trimmed;
                } else if (trimmed.startsWith("/")) {
                    fullUrl = SERVER_ORIGIN + trimmed;
                } else {
                    fullUrl = SERVER_ORIGIN + "/" + trimmed;
                }

                Request.Builder reqBuilder = new Request.Builder().url(fullUrl);
                if (authToken != null && !authToken.trim().isEmpty()) {
                    reqBuilder.header("Authorization", "Bearer " + authToken.trim());
                }

                OkHttpClient client = RetrofitClient.getOkHttpClient();
                try (Response response = client.newCall(reqBuilder.build()).execute()) {
                    ResponseBody rb = response.body();
                    if (!response.isSuccessful() || rb == null) {
                        int code = response.code();
                        mainHandler.post(() -> callback.onError("HTTP " + code));
                        return;
                    }
                    byte[] bytes = rb.bytes();
                    Bitmap bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.length);
                    if (bmp != null) {
                        mainHandler.post(() -> callback.onBitmapLoaded(bmp));
                    } else {
                        mainHandler.post(() -> callback.onError("Failed decoding image"));
                    }
                }
            } catch (Exception e) {
                mainHandler.post(() -> callback.onError(e.getMessage() != null ? e.getMessage() : "Image download error"));
            }
        });
    }

    public static void get(String endpoint, String authToken, ApiCallback callback) {
        executor.execute(() -> executeJsonRequest("GET", endpoint, null, authToken, callback));
    }

    public static void post(String endpoint, JSONObject jsonBody, String authToken, ApiCallback callback) {
        executor.execute(() -> executeJsonRequest("POST", endpoint, jsonBody, authToken, callback));
    }

    public static void patch(String endpoint, JSONObject jsonBody, String authToken, ApiCallback callback) {
        executor.execute(() -> executeJsonRequest("PATCH", endpoint, jsonBody, authToken, callback));
    }

    /**
     * Uploads an accident report with photo bytes or File via `multipart/form-data` (Multer).
     */
    public static void postMultipart(
            String endpoint,
            Map<String, String> formFields,
            byte[] jpegPhotoBytes,
            File photoFile,
            String authToken,
            ApiCallback callback
    ) {
        executor.execute(() -> {
            try {
                String normalizedEndpoint = endpoint.startsWith("/") ? endpoint : "/" + endpoint;
                MultipartBody.Builder mpBuilder = new MultipartBody.Builder().setType(MultipartBody.FORM);

                if (formFields != null) {
                    for (Map.Entry<String, String> entry : formFields.entrySet()) {
                        if (entry.getKey() != null && entry.getValue() != null) {
                            mpBuilder.addFormDataPart(entry.getKey(), entry.getValue());
                        }
                    }
                }

                if (photoFile != null && photoFile.exists()) {
                    mpBuilder.addFormDataPart(
                            "photos",
                            photoFile.getName(),
                            RequestBody.create(photoFile, JPEG_MEDIA)
                    );
                } else if (jpegPhotoBytes != null && jpegPhotoBytes.length > 0) {
                    mpBuilder.addFormDataPart(
                            "photos",
                            "accident_" + System.currentTimeMillis() + ".jpg",
                            RequestBody.create(jpegPhotoBytes, JPEG_MEDIA)
                    );
                }

                Request.Builder reqBuilder = new Request.Builder()
                        .url(BASE_URL + normalizedEndpoint)
                        .header("Accept", "application/json")
                        .post(mpBuilder.build());

                if (authToken != null && !authToken.trim().isEmpty()) {
                    reqBuilder.header("Authorization", "Bearer " + authToken.trim());
                }

                dispatchOkHttpRequest(reqBuilder.build(), callback);
            } catch (Exception e) {
                String msg = "Multipart upload error (" + e.getMessage() + ")";
                mainHandler.post(() -> callback.onError(503, msg));
            }
        });
    }

    private static void executeJsonRequest(String method, String endpoint, JSONObject jsonBody, String authToken, ApiCallback callback) {
        try {
            String normalizedEndpoint = endpoint.startsWith("/") ? endpoint : "/" + endpoint;
            Request.Builder reqBuilder = new Request.Builder()
                    .url(BASE_URL + normalizedEndpoint)
                    .header("Accept", "application/json");

            if (authToken != null && !authToken.trim().isEmpty()) {
                reqBuilder.header("Authorization", "Bearer " + authToken.trim());
            }

            if ("GET".equalsIgnoreCase(method)) {
                reqBuilder.get();
            } else {
                String bodyStr = jsonBody != null ? jsonBody.toString() : "{}";
                RequestBody body = RequestBody.create(bodyStr.getBytes(StandardCharsets.UTF_8), JSON_MEDIA);
                reqBuilder.method(method.toUpperCase(), body);
            }

            dispatchOkHttpRequest(reqBuilder.build(), callback);
        } catch (Exception e) {
            String errorMsg = "Unable to connect to online server (" + e.getMessage() + "). Ensure backend server is running at " + BASE_URL;
            mainHandler.post(() -> callback.onError(503, errorMsg));
        }
    }

    private static void dispatchOkHttpRequest(Request request, ApiCallback callback) {
        OkHttpClient client = RetrofitClient.getOkHttpClient();
        try (Response response = client.newCall(request).execute()) {
            int responseCode = response.code();
            ResponseBody rb = response.body();
            String responseText = rb != null ? rb.string() : "";

            JSONObject jsonResponse;
            try {
                String trimmed = responseText.trim();
                jsonResponse = trimmed.startsWith("{")
                        ? new JSONObject(trimmed)
                        : new JSONObject().put("message", responseText);
            } catch (Exception parseError) {
                jsonResponse = new JSONObject().put("message", responseText);
            }

            if (response.isSuccessful()) {
                JSONObject finalRes = jsonResponse;
                mainHandler.post(() -> callback.onSuccess(finalRes));
            } else {
                String errorMessage = jsonResponse.optString(
                        "error",
                        jsonResponse.optString("message", "Server returned HTTP " + responseCode)
                );
                int finalCode = responseCode;
                mainHandler.post(() -> callback.onError(finalCode, errorMessage));
            }
        } catch (Exception e) {
            String errorMsg = "Unable to connect to online server (" + e.getMessage() + "). Ensure backend server is running at " + BASE_URL;
            mainHandler.post(() -> callback.onError(503, errorMsg));
        }
    }

    public static Map<String, String> jsonToFormMap(JSONObject json) {
        Map<String, String> map = new java.util.HashMap<>();
        if (json == null) return map;
        Iterator<String> keys = json.keys();
        while (keys.hasNext()) {
            String k = keys.next();
            if ("photo_base64".equals(k)) continue;
            Object v = json.opt(k);
            if (v != null && v != JSONObject.NULL) {
                map.put(k, String.valueOf(v));
            }
        }
        return map;
    }
}
