package com.mcpay.telephony

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.telephony.PhoneStateListener
import android.telephony.TelephonyCallback
import android.telephony.TelephonyManager
import androidx.annotation.RequiresApi
import androidx.core.content.ContextCompat
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Normalized Call State representing device telephony state.
 */
enum class AppCallState {
    IDLE,
    RINGING,
    OFFHOOK
}

/**
 * CallStateCoordinator: The single app-wide listener for call state (Blueprint Section 9).
 * Uses TelephonyCallback on Android 12+ (API 31+) and PhoneStateListener on Android 10-11 (API 29-30).
 * Everything else subscribes to its callState Flow.
 */
class CallStateCoordinator(private val context: Context) {

    private val telephonyManager = context.getSystemService(Context.TELEPHONY_SERVICE) as TelephonyManager

    private val _callState = MutableStateFlow(AppCallState.IDLE)
    val callState: StateFlow<AppCallState> = _callState.asStateFlow()

    private val _isRegistered = MutableStateFlow(false)
    val isRegistered: StateFlow<Boolean> = _isRegistered.asStateFlow()

    private val _lastRegistrationError = MutableStateFlow<String?>(null)
    val lastRegistrationError: StateFlow<String?> = _lastRegistrationError.asStateFlow()

    private var currentCallback: Any? = null

    init {
        ensureListening()
    }

    /**
     * Registers or re-registers the listener whenever called (e.g. when READ_PHONE_STATE is granted,
     * right before dialing, or on app resume).
     */
    fun ensureListening() {
        val hasPermission = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.READ_PHONE_STATE
        ) == PackageManager.PERMISSION_GRANTED

        if (!hasPermission) {
            _isRegistered.value = false
            _lastRegistrationError.value = "READ_PHONE_STATE not granted"
            return
        }

        if (_isRegistered.value && currentCallback != null) {
            // Check current device state directly to sync initial value
            queryCurrentState()
            return
        }

        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                registerTelephonyCallback()
            } else {
                registerPhoneStateListener()
            }
            _isRegistered.value = true
            _lastRegistrationError.value = null
            queryCurrentState()
        } catch (e: SecurityException) {
            _isRegistered.value = false
            _lastRegistrationError.value = "SecurityException: ${e.message}"
        } catch (e: Exception) {
            _isRegistered.value = false
            _lastRegistrationError.value = "Error: ${e.message}"
        }
    }

    fun stopListening() {
        val cb = currentCallback
        currentCallback = null
        _isRegistered.value = false
        if (cb == null) return
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && cb is TelephonyCallback) {
                telephonyManager.unregisterTelephonyCallback(cb)
            } else if (cb is PhoneStateListener) {
                @Suppress("DEPRECATION")
                telephonyManager.listen(cb, PhoneStateListener.LISTEN_NONE)
            }
        } catch (_: Exception) {
        }
    }

    @RequiresApi(Build.VERSION_CODES.S)
    private fun registerTelephonyCallback() {
        val callback = object : TelephonyCallback(), TelephonyCallback.CallStateListener {
            override fun onCallStateChanged(state: Int) {
                updateState(state)
            }
        }
        currentCallback = callback
        telephonyManager.registerTelephonyCallback(context.mainExecutor, callback)
    }

    @Suppress("DEPRECATION")
    private fun registerPhoneStateListener() {
        val listener = object : PhoneStateListener() {
            override fun onCallStateChanged(state: Int, phoneNumber: String?) {
                updateState(state)
            }
        }
        currentCallback = listener
        telephonyManager.listen(listener, PhoneStateListener.LISTEN_CALL_STATE)
    }

    private fun queryCurrentState() {
        try {
            val raw = telephonyManager.callState
            updateState(raw)
        } catch (_: Exception) {
        }
    }

    private fun updateState(rawState: Int) {
        val mappedState = when (rawState) {
            TelephonyManager.CALL_STATE_RINGING -> AppCallState.RINGING
            TelephonyManager.CALL_STATE_OFFHOOK -> AppCallState.OFFHOOK
            TelephonyManager.CALL_STATE_IDLE -> AppCallState.IDLE
            else -> AppCallState.IDLE
        }
        _callState.value = mappedState
    }
}
