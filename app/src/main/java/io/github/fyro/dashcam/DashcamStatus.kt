package io.github.fyro.dashcam

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update

/** État de l'enregistrement, partagé entre le service et l'écran. */
data class DashcamStatus(
    val recording: Boolean = false,
    val segmentStartedAt: Long = 0L,
    val lockedCount: Int = 0,
    val locking: Boolean = false,
    val lastLockReason: String? = null,
    val batteryTempC: Float? = null,
    val storagePath: String? = null,
    val gps: GpsFix? = null,
    val tripDistanceM: Double = 0.0,
    val message: String? = null,
)

object DashcamState {
    private val _status = MutableStateFlow(DashcamStatus())
    val status: StateFlow<DashcamStatus> = _status

    fun update(block: (DashcamStatus) -> DashcamStatus) = _status.update(block)
}
