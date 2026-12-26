package com.vcodepro.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vcodepro.app.agent.FileEntry
import com.vcodepro.app.agent.ToolRunner
import com.vcodepro.app.data.AppStore
import com.vcodepro.app.ui.VcButton
import com.vcodepro.app.ui.VcButtonVariant
import com.vcodepro.app.ui.VcCardGroup
import com.vcodepro.app.ui.VcDivider
import com.vcodepro.app.ui.VcEmptyState
import com.vcodepro.app.ui.VcIcon
import com.vcodepro.app.ui.VcIconButton
import com.vcodepro.app.ui.VcIcons
import com.vcodepro.app.ui.VcMono
import com.vcodepro.app.ui.VcNotice
import com.vcodepro.app.ui.VcNoticeKind
import com.vcodepro.app.ui.VcSheet
import com.vcodepro.app.ui.VcTextField
import com.vcodepro.app.ui.VcTheme
import com.vcodepro.app.ui.VcTile
import com.vcodepro.app.ui.VcTopBar
import kotlinx.coroutines.launch

@Composable
fun WorkspaceFilesScreen(
    store: AppStore,
    initialWorkspaceId: String?,
    onBack: () -> Unit,
    onOpenFile: (String, String) -> Unit,
) {
    val c = VcTheme.colors
    var selectedWorkspaceId by rememberSaveable {
        mutableStateOf(
            store.state.workspaces.firstOrNull { it.id == initialWorkspaceId }?.id
                ?: store.state.workspaces.firstOrNull()?.id.orEmpty()
        )
    }
    val workspace = store.workspaceById(selectedWorkspaceId) ?: store.state.workspaces.firstOrNull()
    var entries by remember { mutableStateOf<List<FileEntry>?>(null) }
    var refreshKey by remember { mutableStateOf(0) }
    var showWorkspaceSheet by remember { mutableStateOf(false) }
    var showNewFile by remember { mutableStateOf(false) }
    var showRunSheet by remember { mutableStateOf(false) }

    LaunchedEffect(workspace?.id, refreshKey) {
        val ws = workspace ?: return@LaunchedEffect
        entries = null
        entries = store.loadWorkspaceEntries(ws.id)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(c.bg)
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        VcTopBar(
            title = "Workspace files",
            subtitle = "REAL FILES · APP-PRIVATE",
            onBack = onBack,
            actions = {
                VcIconButton(
                    icon = VcIcons.Terminal,
                    contentDescription = "Run a command",
                    onClick = { showRunSheet = true },
                    enabled = workspace != null,
                    tint = c.accent,
                )
                VcIconButton(
                    icon = VcIcons.FilePlus,
                    contentDescription = "New file",
                    onClick = { showNewFile = true },
                    enabled = workspace != null,
                    tint = c.accent,
                )
                VcIconButton(
                    icon = VcIcons.RefreshCw,
                    contentDescription = "Refresh files",
                    onClick = { refreshKey++ },
                    enabled = workspace != null,
                )
            },
        )

        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(top = 6.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (workspace == null) {
                VcEmptyState(
                    icon = VcIcons.FolderOpen,
                    title = "No workspace yet",
                    body = "Start a chat from the Chats screen to create your first workspace.",
                    modifier = Modifier.padding(top = 32.dp),
                    cta = "Back",
                    onCta = onBack,
                )
                return@Column
            }

            Surface(
                onClick = { showWorkspaceSheet = true },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                color = c.surface,
                contentColor = c.text,
                border = BorderStroke(1.dp, c.border),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().heightIn(min = 60.dp).padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    VcTile(label = "", slot = 2, icon = VcIcons.Folder, size = 38.dp)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = workspace.name,
                            style = MaterialTheme.typography.titleSmall,
                            color = c.text,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = "workspaces/${workspace.slug}",
                            style = MaterialTheme.typography.bodySmall.copy(fontFamily = VcMono, fontSize = 11.sp),
                            color = c.textMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "Switch",
                        style = MaterialTheme.typography.labelMedium,
                        color = c.accent,
                    )
                    Spacer(Modifier.width(4.dp))
                    VcIcon(VcIcons.ChevronDown, null, Modifier.size(16.dp), c.accent)
                }
            }

            val loaded = entries
            when {
                loaded == null -> {
                    Box(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 48.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                color = c.accent,
                                strokeWidth = 2.dp,
                            )
                            Spacer(Modifier.width(10.dp))
                            Text("Reading workspace…", style = MaterialTheme.typography.bodyMedium, color = c.textMuted)
                        }
                    }
                }
                loaded.isEmpty() -> {
                    VcEmptyState(
                        icon = VcIcons.FolderOpen,
                        title = "This workspace is empty",
                        body = "Create a file here, or open a chat and describe something to build. The agent writes into this same folder.",
                        modifier = Modifier.padding(top = 20.dp),
                        cta = "New file",
                        onCta = { showNewFile = true },
                    )
                }
                else -> {
                    val files = loaded.count { !it.isDirectory }
                    val folders = loaded.count { it.isDirectory }
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = listOfNotNull(
                                files.takeIf { it > 0 }?.let { "$it ${if (it == 1) "file" else "files"}" },
                                folders.takeIf { it > 0 }?.let { "$it ${if (it == 1) "folder" else "folders"}" },
                            ).joinToString(" · "),
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = VcMono, letterSpacing = 0.6.sp),
                            color = c.textMuted,
                            modifier = Modifier.weight(1f),
                        )
                        VcIconButton(
                            icon = VcIcons.Plus,
                            contentDescription = "New file",
                            onClick = { showNewFile = true },
                            tint = c.accent,
                            modifier = Modifier.size(40.dp),
                        )
                    }
                    VcCardGroup {
                        loaded.forEachIndexed { index, entry ->
                            if (index > 0) VcDivider()
                            FileRow(entry = entry, onClick = { onOpenFile(workspace.id, entry.relPath) })
                        }
                    }
                    if (loaded.size >= ToolRunner.MAX_LIST_ENTRIES) {
                        VcNotice(
                            kind = VcNoticeKind.INFO,
                            text = "Showing the first ${ToolRunner.MAX_LIST_ENTRIES} entries. Larger folders are truncated here and for the agent.",
                        )
                    }
                }
            }

            VcButton(
                text = "Run a command here",
                onClick = { showRunSheet = true },
                modifier = Modifier.fillMaxWidth(),
                variant = VcButtonVariant.SECONDARY,
                icon = VcIcons.Terminal,
            )
            Text(
                text = "Files live in app-private storage under workspaces/${workspace.slug}. The agent, the editor and the command runner all use this same folder.",
                style = MaterialTheme.typography.bodySmall,
                color = c.textMuted,
                modifier = Modifier.padding(horizontal = 4.dp),
            )
        }
    }

    if (showWorkspaceSheet) {
        WorkspacePickerSheet(
            store = store,
            selectedWorkspaceId = workspace?.id,
            onSelect = { picked ->
                selectedWorkspaceId = picked.id
                showWorkspaceSheet = false
            },
            onDismiss = { showWorkspaceSheet = false },
        )
    }

    if (showNewFile && workspace != null) {
        NewFileDialog(
            store = store,
            workspaceId = workspace.id,
            onDismiss = { showNewFile = false },
            onCreated = { path ->
                showNewFile = false
                refreshKey++
                onOpenFile(workspace.id, path)
            },
        )
    }

    if (showRunSheet && workspace != null) {
        RunCommandSheet(
            store = store,
            workspace = workspace,
            onDismiss = { showRunSheet = false },
            onRan = { refreshKey++ },
        )
    }
}

@Composable
private fun FileRow(entry: FileEntry, onClick: () -> Unit) {
    val c = VcTheme.colors
    val name = entry.relPath.substringAfterLast('/')
    val parent = entry.relPath.substringBeforeLast('/', "")
    val codeExt = setOf("kt", "java", "py", "js", "ts", "tsx", "jsx", "html", "css", "json", "xml", "sh", "gradle", "kts", "yml", "yaml", "sql", "c", "cpp", "h", "rs", "go", "rb", "php")
    val ext = name.substringAfterLast('.', "").lowercase()
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 62.dp)
            .then(if (entry.isDirectory) Modifier else Modifier.clickable(onClick = onClick))
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (entry.isDirectory) {
            VcTile(label = "", slot = 2, icon = VcIcons.Folder, size = 38.dp)
        } else {
            VcTile(
                label = "",
                slot = if (ext in codeExt) 0 else 1,
                icon = if (ext in codeExt) VcIcons.FileCode else VcIcons.FileText,
                size = 38.dp,
            )
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = name + if (entry.isDirectory) "/" else "",
                style = MaterialTheme.typography.titleSmall,
                color = c.text,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            val meta = when {
                entry.isDirectory && parent.isNotEmpty() -> "$parent/"
                entry.isDirectory -> "folder"
                parent.isNotEmpty() -> "$parent · ${ToolRunner.humanSize(entry.size)}"
                else -> ToolRunner.humanSize(entry.size)
            }
            Text(
                text = meta,
                style = MaterialTheme.typography.bodySmall.copy(fontFamily = VcMono, fontSize = 11.sp),
                color = c.textMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (!entry.isDirectory) {
            Spacer(Modifier.width(6.dp))
            VcIcon(VcIcons.ChevronRight, null, Modifier.size(18.dp), c.textMuted)
        }
    }
}

@Composable
private fun NewFileDialog(
    store: AppStore,
    workspaceId: String,
    onDismiss: () -> Unit,
    onCreated: (String) -> Unit,
) {
    val c = VcTheme.colors
    val scope = rememberCoroutineScope()
    var path by rememberSaveable { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    var creating by remember { mutableStateOf(false) }

    fun create() {
        if (creating || path.isBlank()) return
        creating = true
        error = null
        scope.launch {
            val result = store.createWorkspaceFile(workspaceId, path)
            creating = false
            result.onSuccess { createdPath ->
                store.notify("Created $createdPath.")
                onCreated(createdPath)
            }.onFailure { failure ->
                error = failure.message ?: "Could not create that file."
            }
        }
    }

    AlertDialog(
        onDismissRequest = { if (!creating) onDismiss() },
        containerColor = c.surface,
        titleContentColor = c.text,
        textContentColor = c.textMuted,
        tonalElevation = 0.dp,
        shape = RoundedCornerShape(24.dp),
        title = { Text("New file", style = MaterialTheme.typography.titleLarge) },
        text = {
            Column {
                Text(
                    "Enter a path relative to this workspace.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = c.textMuted,
                )
                Spacer(Modifier.height(12.dp))
                VcTextField(
                    value = path,
                    onValueChange = {
                        if (it.length <= 200) {
                            path = it
                            error = null
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    label = "Relative path",
                    placeholder = "src/app.js",
                    leadingIcon = VcIcons.FilePlus,
                    isError = error != null,
                    errorText = error,
                    supportingText = "Folders are created as needed. Paths cannot leave this workspace.",
                    singleLine = true,
                    mono = true,
                    enabled = !creating,
                )
            }
        },
        confirmButton = {
            VcButton(
                text = "Create",
                onClick = { create() },
                variant = VcButtonVariant.PRIMARY,
                enabled = path.isNotBlank(),
                loading = creating,
                compact = true,
            )
        },
        dismissButton = {
            VcButton(
                text = "Cancel",
                onClick = onDismiss,
                variant = VcButtonVariant.GHOST,
                enabled = !creating,
                compact = true,
            )
        },
    )
}

@Composable
private fun RunCommandSheet(
    store: AppStore,
    workspace: com.vcodepro.app.data.Workspace,
    onDismiss: () -> Unit,
    onRan: () -> Unit,
) {
    val c = VcTheme.colors
    val scope = rememberCoroutineScope()
    var command by rememberSaveable { mutableStateOf("") }
    var output by remember { mutableStateOf<String?>(null) }
    var lastOk by remember { mutableStateOf(true) }
    var running by remember { mutableStateOf(false) }
    val autoApprove = store.state.settings.autoApproveCommands

    VcSheet(onDismissRequest = { if (!running) onDismiss() }, title = "Run command") {
        Text(
            text = "Runs in workspaces/${workspace.slug} through sh -c with a ${ToolRunner.COMMAND_TIMEOUT_SECONDS} s timeout and ${ToolRunner.humanSize(ToolRunner.MAX_COMMAND_OUTPUT_CHARS.toLong())} output cap.",
            style = MaterialTheme.typography.bodySmall,
            color = c.textMuted,
        )
        Spacer(Modifier.height(10.dp))
        if (autoApprove) {
            VcNotice(
                kind = VcNoticeKind.WARNING,
                text = "Auto-approve commands is on, so this runs immediately without asking. Plan mode does not apply here.",
            )
        } else {
            VcNotice(
                kind = VcNoticeKind.INFO,
                text = "This command asks for approval before it runs, using the same rule as the agent.",
            )
        }
        Spacer(Modifier.height(12.dp))
        VcTextField(
            value = command,
            onValueChange = { if (it.length <= 2000) command = it },
            modifier = Modifier.fillMaxWidth(),
            label = "Command",
            placeholder = "ls -la",
            leadingIcon = VcIcons.Terminal,
            singleLine = false,
            minLines = 2,
            maxLines = 4,
            mono = true,
            enabled = !running,
        )
        Spacer(Modifier.height(10.dp))

        val shownOutput = output
        if (shownOutput != null) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "OUTPUT",
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = VcMono, letterSpacing = 0.8.sp, fontSize = 10.sp),
                    color = c.textMuted,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = if (lastOk) "Exit 0" else "Failed or non-zero",
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = VcMono, fontSize = 10.sp, fontWeight = FontWeight.SemiBold),
                    color = if (lastOk) c.success else c.danger,
                )
            }
            Spacer(Modifier.height(6.dp))
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                color = c.surfaceRaised,
                contentColor = c.text,
                border = BorderStroke(1.dp, c.border),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 200.dp)
                        .verticalScroll(rememberScrollState())
                        .padding(12.dp),
                ) {
                    Text(
                        text = shownOutput.ifBlank { "(no output)" },
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontFamily = VcMono,
                            fontSize = 12.sp,
                            lineHeight = 18.sp,
                        ),
                        color = if (lastOk) c.text else c.danger,
                    )
                }
            }
            Spacer(Modifier.height(10.dp))
        } else if (running) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                CircularProgressIndicator(modifier = Modifier.size(14.dp), color = c.accent, strokeWidth = 2.dp)
                Spacer(Modifier.width(8.dp))
                Text(
                    text = if (!autoApprove) "Waiting for approval or output…" else "Running command…",
                    style = MaterialTheme.typography.bodySmall,
                    color = c.textMuted,
                )
            }
            Spacer(Modifier.height(8.dp))
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            VcButton(
                text = "Close",
                onClick = onDismiss,
                modifier = Modifier.weight(1f),
                variant = VcButtonVariant.SECONDARY,
                enabled = !running,
            )
            VcButton(
                text = if (running) "Running…" else "Run",
                onClick = {
                    if (running || command.isBlank()) return@VcButton
                    running = true
                    output = null
                    scope.launch {
                        val outcome = store.runCommandWithApproval(workspace.id, command)
                        lastOk = outcome.ok
                        output = outcome.output
                        running = false
                        if (outcome.ok) onRan()
                    }
                },
                modifier = Modifier.weight(1f),
                icon = VcIcons.Play,
                enabled = command.isNotBlank() && !running,
                loading = running,
            )
        }
        Spacer(Modifier.height(2.dp))
    }
}
