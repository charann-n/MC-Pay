package com.mcpay.util

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.ContextCompat
import com.mcpay.domain.GrantAllPermissionsLogic

data class PermissionItem(
    val permission: String,
    val title: String,
    val description: String,
    val deniedConsequence: String,
    val isSpecial: Boolean = false,
)

object PermissionUtils {

    val REQUIRED_RUNTIME_PERMISSIONS: List<PermissionItem> = buildList {
        add(
            PermissionItem(
                permission = Manifest.permission.CALL_PHONE,
                title = "Phone Calls",
                description = "Places IVR and USSD payment calls directly without opening the dial pad.",
                deniedConsequence = "Falls back to the dial pad where you press call manually.",
            )
        )
        add(
            PermissionItem(
                permission = Manifest.permission.ANSWER_PHONE_CALLS,
                title = "Manage Calls",
                description = "Lets the Cancel payment button end an active IVR call.",
                deniedConsequence = "If you cancel, you will be asked to hang up the call yourself.",
            )
        )
        add(
            PermissionItem(
                permission = Manifest.permission.READ_PHONE_STATE,
                title = "Phone State",
                description = "Required to detect when your payment call starts and ends and adjust call volume.",
                deniedConsequence = "The app cannot detect call status or adjust call volume during the call.",
            )
        )
        add(
            PermissionItem(
                permission = Manifest.permission.CAMERA,
                title = "Camera",
                description = "Asked when scanning UPI QR codes.",
                deniedConsequence = "You can still pay by entering a mobile number.",
            )
        )
        add(
            PermissionItem(
                permission = Manifest.permission.READ_CONTACTS,
                title = "Contacts",
                description = "Optional. Used to pick contacts and show names in history. Fallback is To number.",
                deniedConsequence = "You can still type a 10-digit mobile number in To number.",
            )
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            add(
                PermissionItem(
                    permission = Manifest.permission.POST_NOTIFICATIONS,
                    title = "Notifications",
                    description = "Shows a reminder notification while confirming your payment.",
                    deniedConsequence = "You will not receive payment confirmation reminder notifications.",
                )
            )
        }
    }

    val OVERLAY_PERMISSION = PermissionItem(
        permission = Manifest.permission.SYSTEM_ALERT_WINDOW,
        title = "Display over other apps",
        description = "Shows a small floating guide card during the payment.",
        deniedConsequence = "Instructions will be shown in the notification instead of a floating card.",
        isSpecial = true,
    )

    fun getDeclaredRuntimePermissions(context: Context): List<PermissionItem> {
        val declared = try {
            val pInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.packageManager.getPackageInfo(
                    context.packageName,
                    PackageManager.PackageInfoFlags.of(PackageManager.GET_PERMISSIONS.toLong())
                )
            } else {
                @Suppress("DEPRECATION")
                context.packageManager.getPackageInfo(context.packageName, PackageManager.GET_PERMISSIONS)
            }
            pInfo.requestedPermissions?.toSet() ?: emptySet()
        } catch (e: Exception) {
            emptySet()
        }
        return REQUIRED_RUNTIME_PERMISSIONS.filter { declared.contains(it.permission) }
    }

    fun isPermissionGranted(context: Context, permission: String): Boolean {
        return ContextCompat.checkSelfPermission(
            context,
            permission
        ) == PackageManager.PERMISSION_GRANTED
    }

    fun canDrawOverlays(context: Context): Boolean {
        return Settings.canDrawOverlays(context)
    }

    fun getMissingRuntimePermissions(context: Context): List<String> {
        val allForSdk = GrantAllPermissionsLogic.allRuntimePermissionsForSdk(Build.VERSION.SDK_INT)
        val granted = allForSdk.filter { isPermissionGranted(context, it) }.toSet()
        return GrantAllPermissionsLogic.missingRuntimePermissions(Build.VERSION.SDK_INT, granted)
    }

    fun areAllPermissionsGranted(context: Context): Boolean {
        val allForSdk = GrantAllPermissionsLogic.allRuntimePermissionsForSdk(Build.VERSION.SDK_INT)
        val granted = allForSdk.filter { isPermissionGranted(context, it) }.toSet()
        return GrantAllPermissionsLogic.areAllPermissionsGranted(
            sdkInt = Build.VERSION.SDK_INT,
            grantedPermissions = granted,
            canDrawOverlays = canDrawOverlays(context),
        )
    }

    fun openAppDetailsSettings(context: Context) {
        val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = Uri.fromParts("package", context.packageName, null)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }

    fun openOverlaySettings(context: Context) {
        val intent = Intent(
            Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
            Uri.parse("package:${context.packageName}")
        ).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }
}
