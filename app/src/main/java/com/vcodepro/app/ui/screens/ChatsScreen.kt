package com.vcodepro.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vcodepro.app.data.AppStore
import com.vcodepro.app.data.ChatSession
import com.vcodepro.app.ui.VcAlertDialog
import com.vcodepro.app.ui.VcBrandMark
import com.vcodepro.app.ui.VcButton
import com.vcodepro.app.ui.VcCard
import com.vcodepro.app.ui.VcEmptyState
import com.vcodepro.app.ui.VcIcon
import com.vcodepro.app.ui.VcIconButton
import com.vcodepro.app.ui.VcIcons
import com.vcodepro.app.ui.VcMono
import com.vcodepro.app.ui.VcTag
import com.vcodepro.app.ui.VcTextField
import com.vcodepro.app.ui.VcTheme
import com.vcodepro.app.ui.VcTile
import com.vcodepro.app.ui.formatRelativeTime
import com.vcodepro.app.ui.sessionInitial
import kotlin.math.abs

@Composable
fun ChatsScreen(
    store: AppStore,
    onNewChat: () -> Unit,
    onOpenChat: (String) -> Unit,
    onOpenFiles: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    val c = VcTheme.colors
    var query by rememberSaveable { mutableStateOf("") }
    var pendingDeleteId by remember { mutableStateOf<String?>(null) }
    val sessions = remember(store.state.sessions, query) {
        val q = query.trim()
        store.state.sessions
            .filter { session ->
                q.isEmpty() || session.title.contains(q, ignoreCase = true) ||
                    session.messages.any { it.text.contains(q, ignoreCase = true) }
            }
            .sortedByDescending { it.updatedAt }
    }
    val pendingDelete = pendingDeleteId?.let { id -> store.state.sessions.firstOrNull { it.id == id } }

    Box(Modifier.fillMaxSize().background(c.bg)) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding(),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp, top = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                VcBrandMark(34.dp)
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text("Vcode Pro", style = MaterialTheme.typography.titleLarge, color = c.text)
                    Text(
                        "LOCAL-FIRST",
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = VcMono, fontSize = 10.sp),
                        color = c.accent,
                    )
                }
                VcIconButton(VcIcons.FolderOpen, "Workspace files", onOpenFiles)
                VcIconButton(VcIcons.Settings, "Settings", onOpenSettings)
            }

            LazyColumn(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                item {
                    Column {
                        Text(
                            text = "Build from your pocket.",
                            style = MaterialTheme.typography.headlineLarge,
                            color = c.text,
                        )
                        Spacer(Modifier.height(8.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            VcIcon(VcIcons.Lock, null, Modifier.size(14.dp), c.textMuted)
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = "Chats, keys and workspaces stay in this app.",
                                style = MaterialTheme.typography.bodySmall,
                                color = c.textMuted,
                            )
                        }
                        Spacer(Modifier.height(16.dp))
                        VcTextField(
                            value = query,
                            onValueChange = { query = it },
                            modifier = Modifier.fillMaxWidth(),
                            placeholder = "Search sessions",
                            leadingIcon = VcIcons.Search,
                            singleLine = true,
                            trailingIcon = if (query.isNotEmpty()) {
                                {
                                    VcIconButton(
                                        icon = VcIcons.X,
                                        contentDescription = "Clear search",
                                        onClick = { query = "" },
                                        modifier = Modifier.size(40.dp),
                                        tint = c.textMuted,
                                    )
                                }
                            } else null,
                        )
                    }
                }

                if (sessions.isEmpty()) {
                    item {
                        if (query.isBlank()) {
                            VcEmptyState(
                                icon = VcIcons.MessageSquareCode,
                                title = "Nothing running yet",
                                body = "Pick a workspace, describe the change, and Vcode Pro will plan it, edit real files, and show every step.",
                                modifier = Modifier.padding(top = 16.dp),
                            )
                        } else {
                            VcEmptyState(
                                icon = VcIcons.Search,
                                title = "No sessions match",
                                body = "Nothing in your chats mentions “${query.trim()}”. Try a different title, tool or message word.",
                                modifier = Modifier.padding(top = 16.dp),
                                cta = "Clear search",
                                onCta = { query = "" },
                            )
                        }
                    }
                } else {
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(top = 6.dp, bottom = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = if (query.isBlank()) "SESSIONS" else "MATCHES",
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = VcMono, letterSpacing = 0.8.sp),
                                color = c.textMuted,
                                modifier = Modifier.weight(1f),
                            )
                            Text(
                                text = sessions.size.toString(),
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = VcMono),
                                color = c.textMuted,
                            )
                        }
                    }
                    items(sessions, key = { it.id }) { session ->
                        SessionCard(
                            session = session,
                            onClick = { onOpenChat(session.id) },
                            onDeleteRequest = { pendingDeleteId = session.id },
                        )
                    }
                }
            }

            VcButton(
                text = "New chat",
                onClick = onNewChat,
                modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 12.dp),
                icon = VcIcons.Plus,
            )
        }

        if (pendingDelete != null) {
            VcAlertDialog(
                onDismissRequest = { pendingDeleteId = null },
                title = "Delete chat?",
                body = "“${pendingDelete.title}” and its messages will be removed from this device. Workspace files are not deleted.",
                confirmLabel = "Delete",
                onConfirm = {
                    store.deleteSession(pendingDelete.id)
                    pendingDeleteId = null
                },
                dismissLabel = "Cancel",
                onDismiss = { pendingDeleteId = null },
                danger = true,
            )
        }
    }
}

@Composable
private fun SessionCard(
    session: ChatSession,
    onClick: () -> Unit,
    onDeleteRequest: () -> Unit,
) {
    val c = VcTheme.colors
    var menuOpen by remember { mutableStateOf(false) }
    val slot = abs(session.title.hashCode()) % 4
    VcCard(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(start = 12.dp, top = 12.dp, bottom = 12.dp, end = 2.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            VcTile(label = sessionInitial(session.title), slot = slot, size = 40.dp)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = session.title,
                        style = MaterialTheme.typography.titleMedium,
                        color = c.text,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    if (session.hasPendingRun) {
                        Spacer(Modifier.width(8.dp))
                        VcTag("Running", c.accent, c.accentSoft)
                    }
                }
                Spacer(Modifier.height(2.dp))
                Text(
                    text = "${session.workspaceName} · ${session.mode.label} · ${session.providerName}",
                    style = MaterialTheme.typography.bodySmall,
                    color = c.textMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(3.dp))
                Text(
                    text = "${formatRelativeTime(session.updatedAt)} · ${session.messages.size} messages",
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = VcMono, fontSize = 10.sp),
                    color = c.textMuted,
                    maxLines = 1,
                )
            }
            Box {
                VcIconButton(
                    icon = VcIcons.EllipsisVertical,
                    contentDescription = "Chat options for ${session.title}",
                    onClick = { menuOpen = true },
                )
                DropdownMenu(
                    expanded = menuOpen,
                    onDismissRequest = { menuOpen = false },
                    containerColor = c.surface,
                ) {
                    DropdownMenuItem(
                        text = { Text("Delete chat", color = c.danger, fontWeight = FontWeight.SemiBold) },
                        onClick = {
                            menuOpen = false
                            onDeleteRequest()
                        },
                    )
                }
            }
        }
    }
}
