package org.swarmos.transport

import android.content.Context
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import com.google.android.gms.nearby.connection.ConnectionsStatusCodes
import com.google.android.gms.nearby.connection.Payload
import com.google.android.gms.nearby.connection.PayloadTransferUpdate
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.swarmos.domain.model.SwarmRole
import org.swarmos.security.SafeLogger
import org.swarmos.security.SecureSessionCrypto
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.File
import java.io.FileOutputStream
import java.io.InputStream
import java.io.OutputStream
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicLong

/**
 * Protocol frame representation for TCP-based local network socket transport.
 */
data class NsdFrame(
    val type: Byte,
    val payloadId: Long,
    val data: ByteArray
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is NsdFrame) return false
        return type == other.type && payloadId == other.payloadId && data.contentEquals(other.data)
    }

    override fun hashCode(): Int {
        var result = type.toInt()
        result = 31 * result + payloadId.hashCode()
        result = 31 * result + data.contentHashCode()
        return result
    }

    companion object {
        const val MAGIC_BYTE_0: Byte = 0x53 // 'S'
        const val MAGIC_BYTE_1: Byte = 0x57 // 'W'

        const val TYPE_HANDSHAKE: Byte = 0x01
        const val TYPE_ACCEPT: Byte = 0x02
        const val TYPE_REJECT: Byte = 0x03
        const val TYPE_BYTES: Byte = 0x04
        const val TYPE_FILE: Byte = 0x05
        const val TYPE_DISCONNECT: Byte = 0x06
        const val TYPE_HANDSHAKE_ACK: Byte = 0x07

        const val MAX_FRAME_PAYLOAD_SIZE = 32 * 1024 * 1024 // 32MB safety ceiling
    }
}

/**
 * Framing codec for stream serialization and deserialization.
 */
object NsdFrameCodec {

    fun encode(frame: NsdFrame): ByteArray {
        val bos = ByteArrayOutputStream()
        val dos = DataOutputStream(bos)
        dos.writeByte(NsdFrame.MAGIC_BYTE_0.toInt())
        dos.writeByte(NsdFrame.MAGIC_BYTE_1.toInt())
        dos.writeByte(frame.type.toInt())
        dos.writeLong(frame.payloadId)
        dos.writeInt(frame.data.size)
        dos.write(frame.data)
        dos.flush()
        return bos.toByteArray()
    }

    fun writeFrame(frame: NsdFrame, outputStream: OutputStream) {
        val dos = DataOutputStream(outputStream)
        dos.writeByte(NsdFrame.MAGIC_BYTE_0.toInt())
        dos.writeByte(NsdFrame.MAGIC_BYTE_1.toInt())
        dos.writeByte(frame.type.toInt())
        dos.writeLong(frame.payloadId)
        dos.writeInt(frame.data.size)
        dos.write(frame.data)
        dos.flush()
    }

    fun readFrame(inputStream: InputStream): NsdFrame {
        val dis = DataInputStream(inputStream)
        val m0 = dis.readByte()
        val m1 = dis.readByte()
        require(m0 == NsdFrame.MAGIC_BYTE_0 && m1 == NsdFrame.MAGIC_BYTE_1) {
            "Invalid frame magic: [${m0.toInt()}, ${m1.toInt()}]"
        }
        val type = dis.readByte()
        val payloadId = dis.readLong()
        val size = dis.readInt()
        require(size in 0..NsdFrame.MAX_FRAME_PAYLOAD_SIZE) {
            "Frame size exceeds permitted limit: $size bytes"
        }
        val data = ByteArray(size)
        dis.readFully(data)
        return NsdFrame(type, payloadId, data)
    }
}

/**
 * Local Network Network Service Discovery (NSD / DNS-SD / mDNS) + Raw TCP Socket Transport.
 *
 * Implements [NearbyTransport] interface as an alternate, zero-cloud transport adapter for
 * local field Wi-Fi networks, routers, or Wi-Fi hotspots when Google Play Services Nearby
 * Connections is unavailable or when high-throughput raw TCP sockets are desired.
 */
class NsdSocketTransport(
    private val context: Context,
    private val preferredPort: Int = DEFAULT_PORT
) : NearbyTransport {

    companion object {
        const val SERVICE_TYPE = "_swarmos._tcp."
        const val DEFAULT_PORT = 8988
        private const val TAG = "NsdSocketTransport"
    }

    private val transportScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val eventChannel = MutableSharedFlow<TransportEvent>(extraBufferCapacity = 64)
    override val events: Flow<TransportEvent> = eventChannel.asSharedFlow()

    private val nsdManager: NsdManager? by lazy {
        context.getSystemService(Context.NSD_SERVICE) as? NsdManager
    }

    private var serverSocket: ServerSocket? = null
    private var serverJob: Job? = null
    private var registrationListener: NsdManager.RegistrationListener? = null
    private var discoveryListener: NsdManager.DiscoveryListener? = null

    private val activeConnections = ConcurrentHashMap<String, SocketConnection>()
    private val payloadIdGenerator = AtomicLong(1000)

    private class SocketConnection(
        val endpointId: String,
        val endpointName: String,
        val socket: Socket,
        val job: Job,
        val crypto: SecureSessionCrypto = SecureSessionCrypto()
    )

    private fun encodeHandshakePayload(alias: String, pubKeyBytes: ByteArray): ByteArray {
        val aliasBytes = alias.toByteArray(Charsets.UTF_8)
        val bos = ByteArrayOutputStream()
        val dos = DataOutputStream(bos)
        dos.writeShort(pubKeyBytes.size)
        dos.write(pubKeyBytes)
        dos.write(aliasBytes)
        dos.flush()
        return bos.toByteArray()
    }

    private fun decodeHandshakePayload(data: ByteArray): Pair<ByteArray, String> {
        val dis = DataInputStream(ByteArrayInputStream(data))
        val pubLen = dis.readUnsignedShort()
        val pubKey = ByteArray(pubLen)
        dis.readFully(pubKey)
        val remaining = ByteArray(dis.available())
        dis.readFully(remaining)
        return pubKey to remaining.toString(Charsets.UTF_8)
    }

    override suspend fun startAdvertising(localAlias: String, role: SwarmRole): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            stopAdvertising()

            val sSocket = try {
                ServerSocket(preferredPort)
            } catch (e: Exception) {
                SafeLogger.w(TAG, "Port $preferredPort busy, binding to ephemeral port")
                ServerSocket(0)
            }
            serverSocket = sSocket
            val boundPort = sSocket.localPort

            // Start accepting incoming peer sockets
            serverJob = transportScope.launch {
                acceptClientsLoop(sSocket, localAlias)
            }

            // Register NSD service
            val serviceInfo = NsdServiceInfo().apply {
                serviceName = "NodeMeld-${localAlias.take(16)}"
                serviceType = SERVICE_TYPE
                port = boundPort
            }

            val regListener = object : NsdManager.RegistrationListener {
                override fun onServiceRegistered(serviceInfo: NsdServiceInfo) {
                    SafeLogger.i(TAG, "nsd_registered: ${serviceInfo.serviceName} on port $boundPort")
                }

                override fun onRegistrationFailed(serviceInfo: NsdServiceInfo, errorCode: Int) {
                    SafeLogger.e(TAG, "nsd_registration_failed: code=$errorCode")
                }

                override fun onServiceUnregistered(serviceInfo: NsdServiceInfo) {
                    SafeLogger.i(TAG, "nsd_unregistered")
                }

                override fun onUnregistrationFailed(serviceInfo: NsdServiceInfo, errorCode: Int) {
                    SafeLogger.w(TAG, "nsd_unregistration_failed: code=$errorCode")
                }
            }

            registrationListener = regListener
            nsdManager?.registerService(serviceInfo, NsdManager.PROTOCOL_DNS_SD, regListener)
            SafeLogger.i(TAG, "startAdvertising successful on port $boundPort")
            Result.success(Unit)
        } catch (e: Exception) {
            SafeLogger.e(TAG, "startAdvertising error: ${e.message}")
            Result.failure(e)
        }
    }

    override suspend fun stopAdvertising(): Unit = withContext(Dispatchers.IO) {
        try {
            registrationListener?.let {
                try {
                    nsdManager?.unregisterService(it)
                } catch (e: Exception) {
                    SafeLogger.w(TAG, "unregisterService error: ${e.message}")
                }
            }
            registrationListener = null

            serverJob?.cancel()
            serverJob = null

            serverSocket?.close()
            serverSocket = null
            SafeLogger.i(TAG, "advertising stopped")
        } catch (e: Exception) {
            SafeLogger.w(TAG, "stopAdvertising error: ${e.message}")
        }
    }

    override suspend fun startDiscovery(): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            stopDiscovery()

            val discListener = object : NsdManager.DiscoveryListener {
                override fun onStartDiscoveryFailed(serviceType: String, errorCode: Int) {
                    SafeLogger.e(TAG, "onStartDiscoveryFailed: code=$errorCode")
                }

                override fun onStopDiscoveryFailed(serviceType: String, errorCode: Int) {
                    SafeLogger.w(TAG, "onStopDiscoveryFailed: code=$errorCode")
                }

                override fun onDiscoveryStarted(serviceType: String) {
                    SafeLogger.i(TAG, "discovery_started for $serviceType")
                }

                override fun onDiscoveryStopped(serviceType: String) {
                    SafeLogger.i(TAG, "discovery_stopped")
                }

                override fun onServiceFound(serviceInfo: NsdServiceInfo) {
                    SafeLogger.i(TAG, "nsd_service_found: ${serviceInfo.serviceName}")
                    resolveService(serviceInfo)
                }

                override fun onServiceLost(serviceInfo: NsdServiceInfo) {
                    SafeLogger.i(TAG, "nsd_service_lost: ${serviceInfo.serviceName}")
                    val endpointId = serviceInfo.serviceName
                    eventChannel.tryEmit(TransportEvent.EndpointLost(endpointId))
                }
            }

            discoveryListener = discListener
            nsdManager?.discoverServices(SERVICE_TYPE, NsdManager.PROTOCOL_DNS_SD, discListener)
            SafeLogger.i(TAG, "startDiscovery initiated")
            Result.success(Unit)
        } catch (e: Exception) {
            SafeLogger.e(TAG, "startDiscovery error: ${e.message}")
            Result.failure(e)
        }
    }

    override suspend fun stopDiscovery(): Unit = withContext(Dispatchers.IO) {
        try {
            discoveryListener?.let {
                try {
                    nsdManager?.stopServiceDiscovery(it)
                } catch (e: Exception) {
                    SafeLogger.w(TAG, "stopServiceDiscovery error: ${e.message}")
                }
            }
            discoveryListener = null
            SafeLogger.i(TAG, "discovery stopped")
        } catch (e: Exception) {
            SafeLogger.w(TAG, "stopDiscovery error: ${e.message}")
        }
    }

    @Suppress("DEPRECATION")
    private fun resolveService(serviceInfo: NsdServiceInfo) {
        try {
            nsdManager?.resolveService(serviceInfo, object : NsdManager.ResolveListener {
                override fun onResolveFailed(serviceInfo: NsdServiceInfo, errorCode: Int) {
                    SafeLogger.w(TAG, "resolve_failed: ${serviceInfo.serviceName}, code=$errorCode")
                }

                override fun onServiceResolved(resolvedInfo: NsdServiceInfo) {
                    val host = resolvedInfo.host?.hostAddress ?: return
                    val port = resolvedInfo.port
                    val endpointId = "$host:$port"
                    val endpointName = resolvedInfo.serviceName

                    SafeLogger.i(TAG, "resolved: $endpointName -> $endpointId")
                    eventChannel.tryEmit(
                        TransportEvent.EndpointFound(
                            endpointId = endpointId,
                            endpointName = endpointName,
                            serviceId = SERVICE_TYPE
                        )
                    )
                }
            })
        } catch (e: Exception) {
            SafeLogger.w(TAG, "resolveService trigger error: ${e.message}")
        }
    }

    override suspend fun requestConnection(localAlias: String, endpointId: String): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            val parts = endpointId.split(":")
            require(parts.size == 2) { "Invalid endpointId format for NSD socket: $endpointId" }
            val host = parts[0]
            val port = parts[1].toInt()

            val socket = Socket(InetAddress.getByName(host), port)
            socket.tcpNoDelay = true

            val crypto = SecureSessionCrypto()
            val handshakeBytes = encodeHandshakePayload(localAlias, crypto.getLocalPublicKeyBytes())
            val handshakeFrame = NsdFrame(NsdFrame.TYPE_HANDSHAKE, 0L, handshakeBytes)
            NsdFrameCodec.writeFrame(handshakeFrame, socket.getOutputStream())

            val connJob = transportScope.launch {
                handleConnectionStream(socket, endpointId, localAlias, isIncoming = false)
            }

            activeConnections[endpointId] = SocketConnection(endpointId, localAlias, socket, connJob, crypto)
            Result.success(Unit)
        } catch (e: Exception) {
            SafeLogger.e(TAG, "requestConnection failed to $endpointId: ${e.message}")
            Result.failure(e)
        }
    }

    override suspend fun acceptConnection(endpointId: String): Result<Unit> = withContext(Dispatchers.IO) {
        val conn = activeConnections[endpointId]
            ?: return@withContext Result.failure(IllegalStateException("No socket for endpoint $endpointId"))

        try {
            val acceptFrame = NsdFrame(NsdFrame.TYPE_ACCEPT, 0L, byteArrayOf(1))
            NsdFrameCodec.writeFrame(acceptFrame, conn.socket.getOutputStream())

            eventChannel.tryEmit(
                TransportEvent.ConnectionResult(
                    endpointId = endpointId,
                    statusCode = ConnectionsStatusCodes.STATUS_OK
                )
            )
            Result.success(Unit)
        } catch (e: Exception) {
            SafeLogger.e(TAG, "acceptConnection failed: ${e.message}")
            Result.failure(e)
        }
    }

    override suspend fun rejectConnection(endpointId: String): Result<Unit> = withContext(Dispatchers.IO) {
        val conn = activeConnections.remove(endpointId)
        if (conn != null) {
            try {
                val rejectFrame = NsdFrame(NsdFrame.TYPE_REJECT, 0L, byteArrayOf(0))
                NsdFrameCodec.writeFrame(rejectFrame, conn.socket.getOutputStream())
                conn.socket.close()
                conn.job.cancel()
            } catch (ignored: Exception) {}
        }
        Result.success(Unit)
    }

    override suspend fun disconnect(endpointId: String) = withContext(Dispatchers.IO) {
        val conn = activeConnections.remove(endpointId)
        if (conn != null) {
            try {
                val discFrame = NsdFrame(NsdFrame.TYPE_DISCONNECT, 0L, ByteArray(0))
                NsdFrameCodec.writeFrame(discFrame, conn.socket.getOutputStream())
            } catch (ignored: Exception) {}
            try {
                conn.socket.close()
                conn.job.cancel()
            } catch (ignored: Exception) {}
            eventChannel.tryEmit(TransportEvent.Disconnected(endpointId))
        }
    }

    override suspend fun stopAllEndpoints(): Unit = withContext(Dispatchers.IO) {
        stopAdvertising()
        stopDiscovery()
        activeConnections.keys.toList().forEach { endpointId ->
            disconnect(endpointId)
        }
        activeConnections.clear()
    }

    override suspend fun sendBytes(endpointId: String, bytes: ByteArray): Result<Long> = withContext(Dispatchers.IO) {
        val conn = activeConnections[endpointId]
            ?: return@withContext Result.failure(IllegalStateException("Endpoint $endpointId not connected"))

        try {
            val payloadId = payloadIdGenerator.incrementAndGet()
            val wireBytes = if (conn.crypto.isEstablished()) conn.crypto.encrypt(bytes) else bytes
            val frame = NsdFrame(NsdFrame.TYPE_BYTES, payloadId, wireBytes)
            NsdFrameCodec.writeFrame(frame, conn.socket.getOutputStream())

            eventChannel.tryEmit(
                TransportEvent.PayloadTransferStatus(
                    endpointId = endpointId,
                    payloadId = payloadId,
                    status = PayloadTransferUpdate.Status.SUCCESS,
                    bytesTransferred = bytes.size.toLong(),
                    totalBytes = bytes.size.toLong()
                )
            )

            Result.success(payloadId)
        } catch (e: Exception) {
            SafeLogger.e(TAG, "sendBytes failed to $endpointId: ${e.message}")
            Result.failure(e)
        }
    }

    override suspend fun sendFile(endpointId: String, file: File): Result<Long> = withContext(Dispatchers.IO) {
        val conn = activeConnections[endpointId]
            ?: return@withContext Result.failure(IllegalStateException("Endpoint $endpointId not connected"))

        try {
            val payloadId = payloadIdGenerator.incrementAndGet()
            val fileBytes = file.readBytes()
            val wireBytes = if (conn.crypto.isEstablished()) conn.crypto.encrypt(fileBytes) else fileBytes
            val frame = NsdFrame(NsdFrame.TYPE_FILE, payloadId, wireBytes)
            NsdFrameCodec.writeFrame(frame, conn.socket.getOutputStream())

            eventChannel.tryEmit(
                TransportEvent.PayloadTransferStatus(
                    endpointId = endpointId,
                    payloadId = payloadId,
                    status = PayloadTransferUpdate.Status.SUCCESS,
                    bytesTransferred = fileBytes.size.toLong(),
                    totalBytes = fileBytes.size.toLong()
                )
            )

            Result.success(payloadId)
        } catch (e: Exception) {
            SafeLogger.e(TAG, "sendFile failed to $endpointId: ${e.message}")
            Result.failure(e)
        }
    }

    private suspend fun acceptClientsLoop(serverSocket: ServerSocket, localAlias: String) {
        while (transportScope.isActive && !serverSocket.isClosed) {
            try {
                val clientSocket = serverSocket.accept()
                clientSocket.tcpNoDelay = true
                val endpointId = "${clientSocket.inetAddress.hostAddress}:${clientSocket.port}"

                val job = transportScope.launch {
                    handleConnectionStream(clientSocket, endpointId, localAlias, isIncoming = true)
                }
                activeConnections[endpointId] = SocketConnection(endpointId, "RemotePeer", clientSocket, job)
            } catch (e: Exception) {
                if (serverSocket.isClosed) break
                SafeLogger.w(TAG, "acceptClientsLoop error: ${e.message}")
            }
        }
    }

    private suspend fun handleConnectionStream(
        socket: Socket,
        endpointId: String,
        localAlias: String,
        isIncoming: Boolean
    ) {
        try {
            val inputStream = socket.getInputStream()
            while (transportScope.isActive && !socket.isClosed) {
                val frame = try {
                    NsdFrameCodec.readFrame(inputStream)
                } catch (e: Exception) {
                    break
                }

                when (frame.type) {
                    NsdFrame.TYPE_HANDSHAKE -> {
                        val (peerPubKey, remoteName) = decodeHandshakePayload(frame.data)
                        val conn = activeConnections[endpointId]
                        val sasDigits = if (conn != null) {
                            val sas = conn.crypto.establishSession(peerPubKey)
                            val ackPayload = encodeHandshakePayload(localAlias, conn.crypto.getLocalPublicKeyBytes())
                            NsdFrameCodec.writeFrame(NsdFrame(NsdFrame.TYPE_HANDSHAKE_ACK, 0L, ackPayload), socket.getOutputStream())
                            sas
                        } else {
                            String.format("%06d", Math.abs(endpointId.hashCode() % 1_000_000))
                        }
                        eventChannel.tryEmit(
                            TransportEvent.ConnectionInitiated(
                                endpointId = endpointId,
                                endpointName = remoteName,
                                authDigits = sasDigits,
                                isIncomingConnection = isIncoming
                            )
                        )
                    }
                    NsdFrame.TYPE_HANDSHAKE_ACK -> {
                        val (peerPubKey, remoteName) = decodeHandshakePayload(frame.data)
                        val conn = activeConnections[endpointId]
                        val sasDigits = conn?.crypto?.establishSession(peerPubKey)
                            ?: String.format("%06d", Math.abs(endpointId.hashCode() % 1_000_000))
                        eventChannel.tryEmit(
                            TransportEvent.ConnectionInitiated(
                                endpointId = endpointId,
                                endpointName = remoteName,
                                authDigits = sasDigits,
                                isIncomingConnection = isIncoming
                            )
                        )
                    }
                    NsdFrame.TYPE_ACCEPT -> {
                        eventChannel.tryEmit(
                            TransportEvent.ConnectionResult(
                                endpointId = endpointId,
                                statusCode = ConnectionsStatusCodes.STATUS_OK
                            )
                        )
                    }
                    NsdFrame.TYPE_REJECT -> {
                        eventChannel.tryEmit(
                            TransportEvent.ConnectionResult(
                                endpointId = endpointId,
                                statusCode = ConnectionsStatusCodes.STATUS_CONNECTION_REJECTED
                            )
                        )
                        break
                    }
                    NsdFrame.TYPE_BYTES -> {
                        val conn = activeConnections[endpointId]
                        val plainBytes = if (conn?.crypto?.isEstablished() == true) {
                            conn.crypto.decrypt(frame.data)
                        } else {
                            frame.data
                        }
                        eventChannel.tryEmit(
                            TransportEvent.PayloadReceived(
                                endpointId = endpointId,
                                payloadId = frame.payloadId,
                                type = Payload.Type.BYTES,
                                bytes = plainBytes,
                                file = null
                            )
                        )
                    }
                    NsdFrame.TYPE_FILE -> {
                        val conn = activeConnections[endpointId]
                        val plainBytes = if (conn?.crypto?.isEstablished() == true) {
                            conn.crypto.decrypt(frame.data)
                        } else {
                            frame.data
                        }
                        val tempFile = File(context.cacheDir, "nsd_file_${frame.payloadId}.tmp")
                        FileOutputStream(tempFile).use { it.write(plainBytes) }
                        eventChannel.tryEmit(
                            TransportEvent.PayloadReceived(
                                endpointId = endpointId,
                                payloadId = frame.payloadId,
                                type = Payload.Type.FILE,
                                bytes = null,
                                file = tempFile
                            )
                        )
                    }
                    NsdFrame.TYPE_DISCONNECT -> {
                        break
                    }
                }
            }
        } catch (e: Exception) {
            SafeLogger.w(TAG, "handleConnectionStream ended: ${e.message}")
        } finally {
            try {
                socket.close()
            } catch (ignored: Exception) {}
            activeConnections.remove(endpointId)
            eventChannel.tryEmit(TransportEvent.Disconnected(endpointId))
        }
    }
}
