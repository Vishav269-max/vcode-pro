package com.vcodepro.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vcodepro.app.data.AppStore
import com.vcodepro.app.data.Skill
import com.vcodepro.app.ui.VcAlertDialog
import com.vcodepro.app.ui.VcButton
import com.vcodepro.app.ui.VcButtonVariant
import com.vcodepro.app.ui.VcCard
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
import com.vcodepro.app.ui.formatDate
import kotlin.math.abs

@Composable
fun SkillsScreen(
    store: AppStore,
    onBack: () -> Unit,
) {
    val c = VcTheme.colors
    val skills = store.state.skills.sortedByDescending { it.createdAt }
    var editorOpen by remember { mutableStateOf(false) }
    var editorTarget by remember { mutableStateOf<Skill?>(null) }
    var pendingDelete by remember { mutableStateOf<Skill?>(null) }

    fun openEditor(skill: Skill?) {
        editorTarget = skill
        editorOpen = true
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(c.bg)
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        VcTopBar(
            title = "Custom skills",
            subtitle = "HOUSE RULES FOR PROVIDER CHATS",
            onBack = onBack,
            actions = {
                VcIconButton(
                    icon = VcIcons.Plus,
                    contentDescription = "Add skill",
                    onClick = { openEditor(null) },
                    tint = c.accent,
                )
            },
        )

        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(top = 6.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            VcNotice(
                kind = VcNoticeKind.INFO,
                text = "Skills are added to the system prompt for chats that use a connected provider. The offline demo uses built-in templates and ignores them.",
            )

            if (skills.isEmpty()) {
                VcEmptyState(
                    icon = VcIcons.Sparkles,
                    title = "No custom skills yet",
                    body = "Add house rules like “Write tests first” or “Explain changes in one short paragraph”. Every provider chat picks them up.",
                    modifier = Modifier.padding(top = 24.dp),
                    cta = "Add skill",
                    onCta = { openEditor(null) },
                )
            } else {
                skills.forEachIndexed { index, skill ->
                    val slot = when (abs(skill.name.hashCode()) % 4) {
                        0 -> 1
                        1 -> 2
                        2 -> 3
                        else -> 0
                    }
                    VcCard(
                        onClick = { openEditor(skill) },
                        modifier = Modifier.fillMaxWidth(),
                        contentPadding = PaddingValues(start = 12.dp, top = 12.dp, bottom = 12.dp, end = 10.dp),
                    ) {
                        Row(verticalAlignment = Alignment.Top) {
                            VcTile(label = "", slot = slot, icon = VcIcons.Sparkles, size = 38.dp)
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(
                                    text = skill.name,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = c.text,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = skill.instructions,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = c.textMuted,
                                    maxLines = 3,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    text = "Added ${formatDate(skill.createdAt)} · ${skill.instructions.length} chars",
                                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = VcMono, fontSize = 10.sp),
                                    color = c.textMuted,
                                )
                            }
                            Spacer(Modifier.width(6.dp))
                            VcIcon(VcIcons.ChevronRight, "Edit skill", Modifier.size(18.dp), c.textMuted)
                        }
                    }
                }

                VcButton(
                    text = "Add skill",
                    onClick = { openEditor(null) },
                    modifier = Modifier.fillMaxWidth(),
                    variant = VcButtonVariant.SECONDARY,
                    icon = VcIcons.Plus,
                )
            }

            Text(
                text = "Skills stay on this device in app-private storage. Up to 6,000 characters each, always on for provider chats in this build.",
                style = MaterialTheme.typography.bodySmall,
                color = c.textMuted,
                modifier = Modifier.padding(horizontal = 4.dp),
            )
        }
    }

    if (editorOpen) {
        SkillEditorSheet(
            existing = editorTarget,
            onDismiss = { editorOpen = false },
            onSave = { name, instructions ->
                val target = editorTarget
                if (target == null) {
                    store.saveSkill(name, instructions)
                    store.notify("Skill saved. It applies to provider chats.")
                } else {
                    store.updateSkill(target.id, name, instructions)
                    store.notify("Skill updated.")
                }
                editorOpen = false
            },
            onDelete = {
                val target = editorTarget
                if (target != null) {
                    editorOpen = false
                    pendingDelete = target
                }
            },
        )
    }

    val deleteTarget = pendingDelete
    if (deleteTarget != null) {
        VcAlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = "Delete skill?",
            body = "“${deleteTarget.name}” will stop being added to the system prompt for future messages.",
            confirmLabel = "Delete",
            onConfirm = {
                store.deleteSkill(deleteTarget.id)
                pendingDelete = null
                store.notify("Skill deleted.")
            },
            dismissLabel = "Cancel",
            onDismiss = { pendingDelete = null },
            danger = true,
        )
    }
}

@Composable
private fun SkillEditorSheet(
    existing: Skill?,
    onDismiss: () -> Unit,
    onSave: (String, String) -> Unit,
    onDelete: () -> Unit,
) {
    val c = VcTheme.colors
    var name by remember(existing?.id) { mutableStateOf(existing?.name.orEmpty()) }
    var instructions by remember(existing?.id) { mutableStateOf(existing?.instructions.orEmpty()) }
    var error by remember(existing?.id) { mutableStateOf<String?>(null) }

    VcSheet(
        onDismissRequest = onDismiss,
        title = if (existing == null) "Add skill" else "Edit skill",
    ) {
        VcTextField(
            value = name,
            onValueChange = {
                if (it.length <= 60) {
                    name = it
                    error = null
                }
            },
            modifier = Modifier.fillMaxWidth(),
            label = "Skill name",
            placeholder = "Write tests first",
            leadingIcon = VcIcons.Sparkles,
            supportingText = "${name.length}/60 · shown in the Skills list",
            isError = error != null && name.isBlank(),
            errorText = if (error != null && name.isBlank()) error else null,
            singleLine = true,
        )
        Spacer(Modifier.height(12.dp))
        VcTextField(
            value = instructions,
            onValueChange = {
                if (it.length <= 6000) {
                    instructions = it
                    error = null
                }
            },
            modifier = Modifier.fillMaxWidth(),
            label = "Instructions",
            placeholder = "Describe the rule the model should follow on every task…",
            supportingText = "${instructions.length}/6000 · added to the provider system prompt",
            isError = error != null && name.isNotBlank(),
            errorText = if (error != null && name.isNotBlank()) error else null,
            singleLine = false,
            minLines = 4,
            maxLines = 8,
        )
        Spacer(Modifier.height(12.dp))
        VcButton(
            text = if (existing == null) "Save skill" else "Save changes",
            onClick = {
                val cleanName = name.trim()
                val cleanInstructions = instructions.trim()
                error = when {
                    cleanName.isEmpty() -> "Give this skill a name."
                    cleanInstructions.isEmpty() -> "Add at least one instruction for the model."
                    else -> null
                }
                if (error == null) onSave(cleanName, cleanInstructions)
            },
            modifier = Modifier.fillMaxWidth(),
            icon = VcIcons.Check,
            enabled = name.isNotBlank() && instructions.isNotBlank(),
        )
        if (existing != null) {
            Spacer(Modifier.height(8.dp))
            VcButton(
                text = "Delete skill",
                onClick = onDelete,
                modifier = Modifier.fillMaxWidth(),
                variant = VcButtonVariant.DANGER,
                icon = VcIcons.Trash2,
                compact = true,
            )
        }
        Spacer(Modifier.height(2.dp))
    }
}
