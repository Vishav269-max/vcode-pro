package com.vcodepro.app.agent

import com.vcodepro.app.data.ApprovalDecision
import com.vcodepro.app.data.ChatMessage
import com.vcodepro.app.data.ChatMode
import com.vcodepro.app.data.ChatSession
import com.vcodepro.app.data.MessageStatus
import com.vcodepro.app.data.ProviderConfig
import com.vcodepro.app.data.Skill
import com.vcodepro.app.data.ToolCall
import com.vcodepro.app.data.ToolNames
import com.vcodepro.app.data.ToolStatus
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.util.UUID

/** The running agent reports every state change back through this small host interface. */
interface AgentHost {
    /** True when the current approval settings let this tool run without a dialog. */
    fun autoApproved(toolName: String): Boolean

    /** Suspends until the user chooses. ALLOW_ALWAYS also flips the matching settings flag. */
    suspend fun requestApproval(sessionId: String, messageId: String, call: ToolCall): ApprovalDecision

    fun addToolCall(sessionId: String, messageId: String, call: ToolCall)

    fun setToolCallState(
        sessionId: String,
        messageId: String,
        toolCallId: String,
        status: ToolStatus,
        output: String? = null,
    )

    /** Records completion, including any undo entry for write/edit tools. */
    fun completeToolCall(sessionId: String, messageId: String, toolCallId: String, outcome: ToolOutcome)

    fun appendAssistantText(sessionId: String, messageId: String, text: String)

    fun finishAssistant(sessionId: String, messageId: String, status: MessageStatus, errorText: String? = null)
}

object SystemPrompts {
    fun build(mode: ChatMode, workspaceName: String, skills: List<Skill>): String = buildString {
        append("You are Vcode Pro's coding agent, running on the user's Android device inside Vcode Pro.\n")
        append("Workspace: \"").append(workspaceName).append("\". All tool paths are relative to this workspace root.\n")
        if (mode == ChatMode.PLAN) {
            append("Current mode: PLAN (read-only). Do not edit files, create files, or run commands. You may use read-only tools (list_files, read_file, fetch_url) when helpful, then answer with a short, concrete numbered plan and say clearly that no files were changed.\n")
        } else {
            append("Current mode: BUILD. You may inspect files, write or edit files, and run commands through the provided tools. File edits and commands may pause for the user's approval; if a call is denied, respect it and continue with what you can.\n")
        }
        append("Rules:\n")
        append("- Use only the provided tools for workspace actions. Never pretend a tool ran or invent file contents you have not read.\n")
        append("- Inspect before changing existing code when practical. Prefer small, focused changes, and keep the project runnable.\n")
        append("- If a tool fails, read the error, adapt, and explain briefly if it cannot be fixed.\n")
        append("- Network access through fetch_url is limited to http/https and returns readable text.\n")
        append("- When the task is finished, say what changed and how the user can check it. Keep answers clear and free of filler.\n")
        append("- Do not claim to be another product or model. If you do not know something, say so and check the workspace.\n")
        if (skills.isNotEmpty()) {
            append("\nCustom skills from the user (follow them unless they conflict with workspace safety or Plan mode):\n")
            skills.forEach { skill ->
                append("\n### ").append(skill.name).append("\n")
                append(skill.instructions.trim()).append("\n")
            }
        }
    }
}

/** Runs one user prompt to completion for either the offline planner or a connected provider. */
class AgentRunner(private val host: AgentHost) {

    suspend fun run(
        session: ChatSession,
        messageId: String,
        prompt: String,
        provider: ProviderConfig,
        workspaceRoot: File,
        skills: List<Skill>,
        priorMessages: List<ChatMessage>,
    ) {
        try {
            if (provider.protocol == com.vcodepro.app.data.Protocol.OFFLINE) {
                runOffline(session, messageId, prompt, workspaceRoot, priorMessages)
            } else {
                runProvider(session, messageId, prompt, provider, workspaceRoot, skills, priorMessages)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: ProviderException) {
            host.finishAssistant(session.id, messageId, MessageStatus.ERROR, e.message ?: "The provider request failed.")
        } catch (e: Exception) {
            host.finishAssistant(
                session.id,
                messageId,
                MessageStatus.ERROR,
                "The run stopped unexpectedly: ${e.message ?: e.javaClass.simpleName}",
            )
        }
    }

    private suspend fun runOffline(
        session: ChatSession,
        messageId: String,
        prompt: String,
        workspaceRoot: File,
        priorMessages: List<ChatMessage>,
    ) {
        val previousPlanPrompt = previousPlanPrompt(priorMessages)
        val plan = DemoPlanner.plan(prompt, session.mode, previousPlanPrompt)
        val failures = ArrayList<String>()
        for (step in plan.steps) {
            currentCoroutineContext().ensureActive()
            val outcome = executeCall(
                host = host,
                sessionId = session.id,
                messageId = messageId,
                root = workspaceRoot,
                mode = session.mode,
                providerCallId = "",
                name = step.name,
                argsJson = step.args.toString(),
            )
            currentCoroutineContext().ensureActive()
            if (!outcome.ok) failures += outcome.output.lineSequence().firstOrNull().orEmpty().ifBlank { "A step failed." }
        }
        currentCoroutineContext().ensureActive()
        val finalText = if (failures.isEmpty()) {
            plan.finalText
        } else {
            "Offline demo: some steps did not complete, so review the cards above before relying on the result.\n" +
                failures.joinToString("\n") { "- $it" } + "\n\n" + plan.finalText
        }
        host.appendAssistantText(session.id, messageId, finalText)
        host.finishAssistant(session.id, messageId, MessageStatus.COMPLETE)
    }

    private suspend fun runProvider(
        session: ChatSession,
        messageId: String,
        prompt: String,
        provider: ProviderConfig,
        workspaceRoot: File,
        skills: List<Skill>,
        priorMessages: List<ChatMessage>,
    ) {
        val system = SystemPrompts.build(session.mode, session.workspaceName, skills)
        val turns = ArrayList<ProviderTurn>()
        priorMessages.takeLast(30).forEach { message ->
            when {
                message.isUser && message.text.isNotBlank() -> turns += ProviderTurn.User(message.text)
                message.isAssistant && message.text.isNotBlank() && message.status != MessageStatus.ERROR ->
                    turns += ProviderTurn.Assistant(message.text, emptyList())
            }
        }
        turns += ProviderTurn.User(prompt)

        val specs = ToolSpecs.all()
        for (round in 1..MAX_ROUNDS) {
            currentCoroutineContext().ensureActive()
            val reply = withContext(Dispatchers.IO) {
                ProviderClient.complete(provider, system, turns, specs)
            }
            currentCoroutineContext().ensureActive()
            if (!reply.text.isNullOrBlank()) {
                host.appendAssistantText(session.id, messageId, reply.text.trim())
            }
            if (reply.calls.isEmpty()) {
                if (reply.text.isNullOrBlank()) {
                    host.appendAssistantText(session.id, messageId, "(The model returned an empty reply.)")
                }
                host.finishAssistant(session.id, messageId, MessageStatus.COMPLETE)
                return
            }
            turns += ProviderTurn.Assistant(reply.text?.trim()?.ifBlank { null }, reply.calls)
            for (call in reply.calls) {
                currentCoroutineContext().ensureActive()
                val outcome = executeCall(
                    host = host,
                    sessionId = session.id,
                    messageId = messageId,
                    root = workspaceRoot,
                    mode = session.mode,
                    providerCallId = call.id,
                    name = call.name,
                    argsJson = call.argsJson,
                )
                currentCoroutineContext().ensureActive()
                turns += ProviderTurn.ToolResult(
                    callId = call.id,
                    name = call.name,
                    content = outcome.output.ifBlank { "(no output)" },
                )
            }
        }
        host.appendAssistantText(
            session.id,
            messageId,
            "Paused after $MAX_ROUNDS tool rounds. Send “continue” when you want the next round.",
        )
        host.finishAssistant(session.id, messageId, MessageStatus.COMPLETE)
    }

    private suspend fun executeCall(
        host: AgentHost,
        sessionId: String,
        messageId: String,
        root: File,
        mode: ChatMode,
        providerCallId: String,
        name: String,
        argsJson: String,
    ): ToolOutcome {
        val parsed = ToolExecutor.parseArgs(argsJson)
        val base = ToolCall(
            id = "tool-" + UUID.randomUUID(),
            providerCallId = providerCallId,
            name = name,
            title = ToolNames.displayTitle(name),
            detail = if (parsed == null) "Invalid arguments" else ToolExecutor.detail(name, parsed),
            argsJson = argsJson.ifBlank { "{}" },
            status = ToolStatus.RUNNING,
        )

        if (mode == ChatMode.PLAN && !ToolNames.isReadOnly(name)) {
            val output = when {
                ToolNames.isWrite(name) -> "Blocked by Plan mode. Switch to Build mode to edit files."
                ToolNames.isCommand(name) -> "Blocked by Plan mode. Switch to Build mode to run commands."
                else -> "Blocked by Plan mode. Only read-only tools are available."
            }
            host.addToolCall(sessionId, messageId, base.copy(status = ToolStatus.DENIED, output = output))
            return ToolOutcome(false, output)
        }

        val gated = (ToolNames.isWrite(name) || ToolNames.isCommand(name)) && !host.autoApproved(name)
        val call = base.copy(status = if (gated) ToolStatus.AWAITING_APPROVAL else ToolStatus.RUNNING)
        host.addToolCall(sessionId, messageId, call)

        if (gated) {
            val decision = host.requestApproval(sessionId, messageId, call)
            if (decision == ApprovalDecision.DENY) {
                val output = when {
                    ToolNames.isWrite(name) -> "Denied by you. Nothing was changed."
                    ToolNames.isCommand(name) -> "Denied by you. Nothing was run."
                    else -> "Denied by you."
                }
                host.setToolCallState(sessionId, messageId, call.id, ToolStatus.DENIED, output)
                return ToolOutcome(false, output)
            }
            host.setToolCallState(sessionId, messageId, call.id, ToolStatus.RUNNING)
            currentCoroutineContext().ensureActive()
        }

        // Once a tool starts it runs to completion and its result is recorded, even if the user
        // stops the run meanwhile. Stopping never leaves a changed file with a "denied" card and
        // no undo entry. The cancellation check afterwards ends the agent loop before any next step.
        val outcome = withContext(NonCancellable) {
            val result = try {
                withContext(Dispatchers.IO) {
                    ToolExecutor.execute(root, name, argsJson, call.id)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                ToolOutcome(false, "The tool stopped unexpectedly: ${e.message ?: e.javaClass.simpleName}")
            }
            host.completeToolCall(sessionId, messageId, call.id, result)
            result
        }
        currentCoroutineContext().ensureActive()
        return outcome
    }

    private fun previousPlanPrompt(prior: List<ChatMessage>): String? {
        val assistantIndex = prior.indexOfLast { it.isAssistant && it.text.isNotBlank() }
        if (assistantIndex < 0) return null
        val assistantText = prior[assistantIndex].text
        if (!assistantText.startsWith("Offline demo plan")) return null
        return prior.subList(0, assistantIndex).lastOrNull { it.isUser && it.text.isNotBlank() }?.text
    }

    companion object {
        const val MAX_ROUNDS = 6
    }
}
