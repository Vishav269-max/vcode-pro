package com.vcodepro.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vcodepro.app.data.AppStore
import com.vcodepro.app.data.Protocol
import com.vcodepro.app.data.ProviderConfig
import com.vcodepro.app.data.ProviderPresets
import com.vcodepro.app.ui.VcButton
import com.vcodepro.app.ui.VcButtonVariant
import com.vcodepro.app.ui.VcCard
import com.vcodepro.app.ui.VcCardGroup
import com.vcodepro.app.ui.VcDivider
import com.vcodepro.app.ui.VcIcon
import com.vcodepro.app.ui.VcIcons
import com.vcodepro.app.ui.VcMono
import com.vcodepro.app.ui.VcNotice
import com.vcodepro.app.ui.VcNoticeKind
import com.vcodepro.app.ui.VcTag
import com.vcodepro.app.ui.VcTheme
import com.vcodepro.app.ui.VcTile
import com.vcodepro.app.ui.VcTopBar
import com.vcodepro.app.ui.providerInitials

@Composable
fun ProvidersScreen(
    store: AppStore,
    onBack: () -> Unit,
    onEditProvider: (String?) -> Unit,
) {
    val c = VcTheme.colors
    var showPicker by remember { mutableStateOf(false) }
    val active = store.activeProvider()
    val all = store.state.providers
    val ready = all.filter { !it.needsKey && it.id != active.id }
    val needsKey = all.filter { it.needsKey }
    val readyIncludingActive = all.filter { !it.needsKey }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(c.bg)
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        VcTopBar(
            title = "Models & providers",
            subtitle = "BRING YOUR OWN KEY",
            onBack = onBack,
            actions = {
                com.vcodepro.app.ui.VcIconButton(
                    icon = VcIcons.Plus,
                    contentDescription = "Add custom endpoint",
                    onClick = { onEditProvider(null) },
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
                .padding(top = 8.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text(
                text = "Bring your own key, or start with the offline demo.",
                style = MaterialTheme.typography.titleLarge,
                color = c.text,
            )

            VcCard(modifier = Modifier.fillMaxWidth()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "ACTIVE MODEL",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = VcMono,
                            letterSpacing = 0.8.sp,
                        ),
                        color = c.textMuted,
                        modifier = Modifier.weight(1f),
                    )
                    VcTag(
                        text = when {
                            active.protocol == Protocol.OFFLINE -> "Offline demo"
                            active.needsKey -> "Needs key"
                            else -> "Ready"
                        },
                        fg = when {
                            active.protocol == Protocol.OFFLINE -> c.accent
                            active.needsKey -> c.warning
                            else -> c.success
                        },
                        bg = when {
                            active.protocol == Protocol.OFFLINE -> c.accentSoft
                            active.needsKey -> c.warningSoft
                            else -> c.successSoft
                        },
                    )
                }
                Spacer(Modifier.height(12.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    ProviderTile(active)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = active.name,
                            style = MaterialTheme.typography.titleMedium,
                            color = c.text,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = if (active.protocol == Protocol.OFFLINE) "No key · starter templates" else "${active.protocol.label} · ${active.model}",
                            style = MaterialTheme.typography.bodySmall.copy(fontFamily = VcMono, fontSize = 11.sp),
                            color = c.textMuted,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    VcButton(
                        text = "Switch model",
                        onClick = { showPicker = true },
                        modifier = Modifier.weight(1f),
                        variant = VcButtonVariant.SECONDARY,
                        icon = VcIcons.RefreshCw,
                        compact = true,
                    )
                    VcButton(
                        text = if (active.protocol == Protocol.OFFLINE) "Details" else "Edit",
                        onClick = { onEditProvider(active.id) },
                        modifier = Modifier.weight(1f),
                        variant = VcButtonVariant.SECONDARY,
                        icon = VcIcons.SlidersHorizontal,
                        compact = true,
                    )
                }
            }

            when {
                active.needsKey -> VcNotice(
                    kind = VcNoticeKind.WARNING,
                    text = "Add a key for this provider before sending. You can save the key in its settings.",
                    actionLabel = "Add key",
                    onAction = { onEditProvider(active.id) },
                )
                active.protocol == Protocol.OFFLINE -> VcNotice(
                    kind = VcNoticeKind.INFO,
                    text = "Offline demo is on. It builds starter templates on this device without a network call; add a provider for open-ended work.",
                )
                else -> VcNotice(
                    kind = VcNoticeKind.SUCCESS,
                    text = "${active.name} is ready. Requests go straight from this device to ${active.baseUrl}.",
                )
            }

            if (readyIncludingActive.isNotEmpty()) {
                GroupLabel("READY TO USE · ${readyIncludingActive.size}")
                VcCardGroup {
                    readyIncludingActive.forEachIndexed { index, provider ->
                        if (index > 0) VcDivider()
                        ProviderRow(
                            provider = provider,
                            active = provider.id == active.id,
                            onClick = { onEditProvider(provider.id) },
                        )
                    }
                }
            }

            if (needsKey.isNotEmpty()) {
                GroupLabel("NEEDS A KEY · ${needsKey.size}")
                VcCardGroup {
                    needsKey.forEachIndexed { index, provider ->
                        if (index > 0) VcDivider()
                        ProviderRow(
                            provider = provider,
                            active = provider.id == active.id,
                            onClick = { onEditProvider(provider.id) },
                        )
                    }
                }
            }

            VcButton(
                text = "Add custom endpoint",
                onClick = { onEditProvider(null) },
                modifier = Modifier.fillMaxWidth(),
                variant = VcButtonVariant.SECONDARY,
                icon = VcIcons.Plus,
            )

            Text(
                text = "${all.size} providers available: curated public presets plus custom endpoints. Keys stay in this app's private storage and are never written to logs or error messages.",
                style = MaterialTheme.typography.bodySmall,
                color = c.textMuted,
            )
        }
    }

    if (showPicker) {
        ModelPickerSheet(
            store = store,
            selectedProviderId = active.id,
            onSelect = { picked ->
                showPicker = false
                store.setActiveProvider(picked.id)
                if (picked.needsKey) {
                    store.notify("${picked.name} selected. Add a key before sending.")
                } else {
                    store.notify("Using ${picked.name} · ${picked.model}.")
                }
            },
            onDismiss = { showPicker = false },
            onManageProviders = { showPicker = false },
        )
    }
}

@Composable
private fun GroupLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelSmall.copy(
            fontFamily = VcMono,
            letterSpacing = 0.8.sp,
            fontSize = 11.sp,
        ),
        color = VcTheme.colors.textMuted,
        modifier = Modifier.padding(start = 4.dp, top = 4.dp),
    )
}

@Composable
private fun ProviderTile(provider: ProviderConfig, size: androidx.compose.ui.unit.Dp = 40.dp) {
    val c = VcTheme.colors
    if (provider.protocol == Protocol.OFFLINE) {
        VcTile(label = "", slot = 0, icon = VcIcons.Bot, size = size)
    } else {
        VcTile(label = providerInitials(provider.name), slot = provider.accentSlot, size = size, mono = true)
    }
}

@Composable
private fun ProviderRow(
    provider: ProviderConfig,
    active: Boolean,
    onClick: () -> Unit,
) {
    val c = VcTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 64.dp)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ProviderTile(provider, 38.dp)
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
                style = MaterialTheme.typography.bodySmall.copy(fontFamily = VcMono, fontSize = 11.sp),
                color = c.textMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.width(8.dp))
        when {
            active -> VcTag("Active", c.accent, c.accentSoft)
            provider.needsKey -> VcTag("Needs key", c.warning, c.warningSoft)
            provider.protocol != Protocol.OFFLINE && provider.apiKey.isNotBlank() -> VcTag("Key saved", c.success, c.successSoft)
        }
        Spacer(Modifier.width(6.dp))
        VcIcon(VcIcons.ChevronRight, null, Modifier.size(18.dp), c.textMuted)
    }
}
