package com.jandrishti.app.core.network

import okhttp3.MultipartBody
import okhttp3.RequestBody
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.Multipart
import retrofit2.http.PATCH
import retrofit2.http.POST
import retrofit2.http.Part
import retrofit2.http.Path
import retrofit2.http.Query

/** Retrofit contract for the JanDrishti backend. Base URL is origin + "/api/v1/". */
interface JanDrishtiApi {
    @GET("config")
    suspend fun getConfig(): ConfigResponse

    // Auth
    @POST("auth/otp/request")
    suspend fun requestOtp(@Body body: OtpRequestBody): OtpRequestResponse

    @POST("auth/otp/verify")
    suspend fun verifyOtp(@Body body: OtpVerifyBody): AuthResponse

    @POST("auth/refresh")
    suspend fun refresh(@Body body: RefreshBody): AuthResponse

    @POST("auth/logout")
    suspend fun logout(@Body body: LogoutBody): Response<Unit>

    // Users
    @GET("users/me")
    suspend fun getMe(): UserOut

    @PATCH("users/me")
    suspend fun patchMe(@Body body: PatchUserRequest): UserOut

    // Locations
    @GET("locations/search")
    suspend fun searchLocations(@Query("q") query: String, @Query("limit") limit: Int = 8): LocationSearchResponse

    @GET("locations/reverse")
    suspend fun reverseGeocode(@Query("lat") lat: Double, @Query("lng") lng: Double): ReverseGeocodeResponse

    // Media
    @Multipart
    @POST("media")
    suspend fun uploadMedia(
        @Part file: MultipartBody.Part,
        @Part("kind") kind: RequestBody,
    ): MediaOut

    // Reports
    @GET("reports/nearby")
    suspend fun nearbyReports(
        @Query("lat") lat: Double,
        @Query("lng") lng: Double,
        @Query("radius_m") radiusM: Int,
        @Query("category") category: String? = null,
        @Query("limit") limit: Int = 50,
    ): NearbyReportsResponse

    @GET("reports/mine")
    suspend fun myReports(): MyReportsResponse

    @GET("reports/duplicates")
    suspend fun duplicateCandidates(
        @Query("lat") lat: Double,
        @Query("lng") lng: Double,
        @Query("radius_m") radiusM: Int = 150,
        @Query("category") category: String? = null,
        @Query("title") title: String? = null,
        @Query("description") description: String? = null,
    ): DuplicatesResponse

    @GET("reports/{id}")
    suspend fun reportDetail(@Path("id") id: String): ReportDetail

    @POST("reports")
    suspend fun createReport(
        @Header("Idempotency-Key") idempotencyKey: String,
        @Body body: CreateReportRequest,
    ): ReportDetail

    @POST("reports/{id}/support")
    suspend fun supportReport(@Path("id") id: String): SupportResponse

    @DELETE("reports/{id}/support")
    suspend fun unsupportReport(@Path("id") id: String): SupportResponse

    @POST("reports/{id}/verification")
    suspend fun verifyReport(@Path("id") id: String, @Body body: VerificationRequest): ReportDetail

    // Toilets
    @GET("toilets")
    suspend fun toilets(
        @Query("lat") lat: Double,
        @Query("lng") lng: Double,
        @Query("radius_m") radiusM: Int,
        @Query("free") free: Boolean? = null,
        @Query("accessible") accessible: Boolean? = null,
        @Query("women") women: Boolean? = null,
        @Query("limit") limit: Int = 50,
    ): ToiletsResponse
}
