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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vcodepro.app.BuildConfig
import com.vcodepro.app.ui.VcBrandMark
import com.vcodepro.app.ui.VcCard
import com.vcodepro.app.ui.VcCardGroup
import com.vcodepro.app.ui.VcDivider
import com.vcodepro.app.ui.VcIcons
import com.vcodepro.app.ui.VcMono
import com.vcodepro.app.ui.VcTheme
import com.vcodepro.app.ui.VcTile
import com.vcodepro.app.ui.VcTopBar

private data class Principle(
    val title: String,
    val body: String,
    val icon: Int,
    val slot: Int,
)

@Composable
fun AboutScreen(onBack: () -> Unit) {
    val c = VcTheme.colors
    val principles = listOf(
        Principle(
            "Local-first by design",
            "Chats, keys, skills and workspaces stay in this app's private storage on this device.",
            VcIcons.ShieldCheck,
            0,
        ),
        Principle(
            "Bring your own key",
            "Connect OpenAI-compatible endpoints, Anthropic or Gemini. Requests go straight from this device to the provider you choose.",
            VcIcons.KeyRound,
            1,
        ),
        Principle(
            "Real files, visible steps",
            "Every file read, write, command and page fetch appears as a tool card with its own output.",
            VcIcons.SquarePen,
            2,
        ),
        Principle(
            "Undo the last change",
            "File writes and edits keep a backup so you can undo the latest change in one tap from the chat.",
            VcIcons.Undo2,
            3,
        ),
        Principle(
            "An honest offline demo",
            "No key yet? Vcode Local Demo builds starter templates on this device and says so. It is a template engine, not a language model.",
            VcIcons.Bot,
            0,
        ),
    )
    val licences = listOf(
        "Manrope" to "SIL Open Font License 1.1",
        "JetBrains Mono" to "SIL Open Font License 1.1",
        "Lucide icons" to "ISC License",
        "AndroidX, Jetpack Compose, Kotlin" to "Apache License 2.0",
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(c.bg)
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        VcTopBar(title = "About", onBack = onBack)

        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(bottom = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(Modifier.height(12.dp))
            VcBrandMark(72.dp)
            Spacer(Modifier.height(14.dp))
            Text("Vcode Pro", style = MaterialTheme.typography.headlineMedium, color = c.text)
            Spacer(Modifier.height(2.dp))
            Text(
                text = "Version ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})",
                style = MaterialTheme.typography.labelMedium.copy(fontFamily = VcMono, fontSize = 11.sp),
                color = c.textMuted,
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = "Build from your pocket.",
                style = MaterialTheme.typography.titleMedium,
                color = c.accent,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(20.dp))

            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                horizontalAlignment = Alignment.Start,
            ) {
                SectionLabel("PRINCIPLES")
                VcCardGroup {
                    principles.forEachIndexed { index, principle ->
                        if (index > 0) VcDivider()
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.Top,
                        ) {
                            VcTile(label = "", slot = principle.slot, icon = principle.icon, size = 36.dp)
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(principle.title, style = MaterialTheme.typography.titleSmall, color = c.text)
                                Spacer(Modifier.height(2.dp))
                                Text(principle.body, style = MaterialTheme.typography.bodySmall, color = c.textMuted)
                            }
                        }
                    }
                }

                SectionLabel("THIS BUILD")
                VcCard(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = "Core coding-agent loop",
                        style = MaterialTheme.typography.titleSmall,
                        color = c.text,
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "Chats with search, Build and Plan modes, agent tools with approvals and undo, BYOK providers, workspace files, a file editor, custom skills and themes.",
                        style = MaterialTheme.typography.bodySmall,
                        color = c.textMuted,
                    )
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = "Not in this build",
                        style = MaterialTheme.typography.titleSmall,
                        color = c.text,
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "Video studio, Linux subsystem, on-device APK builds, browser or SSH, MCP servers, image attachments and hosted web search. Nothing here claims them.",
                        style = MaterialTheme.typography.bodySmall,
                        color = c.textMuted,
                    )
                }

                SectionLabel("LICENCES")
                VcCardGroup {
                    licences.forEachIndexed { index, (name, licence) ->
                        if (index > 0) VcDivider()
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(name, style = MaterialTheme.typography.titleSmall, color = c.text)
                                Text(
                                    text = licence,
                                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = VcMono, fontSize = 11.sp),
                                    color = c.textMuted,
                                )
                            }
                        }
                    }
                }
                Text(
                    text = "Licence texts are bundled with this app. Vcode Pro is an independent product. Provider and model names in presets belong to their owners and only describe compatible endpoints.",
                    style = MaterialTheme.typography.bodySmall,
                    color = c.textMuted,
                    modifier = Modifier.padding(horizontal = 4.dp),
                )

                SectionLabel("PRIVACY")
                VcCard(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = "No account, no analytics, no developer server. API keys are stored unencrypted in this app's private state file so they survive restarts; anyone with access to this device's app data could read them. Cleartext HTTP is allowed so local Ollama and LM Studio servers work.",
                        style = MaterialTheme.typography.bodySmall,
                        color = c.textMuted,
                    )
                }

                Spacer(Modifier.height(8.dp))
                Text(
                    text = "VCODE PRO ${BuildConfig.VERSION_NAME} · LOCAL-FIRST",
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = VcMono, fontSize = 10.sp, letterSpacing = 0.6.sp),
                    color = c.textMuted,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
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
        modifier = Modifier.padding(start = 4.dp, top = 6.dp),
    )
}
