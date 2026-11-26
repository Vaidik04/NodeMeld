package org.swarmos.transport

import android.content.Context
import android.content.pm.PackageManager
import android.net.wifi.aware.WifiAwareManager
import android.os.Build
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.math.cos
import kotlin.math.sin

/**
 * Physical spatial coordinates for a peer measured via Ultra-Wideband (UWB) ranging
 * or RTT/RSSI estimation fallback.
 */
data class PeerSpatialPosition(
    val peerId: String,
    val distanceMeters: Float,
    val azimuthDegrees: Float,
    val elevationDegrees: Float = 0f,
    val isUwbHardwareMeasured: Boolean = false,
    val updatedAtMs: Long = System.currentTimeMillis()
) {
    /**
     * Converts polar spatial coordinates (distanceMeters, azimuthDegrees) into normalized
     * 2D Cartesian offsets (x, y) for rendering on [ClusterTopologyScreen].
     */
    fun toCartesianOffset(): Pair<Float, Float> {
        val rad = Math.toRadians(azimuthDegrees.toDouble())
        val x = (distanceMeters * sin(rad)).toFloat()
        val y = (-distanceMeters * cos(rad)).toFloat()
        return x to y
    }
}

/**
 * Hardware-probing spatial awareness & radio capability manager.
 * Detects Android UWB (`android.hardware.uwb`) and Wi-Fi Aware (`android.hardware.wifi.aware`)
 * support cleanly, and computes deterministic spatial topologies.
 */
class SpatialUwbManager(private val context: Context) {

    private val _peerPositions = MutableStateFlow<Map<String, PeerSpatialPosition>>(emptyMap())
    val peerPositions: StateFlow<Map<String, PeerSpatialPosition>> = _peerPositions.asStateFlow()

    fun isUwbSupported(): Boolean {
        return context.packageManager.hasSystemFeature("android.hardware.uwb")
    }

    fun isWifiAwareAvailable(): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return false
        if (!context.packageManager.hasSystemFeature(PackageManager.FEATURE_WIFI_AWARE)) return false
        val mgr = context.getSystemService(Context.WIFI_AWARE_SERVICE) as? WifiAwareManager
        return mgr?.isAvailable == true
    }

    fun updatePeerRanging(
        peerId: String,
        distanceMeters: Float,
        azimuthDegrees: Float,
        isHardwareUwb: Boolean = isUwbSupported()
    ) {
        val updated = _peerPositions.value.toMutableMap()
        updated[peerId] = PeerSpatialPosition(
            peerId = peerId,
            distanceMeters = distanceMeters.coerceIn(0.1f, 50f),
            azimuthDegrees = ((azimuthDegrees % 360f) + 360f) % 360f,
            isUwbHardwareMeasured = isHardwareUwb
        )
        _peerPositions.value = updated
    }

    fun removePeer(peerId: String) {
        val updated = _peerPositions.value.toMutableMap()
        updated.remove(peerId)
        _peerPositions.value = updated
    }
}
