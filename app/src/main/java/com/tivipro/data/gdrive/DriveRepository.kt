package com.tivipro.data.gdrive

import android.content.Context
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.RequestBody.Companion.toRequestBody

class DriveRepository(private val context: Context) {

    private val authManager = DriveAuthManager(context)

    suspend fun findExistingFileId(accessToken: String): String? = withContext(Dispatchers.IO) {
        try {
            val q = "name = 'tivipro_backup.json' and trashed = false"
            val res = DriveNetworkModule.driveApiService.listFiles("Bearer $accessToken", q, spaces = "drive")
            if (res.isSuccessful && res.body() != null) {
                res.body()!!.files?.firstOrNull()?.id
            } else {
                val err = res.errorBody()?.string() ?: ""
                Log.e("DriveRepo", "findExistingFileId failed: ${res.code()} - $err")
                null
            }
        } catch (e: Exception) {
            Log.e("DriveRepo", "findExistingFileId exception: ${e.message}")
            null
        }
    }

    suspend fun getBackupMetadata(): DriveResult<DriveFileItem?> = withContext(Dispatchers.IO) {
        val token = authManager.getValidAccessToken()
            ?: return@withContext DriveResult.Error(message = "No hay sesión activa en Google Drive.")
        try {
            val q = "name = 'tivipro_backup.json' and trashed = false"
            val res = DriveNetworkModule.driveApiService.listFiles("Bearer $token", q, spaces = "drive")
            if (res.isSuccessful && res.body() != null) {
                DriveResult.Success(res.body()!!.files?.firstOrNull())
            } else {
                val err = res.errorBody()?.string()?.ifBlank { null } ?: "Error HTTP ${res.code()}"
                Log.e("DriveRepo", "getBackupMetadata failed: ${res.code()} - $err")
                DriveResult.Error(code = res.code(), message = "Error al obtener metadatos de Drive: $err")
            }
        } catch (e: Exception) {
            Log.e("DriveRepo", "getBackupMetadata exception: ${e.message}")
            DriveResult.Error(message = e.localizedMessage ?: "Excepción al obtener metadatos de Drive: ${e.message}")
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
                    val err = res.errorBody()?.string()?.ifBlank { null } ?: "Error HTTP ${res.code()}"
                    Log.e("DriveRepo", "updateFileMedia failed: ${res.code()} - $err")
                    DriveResult.Error(code = res.code(), message = "Error al actualizar copia en Google Drive: $err")
                }
            } else {
                val boundary = "foo_bar_baz_${System.currentTimeMillis()}"
                val multipartBodyBuilder = okhttp3.MultipartBody.Builder(boundary)
                    .setType("multipart/related".toMediaTypeOrNull()!!)
                    .addFormDataPart(
                        "metadata",
                        null,
                        "{\"name\": \"tivipro_backup.json\", \"mimeType\": \"application/json\"}".toRequestBody("application/json; charset=utf-8".toMediaTypeOrNull())
                    )
                    .addFormDataPart(
                        "file",
                        "tivipro_backup.json",
                        jsonBody
                    )
                val multipartBody = multipartBodyBuilder.build()

                val res = DriveNetworkModule.driveApiService.uploadFile(
                    authHeader = "Bearer $token",
                    body = multipartBody
                )
                if (res.isSuccessful) {
                    DriveResult.Success(true)
                } else {
                    val err = res.errorBody()?.string()?.ifBlank { null } ?: "Error HTTP ${res.code()}"
                    Log.e("DriveRepo", "uploadFile failed: ${res.code()} - $err")
                    DriveResult.Error(code = res.code(), message = "Error al subir copia a Google Drive: $err")
                }
            }
        } catch (e: Exception) {
            Log.e("DriveRepo", "uploadBackup exception: ${e.message}")
            DriveResult.Error(message = e.localizedMessage ?: "Excepción al subir a Google Drive: ${e.message}")
        }
    }

    suspend fun downloadBackup(): DriveResult<String> = withContext(Dispatchers.IO) {
        val token = authManager.getValidAccessToken()
            ?: return@withContext DriveResult.Error(message = "No hay sesión activa en Google Drive. Vincula tu cuenta primero.")

        try {
            val existingId = findExistingFileId(token)
                ?: return@withContext DriveResult.Error(message = "No se encontró el archivo 'tivipro_backup.json' en tu Google Drive.")

            val res = DriveNetworkModule.driveApiService.downloadFile(
                authHeader = "Bearer $token",
                fileId = existingId
            )
            if (res.isSuccessful && res.body() != null) {
                val jsonStr = res.body()!!.string()
                try {
                    org.json.JSONObject(jsonStr)
                } catch (_: Exception) {
                    return@withContext DriveResult.Error(message = "El archivo de copia en Google Drive está corrupto o tiene un formato incompatible.")
                }
                DriveResult.Success(jsonStr)
            } else {
                val err = res.errorBody()?.string()?.ifBlank { null } ?: "Error HTTP ${res.code()}"
                Log.e("DriveRepo", "downloadFile failed: ${res.code()} - $err")
                DriveResult.Error(code = res.code(), message = "Error al descargar copia de Google Drive: $err")
            }
        } catch (e: Exception) {
            Log.e("DriveRepo", "downloadBackup exception: ${e.message}")
            DriveResult.Error(message = e.localizedMessage ?: "Excepción al descargar de Google Drive: ${e.message}")
        }
    }
}
