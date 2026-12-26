package com.vcodepro.app.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vcodepro.app.data.AppStore
import com.vcodepro.app.ui.VcAlertDialog
import com.vcodepro.app.ui.VcButton
import com.vcodepro.app.ui.VcButtonVariant
import com.vcodepro.app.ui.VcEmptyState
import com.vcodepro.app.ui.VcIconButton
import com.vcodepro.app.ui.VcIcons
import com.vcodepro.app.ui.VcMono
import com.vcodepro.app.ui.VcNotice
import com.vcodepro.app.ui.VcNoticeKind
import com.vcodepro.app.ui.VcTag
import com.vcodepro.app.ui.VcTextField
import com.vcodepro.app.ui.VcTheme
import com.vcodepro.app.ui.VcTopBarSlot
import kotlinx.coroutines.launch

@Composable
fun FileEditorScreen(
    store: AppStore,
    workspaceId: String,
    path: String,
    onBack: () -> Unit,
) {
    val c = VcTheme.colors
    val scope = rememberCoroutineScope()
    val workspace = store.workspaceById(workspaceId)

    var content by remember(workspaceId, path) { mutableStateOf<String?>(null) }
    var savedContent by remember(workspaceId, path) { mutableStateOf<String?>(null) }
    var loading by remember(workspaceId, path) { mutableStateOf(true) }
    var loadError by remember(workspaceId, path) { mutableStateOf<String?>(null) }
    var saving by remember { mutableStateOf(false) }
    var saveError by remember { mutableStateOf<String?>(null) }
    var showDiscard by remember { mutableStateOf(false) }
    var loadTrigger by remember { mutableStateOf(0) }

    val dirty = content != null && savedContent != null && content != savedContent
    val fileName = path.substringAfterLast('/').ifBlank { path }
    val parent = path.substringBeforeLast('/', "")

    LaunchedEffect(workspaceId, path, loadTrigger) {
        loading = true
        loadError = null
        if (workspace == null) {
            loadError = "This chat's workspace folder is missing."
            loading = false
            return@LaunchedEffect
        }
        val result = store.readWorkspaceFile(workspaceId, path)
        result.onSuccess { text ->
            content = text
            savedContent = text
        }.onFailure { failure ->
            loadError = failure.message ?: "Could not read this file."
        }
        loading = false
    }

    fun leave() {
        if (dirty) showDiscard = true else onBack()
    }

    fun save() {
        val current = content ?: return
        if (saving || !dirty) return
        saving = true
        saveError = null
        scope.launch {
            val result = store.saveWorkspaceFile(workspaceId, path, current)
            saving = false
            result.onSuccess {
                savedContent = current
                store.notify("Saved $path.")
            }.onFailure { failure ->
                saveError = failure.message ?: "Could not save this file."
            }
        }
    }

    BackHandler(enabled = dirty) { showDiscard = true }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(c.bg)
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding(),
    ) {
        VcTopBarSlot(
            onBack = { leave() },
            actions = {
                VcIconButton(
                    icon = VcIcons.Save,
                    contentDescription = "Save file",
                    onClick = { save() },
                    enabled = dirty && !saving && loadError == null,
                    tint = if (dirty && !saving) c.accent else c.textMuted,
                )
            },
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    text = fileName,
                    style = MaterialTheme.typography.titleMedium,
                    color = c.text,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = if (parent.isEmpty()) path else path,
                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = VcMono, fontSize = 11.sp),
                    color = c.textMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        when {
            loading -> {
                Box(
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    contentAlignment = Alignment.Center,
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(22.dp),
                            color = c.accent,
                            strokeWidth = 2.5.dp,
                        )
                        Spacer(Modifier.height(10.dp))
                        Text("Opening file…", style = MaterialTheme.typography.bodyMedium, color = c.textMuted)
                    }
                }
            }
            loadError != null -> {
                Column(
                    modifier = Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    VcEmptyState(
                        icon = VcIcons.CircleAlert,
                        title = "Couldn't open this file",
                        body = loadError ?: "Unknown error.",
                        modifier = Modifier.padding(top = 36.dp),
                        cta = "Try again",
                        onCta = { loadTrigger++ },
                    )
                    VcButton(
                        text = "Back to files",
                        onClick = onBack,
                        variant = VcButtonVariant.GHOST,
                    )
                }
            }
            content != null -> {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .padding(top = 2.dp, bottom = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (dirty) {
                            VcTag("Unsaved", c.warning, c.warningSoft)
                        } else {
                            VcTag("Saved", c.success, c.successSoft)
                        }
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "workspaces/${workspace?.slug.orEmpty()}/$path",
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = VcMono, fontSize = 10.sp),
                            color = c.textMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                    }

                    val error = saveError
                    if (error != null) {
                        VcNotice(kind = VcNoticeKind.ERROR, text = error)
                    }

                    VcTextField(
                        value = content.orEmpty(),
                        onValueChange = { next ->
                            if (next.length <= 400_000) {
                                content = next
                                saveError = null
                            }
                        },
                        modifier = Modifier.weight(1f).fillMaxWidth(),
                        placeholder = "(empty file)",
                        singleLine = false,
                        minLines = 12,
                        maxLines = Int.MAX_VALUE,
                        mono = true,
                        enabled = !saving,
                    )
                }

                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    color = c.surface,
                    contentColor = c.text,
                    shadowElevation = 0.dp,
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .navigationBarsPadding()
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                text = when {
                                    saving -> "Saving…"
                                    dirty -> "Unsaved changes"
                                    else -> "Saved on this device"
                                },
                                style = MaterialTheme.typography.titleSmall,
                                color = if (dirty && !saving) c.warning else c.text,
                            )
                            Text(
                                text = "${content.orEmpty().length} characters · ${savedContent.orEmpty().length} saved",
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = VcMono, fontSize = 10.sp),
                                color = c.textMuted,
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        VcButton(
                            text = "Save",
                            onClick = { save() },
                            variant = VcButtonVariant.PRIMARY,
                            icon = VcIcons.Save,
                            enabled = dirty && !saving,
                            loading = saving,
                            compact = true,
                        )
                    }
                }
            }
            else -> {
                VcEmptyState(
                    icon = VcIcons.FileText,
                    title = "Nothing to show",
                    body = "This file has no content yet.",
                    modifier = Modifier.padding(top = 36.dp).weight(1f),
                    cta = "Back to files",
                    onCta = onBack,
                )
            }
        }
    }

    if (showDiscard) {
        VcAlertDialog(
            onDismissRequest = { showDiscard = false },
            title = "Discard changes?",
            body = "Your edits to $path haven't been saved. Leaving now keeps the file as it was.",
            confirmLabel = "Discard",
            onConfirm = {
                showDiscard = false
                onBack()
            },
            dismissLabel = "Keep editing",
            onDismiss = { showDiscard = false },
            danger = true,
        )
    }
}
