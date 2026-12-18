package com.tivipro.data.gdrive

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.toRequestBody
import java.net.URLEncoder

class DriveRepository(private val context: Context) {

    private val authManager = DriveAuthManager(context)

    suspend fun findExistingFileId(accessToken: String): String? = withContext(Dispatchers.IO) {
        try {
            val q = URLEncoder.encode("name = 'tivipro_backup.json' and trashed = false", "UTF-8")
            val res = DriveNetworkModule.driveApiService.listFiles("Bearer $accessToken", q, spaces = "appDataFolder")
            if (res.isSuccessful && res.body() != null) {
                res.body()!!.files?.firstOrNull()?.id
            } else {
                null
            }
        } catch (_: Exception) {
            null
        }
    }

    suspend fun getBackupMetadata(): DriveResult<DriveFileItem?> = withContext(Dispatchers.IO) {
        val token = authManager.getValidAccessToken()
            ?: return@withContext DriveResult.Error(message = "No hay sesión activa en Google Drive.")
        try {
            val q = URLEncoder.encode("name = 'tivipro_backup.json' and trashed = false", "UTF-8")
            val res = DriveNetworkModule.driveApiService.listFiles("Bearer $token", q, spaces = "appDataFolder")
            if (res.isSuccessful && res.body() != null) {
                DriveResult.Success(res.body()!!.files?.firstOrNull())
            } else {
                DriveResult.Success(null)
            }
        } catch (e: Exception) {
            DriveResult.Error(message = e.localizedMessage ?: "Error al obtener metadatos de Drive")
        }
    }

    suspend fun uploadBackup(jsonStr: String): DriveResult<Boolean> = withContext(Dispatchers.IO) {
        val token = authManager.getValidAccessToken()
            ?: return@withContext DriveResult.Error(message = "No hay sesión activa en Google Drive. Vincula tu cuenta primero.")

        try {
            val existingId = findExistingFileId(token)
            val jsonBody = jsonStr.toRequestBody("application/json; charset=utf-8".toMediaTypeOrNull())

            if (existingId != null) {
                val res = DriveNetworkModule.driveApiService.updateFileMedia(
                    authHeader = "Bearer $token",
                    fileId = existingId,
                    body = jsonBody
                )
                if (res.isSuccessful) {
                    DriveResult.Success(true)
                } else {
                    DriveResult.Error(code = res.code(), message = "Error al actualizar copia en Google Drive (${res.code()})")
                }
            } else {
                val metadataJson = "{\"name\": \"tivipro_backup.json\", \"mimeType\": \"application/json\", \"parents\": [\"appDataFolder\"]}"
                val metadataPart = MultipartBody.Part.createFormData(
                    "metadata", null, metadataJson.toRequestBody("application/json; charset=utf-8".toMediaTypeOrNull())
                )
                val filePart = MultipartBody.Part.createFormData(
                    "file", "tivipro_backup.json", jsonBody
                )

                val res = DriveNetworkModule.driveApiService.uploadFile(
                    authHeader = "Bearer $token",
                    metadata = metadataPart,
                    file = filePart
                )
                if (res.isSuccessful) {
                    DriveResult.Success(true)
                } else {
                    DriveResult.Error(code = res.code(), message = "Error al subir copia a Google Drive (${res.code()})")
                }
            }
        } catch (e: Exception) {
            DriveResult.Error(message = e.localizedMessage ?: "Excepción al subir a Google Drive: ${e.message}")
        }
    }

    suspend fun downloadBackup(): DriveResult<String> = withContext(Dispatchers.IO) {
        val token = authManager.getValidAccessToken()
            ?: return@withContext DriveResult.Error(message = "No hay sesión activa en Google Drive. Vincula tu cuenta primero.")

        try {
            val existingId = findExistingFileId(token)
                ?: return@withContext DriveResult.Error(message = "No se encontró el archivo 'tivipro_backup.json' en tu Google Drive (appDataFolder).")

            val res = DriveNetworkModule.driveApiService.downloadFile(
                authHeader = "Bearer $token",
                fileId = existingId
            )
            if (res.isSuccessful && res.body() != null) {
                val jsonStr = res.body()!!.string()
                try {
                    org.json.JSONObject(jsonStr)
                } catch (e: Exception) {
                    return@withContext DriveResult.Error(message = "El archivo de copia en Google Drive está corrupto o tiene un formato incompatible.")
                }
                DriveResult.Success(jsonStr)
            } else {
                DriveResult.Error(code = res.code(), message = "Error al descargar copia de Google Drive (${res.code()})")
            }
        } catch (e: Exception) {
            DriveResult.Error(message = e.localizedMessage ?: "Excepción al descargar de Google Drive: ${e.message}")
        }
    }
}
