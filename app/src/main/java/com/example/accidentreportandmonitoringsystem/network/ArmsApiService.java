package com.example.accidentreportandmonitoringsystem.network;

import java.util.List;
import java.util.Map;
import okhttp3.MultipartBody;
import okhttp3.RequestBody;
import retrofit2.Call;
import retrofit2.http.Body;
import retrofit2.http.GET;
import retrofit2.http.Multipart;
import retrofit2.http.PATCH;
import retrofit2.http.POST;
import retrofit2.http.Part;
import retrofit2.http.PartMap;
import retrofit2.http.Path;
import retrofit2.http.Query;

/**
 * Pure Java Retrofit interface matching Section 15 REST API endpoints
 * of system_architecture_requirements_document-2.md.
 */
public interface ArmsApiService {

    // Authentication (Two Entry Points)
    @POST("auth/register")
    Call<String> registerCitizen(@Body RequestBody jsonBody);

    @POST("auth/login")
    Call<String> loginCitizen(@Body RequestBody jsonBody);

    @POST("auth/responder/login")
    Call<String> loginResponder(@Body RequestBody jsonBody);

    @POST("auth/forgot-password")
    Call<String> forgotPassword(@Body RequestBody jsonBody);

    @POST("auth/reset-password")
    Call<String> resetPassword(@Body RequestBody jsonBody);

    // Users & Responder Account Management
    @GET("users/me")
    Call<String> getMyProfile();

    @PATCH("users/me")
    Call<String> updateMyProfile(@Body RequestBody jsonBody);

    @POST("users/me/password")
    Call<String> changeMyPassword(@Body RequestBody jsonBody);

    @POST("users/fcm-token")
    Call<String> updateFcmToken(@Body RequestBody jsonBody);

    @GET("users")
    Call<String> listUsers();

    @POST("users")
    Call<String> createResponderAccount(@Body RequestBody jsonBody);

    @PATCH("users/{id}")
    Call<String> updateUserStatus(@Path("id") String userId, @Body RequestBody jsonBody);

    // Accident Reports (Multipart Multer Upload & Queries)
    @Multipart
    @POST("reports")
    Call<String> submitCitizenReportMultipart(
            @PartMap Map<String, RequestBody> fields,
            @Part List<MultipartBody.Part> photos
    );

    @GET("reports/mine")
    Call<String> getMyReports(@Query("page") int page, @Query("limit") int limit);

    @GET("reports/public-map")
    Call<String> getPublicMapReports();

    @GET("reports")
    Call<String> getReports();

    @PATCH("reports/{id}/verify")
    Call<String> verifyOrRejectReport(@Path("id") String reportId, @Body RequestBody jsonBody);

    @PATCH("reports/{id}/cancel")
    Call<String> cancelReport(@Path("id") String reportId, @Body RequestBody jsonBody);

    @POST("reports/{id}/notes")
    Call<String> addReportNote(@Path("id") String reportId, @Body RequestBody jsonBody);

    @POST("reports/{id}/dispatch")
    Call<String> dispatchReport(@Path("id") String reportId, @Body RequestBody jsonBody);

    @GET("incidents/{ref}/responder-location")
    Call<String> getResponderLiveLocation(@Path("ref") String incidentRef);

    // Emergency Agency Roster, Assignments & Responses
    @GET("responder/dispatches")
    Call<String> getResponderDispatches(@Query("include_history") boolean includeHistory);

    @GET("responder/members")
    Call<String> getAgencyMembers();

    @POST("responder/members")
    Call<String> createAgencyMember(@Body RequestBody jsonBody);

    @POST("responder/assign-member")
    Call<String> assignAgencyMember(@Body RequestBody jsonBody);

    @POST("responder/location")
    Call<String> publishResponderLocation(@Body RequestBody jsonBody);

    @PATCH("responses/{id}")
    Call<String> updateResponse(@Path("id") String responseOrReportId, @Body RequestBody jsonBody);

    // Notifications & Broadcasts
    @GET("notifications")
    Call<String> getNotifications();

    @PATCH("notifications/{id}/read")
    Call<String> markNotificationRead(@Path("id") String notificationId);

    @POST("notifications/broadcast")
    Call<String> sendEmergencyBroadcast(@Body RequestBody jsonBody);

    // Audit Logs
    @GET("audit-logs")
    Call<String> getAuditLogs(@Query("page") int page, @Query("limit") int limit);
}
