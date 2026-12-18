package com.tivipro.data.gdrive

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass

@JsonClass(generateAdapter = true)
data class GoogleTokenResponse(
    @Json(name = "access_token") val accessToken: String,
    @Json(name = "refresh_token") val refreshToken: String? = null,
    @Json(name = "expires_in") val expiresIn: Long,
    @Json(name = "token_type") val tokenType: String
)

@JsonClass(generateAdapter = true)
data class GoogleDeviceCodeResponse(
    @Json(name = "device_code") val deviceCode: String,
    @Json(name = "user_code") val userCode: String,
    @Json(name = "verification_url") val verificationUrl: String,
    @Json(name = "expires_in") val expiresIn: Int,
    @Json(name = "interval") val interval: Int
)

@JsonClass(generateAdapter = true)
data class DriveFileList(
    @Json(name = "files") val files: List<DriveFileItem>? = null
)

@JsonClass(generateAdapter = true)
data class DriveFileItem(
    @Json(name = "id") val id: String,
    @Json(name = "name") val name: String,
    @Json(name = "modifiedTime") val modifiedTime: String? = null
)
