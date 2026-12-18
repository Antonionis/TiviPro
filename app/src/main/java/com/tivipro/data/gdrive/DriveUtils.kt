package com.tivipro.data.gdrive

import android.content.Context
import android.content.pm.PackageManager

object DriveUtils {
    fun isGoogleDriveSupported(context: Context): Boolean {
        try {
            val pm = context.packageManager
            val isTv = pm.hasSystemFeature(PackageManager.FEATURE_LEANBACK) ||
                       pm.hasSystemFeature("android.hardware.type.television") ||
                       !pm.hasSystemFeature(PackageManager.FEATURE_TOUCHSCREEN)
            return !isTv
        } catch (_: Exception) {
            return false
        }
    }
}
