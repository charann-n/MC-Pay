package com.mcpay.domain

import android.Manifest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GrantAllPermissionsLogicTest {

    @Test
    fun missingRuntimePermissions_belowApi33_excludesPostNotifications() {
        val missing = GrantAllPermissionsLogic.missingRuntimePermissions(
            sdkInt = 32,
            grantedPermissions = emptySet(),
        )
        assertEquals(
            listOf(
                Manifest.permission.CAMERA,
                Manifest.permission.READ_CONTACTS,
                Manifest.permission.CALL_PHONE,
                Manifest.permission.ANSWER_PHONE_CALLS,
                Manifest.permission.READ_PHONE_STATE,
            ),
            missing
        )
        assertFalse(missing.contains(Manifest.permission.POST_NOTIFICATIONS))
    }

    @Test
    fun missingRuntimePermissions_api33Plus_includesPostNotifications() {
        val missing = GrantAllPermissionsLogic.missingRuntimePermissions(
            sdkInt = 33,
            grantedPermissions = setOf(Manifest.permission.CAMERA, Manifest.permission.READ_CONTACTS),
        )
        assertEquals(
            listOf(
                Manifest.permission.CALL_PHONE,
                Manifest.permission.ANSWER_PHONE_CALLS,
                Manifest.permission.READ_PHONE_STATE,
                Manifest.permission.POST_NOTIFICATIONS,
            ),
            missing
        )
    }

    @Test
    fun areAllPermissionsGranted_requiresBothRuntimeAndOverlay() {
        val allOn33 = setOf(
            Manifest.permission.CAMERA,
            Manifest.permission.READ_CONTACTS,
            Manifest.permission.CALL_PHONE,
            Manifest.permission.ANSWER_PHONE_CALLS,
            Manifest.permission.READ_PHONE_STATE,
            Manifest.permission.POST_NOTIFICATIONS,
        )
        assertFalse(GrantAllPermissionsLogic.areAllPermissionsGranted(33, allOn33, canDrawOverlays = false))
        assertTrue(GrantAllPermissionsLogic.areAllPermissionsGranted(33, allOn33, canDrawOverlays = true))
        assertFalse(
            GrantAllPermissionsLogic.areAllPermissionsGranted(
                33,
                allOn33 - Manifest.permission.CALL_PHONE,
                canDrawOverlays = true,
            )
        )
    }
}
