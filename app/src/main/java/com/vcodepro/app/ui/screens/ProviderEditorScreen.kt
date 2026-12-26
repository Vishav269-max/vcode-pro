package com.vcodepro.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.text.KeyboardOptions
import com.vcodepro.app.data.AppStore
import com.vcodepro.app.data.Protocol
import com.vcodepro.app.data.ProviderConfig
import com.vcodepro.app.ui.VcAlertDialog
import com.vcodepro.app.ui.VcButton
import com.vcodepro.app.ui.VcButtonVariant
import com.vcodepro.app.ui.VcCard
import com.vcodepro.app.ui.VcCardGroup
import com.vcodepro.app.ui.VcDivider
import com.vcodepro.app.ui.VcEmptyState
import com.vcodepro.app.ui.VcIcon
import com.vcodepro.app.ui.VcIconButton
import com.vcodepro.app.ui.VcIcons
import com.vcodepro.app.ui.VcMono
import com.vcodepro.app.ui.VcNotice
import com.vcodepro.app.ui.VcNoticeKind
import com.vcodepro.app.ui.VcSwitchRow
import com.vcodepro.app.ui.VcTextField
import com.vcodepro.app.ui.VcTheme
import com.vcodepro.app.ui.VcTile
import com.vcodepro.app.ui.VcTopBarSlot
import com.vcodepro.app.ui.providerInitials
import java.util.UUID

@Composable
fun ProviderEditorScreen(
    store: AppStore,
    providerId: String?,
    onBack: () -> Unit,
    onSaved: () -> Unit,
) {
    val c = VcTheme.colors
    val existing = providerId?.let { store.providerById(it) }
    val isNew = providerId == null

    if (!isNew && existing == null) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(c.bg)
                .statusBarsPadding()
                .navigationBarsPadding(),
        ) {
            VcTopBarSlot(onBack = onBack) {
                Text("Provider", style = MaterialTheme.typography.titleLarge, color = c.text, modifier = Modifier.weight(1f))
            }
            VcEmptyState(
                icon = VcIcons.SlidersHorizontal,
                title = "Provider not found",
                body = "This provider may have been removed. Go back and pick another model.",
                modifier = Modifier.padding(top = 40.dp),
                cta = "Back",
                onCta = onBack,
            )
        }
        return
    }

    if (existing != null && existing.protocol == Protocol.OFFLINE) {
        OfflineDetail(store = store, provider = existing, onBack = onBack, onSaved = onSaved)
        return
    }

    var name by rememberSaveable(providerId) { mutableStateOf(existing?.name.orEmpty()) }
    var protocolWire by rememberSaveable(providerId) { mutableStateOf((existing?.protocol ?: Protocol.OPENAI).wire) }
    var baseUrl by rememberSaveable(providerId) { mutableStateOf(existing?.baseUrl.orEmpty()) }
    var model by rememberSaveable(providerId) { mutableStateOf(existing?.model.orEmpty()) }
    var apiKey by rememberSaveable(providerId) { mutableStateOf(existing?.apiKey.orEmpty()) }
    var requiresKey by rememberSaveable(providerId) { mutableStateOf(existing?.requiresKey ?: true) }
    var showKey by rememberSaveable(providerId) { mutableStateOf(false) }
    var showProtocolSheet by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    var nameError by remember { mutableStateOf<String?>(null) }
    var urlError by remember { mutableStateOf<String?>(null) }
    var modelError by remember { mutableStateOf<String?>(null) }

    val protocol = Protocol.fromWire(protocolWire)
    val isCustom = existing?.let { !it.builtIn } ?: true

    fun save(makeActive: Boolean) {
        val trimmedName = name.trim().replace(Regex("\\s+"), " ").take(60)
        val trimmedUrl = baseUrl.trim().trimEnd('/')
        val trimmedModel = model.trim().take(120)
        nameError = if (trimmedName.isEmpty()) "Enter a display name." else null
        urlError = when {
            trimmedUrl.isEmpty() -> "Enter the provider's base URL."
            !Regex("^https?://[^\\s/]+", RegexOption.IGNORE_CASE).containsMatchIn(trimmedUrl) -> "Use a full http:// or https:// URL."
            else -> null
        }
        modelError = if (trimmedModel.isEmpty()) "Enter a model ID." else null
        if (nameError != null || urlError != null || modelError != null) return

        val config = ProviderConfig(
            id = existing?.id ?: ("custom-" + UUID.randomUUID().toString().take(8)),
            name = trimmedName,
            protocol = protocol,
            baseUrl = trimmedUrl,
            model = trimmedModel,
            apiKey = apiKey.trim(),
            requiresKey = requiresKey,
            builtIn = existing?.builtIn ?: false,
            accentSlot = existing?.accentSlot ?: (trimmedName.hashCode() and 0x7fffffff) % 4,
            note = existing?.note ?: "Custom endpoint.",
        )
        store.saveProvider(config, makeActive = makeActive)
        when {
            makeActive && config.needsKey -> store.notify("Saved ${config.name}. Add a key before sending.")
            makeActive -> store.notify("Using ${config.name} · ${config.model}.")
            else -> store.notify("Saved ${config.name}.")
        }
        onSaved()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(c.bg)
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding(),
    ) {
        VcTopBarSlot(onBack = onBack) {
            Column(Modifier.weight(1f)) {
                Text(
                    text = existing?.name ?: "Custom endpoint",
                    style = MaterialTheme.typography.titleLarge,
                    color = c.text,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = if (existing?.builtIn == true) "BUILT-IN PRESET" else if (isNew) "NEW ENDPOINT" else "CUSTOM ENDPOINT",
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = VcMono, fontSize = 10.sp, letterSpacing = 0.8.sp),
                    color = c.accent,
                )
            }
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(top = 4.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            if (existing?.builtIn == true) {
                VcNotice(
                    kind = VcNoticeKind.INFO,
                    text = "Built-in preset. Your edits stay on this device; presets can be reset only by clearing app data.",
                )
            } else {
                VcNotice(
                    kind = VcNoticeKind.INFO,
                    text = "Requests go straight from this device to the base URL you enter. Nothing passes through a Vcode Pro server.",
                )
            }

            VcCard(modifier = Modifier.fillMaxWidth()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (existing != null) {
                        VcTile(
                            label = providerInitials(existing.name),
                            slot = existing.accentSlot,
                            size = 40.dp,
                            mono = true,
                        )
                        Spacer(Modifier.width(12.dp))
                    }
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = if (existing?.apiKey.isNullOrBlank()) "No key saved" else "Key saved · ${existing?.maskedKey()}",
                            style = MaterialTheme.typography.titleSmall,
                            color = if (existing?.apiKey.isNullOrBlank()) c.textMuted else c.text,
                        )
                        Text(
                            text = "Keys are stored in this app's private state file and never shown in logs or error messages.",
                            style = MaterialTheme.typography.bodySmall,
                            color = c.textMuted,
                        )
                    }
                }
            }

            VcTextField(
                value = name,
                onValueChange = {
                    if (it.length <= 60) {
                        name = it
                        nameError = null
                    }
                },
                modifier = Modifier.fillMaxWidth(),
                label = "Display name",
                placeholder = "My provider",
                leadingIcon = VcIcons.SlidersHorizontal,
                isError = nameError != null,
                errorText = nameError,
                singleLine = true,
            )

            Text(
                text = "PROTOCOL",
                style = MaterialTheme.typography.labelSmall.copy(fontFamily = VcMono, letterSpacing = 0.8.sp),
                color = c.textMuted,
                modifier = Modifier.padding(start = 2.dp, top = 2.dp),
            )
            Surface(
                onClick = { showProtocolSheet = true },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                color = c.surface,
                contentColor = c.text,
                border = BorderStroke(1.dp, c.borderInput),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(horizontal = 12.dp, vertical = 8.dp),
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
                        size = 34.dp,
                    )
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(protocol.label, style = MaterialTheme.typography.titleSmall, color = c.text)
                        Text(
                            text = when (protocol) {
                                Protocol.OPENAI -> "Chat Completions · best for OpenAI-compatible endpoints"
                                Protocol.ANTHROPIC -> "Messages API · Anthropic or compatible gateway"
                                Protocol.GEMINI -> "generateContent · Google Gemini"
                                else -> "Built-in offline demo"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = c.textMuted,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Spacer(Modifier.width(6.dp))
                    VcIcon(VcIcons.ChevronDown, "Choose protocol", Modifier.size(18.dp), c.textMuted)
                }
            }

            VcTextField(
                value = baseUrl,
                onValueChange = {
                    if (it.length <= 300) {
                        baseUrl = it
                        urlError = null
                    }
                },
                modifier = Modifier.fillMaxWidth(),
                label = "Base URL",
                placeholder = baseUrlPlaceholder(protocol),
                leadingIcon = VcIcons.Globe,
                isError = urlError != null,
                errorText = urlError,
                supportingText = when (protocol) {
                    Protocol.OPENAI -> "Usually ends with /v1. Local servers can use http://127.0.0.1:11434/v1."
                    Protocol.ANTHROPIC -> "Usually ends with /v1, for example https://api.anthropic.com/v1."
                    Protocol.GEMINI -> "Usually ends with /v1beta, for example https://generativelanguage.googleapis.com/v1beta."
                    else -> null
                },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
            )

            VcTextField(
                value = model,
                onValueChange = {
                    if (it.length <= 120) {
                        model = it
                        modelError = null
                    }
                },
                modifier = Modifier.fillMaxWidth(),
                label = "Model ID",
                placeholder = modelPlaceholder(protocol),
                leadingIcon = VcIcons.Cpu,
                isError = modelError != null,
                errorText = modelError,
                supportingText = "Sent as the model field on every request from chats that use this provider.",
                singleLine = true,
            )

            VcTextField(
                value = apiKey,
                onValueChange = { if (it.length <= 400) apiKey = it.trim() },
                modifier = Modifier.fillMaxWidth(),
                label = "API key",
                placeholder = if (requiresKey) "Paste your key" else "Not needed for this provider",
                leadingIcon = VcIcons.KeyRound,
                trailingIcon = {
                    VcIconButton(
                        icon = if (showKey) VcIcons.EyeOff else VcIcons.Eye,
                        contentDescription = if (showKey) "Hide API key" else "Show API key",
                        onClick = { showKey = !showKey },
                        modifier = Modifier.size(44.dp),
                        tint = c.textMuted,
                    )
                },
                supportingText = if (apiKey.isNotBlank()) {
                    "Saved on this device only. Masked in the UI and removed from error messages."
                } else {
                    "Stored in app-private state, unencrypted. Never logged or shown in errors."
                },
                singleLine = true,
                visualTransformation = if (showKey) VisualTransformation.None else PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
            )

            VcCardGroup {
                VcSwitchRow(
                    title = "Requires an API key",
                    subtitle = "Turn off for local servers or gateways that don't need one.",
                    checked = requiresKey,
                    onCheckedChange = { requiresKey = it },
                    icon = VcIcons.KeyRound,
                    iconSlot = 1,
                )
            }

            if (requiresKey && apiKey.isBlank()) {
                VcNotice(
                    kind = VcNoticeKind.WARNING,
                    text = "No key yet. You can save now, then add a key here before your first request.",
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                VcButton(
                    text = "Save",
                    onClick = { save(makeActive = false) },
                    modifier = Modifier.weight(1f),
                    variant = VcButtonVariant.SECONDARY,
                )
                VcButton(
                    text = "Save & use",
                    onClick = { save(makeActive = true) },
                    modifier = Modifier.weight(1f),
                    icon = VcIcons.Check,
                )
            }

            if (existing != null && !existing.builtIn) {
                VcButton(
                    text = "Remove custom endpoint",
                    onClick = { confirmDelete = true },
                    modifier = Modifier.fillMaxWidth(),
                    variant = VcButtonVariant.DANGER,
                    icon = VcIcons.Trash2,
                    compact = true,
                )
            }
        }
    }

    if (showProtocolSheet) {
        ProtocolPickerSheet(
            selected = protocol,
            onSelect = { picked ->
                protocolWire = picked.wire
                showProtocolSheet = false
            },
            onDismiss = { showProtocolSheet = false },
        )
    }

    if (confirmDelete && existing != null) {
        VcAlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = "Remove endpoint?",
            body = "“${existing.name}” will be removed from this device. Chats already using it will ask you to pick another model; their messages stay.",
            confirmLabel = "Remove",
            onConfirm = {
                confirmDelete = false
                store.deleteCustomProvider(existing.id)
                onSaved()
            },
            dismissLabel = "Cancel",
            onDismiss = { confirmDelete = false },
            danger = true,
        )
    }
}

@Composable
private fun OfflineDetail(
    store: AppStore,
    provider: ProviderConfig,
    onBack: () -> Unit,
    onSaved: () -> Unit,
) {
    val c = VcTheme.colors
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(c.bg)
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        VcTopBarSlot(onBack = onBack) {
            Text(
                text = "Offline demo",
                style = MaterialTheme.typography.titleLarge,
                color = c.text,
                modifier = Modifier.weight(1f),
            )
        }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(top = 8.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            VcCard(modifier = Modifier.fillMaxWidth()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    VcTile(label = "", slot = 0, icon = VcIcons.Bot, size = 44.dp)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text("Vcode Local Demo", style = MaterialTheme.typography.titleMedium, color = c.text)
                        Text(
                            "No key · runs on this device",
                            style = MaterialTheme.typography.bodySmall.copy(fontFamily = VcMono, fontSize = 11.sp),
                            color = c.textMuted,
                        )
                    }
                }
                Spacer(Modifier.height(12.dp))
                Text(
                    text = "The offline demo is a deterministic template engine, not a language model. It never leaves the device and never calls a network API. Use it to try the loop end to end.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = c.textMuted,
                )
            }

            Text(
                text = "WHAT IT HANDLES",
                style = MaterialTheme.typography.labelSmall.copy(fontFamily = VcMono, letterSpacing = 0.8.sp),
                color = c.textMuted,
                modifier = Modifier.padding(start = 4.dp),
            )
            VcCardGroup {
                OfflineBullet("Weather dashboard starter (HTML, CSS, JavaScript)")
                VcDivider()
                OfflineBullet("To-do app starter with local storage")
                VcDivider()
                OfflineBullet("Landing page, single-file HTML page, Python starter")
                VcDivider()
                OfflineBullet("List files and run a safe read-only command")
                VcDivider()
                OfflineBullet("Plan mode: a numbered plan you can apply with “go ahead”")
            }

            VcNotice(
                kind = VcNoticeKind.INFO,
                text = "Anything else gets an honest explanation, not a guess. Add a provider key for open-ended coding work.",
            )

            VcButton(
                text = if (store.state.settings.activeProviderId == provider.id) "Offline demo is active" else "Use offline demo",
                onClick = {
                    if (store.state.settings.activeProviderId != provider.id) {
                        store.setActiveProvider(provider.id)
                        store.notify("Using Vcode Local Demo · offline-demo.")
                    }
                    onSaved()
                },
                modifier = Modifier.fillMaxWidth(),
                enabled = store.state.settings.activeProviderId != provider.id,
                icon = VcIcons.Check,
            )
        }
    }
}

@Composable
private fun OfflineBullet(text: String) {
    val c = VcTheme.colors
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        VcIcon(VcIcons.Check, null, Modifier.size(16.dp), c.accent)
        Spacer(Modifier.width(10.dp))
        Text(text, style = MaterialTheme.typography.bodyMedium, color = c.text)
    }
}

private fun baseUrlPlaceholder(protocol: Protocol): String = when (protocol) {
    Protocol.OPENAI -> "https://api.openai.com/v1"
    Protocol.ANTHROPIC -> "https://api.anthropic.com/v1"
    Protocol.GEMINI -> "https://generativelanguage.googleapis.com/v1beta"
    Protocol.OFFLINE -> ""
}

private fun modelPlaceholder(protocol: Protocol): String = when (protocol) {
    Protocol.OPENAI -> "gpt-4.1-mini"
    Protocol.ANTHROPIC -> "claude-sonnet-4-5"
    Protocol.GEMINI -> "gemini-2.5-flash"
    Protocol.OFFLINE -> "offline-demo"
}
