package com.cachecleaner.ui

import android.content.Context
import android.text.format.DateUtils
import android.text.format.Formatter
import androidx.annotation.StringRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import com.cachecleaner.ui.theme.Brand
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.cachecleaner.R
import com.cachecleaner.shizuku.ShizukuState

@Composable
fun ScreenTitle(title: String, subtitle: String? = null) {
    Column(Modifier.padding(top = 8.dp, bottom = 8.dp)) {
        Text(title, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.SemiBold)
        if (subtitle != null) {
            Text(subtitle, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** The launcher icon in a small rounded tile, so the app and its icon match. */
@Composable
fun BrandMark(size: Dp) {
    Box(
        Modifier
            .size(size)
            .clip(RoundedCornerShape(size * 0.3f))
            .background(Brand.Midnight),
        contentAlignment = Alignment.Center,
    ) {
        // The foreground fills only the middle of its 108dp canvas; scale it so the broom fills the tile.
        Image(painterResource(R.drawable.ic_launcher_foreground), null, Modifier.requiredSize(size * 1.5f))
    }
}

@Composable
fun SectionLabel(@StringRes text: Int) {
    Text(
        stringResource(text),
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(start = 4.dp, top = 8.dp),
    )
}

/** Rounded block that groups rows. */
@Composable
fun SettingsGroup(content: @Composable ColumnScope.() -> Unit) {
    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(vertical = 4.dp), content = content)
    }
}

@Composable
fun ValueRow(title: String, value: String, description: String? = null, onClick: (() -> Unit)? = null) {
    Row(
        Modifier
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = 20.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            if (description != null) {
                Text(description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Spacer(Modifier.width(16.dp))
        Text(value, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.primary)
    }
}

@Composable
fun SwitchRow(title: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit, description: String? = null) {
    Row(
        Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            if (description != null) {
                Text(description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Spacer(Modifier.width(16.dp))
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

/** A short explanation with optional buttons. [warning] tints it for "this will not work". */
@Composable
fun InfoCard(
    text: String,
    title: String? = null,
    warning: Boolean = false,
    actions: List<Pair<String, () -> Unit>> = emptyList(),
) {
    val colors = MaterialTheme.colorScheme
    Surface(
        shape = MaterialTheme.shapes.large,
        color = if (warning) colors.errorContainer else colors.secondaryContainer,
        contentColor = if (warning) colors.onErrorContainer else colors.onSecondaryContainer,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (title != null) Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            Text(text, style = MaterialTheme.typography.bodyMedium)
            if (actions.isNotEmpty()) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    // Inverted card colors, so the button stands out on any card tint.
                    val buttonColors = ButtonDefaults.buttonColors(
                        containerColor = LocalContentColor.current,
                        contentColor = if (warning) colors.errorContainer else colors.secondaryContainer,
                    )
                    actions.forEach { (label, onClick) -> Button(onClick = onClick, colors = buttonColors) { Text(label) } }
                }
            }
        }
    }
}

/** What stops the app-caches category from covering every app, and the fix. */
data class Blocker(
    @StringRes val label: Int,
    @StringRes val body: Int,
    @StringRes val action: Int,
    val run: (AccessActions) -> Unit,
)

fun appCacheBlocker(shizuku: ShizukuState, usageAccess: Boolean): Blocker? = when (shizuku) {
    ShizukuState.NotInstalled -> Blocker(R.string.shizuku_needed, R.string.shizuku_needed_body, R.string.shizuku_setup) { it.shizuku(shizuku) }
    ShizukuState.NotRunning -> Blocker(R.string.shizuku_not_running, R.string.shizuku_not_running_body, R.string.shizuku_open) { it.shizuku(shizuku) }
    ShizukuState.Outdated -> Blocker(R.string.shizuku_outdated, R.string.shizuku_outdated_body, R.string.shizuku_setup) { it.shizuku(shizuku) }
    ShizukuState.NeedsPermission -> Blocker(R.string.shizuku_permission, R.string.shizuku_permission_body, R.string.shizuku_authorize) { it.shizuku(shizuku) }
    ShizukuState.Denied -> Blocker(R.string.shizuku_denied, R.string.shizuku_denied_body, R.string.shizuku_open) { it.shizuku(shizuku) }
    ShizukuState.Ready -> if (usageAccess) null else Blocker(R.string.usage_needed, R.string.usage_needed_body, R.string.allow) { it.openUsageAccess() }
}

@StringRes
fun shizukuStateLabel(state: ShizukuState): Int = when (state) {
    ShizukuState.NotInstalled -> R.string.shizuku_state_not_installed
    ShizukuState.NotRunning -> R.string.shizuku_state_not_running
    ShizukuState.Outdated -> R.string.shizuku_state_outdated
    ShizukuState.NeedsPermission -> R.string.shizuku_state_needs_permission
    ShizukuState.Denied -> R.string.shizuku_state_denied
    ShizukuState.Ready -> R.string.shizuku_state_ready
}

@Composable
fun formatSize(bytes: Long): String = Formatter.formatShortFileSize(LocalContext.current, bytes)

fun formatDateTime(context: Context, millis: Long): String = DateUtils.formatDateTime(
    context, millis,
    DateUtils.FORMAT_SHOW_WEEKDAY or DateUtils.FORMAT_SHOW_DATE or DateUtils.FORMAT_SHOW_TIME or DateUtils.FORMAT_ABBREV_ALL,
)
