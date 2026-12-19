package com.mcpay.telephony

import android.content.Context
import android.media.AudioManager
import com.mcpay.data.SettingsRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlin.math.max
import kotlin.math.round

enum class RestoreStatus {
    IDLE,
    RUNNING,
    DONE,
    INCOMPLETE
}

/**
 * VolumeController:
 * Safely lowers STREAM_VOICE_CALL volume to 20% during Call 1 (lasting ~30s) and restores it back to 100% afterwards.
 * Re-applies volume repeatedly to overcome system telephony audio-routing resets.
 * Persists the original volume in DataStore so it can be restored even if the app process is terminated.
 */
class VolumeController(
    private val context: Context,
    private val settingsRepository: SettingsRepository,
) {
    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private val mutex = Mutex()
    private val scope = CoroutineScope(Dispatchers.Default)
    private var loweringJob: Job? = null
    private var restoreJob: Job? = null

    private val _reapplyCount = MutableStateFlow(0)
    val reapplyCount: StateFlow<Int> = _reapplyCount.asStateFlow()

    private val _restoreStatus = MutableStateFlow(RestoreStatus.IDLE)
    val restoreStatus: StateFlow<RestoreStatus> = _restoreStatus.asStateFlow()

    private val _volumeError = MutableStateFlow<String?>(null)
    val volumeError: StateFlow<String?> = _volumeError.asStateFlow()

    fun getMaxVolume(): Int {
        return try {
            audioManager.getStreamMaxVolume(AudioManager.STREAM_VOICE_CALL)
        } catch (e: SecurityException) {
            _volumeError.value = "SecurityException: ${e.message}"
            7
        } catch (_: Exception) {
            7
        }
    }

    fun getCurrentVolume(): Int {
        return try {
            audioManager.getStreamVolume(AudioManager.STREAM_VOICE_CALL)
        } catch (e: SecurityException) {
            _volumeError.value = "SecurityException: ${e.message}"
            -1
        } catch (_: Exception) {
            -1
        }
    }

    fun getTargetVolume(): Int {
        val maxVol = getMaxVolume()
        // Compute target = max(1, round(maxVolume * 0.20)). Never set 0.
        return max(1, round(maxVol * 0.20f).toInt())
    }

    /**
     * Lowers STREAM_VOICE_CALL volume to target (20%) during Call 1.
     * Cancels any prior restore loop immediately so lowering is never blocked.
     * Saves original volume to DataStore first.
     * Re-applies repeatedly throughout the entire ~30-second call to prevent system resets.
     */
    suspend fun lowerVoiceCallVolume() = mutex.withLock {
        // Cancel any pending restore loop immediately - Call 1 lowering takes absolute precedence
        restoreJob?.cancel()
        restoreJob = null
        _restoreStatus.value = RestoreStatus.IDLE

        _volumeError.value = null
        _reapplyCount.value = 0

        try {
            val maxVol = getMaxVolume()
            val target = getTargetVolume()
            val currentVol = getCurrentVolume()

            val currentSettings = settingsRepository.settingsFlow.first()
            val existingSaved = currentSettings.originalVolume

            // Save original volume before lowering (guarantee it's at least maxVol or currentVol)
            if (existingSaved <= target) {
                val realOriginal = if (currentVol > target) currentVol else maxVol
                settingsRepository.saveOriginalVolume(realOriginal)
            }

            // Immediately set to 20%
            audioManager.setStreamVolume(AudioManager.STREAM_VOICE_CALL, target, 0)

            // Cancel any prior lowering loop and launch schedule
            loweringJob?.cancel()
            loweringJob = scope.launch {
                // Aggressive initial ticks right around call connect and audio route initialization
                val rapidTicks = listOf(100L, 200L, 200L, 300L, 400L, 300L, 500L, 1000L)
                for (delayMs in rapidTicks) {
                    delay(delayMs)
                    if (!isActive) return@launch
                    forceLowerVolume(target)
                }

                // Continuously reinforce every 1 second for as long as Call 1 is active (~30s)
                while (isActive) {
                    delay(1000L)
                    if (!isActive) return@launch
                    forceLowerVolume(target)
                }
            }
        } catch (e: SecurityException) {
            _volumeError.value = "SecurityException: ${e.message}"
        } catch (e: Exception) {
            _volumeError.value = e.message ?: "Volume error"
        }
    }

    private fun forceLowerVolume(target: Int) {
        try {
            val curr = getCurrentVolume()
            if (curr != target) {
                audioManager.setStreamVolume(AudioManager.STREAM_VOICE_CALL, target, 0)
                _reapplyCount.value += 1
            }
        } catch (e: SecurityException) {
            _volumeError.value = "SecurityException: ${e.message}"
        } catch (e: Exception) {
            _volumeError.value = e.message
        }
    }

    /**
     * Stops lowering loop and initiates the persistent restore loop back to 100%.
     * Re-applies at 100ms, 300ms, 500ms, 800ms, 1.2s, 1.5s, 2s, 3s, then every 1s for total window of [windowSeconds].
     * Runs in application scope so session/UI state changes cannot terminate it.
     */
    fun startRestoreLoop(windowSeconds: Int = 20) {
        loweringJob?.cancel()
        loweringJob = null

        restoreJob?.cancel()
        restoreJob = scope.launch {
            _restoreStatus.value = RestoreStatus.RUNNING
            try {
                val maxVol = getMaxVolume() // 100% volume
                val currentSettings = settingsRepository.settingsFlow.first()
                val savedVol = currentSettings.originalVolume

                // Target restore level: 100% (maxVol)
                val target100 = if (savedVol > 0) max(savedVol, maxVol) else maxVol

                // Immediate restore to 100%
                audioManager.setStreamVolume(AudioManager.STREAM_VOICE_CALL, target100, 0)

                // Rapid schedule to overcome telecom teardown route switching
                val initialDelays = listOf(100L, 200L, 200L, 300L, 400L, 300L, 500L, 1000L)
                var elapsedMs = 0L

                for (d in initialDelays) {
                    delay(d)
                    elapsedMs += d
                    if (!isActive) return@launch
                    forceRestoreVolume(target100)
                }

                val totalWindowMs = windowSeconds * 1000L
                while (isActive && elapsedMs < totalWindowMs) {
                    val step = kotlin.math.min(1000L, totalWindowMs - elapsedMs)
                    if (step <= 0) break
                    delay(step)
                    elapsedMs += step
                    if (!isActive) return@launch
                    forceRestoreVolume(target100)
                }

                // After total window finishes:
                val finalCurr = getCurrentVolume()
                if (finalCurr >= target100) {
                    settingsRepository.clearOriginalVolume()
                    _restoreStatus.value = RestoreStatus.DONE
                } else {
                    // Keep saved value for next app launch or resume
                    _restoreStatus.value = RestoreStatus.INCOMPLETE
                }
            } catch (e: SecurityException) {
                _volumeError.value = "SecurityException: ${e.message}"
                _restoreStatus.value = RestoreStatus.INCOMPLETE
            } catch (e: Exception) {
                _volumeError.value = e.message ?: "Restore error"
                _restoreStatus.value = RestoreStatus.INCOMPLETE
            }
        }
    }

    private fun forceRestoreVolume(target100: Int) {
        try {
            val curr = getCurrentVolume()
            if (curr < target100) {
                audioManager.setStreamVolume(AudioManager.STREAM_VOICE_CALL, target100, 0)
            }
        } catch (e: SecurityException) {
            _volumeError.value = "SecurityException: ${e.message}"
        } catch (e: Exception) {
            _volumeError.value = e.message
        }
    }

    /**
     * Restores volume immediately to 100% (maxVolume).
     * Called at the exact moment Call 2 goes RINGING or OFFHOOK.
     */
    fun restoreImmediatelyIfBelowOriginal() {
        scope.launch {
            try {
                val maxVol = getMaxVolume()
                audioManager.setStreamVolume(AudioManager.STREAM_VOICE_CALL, maxVol, 0)
            } catch (e: SecurityException) {
                _volumeError.value = "SecurityException: ${e.message}"
            } catch (e: Exception) {
                _volumeError.value = e.message
            }
        }
    }

    /**
     * Called when Call 1 ends or is cancelled.
     * Starts the 20-second repeat loop in application scope back to 100%.
     */
    fun restoreVoiceCallVolume() {
        startRestoreLoop(windowSeconds = 20)
    }

    /**
     * Called on Application launch and app resume:
     * If a saved original exists, restores it (window of 5 seconds) and then clears it.
     */
    fun restoreIfSavedVolumeExists(windowSeconds: Int = 5) {
        scope.launch {
            val currentSettings = settingsRepository.settingsFlow.first()
            if (currentSettings.originalVolume >= 0) {
                startRestoreLoop(windowSeconds = windowSeconds)
            }
        }
    }
}
