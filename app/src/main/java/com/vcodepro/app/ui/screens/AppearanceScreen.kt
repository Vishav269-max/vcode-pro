package com.vcodepro.app.ui.screens

import android.os.Build
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vcodepro.app.data.AppStore
import com.vcodepro.app.data.ThemeMode
import com.vcodepro.app.ui.VcBrandMark
import com.vcodepro.app.ui.VcButton
import com.vcodepro.app.ui.VcButtonVariant
import com.vcodepro.app.ui.VcCard
import com.vcodepro.app.ui.VcCardGroup
import com.vcodepro.app.ui.VcDivider
import com.vcodepro.app.ui.VcIcon
import com.vcodepro.app.ui.VcIcons
import com.vcodepro.app.ui.VcMono
import com.vcodepro.app.ui.VcSwitchRow
import com.vcodepro.app.ui.VcTag
import com.vcodepro.app.ui.VcTheme
import com.vcodepro.app.ui.VcTile
import com.vcodepro.app.ui.VcTopBar

@Composable
fun AppearanceScreen(
    store: AppStore,
    onBack: () -> Unit,
) {
    val c = VcTheme.colors
    val settings = store.state.settings
    val dynamicSupported = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(c.bg)
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        VcTopBar(title = "Appearance", subtitle = "THEME & COLOUR", onBack = onBack)

        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(top = 6.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(Modifier.padding(start = 4.dp, bottom = 2.dp)) {
                Text(
                    text = "Pick a mood.",
                    style = MaterialTheme.typography.headlineMedium,
                    color = c.text,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "Dark is the default. Light keeps the same pine and mint roles on paper tones.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = c.textMuted,
                )
            }

            SectionLabel("THEME")
            VcCardGroup {
                Column(Modifier.fillMaxWidth().selectableGroup()) {
                    ThemeMode.entries.forEachIndexed { index, mode ->
                        if (index > 0) VcDivider()
                        ThemeOptionRow(
                            mode = mode,
                            selected = settings.theme == mode,
                            onSelect = { store.setTheme(mode) },
                        )
                    }
                }
            }

            SectionLabel("PREVIEW")
            VcCard(modifier = Modifier.fillMaxWidth()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    VcBrandMark(36.dp)
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text("Vcode Pro", style = MaterialTheme.typography.titleMedium, color = c.text)
                        Text("Build from your pocket.", style = MaterialTheme.typography.bodySmall, color = c.textMuted)
                    }
                    VcTag("Live", c.accent, c.accentSoft)
                }
                Spacer(Modifier.height(14.dp))

                Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterEnd) {
                    Surface(
                        shape = RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp, bottomStart = 16.dp, bottomEnd = 6.dp),
                        color = c.accentSoft,
                        contentColor = c.onAccentSoft,
                    ) {
                        Text(
                            text = "Build a weather dashboard",
                            style = MaterialTheme.typography.bodyMedium,
                            color = c.onAccentSoft,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))

                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    color = c.bg,
                    contentColor = c.text,
                    border = BorderStroke(1.dp, c.border),
                ) {
                    Column(Modifier.padding(10.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            VcTile(label = "", slot = 0, icon = VcIcons.FilePlus, size = 30.dp)
                            Spacer(Modifier.width(8.dp))
                            Column(Modifier.weight(1f)) {
                                Text("Write file", style = MaterialTheme.typography.labelLarge, color = c.text)
                                Text(
                                    "index.html",
                                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = VcMono, fontSize = 10.sp),
                                    color = c.textMuted,
                                )
                            }
                            Text(
                                "Completed",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = c.success,
                            )
                        }
                        Spacer(Modifier.height(10.dp))
                        Text(
                            text = "Built **index.html** with a `fetch` call and a 5-day forecast.",
                            style = MaterialTheme.typography.bodySmall,
                            color = c.text,
                        )
                    }
                }
                Spacer(Modifier.height(14.dp))

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    VcButton(
                        text = "Primary",
                        onClick = {},
                        modifier = Modifier.weight(1f),
                        compact = true,
                    )
                    VcButton(
                        text = "Secondary",
                        onClick = {},
                        modifier = Modifier.weight(1f),
                        variant = VcButtonVariant.SECONDARY,
                        compact = true,
                    )
                }
                Spacer(Modifier.height(12.dp))

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Swatch("Accent", c.accent, c.onAccent, Modifier.weight(1f))
                    Swatch("Surface", c.surface, c.text, Modifier.weight(1f))
                    Swatch("Text", c.text, c.bg, Modifier.weight(1f))
                    Swatch("Warn", c.warning, c.warningSoft, Modifier.weight(1f))
                }
            }

            SectionLabel("DYNAMIC COLOUR")
            VcCardGroup {
                VcSwitchRow(
                    title = "Dynamic colour",
                    subtitle = if (dynamicSupported) {
                        "Borrow the wallpaper's accent for buttons and highlights. Surfaces and text stay Vcode."
                    } else {
                        "Needs Android 12 or newer. This device keeps the Vcode palette."
                    },
                    checked = settings.dynamicColor && dynamicSupported,
                    onCheckedChange = { store.setDynamicColor(it) },
                    enabled = dynamicSupported,
                    icon = VcIcons.Palette,
                    iconSlot = 3,
                )
            }
            Text(
                text = if (dynamicSupported) {
                    "Dynamic colour only swaps accent roles. Contrast for text and controls stays part of the Vcode theme."
                } else {
                    "Your phone is on Android ${Build.VERSION.RELEASE}. Dynamic colour becomes available on Android 12+."
                },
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
        modifier = Modifier.padding(start = 4.dp, top = 6.dp),
    )
}

@Composable
private fun ThemeOptionRow(
    mode: ThemeMode,
    selected: Boolean,
    onSelect: () -> Unit,
) {
    val c = VcTheme.colors
    val (icon, slot, subtitle) = when (mode) {
        ThemeMode.DARK -> Triple(VcIcons.Moon, 0, "Deep pine surfaces with a mint accent.")
        ThemeMode.LIGHT -> Triple(VcIcons.Sun, 1, "Paper surfaces with a deep pine accent.")
        ThemeMode.SYSTEM -> Triple(VcIcons.Smartphone, 2, "Follow this phone's dark or light setting.")
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 64.dp)
            .selectable(
                selected = selected,
                role = Role.RadioButton,
                onClick = onSelect,
            )
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        VcTile(label = "", slot = slot, icon = icon, size = 38.dp)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(mode.label, style = MaterialTheme.typography.titleSmall, color = c.text)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = c.textMuted)
        }
        Spacer(Modifier.width(10.dp))
        Box(
            modifier = Modifier
                .size(22.dp)
                .clip(CircleShape)
                .border(1.5.dp, if (selected) c.accent else c.borderInput, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            if (selected) {
                Box(Modifier.size(11.dp).clip(CircleShape).background(c.accent))
            }
        }
    }
}

@Composable
private fun Swatch(label: String, bg: Color, fg: Color, modifier: Modifier = Modifier) {
    val c = VcTheme.colors
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(10.dp),
        color = bg,
        contentColor = fg,
        border = BorderStroke(1.dp, c.border),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = "Aa",
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold),
                color = fg,
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                color = fg,
            )
        }
    }
}
