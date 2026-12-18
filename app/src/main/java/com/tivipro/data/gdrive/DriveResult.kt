package com.tivipro.data.gdrive

sealed class DriveResult<out T> {
    data class Success<out T>(val data: T) : DriveResult<T>()
    data class Error(val code: Int? = null, val message: String) : DriveResult<Nothing>()
}
