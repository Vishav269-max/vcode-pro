package com.vcodepro.app.agent

import com.sun.net.httpserver.HttpExchange
import com.sun.net.httpserver.HttpServer
import com.vcodepro.app.data.Protocol
import com.vcodepro.app.data.ProviderConfig
import com.vcodepro.app.data.ToolNames
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.net.InetSocketAddress
import java.util.Collections

class ProviderWireTest {

    private val allTools = ToolSpecs.all()

    private fun provider(
        protocol: Protocol,
        baseUrl: String = "https://example.test/v1",
        model: String = "mock-model",
        apiKey: String = "test-key-123456",
        requiresKey: Boolean = true,
    ) = ProviderConfig(
        id = "test",
        name = "Mock",
        protocol = protocol,
        baseUrl = baseUrl,
        model = model,
        apiKey = apiKey,
        requiresKey = requiresKey,
        builtIn = false,
    )

    private fun expectProviderError(block: () -> Unit): String {
        try {
            block()
        } catch (e: ProviderException) {
            return e.message.orEmpty()
        }
        fail("Expected ProviderException")
        return ""
    }

    private fun parse(text: String): JSONObject = JSONObject(text)

    // ---- URLs ----

    @Test
    fun endpointUrls() {
        assertEquals("https://api.openai.com/v1/chat/completions", OpenAiWire.url("https://api.openai.com/v1"))
        assertEquals("https://x.test/chat/completions", OpenAiWire.url("https://x.test/chat/completions"))
        assertEquals("https://api.anthropic.com/v1/messages", AnthropicWire.url("https://api.anthropic.com/v1"))
        assertEquals("https://x.test/messages", AnthropicWire.url("https://x.test/messages"))
        assertEquals(
            "https://generativelanguage.googleapis.com/v1beta/models/gemini-2.5-flash:generateContent",
            GeminiWire.url("https://generativelanguage.googleapis.com/v1beta", "gemini-2.5-flash"),
        )
        assertEquals(
            "https://g.test/v1beta/models/my%20model:generateContent",
            GeminiWire.url("https://g.test/v1beta", "my model"),
        )
    }

    // ---- OpenAI-compatible ----

    @Test
    fun openAiRequestBodyCarriesSystemTurnsAndTools() {
        val turns = listOf(
            ProviderTurn.User("hello"),
            ProviderTurn.Assistant(
                "On it",
                listOf(ProviderToolCall("call_9", ToolNames.WRITE_FILE, """{"path":"x.txt","content":"hi"}""")),
            ),
            ProviderTurn.ToolResult("call_9", ToolNames.WRITE_FILE, "Created x.txt."),
        )
        val body = OpenAiWire.buildBody("mock-model", "You are a test.", turns, allTools)
        assertEquals("mock-model", body.getString("model"))
        assertEquals("auto", body.getString("tool_choice"))
        val messages = body.getJSONArray("messages")
        assertEquals(4, messages.length())
        assertEquals("system", messages.getJSONObject(0).getString("role"))
        assertEquals("You are a test.", messages.getJSONObject(0).getString("content"))
        assertEquals("user", messages.getJSONObject(1).getString("role"))
        assertEquals("hello", messages.getJSONObject(1).getString("content"))

        val assistant = messages.getJSONObject(2)
        assertEquals("assistant", assistant.getString("role"))
        assertEquals("On it", assistant.getString("content"))
        val call = assistant.getJSONArray("tool_calls").getJSONObject(0)
        assertEquals("call_9", call.getString("id"))
        assertEquals("function", call.getString("type"))
        assertEquals(ToolNames.WRITE_FILE, call.getJSONObject("function").getString("name"))
        assertEquals("""{"path":"x.txt","content":"hi"}""", call.getJSONObject("function").getString("arguments"))

        val tool = messages.getJSONObject(3)
        assertEquals("tool", tool.getString("role"))
        assertEquals("call_9", tool.getString("tool_call_id"))
        assertEquals("Created x.txt.", tool.getString("content"))

        val tools = body.getJSONArray("tools")
        assertEquals(allTools.size, tools.length())
        val names = (0 until tools.length()).map { tools.getJSONObject(it).getJSONObject("function").getString("name") }
        assertEquals(ToolNames.all, names)
        val params = tools.getJSONObject(0).getJSONObject("function").getJSONObject("parameters")
        assertEquals("object", params.getString("type"))
        assertEquals("function", tools.getJSONObject(0).getString("type"))
    }

    @Test
    fun openAiSkipsEmptyAssistantTurnsAndSuppliesCallIds() {
        val turns = listOf(
            ProviderTurn.Assistant("", listOf(ProviderToolCall("", ToolNames.LIST_FILES, "{}"))),
        )
        val body = OpenAiWire.buildBody("m", "s", turns, emptyList())
        val messages = body.getJSONArray("messages")
        assertEquals(2, messages.length())
        val assistant = messages.getJSONObject(1)
        assertFalse(assistant.has("content"))
        assertEquals("call_0", assistant.getJSONArray("tool_calls").getJSONObject(0).getString("id"))
    }

    @Test
    fun openAiParsesTextToolCallsContentPartsAndLegacyShape() {
        val toolReply = OpenAiWire.parseResponse(
            parse(
                """
                {"choices":[{"message":{"role":"assistant","content":null,"tool_calls":[
                  {"id":"call_1","type":"function","function":{"name":"write_file","arguments":"{\"path\":\"a.txt\",\"content\":\"hi\"}"}},
                  {"id":"call_2","type":"function","function":{"name":"list_files","arguments":{"path":"src"}}}
                ]}}]}
                """.trimIndent()
            )
        )
        assertNull(toolReply.text)
        assertEquals(2, toolReply.calls.size)
        assertEquals("call_1", toolReply.calls[0].id)
        assertEquals(ToolNames.WRITE_FILE, toolReply.calls[0].name)
        assertEquals("a.txt", parse(toolReply.calls[0].argsJson).getString("path"))
        assertEquals("""{"path":"src"}""", toolReply.calls[1].argsJson)

        val textReply = OpenAiWire.parseResponse(
            parse("""{"choices":[{"message":{"role":"assistant","content":"All done."}}]}""")
        )
        assertEquals("All done.", textReply.text)
        assertTrue(textReply.calls.isEmpty())

        val partsReply = OpenAiWire.parseResponse(
            parse(
                """{"choices":[{"message":{"content":[{"type":"text","text":"Part A"},{"type":"text","text":"Part B"}]}}]}"""
            )
        )
        assertEquals("Part A\nPart B", partsReply.text)

        val legacy = OpenAiWire.parseResponse(
            parse("""{"choices":[{"message":{"content":"","function_call":{"name":"list_files","arguments":"{}"}}}]}""")
        )
        assertNull(legacy.text)
        assertEquals(1, legacy.calls.size)
        assertEquals("call_legacy_0", legacy.calls[0].id)
        assertEquals(ToolNames.LIST_FILES, legacy.calls[0].name)
    }

    @Test
    fun openAiErrorShapesThrowReadableErrors() {
        assertEquals(
            "bad model",
            expectProviderError { OpenAiWire.parseResponse(parse("""{"error":{"message":"bad model"}}""")) },
        )
        assertTrue(
            expectProviderError { OpenAiWire.parseResponse(parse("{}")) }.contains("no choices"),
        )
    }

    // ---- Anthropic ----

    @Test
    fun anthropicRequestBodyGroupsToolResultsAndKeepsSystemTopLevel() {
        val turns = listOf(
            ProviderTurn.User("hello"),
            ProviderTurn.Assistant(
                "checking",
                listOf(ProviderToolCall("toolu_1", ToolNames.READ_FILE, """{"path":"README.md"}""")),
            ),
            ProviderTurn.ToolResult("toolu_1", ToolNames.READ_FILE, "file body"),
            ProviderTurn.ToolResult("toolu_2", ToolNames.LIST_FILES, "README.md"),
        )
        val body = AnthropicWire.buildBody("mock-model", "System here.", turns, allTools)
        assertEquals("mock-model", body.getString("model"))
        assertEquals(4096, body.getInt("max_tokens"))
        assertEquals("System here.", body.getString("system"))

        val messages = body.getJSONArray("messages")
        assertEquals(3, messages.length())
        assertEquals("user", messages.getJSONObject(0).getString("role"))
        assertEquals("hello", messages.getJSONObject(0).getString("content"))

        val assistant = messages.getJSONObject(1)
        assertEquals("assistant", assistant.getString("role"))
        val blocks = assistant.getJSONArray("content")
        assertEquals(2, blocks.length())
        assertEquals("text", blocks.getJSONObject(0).getString("type"))
        val toolUse = blocks.getJSONObject(1)
        assertEquals("tool_use", toolUse.getString("type"))
        assertEquals("toolu_1", toolUse.getString("id"))
        assertEquals(ToolNames.READ_FILE, toolUse.getString("name"))
        assertEquals("README.md", toolUse.getJSONObject("input").getString("path"))

        val results = messages.getJSONObject(2)
        assertEquals("user", results.getString("role"))
        val resultBlocks = results.getJSONArray("content")
        assertEquals(2, resultBlocks.length())
        assertEquals("tool_result", resultBlocks.getJSONObject(0).getString("type"))
        assertEquals("toolu_1", resultBlocks.getJSONObject(0).getString("tool_use_id"))
        assertEquals("file body", resultBlocks.getJSONObject(0).getString("content"))
        assertEquals("toolu_2", resultBlocks.getJSONObject(1).getString("tool_use_id"))

        val tools = body.getJSONArray("tools")
        assertEquals(allTools.size, tools.length())
        val first = tools.getJSONObject(0)
        assertEquals(ToolNames.LIST_FILES, first.getString("name"))
        assertEquals("object", first.getJSONObject("input_schema").getString("type"))
        assertEquals("string", first.getJSONObject("input_schema").getJSONObject("properties").getJSONObject("path").getString("type"))
    }

    @Test
    fun anthropicParsesTextAndToolUseBlocks() {
        val reply = AnthropicWire.parseResponse(
            parse(
                """
                {"content":[
                  {"type":"text","text":"Let me look."},
                  {"type":"tool_use","id":"toolu_9","name":"read_file","input":{"path":"README.md"}},
                  {"type":"tool_use","id":"toolu_10","name":"list_files","input":{}}
                ],"stop_reason":"tool_use"}
                """.trimIndent()
            )
        )
        assertEquals("Let me look.", reply.text)
        assertEquals(2, reply.calls.size)
        assertEquals("toolu_9", reply.calls[0].id)
        assertEquals(ToolNames.READ_FILE, reply.calls[0].name)
        assertEquals("README.md", parse(reply.calls[0].argsJson).getString("path"))
        assertEquals("{}", reply.calls[1].argsJson)

        val twoTexts = AnthropicWire.parseResponse(
            parse("""{"content":[{"type":"text","text":"A"},{"type":"text","text":"B"}]}""")
        )
        assertEquals("A\nB", twoTexts.text)
        assertTrue(twoTexts.calls.isEmpty())

        val missing = expectProviderError { AnthropicWire.parseResponse(parse("{}")) }
        assertTrue(missing.contains("Anthropic returned no content blocks"))
    }

    // ---- Gemini ----

    @Test
    fun geminiSchemaUsesUpperCamelTypesAndDropsUnsupportedKeys() {
        fun walk(node: JSONObject, where: String) {
            assertFalse("$where still has additionalProperties", node.has("additionalProperties"))
            val type = node.optString("type")
            if (type.isNotBlank()) {
                assertTrue("$where has non-uppercase type $type", type == type.uppercase())
            }
            node.optJSONObject("properties")?.let { props ->
                val keys = props.keys()
                while (keys.hasNext()) {
                    val key = keys.next()
                    walk(props.getJSONObject(key), "$where.$key")
                }
            }
            node.optJSONObject("items")?.let { walk(it, "$where[]") }
        }
        allTools.forEach { spec ->
            val schema = GeminiWire.geminiSchema(spec.parameters)
            assertEquals("OBJECT", schema.getString("type"))
            walk(schema, spec.name)
        }
        assertEquals(
            listOf("list_files", "read_file", "write_file", "replace_in_file", "run_command", "fetch_url"),
            allTools.map { it.name },
        )
    }

    @Test
    fun geminiRequestBodyWrapsTurnsAndDeclarations() {
        val turns = listOf(
            ProviderTurn.User("hello"),
            ProviderTurn.Assistant("thinking", listOf(ProviderToolCall("", ToolNames.READ_FILE, """{"path":"README.md"}"""))),
            ProviderTurn.ToolResult("toolu_1", ToolNames.READ_FILE, "file body"),
            ProviderTurn.ToolResult("toolu_2", ToolNames.LIST_FILES, "README.md"),
        )
        val body = GeminiWire.buildBody("System here.", turns, allTools)
        assertEquals("System here.", body.getJSONObject("system_instruction").getJSONArray("parts").getJSONObject(0).getString("text"))

        val contents = body.getJSONArray("contents")
        assertEquals(3, contents.length())
        assertEquals("user", contents.getJSONObject(0).getString("role"))
        assertEquals("hello", contents.getJSONObject(0).getJSONArray("parts").getJSONObject(0).getString("text"))

        val model = contents.getJSONObject(1)
        assertEquals("model", model.getString("role"))
        val modelParts = model.getJSONArray("parts")
        assertEquals(2, modelParts.length())
        assertEquals("thinking", modelParts.getJSONObject(0).getString("text"))
        val functionCall = modelParts.getJSONObject(1).getJSONObject("functionCall")
        assertEquals(ToolNames.READ_FILE, functionCall.getString("name"))
        assertEquals("README.md", functionCall.getJSONObject("args").getString("path"))

        val results = contents.getJSONObject(2)
        assertEquals("user", results.getString("role"))
        val resultParts = results.getJSONArray("parts")
        assertEquals(2, resultParts.length())
        assertEquals(ToolNames.READ_FILE, resultParts.getJSONObject(0).getJSONObject("functionResponse").getString("name"))
        assertEquals(
            "file body",
            resultParts.getJSONObject(0).getJSONObject("functionResponse").getJSONObject("response").getString("result"),
        )
        assertEquals(ToolNames.LIST_FILES, resultParts.getJSONObject(1).getJSONObject("functionResponse").getString("name"))

        val declarations = body.getJSONArray("tools").getJSONObject(0).getJSONArray("functionDeclarations")
        assertEquals(allTools.size, declarations.length())
        assertEquals(ToolNames.LIST_FILES, declarations.getJSONObject(0).getString("name"))
        val writeDecl = declarations.getJSONObject(2)
        assertEquals(ToolNames.WRITE_FILE, writeDecl.getString("name"))
        val params = writeDecl.getJSONObject("parameters")
        assertTrue("writeDecl=$writeDecl", params.has("required"))
        assertEquals(2, params.getJSONArray("required").length())
        assertTrue("Missing description on declaration: $writeDecl", writeDecl.optString("description").isNotBlank())
    }

    @Test
    fun geminiParsesTextFunctionCallsAndSkipsThoughts() {
        val reply = GeminiWire.parseResponse(
            parse(
                """
                {"candidates":[{"content":{"role":"model","parts":[
                  {"text":"Checking."},
                  {"thought":true,"text":"internal reasoning"},
                  {"functionCall":{"name":"read_file","args":{"path":"README.md"}}},
                  {"functionCall":{"name":"list_files","args":{}}}
                ]},"finishReason":"STOP"}]}
                """.trimIndent()
            )
        )
        assertEquals("Checking.", reply.text)
        assertEquals(2, reply.calls.size)
        assertEquals("gemini_call_2", reply.calls[0].id)
        assertEquals(ToolNames.READ_FILE, reply.calls[0].name)
        assertEquals("README.md", parse(reply.calls[0].argsJson).getString("path"))
        assertEquals("gemini_call_3", reply.calls[1].id)

        val blocked = expectProviderError { GeminiWire.parseResponse(parse("""{"promptFeedback":{"blockReason":"SAFETY"}}""")) }
        assertTrue(blocked.contains("SAFETY"))

        val stopped = expectProviderError {
            GeminiWire.parseResponse(parse("""{"candidates":[{"finishReason":"MAX_TOKENS"}]}"""))
        }
        assertTrue(stopped.contains("MAX_TOKENS"))

        val empty = expectProviderError { GeminiWire.parseResponse(parse("{}")) }
        assertTrue(empty.contains("no candidates"))
    }

    // ---- Error parsing and redaction ----

    @Test
    fun apiErrorMessagesAreExtractedAndSecretsRedacted() {
        assertEquals(
            "Rate limit reached",
            ProviderClient.apiErrorMessage("""{"error":{"message":"Rate limit reached"}}""", Protocol.OPENAI),
        )
        assertEquals(
            "Overloaded",
            ProviderClient.apiErrorMessage("""{"error":{"message":"Overloaded"}}""", Protocol.ANTHROPIC),
        )
        assertEquals(
            "Quota exceeded",
            ProviderClient.apiErrorMessage("""{"error":{"message":"Quota exceeded"}}""", Protocol.GEMINI),
        )
        assertEquals(
            "plain failure",
            ProviderClient.apiErrorMessage("""{"error":"plain failure"}""", Protocol.OPENAI),
        )

        val html = ProviderClient.apiErrorMessage(
            "<html><body><h1>Bad gateway</h1><p>key=supersecretvalue&amp;x=1</p></body></html>",
            Protocol.OPENAI,
        )
        assertNotNull(html)
        assertTrue(html!!.contains("Bad gateway"))
        assertFalse(html.contains("supersecretvalue"))
        assertTrue(html.contains("key=[redacted]"))

        val leakedKey = ProviderClient.apiErrorMessage(
            """{"error":{"message":"Incorrect API key provided: sk-abcdefgh12345678 (key=abc123456)"}}""",
            Protocol.OPENAI,
        )
        assertFalse(leakedKey!!.contains("sk-abcdefgh12345678"))
        assertFalse(leakedKey.contains("abc123456"))
        assertTrue(leakedKey.contains("[redacted]"))

        val googleKey = ProviderClient.apiErrorMessage(
            """{"error":{"message":"API key not valid: AIzaSyA1234567890abcdefghijk"}}""",
            Protocol.GEMINI,
        )
        assertFalse(googleKey!!.contains("AIzaSyA1234567890abcdefghijk"))
    }

    // ---- Direct client wiring against a loopback mock server (JVM only) ----

    private data class Captured(val method: String, val path: String, val headers: Map<String, String>, val body: String)

    private fun withServer(
        responseCode: Int,
        responseBody: String,
        block: (baseUrl: String, captured: MutableList<Captured>) -> Unit,
    ) {
        val captured = Collections.synchronizedList(ArrayList<Captured>())
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        server.createContext("/") { exchange: HttpExchange ->
            val body = exchange.requestBody.readBytes().toString(Charsets.UTF_8)
            val headers = HashMap<String, String>()
            exchange.requestHeaders.forEach { (name, values) -> headers[name.lowercase()] = values.joinToString(",") }
            captured += Captured(exchange.requestMethod, exchange.requestURI.path, headers, body)
            val bytes = responseBody.toByteArray(Charsets.UTF_8)
            exchange.responseHeaders.add("Content-Type", "application/json")
            exchange.sendResponseHeaders(responseCode, bytes.size.toLong())
            exchange.responseBody.use { it.write(bytes) }
        }
        server.start()
        try {
            block("http://127.0.0.1:${server.address.port}", captured)
        } finally {
            server.stop(0)
        }
    }

    @Test
    fun openAiCompleteSendsExpectedRequestAndParsesReply() {
        val json = """
            {"choices":[{"message":{"role":"assistant","content":"Hello from mock"}}]}
        """.trimIndent()
        withServer(200, json) { baseUrl, captured ->
            val reply = ProviderClient.complete(
                provider = provider(Protocol.OPENAI, baseUrl = "$baseUrl/v1", apiKey = "test-key-123456"),
                system = "You are a test.",
                turns = listOf(ProviderTurn.User("hi")),
                tools = allTools,
            )
            assertEquals("Hello from mock", reply.text)
            assertTrue(reply.calls.isEmpty())
            assertEquals(1, captured.size)
            val request = captured.single()
            assertEquals("POST", request.method)
            assertEquals("/v1/chat/completions", request.path)
            assertEquals("Bearer test-key-123456", request.headers["authorization"])
            assertTrue(request.headers["content-type"].orEmpty().startsWith("application/json"))
            assertEquals("vcode", request.headers["user-agent"]?.take(5)?.lowercase())
            val sent = parse(request.body)
            assertEquals("mock-model", sent.getString("model"))
            assertEquals("system", sent.getJSONArray("messages").getJSONObject(0).getString("role"))
            assertEquals("hi", sent.getJSONArray("messages").getJSONObject(1).getString("content"))
            assertEquals(6, sent.getJSONArray("tools").length())
        }
    }

    @Test
    fun anthropicAndGeminiCompleteUseTheirOwnAuthHeadersAndPaths() {
        val anthropicJson = """
            {"content":[{"type":"tool_use","id":"toolu_1","name":"read_file","input":{"path":"README.md"}}]}
        """.trimIndent()
        withServer(200, anthropicJson) { baseUrl, captured ->
            val reply = ProviderClient.complete(
                provider = provider(Protocol.ANTHROPIC, baseUrl = "$baseUrl/v1", apiKey = "ant-key-123456"),
                system = "sys",
                turns = listOf(ProviderTurn.User("hi")),
                tools = allTools,
            )
            assertEquals(1, reply.calls.size)
            assertEquals("toolu_1", reply.calls[0].id)
            assertEquals(ToolNames.READ_FILE, reply.calls[0].name)
            val request = captured.single()
            assertEquals("/v1/messages", request.path)
            assertEquals("ant-key-123456", request.headers["x-api-key"])
            assertEquals("2023-06-01", request.headers["anthropic-version"])
            assertNull(request.headers["authorization"])
            val sent = parse(request.body)
            assertEquals("mock-model", sent.getString("model"))
            assertEquals("sys", sent.getString("system"))
            assertEquals(6, sent.getJSONArray("tools").length())
        }

        val geminiJson = """
            {"candidates":[{"content":{"role":"model","parts":[
              {"text":"Gemini here."},
              {"functionCall":{"name":"list_files","args":{}}}
            ]}}]}
        """.trimIndent()
        withServer(200, geminiJson) { baseUrl, captured ->
            val reply = ProviderClient.complete(
                provider = provider(Protocol.GEMINI, baseUrl = "$baseUrl/v1beta", model = "gemini-2.5-flash", apiKey = "gem-key-123456"),
                system = "sys",
                turns = listOf(ProviderTurn.User("hi")),
                tools = allTools,
            )
            assertEquals("Gemini here.", reply.text)
            assertEquals(ToolNames.LIST_FILES, reply.calls.single().name)
            val request = captured.single()
            assertEquals("/v1beta/models/gemini-2.5-flash:generateContent", request.path)
            assertEquals("gem-key-123456", request.headers["x-goog-api-key"])
            assertNull(request.headers["authorization"])
            val sent = parse(request.body)
            assertEquals("sys", sent.getJSONObject("system_instruction").getJSONArray("parts").getJSONObject(0).getString("text"))
            val decls = sent.getJSONArray("tools").getJSONObject(0).getJSONArray("functionDeclarations")
            assertEquals(6, decls.length())
            assertEquals("OBJECT", decls.getJSONObject(0).getJSONObject("parameters").getString("type"))
            assertFalse(sent.toString().contains("additionalProperties"))
        }
    }

    @Test
    fun httpErrorsRedactTheConfiguredKeyAndSurfaceProviderMessage() {
        val errorJson = """
            {"error":{"message":"Incorrect API key provided: sk-supersecret123456789. key=querysecret123"}}
        """.trimIndent()
        withServer(401, errorJson) { baseUrl, _ ->
            val message = expectProviderError {
                ProviderClient.complete(
                    provider = provider(Protocol.OPENAI, baseUrl = "$baseUrl/v1", apiKey = "sk-supersecret123456789"),
                    system = "sys",
                    turns = listOf(ProviderTurn.User("hi")),
                    tools = allTools,
                )
            }
            assertTrue(message, message.contains("HTTP 401"))
            assertFalse(message.contains("sk-supersecret123456789"))
            assertFalse(message.contains("querysecret123"))
            assertTrue(message.contains("[redacted]"))
        }

        // Non-JSON error bodies fall back to stripped text.
        withServer(502, "<html><body><h1>Upstream down</h1></body></html>") { baseUrl, _ ->
            val message = expectProviderError {
                ProviderClient.complete(
                    provider = provider(Protocol.OPENAI, baseUrl = "$baseUrl/v1"),
                    system = "sys",
                    turns = listOf(ProviderTurn.User("hi")),
                    tools = emptyList(),
                )
            }
            assertTrue(message, message.contains("HTTP 502"))
            assertTrue(message, message.contains("Upstream down"))
        }
    }

    @Test
    fun clientValidatesBeforeAnyNetworkCall() {
        val offline = expectProviderError {
            ProviderClient.complete(provider(Protocol.OFFLINE, apiKey = ""), "s", emptyList(), emptyList())
        }
        assertTrue(offline.contains("offline demo"))

        val missingKey = expectProviderError {
            ProviderClient.complete(provider(Protocol.OPENAI, apiKey = ""), "s", emptyList(), emptyList())
        }
        assertEquals("Add a key for this provider before sending.", missingKey)

        val keylessLocal = provider(Protocol.OPENAI, baseUrl = "not-a-url", apiKey = "", requiresKey = false)
        val badUrl = expectProviderError { ProviderClient.complete(keylessLocal, "s", emptyList(), emptyList()) }
        assertTrue(badUrl.contains("starts with http:// or https://"))

        val missingModel = expectProviderError {
            ProviderClient.complete(provider(Protocol.ANTHROPIC, model = "   "), "s", emptyList(), emptyList())
        }
        assertTrue(missingModel.contains("needs a model ID"))
    }
}
