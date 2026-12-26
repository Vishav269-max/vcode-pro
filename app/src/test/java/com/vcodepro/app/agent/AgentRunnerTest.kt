package com.vcodepro.app.agent

import com.vcodepro.app.data.ApprovalDecision
import com.vcodepro.app.data.ChatMessage
import com.vcodepro.app.data.ChatMode
import com.vcodepro.app.data.ChatSession
import com.vcodepro.app.data.MessageStatus
import com.vcodepro.app.data.Protocol
import com.vcodepro.app.data.ProviderConfig
import com.vcodepro.app.data.Skill
import com.vcodepro.app.data.ToolCall
import com.vcodepro.app.data.ToolStatus
import com.vcodepro.app.data.UndoEntry
import com.sun.net.httpserver.HttpServer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.File
import java.net.InetSocketAddress
import java.nio.file.Files
import java.util.concurrent.CopyOnWriteArrayList

class AgentRunnerTest {

    private class FakeHost(
        var autoApprove: Boolean = true,
        var decision: ApprovalDecision = ApprovalDecision.ALLOW_ONCE,
    ) : AgentHost {
        val calls = CopyOnWriteArrayList<ToolCall>()
        val undoEntries = CopyOnWriteArrayList<UndoEntry>()
        val text = StringBuilder()
        @Volatile var finalStatus: MessageStatus? = null
        @Volatile var errorText: String? = null
        var approvalRequests = 0

        override fun autoApproved(toolName: String): Boolean = autoApprove

        override suspend fun requestApproval(sessionId: String, messageId: String, call: ToolCall): ApprovalDecision {
            approvalRequests++
            return decision
        }

        override fun addToolCall(sessionId: String, messageId: String, call: ToolCall) {
            calls += call
        }

        override fun setToolCallState(sessionId: String, messageId: String, toolCallId: String, status: ToolStatus, output: String?) {
            val index = calls.indexOfFirst { it.id == toolCallId }
            if (index >= 0) calls[index] = calls[index].copy(status = status, output = output ?: calls[index].output)
        }

        override fun completeToolCall(sessionId: String, messageId: String, toolCallId: String, outcome: ToolOutcome) {
            val index = calls.indexOfFirst { it.id == toolCallId }
            if (index >= 0) {
                calls[index] = calls[index].copy(
                    status = if (outcome.ok) ToolStatus.COMPLETED else ToolStatus.FAILED,
                    output = outcome.output,
                    undoable = outcome.undoEntry != null,
                )
            }
            outcome.undoEntry?.let { undoEntries += it }
        }

        override fun appendAssistantText(sessionId: String, messageId: String, text: String) {
            if (this.text.isNotEmpty()) this.text.append("\n\n")
            this.text.append(text)
        }

        override fun finishAssistant(sessionId: String, messageId: String, status: MessageStatus, errorText: String?) {
            finalStatus = status
            this.errorText = errorText
        }
    }

    private lateinit var root: File

    @Before
    fun setUp() {
        root = Files.createTempDirectory("vc-agent-test").toFile()
    }

    @After
    fun tearDown() {
        root.deleteRecursively()
    }

    private fun offlineProvider() = ProviderConfig(
        id = "offline",
        name = "Vcode Local Demo",
        protocol = Protocol.OFFLINE,
        baseUrl = "",
        model = "offline-demo",
        apiKey = "",
        requiresKey = false,
        builtIn = true,
    )

    private fun session(mode: ChatMode = ChatMode.BUILD) = ChatSession(
        id = "chat-1",
        title = "Test chat",
        workspaceId = "ws-1",
        workspaceName = "Starter project",
        mode = mode,
        providerId = "offline",
        providerName = "Vcode Local Demo",
        model = "offline-demo",
        createdAt = 1L,
        updatedAt = 1L,
    )

    private fun localProvider(port: Int) = ProviderConfig(
        id = "mock",
        name = "Mock provider",
        protocol = Protocol.OPENAI,
        baseUrl = "http://127.0.0.1:$port/v1",
        model = "mock-model",
        apiKey = "test-key-123456",
        requiresKey = true,
        builtIn = false,
    )

    @Test
    fun offlineBuildWritesFilesAndRecordsUndoEntries() = runBlocking {
        val host = FakeHost(autoApprove = true)
        val runner = AgentRunner(host)
        runner.run(
            session = session(ChatMode.BUILD),
            messageId = "msg-1",
            prompt = "Build a weather dashboard",
            provider = offlineProvider(),
            workspaceRoot = root,
            skills = emptyList(),
            priorMessages = emptyList(),
        )
        assertEquals(MessageStatus.COMPLETE, host.finalStatus)
        assertEquals(2, host.calls.size)
        assertTrue(host.calls.all { it.status == ToolStatus.COMPLETED && it.undoable })
        assertEquals(listOf("index.html", "README.md"), host.calls.map { it.detail })
        assertEquals(2, host.undoEntries.size)
        assertEquals(0, host.approvalRequests)
        assertTrue(File(root, "index.html").readText().contains("Skyline"))
        assertTrue(File(root, "README.md").readText().contains("Vcode Pro offline demo"))
        assertTrue(host.text.toString().startsWith("Offline demo: built a sample weather dashboard"))

        // Undo both entries newest-first and confirm the created files are removed.
        host.undoEntries.reversed().forEach { entry ->
            val outcome = ToolRunner.applyUndo(root, entry)
            assertTrue(outcome.output, outcome.ok)
        }
        assertFalse(File(root, "index.html").exists())
        assertFalse(File(root, "README.md").exists())
    }

    @Test
    fun offlinePlanModeMakesNoChangesAndNoToolCalls() = runBlocking {
        val host = FakeHost(autoApprove = true)
        val runner = AgentRunner(host)
        runner.run(
            session = session(ChatMode.PLAN),
            messageId = "msg-1",
            prompt = "Build a weather dashboard",
            provider = offlineProvider(),
            workspaceRoot = root,
            skills = emptyList(),
            priorMessages = emptyList(),
        )
        assertEquals(MessageStatus.COMPLETE, host.finalStatus)
        assertTrue(host.calls.isEmpty())
        assertEquals(0, host.undoEntries.size)
        assertTrue(host.text.toString().startsWith("Offline demo plan (read-only"))
        assertFalse(File(root, "index.html").exists())
        assertFalse(File(root, "README.md").exists())
    }

    @Test
    fun deniedWriteIsReportedNotExecuted() = runBlocking {
        val host = FakeHost(autoApprove = false, decision = ApprovalDecision.DENY)
        val runner = AgentRunner(host)
        runner.run(
            session = session(ChatMode.BUILD),
            messageId = "msg-1",
            prompt = "Make a to-do app",
            provider = offlineProvider(),
            workspaceRoot = root,
            skills = emptyList(),
            priorMessages = emptyList(),
        )
        assertEquals(MessageStatus.COMPLETE, host.finalStatus)
        assertEquals(2, host.calls.size)
        assertTrue(host.calls.all { it.status == ToolStatus.DENIED && !it.undoable })
        assertEquals(2, host.approvalRequests)
        assertTrue(host.calls[0].output.contains("Denied by you. Nothing was changed."))
        assertFalse(File(root, "index.html").exists())
        assertTrue(host.text.toString().contains("some steps did not complete"))
        assertTrue(host.text.toString().contains("Denied by you. Nothing was changed."))
    }

    @Test
    fun offlineApprovalRequiredThenAllowedWritesFile() = runBlocking {
        val host = FakeHost(autoApprove = false, decision = ApprovalDecision.ALLOW_ONCE)
        val runner = AgentRunner(host)
        runner.run(
            session = session(ChatMode.BUILD),
            messageId = "msg-1",
            prompt = "list files",
            provider = offlineProvider(),
            workspaceRoot = root,
            skills = emptyList(),
            priorMessages = emptyList(),
        )
        // Listing is read-only, so it never needs approval.
        assertEquals(0, host.approvalRequests)
        assertEquals(ToolStatus.COMPLETED, host.calls.single().status)
        assertTrue(host.calls.single().output.contains("Workspace is empty."))

        File(root, "a.txt").writeText("hello")
        val buildHost = FakeHost(autoApprove = false, decision = ApprovalDecision.ALLOW_ONCE)
        AgentRunner(buildHost).run(
            session = session(ChatMode.BUILD),
            messageId = "msg-2",
            prompt = "list files",
            provider = offlineProvider(),
            workspaceRoot = root,
            skills = emptyList(),
            priorMessages = emptyList(),
        )
        assertTrue(buildHost.calls.single().output.contains("a.txt (5 B)"))

        val commandHost = FakeHost(autoApprove = false, decision = ApprovalDecision.ALLOW_ONCE)
        AgentRunner(commandHost).run(
            session = session(ChatMode.BUILD),
            messageId = "msg-3",
            prompt = "run ls -la",
            provider = offlineProvider(),
            workspaceRoot = root,
            skills = emptyList(),
            priorMessages = emptyList(),
        )
        assertEquals(1, commandHost.approvalRequests)
        assertEquals(ToolStatus.COMPLETED, commandHost.calls.single().status)
        assertTrue(commandHost.calls.single().output.contains("a.txt"))
    }

    @Test
    fun goAheadAfterAnOfflinePlanBuildsThePlannedStarter() = runBlocking {
        val prior = listOf(
            ChatMessage("u1", "user", text = "Build a weather dashboard", createdAt = 1L),
            ChatMessage(
                "a1",
                "assistant",
                text = "Offline demo plan (read-only — no files were changed):\n\n1. Create `index.html`...",
                createdAt = 2L,
            ),
        )
        val host = FakeHost(autoApprove = true)
        AgentRunner(host).run(
            session = session(ChatMode.BUILD),
            messageId = "msg-1",
            prompt = "go ahead",
            provider = offlineProvider(),
            workspaceRoot = root,
            skills = emptyList(),
            priorMessages = prior,
        )
        assertEquals(2, host.calls.size)
        assertTrue(File(root, "index.html").exists())
        assertTrue(host.text.toString().startsWith("Offline demo: building the starter you planned earlier."))
    }

    /** Starts a tiny OpenAI-compatible mock that answers each request from [replies] in order. */
    private fun mockProvider(replies: List<Pair<Int, String>>, onRequest: (JSONObject) -> Unit = {}): Pair<HttpServer, Int> {
        var index = 0
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        server.createContext("/") { exchange ->
            val body = exchange.requestBody.readBytes().toString(Charsets.UTF_8)
            onRequest(JSONObject(body))
            synchronized(this) {
                val reply = replies.getOrElse(index) { replies.last() }
                index++
                val bytes = reply.second.toByteArray(Charsets.UTF_8)
                exchange.responseHeaders.add("Content-Type", "application/json")
                exchange.sendResponseHeaders(reply.first, bytes.size.toLong())
                exchange.responseBody.use { it.write(bytes) }
            }
        }
        server.start()
        return server to server.address.port
    }

    private fun openAiToolTurn(name: String, argsJson: String): String {
        val args = JSONObject(argsJson)
        val escapedArgs = JSONObject.quote(args.toString())
        return """{"choices":[{"message":{"role":"assistant","content":null,"tool_calls":[{"id":"call_1","type":"function","function":{"name":"$name","arguments":$escapedArgs}}]}}]}"""
    }

    private fun openAiTextTurn(text: String): String =
        """{"choices":[{"message":{"role":"assistant","content":${JSONObject.quote(text)}}}]}"""

    @Test
    fun providerLoopAsksForApprovalThenWritesAndSendsToolResultBack() = runBlocking {
        val requests = ArrayList<JSONObject>()
        val (server, port) = mockProvider(
            listOf(
                200 to openAiToolTurn("write_file", """{"path":"note.txt","content":"hello from the model"}"""),
                200 to openAiTextTurn("All done."),
            ),
            onRequest = { requests += it },
        )
        try {
            val host = FakeHost(autoApprove = false, decision = ApprovalDecision.ALLOW_ONCE)
            AgentRunner(host).run(
                session = session(ChatMode.BUILD),
                messageId = "msg-1",
                prompt = "create note.txt",
                provider = localProvider(port),
                workspaceRoot = root,
                skills = listOf(Skill("s1", "House style", "Always keep files short.", 1L)),
                priorMessages = emptyList(),
            )
            assertEquals(MessageStatus.COMPLETE, host.finalStatus)
            assertEquals(1, host.approvalRequests)
            val call = host.calls.single()
            assertEquals(ToolStatus.COMPLETED, call.status)
            assertTrue(call.undoable)
            assertEquals("write_file", call.name)
            assertEquals("note.txt", File(root, "note.txt").let { ToolRunner.relativePath(root, it) })
            assertEquals("hello from the model", File(root, "note.txt").readText())
            assertEquals(1, host.undoEntries.size)
            assertTrue(host.text.toString().contains("All done."))

            assertEquals(2, requests.size)
            val first = requests[0]
            val system = first.getJSONArray("messages").getJSONObject(0).getString("content")
            assertTrue(system.contains("Current mode: BUILD"))
            assertTrue(system.contains("House style"))
            assertTrue(system.contains("Always keep files short."))
            assertEquals("create note.txt", first.getJSONArray("messages").getJSONObject(1).getString("content"))

            val second = requests[1]
            val messages = second.getJSONArray("messages")
            val roles = (0 until messages.length()).map { messages.getJSONObject(it).getString("role") }
            assertEquals(listOf("system", "user", "assistant", "tool"), roles)
            assertEquals("call_1", messages.getJSONObject(3).getString("tool_call_id"))
            assertTrue(messages.getJSONObject(3).getString("content").contains("Created note.txt"))
        } finally {
            server.stop(0)
        }
    }

    @Test
    fun providerLoopReturnsDenialToModelWithoutWriting() = runBlocking {
        val requests = ArrayList<JSONObject>()
        val (server, port) = mockProvider(
            listOf(
                200 to openAiToolTurn("write_file", """{"path":"blocked.txt","content":"nope"}"""),
                200 to openAiTextTurn("Understood, I did not write it."),
            ),
            onRequest = { requests += it },
        )
        try {
            val host = FakeHost(autoApprove = false, decision = ApprovalDecision.DENY)
            AgentRunner(host).run(
                session = session(ChatMode.BUILD),
                messageId = "msg-1",
                prompt = "write blocked.txt",
                provider = localProvider(port),
                workspaceRoot = root,
                skills = emptyList(),
                priorMessages = emptyList(),
            )
            assertEquals(MessageStatus.COMPLETE, host.finalStatus)
            assertEquals(1, host.approvalRequests)
            assertEquals(ToolStatus.DENIED, host.calls.single().status)
            assertFalse(File(root, "blocked.txt").exists())
            assertTrue(host.undoEntries.isEmpty())
            val toolMessage = requests[1].getJSONArray("messages").getJSONObject(3)
            assertEquals("Denied by you. Nothing was changed.", toolMessage.getString("content"))
            assertTrue(host.text.toString().contains("Understood, I did not write it."))
        } finally {
            server.stop(0)
        }
    }

    @Test
    fun providerLoopBlocksWritesInPlanModeWithoutAsking() = runBlocking {
        val requests = ArrayList<JSONObject>()
        val (server, port) = mockProvider(
            listOf(
                200 to openAiToolTurn("write_file", """{"path":"plan.txt","content":"should not exist"}"""),
                200 to openAiTextTurn("Here is the plan instead."),
            ),
            onRequest = { requests += it },
        )
        try {
            val host = FakeHost(autoApprove = true)
            AgentRunner(host).run(
                session = session(ChatMode.PLAN),
                messageId = "msg-1",
                prompt = "write plan.txt",
                provider = localProvider(port),
                workspaceRoot = root,
                skills = emptyList(),
                priorMessages = emptyList(),
            )
            assertEquals(MessageStatus.COMPLETE, host.finalStatus)
            assertEquals(0, host.approvalRequests)
            val call = host.calls.single()
            assertEquals(ToolStatus.DENIED, call.status)
            assertTrue(call.output.contains("Blocked by Plan mode"))
            assertFalse(File(root, "plan.txt").exists())
            val firstSystem = requests[0].getJSONArray("messages").getJSONObject(0).getString("content")
            assertTrue(firstSystem.contains("Current mode: PLAN (read-only)"))
            val toolMessage = requests[1].getJSONArray("messages").getJSONObject(3)
            assertTrue(toolMessage.getString("content").contains("Blocked by Plan mode"))
            assertNotNull(requests[1].getJSONArray("tools"))
        } finally {
            server.stop(0)
        }
    }

    @Test
    fun stopWhileToolRunsRecordsTheCompletedStepAndNoFinalAnswer() = runBlocking {
        val (server, port) = mockProvider(
            listOf(200 to openAiToolTurn("run_command", """{"command":"sleep 1; echo late > late.txt"}""")),
        )
        try {
            val host = FakeHost(autoApprove = true)
            val runner = AgentRunner(host)
            val job = launch(Dispatchers.Default) {
                runner.run(
                    session = session(ChatMode.BUILD),
                    messageId = "msg-1",
                    prompt = "run a slow command",
                    provider = localProvider(port),
                    workspaceRoot = root,
                    skills = emptyList(),
                    priorMessages = emptyList(),
                )
            }
            withTimeout(10_000) {
                while (host.calls.none { it.name == "run_command" && it.status == ToolStatus.RUNNING }) delay(10)
            }
            job.cancelAndJoin()
            withTimeout(10_000) {
                while (host.calls.none { it.status == ToolStatus.COMPLETED }) delay(20)
                while (!File(root, "late.txt").exists()) delay(20)
            }
            val call = host.calls.single()
            assertEquals(ToolStatus.COMPLETED, call.status)
            assertTrue(call.output.isNotBlank())
            assertTrue(File(root, "late.txt").readText().trim() == "late")
            // The loop must stop after the in-flight tool: no final answer and no second round.
            assertNull(host.finalStatus)
            assertEquals(1, host.calls.size)
            assertTrue(host.text.isEmpty())
        } finally {
            server.stop(0)
        }
    }

    @Test
    fun providerErrorsBecomeAnErrorStatusNotACrash() = runBlocking {
        val (server, port) = mockProvider(
            listOf(401 to """{"error":{"message":"Incorrect API key provided: sk-leakedkey12345678"}}"""),
        )
        try {
            val host = FakeHost(autoApprove = true)
            AgentRunner(host).run(
                session = session(ChatMode.BUILD),
                messageId = "msg-1",
                prompt = "hello",
                provider = localProvider(port),
                workspaceRoot = root,
                skills = emptyList(),
                priorMessages = emptyList(),
            )
            assertEquals(MessageStatus.ERROR, host.finalStatus)
            val error = host.errorText.orEmpty()
            assertTrue(error, error.contains("HTTP 401"))
            assertFalse(error.contains("sk-leakedkey12345678"))
            assertTrue(error.contains("[redacted]"))
        } finally {
            server.stop(0)
        }
    }
}
