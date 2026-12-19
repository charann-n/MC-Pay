package com.mcpay.telephony

import android.Manifest
import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import androidx.core.content.ContextCompat
import com.mcpay.MainActivity
import com.mcpay.domain.DialIntentBuilder

/**
 * Centralized launcher for all telephony/USSD dial intents.
 * Builds the tel: URI once via Uri.fromParts("tel", rawCode, null) with no double encoding.
 */
object DialLauncher {

    const val NO_DIALER_MESSAGE = "No phone dialer app is available on this device."

    fun launch(context: Context, intent: Intent): Result<Unit> {
        if ((intent.flags and Intent.FLAG_ACTIVITY_NEW_TASK) == 0) {
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return try {
            context.startActivity(intent)
            Result.success(Unit)
        } catch (e: ActivityNotFoundException) {
            Result.failure(e)
        } catch (e: SecurityException) {
            Result.failure(e)
        }
    }

    /**
     * Single shared call/dial entry point used by all five flows:
     * IVR payment, USSD direct mobile, USSD by UPI ID, check balance, and change bank.
     *
     * Raw code must contain literal '#' (never pre-encoded '%23').
     * URI is built ONLY here via Uri.fromParts("tel", rawCode, null).
     *
     * 1. If CALL_PHONE is granted -> ACTION_CALL immediately.
     * 2. If not granted -> requests CALL_PHONE + ANSWER_PHONE_CALLS together in one prompt;
     *    if CALL_PHONE is granted -> ACTION_CALL immediately.
     * 3. If CALL_PHONE is denied -> falls back to ACTION_DIAL.
     */
    fun placeCall(
        activity: Activity?,
        code: String,
        fallbackContext: Context? = activity,
        onComplete: (Result<Unit>) -> Unit = {},
    ) {
        val ctx = activity ?: fallbackContext ?: return
        val rawCode = code.removePrefix("tel:").trim()
        val uri = Uri.fromParts("tel", rawCode, null)

        val hasCallPermission = ContextCompat.checkSelfPermission(
            ctx,
            Manifest.permission.CALL_PHONE
        ) == PackageManager.PERMISSION_GRANTED

        if (hasCallPermission) {
            val intent = Intent(DialIntentBuilder.resolveAction(true), uri)
            onComplete(launch(ctx, intent))
        } else if (activity is MainActivity) {
            activity.requestCallPermissions(
                arrayOf(
                    Manifest.permission.CALL_PHONE,
                    Manifest.permission.ANSWER_PHONE_CALLS,
                )
            ) { results ->
                val callGranted = results[Manifest.permission.CALL_PHONE] == true
                val action = DialIntentBuilder.resolveAction(callGranted)
                val intent = Intent(action, uri)
                onComplete(launch(activity, intent))
            }
        } else {
            val intent = Intent(DialIntentBuilder.resolveAction(false), uri)
            onComplete(launch(ctx, intent))
        }
    }

    tailrec fun Context.findActivity(): Activity? = when (this) {
        is Activity -> this
        is ContextWrapper -> baseContext.findActivity()
        else -> null
    }
}
