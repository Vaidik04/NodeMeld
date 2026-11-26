package org.swarmos.transport

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.merge
import org.swarmos.domain.model.SwarmRole
import java.io.File

enum class TransportMode {
    NEARBY_CLUSTER,
    NSD_LOCAL_WIFI,
    HYBRID_AUTO
}

/**
 * Adaptive Multi-Transport Router implementing [NearbyTransport].
 * Unifies Google Nearby Connections (Bluetooth/BLE/Wi-Fi P2P) and E2EE NSD/TCP Local Wi-Fi
 * behind a single selectable control plane.
 */
class AdaptiveTransportRouter(
    private val nearbyTransport: NearbyTransport,
    private val nsdTransport: NearbyTransport
) : NearbyTransport {

    private val _activeMode = MutableStateFlow(TransportMode.NEARBY_CLUSTER)
    val activeMode: StateFlow<TransportMode> = _activeMode.asStateFlow()

    override val events: Flow<TransportEvent> = merge(nearbyTransport.events, nsdTransport.events)

    fun setTransportMode(mode: TransportMode) {
        _activeMode.value = mode
    }

    private fun resolveForEndpoint(endpointId: String): NearbyTransport {
        // NSD endpoints use "ip:port" notation
        return if (endpointId.contains(":") && _activeMode.value != TransportMode.NEARBY_CLUSTER) {
            nsdTransport
        } else if (_activeMode.value == TransportMode.NSD_LOCAL_WIFI) {
            nsdTransport
        } else {
            nearbyTransport
        }
    }

    override suspend fun startAdvertising(localAlias: String, role: SwarmRole): Result<Unit> {
        return when (_activeMode.value) {
            TransportMode.NEARBY_CLUSTER -> nearbyTransport.startAdvertising(localAlias, role)
            TransportMode.NSD_LOCAL_WIFI -> nsdTransport.startAdvertising(localAlias, role)
            TransportMode.HYBRID_AUTO -> {
                val r1 = nearbyTransport.startAdvertising(localAlias, role)
                val r2 = nsdTransport.startAdvertising(localAlias, role)
                if (r1.isSuccess || r2.isSuccess) Result.success(Unit) else r1
            }
        }
    }

    override suspend fun stopAdvertising() {
        nearbyTransport.stopAdvertising()
        nsdTransport.stopAdvertising()
    }

    override suspend fun startDiscovery(): Result<Unit> {
        return when (_activeMode.value) {
            TransportMode.NEARBY_CLUSTER -> nearbyTransport.startDiscovery()
            TransportMode.NSD_LOCAL_WIFI -> nsdTransport.startDiscovery()
            TransportMode.HYBRID_AUTO -> {
                val r1 = nearbyTransport.startDiscovery()
                val r2 = nsdTransport.startDiscovery()
                if (r1.isSuccess || r2.isSuccess) Result.success(Unit) else r1
            }
        }
    }

    override suspend fun stopDiscovery() {
        nearbyTransport.stopDiscovery()
        nsdTransport.stopDiscovery()
    }

    override suspend fun requestConnection(localAlias: String, endpointId: String): Result<Unit> =
        resolveForEndpoint(endpointId).requestConnection(localAlias, endpointId)

    override suspend fun acceptConnection(endpointId: String): Result<Unit> =
        resolveForEndpoint(endpointId).acceptConnection(endpointId)

    override suspend fun rejectConnection(endpointId: String): Result<Unit> =
        resolveForEndpoint(endpointId).rejectConnection(endpointId)

    override suspend fun disconnect(endpointId: String) =
        resolveForEndpoint(endpointId).disconnect(endpointId)

    override suspend fun stopAllEndpoints() {
        nearbyTransport.stopAllEndpoints()
        nsdTransport.stopAllEndpoints()
    }

    override suspend fun sendBytes(endpointId: String, bytes: ByteArray): Result<Long> =
        resolveForEndpoint(endpointId).sendBytes(endpointId, bytes)

    override suspend fun sendFile(endpointId: String, file: File): Result<Long> =
        resolveForEndpoint(endpointId).sendFile(endpointId, file)
}
