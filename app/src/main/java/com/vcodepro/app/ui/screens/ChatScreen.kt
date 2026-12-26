package com.vcodepro.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vcodepro.app.data.AppStore
import com.vcodepro.app.data.ChatMessage
import com.vcodepro.app.data.ChatMode
import com.vcodepro.app.data.ChatSession
import com.vcodepro.app.data.MessageStatus
import com.vcodepro.app.data.Protocol
import com.vcodepro.app.data.ProviderConfig
import com.vcodepro.app.data.ToolCall
import com.vcodepro.app.data.ToolStatus
import com.vcodepro.app.ui.MarkdownText
import com.vcodepro.app.ui.VcAlertDialog
import com.vcodepro.app.ui.VcButton
import com.vcodepro.app.ui.VcButtonVariant
import com.vcodepro.app.ui.VcDivider
import com.vcodepro.app.ui.VcEmptyState
import com.vcodepro.app.ui.VcIcon
import com.vcodepro.app.ui.VcIconButton
import com.vcodepro.app.ui.VcIcons
import com.vcodepro.app.ui.VcMono
import com.vcodepro.app.ui.VcNotice
import com.vcodepro.app.ui.VcNoticeKind
import com.vcodepro.app.ui.VcTag
import com.vcodepro.app.ui.VcTextField
import com.vcodepro.app.ui.VcTheme
import com.vcodepro.app.ui.VcTile
import com.vcodepro.app.ui.VcTopBarSlot
import com.vcodepro.app.ui.VcCard
import com.vcodepro.app.ui.inlineMarkdown

@Composable
fun ChatScreen(
    store: AppStore,
    sessionId: String?,
    onBack: () -> Unit,
    onOpenProviders: () -> Unit,
    onOpenProviderEditor: (String) -> Unit,
    onOpenFiles: (String) -> Unit,
    onSessionStarted: (String) -> Unit,
    onDeleted: () -> Unit,
) {
    val c = VcTheme.colors
    val session = sessionId?.let { store.sessionById(it) }
    if (sessionId != null && session == null) {
        Column(Modifier.fillMaxSize().background(c.bg).statusBarsPadding().navigationBarsPadding()) {
            VcTopBarSlot(onBack = onBack) {
                Text("Chat", style = MaterialTheme.typography.titleLarge, color = c.text, modifier = Modifier.weight(1f))
            }
            VcEmptyState(
                icon = VcIcons.MessageSquareCode,
                title = "Chat not found",
                body = "This chat may have been deleted. Your workspace files are still in Files.",
                modifier = Modifier.padding(top = 48.dp),
                cta = "Back to chats",
                onCta = onBack,
            )
        }
        return
    }

    var draftWorkspaceId by rememberSaveable { mutableStateOf(store.state.workspaces.firstOrNull()?.id.orEmpty()) }
    var draftModeWire by rememberSaveable { mutableStateOf(ChatMode.BUILD.wire) }
    var input by rememberSaveable(sessionId) { mutableStateOf("") }
    var showModelSheet by remember { mutableStateOf(false) }
    var showWorkspaceSheet by remember { mutableStateOf(false) }
    var menuOpen by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }

    val effectiveWorkspace = if (session != null) {
        store.workspaceById(session.workspaceId)
    } else {
        store.workspaceById(draftWorkspaceId) ?: store.state.workspaces.firstOrNull()
    }
    val mode = if (session != null) session.mode else ChatMode.fromWire(draftModeWire)
    val provider: ProviderConfig? = if (session != null) store.providerById(session.providerId) else store.activeProvider()
    val shownProviderName = session?.providerName ?: provider?.name ?: "No provider"
    val shownModel = session?.model ?: provider?.model ?: ""
    val runningHere = store.runningSessionId != null && store.runningSessionId == session?.id && sessionId != null
    val anotherRunning = store.runningSessionId != null && store.runningSessionId != sessionId
    val messages = session?.messages.orEmpty()
    val latestUndoCallId = session?.undoStack?.lastOrNull()?.toolCallId
    val listState = rememberLazyListState()

    val lastMessage = messages.lastOrNull()
    LaunchedEffect(sessionId) {
        if (messages.isNotEmpty()) listState.scrollToItem(messages.lastIndex)
    }
    LaunchedEffect(messages.size, lastMessage?.toolCalls?.size, lastMessage?.status) {
        if (messages.isNotEmpty()) {
            try {
                listState.animateScrollToItem(messages.lastIndex)
            } catch (_: Exception) {
                // Scroll can be cancelled by a newer update; the next change retries.
            }
        }
    }

    fun setMode(next: ChatMode) {
        if (next == mode || runningHere) return
        if (session != null) store.setSessionMode(session.id, next) else draftModeWire = next.wire
    }

    fun submit() {
        val text = input.trim()
        if (text.isEmpty() || runningHere || anotherRunning) return
        val workspace = effectiveWorkspace
        if (workspace == null) {
            store.notify("Create a workspace before sending a message.")
            return
        }
        if (session == null) {
            val newId = store.sendPrompt(null, workspace.id, mode, text)
            if (newId != null) {
                input = ""
                onSessionStarted(newId)
            }
        } else {
            val started = store.sendPrompt(session.id, workspace.id, mode, text)
            if (started != null) input = ""
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(c.bg)
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding(),
    ) {
        VcTopBarSlot(
            onBack = onBack,
            actions = {
                Box {
                    VcIconButton(
                        icon = VcIcons.EllipsisVertical,
                        contentDescription = "Chat options",
                        onClick = { menuOpen = true },
                        tint = c.text,
                    )
                    DropdownMenu(
                        expanded = menuOpen,
                        onDismissRequest = { menuOpen = false },
                        containerColor = c.surface,
                    ) {
                        DropdownMenuItem(
                            text = { Text("Workspace files", color = c.text) },
                            onClick = {
                                menuOpen = false
                                onOpenFiles(effectiveWorkspace?.id.orEmpty())
                            },
                        )
                        DropdownMenuItem(
                            text = { Text("Undo last file change", color = if (session != null && session.undoStack.isNotEmpty() && store.runningSessionId == null) c.text else c.textMuted.copy(alpha = 0.5f)) },
                            enabled = session != null && session.undoStack.isNotEmpty() && store.runningSessionId == null,
                            onClick = {
                                menuOpen = false
                                if (session != null) store.undoLast(session.id)
                            },
                        )
                        DropdownMenuItem(
                            text = { Text("Models & providers", color = c.text) },
                            onClick = {
                                menuOpen = false
                                onOpenProviders()
                            },
                        )
                        if (session != null) {
                            DropdownMenuItem(
                                text = { Text("Delete chat", color = if (runningHere) c.danger.copy(alpha = 0.5f) else c.danger, fontWeight = FontWeight.SemiBold) },
                                enabled = !runningHere,
                                onClick = {
                                    menuOpen = false
                                    confirmDelete = true
                                },
                            )
                        }
                    }
                }
            },
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 44.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .clickable(enabled = !runningHere) { showModelSheet = true }
                    .padding(horizontal = 4.dp, vertical = 4.dp),
            ) {
                Text(
                    text = session?.title ?: "New chat",
                    style = MaterialTheme.typography.titleMedium,
                    color = c.text,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    VcIcon(VcIcons.Cpu, null, Modifier.size(12.dp), c.accent)
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = "$shownProviderName · $shownModel",
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = VcMono, fontSize = 10.sp),
                        color = c.textMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ModeSegmentedControl(
                mode = mode,
                enabled = !runningHere,
                onSelect = { setMode(it) },
            )
            Spacer(Modifier.width(10.dp))
            Surface(
                onClick = { if (session == null) showWorkspaceSheet = true },
                enabled = session == null && !runningHere,
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(999.dp),
                color = c.surface,
                contentColor = c.text,
                border = BorderStroke(1.dp, c.border),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().height(48.dp).padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    VcIcon(VcIcons.Folder, null, Modifier.size(16.dp), c.textMuted)
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = effectiveWorkspace?.name ?: "No workspace",
                        style = MaterialTheme.typography.labelMedium,
                        color = c.text,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    if (session == null) {
                        Spacer(Modifier.width(4.dp))
                        VcIcon(VcIcons.ChevronDown, null, Modifier.size(15.dp), c.textMuted)
                    }
                }
            }
        }

        if (mode == ChatMode.PLAN) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                VcIcon(VcIcons.Lock, null, Modifier.size(13.dp), c.textMuted)
                Spacer(Modifier.width(6.dp))
                Text(
                    text = "Plan mode is read-only. Files and commands stay untouched.",
                    style = MaterialTheme.typography.bodySmall,
                    color = c.textMuted,
                )
            }
        }

        if (effectiveWorkspace == null) {
            VcNotice(
                kind = VcNoticeKind.ERROR,
                text = "This chat's workspace folder is missing. Create a workspace from Files and start a new chat.",
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
            )
        } else if (provider == null) {
            VcNotice(
                kind = VcNoticeKind.WARNING,
                text = "That provider was removed. Pick another model before sending.",
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
                actionLabel = "Choose model",
                onAction = { showModelSheet = true },
            )
        } else if (provider.needsKey) {
            VcNotice(
                kind = VcNoticeKind.WARNING,
                text = "Add a key for this provider before sending.",
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
                actionLabel = "Add key",
                onAction = { onOpenProviderEditor(provider.id) },
            )
        } else if (session == null && provider.protocol == Protocol.OFFLINE) {
            VcNotice(
                kind = VcNoticeKind.INFO,
                text = "Offline demo is active. It builds starter templates on this device; connect a provider for open-ended work.",
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
                actionLabel = "Models",
                onAction = onOpenProviders,
            )
        }

        LazyColumn(
            state = listState,
            modifier = Modifier.weight(1f).fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (messages.isEmpty()) {
                item(key = "empty") {
                    VcEmptyState(
                        icon = VcIcons.MessageSquareCode,
                        title = "Describe the change.",
                        body = "Pick a workspace, describe the change, and Vcode Pro will plan it, edit real files, and show every step.",
                        modifier = Modifier.padding(top = 12.dp),
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = if (mode == ChatMode.PLAN) {
                            "Plan mode returns a written plan. Switch to Build to apply it."
                        } else {
                            "Long-press a message to copy it. Every file change has an Undo."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = c.textMuted,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                    )
                }
            } else {
                items(messages, key = { it.id }) { message ->
                    if (message.isUser) {
                        UserBubble(message)
                    } else {
                        AssistantBubble(
                            message = message,
                            session = session,
                            latestUndoCallId = latestUndoCallId,
                            undoEnabled = store.runningSessionId == null,
                            onUndo = { session?.let { s -> store.undoLast(s.id) } },
                            providerId = provider?.id ?: session?.providerId,
                            onOpenProviders = onOpenProviders,
                            onOpenProviderEditor = onOpenProviderEditor,
                            onPickModel = { showModelSheet = true },
                        )
                    }
                }
            }
        }

        if (anotherRunning) {
            VcNotice(
                kind = VcNoticeKind.WARNING,
                text = "Another chat is running. Stop it before sending here.",
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
            )
        }

        val canSend = input.trim().isNotEmpty() && !runningHere && !anotherRunning && effectiveWorkspace != null
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.Bottom,
        ) {
            VcTextField(
                value = input,
                onValueChange = { if (it.length <= 12000) input = it },
                modifier = Modifier.weight(1f),
                placeholder = if (mode == ChatMode.PLAN) "Describe what to plan…" else "Describe what to build…",
                singleLine = false,
                minLines = 1,
                maxLines = 5,
                enabled = !runningHere,
            )
            Spacer(Modifier.width(8.dp))
            val actionEnabled = runningHere || canSend
            val actionBg = when {
                runningHere -> c.dangerSoft
                canSend -> c.accent
                else -> c.surfaceRaised
            }
            val actionFg = when {
                runningHere -> c.danger
                canSend -> c.onAccent
                else -> c.textMuted.copy(alpha = 0.45f)
            }
            Surface(
                onClick = { if (runningHere) store.stopRun() else submit() },
                enabled = actionEnabled,
                modifier = Modifier.size(48.dp),
                shape = CircleShape,
                color = actionBg,
                contentColor = actionFg,
                border = when {
                    runningHere -> BorderStroke(1.dp, c.danger.copy(alpha = 0.4f))
                    !canSend -> BorderStroke(1.dp, c.border)
                    else -> null
                },
            ) {
                Box(contentAlignment = Alignment.Center) {
                    VcIcon(
                        icon = if (runningHere) VcIcons.Square else VcIcons.ArrowUp,
                        contentDescription = if (runningHere) "Stop" else "Send",
                        modifier = Modifier.size(20.dp),
                        tint = actionFg,
                    )
                }
            }
        }
    }

    if (showModelSheet) {
        ModelPickerSheet(
            store = store,
            selectedProviderId = session?.providerId ?: store.state.settings.activeProviderId,
            onSelect = { picked ->
                showModelSheet = false
                if (session != null) {
                    store.selectProviderForSession(session.id, picked.id)
                } else {
                    store.setActiveProvider(picked.id)
                }
                if (picked.needsKey) {
                    store.notify("${picked.name} selected. Add a key before sending.")
                } else {
                    store.notify("Using ${picked.name} · ${picked.model}.")
                }
            },
            onDismiss = { showModelSheet = false },
            onManageProviders = onOpenProviders,
        )
    }

    if (showWorkspaceSheet && session == null) {
        WorkspacePickerSheet(
            store = store,
            selectedWorkspaceId = effectiveWorkspace?.id,
            onSelect = { picked ->
                draftWorkspaceId = picked.id
                showWorkspaceSheet = false
            },
            onDismiss = { showWorkspaceSheet = false },
        )
    }

    if (confirmDelete && session != null) {
        VcAlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = "Delete chat?",
            body = "“${session.title}” and its messages will be removed from this device. Workspace files are not deleted.",
            confirmLabel = "Delete",
            onConfirm = {
                confirmDelete = false
                if (store.deleteSession(session.id)) onDeleted()
            },
            dismissLabel = "Cancel",
            onDismiss = { confirmDelete = false },
            danger = true,
        )
    }
}

@Composable
private fun ModeSegmentedControl(
    mode: ChatMode,
    enabled: Boolean,
    onSelect: (ChatMode) -> Unit,
) {
    val c = VcTheme.colors
    val pill = RoundedCornerShape(999.dp)
    Row(
        modifier = Modifier
            .clip(pill)
            .background(c.surface)
            .border(1.dp, c.border, pill)
            .padding(3.dp)
            .selectableGroup()
            .alpha(if (enabled) 1f else 0.5f),
    ) {
        ChatMode.entries.forEach { option ->
            val selected = option == mode
            Box(
                modifier = Modifier
                    .width(64.dp)
                    .height(42.dp)
                    .clip(pill)
                    .then(
                        if (selected) {
                            Modifier.background(c.accentSoft).border(1.dp, c.accent.copy(alpha = 0.55f), pill)
                        } else Modifier
                    )
                    .selectable(
                        selected = selected,
                        enabled = enabled && !selected,
                        role = Role.Tab,
                        onClick = { onSelect(option) },
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = option.label,
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                    color = if (selected) c.accent else c.textMuted,
                )
            }
        }
    }
}

@Composable
private fun UserBubble(message: ChatMessage) {
    val c = VcTheme.colors
    Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterEnd) {
        Surface(
            shape = RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp, bottomStart = 18.dp, bottomEnd = 6.dp),
            color = c.accentSoft,
            contentColor = c.onAccentSoft,
            modifier = Modifier.widthIn(max = 320.dp),
        ) {
            Text(
                text = message.text.ifBlank { "…" },
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                style = MaterialTheme.typography.bodyLarge,
                color = c.onAccentSoft,
            )
        }
    }
}

@Composable
private fun AssistantBubble(
    message: ChatMessage,
    session: ChatSession?,
    latestUndoCallId: String?,
    undoEnabled: Boolean,
    onUndo: () -> Unit,
    providerId: String?,
    onOpenProviders: () -> Unit,
    onOpenProviderEditor: (String) -> Unit,
    onPickModel: () -> Unit,
) {
    val c = VcTheme.colors
    val hasBody = message.text.isNotBlank()
    val hasTools = message.toolCalls.isNotEmpty()
    val errorText = message.errorText
    val hasError = !errorText.isNullOrBlank()
    val thinking = message.status == MessageStatus.THINKING

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = c.surface,
        contentColor = c.text,
        border = BorderStroke(1.dp, c.border),
    ) {
        Column(Modifier.fillMaxWidth().padding(12.dp)) {
            if (thinking) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(14.dp),
                        color = c.accent,
                        strokeWidth = 2.dp,
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "Working through it…",
                        style = MaterialTheme.typography.labelMedium,
                        color = c.textMuted,
                    )
                }
                Spacer(Modifier.height(8.dp))
                LinearProgressIndicator(
                    modifier = Modifier.fillMaxWidth().height(2.dp).clip(RoundedCornerShape(999.dp)),
                    color = c.accent,
                    trackColor = c.accentSoft,
                )
                if (hasBody || hasTools) Spacer(Modifier.height(12.dp))
            }

            if (hasBody) {
                MarkdownText(
                    text = message.text,
                    modifier = Modifier.fillMaxWidth(),
                    color = c.text,
                    style = MaterialTheme.typography.bodyLarge,
                )
            }

            if (hasTools) {
                if (hasBody) Spacer(Modifier.height(10.dp))
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    message.toolCalls.forEach { call ->
                        ToolCallCard(
                            call = call,
                            canUndo = call.undoable && undoEnabled && call.id == latestUndoCallId,
                            onUndo = onUndo,
                        )
                    }
                }
            }

            if (hasError) {
                if (hasBody || hasTools || thinking) Spacer(Modifier.height(10.dp))
                val needsKey = errorText.orEmpty().contains("key", ignoreCase = true) &&
                    !errorText.orEmpty().contains("Pick another model", ignoreCase = true)
                val needsModel = errorText.orEmpty().contains("Pick another model", ignoreCase = true) ||
                    errorText.orEmpty().contains("provider was removed", ignoreCase = true)
                val actionLabel = when {
                    needsModel -> "Choose model"
                    needsKey -> "Providers"
                    else -> null
                }
                val action: (() -> Unit)? = when {
                    needsModel -> onPickModel
                    needsKey -> ({ if (providerId != null) onOpenProviderEditor(providerId) else onOpenProviders() })
                    else -> null
                }
                VcNotice(
                    kind = VcNoticeKind.ERROR,
                    text = errorText.orEmpty(),
                    actionLabel = actionLabel,
                    onAction = action,
                )
            }

            if (message.status == MessageStatus.STOPPED) {
                if (hasBody || hasTools) {
                    Spacer(Modifier.height(8.dp))
                    VcTag("Stopped", c.warning, c.warningSoft)
                } else if (!thinking && !hasError) {
                    Text(
                        text = "Stopped before a reply.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = c.textMuted,
                    )
                }
            }

            if (!thinking && !hasBody && !hasTools && !hasError && message.status == MessageStatus.COMPLETE) {
                Text(
                    text = "(No reply text.)",
                    style = MaterialTheme.typography.bodyMedium,
                    color = c.textMuted,
                )
            }
        }
    }
}

@Composable
private fun ToolCallCard(
    call: ToolCall,
    canUndo: Boolean,
    onUndo: () -> Unit,
) {
    val c = VcTheme.colors
    var expanded by rememberSaveable(call.id) { mutableStateOf(false) }
    LaunchedEffect(call.status) {
        if (call.status == ToolStatus.FAILED) expanded = true
    }
    val statusLabel = when (call.status) {
        ToolStatus.RUNNING -> "Running"
        ToolStatus.AWAITING_APPROVAL -> "Needs approval"
        ToolStatus.COMPLETED -> "Completed"
        ToolStatus.FAILED -> "Failed"
        ToolStatus.DENIED -> "Denied"
    }
    val statusColor = when (call.status) {
        ToolStatus.RUNNING -> c.accent
        ToolStatus.AWAITING_APPROVAL -> c.warning
        ToolStatus.COMPLETED -> c.success
        ToolStatus.FAILED, ToolStatus.DENIED -> c.danger
    }
    val slot = when (call.name) {
        com.vcodepro.app.data.ToolNames.WRITE_FILE, com.vcodepro.app.data.ToolNames.REPLACE_IN_FILE -> 0
        com.vcodepro.app.data.ToolNames.READ_FILE, com.vcodepro.app.data.ToolNames.LIST_FILES -> 2
        com.vcodepro.app.data.ToolNames.RUN_COMMAND -> 3
        else -> 1
    }
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        color = c.surfaceRaised,
        contentColor = c.text,
        border = BorderStroke(1.dp, c.border),
    ) {
        Column(Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { expanded = !expanded }
                    .padding(start = 10.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                VcTile(label = "", slot = slot, icon = VcIcons.forTool(call.name), size = 36.dp)
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        text = call.title,
                        style = MaterialTheme.typography.titleSmall,
                        color = c.text,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = call.detail.ifBlank { "—" },
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontFamily = VcMono,
                            fontSize = 11.sp,
                            lineHeight = 16.sp,
                        ),
                        color = c.textMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Spacer(Modifier.width(8.dp))
                Column(horizontalAlignment = Alignment.End) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (call.status == ToolStatus.RUNNING) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(11.dp),
                                color = c.accent,
                                strokeWidth = 2.dp,
                            )
                            Spacer(Modifier.width(4.dp))
                        }
                        Text(
                            text = statusLabel,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = statusColor,
                            maxLines = 1,
                        )
                    }
                    Spacer(Modifier.height(2.dp))
                    VcIcon(
                        icon = VcIcons.ChevronDown,
                        contentDescription = if (expanded) "Collapse output" else "Expand output",
                        modifier = Modifier.size(16.dp).rotate(if (expanded) 180f else 0f),
                        tint = c.textMuted,
                    )
                }
            }
            if (canUndo) {
                VcDivider(inset = 10.dp)
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    VcButton(
                        text = "Undo",
                        onClick = onUndo,
                        variant = VcButtonVariant.GHOST,
                        icon = VcIcons.Undo2,
                        compact = true,
                        modifier = Modifier.heightIn(min = 48.dp),
                    )
                    Spacer(Modifier.weight(1f))
                    Text(
                        text = if (expanded) "Output shown" else "Tap card for output",
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = VcMono, fontSize = 10.sp),
                        color = c.textMuted,
                        modifier = Modifier.padding(end = 8.dp),
                    )
                }
            }
            if (expanded) {
                VcDivider(inset = 10.dp)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 180.dp)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                ) {
                    val text = when {
                        call.output.isNotBlank() -> call.output
                        call.status == ToolStatus.RUNNING -> "Working…"
                        call.status == ToolStatus.AWAITING_APPROVAL -> "Waiting for your decision in the dialog."
                        else -> "(no output)"
                    }
                    Text(
                        text = text,
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontFamily = VcMono,
                            fontSize = 12.sp,
                            lineHeight = 18.sp,
                        ),
                        color = if (call.status == ToolStatus.FAILED || call.status == ToolStatus.DENIED) c.danger else c.text,
                    )
                }
            }
        }
    }
}
