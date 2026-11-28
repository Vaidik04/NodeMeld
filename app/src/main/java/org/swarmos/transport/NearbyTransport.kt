package org.swarmos.transport

import android.content.Context
import com.google.android.gms.nearby.Nearby
import com.google.android.gms.nearby.connection.AdvertisingOptions
import com.google.android.gms.nearby.connection.ConnectionInfo
import com.google.android.gms.nearby.connection.ConnectionLifecycleCallback
import com.google.android.gms.nearby.connection.ConnectionResolution
import com.google.android.gms.nearby.connection.ConnectionsClient
import com.google.android.gms.nearby.connection.ConnectionsStatusCodes
import com.google.android.gms.nearby.connection.DiscoveredEndpointInfo
import com.google.android.gms.nearby.connection.DiscoveryOptions
import com.google.android.gms.nearby.connection.EndpointDiscoveryCallback
import com.google.android.gms.nearby.connection.Payload
import com.google.android.gms.nearby.connection.PayloadCallback
import com.google.android.gms.nearby.connection.PayloadTransferUpdate
import com.google.android.gms.nearby.connection.Strategy
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.suspendCancellableCoroutine
import org.swarmos.domain.model.SwarmRole
import org.swarmos.security.SafeLogger
import java.io.File
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

// Lightweight Google Play Services Task await extension
private suspend fun <T> com.google.android.gms.tasks.Task<T>.await(): T =
    suspendCancellableCoroutine { continuation ->
        addOnSuccessListener { result -> continuation.resume(result) }
        addOnFailureListener { exception -> continuation.resumeWithException(exception) }
        addOnCanceledListener { continuation.cancel() }
    }

/**
 * Transport events emitted in strict serialized order.
 */
sealed interface TransportEvent {
    data class EndpointFound(
        val endpointId: String,
        val endpointName: String,
        val serviceId: String
    ) : TransportEvent

    data class EndpointLost(val endpointId: String) : TransportEvent

    data class ConnectionInitiated(
        val endpointId: String,
        val endpointName: String,
        val authDigits: String,
        val isIncomingConnection: Boolean
    ) : TransportEvent

    data class ConnectionResult(
        val endpointId: String,
        val statusCode: Int
    ) : TransportEvent

    data class Disconnected(val endpointId: String) : TransportEvent

    data class PayloadReceived(
        val endpointId: String,
        val payloadId: Long,
        val type: Int,
        val bytes: ByteArray?,
        val file: File?
    ) : TransportEvent

    data class PayloadTransferStatus(
        val endpointId: String,
        val payloadId: Long,
        val status: Int,
        val bytesTransferred: Long,
        val totalBytes: Long
    ) : TransportEvent
}

interface NearbyTransport {
    val events: Flow<TransportEvent>

    suspend fun startAdvertising(localAlias: String, role: SwarmRole): Result<Unit>
    suspend fun stopAdvertising()
    suspend fun startDiscovery(): Result<Unit>
    suspend fun stopDiscovery()
    suspend fun requestConnection(localAlias: String, endpointId: String): Result<Unit>
    suspend fun acceptConnection(endpointId: String): Result<Unit>
    suspend fun rejectConnection(endpointId: String): Result<Unit>
    suspend fun disconnect(endpointId: String)
    suspend fun stopAllEndpoints()
    suspend fun sendBytes(endpointId: String, bytes: ByteArray): Result<Long>
    suspend fun sendFile(endpointId: String, file: File): Result<Long>
}

/**
 * Production Nearby Connections Transport implementation.
 * Uses Strategy.P2P_CLUSTER for ad-hoc multi-peer mesh connectivity.
 */
class NearbyConnectionsTransport(
    private val context: Context,
    private val client: ConnectionsClient = Nearby.getConnectionsClient(context)
) : NearbyTransport {

    companion object {
        const val SERVICE_ID = "org.swarmos.p2p"
        val STRATEGY: Strategy = Strategy.P2P_CLUSTER
    }

    private val eventChannel = MutableSharedFlow<TransportEvent>(extraBufferCapacity = 64)
    override val events: Flow<TransportEvent> = eventChannel.asSharedFlow()

    // Map to hold incoming file payloads as they transfer
    private val incomingFilePayloads = mutableMapOf<Long, Payload>()

    private val connectionLifecycleCallback = object : ConnectionLifecycleCallback() {
        override fun onConnectionInitiated(endpointId: String, info: ConnectionInfo) {
            SafeLogger.i("NearbyTransport", "conn_initiated", "endpoint=$endpointId")
            eventChannel.tryEmit(
                TransportEvent.ConnectionInitiated(
                    endpointId = endpointId,
                    endpointName = info.endpointName,
                    authDigits = info.authenticationDigits,
                    isIncomingConnection = info.isIncomingConnection
                )
            )
        }

        override fun onConnectionResult(endpointId: String, resolution: ConnectionResolution) {
            SafeLogger.i("NearbyTransport", "conn_result", "endpoint=$endpointId, code=${resolution.status.statusCode}")
            eventChannel.tryEmit(
                TransportEvent.ConnectionResult(
                    endpointId = endpointId,
                    statusCode = resolution.status.statusCode
                )
            )
        }

        override fun onDisconnected(endpointId: String) {
            SafeLogger.i("NearbyTransport", "conn_disconnected", "endpoint=$endpointId")
            eventChannel.tryEmit(TransportEvent.Disconnected(endpointId))
        }
    }

    private val payloadCallback = object : PayloadCallback() {
        override fun onPayloadReceived(endpointId: String, payload: Payload) {
            when (payload.type) {
                Payload.Type.BYTES -> {
                    val bytes = payload.asBytes()
                    SafeLogger.i("NearbyTransport", "bytes_received", "endpoint=$endpointId, id=${payload.id}, size=${bytes?.size}")
                    eventChannel.tryEmit(
                        TransportEvent.PayloadReceived(
                            endpointId = endpointId,
                            payloadId = payload.id,
                            type = Payload.Type.BYTES,
                            bytes = bytes,
                            file = null
                        )
                    )
                }
                Payload.Type.FILE -> {
                    SafeLogger.i("NearbyTransport", "file_incoming", "endpoint=$endpointId, id=${payload.id}")
                    incomingFilePayloads[payload.id] = payload
                }
                else -> {
                    SafeLogger.w("NearbyTransport", "unsupported_payload_type", "type=${payload.type}")
                }
            }
        }

        override fun onPayloadTransferUpdate(endpointId: String, update: PayloadTransferUpdate) {
            eventChannel.tryEmit(
                TransportEvent.PayloadTransferStatus(
                    endpointId = endpointId,
                    payloadId = update.payloadId,
                    status = update.status,
                    bytesTransferred = update.bytesTransferred,
                    totalBytes = update.totalBytes
                )
            )

            if (update.status == PayloadTransferUpdate.Status.SUCCESS) {
                val payload = incomingFilePayloads.remove(update.payloadId)
                if (payload != null && payload.type == Payload.Type.FILE) {
                    // Prefer URI path first (non-deprecated path), fall back to Java File
                    val javaFile: File? = run {
                        val payloadFile = payload.asFile()
                        val uri = payloadFile?.asUri()
                        if (uri != null) {
                            try {
                                val tempFile = File(context.cacheDir, "nearby_file_${payload.id}.tmp")
                                context.contentResolver.openInputStream(uri)?.use { input ->
                                    tempFile.outputStream().use { output -> input.copyTo(output) }
                                }
                                tempFile
                            } catch (e: Exception) {
                                SafeLogger.w("NearbyTransport", "uri_copy_failed: ${e.message}")
                                null
                            }
                        } else {
                            @Suppress("DEPRECATION")
                            payloadFile?.asJavaFile()
                        }
                    }
                    SafeLogger.i("NearbyTransport", "file_received_success", "endpoint=$endpointId, id=${payload.id}")
                    if (javaFile != null) {
                        eventChannel.tryEmit(
                            TransportEvent.PayloadReceived(
                                endpointId = endpointId,
                                payloadId = payload.id,
                                type = Payload.Type.FILE,
                                bytes = null,
                                file = javaFile
                            )
                        )
                    }
                }
            } else if (update.status == PayloadTransferUpdate.Status.FAILURE || update.status == PayloadTransferUpdate.Status.CANCELED) {
                incomingFilePayloads.remove(update.payloadId)
            }
        }
    }

    override suspend fun startAdvertising(localAlias: String, role: SwarmRole): Result<Unit> = runCatching {
        val options = AdvertisingOptions.Builder().setStrategy(STRATEGY).build()
        client.startAdvertising(
            localAlias,
            SERVICE_ID,
            connectionLifecycleCallback,
            options
        ).await()
        SafeLogger.i("NearbyTransport", "advertising_started", "alias=$localAlias")
    }

    override suspend fun stopAdvertising() {
        try {
            client.stopAdvertising()
            SafeLogger.i("NearbyTransport", "advertising_stopped")
        } catch (e: Exception) {
            SafeLogger.w("NearbyTransport", "stop_advertising_failed: ${e.message}")
        }
    }

    override suspend fun startDiscovery(): Result<Unit> = runCatching {
        val options = DiscoveryOptions.Builder().setStrategy(STRATEGY).build()
        client.startDiscovery(
            SERVICE_ID,
            object : EndpointDiscoveryCallback() {
                override fun onEndpointFound(endpointId: String, info: DiscoveredEndpointInfo) {
                    SafeLogger.i("NearbyTransport", "endpoint_found", "endpoint=$endpointId, name=${info.endpointName}")
                    eventChannel.tryEmit(
                        TransportEvent.EndpointFound(
                            endpointId = endpointId,
                            endpointName = info.endpointName,
                            serviceId = info.serviceId
                        )
                    )
                }

                override fun onEndpointLost(endpointId: String) {
                    SafeLogger.i("NearbyTransport", "endpoint_lost", "endpoint=$endpointId")
                    eventChannel.tryEmit(TransportEvent.EndpointLost(endpointId))
                }
            },
            options
        ).await()
        SafeLogger.i("NearbyTransport", "discovery_started")
    }

    override suspend fun stopDiscovery() {
        try {
            client.stopDiscovery()
            SafeLogger.i("NearbyTransport", "discovery_stopped")
        } catch (e: Exception) {
            SafeLogger.w("NearbyTransport", "stop_discovery_failed: ${e.message}")
        }
    }

    override suspend fun requestConnection(localAlias: String, endpointId: String): Result<Unit> = runCatching {
        client.requestConnection(
            localAlias,
            endpointId,
            connectionLifecycleCallback
        ).await()
        SafeLogger.i("NearbyTransport", "conn_requested", "endpoint=$endpointId")
    }

    override suspend fun acceptConnection(endpointId: String): Result<Unit> = runCatching {
        client.acceptConnection(endpointId, payloadCallback).await()
        SafeLogger.i("NearbyTransport", "conn_accepted", "endpoint=$endpointId")
    }

    override suspend fun rejectConnection(endpointId: String): Result<Unit> = runCatching {
        client.rejectConnection(endpointId).await()
        SafeLogger.i("NearbyTransport", "conn_rejected", "endpoint=$endpointId")
    }

    override suspend fun disconnect(endpointId: String) {
        try {
            client.disconnectFromEndpoint(endpointId)
            SafeLogger.i("NearbyTransport", "disconnected", "endpoint=$endpointId")
        } catch (e: Exception) {
            SafeLogger.w("NearbyTransport", "disconnect_error: ${e.message}")
        }
    }

    override suspend fun stopAllEndpoints() {
        try {
            client.stopAllEndpoints()
            incomingFilePayloads.clear()
            SafeLogger.i("NearbyTransport", "stopped_all_endpoints")
        } catch (e: Exception) {
            SafeLogger.w("NearbyTransport", "stop_all_error: ${e.message}")
        }
    }

    override suspend fun sendBytes(endpointId: String, bytes: ByteArray): Result<Long> = runCatching {
        val payload = Payload.fromBytes(bytes)
        client.sendPayload(endpointId, payload).await()
        payload.id
    }

    override suspend fun sendFile(endpointId: String, file: File): Result<Long> = runCatching {
        val payload = Payload.fromFile(file)
        client.sendPayload(endpointId, payload).await()
        payload.id
    }
}
