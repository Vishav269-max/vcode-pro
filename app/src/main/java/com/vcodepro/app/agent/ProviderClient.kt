package com.vcodepro.app.agent

import com.vcodepro.app.data.Protocol
import com.vcodepro.app.data.ProviderConfig
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.SocketTimeoutException
import java.net.URL
import java.net.URLEncoder
import java.net.UnknownHostException
import java.nio.charset.StandardCharsets
import javax.net.ssl.SSLException

data class ProviderToolCall(
    val id: String,
    val name: String,
    val argsJson: String,
)

sealed interface ProviderTurn {
    data class User(val text: String) : ProviderTurn
    data class Assistant(val text: String?, val calls: List<ProviderToolCall>) : ProviderTurn
    data class ToolResult(val callId: String, val name: String, val content: String) : ProviderTurn
}

data class ProviderReply(
    val text: String?,
    val calls: List<ProviderToolCall>,
)

class ProviderException(message: String) : Exception(message)

/**
 * Direct HTTPS client for the user's configured provider. No proxy, no logging, no shared keys.
 * Request building and response parsing are pure per-protocol objects so they can be unit tested
 * with fixture JSON on the JVM.
 */
object ProviderClient {

    private const val CONNECT_TIMEOUT_MS = 60_000
    private const val READ_TIMEOUT_MS = 120_000
    private const val MAX_RESPONSE_CHARS = 500_000

    fun complete(
        provider: ProviderConfig,
        system: String,
        turns: List<ProviderTurn>,
        tools: List<ToolSpec>,
    ): ProviderReply {
        if (provider.protocol == Protocol.OFFLINE) {
            throw ProviderException("The offline demo uses the local planner, not a provider endpoint.")
        }
        val key = provider.apiKey.trim()
        if (provider.requiresKey && key.isBlank()) {
            throw ProviderException("Add a key for this provider before sending.")
        }
        val base = provider.baseUrl.trim().trimEnd('/')
        if (!base.startsWith("http://") && !base.startsWith("https://")) {
            throw ProviderException("This provider needs a base URL that starts with http:// or https://. Update it in Models & providers.")
        }
        if (provider.model.isBlank()) {
            throw ProviderException("This provider needs a model ID. Add one in Models & providers.")
        }

        val url: String
        val headers = LinkedHashMap<String, String>()
        headers["Content-Type"] = "application/json"
        headers["Accept"] = "application/json"
        val body: JSONObject
        when (provider.protocol) {
            Protocol.OPENAI -> {
                url = OpenAiWire.url(base)
                if (key.isNotBlank()) headers["Authorization"] = "Bearer $key"
                body = OpenAiWire.buildBody(provider.model.trim(), system, turns, tools)
            }
            Protocol.ANTHROPIC -> {
                url = AnthropicWire.url(base)
                if (key.isNotBlank()) headers["x-api-key"] = key
                headers["anthropic-version"] = "2023-06-01"
                body = AnthropicWire.buildBody(provider.model.trim(), system, turns, tools)
            }
            Protocol.GEMINI -> {
                url = GeminiWire.url(base, provider.model.trim())
                if (key.isNotBlank()) headers["x-goog-api-key"] = key
                body = GeminiWire.buildBody(system, turns, tools)
            }
            Protocol.OFFLINE -> throw ProviderException("The offline demo has no endpoint.")
        }

        val raw = postJson(url, headers, body.toString(), provider, key)
        return try {
            val root = JSONObject(raw)
            when (provider.protocol) {
                Protocol.OPENAI -> OpenAiWire.parseResponse(root)
                Protocol.ANTHROPIC -> AnthropicWire.parseResponse(root)
                Protocol.GEMINI -> GeminiWire.parseResponse(root)
                Protocol.OFFLINE -> throw ProviderException("The offline demo has no endpoint.")
            }
        } catch (e: JSONException) {
            throw ProviderException("${provider.name} returned a response in an unexpected format.")
        }
    }

    private fun postJson(
        urlText: String,
        headers: Map<String, String>,
        body: String,
        provider: ProviderConfig,
        key: String,
    ): String {
        var conn: HttpURLConnection? = null
        try {
            conn = (URL(urlText).openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                doOutput = true
                connectTimeout = CONNECT_TIMEOUT_MS
                readTimeout = READ_TIMEOUT_MS
                instanceFollowRedirects = false
                headers.forEach { (name, value) -> setRequestProperty(name, value) }
                setRequestProperty("User-Agent", "VcodePro/1.0 (Android)")
            }
            conn.outputStream.use { it.write(body.toByteArray(StandardCharsets.UTF_8)) }
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val text = stream?.bufferedReader(StandardCharsets.UTF_8)?.use { reader ->
                val sb = StringBuilder()
                val buf = CharArray(8192)
                while (sb.length < MAX_RESPONSE_CHARS) {
                    val read = reader.read(buf, 0, minOf(buf.size, MAX_RESPONSE_CHARS - sb.length))
                    if (read < 0) break
                    sb.append(buf, 0, read)
                }
                sb.toString()
            }.orEmpty()
            if (code !in 200..299) {
                val detail = apiErrorMessage(text, provider.protocol)
                    ?: "The provider rejected the request."
                throw ProviderException(redact("HTTP $code: $detail", key))
            }
            if (text.isBlank()) throw ProviderException("${provider.name} returned an empty response.")
            return text
        } catch (e: ProviderException) {
            throw e
        } catch (e: SocketTimeoutException) {
            throw ProviderException("${provider.name} took too long to answer. Check the endpoint or your connection and try again.")
        } catch (e: UnknownHostException) {
            throw ProviderException("Couldn't reach ${provider.name}. Check the base URL and your connection.")
        } catch (e: SSLException) {
            throw ProviderException("The secure connection to ${provider.name} failed. Check the base URL.")
        } catch (e: IOException) {
            throw ProviderException(redact("Couldn't reach ${provider.name}: ${e.message ?: "network error"}", key))
        } catch (e: IllegalArgumentException) {
            throw ProviderException("The base URL for ${provider.name} is not valid.")
        } finally {
            conn?.disconnect()
        }
    }

    fun apiErrorMessage(body: String, protocol: Protocol): String? {
        val trimmed = body.trim()
        if (trimmed.isEmpty()) return null
        try {
            val root = JSONObject(trimmed)
            val message = when (protocol) {
                Protocol.ANTHROPIC -> root.optJSONObject("error")?.optString("message")
                Protocol.GEMINI -> root.optJSONObject("error")?.optString("message")
                Protocol.OFFLINE -> null
                Protocol.OPENAI -> {
                    val err = root.opt("error")
                    when (err) {
                        is JSONObject -> err.optString("message").ifBlank { null }
                        is String -> err.ifBlank { null }
                        else -> root.optString("message").ifBlank { null } ?: root.optString("detail").ifBlank { null }
                    }
                }
            }
            if (!message.isNullOrBlank()) return redactSecrets(message).take(400)
        } catch (_: JSONException) {
            // Fall through to plain text.
        }
        val plain = ToolRunner.stripHtml(trimmed).replace(Regex("\\s+"), " ").trim()
        return plain.take(300).ifBlank { null }?.let { redactSecrets(it) }
    }

    private fun redact(text: String, key: String): String {
        var out = text
        if (key.isNotBlank()) out = out.replace(key, "[redacted]")
        return redactSecrets(out)
    }

    private fun redactSecrets(text: String): String = text
        .replace(Regex("(?i)(key=)[^&\\s\"']+"), "$1[redacted]")
        .replace(Regex("(?i)(bearer\\s+)[A-Za-z0-9._\\-]{8,}"), "$1[redacted]")
        .replace(Regex("(?i)(x-api-key[\"':\\s]+)[A-Za-z0-9._\\-]{8,}"), "$1[redacted]")
        .replace(Regex("\\bsk-[A-Za-z0-9._\\-]{8,}"), "[redacted]")
        .replace(Regex("\\bgsk_[A-Za-z0-9._\\-]{8,}"), "[redacted]")
        .replace(Regex("\\bAIza[0-9A-Za-z_\\-]{16,}"), "[redacted]")

    private fun parseArgsObject(raw: String): JSONObject = try {
        JSONObject(raw.ifBlank { "{}" })
    } catch (_: JSONException) {
        JSONObject()
    }
}

// ---- OpenAI-compatible Chat Completions ----

object OpenAiWire {
    fun url(base: String): String =
        if (base.endsWith("/chat/completions")) base else "$base/chat/completions"

    fun buildBody(model: String, system: String, turns: List<ProviderTurn>, tools: List<ToolSpec>): JSONObject {
        val messages = JSONArray()
        messages.put(JSONObject().put("role", "system").put("content", system))
        for (turn in turns) {
            when (turn) {
                is ProviderTurn.User -> messages.put(
                    JSONObject().put("role", "user").put("content", turn.text),
                )
                is ProviderTurn.Assistant -> {
                    val msg = JSONObject().put("role", "assistant")
                    if (!turn.text.isNullOrBlank()) msg.put("content", turn.text)
                    if (turn.calls.isNotEmpty()) {
                        val calls = JSONArray()
                        turn.calls.forEachIndexed { index, call ->
                            val id = call.id.ifBlank { "call_$index" }
                            calls.put(
                                JSONObject()
                                    .put("id", id)
                                    .put("type", "function")
                                    .put(
                                        "function",
                                        JSONObject()
                                            .put("name", call.name)
                                            .put("arguments", call.argsJson.ifBlank { "{}" }),
                                    ),
                            )
                        }
                        msg.put("tool_calls", calls)
                    }
                    if (msg.has("content") || msg.has("tool_calls")) messages.put(msg)
                }
                is ProviderTurn.ToolResult -> messages.put(
                    JSONObject()
                        .put("role", "tool")
                        .put("tool_call_id", turn.callId)
                        .put("content", turn.content.ifBlank { "(no output)" }),
                )
            }
        }
        val toolArray = JSONArray()
        tools.forEach { spec ->
            toolArray.put(
                JSONObject()
                    .put("type", "function")
                    .put(
                        "function",
                        JSONObject()
                            .put("name", spec.name)
                            .put("description", spec.description)
                            .put("parameters", spec.parameters),
                    ),
            )
        }
        return JSONObject()
            .put("model", model)
            .put("messages", messages)
            .put("tools", toolArray)
            .put("tool_choice", "auto")
    }

    fun parseResponse(root: JSONObject): ProviderReply {
        val choices = root.optJSONArray("choices")
        if (choices == null || choices.length() == 0) {
            val err = root.optJSONObject("error")?.optString("message")
            if (!err.isNullOrBlank()) throw ProviderException(err)
            throw ProviderException("OpenAI-compatible provider returned no choices.")
        }
        val message = choices.getJSONObject(0).optJSONObject("message")
            ?: throw ProviderException("OpenAI-compatible provider returned no message.")
        val text = when (val content = message.opt("content")) {
            is String -> content.ifBlank { null }
            is JSONArray -> {
                val sb = StringBuilder()
                for (i in 0 until content.length()) {
                    val part = content.optJSONObject(i) ?: continue
                    val piece = part.optString("text")
                    if (piece.isNotEmpty()) {
                        if (sb.isNotEmpty()) sb.append('\n')
                        sb.append(piece)
                    }
                }
                sb.toString().ifBlank { null }
            }
            else -> null
        }
        val calls = ArrayList<ProviderToolCall>()
        val toolCalls = message.optJSONArray("tool_calls")
        if (toolCalls != null) {
            for (i in 0 until toolCalls.length()) {
                val tc = toolCalls.optJSONObject(i) ?: continue
                val fn = tc.optJSONObject("function") ?: continue
                val name = fn.optString("name").trim()
                if (name.isEmpty()) continue
                val argsRaw = when (val a = fn.opt("arguments")) {
                    is String -> a
                    is JSONObject -> a.toString()
                    else -> "{}"
                }
                calls += ProviderToolCall(
                    id = tc.optString("id").ifBlank { "call_$i" },
                    name = name,
                    argsJson = argsRaw.ifBlank { "{}" },
                )
            }
        }
        // Legacy single function_call shape, still seen on some compatible servers.
        if (calls.isEmpty()) {
            val legacy = message.optJSONObject("function_call")
            if (legacy != null) {
                val name = legacy.optString("name").trim()
                if (name.isNotEmpty()) {
                    calls += ProviderToolCall(
                        id = "call_legacy_0",
                        name = name,
                        argsJson = legacy.optString("arguments", "{}").ifBlank { "{}" },
                    )
                }
            }
        }
        return ProviderReply(text = text, calls = calls)
    }
}

// ---- Anthropic Messages ----

object AnthropicWire {
    fun url(base: String): String = if (base.endsWith("/messages")) base else "$base/messages"

    fun buildBody(model: String, system: String, turns: List<ProviderTurn>, tools: List<ToolSpec>): JSONObject {
        val messages = JSONArray()
        var i = 0
        while (i < turns.size) {
            when (val turn = turns[i]) {
                is ProviderTurn.User -> {
                    messages.put(JSONObject().put("role", "user").put("content", turn.text))
                    i++
                }
                is ProviderTurn.Assistant -> {
                    val blocks = JSONArray()
                    if (!turn.text.isNullOrBlank()) {
                        blocks.put(JSONObject().put("type", "text").put("text", turn.text))
                    }
                    for (call in turn.calls) {
                        blocks.put(
                            JSONObject()
                                .put("type", "tool_use")
                                .put("id", call.id.ifBlank { "toolu_${i}_${blocks.length()}" })
                                .put("name", call.name)
                                .put("input", parseArgsObjectSafe(call.argsJson)),
                        )
                    }
                    if (blocks.length() > 0) {
                        messages.put(JSONObject().put("role", "assistant").put("content", blocks))
                    }
                    i++
                }
                is ProviderTurn.ToolResult -> {
                    // Consecutive tool results must sit in one user message for Anthropic.
                    val blocks = JSONArray()
                    while (i < turns.size && turns[i] is ProviderTurn.ToolResult) {
                        val result = turns[i] as ProviderTurn.ToolResult
                        blocks.put(
                            JSONObject()
                                .put("type", "tool_result")
                                .put("tool_use_id", result.callId)
                                .put("content", result.content.ifBlank { "(no output)" }),
                        )
                        i++
                    }
                    messages.put(JSONObject().put("role", "user").put("content", blocks))
                }
            }
        }
        val toolArray = JSONArray()
        tools.forEach { spec ->
            toolArray.put(
                JSONObject()
                    .put("name", spec.name)
                    .put("description", spec.description)
                    .put("input_schema", spec.parameters),
            )
        }
        return JSONObject()
            .put("model", model)
            .put("max_tokens", 4096)
            .put("system", system)
            .put("messages", messages)
            .put("tools", toolArray)
    }

    private fun parseArgsObjectSafe(raw: String): JSONObject = try {
        JSONObject(raw.ifBlank { "{}" })
    } catch (_: JSONException) {
        JSONObject()
    }

    fun parseResponse(root: JSONObject): ProviderReply {
        val content = root.optJSONArray("content")
            ?: throw ProviderException("Anthropic returned no content blocks.")
        val texts = ArrayList<String>()
        val calls = ArrayList<ProviderToolCall>()
        for (i in 0 until content.length()) {
            val block = content.optJSONObject(i) ?: continue
            when (block.optString("type")) {
                "text" -> {
                    val t = block.optString("text")
                    if (t.isNotEmpty()) texts += t
                }
                "tool_use" -> {
                    val name = block.optString("name").trim()
                    if (name.isEmpty()) continue
                    val input = block.opt("input")
                    val args = when (input) {
                        is JSONObject -> input.toString()
                        is String -> input
                        else -> "{}"
                    }
                    calls += ProviderToolCall(
                        id = block.optString("id").ifBlank { "toolu_$i" },
                        name = name,
                        argsJson = args.ifBlank { "{}" },
                    )
                }
            }
        }
        val text = texts.joinToString("\n").ifBlank { null }
        return ProviderReply(text = text, calls = calls)
    }
}

// ---- Google Gemini generateContent ----

object GeminiWire {
    fun url(base: String, model: String): String {
        val encoded = URLEncoder.encode(model, "UTF-8").replace("+", "%20").replace("%2F", "/")
        return "$base/models/$encoded:generateContent"
    }

    fun buildBody(system: String, turns: List<ProviderTurn>, tools: List<ToolSpec>): JSONObject {
        val contents = JSONArray()
        var i = 0
        while (i < turns.size) {
            when (val turn = turns[i]) {
                is ProviderTurn.User -> {
                    contents.put(
                        JSONObject()
                            .put("role", "user")
                            .put("parts", JSONArray().put(JSONObject().put("text", turn.text))),
                    )
                    i++
                }
                is ProviderTurn.Assistant -> {
                    val parts = JSONArray()
                    if (!turn.text.isNullOrBlank()) parts.put(JSONObject().put("text", turn.text))
                    for (call in turn.calls) {
                        parts.put(
                            JSONObject().put(
                                "functionCall",
                                JSONObject()
                                    .put("name", call.name)
                                    .put("args", parseArgsObjectSafe(call.argsJson)),
                            ),
                        )
                    }
                    if (parts.length() > 0) {
                        contents.put(JSONObject().put("role", "model").put("parts", parts))
                    }
                    i++
                }
                is ProviderTurn.ToolResult -> {
                    val parts = JSONArray()
                    while (i < turns.size && turns[i] is ProviderTurn.ToolResult) {
                        val result = turns[i] as ProviderTurn.ToolResult
                        parts.put(
                            JSONObject().put(
                                "functionResponse",
                                JSONObject()
                                    .put("name", result.name)
                                    .put(
                                        "response",
                                        JSONObject().put("result", result.content.ifBlank { "(no output)" }),
                                    ),
                            ),
                        )
                        i++
                    }
                    contents.put(JSONObject().put("role", "user").put("parts", parts))
                }
            }
        }
        val declarations = JSONArray()
        tools.forEach { spec ->
            declarations.put(
                JSONObject()
                    .put("name", spec.name)
                    .put("description", spec.description)
                    .put("parameters", geminiSchema(spec.parameters)),
            )
        }
        val body = JSONObject()
            .put("system_instruction", JSONObject().put("parts", JSONArray().put(JSONObject().put("text", system))))
            .put("contents", contents)
            .put("tools", JSONArray().put(JSONObject().put("functionDeclarations", declarations)))
        return body
    }

    private fun parseArgsObjectSafe(raw: String): JSONObject = try {
        JSONObject(raw.ifBlank { "{}" })
    } catch (_: JSONException) {
        JSONObject()
    }

    /** Gemini accepts an OpenAPI-subset schema with upper-case type names and no additionalProperties. */
    fun geminiSchema(schema: JSONObject): JSONObject {
        val out = JSONObject()
        val type = schema.optString("type")
        if (type.isNotBlank()) out.put("type", type.uppercase())
        if (schema.has("description")) out.put("description", schema.optString("description"))
        if (schema.has("enum")) out.put("enum", schema.optJSONArray("enum"))
        if (schema.has("nullable")) out.put("nullable", schema.optBoolean("nullable"))
        val properties = schema.optJSONObject("properties")
        if (properties != null) {
            val newProps = JSONObject()
            val keys = properties.keys()
            while (keys.hasNext()) {
                val key = keys.next()
                val value = properties.optJSONObject(key) ?: continue
                newProps.put(key, geminiSchema(value))
            }
            out.put("properties", newProps)
        }
        if (schema.has("required")) out.put("required", schema.optJSONArray("required"))
        val items = schema.optJSONObject("items")
        if (items != null) out.put("items", geminiSchema(items))
        return out
    }

    fun parseResponse(root: JSONObject): ProviderReply {
        val candidates = root.optJSONArray("candidates")
        if (candidates == null || candidates.length() == 0) {
            val feedback = root.optJSONObject("promptFeedback")
            val blockReason = feedback?.optString("blockReason").orEmpty()
            if (blockReason.isNotBlank()) {
                throw ProviderException("Gemini declined the prompt ($blockReason). Try rephrasing it.")
            }
            throw ProviderException("Gemini returned no candidates.")
        }
        val candidate = candidates.optJSONObject(0)
        val parts = candidate?.optJSONObject("content")?.optJSONArray("parts")
        if (parts == null) {
            val reason = candidate?.optString("finishReason").orEmpty()
            if (reason.isNotBlank() && reason != "STOP") {
                throw ProviderException("Gemini stopped before answering ($reason).")
            }
            return ProviderReply(text = null, calls = emptyList())
        }
        val texts = ArrayList<String>()
        val calls = ArrayList<ProviderToolCall>()
        for (i in 0 until parts.length()) {
            val part = parts.optJSONObject(i) ?: continue
            if (part.optBoolean("thought", false)) continue
            val text = part.optString("text")
            if (text.isNotEmpty()) texts += text
            val fn = part.optJSONObject("functionCall")
            if (fn != null) {
                val name = fn.optString("name").trim()
                if (name.isEmpty()) continue
                val args = when (val a = fn.opt("args")) {
                    is JSONObject -> a.toString()
                    is String -> a
                    else -> "{}"
                }
                calls += ProviderToolCall(
                    id = fn.optString("id").ifBlank { "gemini_call_$i" },
                    name = name,
                    argsJson = args.ifBlank { "{}" },
                )
            }
        }
        val text = texts.joinToString("\n").ifBlank { null }
        return ProviderReply(text = text, calls = calls)
    }
}
