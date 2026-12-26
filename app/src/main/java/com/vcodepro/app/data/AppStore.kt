package com.vcodepro.app.data

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.vcodepro.app.agent.AgentHost
import com.vcodepro.app.agent.AgentRunner
import com.vcodepro.app.agent.FileEntry
import com.vcodepro.app.agent.ToolException
import com.vcodepro.app.agent.ToolOutcome
import com.vcodepro.app.agent.ToolRunner
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.util.UUID

data class ApprovalRequest(
    val sessionId: String,
    val messageId: String,
    val toolCallId: String,
    val toolName: String,
    val title: String,
    val detail: String,
)

/**
 * Single source of truth for Vcode Pro. Holds one immutable [AppState] snapshot in Compose state,
 * persists it to filesDir/state.json after every change, and runs the agent loop off the main thread.
 */
class AppStore(context: Context) : AgentHost {

    private val filesDir: File = context.applicationContext.filesDir
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val saveMutex = Mutex()
    private val approvalMutex = Mutex()
    private val runner = AgentRunner(this)
    private var loadNotice: String? = null

    var state by mutableStateOf(loadState())
        private set

    var approval by mutableStateOf<ApprovalRequest?>(null)
        private set

    var runningSessionId by mutableStateOf<String?>(null)
        private set

    var runningMessageId by mutableStateOf<String?>(null)
        private set

    var notice by mutableStateOf<String?>(null)
        private set

    private var runJob: Job? = null
    private var approvalDeferred: CompletableDeferred<ApprovalDecision>? = null

    init {
        loadNotice?.let { notice = it }
        loadNotice = null
        persist()
    }

    // ---- Loading, normalising and persistence ----

    private fun loadState(): AppState {
        val file = File(filesDir, "state.json")
        if (!file.exists()) {
            return normalize(
                AppState(
                    providers = ProviderPresets.defaults(),
                    workspaces = emptyList(),
                    sessions = emptyList(),
                    skills = emptyList(),
                    settings = AppSettings(),
                )
            )
        }
        val raw = try {
            StateCodec.decode(file.readText())
        } catch (_: Exception) {
            loadNotice = "Saved data could not be read, so Vcode Pro started with fresh local state."
            AppState(
                providers = ProviderPresets.defaults(),
                workspaces = emptyList(),
                sessions = emptyList(),
                skills = emptyList(),
                settings = AppSettings(),
            )
        }
        return normalize(raw)
    }

    private fun normalize(raw: AppState): AppState {
        val now = System.currentTimeMillis()
        // Built-in presets always exist; user edits to their fields are preserved.
        val builtIns = ProviderPresets.defaults().map { preset ->
            raw.providers.firstOrNull { it.id == preset.id } ?: preset
        }
        val customs = raw.providers.filter { !it.builtIn && it.id.isNotBlank() && it.id !in builtIns.map { b -> b.id } }
        val providers = (builtIns + customs).distinctBy { it.id }
        val activeId = raw.settings.activeProviderId.takeIf { id -> providers.any { it.id == id } }
            ?: ProviderPresets.OFFLINE_ID
        val settings = raw.settings.copy(activeProviderId = activeId)

        var workspaces = raw.workspaces.distinctBy { it.id }
        if (workspaces.isEmpty()) {
            workspaces = listOf(createStarterWorkspace(now))
        }
        workspaces.forEach { ws ->
            try {
                ToolRunner.workspaceRoot(filesDir, ws.slug).mkdirs()
            } catch (_: Exception) {
                // App-private storage; if this ever fails the Files screen will surface it.
            }
        }

        var interrupted = false
        val sessions = raw.sessions.map { session ->
            val messages = session.messages.map { msg ->
                val pendingTool = msg.toolCalls.any { it.status == ToolStatus.RUNNING || it.status == ToolStatus.AWAITING_APPROVAL }
                if (msg.isAssistant && (msg.status == MessageStatus.THINKING || pendingTool)) {
                    interrupted = true
                    val fixedCalls = msg.toolCalls.map { call ->
                        if (call.status == ToolStatus.RUNNING || call.status == ToolStatus.AWAITING_APPROVAL) {
                            call.copy(status = ToolStatus.DENIED, output = "Interrupted when the app closed.")
                        } else call
                    }
                    if (msg.status == MessageStatus.THINKING) {
                        msg.copy(
                            status = MessageStatus.ERROR,
                            toolCalls = fixedCalls,
                            errorText = "The app closed before this run finished. Send the message again to retry.",
                        )
                    } else {
                        msg.copy(toolCalls = fixedCalls)
                    }
                } else msg
            }
            session.copy(messages = messages)
        }
        if (interrupted) {
            loadNotice = "A run was interrupted when the app closed. Review the steps in that chat."
        }
        return raw.copy(providers = providers, workspaces = workspaces, sessions = sessions, settings = settings, version = 1)
    }

    private fun createStarterWorkspace(now: Long): Workspace {
        val slug = "starter"
        val dir = ToolRunner.workspaceRoot(filesDir, slug)
        val readme = File(dir, "README.md")
        if (!readme.exists()) {
            try {
                readme.writeText(STARTER_README)
            } catch (_: IOException) {
                // Non-fatal; the workspace still opens.
            }
        }
        return Workspace(id = "ws-starter", name = "Starter project", slug = slug, createdAt = now)
    }

    private fun persist() {
        val json = try {
            StateCodec.encode(state)
        } catch (_: Exception) {
            return
        }
        scope.launch(Dispatchers.IO) {
            saveMutex.withLock {
                try {
                    val target = File(filesDir, "state.json")
                    val tmp = File(filesDir, "state.json.tmp")
                    tmp.writeText(json)
                    if (!tmp.renameTo(target)) {
                        target.writeText(json)
                        tmp.delete()
                    }
                } catch (_: IOException) {
                    // Keep running in memory; the next mutation retries the write.
                }
            }
        }
    }

    private fun mutate(transform: (AppState) -> AppState) {
        state = transform(state)
        persist()
    }

    fun notify(message: String) {
        notice = message
    }

    fun consumeNotice() {
        notice = null
    }

    fun close() {
        approvalDeferred?.complete(ApprovalDecision.DENY)
        approvalDeferred = null
        scope.cancel()
    }

    // ---- Lookups ----

    fun providerById(id: String): ProviderConfig? = state.providers.firstOrNull { it.id == id }

    fun activeProvider(): ProviderConfig =
        state.providers.firstOrNull { it.id == state.settings.activeProviderId } ?: ProviderPresets.offline()

    fun workspaceById(id: String): Workspace? = state.workspaces.firstOrNull { it.id == id }

    fun sessionById(id: String): ChatSession? = state.sessions.firstOrNull { it.id == id }

    fun workspaceRoot(workspace: Workspace): File = ToolRunner.workspaceRoot(filesDir, workspace.slug)

    fun workspaceRootFor(id: String): File? = workspaceById(id)?.let { workspaceRoot(it) }

    private fun newId(prefix: String): String = prefix + UUID.randomUUID().toString().take(12)

    // ---- Settings and providers ----

    fun setTheme(mode: ThemeMode) {
        mutate { it.copy(settings = it.settings.copy(theme = mode)) }
    }

    fun setDynamicColor(enabled: Boolean) {
        mutate { it.copy(settings = it.settings.copy(dynamicColor = enabled)) }
    }

    fun setAutoApproveEdits(enabled: Boolean) {
        mutate { it.copy(settings = it.settings.copy(autoApproveEdits = enabled)) }
        if (enabled) notify("File edits and writes will run without asking.") else notify("File edits and writes will ask first.")
    }

    fun setAutoApproveCommands(enabled: Boolean) {
        mutate { it.copy(settings = it.settings.copy(autoApproveCommands = enabled)) }
        if (enabled) notify("Commands will run without asking. Plan mode still blocks them.") else notify("Commands will ask before running.")
    }

    fun setActiveProvider(providerId: String) {
        if (state.providers.none { it.id == providerId }) return
        mutate { it.copy(settings = it.settings.copy(activeProviderId = providerId)) }
    }

    /** Pick the model for the current chat, and remember it as the default for new chats. */
    fun selectProviderForSession(sessionId: String, providerId: String) {
        val provider = providerById(providerId) ?: return
        mutate { current ->
            val sessions = current.sessions.map { session ->
                if (session.id == sessionId) {
                    session.copy(providerId = provider.id, providerName = provider.name, model = provider.model)
                } else session
            }
            current.copy(
                sessions = sessions,
                settings = current.settings.copy(activeProviderId = providerId),
            )
        }
    }

    fun saveProvider(config: ProviderConfig, makeActive: Boolean) {
        mutate { current ->
            val exists = current.providers.any { it.id == config.id }
            val providers = if (exists) current.providers.map { if (it.id == config.id) config else it } else current.providers + config
            val active = if (makeActive) config.id else current.settings.activeProviderId
            current.copy(providers = providers, settings = current.settings.copy(activeProviderId = active))
        }
    }

    fun deleteCustomProvider(providerId: String) {
        val provider = providerById(providerId) ?: return
        if (provider.builtIn) return
        mutate { current ->
            val remaining = current.providers.filter { it.id != providerId }
            val active = if (current.settings.activeProviderId == providerId) ProviderPresets.OFFLINE_ID else current.settings.activeProviderId
            current.copy(providers = remaining, settings = current.settings.copy(activeProviderId = active))
        }
        notify("Custom endpoint removed.")
    }

    // ---- Workspaces and files ----

    fun createWorkspace(rawName: String): Workspace? {
        val name = rawName.trim().replace(Regex("\\s+"), " ").take(48)
        if (name.isEmpty()) return null
        val baseSlug = name.lowercase()
            .replace(Regex("[^a-z0-9]+"), "-")
            .trim('-')
            .take(28)
            .ifBlank { "workspace" }
        var slug = baseSlug
        var suffix = 2
        while (state.workspaces.any { it.slug == slug }) {
            slug = "$baseSlug-$suffix"
            suffix++
        }
        val workspace = Workspace(id = newId("ws-"), name = name, slug = slug, createdAt = System.currentTimeMillis())
        try {
            workspaceRoot(workspace).mkdirs()
        } catch (_: Exception) {
            return null
        }
        mutate { it.copy(workspaces = it.workspaces + workspace) }
        return workspace
    }

    fun setSessionMode(sessionId: String, mode: ChatMode) {
        if (runningSessionId == sessionId) return
        mutate { current ->
            current.copy(
                sessions = current.sessions.map { session ->
                    if (session.id == sessionId) session.copy(mode = mode) else session
                }
            )
        }
    }

    suspend fun loadWorkspaceEntries(workspaceId: String): List<FileEntry> = withContext(Dispatchers.IO) {
        val workspace = workspaceById(workspaceId) ?: return@withContext emptyList()
        try {
            ToolRunner.listEntries(workspaceRoot(workspace))
        } catch (_: Exception) {
            emptyList()
        }
    }

    suspend fun readWorkspaceFile(workspaceId: String, relPath: String): Result<String> = withContext(Dispatchers.IO) {
        try {
            val workspace = workspaceById(workspaceId) ?: throw ToolException("Workspace not found.")
            Result.success(ToolRunner.readForEditor(workspaceRoot(workspace), relPath))
        } catch (e: ToolException) {
            Result.failure(e)
        } catch (e: IOException) {
            Result.failure(ToolException("Could not read file: ${e.message ?: "I/O error"}"))
        }
    }

    suspend fun saveWorkspaceFile(workspaceId: String, relPath: String, content: String): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            val workspace = workspaceById(workspaceId) ?: throw ToolException("Workspace not found.")
            val outcome = ToolRunner.writeFile(workspaceRoot(workspace), relPath, content, newId("editor-"))
            if (outcome.ok) Result.success(Unit) else Result.failure(ToolException(outcome.output))
        } catch (e: ToolException) {
            Result.failure(e)
        }
    }

    suspend fun createWorkspaceFile(workspaceId: String, relPath: String): Result<String> = withContext(Dispatchers.IO) {
        try {
            val workspace = workspaceById(workspaceId) ?: throw ToolException("Workspace not found.")
            val root = workspaceRoot(workspace)
            val outcome = ToolRunner.createEmptyFile(root, relPath)
            if (outcome.ok) {
                val resolved = ToolRunner.resolve(root, relPath)
                Result.success(ToolRunner.relativePath(root, resolved))
            } else {
                Result.failure(ToolException(outcome.output))
            }
        } catch (e: ToolException) {
            Result.failure(e)
        }
    }

    suspend fun deleteWorkspaceFile(workspaceId: String, relPath: String): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            val workspace = workspaceById(workspaceId) ?: throw ToolException("Workspace not found.")
            val outcome = ToolRunner.deleteFile(workspaceRoot(workspace), relPath)
            if (outcome.ok) Result.success(Unit) else Result.failure(ToolException(outcome.output))
        } catch (e: ToolException) {
            Result.failure(e)
        }
    }

    /**
     * Run a command from the Files screen with the same approval policy as the agent.
     * Suspends while an approval dialog is open.
     */
    suspend fun runCommandWithApproval(workspaceId: String, command: String): ToolOutcome {
        val trimmed = command.trim()
        if (trimmed.isEmpty()) return ToolOutcome(false, "Enter a command to run.")
        val workspace = workspaceById(workspaceId) ?: return ToolOutcome(false, "Workspace not found.")
        if (!state.settings.autoApproveCommands) {
            val decision = requestApprovalFromSheet(ToolNames.RUN_COMMAND, "Run command", trimmed)
            if (decision == ApprovalDecision.DENY) return ToolOutcome(false, "Denied by you. Nothing was run.")
        } else {
            notify("Auto-approve commands is on, so this command was not sent for approval.")
        }
        return withContext(Dispatchers.IO) { ToolRunner.runCommand(workspaceRoot(workspace), trimmed) }
    }

    private suspend fun requestApprovalFromSheet(toolName: String, title: String, detail: String): ApprovalDecision {
        val request = ApprovalRequest(
            sessionId = "",
            messageId = "",
            toolCallId = "sheet-" + UUID.randomUUID().toString().take(8),
            toolName = toolName,
            title = title,
            detail = detail,
        )
        return approvalMutex.withLock { showApproval(request) }
    }

    // ---- Skills ----

    fun saveSkill(name: String, instructions: String) {
        val cleanName = name.trim().replace(Regex("\\s+"), " ").take(60)
        val cleanInstructions = instructions.trim().take(6000)
        if (cleanName.isEmpty() || cleanInstructions.isEmpty()) return
        val skill = Skill(id = newId("skill-"), name = cleanName, instructions = cleanInstructions, createdAt = System.currentTimeMillis())
        mutate { it.copy(skills = it.skills + skill) }
    }

    fun updateSkill(id: String, name: String, instructions: String) {
        val cleanName = name.trim().replace(Regex("\\s+"), " ").take(60)
        val cleanInstructions = instructions.trim().take(6000)
        if (cleanName.isEmpty() || cleanInstructions.isEmpty()) return
        mutate { current ->
            current.copy(
                skills = current.skills.map {
                    if (it.id == id) it.copy(name = cleanName, instructions = cleanInstructions) else it
                }
            )
        }
    }

    fun deleteSkill(id: String) {
        mutate { it.copy(skills = it.skills.filterNot { s -> s.id == id }) }
    }

    // ---- Chats and undo ----

    private fun makeTitle(prompt: String): String {
        val line = prompt.lineSequence().firstOrNull()?.trim()?.replace(Regex("\\s+"), " ").orEmpty()
        if (line.isEmpty()) return "New chat"
        return if (line.length <= 48) line else line.take(47).trimEnd() + "…"
    }

    /**
     * Send a prompt. Pass a null [sessionId] to create a session from the draft chat.
     * Returns the session id that now owns the run, or null if nothing could start.
     */
    fun sendPrompt(sessionId: String?, workspaceId: String, mode: ChatMode, prompt: String): String? {
        val text = prompt.trim()
        if (text.isEmpty()) return null
        if (runningSessionId != null) {
            notify("A chat is already running. Stop it before sending another message.")
            return null
        }
        val now = System.currentTimeMillis()
        val userMsg = ChatMessage(newId("msg-"), "user", text = text, status = MessageStatus.COMPLETE, createdAt = now)
        val assistantId = newId("msg-")
        val assistantMsg = ChatMessage(assistantId, "assistant", text = "", status = MessageStatus.THINKING, createdAt = now + 1)

        if (sessionId == null) {
            val workspace = workspaceById(workspaceId) ?: state.workspaces.firstOrNull()
            if (workspace == null) {
                notify("Create a workspace before sending a message.")
                return null
            }
            val provider = activeProvider()
            val created = ChatSession(
                id = newId("chat-"),
                title = makeTitle(text),
                workspaceId = workspace.id,
                workspaceName = workspace.name,
                mode = mode,
                providerId = provider.id,
                providerName = provider.name,
                model = provider.model,
                messages = listOf(userMsg, assistantMsg),
                createdAt = now,
                updatedAt = now,
            )
            mutate { it.copy(sessions = listOf(created) + it.sessions) }
            launchRun(created, text, assistantId, provider, workspace, emptyList())
            return created.id
        }

        val existing = sessionById(sessionId) ?: return null
        mutate { current ->
            current.copy(
                sessions = current.sessions.map { session ->
                    if (session.id == sessionId) {
                        session.copy(messages = session.messages + userMsg + assistantMsg, updatedAt = now)
                    } else session
                }
            )
        }
        val updated = existing.copy(messages = existing.messages + userMsg + assistantMsg, updatedAt = now)
        val provider = providerById(existing.providerId)
        val workspace = workspaceById(existing.workspaceId)
        if (provider == null) {
            failImmediately(sessionId, assistantId, "That provider was removed. Pick another model and try again.")
        } else if (workspace == null) {
            failImmediately(sessionId, assistantId, "This chat's workspace folder is missing. Create a workspace from Files and start a new chat.")
        } else {
            launchRun(updated, text, assistantId, provider, workspace, existing.messages)
        }
        return sessionId
    }

    private fun failImmediately(sessionId: String, messageId: String, error: String) {
        mutate { current ->
            current.copy(
                sessions = current.sessions.map { session ->
                    if (session.id != sessionId) session else session.copy(
                        messages = session.messages.map { msg ->
                            if (msg.id == messageId) msg.copy(status = MessageStatus.ERROR, errorText = error) else msg
                        },
                        updatedAt = System.currentTimeMillis(),
                    )
                }
            )
        }
    }

    private fun launchRun(
        session: ChatSession,
        prompt: String,
        assistantMessageId: String,
        provider: ProviderConfig,
        workspace: Workspace,
        priorMessages: List<ChatMessage>,
    ) {
        if (provider.protocol != Protocol.OFFLINE && provider.requiresKey && provider.apiKey.isBlank()) {
            failImmediately(session.id, assistantMessageId, "Add a key for this provider before sending.")
            return
        }
        val root = workspaceRoot(workspace)
        val sessionSnapshot = session.copy(mode = session.mode, workspaceName = workspace.name)
        val skills = state.skills.toList()
        runningSessionId = session.id
        runningMessageId = assistantMessageId
        val job = scope.launch(start = CoroutineStart.LAZY) {
            try {
                runner.run(
                    session = sessionSnapshot,
                    messageId = assistantMessageId,
                    prompt = prompt,
                    provider = provider,
                    workspaceRoot = root,
                    skills = skills,
                    priorMessages = priorMessages,
                )
            } finally {
                if (runningMessageId == assistantMessageId) {
                    runningSessionId = null
                    runningMessageId = null
                    runJob = null
                    if (approval?.messageId == assistantMessageId) {
                        approval = null
                        approvalDeferred = null
                    }
                }
            }
        }
        runJob = job
        job.start()
    }

    fun stopRun() {
        val sessionId = runningSessionId ?: return
        val messageId = runningMessageId ?: return
        val session = sessionById(sessionId)
        val message = session?.messages?.firstOrNull { it.id == messageId }
        val hadProgress = message?.toolCalls?.any {
            it.status == ToolStatus.COMPLETED || it.status == ToolStatus.FAILED || it.status == ToolStatus.RUNNING
        } == true
        val ownApprovalOpen = approval?.messageId == messageId
        if (ownApprovalOpen) {
            val deferred = approvalDeferred
            approvalDeferred = null
            approval = null
            deferred?.complete(ApprovalDecision.DENY)
        }
        runJob?.cancel()
        runJob = null
        runningSessionId = null
        runningMessageId = null
        val now = System.currentTimeMillis()
        mutate { current ->
            current.copy(
                sessions = current.sessions.map { s ->
                    if (s.id != sessionId) s else s.copy(
                        messages = s.messages.map { msg ->
                            if (msg.id != messageId) msg else msg.copy(
                                status = MessageStatus.STOPPED,
                                toolCalls = msg.toolCalls.map { call ->
                                    when (call.status) {
                                        ToolStatus.RUNNING -> call.copy(status = ToolStatus.DENIED, output = "Stopped by you.")
                                        ToolStatus.AWAITING_APPROVAL -> call.copy(status = ToolStatus.DENIED, output = "Stopped before approval.")
                                        else -> call
                                    }
                                },
                            )
                        },
                        updatedAt = now,
                    )
                }
            )
        }
        notice = if (hadProgress) "Stopped. Review the steps below before relying on the result." else "Stopped. Your files are as they were."
    }

    fun deleteSession(sessionId: String): Boolean {
        if (runningSessionId == sessionId) {
            notify("Stop the running chat before deleting it.")
            return false
        }
        mutate { current -> current.copy(sessions = current.sessions.filterNot { it.id == sessionId }) }
        return true
    }

    fun undoLast(sessionId: String): Boolean {
        if (runningSessionId != null) {
            notify("Stop the running chat before undoing file changes.")
            return false
        }
        val session = sessionById(sessionId) ?: return false
        val entry = session.undoStack.lastOrNull()
        if (entry == null) {
            notify("Nothing to undo in this chat.")
            return false
        }
        val workspace = workspaceById(session.workspaceId)
        if (workspace == null) {
            notify("Couldn't undo: the workspace for this chat is missing.")
            return false
        }
        val outcome = ToolRunner.applyUndo(workspaceRoot(workspace), entry)
        if (!outcome.ok) {
            notify("Couldn't undo: ${outcome.output}")
            return false
        }
        val now = System.currentTimeMillis()
        mutate { current ->
            current.copy(
                sessions = current.sessions.map { s ->
                    if (s.id != sessionId) s else s.copy(
                        undoStack = s.undoStack.dropLast(1),
                        messages = s.messages.map { msg ->
                            msg.copy(
                                toolCalls = msg.toolCalls.map { call ->
                                    if (call.id == entry.toolCallId) {
                                        call.copy(undoable = false, output = call.output.trimEnd() + "\nUndone: ${outcome.output}")
                                    } else call
                                }
                            )
                        },
                        updatedAt = now,
                    )
                }
            )
        }
        notify("Last file change undone.")
        return true
    }

    // ---- AgentHost ----

    override fun autoApproved(toolName: String): Boolean = when {
        ToolNames.isWrite(toolName) -> state.settings.autoApproveEdits
        ToolNames.isCommand(toolName) -> state.settings.autoApproveCommands
        else -> true
    }

    override suspend fun requestApproval(sessionId: String, messageId: String, call: ToolCall): ApprovalDecision {
        val request = ApprovalRequest(
            sessionId = sessionId,
            messageId = messageId,
            toolCallId = call.id,
            toolName = call.name,
            title = call.title,
            detail = call.detail,
        )
        return approvalMutex.withLock { showApproval(request) }
    }

    private suspend fun showApproval(request: ApprovalRequest): ApprovalDecision {
        val deferred = CompletableDeferred<ApprovalDecision>()
        approvalDeferred = deferred
        approval = request
        return try {
            deferred.await()
        } catch (e: CancellationException) {
            throw e
        } finally {
            if (approvalDeferred === deferred) {
                approvalDeferred = null
                if (approval == request) approval = null
            }
        }
    }

    fun resolveApproval(decision: ApprovalDecision) {
        val request = approval ?: return
        if (decision == ApprovalDecision.ALLOW_ALWAYS) {
            when {
                ToolNames.isWrite(request.toolName) -> {
                    mutate { it.copy(settings = it.settings.copy(autoApproveEdits = true)) }
                }
                ToolNames.isCommand(request.toolName) -> {
                    mutate { it.copy(settings = it.settings.copy(autoApproveCommands = true)) }
                }
            }
        }
        val deferred = approvalDeferred
        approvalDeferred = null
        approval = null
        deferred?.complete(decision)
    }

    override fun addToolCall(sessionId: String, messageId: String, call: ToolCall) {
        val now = System.currentTimeMillis()
        mutate { current ->
            current.copy(
                sessions = current.sessions.map { session ->
                    if (session.id != sessionId) session else session.copy(
                        messages = session.messages.map { msg ->
                            if (msg.id == messageId) msg.copy(toolCalls = msg.toolCalls + call) else msg
                        },
                        updatedAt = now,
                    )
                }
            )
        }
    }

    override fun setToolCallState(
        sessionId: String,
        messageId: String,
        toolCallId: String,
        status: ToolStatus,
        output: String?,
    ) {
        val now = System.currentTimeMillis()
        mutate { current ->
            current.copy(
                sessions = current.sessions.map { session ->
                    if (session.id != sessionId) session else session.copy(
                        messages = session.messages.map { msg ->
                            if (msg.id != messageId) msg else msg.copy(
                                toolCalls = msg.toolCalls.map { call ->
                                    if (call.id == toolCallId) {
                                        call.copy(status = status, output = output ?: call.output)
                                    } else call
                                }
                            )
                        },
                        updatedAt = now,
                    )
                }
            )
        }
    }

    override fun completeToolCall(sessionId: String, messageId: String, toolCallId: String, outcome: ToolOutcome) {
        val now = System.currentTimeMillis()
        mutate { current ->
            current.copy(
                sessions = current.sessions.map { session ->
                    if (session.id != sessionId) session else session.copy(
                        messages = session.messages.map { msg ->
                            if (msg.id != messageId) msg else msg.copy(
                                toolCalls = msg.toolCalls.map { call ->
                                    if (call.id == toolCallId) {
                                        call.copy(
                                            status = if (outcome.ok) ToolStatus.COMPLETED else ToolStatus.FAILED,
                                            output = outcome.output,
                                            undoable = outcome.undoEntry != null,
                                        )
                                    } else call
                                }
                            )
                        },
                        undoStack = if (outcome.undoEntry != null) session.undoStack + outcome.undoEntry else session.undoStack,
                        updatedAt = now,
                    )
                }
            )
        }
    }

    override fun appendAssistantText(sessionId: String, messageId: String, text: String) {
        val clean = text.trim()
        if (clean.isEmpty()) return
        val now = System.currentTimeMillis()
        mutate { current ->
            current.copy(
                sessions = current.sessions.map { session ->
                    if (session.id != sessionId) session else session.copy(
                        messages = session.messages.map { msg ->
                            if (msg.id == messageId) {
                                val updated = if (msg.text.isBlank()) clean else msg.text.trimEnd() + "\n\n" + clean
                                msg.copy(text = updated)
                            } else msg
                        },
                        updatedAt = now,
                    )
                }
            )
        }
    }

    override fun finishAssistant(sessionId: String, messageId: String, status: MessageStatus, errorText: String?) {
        val now = System.currentTimeMillis()
        mutate { current ->
            current.copy(
                sessions = current.sessions.map { session ->
                    if (session.id != sessionId) session else session.copy(
                        messages = session.messages.map { msg ->
                            if (msg.id == messageId) msg.copy(status = status, errorText = errorText) else msg
                        },
                        updatedAt = now,
                    )
                }
            )
        }
    }

    companion object {
        private const val STARTER_README = """# Starter project

This folder lives inside Vcode Pro's private app storage. The coding agent reads and writes files here.

## Try it
- Open a chat, keep **Starter project** selected, and describe something to build.
- With the offline demo, try: "Build a weather dashboard" or "Make a to-do app".
- Every file change appears as a card you can review and undo.

Connect a provider key in **Models & providers** for open-ended work.
"""
    }
}
