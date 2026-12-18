package com.tivipro.data.gdrive

import okhttp3.MultipartBody
import okhttp3.RequestBody
import okhttp3.ResponseBody
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.Multipart
import retrofit2.http.PATCH
import retrofit2.http.POST
import retrofit2.http.Part
import retrofit2.http.Path
import retrofit2.http.Query

interface DriveApiService {

    @POST("token")
    suspend fun exchangeToken(
        @Query("client_id") clientId: String,
        @Query("client_secret") clientSecret: String,
        @Query("code") code: String,
        @Query("grant_type") grantType: String = "authorization_code",
        @Query("redirect_uri") redirectUri: String
    ): Response<GoogleTokenResponse>

    @POST("token")
    suspend fun refreshToken(
        @Query("client_id") clientId: String,
        @Query("client_secret") clientSecret: String,
        @Query("refresh_token") refreshToken: String,
        @Query("grant_type") grantType: String = "refresh_token"
    ): Response<GoogleTokenResponse>

    @POST("device/code")
    suspend fun requestDeviceCode(
        @Query("client_id") clientId: String,
        @Query("scope") scope: String = "https://www.googleapis.com/auth/drive.appdata"
    ): Response<GoogleDeviceCodeResponse>

    @POST("token")
    suspend fun exchangeDeviceToken(
        @Query("client_id") clientId: String,
        @Query("client_secret") clientSecret: String,
        @Query("device_code") deviceCode: String,
        @Query("grant_type") grantType: String = "urn:ietf:params:oauth:grant-type:device_code"
    ): Response<GoogleTokenResponse>

    @GET("drive/v3/files")
    suspend fun listFiles(
        @Header("Authorization") authHeader: String,
        @Query("q") query: String,
        @Query("spaces") spaces: String = "appDataFolder"
    ): Response<DriveFileList>

    @Multipart
    @POST("upload/drive/v3/files")
    suspend fun uploadFile(
        @Header("Authorization") authHeader: String,
        @Query("uploadType") uploadType: String = "multipart",
        @Query("fields") fields: String = "id,name,modifiedTime",
        @Part metadata: MultipartBody.Part,
        @Part file: MultipartBody.Part
    ): Response<DriveFileItem>

    @PATCH("upload/drive/v3/files/{fileId}")
    suspend fun updateFileMedia(
        @Header("Authorization") authHeader: String,
        @Path("fileId") fileId: String,
        @Query("uploadType") uploadType: String = "media",
        @Query("fields") fields: String = "id,name,modifiedTime",
        @Body body: RequestBody
    ): Response<DriveFileItem>

    @GET("drive/v3/files/{fileId}")
    suspend fun downloadFile(
        @Header("Authorization") authHeader: String,
        @Path("fileId") fileId: String,
        @Query("alt") alt: String = "media"
    ): Response<ResponseBody>
}
