package com.vcodepro.app.ui

import androidx.annotation.DrawableRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vcodepro.app.R
import com.vcodepro.app.data.ApprovalDecision
import com.vcodepro.app.data.ApprovalRequest
import com.vcodepro.app.data.ToolNames
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object VcIcons {
    val ArrowLeft = R.drawable.ic_arrow_left
    val ArrowUp = R.drawable.ic_arrow_up
    val BookOpen = R.drawable.ic_book_open
    val Bot = R.drawable.ic_bot
    val Check = R.drawable.ic_check
    val ChevronDown = R.drawable.ic_chevron_down
    val ChevronRight = R.drawable.ic_chevron_right
    val CircleAlert = R.drawable.ic_circle_alert
    val CircleCheck = R.drawable.ic_circle_check
    val CircleDot = R.drawable.ic_circle_dot
    val CircleX = R.drawable.ic_circle_x
    val Clock = R.drawable.ic_clock
    val Copy = R.drawable.ic_copy
    val Cpu = R.drawable.ic_cpu
    val Ellipsis = R.drawable.ic_ellipsis
    val EllipsisVertical = R.drawable.ic_ellipsis_vertical
    val Eye = R.drawable.ic_eye
    val EyeOff = R.drawable.ic_eye_off
    val FileCode = R.drawable.ic_file_code
    val FilePlus = R.drawable.ic_file_plus
    val FileText = R.drawable.ic_file_text
    val Folder = R.drawable.ic_folder
    val FolderOpen = R.drawable.ic_folder_open
    val Folders = R.drawable.ic_folders
    val Globe = R.drawable.ic_globe
    val Info = R.drawable.ic_info
    val KeyRound = R.drawable.ic_key_round
    val Laptop = R.drawable.ic_laptop
    val ListTree = R.drawable.ic_list_tree
    val Lock = R.drawable.ic_lock
    val MessageSquareCode = R.drawable.ic_message_square_code
    val Moon = R.drawable.ic_moon
    val Palette = R.drawable.ic_palette
    val Play = R.drawable.ic_play
    val Plus = R.drawable.ic_plus
    val RefreshCw = R.drawable.ic_refresh_cw
    val Save = R.drawable.ic_save
    val Search = R.drawable.ic_search
    val Send = R.drawable.ic_send
    val Settings = R.drawable.ic_settings
    val ShieldCheck = R.drawable.ic_shield_check
    val SlidersHorizontal = R.drawable.ic_sliders_horizontal
    val Smartphone = R.drawable.ic_smartphone
    val Sparkles = R.drawable.ic_sparkles
    val Square = R.drawable.ic_square
    val SquarePen = R.drawable.ic_square_pen
    val Sun = R.drawable.ic_sun
    val Terminal = R.drawable.ic_terminal
    val Trash2 = R.drawable.ic_trash_2
    val Undo2 = R.drawable.ic_undo_2
    val Wrench = R.drawable.ic_wrench
    val X = R.drawable.ic_x
    val Zap = R.drawable.ic_zap

    fun forTool(name: String): Int = when (name) {
        ToolNames.LIST_FILES -> FolderOpen
        ToolNames.READ_FILE -> FileText
        ToolNames.WRITE_FILE -> FilePlus
        ToolNames.REPLACE_IN_FILE -> SquarePen
        ToolNames.RUN_COMMAND -> Terminal
        ToolNames.FETCH_URL -> Globe
        else -> Wrench
    }
}

@Composable
fun VcIcon(
    @DrawableRes icon: Int,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    tint: Color = LocalContentColor.current,
) {
    Icon(
        painter = painterResource(icon),
        contentDescription = contentDescription,
        modifier = modifier,
        tint = tint,
    )
}

enum class VcButtonVariant { PRIMARY, SECONDARY, GHOST, DANGER }

@Composable
fun VcButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    variant: VcButtonVariant = VcButtonVariant.PRIMARY,
    @DrawableRes icon: Int? = null,
    enabled: Boolean = true,
    loading: Boolean = false,
    compact: Boolean = false,
) {
    val c = VcTheme.colors
    val container = when (variant) {
        VcButtonVariant.PRIMARY -> c.accent
        VcButtonVariant.SECONDARY -> c.surfaceRaised
        VcButtonVariant.GHOST -> Color.Transparent
        VcButtonVariant.DANGER -> c.dangerSoft
    }
    val contentColor = when (variant) {
        VcButtonVariant.PRIMARY -> c.onAccent
        VcButtonVariant.SECONDARY -> c.text
        VcButtonVariant.GHOST -> c.accent
        VcButtonVariant.DANGER -> c.danger
    }
    val fg = if (enabled && !loading) contentColor else contentColor.copy(alpha = 0.38f)
    val border = when (variant) {
        VcButtonVariant.SECONDARY -> BorderStroke(1.dp, c.border)
        VcButtonVariant.DANGER -> BorderStroke(1.dp, c.danger.copy(alpha = 0.35f))
        else -> null
    }
    val minHeight = if (compact) 40.dp else 48.dp
    Surface(
        onClick = onClick,
        enabled = enabled && !loading,
        modifier = modifier.heightIn(min = minHeight),
        shape = RoundedCornerShape(12.dp),
        color = container,
        contentColor = fg,
        border = border,
    ) {
        CompositionLocalProvider(LocalContentColor provides fg) {
            Row(
                modifier = Modifier.padding(
                    horizontal = if (compact) 12.dp else 16.dp,
                    vertical = if (compact) 8.dp else 12.dp,
                ),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
            ) {
                if (loading) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        color = fg,
                        strokeWidth = 2.dp,
                    )
                } else if (icon != null) {
                    VcIcon(icon, null, Modifier.size(18.dp), fg)
                }
                if (text.isNotEmpty()) {
                    if (loading || icon != null) Spacer(Modifier.width(8.dp))
                    Text(
                        text = text,
                        style = if (compact) MaterialTheme.typography.labelMedium else MaterialTheme.typography.labelLarge,
                        color = fg,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
fun VcIconButton(
    @DrawableRes icon: Int,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tint: Color = VcTheme.colors.textMuted,
    enabled: Boolean = true,
    filled: Boolean = false,
) {
    val c = VcTheme.colors
    IconButton(
        onClick = onClick,
        modifier = modifier.size(48.dp),
        enabled = enabled,
        colors = IconButtonDefaults.iconButtonColors(
            contentColor = tint,
            disabledContentColor = tint.copy(alpha = 0.38f),
        ),
    ) {
        Box(
            modifier = if (filled) {
                Modifier.size(38.dp).clip(RoundedCornerShape(12.dp)).background(c.surfaceRaised)
            } else Modifier.size(36.dp),
            contentAlignment = Alignment.Center,
        ) {
            VcIcon(icon, contentDescription, Modifier.size(21.dp), if (enabled) tint else tint.copy(alpha = 0.38f))
        }
    }
}

@Composable
fun VcTextField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    label: String? = null,
    placeholder: String? = null,
    @DrawableRes leadingIcon: Int? = null,
    trailingIcon: (@Composable () -> Unit)? = null,
    isError: Boolean = false,
    errorText: String? = null,
    singleLine: Boolean = true,
    minLines: Int = 1,
    maxLines: Int = if (singleLine) 1 else 6,
    mono: Boolean = false,
    enabled: Boolean = true,
    supportingText: String? = null,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
    visualTransformation: VisualTransformation = VisualTransformation.None,
) {
    val c = VcTheme.colors
    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedTextColor = c.text,
        unfocusedTextColor = c.text,
        disabledTextColor = c.textMuted.copy(alpha = 0.5f),
        errorTextColor = c.text,
        focusedContainerColor = c.surface,
        unfocusedContainerColor = c.surface,
        disabledContainerColor = c.surface,
        errorContainerColor = c.surface,
        cursorColor = c.accent,
        errorCursorColor = c.danger,
        focusedBorderColor = c.accent,
        unfocusedBorderColor = c.borderInput,
        disabledBorderColor = c.border,
        errorBorderColor = c.danger,
        focusedLabelColor = c.accent,
        unfocusedLabelColor = c.textMuted,
        disabledLabelColor = c.textMuted.copy(alpha = 0.5f),
        errorLabelColor = c.danger,
    )
    val support: (@Composable () -> Unit)? = when {
        !errorText.isNullOrBlank() -> {
            { Text(errorText, style = MaterialTheme.typography.bodySmall, color = c.danger) }
        }
        supportingText != null -> {
            { Text(supportingText, style = MaterialTheme.typography.bodySmall, color = c.textMuted) }
        }
        else -> null
    }
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier,
        enabled = enabled,
        textStyle = if (mono) {
            MaterialTheme.typography.bodyMedium.copy(fontFamily = VcMono, fontSize = 14.sp, lineHeight = 20.sp)
        } else {
            MaterialTheme.typography.bodyLarge
        },
        label = label?.let { { Text(it) } },
        placeholder = placeholder?.let { { Text(it, color = c.textMuted.copy(alpha = 0.72f)) } },
        leadingIcon = leadingIcon?.let { { VcIcon(it, null, Modifier.size(20.dp), c.textMuted) } },
        trailingIcon = trailingIcon,
        supportingText = support,
        isError = isError,
        singleLine = singleLine,
        minLines = if (singleLine) 1 else minLines,
        maxLines = maxLines,
        visualTransformation = visualTransformation,
        keyboardOptions = keyboardOptions,
        keyboardActions = keyboardActions,
        shape = RoundedCornerShape(12.dp),
        colors = fieldColors,
    )
}

@Composable
fun VcCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    contentPadding: PaddingValues = PaddingValues(16.dp),
    content: @Composable ColumnScope.() -> Unit,
) {
    val c = VcTheme.colors
    val shape = RoundedCornerShape(18.dp)
    val border = BorderStroke(1.dp, c.border)
    if (onClick != null) {
        Surface(
            onClick = onClick,
            modifier = modifier,
            shape = shape,
            color = c.surface,
            contentColor = c.text,
            border = border,
        ) {
            Column(Modifier.padding(contentPadding), content = content)
        }
    } else {
        Surface(
            modifier = modifier,
            shape = shape,
            color = c.surface,
            contentColor = c.text,
            border = border,
        ) {
            Column(Modifier.padding(contentPadding), content = content)
        }
    }
}

@Composable
fun VcCardGroup(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    val c = VcTheme.colors
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = c.surface,
        contentColor = c.text,
        border = BorderStroke(1.dp, c.border),
    ) {
        Column(content = content)
    }
}

@Composable
fun VcDivider(modifier: Modifier = Modifier, inset: Dp = 16.dp) {
    HorizontalDivider(
        modifier = modifier.padding(horizontal = inset),
        thickness = 1.dp,
        color = VcTheme.colors.border,
    )
}

@Composable
fun VcTag(
    text: String,
    fg: Color,
    bg: Color,
    modifier: Modifier = Modifier,
    mono: Boolean = true,
) {
    Surface(modifier = modifier, shape = RoundedCornerShape(999.dp), color = bg, contentColor = fg) {
        Text(
            text = text,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
            style = MaterialTheme.typography.labelSmall.copy(
                fontFamily = if (mono) VcMono else VcSans,
                fontWeight = FontWeight.SemiBold,
            ),
            color = fg,
            maxLines = 1,
        )
    }
}

@Composable
fun VcTopBar(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    onBack: (() -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {},
) {
    VcTopBarSlot(modifier = modifier, onBack = onBack, actions = actions) {
        Column(Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                color = VcTheme.colors.text,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (subtitle != null) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = VcMono),
                    color = VcTheme.colors.textMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
fun VcTopBarSlot(
    modifier: Modifier = Modifier,
    onBack: (() -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {},
    content: @Composable RowScope.() -> Unit,
) {
    Row(
        modifier = modifier.fillMaxWidth().heightIn(min = 56.dp).padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (onBack != null) {
            VcIconButton(VcIcons.ArrowLeft, "Back", onBack, tint = VcTheme.colors.text)
        } else {
            Spacer(Modifier.width(12.dp))
        }
        content()
        actions()
        Spacer(Modifier.width(4.dp))
    }
}

@Composable
fun VcBrandMark(size: Dp = 32.dp, modifier: Modifier = Modifier) {
    val c = VcTheme.colors
    Box(
        modifier = modifier.size(size).clip(RoundedCornerShape(size * 0.28f)).background(c.accentSoft),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = "V",
            color = c.accent,
            style = MaterialTheme.typography.titleLarge.copy(
                fontWeight = FontWeight.ExtraBold,
                fontSize = (size.value * 0.56f).sp,
                lineHeight = (size.value * 0.66f).sp,
            ),
        )
        Box(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(size * 0.16f)
                .size(size * 0.15f)
                .clip(RoundedCornerShape(2.dp))
                .background(c.accent),
        )
    }
}

@Composable
fun VcTile(
    label: String,
    slot: Int,
    modifier: Modifier = Modifier,
    @DrawableRes icon: Int? = null,
    size: Dp = 40.dp,
    mono: Boolean = false,
) {
    val c = VcTheme.colors
    Box(
        modifier = modifier.size(size).clip(RoundedCornerShape(size * 0.3f)).background(c.tileBg(slot)),
        contentAlignment = Alignment.Center,
    ) {
        if (icon != null) {
            VcIcon(icon, null, Modifier.size(size * 0.5f), c.tileInk(slot))
        } else {
            Text(
                text = label.take(2).uppercase(Locale.ROOT),
                color = c.tileInk(slot),
                style = MaterialTheme.typography.labelLarge.copy(
                    fontFamily = if (mono) VcMono else VcSans,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = (size.value * 0.34f).sp,
                    lineHeight = (size.value * 0.42f).sp,
                ),
                maxLines = 1,
            )
        }
    }
}

@Composable
fun VcEmptyState(
    @DrawableRes icon: Int,
    title: String,
    body: String,
    modifier: Modifier = Modifier,
    cta: String? = null,
    onCta: (() -> Unit)? = null,
) {
    val c = VcTheme.colors
    Column(
        modifier = modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier.size(64.dp).clip(RoundedCornerShape(20.dp)).background(c.accentSoft),
            contentAlignment = Alignment.Center,
        ) {
            VcIcon(icon, null, Modifier.size(28.dp), c.accent)
        }
        Spacer(Modifier.height(16.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            color = c.text,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = body,
            style = MaterialTheme.typography.bodyMedium,
            color = c.textMuted,
            textAlign = TextAlign.Center,
            modifier = Modifier.widthIn(max = 330.dp),
        )
        if (cta != null && onCta != null) {
            Spacer(Modifier.height(20.dp))
            VcButton(text = cta, onClick = onCta)
        }
    }
}

enum class VcNoticeKind { INFO, WARNING, ERROR, SUCCESS }

@Composable
fun VcNotice(
    kind: VcNoticeKind,
    text: String,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
) {
    val c = VcTheme.colors
    val bg = when (kind) {
        VcNoticeKind.INFO -> c.accentSoft
        VcNoticeKind.WARNING -> c.warningSoft
        VcNoticeKind.ERROR -> c.dangerSoft
        VcNoticeKind.SUCCESS -> c.successSoft
    }
    val fg = when (kind) {
        VcNoticeKind.INFO -> c.onAccentSoft
        VcNoticeKind.WARNING -> c.warning
        VcNoticeKind.ERROR -> c.danger
        VcNoticeKind.SUCCESS -> c.success
    }
    val icon = when (kind) {
        VcNoticeKind.INFO -> VcIcons.Info
        VcNoticeKind.WARNING -> VcIcons.CircleAlert
        VcNoticeKind.ERROR -> VcIcons.CircleAlert
        VcNoticeKind.SUCCESS -> VcIcons.CircleCheck
    }
    Surface(modifier = modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp), color = bg, contentColor = fg) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            VcIcon(icon, null, Modifier.size(18.dp), fg)
            Spacer(Modifier.width(8.dp))
            Text(
                text = text,
                style = MaterialTheme.typography.bodyMedium,
                color = fg,
                modifier = Modifier.weight(1f),
            )
            if (actionLabel != null && onAction != null) {
                Spacer(Modifier.width(6.dp))
                Text(
                    text = actionLabel,
                    style = MaterialTheme.typography.labelMedium,
                    color = fg,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(onClick = onAction)
                        .padding(horizontal = 8.dp, vertical = 8.dp),
                )
            }
        }
    }
}

@Composable
fun VcSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    @DrawableRes icon: Int? = null,
    iconSlot: Int = 0,
    enabled: Boolean = true,
) {
    val c = VcTheme.colors
    Row(
        modifier = modifier
            .fillMaxWidth()
            .toggleable(
                value = checked,
                enabled = enabled,
                role = Role.Switch,
                onValueChange = onCheckedChange,
            )
            .padding(horizontal = 14.dp, vertical = 10.dp)
            .heightIn(min = 56.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            VcTile(label = "", slot = iconSlot, icon = icon, size = 36.dp)
            Spacer(Modifier.width(12.dp))
        }
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall, color = c.text)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = c.textMuted)
        }
        Spacer(Modifier.width(12.dp))
        Switch(
            checked = checked,
            onCheckedChange = null,
            enabled = enabled,
            colors = SwitchDefaults.colors(
                checkedThumbColor = c.onAccent,
                checkedTrackColor = c.accent,
                checkedBorderColor = c.accent,
                uncheckedThumbColor = c.textMuted,
                uncheckedTrackColor = c.surfaceRaised,
                uncheckedBorderColor = c.borderInput,
                disabledCheckedThumbColor = c.onAccent.copy(alpha = 0.5f),
                disabledCheckedTrackColor = c.accent.copy(alpha = 0.4f),
                disabledUncheckedThumbColor = c.textMuted.copy(alpha = 0.4f),
                disabledUncheckedTrackColor = c.surfaceRaised,
            ),
        )
    }
}

@Composable
fun VcSettingsRow(
    title: String,
    subtitle: String,
    @DrawableRes icon: Int,
    iconSlot: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    trailing: (@Composable () -> Unit)? = null,
) {
    val c = VcTheme.colors
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp)
            .heightIn(min = 56.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        VcTile(label = "", slot = iconSlot, icon = icon, size = 36.dp)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall, color = c.text)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = c.textMuted)
        }
        Spacer(Modifier.width(8.dp))
        if (trailing != null) trailing() else VcIcon(VcIcons.ChevronRight, null, Modifier.size(18.dp), c.textMuted)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VcSheet(
    onDismissRequest: () -> Unit,
    title: String? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val c = VcTheme.colors
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismissRequest,
        sheetState = sheetState,
        containerColor = c.surface,
        contentColor = c.text,
        tonalElevation = 0.dp,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
        dragHandle = {
            Box(
                modifier = Modifier
                    .padding(top = 12.dp, bottom = 4.dp)
                    .size(width = 40.dp, height = 4.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .background(c.border),
            )
        },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
                .padding(horizontal = 16.dp)
                .padding(bottom = 16.dp),
        ) {
            if (title != null) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge,
                    color = c.text,
                    modifier = Modifier.padding(bottom = 12.dp),
                )
            }
            content()
        }
    }
}

@Composable
fun VcAlertDialog(
    onDismissRequest: () -> Unit,
    title: String,
    body: String,
    confirmLabel: String,
    onConfirm: () -> Unit,
    dismissLabel: String? = null,
    onDismiss: (() -> Unit)? = null,
    danger: Boolean = false,
) {
    val c = VcTheme.colors
    AlertDialog(
        onDismissRequest = onDismissRequest,
        containerColor = c.surface,
        titleContentColor = c.text,
        textContentColor = c.textMuted,
        tonalElevation = 0.dp,
        shape = RoundedCornerShape(24.dp),
        title = { Text(title, style = MaterialTheme.typography.titleLarge) },
        text = { Text(body, style = MaterialTheme.typography.bodyMedium, color = c.textMuted) },
        confirmButton = {
            VcButton(
                text = confirmLabel,
                onClick = onConfirm,
                variant = if (danger) VcButtonVariant.DANGER else VcButtonVariant.PRIMARY,
                compact = true,
            )
        },
        dismissButton = if (dismissLabel != null) {
            {
                VcButton(
                    text = dismissLabel,
                    onClick = onDismiss ?: onDismissRequest,
                    variant = VcButtonVariant.GHOST,
                    compact = true,
                )
            }
        } else null,
    )
}

@Composable
fun ApprovalDialog(
    request: ApprovalRequest,
    onDecision: (ApprovalDecision) -> Unit,
) {
    val c = VcTheme.colors
    val isCommand = ToolNames.isCommand(request.toolName)
    val isWrite = ToolNames.isWrite(request.toolName)
    val alwaysLabel = when {
        isCommand -> "Always allow commands"
        isWrite -> "Always allow edits"
        else -> "Always allow"
    }
    val body = when {
        isCommand -> "Vcode Pro wants to run this shell command in the workspace folder."
        isWrite -> "Vcode Pro wants to change this file in the workspace. You can undo it from the chat."
        else -> "Vcode Pro wants to use this tool in the workspace."
    }
    AlertDialog(
        onDismissRequest = { onDecision(ApprovalDecision.DENY) },
        containerColor = c.surface,
        titleContentColor = c.text,
        textContentColor = c.textMuted,
        tonalElevation = 0.dp,
        shape = RoundedCornerShape(24.dp),
        title = { Text("Allow this step?", style = MaterialTheme.typography.titleLarge) },
        text = {
            Column {
                Text(body, style = MaterialTheme.typography.bodyMedium, color = c.textMuted)
                Spacer(Modifier.height(12.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    VcTile(label = "", slot = if (isCommand) 3 else 0, icon = VcIcons.forTool(request.toolName), size = 32.dp)
                    Spacer(Modifier.width(10.dp))
                    Text(request.title, style = MaterialTheme.typography.titleSmall, color = c.text)
                }
                Spacer(Modifier.height(8.dp))
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    color = c.surfaceRaised,
                    border = BorderStroke(1.dp, c.border),
                ) {
                    Text(
                        text = request.detail.ifBlank { "(no detail)" },
                        modifier = Modifier.padding(12.dp),
                        style = MaterialTheme.typography.bodySmall.copy(fontFamily = VcMono, fontSize = 12.sp, lineHeight = 18.sp),
                        color = c.text,
                    )
                }
                Spacer(Modifier.height(10.dp))
                Text(
                    text = "“$alwaysLabel” turns this off for later steps in Settings.",
                    style = MaterialTheme.typography.bodySmall,
                    color = c.textMuted,
                )
            }
        },
        confirmButton = {
            Column(Modifier.fillMaxWidth()) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    VcButton(
                        text = "Deny",
                        onClick = { onDecision(ApprovalDecision.DENY) },
                        variant = VcButtonVariant.GHOST,
                        modifier = Modifier.weight(1f),
                    )
                    VcButton(
                        text = "Allow once",
                        onClick = { onDecision(ApprovalDecision.ALLOW_ONCE) },
                        variant = VcButtonVariant.SECONDARY,
                        modifier = Modifier.weight(1f),
                    )
                }
                Spacer(Modifier.height(8.dp))
                VcButton(
                    text = alwaysLabel,
                    onClick = { onDecision(ApprovalDecision.ALLOW_ALWAYS) },
                    variant = VcButtonVariant.PRIMARY,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
    )
}

@Composable
fun VcScreenBackground(content: @Composable () -> Unit) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = VcTheme.colors.bg,
        contentColor = VcTheme.colors.text,
    ) {
        content()
    }
}

fun providerInitials(name: String): String {
    val cleaned = name.replace(Regex("\\([^)]*\\)"), " ").trim()
    val words = cleaned.split(Regex("\\s+")).filter { it.isNotBlank() }
    return when {
        words.isEmpty() -> "VC"
        words.size == 1 -> words[0].take(2).uppercase(Locale.ROOT)
        else -> (words[0].take(1) + words[1].take(1)).uppercase(Locale.ROOT)
    }
}

fun sessionInitial(title: String): String =
    title.trim().firstOrNull { it.isLetterOrDigit() }?.uppercaseChar()?.toString() ?: "V"

fun formatRelativeTime(timestamp: Long, now: Long = System.currentTimeMillis()): String {
    if (timestamp <= 0L) return ""
    val diff = (now - timestamp).coerceAtLeast(0L)
    val seconds = diff / 1000
    val minutes = seconds / 60
    val hours = minutes / 60
    val days = hours / 24
    return when {
        seconds < 60 -> "just now"
        minutes < 60 -> "${minutes}m ago"
        hours < 24 -> "${hours}h ago"
        days == 1L -> "yesterday"
        days < 7 -> "${days}d ago"
        else -> {
            val then = java.util.Calendar.getInstance().apply { timeInMillis = timestamp }
            val current = java.util.Calendar.getInstance().apply { timeInMillis = now }
            val pattern = if (then.get(java.util.Calendar.YEAR) == current.get(java.util.Calendar.YEAR)) "MMM d" else "MMM d, yyyy"
            SimpleDateFormat(pattern, Locale.getDefault()).format(Date(timestamp))
        }
    }
}

fun formatDate(timestamp: Long): String =
    SimpleDateFormat("MMM d, yyyy", Locale.getDefault()).format(Date(timestamp))
