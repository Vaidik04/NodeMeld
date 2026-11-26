package org.swarmos.transport

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.swarmos.security.SafeLogger
import java.io.BufferedReader
import java.io.BufferedWriter
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket

@Serializable
data class McpToolSpec(
    val name: String,
    val description: String
)

/**
 * Embedded Desktop-to-Phone Model Context Protocol (MCP) JSON-RPC 2.0 Compute Bridge Server.
 * Listens on localhost:8990 (reachable via `adb forward tcp:8990 tcp:8990`) or local Wi-Fi,
 * allowing desktop IDEs and local AI agents to inspect cluster status, run Swarm RAG queries,
 * and offload OCR/DAG workloads onto the connected Android phone swarm.
 */
class McpComputeBridgeServer(
    private val port: Int = DEFAULT_MCP_PORT,
    private val authToken: String = "",
    private val toolHandler: suspend (toolName: String, args: JsonObject) -> String
) {
    companion object {
        const val DEFAULT_MCP_PORT = 8990
        private const val TAG = "McpComputeBridge"

        val REGISTERED_TOOLS = listOf(
            McpToolSpec("swarm_status", "Returns connected peer count, thermal health, and active task queue metrics."),
            McpToolSpec("swarm_rag_search", "Executes private hybrid vector + BM25 search across the phone swarm."),
            McpToolSpec("swarm_submit_ocr", "Submits a Base64/local document path into the distributed OCR queue."),
            McpToolSpec("swarm_run_workflow", "Triggers a validated multi-stage SwarmOS DAG workflow.")
        )
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val json = Json { ignoreUnknownKeys = true }
    private var serverSocket: ServerSocket? = null
    private var acceptJob: Job? = null

    fun start(bindLoopbackOnly: Boolean = true) {
        stop()
        acceptJob = scope.launch {
            try {
                val bindAddr = if (bindLoopbackOnly) InetAddress.getLoopbackAddress() else InetAddress.getByName("0.0.0.0")
                val sSocket = ServerSocket(port, 8, bindAddr)
                serverSocket = sSocket
                SafeLogger.i(TAG, "mcp_bridge_started port=$port loopback=$bindLoopbackOnly")

                while (isActive && !sSocket.isClosed) {
                    val client = sSocket.accept()
                    launch { handleClient(client) }
                }
            } catch (e: Exception) {
                SafeLogger.w(TAG, "mcp_bridge_stopped: ${e.message}")
            }
        }
    }

    fun stop() {
        acceptJob?.cancel()
        acceptJob = null
        try {
            serverSocket?.close()
        } catch (_: Exception) {
        }
        serverSocket = null
    }

    private suspend fun handleClient(socket: Socket) {
        socket.use { sock ->
            val reader = BufferedReader(InputStreamReader(sock.getInputStream(), Charsets.UTF_8))
            val writer = BufferedWriter(OutputStreamWriter(sock.getOutputStream(), Charsets.UTF_8))
            while (true) {
                val line = reader.readLine() ?: break
                if (line.isBlank()) continue
                val response = processJsonRpcLine(line)
                writer.write(response)
                writer.write("\n")
                writer.flush()
            }
        }
    }

    /**
     * Pure JSON-RPC 2.0 MCP request dispatcher (also directly unit-testable without sockets).
     */
    suspend fun processJsonRpcLine(rawJson: String): String {
        var reqId: JsonElement = JsonNull
        return try {
            val root = json.parseToJsonElement(rawJson).jsonObject
            reqId = root["id"] ?: JsonNull
            val method = root["method"]?.jsonPrimitive?.content ?: ""
            val params = root["params"] as? JsonObject ?: JsonObject(emptyMap())

            if (authToken.isNotEmpty()) {
                val provided = params["authToken"]?.jsonPrimitive?.content
                if (provided != authToken) {
                    return errorResponse(reqId, -32001, "Unauthorized MCP bridge token")
                }
            }

            when (method) {
                "initialize" -> successResponse(reqId, buildJsonObject {
                    put("protocolVersion", JsonPrimitive("2025-03-26"))
                    put("serverInfo", buildJsonObject {
                        put("name", JsonPrimitive("SwarmOS-MCP-Compute-Bridge"))
                        put("version", JsonPrimitive("1.0.0"))
                    })
                })
                "tools/list" -> successResponse(reqId, buildJsonObject {
                    put("tools", buildJsonArray {
                        for (tool in REGISTERED_TOOLS) {
                            add(buildJsonObject {
                                put("name", JsonPrimitive(tool.name))
                                put("description", JsonPrimitive(tool.description))
                            })
                        }
                    })
                })
                "tools/call" -> {
                    val toolName = params["name"]?.jsonPrimitive?.content
                        ?: return errorResponse(reqId, -32602, "Missing tool name")
                    val args = params["arguments"] as? JsonObject ?: JsonObject(emptyMap())
                    val output = toolHandler(toolName, args)
                    successResponse(reqId, buildJsonObject {
                        put("content", buildJsonArray {
                            add(buildJsonObject {
                                put("type", JsonPrimitive("text"))
                                put("text", JsonPrimitive(output))
                            })
                        })
                    })
                }
                else -> errorResponse(reqId, -32601, "Method not found: $method")
            }
        } catch (e: Exception) {
            errorResponse(reqId, -32700, "JSON-RPC parse/execution error: ${e.message}")
        }
    }

    private fun successResponse(id: JsonElement, result: JsonObject): String {
        val resp = buildJsonObject {
            put("jsonrpc", JsonPrimitive("2.0"))
            put("id", id)
            put("result", result)
        }
        return json.encodeToString(JsonObject.serializer(), resp)
    }

    private fun errorResponse(id: JsonElement, code: Int, message: String): String {
        val resp = buildJsonObject {
            put("jsonrpc", JsonPrimitive("2.0"))
            put("id", id)
            put("error", buildJsonObject {
                put("code", JsonPrimitive(code))
                put("message", JsonPrimitive(message))
            })
        }
        return json.encodeToString(JsonObject.serializer(), resp)
    }
}
