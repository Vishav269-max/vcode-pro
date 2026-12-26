package com.vcodepro.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class StateCodecTest {

    private fun sampleState(): AppState {
        val providers = ProviderPresets.defaults().map { preset ->
            if (preset.id == "anthropic") preset.copy(apiKey = "sk-ant-sample-key-123456") else preset
        } + ProviderConfig(
            id = "custom-1",
            name = "My gateway",
            protocol = Protocol.OPENAI,
            baseUrl = "http://127.0.0.1:8080/v1",
            model = "local-coder",
            apiKey = "",
            requiresKey = false,
            builtIn = false,
            accentSlot = 2,
            note = "Custom endpoint.",
        )
        val tools = listOf(
            ToolCall(
                id = "tool-1",
                providerCallId = "call_1",
                name = ToolNames.WRITE_FILE,
                title = "Write file",
                detail = "index.html",
                argsJson = """{"path":"index.html","content":"<h1>Hi</h1>"}""",
                output = "Created index.html (11 B).",
                status = ToolStatus.COMPLETED,
                undoable = true,
            ),
            ToolCall(
                id = "tool-2",
                providerCallId = "",
                name = ToolNames.RUN_COMMAND,
                title = "Run command",
                detail = "ls -la",
                argsJson = """{"command":"ls -la"}""",
                output = "exit code: 0\nREADME.md",
                status = ToolStatus.DENIED,
                undoable = false,
            ),
        )
        val session = ChatSession(
            id = "chat-1",
            title = "Build a weather dashboard",
            workspaceId = "ws-starter",
            workspaceName = "Starter project",
            mode = ChatMode.PLAN,
            providerId = "anthropic",
            providerName = "Anthropic",
            model = "claude-sonnet-4-5",
            messages = listOf(
                ChatMessage(
                    id = "msg-1",
                    role = "user",
                    text = "Build \"quoted\" weather\nand more",
                    status = MessageStatus.COMPLETE,
                    createdAt = 100L,
                ),
                ChatMessage(
                    id = "msg-2",
                    role = "assistant",
                    text = "Done.\n\n```html\n<h1>Hi</h1>\n```",
                    toolCalls = tools,
                    status = MessageStatus.STOPPED,
                    createdAt = 101L,
                    errorText = "Partial: stopped by you.",
                ),
                ChatMessage(
                    id = "msg-3",
                    role = "assistant",
                    text = "",
                    status = MessageStatus.ERROR,
                    createdAt = 102L,
                    errorText = "HTTP 401: bad key",
                ),
            ),
            undoStack = listOf(
                UndoEntry(
                    id = "undo-1",
                    toolCallId = "tool-1",
                    path = "index.html",
                    previousContent = null,
                    existed = false,
                ),
                UndoEntry(
                    id = "undo-2",
                    toolCallId = "tool-0",
                    path = "README.md",
                    previousContent = "# Old readme\nwith two lines",
                    existed = true,
                ),
            ),
            createdAt = 100L,
            updatedAt = 200L,
        )
        return AppState(
            version = 1,
            providers = providers,
            workspaces = listOf(
                Workspace("ws-starter", "Starter project", "starter", 50L),
                Workspace("ws-2", "Second", "second", 60L),
            ),
            sessions = listOf(session),
            skills = listOf(
                Skill("skill-1", "Write tests first", "Add a small unit test before changing logic.", 70L),
            ),
            settings = AppSettings(
                theme = ThemeMode.LIGHT,
                dynamicColor = true,
                autoApproveEdits = false,
                autoApproveCommands = true,
                activeProviderId = "anthropic",
            ),
        )
    }

    @Test
    fun fullStateRoundTripsExactly() {
        val original = sampleState()
        val encoded = StateCodec.encode(original)
        val decoded = StateCodec.decode(encoded)
        assertEquals(original, decoded)
        // Spot-check nested optional values explicitly.
        val message = decoded.sessions[0].messages[1]
        assertEquals("Partial: stopped by you.", message.errorText)
        assertEquals(ToolStatus.DENIED, message.toolCalls[1].status)
        assertTrue(message.toolCalls[0].undoable)
        assertNull(decoded.sessions[0].undoStack[0].previousContent)
        assertEquals("# Old readme\nwith two lines", decoded.sessions[0].undoStack[1].previousContent)
        assertEquals("sk-ant-sample-key-123456", decoded.providers.first { it.id == "anthropic" }.apiKey)
    }

    @Test
    fun doubleEncodeDecodeIsStable() {
        val first = StateCodec.decode(StateCodec.encode(sampleState()))
        val second = StateCodec.decode(StateCodec.encode(first))
        assertEquals(first, second)
    }

    @Test
    fun minimalJsonFallsBackToDefaults() {
        val state = StateCodec.decode("""{"sessions":[]}""")
        assertEquals(1, state.version)
        assertEquals(ProviderPresets.defaults(), state.providers)
        assertTrue(state.workspaces.isEmpty())
        assertTrue(state.sessions.isEmpty())
        assertTrue(state.skills.isEmpty())
        assertEquals(ThemeMode.DARK, state.settings.theme)
        assertFalse(state.settings.dynamicColor)
        assertTrue(state.settings.autoApproveEdits)
        assertFalse(state.settings.autoApproveCommands)
        assertEquals("offline", state.settings.activeProviderId)
    }

    @Test
    fun missingOptionalFieldsInRecordsUseSafeDefaults() {
        val json = """
            {
              "version": 1,
              "providers": [{"id":"openai","name":"OpenAI","protocol":"openai","baseUrl":"https://api.openai.com/v1","model":"gpt-4.1-mini"}],
              "workspaces": [{"id":"ws-1","name":"One","slug":"one"}],
              "sessions": [{
                "id":"chat-1","title":"T","workspaceId":"ws-1","mode":"build","providerId":"openai",
                "messages":[{"id":"m1","role":"user","text":"hi","status":"complete"}]
              }],
              "skills": null
            }
        """.trimIndent()
        val decoded = StateCodec.decode(json)
        val provider = decoded.providers.single()
        assertEquals("", provider.apiKey)
        assertTrue(provider.requiresKey)
        assertTrue(provider.builtIn)
        assertEquals(0, provider.accentSlot)
        assertEquals(0L, decoded.workspaces.single().createdAt)
        val message = decoded.sessions.single().messages.single()
        assertTrue(message.toolCalls.isEmpty())
        assertNull(message.errorText)
        assertEquals(MessageStatus.COMPLETE, message.status)
        assertTrue(decoded.skills.isEmpty())
        assertEquals(ChatMode.BUILD, decoded.sessions.single().mode)
    }

    @Test
    fun sessionModeAndProviderRoundTripForEachProtocol() {
        for (protocol in Protocol.entries) {
            val provider = ProviderConfig(
                id = "p-${protocol.wire}",
                name = protocol.label,
                protocol = protocol,
                baseUrl = "https://example.test/${protocol.wire}",
                model = "m",
                requiresKey = false,
                builtIn = false,
                accentSlot = 3,
                note = "n",
            )
            val state = AppState(
                providers = listOf(provider),
                workspaces = emptyList(),
                sessions = emptyList(),
                skills = emptyList(),
                settings = AppSettings(),
            )
            val decoded = StateCodec.decode(StateCodec.encode(state))
            assertEquals(protocol, decoded.providers.single().protocol)
        }
        for (mode in ThemeMode.entries) {
            val state = AppState(
                providers = emptyList(),
                workspaces = emptyList(),
                sessions = emptyList(),
                skills = emptyList(),
                settings = AppSettings(theme = mode),
            )
            assertEquals(mode, StateCodec.decode(StateCodec.encode(state)).settings.theme)
        }
    }

    @Test(expected = org.json.JSONException::class)
    fun malformedJsonThrows() {
        StateCodec.decode("{not json")
    }
}
