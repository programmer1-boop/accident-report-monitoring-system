package com.example.accidentreportandmonitoringsystem.network;

import android.content.Context;
import com.example.accidentreportandmonitoringsystem.remote.ApiClient;
import java.util.concurrent.TimeUnit;
import okhttp3.OkHttpClient;
import okhttp3.logging.HttpLoggingInterceptor;
import retrofit2.Retrofit;
import retrofit2.converter.scalars.ScalarsConverterFactory;

/**
 * Singleton Retrofit + OkHttp client configured with JWT Bearer authentication.
 */
public final class RetrofitClient {

    private static volatile OkHttpClient okHttpClient;
    private static volatile Retrofit retrofit;
    private static volatile ArmsApiService apiService;

    private RetrofitClient() {}

    public static synchronized void init(Context context) {
        if (okHttpClient == null) {
            HttpLoggingInterceptor logging = new HttpLoggingInterceptor();
            logging.setLevel(HttpLoggingInterceptor.Level.BASIC);

            OkHttpClient.Builder builder = new OkHttpClient.Builder()
                    .connectTimeout(8, TimeUnit.SECONDS)
                    .readTimeout(12, TimeUnit.SECONDS)
                    .writeTimeout(15, TimeUnit.SECONDS);

            if (context != null) {
                builder.addInterceptor(new JwtAuthInterceptor(context));
            }
            builder.addInterceptor(logging);
            okHttpClient = builder.build();
        }
        if (retrofit == null) {
            String base = ApiClient.BASE_URL.endsWith("/") ? ApiClient.BASE_URL : ApiClient.BASE_URL + "/";
            retrofit = new Retrofit.Builder()
                    .baseUrl(base)
                    .client(okHttpClient)
                    .addConverterFactory(ScalarsConverterFactory.create())
                    .build();
            apiService = retrofit.create(ArmsApiService.class);
        }
    }

    public static OkHttpClient getOkHttpClient() {
        if (okHttpClient == null) {
            init(null);
        }
        return okHttpClient;
    }

    public static ArmsApiService getService(Context context) {
        if (apiService == null) {
            init(context);
        }
        return apiService;
    }
}
