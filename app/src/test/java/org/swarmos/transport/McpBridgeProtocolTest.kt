package org.swarmos.transport

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertTrue
import org.junit.Test

class McpBridgeProtocolTest {

    @Test
    fun testMcpInitializeListAndToolCall() = runBlocking {
        val server = McpComputeBridgeServer(authToken = "secret-pin") { toolName, args ->
            "Executed $toolName with args=$args"
        }

        // Unauthorized call rejected
        val unauth = server.processJsonRpcLine("""{"jsonrpc":"2.0","id":1,"method":"tools/list"}""")
        assertTrue(unauth.contains("-32001"))

        // Authorized initialize
        val initResp = server.processJsonRpcLine("""{"jsonrpc":"2.0","id":2,"method":"initialize","params":{"authToken":"secret-pin"}}""")
        assertTrue(initResp.contains("SwarmOS-MCP-Compute-Bridge"))

        // Authorized tools/list
        val listResp = server.processJsonRpcLine("""{"jsonrpc":"2.0","id":3,"method":"tools/list","params":{"authToken":"secret-pin"}}""")
        assertTrue(listResp.contains("swarm_rag_search"))

        // Authorized tools/call
        val callResp = server.processJsonRpcLine("""{"jsonrpc":"2.0","id":4,"method":"tools/call","params":{"authToken":"secret-pin","name":"swarm_status","arguments":{"verbose":true}}}""")
        assertTrue(callResp.contains("Executed swarm_status"))
    }
}
