package com.vcodepro.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vcodepro.app.data.AppStore
import com.vcodepro.app.ui.VcCardGroup
import com.vcodepro.app.ui.VcDivider
import com.vcodepro.app.ui.VcIcons
import com.vcodepro.app.ui.VcMono
import com.vcodepro.app.ui.VcSettingsRow
import com.vcodepro.app.ui.VcSwitchRow
import com.vcodepro.app.ui.VcTheme
import com.vcodepro.app.ui.VcTopBar

@Composable
fun SettingsScreen(
    store: AppStore,
    onBack: () -> Unit,
    onOpenProviders: () -> Unit,
    onOpenFiles: () -> Unit,
    onOpenSkills: () -> Unit,
    onOpenAppearance: () -> Unit,
    onOpenAbout: () -> Unit,
) {
    val c = VcTheme.colors
    val settings = store.state.settings
    val active = store.activeProvider()
    val skillsCount = store.state.skills.size
    val workspacesCount = store.state.workspaces.size

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(c.bg)
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        VcTopBar(title = "Settings", onBack = onBack)

        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(top = 4.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(Modifier.padding(start = 4.dp, bottom = 4.dp)) {
                Text(
                    text = "How Vcode Pro works for you.",
                    style = MaterialTheme.typography.headlineMedium,
                    color = c.text,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "Approvals, models, files and appearance all stay on this device.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = c.textMuted,
                )
            }

            SectionLabel("AGENT")
            VcCardGroup {
                VcSettingsRow(
                    title = "Models & providers",
                    subtitle = "Active: ${active.name} · ${if (active.protocol == com.vcodepro.app.data.Protocol.OFFLINE) "offline demo" else active.model}",
                    icon = VcIcons.SlidersHorizontal,
                    iconSlot = 0,
                    onClick = onOpenProviders,
                )
                VcDivider()
                VcSwitchRow(
                    title = "Auto-approve edits",
                    subtitle = "File writes and patches run without asking first.",
                    checked = settings.autoApproveEdits,
                    onCheckedChange = { store.setAutoApproveEdits(it) },
                    icon = VcIcons.SquarePen,
                    iconSlot = 0,
                )
                VcDivider()
                VcSwitchRow(
                    title = "Auto-approve commands",
                    subtitle = "Shell commands run without asking. Plan mode still blocks them.",
                    checked = settings.autoApproveCommands,
                    onCheckedChange = { store.setAutoApproveCommands(it) },
                    icon = VcIcons.Terminal,
                    iconSlot = 3,
                )
            }

            SectionLabel("CUSTOMIZATION")
            VcCardGroup {
                VcSettingsRow(
                    title = "Appearance",
                    subtitle = "${settings.theme.label} theme" +
                        if (settings.dynamicColor) " · dynamic colour" else " · Vcode palette",
                    icon = VcIcons.Palette,
                    iconSlot = 1,
                    onClick = onOpenAppearance,
                )
                VcDivider()
                VcSettingsRow(
                    title = "Custom skills",
                    subtitle = if (skillsCount == 0) "None yet · add house rules for provider chats" else "$skillsCount saved · added to provider system prompts",
                    icon = VcIcons.Sparkles,
                    iconSlot = 2,
                    onClick = onOpenSkills,
                )
            }

            SectionLabel("WORKSPACES")
            VcCardGroup {
                VcSettingsRow(
                    title = "Workspace files",
                    subtitle = if (workspacesCount == 1) "1 workspace · stored inside the app" else "$workspacesCount workspaces · stored inside the app",
                    icon = VcIcons.FolderOpen,
                    iconSlot = 2,
                    onClick = onOpenFiles,
                )
            }

            SectionLabel("ABOUT")
            VcCardGroup {
                VcSettingsRow(
                    title = "About Vcode Pro",
                    subtitle = "Version ${com.vcodepro.app.BuildConfig.VERSION_NAME} · brand, principles and licences",
                    icon = VcIcons.Info,
                    iconSlot = 0,
                    onClick = onOpenAbout,
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp, start = 4.dp, end = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "VCODE PRO ${com.vcodepro.app.BuildConfig.VERSION_NAME} · LOCAL-FIRST",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = VcMono,
                        fontSize = 10.sp,
                        letterSpacing = 0.6.sp,
                    ),
                    color = c.textMuted,
                )
            }
            Text(
                text = "No account, no telemetry, no shared keys. Bring your own provider key or use the offline demo. Every tool step is shown in the chat.",
                style = MaterialTheme.typography.bodySmall,
                color = c.textMuted,
                modifier = Modifier.padding(horizontal = 4.dp),
            )
        }
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelSmall.copy(
            fontFamily = VcMono,
            letterSpacing = 0.8.sp,
            fontSize = 11.sp,
        ),
        color = VcTheme.colors.textMuted,
        modifier = Modifier.padding(start = 4.dp).padding(top = 6.dp),
    )
}
