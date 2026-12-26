package com.vcodepro.app.data

import org.json.JSONArray
import org.json.JSONObject

/** JSON persistence for the single app-state document (filesDir/state.json). */
object StateCodec {

    fun encode(state: AppState): String = JSONObject().apply {
        put("version", state.version)
        put("providers", JSONArray().apply { state.providers.forEach { put(providerToJson(it)) } })
        put("workspaces", JSONArray().apply { state.workspaces.forEach { put(workspaceToJson(it)) } })
        put("sessions", JSONArray().apply { state.sessions.forEach { put(sessionToJson(it)) } })
        put("skills", JSONArray().apply { state.skills.forEach { put(skillToJson(it)) } })
        put("settings", settingsToJson(state.settings))
    }.toString()

    fun decode(text: String): AppState {
        val root = JSONObject(text)
        val providers = root.optJSONArray("providers").mapObjects { providerFromJson(it) }
        val workspaces = root.optJSONArray("workspaces").mapObjects { workspaceFromJson(it) }
        val sessions = root.optJSONArray("sessions").mapObjects { sessionFromJson(it) }
        val skills = root.optJSONArray("skills").mapObjects { skillFromJson(it) }
        val settings = root.optJSONObject("settings")?.let { settingsFromJson(it) } ?: AppSettings()
        return AppState(
            version = root.optInt("version", 1),
            providers = providers.ifEmpty { ProviderPresets.defaults() },
            workspaces = workspaces,
            sessions = sessions,
            skills = skills,
            settings = settings,
        )
    }

    private fun <T> JSONArray?.mapObjects(transform: (JSONObject) -> T): List<T> {
        if (this == null) return emptyList()
        val out = ArrayList<T>(length())
        for (i in 0 until length()) {
            val obj = optJSONObject(i) ?: continue
            out += transform(obj)
        }
        return out
    }

    private fun JSONObject.stringOrNull(key: String): String? =
        if (has(key) && !isNull(key)) optString(key) else null

    private fun JSONObject.putNullable(key: String, value: String?) {
        put(key, value ?: JSONObject.NULL)
    }

    private fun providerToJson(p: ProviderConfig) = JSONObject().apply {
        put("id", p.id)
        put("name", p.name)
        put("protocol", p.protocol.wire)
        put("baseUrl", p.baseUrl)
        put("model", p.model)
        put("apiKey", p.apiKey)
        put("requiresKey", p.requiresKey)
        put("builtIn", p.builtIn)
        put("accentSlot", p.accentSlot)
        put("note", p.note)
    }

    private fun providerFromJson(o: JSONObject) = ProviderConfig(
        id = o.optString("id"),
        name = o.optString("name"),
        protocol = Protocol.fromWire(o.stringOrNull("protocol")),
        baseUrl = o.optString("baseUrl"),
        model = o.optString("model"),
        apiKey = o.optString("apiKey"),
        requiresKey = o.optBoolean("requiresKey", true),
        builtIn = o.optBoolean("builtIn", true),
        accentSlot = o.optInt("accentSlot", 0),
        note = o.optString("note"),
    )

    private fun workspaceToJson(w: Workspace) = JSONObject().apply {
        put("id", w.id)
        put("name", w.name)
        put("slug", w.slug)
        put("createdAt", w.createdAt)
    }

    private fun workspaceFromJson(o: JSONObject) = Workspace(
        id = o.optString("id"),
        name = o.optString("name"),
        slug = o.optString("slug"),
        createdAt = o.optLong("createdAt", 0L),
    )

    private fun skillToJson(s: Skill) = JSONObject().apply {
        put("id", s.id)
        put("name", s.name)
        put("instructions", s.instructions)
        put("createdAt", s.createdAt)
    }

    private fun skillFromJson(o: JSONObject) = Skill(
        id = o.optString("id"),
        name = o.optString("name"),
        instructions = o.optString("instructions"),
        createdAt = o.optLong("createdAt", 0L),
    )

    private fun undoToJson(u: UndoEntry) = JSONObject().apply {
        put("id", u.id)
        put("toolCallId", u.toolCallId)
        put("path", u.path)
        put("existed", u.existed)
        putNullable("previousContent", u.previousContent)
    }

    private fun undoFromJson(o: JSONObject) = UndoEntry(
        id = o.optString("id"),
        toolCallId = o.optString("toolCallId"),
        path = o.optString("path"),
        previousContent = o.stringOrNull("previousContent"),
        existed = o.optBoolean("existed", false),
    )

    private fun toolToJson(t: ToolCall) = JSONObject().apply {
        put("id", t.id)
        put("providerCallId", t.providerCallId)
        put("name", t.name)
        put("title", t.title)
        put("detail", t.detail)
        put("argsJson", t.argsJson)
        put("output", t.output)
        put("status", t.status.wire)
        put("undoable", t.undoable)
    }

    private fun toolFromJson(o: JSONObject) = ToolCall(
        id = o.optString("id"),
        providerCallId = o.optString("providerCallId"),
        name = o.optString("name"),
        title = o.optString("title"),
        detail = o.optString("detail"),
        argsJson = o.optString("argsJson", "{}"),
        output = o.optString("output"),
        status = ToolStatus.fromWire(o.stringOrNull("status")),
        undoable = o.optBoolean("undoable", false),
    )

    private fun messageToJson(m: ChatMessage) = JSONObject().apply {
        put("id", m.id)
        put("role", m.role)
        put("text", m.text)
        put("status", m.status.wire)
        put("createdAt", m.createdAt)
        putNullable("errorText", m.errorText)
        put("toolCalls", JSONArray().apply { m.toolCalls.forEach { put(toolToJson(it)) } })
    }

    private fun messageFromJson(o: JSONObject) = ChatMessage(
        id = o.optString("id"),
        role = o.optString("role", "assistant"),
        text = o.optString("text"),
        toolCalls = o.optJSONArray("toolCalls").mapObjects { toolFromJson(it) },
        status = MessageStatus.fromWire(o.stringOrNull("status")),
        createdAt = o.optLong("createdAt", 0L),
        errorText = o.stringOrNull("errorText"),
    )

    private fun sessionToJson(s: ChatSession) = JSONObject().apply {
        put("id", s.id)
        put("title", s.title)
        put("workspaceId", s.workspaceId)
        put("workspaceName", s.workspaceName)
        put("mode", s.mode.wire)
        put("providerId", s.providerId)
        put("providerName", s.providerName)
        put("model", s.model)
        put("messages", JSONArray().apply { s.messages.forEach { put(messageToJson(it)) } })
        put("undoStack", JSONArray().apply { s.undoStack.forEach { put(undoToJson(it)) } })
        put("createdAt", s.createdAt)
        put("updatedAt", s.updatedAt)
    }

    private fun sessionFromJson(o: JSONObject) = ChatSession(
        id = o.optString("id"),
        title = o.optString("title"),
        workspaceId = o.optString("workspaceId"),
        workspaceName = o.optString("workspaceName"),
        mode = ChatMode.fromWire(o.stringOrNull("mode")),
        providerId = o.optString("providerId", "offline"),
        providerName = o.optString("providerName"),
        model = o.optString("model"),
        messages = o.optJSONArray("messages").mapObjects { messageFromJson(it) },
        undoStack = o.optJSONArray("undoStack").mapObjects { undoFromJson(it) },
        createdAt = o.optLong("createdAt", 0L),
        updatedAt = o.optLong("updatedAt", 0L),
    )

    private fun settingsToJson(s: AppSettings) = JSONObject().apply {
        put("theme", s.theme.wire)
        put("dynamicColor", s.dynamicColor)
        put("autoApproveEdits", s.autoApproveEdits)
        put("autoApproveCommands", s.autoApproveCommands)
        put("activeProviderId", s.activeProviderId)
    }

    private fun settingsFromJson(o: JSONObject) = AppSettings(
        theme = ThemeMode.fromWire(o.stringOrNull("theme")),
        dynamicColor = o.optBoolean("dynamicColor", false),
        autoApproveEdits = o.optBoolean("autoApproveEdits", true),
        autoApproveCommands = o.optBoolean("autoApproveCommands", false),
        activeProviderId = o.optString("activeProviderId", ProviderPresets.OFFLINE_ID),
    )
}
