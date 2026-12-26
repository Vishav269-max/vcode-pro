package com.vcodepro.app.data

/** Wire protocol a provider speaks. OFFLINE is the built-in deterministic demo engine. */
enum class Protocol(val wire: String, val label: String) {
    OFFLINE("offline", "Offline demo"),
    OPENAI("openai", "OpenAI-compatible"),
    ANTHROPIC("anthropic", "Anthropic"),
    GEMINI("gemini", "Google Gemini");

    companion object {
        fun fromWire(value: String?): Protocol = entries.firstOrNull { it.wire == value } ?: OPENAI
    }
}

enum class ChatMode(val wire: String, val label: String) {
    BUILD("build", "Build"),
    PLAN("plan", "Plan");

    companion object {
        fun fromWire(value: String?): ChatMode = entries.firstOrNull { it.wire == value } ?: BUILD
    }
}

enum class MessageStatus(val wire: String) {
    THINKING("thinking"),
    COMPLETE("complete"),
    ERROR("error"),
    STOPPED("stopped");

    companion object {
        fun fromWire(value: String?): MessageStatus = entries.firstOrNull { it.wire == value } ?: COMPLETE
    }
}

enum class ToolStatus(val wire: String) {
    RUNNING("running"),
    AWAITING_APPROVAL("awaiting_approval"),
    COMPLETED("completed"),
    FAILED("failed"),
    DENIED("denied");

    companion object {
        fun fromWire(value: String?): ToolStatus = entries.firstOrNull { it.wire == value } ?: FAILED
    }
}

enum class ThemeMode(val wire: String, val label: String) {
    DARK("dark", "Dark"),
    LIGHT("light", "Light"),
    SYSTEM("system", "Follow system");

    companion object {
        fun fromWire(value: String?): ThemeMode = entries.firstOrNull { it.wire == value } ?: DARK
    }
}

enum class ApprovalDecision { ALLOW_ONCE, ALLOW_ALWAYS, DENY }

/** Tool names shared by the offline engine, tool runner and provider adapters. */
object ToolNames {
    const val LIST_FILES = "list_files"
    const val READ_FILE = "read_file"
    const val WRITE_FILE = "write_file"
    const val REPLACE_IN_FILE = "replace_in_file"
    const val RUN_COMMAND = "run_command"
    const val FETCH_URL = "fetch_url"

    val all = listOf(LIST_FILES, READ_FILE, WRITE_FILE, REPLACE_IN_FILE, RUN_COMMAND, FETCH_URL)

    fun isWrite(name: String): Boolean = name == WRITE_FILE || name == REPLACE_IN_FILE
    fun isCommand(name: String): Boolean = name == RUN_COMMAND
    fun isReadOnly(name: String): Boolean = name == LIST_FILES || name == READ_FILE || name == FETCH_URL

    fun displayTitle(name: String): String = when (name) {
        LIST_FILES -> "List files"
        READ_FILE -> "Read file"
        WRITE_FILE -> "Write file"
        REPLACE_IN_FILE -> "Edit file"
        RUN_COMMAND -> "Run command"
        FETCH_URL -> "Fetch page"
        else -> name
    }
}

data class ProviderConfig(
    val id: String,
    val name: String,
    val protocol: Protocol,
    val baseUrl: String,
    val model: String,
    val apiKey: String = "",
    val requiresKey: Boolean = true,
    val builtIn: Boolean = true,
    val accentSlot: Int = 0,
    val note: String = "",
) {
    val needsKey: Boolean get() = protocol != Protocol.OFFLINE && requiresKey && apiKey.isBlank()

    /** What the model picker and provider cards show under the name. */
    val subtitle: String
        get() = if (protocol == Protocol.OFFLINE) "No key · starter templates" else "${protocol.label} · $model"

    /** Never include the key in any user-visible error or log. */
    fun maskedKey(): String {
        if (apiKey.isBlank()) return ""
        return if (apiKey.length <= 8) "••••••••" else "••••••••" + apiKey.takeLast(4)
    }
}

data class Workspace(
    val id: String,
    val name: String,
    val slug: String,
    val createdAt: Long,
)

data class Skill(
    val id: String,
    val name: String,
    val instructions: String,
    val createdAt: Long,
)

data class UndoEntry(
    val id: String,
    val toolCallId: String,
    val path: String,
    val previousContent: String?,
    val existed: Boolean,
)

data class ToolCall(
    val id: String,
    val providerCallId: String = "",
    val name: String,
    val title: String,
    val detail: String,
    val argsJson: String = "{}",
    val output: String = "",
    val status: ToolStatus = ToolStatus.RUNNING,
    val undoable: Boolean = false,
) {
    val iconKey: String get() = name
}

data class ChatMessage(
    val id: String,
    val role: String,
    val text: String = "",
    val toolCalls: List<ToolCall> = emptyList(),
    val status: MessageStatus = MessageStatus.COMPLETE,
    val createdAt: Long,
    val errorText: String? = null,
) {
    val isUser: Boolean get() = role == "user"
    val isAssistant: Boolean get() = role == "assistant"
}

data class ChatSession(
    val id: String,
    val title: String,
    val workspaceId: String,
    val workspaceName: String,
    val mode: ChatMode,
    val providerId: String,
    val providerName: String,
    val model: String,
    val messages: List<ChatMessage> = emptyList(),
    val undoStack: List<UndoEntry> = emptyList(),
    val createdAt: Long,
    val updatedAt: Long,
) {
    val hasPendingRun: Boolean
        get() = messages.any { it.role == "assistant" && it.status == MessageStatus.THINKING }
}

data class AppSettings(
    val theme: ThemeMode = ThemeMode.DARK,
    val dynamicColor: Boolean = false,
    val autoApproveEdits: Boolean = true,
    val autoApproveCommands: Boolean = false,
    val activeProviderId: String = "offline",
)

data class AppState(
    val version: Int = 1,
    val providers: List<ProviderConfig>,
    val workspaces: List<Workspace>,
    val sessions: List<ChatSession>,
    val skills: List<Skill>,
    val settings: AppSettings,
)
