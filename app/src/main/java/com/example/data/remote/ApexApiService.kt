package com.example.data.remote

import com.example.data.model.AccountSummaryDto
import com.example.data.model.AdminGenerateKeyRequest
import com.example.data.model.AdminKeyDto
import com.example.data.model.AdminRevokeKeyRequest
import com.example.data.model.AgentDto
import com.example.data.model.AgentToggleRequest
import com.example.data.model.ApiResponse
import com.example.data.model.AuthLoginRequest
import com.example.data.model.AuthRefreshRequest
import com.example.data.model.AuthTokensData
import com.example.data.model.AuthTwoFactorRequest
import com.example.data.model.BacktestRequestDto
import com.example.data.model.KillSwitchData
import com.example.data.model.LicenseActivateData
import com.example.data.model.LicenseActivateRequest
import com.example.data.model.LicenseDeactivateRequest
import com.example.data.model.Mt5ConnectRequest
import com.example.data.model.RulesUpdateRequest
import com.example.data.model.SignalDto
import com.example.data.model.TradeDto
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.Multipart
import retrofit2.http.POST
import retrofit2.http.Part
import retrofit2.http.Path
import retrofit2.http.Query
import java.util.concurrent.TimeUnit

interface ApexApiService {
    @POST("api/license/activate")
    suspend fun activateLicense(@Body req: LicenseActivateRequest): ApiResponse<LicenseActivateData>

    @POST("api/license/deactivate")
    suspend fun deactivateLicense(
        @Header("Authorization") bearer: String,
        @Body req: LicenseDeactivateRequest
    ): ApiResponse<Map<String, Any>>

    @POST("api/auth/register")
    suspend fun register(@Body req: AuthLoginRequest): ApiResponse<AuthTokensData>

    @POST("api/auth/login")
    suspend fun login(@Body req: AuthLoginRequest): ApiResponse<AuthTokensData>

    @POST("api/auth/2fa")
    suspend fun verify2fa(
        @Header("Authorization") bearer: String,
        @Body req: AuthTwoFactorRequest
    ): ApiResponse<AuthTokensData>

    @POST("api/auth/refresh")
    suspend fun refreshToken(@Body req: AuthRefreshRequest): ApiResponse<AuthTokensData>

    @POST("api/mt5/connect")
    suspend fun connectMt5(
        @Header("Authorization") bearer: String,
        @Body req: Mt5ConnectRequest
    ): ApiResponse<AccountSummaryDto>

    @POST("api/mt5/disconnect")
    suspend fun disconnectMt5(@Header("Authorization") bearer: String): ApiResponse<Map<String, Boolean>>

    @GET("api/account/summary")
    suspend fun getAccountSummary(@Header("Authorization") bearer: String): ApiResponse<AccountSummaryDto>

    @GET("api/trades")
    suspend fun getTrades(@Header("Authorization") bearer: String): ApiResponse<List<TradeDto>>

    @POST("api/trades/{id}/close")
    suspend fun closeTrade(
        @Header("Authorization") bearer: String,
        @Path("id") id: String
    ): ApiResponse<TradeDto>

    @POST("api/trades/{id}/partial")
    suspend fun closePartial(
        @Header("Authorization") bearer: String,
        @Path("id") id: String
    ): ApiResponse<TradeDto>

    @POST("api/trades/{id}/breakeven")
    suspend fun moveBreakeven(
        @Header("Authorization") bearer: String,
        @Path("id") id: String
    ): ApiResponse<TradeDto>

    @GET("api/signals")
    suspend fun getSignals(
        @Header("Authorization") bearer: String,
        @Query("filter") filter: String = "all"
    ): ApiResponse<List<SignalDto>>

    @Multipart
    @POST("api/vision/scan")
    suspend fun scanChartPhoto(
        @Header("Authorization") bearer: String,
        @Part image: MultipartBody.Part
    ): ApiResponse<Map<String, Any>>

    @GET("api/rules")
    suspend fun getRules(@Header("Authorization") bearer: String): ApiResponse<Map<String, Any>>

    @POST("api/rules")
    suspend fun updateRules(
        @Header("Authorization") bearer: String,
        @Body req: RulesUpdateRequest
    ): ApiResponse<Map<String, Any>>

    @POST("api/rules/rollback/{version}")
    suspend fun rollbackRules(
        @Header("Authorization") bearer: String,
        @Path("version") version: Int
    ): ApiResponse<Map<String, Any>>

    @GET("api/agents")
    suspend fun getAgents(@Header("Authorization") bearer: String): ApiResponse<List<AgentDto>>

    @POST("api/agents")
    suspend fun toggleAgent(
        @Header("Authorization") bearer: String,
        @Body req: AgentToggleRequest
    ): ApiResponse<AgentDto>

    @GET("api/journal")
    suspend fun getJournal(@Header("Authorization") bearer: String): ApiResponse<List<Map<String, Any>>>

    @GET("api/journal/report/daily")
    suspend fun getDailyReport(@Header("Authorization") bearer: String): ApiResponse<Map<String, Any>>

    @GET("api/journal/report/weekly")
    suspend fun getWeeklyReport(@Header("Authorization") bearer: String): ApiResponse<Map<String, Any>>

    @POST("api/backtest/run")
    suspend fun runBacktest(
        @Header("Authorization") bearer: String,
        @Body req: BacktestRequestDto
    ): ApiResponse<Map<String, Any>>

    @POST("api/killswitch")
    suspend fun triggerKillSwitch(@Header("Authorization") bearer: String): ApiResponse<KillSwitchData>

    @GET("api/admin/keys")
    suspend fun getAdminKeys(@Header("Authorization") bearer: String): ApiResponse<List<AdminKeyDto>>

    @POST("api/admin/keys/generate")
    suspend fun generateAdminKey(
        @Header("Authorization") bearer: String,
        @Body req: AdminGenerateKeyRequest
    ): ApiResponse<Map<String, String>>

    @POST("api/admin/keys/revoke")
    suspend fun revokeAdminKey(
        @Header("Authorization") bearer: String,
        @Body req: AdminRevokeKeyRequest
    ): ApiResponse<Map<String, Boolean>>

    companion object {
        fun buildHttpClient(): OkHttpClient {
            val logger = HttpLoggingInterceptor().apply {
                level = HttpLoggingInterceptor.Level.BASIC
            }
            return OkHttpClient.Builder()
                .connectTimeout(10, TimeUnit.SECONDS)
                .readTimeout(15, TimeUnit.SECONDS)
                .writeTimeout(15, TimeUnit.SECONDS)
                .addInterceptor(logger)
                .build()
        }

        fun create(baseUrl: String, client: OkHttpClient): ApexApiService? {
            val clean = baseUrl.trim().trimEnd('/')
            if (!clean.startsWith("http://") && !clean.startsWith("https://")) return null
            val moshi = Moshi.Builder().addLast(KotlinJsonAdapterFactory()).build()
            return Retrofit.Builder()
                .baseUrl("$clean/")
                .client(client)
                .addConverterFactory(MoshiConverterFactory.create(moshi))
                .build()
                .create(ApexApiService::class.java)
        }
    }
}
