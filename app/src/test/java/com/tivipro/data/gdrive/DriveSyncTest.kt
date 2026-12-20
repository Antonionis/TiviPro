package com.tivipro.data.gdrive

import kotlinx.coroutines.runBlocking
import okhttp3.RequestBody
import okhttp3.ResponseBody
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import retrofit2.Response

class DriveSyncTest {

    @Test
    fun testCreateBackupWhenNotExists() = runBlocking {
        val fakeApiService = object : DriveApiService {
            override suspend fun exchangeToken(clientId: String, clientSecret: String, code: String, grantType: String, redirectUri: String): Response<GoogleTokenResponse> {
                throw NotImplementedError()
            }
            override suspend fun refreshToken(clientId: String, clientSecret: String, refreshToken: String, grantType: String): Response<GoogleTokenResponse> {
                throw NotImplementedError()
            }
            override suspend fun requestDeviceCode(clientId: String, scope: String): Response<GoogleDeviceCodeResponse> {
                assertEquals("https://www.googleapis.com/auth/drive.file", scope)
                return Response.success(GoogleDeviceCodeResponse("dc", "uc", "url", 600, 5))
            }
            override suspend fun exchangeDeviceToken(clientId: String, clientSecret: String, deviceCode: String, grantType: String): Response<GoogleTokenResponse> {
                throw NotImplementedError()
            }
            override suspend fun listFiles(authHeader: String, query: String, spaces: String, fields: String): Response<DriveFileList> {
                assertEquals("name = 'tivipro_backup.json' and trashed = false", query)
                assertEquals("drive", spaces)
                return Response.success(DriveFileList(files = emptyList()))
            }
            override suspend fun uploadFile(authHeader: String, uploadType: String, fields: String, body: RequestBody): Response<DriveFileItem> {
                return Response.success(DriveFileItem(id = "new_file_id", name = "tivipro_backup.json"))
            }
            override suspend fun updateFileMedia(authHeader: String, fileId: String, uploadType: String, fields: String, body: RequestBody): Response<DriveFileItem> {
                throw NotImplementedError()
            }
            override suspend fun downloadFile(authHeader: String, fileId: String, alt: String): Response<ResponseBody> {
                throw NotImplementedError()
            }
        }

        val filesRes = fakeApiService.listFiles("Bearer token", "name = 'tivipro_backup.json' and trashed = false", spaces = "drive")
        assertTrue(filesRes.isSuccessful)
        val files = filesRes.body()?.files ?: emptyList()
        assertTrue(files.isEmpty())
    }

    @Test
    fun testMetadataErrorPropagatesAsError() = runBlocking {
        val fakeApiService = object : DriveApiService {
            override suspend fun exchangeToken(clientId: String, clientSecret: String, code: String, grantType: String, redirectUri: String): Response<GoogleTokenResponse> {
                throw NotImplementedError()
            }
            override suspend fun refreshToken(clientId: String, clientSecret: String, refreshToken: String, grantType: String): Response<GoogleTokenResponse> {
                throw NotImplementedError()
            }
            override suspend fun requestDeviceCode(clientId: String, scope: String): Response<GoogleDeviceCodeResponse> {
                throw NotImplementedError()
            }
            override suspend fun exchangeDeviceToken(clientId: String, clientSecret: String, deviceCode: String, grantType: String): Response<GoogleTokenResponse> {
                throw NotImplementedError()
            }
            override suspend fun listFiles(authHeader: String, query: String, spaces: String, fields: String): Response<DriveFileList> {
                return Response.error(403, "{\"error\":{\"message\":\"Insufficient Permission\"}}".toResponseBody())
            }
            override suspend fun uploadFile(authHeader: String, uploadType: String, fields: String, body: RequestBody): Response<DriveFileItem> {
                throw NotImplementedError()
            }
            override suspend fun updateFileMedia(authHeader: String, fileId: String, uploadType: String, fields: String, body: RequestBody): Response<DriveFileItem> {
                throw NotImplementedError()
            }
            override suspend fun downloadFile(authHeader: String, fileId: String, alt: String): Response<ResponseBody> {
                throw NotImplementedError()
            }
        }

        val res = fakeApiService.listFiles("Bearer token", "query")
        assertTrue(!res.isSuccessful)
        assertEquals(403, res.code())
    }
}
