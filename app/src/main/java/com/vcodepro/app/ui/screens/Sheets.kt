package com.vcodepro.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vcodepro.app.data.AppStore
import com.vcodepro.app.data.Protocol
import com.vcodepro.app.data.ProviderConfig
import com.vcodepro.app.data.Workspace
import com.vcodepro.app.ui.VcButton
import com.vcodepro.app.ui.VcButtonVariant
import com.vcodepro.app.ui.VcIcon
import com.vcodepro.app.ui.VcIcons
import com.vcodepro.app.ui.VcSheet
import com.vcodepro.app.ui.VcTag
import com.vcodepro.app.ui.VcTextField
import com.vcodepro.app.ui.VcTheme
import com.vcodepro.app.ui.VcTile
import com.vcodepro.app.ui.providerInitials

@Composable
fun ModelPickerSheet(
    store: AppStore,
    selectedProviderId: String?,
    onSelect: (ProviderConfig) -> Unit,
    onDismiss: () -> Unit,
    onManageProviders: () -> Unit,
) {
    val c = VcTheme.colors
    var query by rememberSaveable { mutableStateOf("") }
    val q = query.trim().lowercase()
    val filtered = store.state.providers.filter { p ->
        q.isEmpty() || p.name.lowercase().contains(q) || p.model.lowercase().contains(q) ||
            p.protocol.label.lowercase().contains(q) || p.id.lowercase().contains(q)
    }
    VcSheet(onDismissRequest = onDismiss, title = "Choose a model") {
        VcTextField(
            value = query,
            onValueChange = { query = it },
            modifier = Modifier.fillMaxWidth(),
            placeholder = "Search models and providers",
            leadingIcon = VcIcons.Search,
            singleLine = true,
        )
        Spacer(Modifier.height(12.dp))
        if (filtered.isEmpty()) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(vertical = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text("No models match “${query.trim()}”.", style = MaterialTheme.typography.titleSmall, color = c.text)
                Spacer(Modifier.height(4.dp))
                Text(
                    "Try a provider, protocol or model ID.",
                    style = MaterialTheme.typography.bodySmall,
                    color = c.textMuted,
                )
            }
        } else {
            Column(
                modifier = Modifier.fillMaxWidth().heightIn(max = 380.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                filtered.forEach { provider ->
                    val selected = provider.id == selectedProviderId
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { onSelect(provider) },
                        shape = RoundedCornerShape(12.dp),
                        color = if (selected) c.accentSoft else c.surface,
                        contentColor = c.text,
                        border = if (selected) BorderStroke(1.dp, c.accent.copy(alpha = 0.55f)) else null,
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            VcTile(
                                label = if (provider.protocol == Protocol.OFFLINE) "" else providerInitials(provider.name),
                                slot = provider.accentSlot,
                                icon = if (provider.protocol == Protocol.OFFLINE) VcIcons.Bot else null,
                                size = 38.dp,
                                mono = true,
                            )
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(
                                    text = provider.name,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = c.text,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = provider.subtitle,
                                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = com.vcodepro.app.ui.VcMono, fontSize = 11.sp),
                                    color = c.textMuted,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            if (provider.needsKey) {
                                Spacer(Modifier.width(6.dp))
                                VcTag("Needs key", c.warning, c.warningSoft)
                            }
                            if (selected) {
                                Spacer(Modifier.width(8.dp))
                                VcIcon(VcIcons.Check, "Selected", Modifier.size(18.dp), c.accent)
                            }
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        VcButton(
            text = "Manage providers",
            onClick = {
                onDismiss()
                onManageProviders()
            },
            modifier = Modifier.fillMaxWidth(),
            variant = VcButtonVariant.SECONDARY,
            icon = VcIcons.SlidersHorizontal,
        )
    }
}

@Composable
fun WorkspacePickerSheet(
    store: AppStore,
    selectedWorkspaceId: String?,
    onSelect: (Workspace) -> Unit,
    onDismiss: () -> Unit,
) {
    val c = VcTheme.colors
    var newName by rememberSaveable { mutableStateOf("") }
    VcSheet(onDismissRequest = onDismiss, title = "Choose a workspace") {
        Column(
            modifier = Modifier.fillMaxWidth().heightIn(max = 260.dp).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            store.state.workspaces.forEachIndexed { index, workspace ->
                val selected = workspace.id == selectedWorkspaceId
                Surface(
                    onClick = { onSelect(workspace) },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    color = if (selected) c.accentSoft else c.surface,
                    contentColor = c.text,
                    border = if (selected) BorderStroke(1.dp, c.accent.copy(alpha = 0.55f)) else null,
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(horizontal = 8.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        VcTile(label = "", slot = (index + 2) % 4, icon = VcIcons.Folder, size = 38.dp)
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(workspace.name, style = MaterialTheme.typography.titleSmall, color = c.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(
                                "workspaces/${workspace.slug}",
                                style = MaterialTheme.typography.bodySmall.copy(fontFamily = com.vcodepro.app.ui.VcMono, fontSize = 11.sp),
                                color = c.textMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        if (selected) {
                            VcIcon(VcIcons.Check, "Selected", Modifier.size(18.dp), c.accent)
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(14.dp))
        Text("New workspace", style = MaterialTheme.typography.titleSmall, color = c.text)
        Spacer(Modifier.height(6.dp))
        VcTextField(
            value = newName,
            onValueChange = { if (it.length <= 48) newName = it },
            modifier = Modifier.fillMaxWidth(),
            placeholder = "Workspace name",
            singleLine = true,
            supportingText = "Created as a private folder inside Vcode Pro.",
        )
        Spacer(Modifier.height(8.dp))
        VcButton(
            text = "Create workspace",
            onClick = {
                val created = store.createWorkspace(newName)
                if (created != null) {
                    newName = ""
                    onSelect(created)
                } else {
                    store.notify("Enter a workspace name.")
                }
            },
            modifier = Modifier.fillMaxWidth(),
            variant = VcButtonVariant.SECONDARY,
            icon = VcIcons.Plus,
            enabled = newName.trim().isNotEmpty(),
        )
    }
}

@Composable
fun ProtocolPickerSheet(
    selected: Protocol,
    onSelect: (Protocol) -> Unit,
    onDismiss: () -> Unit,
) {
    val c = VcTheme.colors
    val options = listOf(Protocol.OPENAI, Protocol.ANTHROPIC, Protocol.GEMINI)
    VcSheet(onDismissRequest = onDismiss, title = "Choose protocol") {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            options.forEach { protocol ->
                val isSelected = protocol == selected
                Surface(
                    onClick = { onSelect(protocol) },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    color = if (isSelected) c.accentSoft else c.surface,
                    contentColor = c.text,
                    border = if (isSelected) BorderStroke(1.dp, c.accent.copy(alpha = 0.55f)) else null,
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().heightIn(min = 60.dp).padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        VcTile(
                            label = "",
                            slot = when (protocol) {
                                Protocol.OPENAI -> 1
                                Protocol.ANTHROPIC -> 2
                                Protocol.GEMINI -> 3
                                else -> 0
                            },
                            icon = when (protocol) {
                                Protocol.OPENAI -> VcIcons.Zap
                                Protocol.ANTHROPIC -> VcIcons.Bot
                                else -> VcIcons.Sparkles
                            },
                            size = 38.dp,
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(protocol.label, style = MaterialTheme.typography.titleSmall, color = c.text)
                            Text(
                                protocolBlurb(protocol),
                                style = MaterialTheme.typography.bodySmall,
                                color = c.textMuted,
                            )
                        }
                        if (isSelected) VcIcon(VcIcons.Check, "Selected", Modifier.size(18.dp), c.accent)
                    }
                }
            }
        }
    }
}

fun protocolBlurb(protocol: Protocol): String = when (protocol) {
    Protocol.OPENAI -> "Chat Completions API. Works with OpenAI, OpenRouter, Groq, Ollama, LM Studio and most custom endpoints."
    Protocol.ANTHROPIC -> "Messages API with native tool use. Use Anthropic or an Anthropic-compatible gateway."
    Protocol.GEMINI -> "generateContent API with function calling. Use Google Gemini or a compatible endpoint."
    Protocol.OFFLINE -> "Built-in starter templates. No network and no key."
}
