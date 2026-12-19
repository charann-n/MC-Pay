package com.mcpay.domain

import android.Manifest

/**
 * Pure decision helpers for the "Grant all permissions" button in Setup and Settings.
 */
object GrantAllPermissionsLogic {

    private val BASE_RUNTIME_PERMISSIONS: List<String> = listOf(
        Manifest.permission.CAMERA,
        Manifest.permission.READ_CONTACTS,
        Manifest.permission.CALL_PHONE,
        Manifest.permission.ANSWER_PHONE_CALLS,
        Manifest.permission.READ_PHONE_STATE,
    )

    fun allRuntimePermissionsForSdk(sdkInt: Int): List<String> {
        return if (sdkInt >= 33) {
            BASE_RUNTIME_PERMISSIONS + Manifest.permission.POST_NOTIFICATIONS
        } else {
            BASE_RUNTIME_PERMISSIONS
        }
    }

    fun missingRuntimePermissions(
        sdkInt: Int,
        grantedPermissions: Set<String>,
    ): List<String> {
        return allRuntimePermissionsForSdk(sdkInt).filterNot { it in grantedPermissions }
    }

    fun areAllPermissionsGranted(
        sdkInt: Int,
        grantedPermissions: Set<String>,
        canDrawOverlays: Boolean,
    ): Boolean {
        return canDrawOverlays && missingRuntimePermissions(sdkInt, grantedPermissions).isEmpty()
    }
}
