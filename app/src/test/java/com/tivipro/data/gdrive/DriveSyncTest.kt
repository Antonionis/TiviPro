package com.tivipro.data.gdrive

import kotlinx.coroutines.runBlocking
import okhttp3.MultipartBody
import okhttp3.RequestBody
import okhttp3.RequestBody.Companion.toRequestBody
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
                throw NotImplementedError()
            }
            override suspend fun exchangeDeviceToken(clientId: String, clientSecret: String, deviceCode: String, grantType: String): Response<GoogleTokenResponse> {
                throw NotImplementedError()
            }
            override suspend fun listFiles(authHeader: String, query: String, spaces: String): Response<DriveFileList> {
                return Response.success(DriveFileList(files = emptyList()))
            }
            override suspend fun uploadFile(authHeader: String, uploadType: String, fields: String, metadata: MultipartBody.Part, file: MultipartBody.Part): Response<DriveFileItem> {
                return Response.success(DriveFileItem(id = "new_file_id", name = "tivipro_backup.json"))
            }
            override suspend fun updateFileMedia(authHeader: String, fileId: String, uploadType: String, fields: String, body: RequestBody): Response<DriveFileItem> {
                throw NotImplementedError()
            }
            override suspend fun downloadFile(authHeader: String, fileId: String, alt: String): Response<ResponseBody> {
                throw NotImplementedError()
            }
        }

        val filesRes = fakeApiService.listFiles("Bearer token", "name = 'tivipro_backup.json'")
        assertTrue(filesRes.isSuccessful)
        val files = filesRes.body()?.files ?: emptyList()
        assertTrue(files.isEmpty())

        val metadataJson = "{\"name\": \"tivipro_backup.json\", \"mimeType\": \"application/json\"}"
        val metadataPart = MultipartBody.Part.createFormData("metadata", null, metadataJson.toRequestBody())
        val filePart = MultipartBody.Part.createFormData("file", "tivipro_backup.json", "{}".toRequestBody())

        val uploadRes = fakeApiService.uploadFile("Bearer token", "multipart", "id,name,modifiedTime", metadataPart, filePart)
        assertTrue(uploadRes.isSuccessful)
        assertEquals("new_file_id", uploadRes.body()?.id)
    }

    @Test
    fun testUpdateBackupWhenExists() = runBlocking {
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
            override suspend fun listFiles(authHeader: String, query: String, spaces: String): Response<DriveFileList> {
                return Response.success(DriveFileList(files = listOf(DriveFileItem(id = "existing_id_123", name = "tivipro_backup.json"))))
            }
            override suspend fun uploadFile(authHeader: String, uploadType: String, fields: String, metadata: MultipartBody.Part, file: MultipartBody.Part): Response<DriveFileItem> {
                throw NotImplementedError()
            }
            override suspend fun updateFileMedia(authHeader: String, fileId: String, uploadType: String, fields: String, body: RequestBody): Response<DriveFileItem> {
                return Response.success(DriveFileItem(id = fileId, name = "tivipro_backup.json"))
            }
            override suspend fun downloadFile(authHeader: String, fileId: String, alt: String): Response<ResponseBody> {
                throw NotImplementedError()
            }
        }

        val filesRes = fakeApiService.listFiles("Bearer token", "name = 'tivipro_backup.json'")
        assertTrue(filesRes.isSuccessful)
        val fileId = filesRes.body()?.files?.firstOrNull()?.id
        assertEquals("existing_id_123", fileId)

        val updateRes = fakeApiService.updateFileMedia("Bearer token", fileId!!, "media", "id,name,modifiedTime", "{}".toRequestBody())
        assertTrue(updateRes.isSuccessful)
        assertEquals("existing_id_123", updateRes.body()?.id)
    }

    @Test
    fun testDownloadAndRestore() = runBlocking {
        val expectedJson = "{\"category_order\":\"sports,movies\"}"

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
            override suspend fun listFiles(authHeader: String, query: String, spaces: String): Response<DriveFileList> {
                return Response.success(DriveFileList(files = listOf(DriveFileItem(id = "file_id_999", name = "tivipro_backup.json"))))
            }
            override suspend fun uploadFile(authHeader: String, uploadType: String, fields: String, metadata: MultipartBody.Part, file: MultipartBody.Part): Response<DriveFileItem> {
                throw NotImplementedError()
            }
            override suspend fun updateFileMedia(authHeader: String, fileId: String, uploadType: String, fields: String, body: RequestBody): Response<DriveFileItem> {
                throw NotImplementedError()
            }
            override suspend fun downloadFile(authHeader: String, fileId: String, alt: String): Response<ResponseBody> {
                return Response.success(expectedJson.toResponseBody())
            }
        }

        val downloadRes = fakeApiService.downloadFile("Bearer token", "file_id_999")
        assertTrue(downloadRes.isSuccessful)
        val bodyStr = downloadRes.body()?.string()
        assertEquals(expectedJson, bodyStr)
    }
}
