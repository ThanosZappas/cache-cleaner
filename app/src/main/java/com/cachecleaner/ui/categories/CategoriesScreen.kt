package com.cachecleaner.ui.categories

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.cachecleaner.R
import com.cachecleaner.clean.Availability
import com.cachecleaner.clean.Category
import com.cachecleaner.clean.CategoryScan
import com.cachecleaner.ui.AccessActions
import com.cachecleaner.ui.Blocker
import com.cachecleaner.ui.CleanViewModel
import com.cachecleaner.ui.ScreenTitle
import com.cachecleaner.ui.appCacheBlocker
import com.cachecleaner.ui.formatSize
import com.cachecleaner.ui.rememberAccessActions

@Composable
fun CategoriesScreen(vm: CleanViewModel) {
    val state by vm.state.collectAsStateWithLifecycle()
    val actions = rememberAccessActions()

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            ScreenTitle(
                stringResource(R.string.nav_categories),
                stringResource(R.string.categories_selected, formatSize(state.reclaimableBytes)),
            )
        }
        items(Category.entries, key = { it.name }) { category ->
            CategoryRow(
                category = category,
                scan = state.scan?.get(category),
                enabled = category in state.enabled,
                onToggle = { vm.setEnabled(category, it) },
                actions = actions,
            )
        }
    }
}

@Composable
private fun CategoryRow(
    category: Category,
    scan: CategoryScan?,
    enabled: Boolean,
    onToggle: (Boolean) -> Unit,
    actions: AccessActions,
) {
    Surface(
        onClick = { onToggle(!enabled) },
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(Modifier.padding(20.dp), verticalAlignment = Alignment.Top) {
            val colors = MaterialTheme.colorScheme
            Box(
                Modifier
                    .size(44.dp)
                    .background(if (enabled) colors.primaryContainer else colors.surfaceContainerHighest, MaterialTheme.shapes.small),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    painterResource(category.icon),
                    contentDescription = null,
                    tint = if (enabled) colors.onPrimaryContainer else colors.onSurfaceVariant,
                    modifier = Modifier.size(22.dp),
                )
            }
            Spacer(Modifier.width(16.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(stringResource(category.title), style = MaterialTheme.typography.titleMedium)
                sizeLine(category, scan)?.let {
                    Text(it, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                }
                Text(
                    stringResource(category.description),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Status(scan?.availability, actions)
            }
            Spacer(Modifier.width(16.dp))
            Switch(checked = enabled, onCheckedChange = onToggle)
        }
    }
}

private val Category.icon: Int
    @DrawableRes get() = when (this) {
        Category.APP_CACHE -> R.drawable.ic_cat_apps
        Category.TEMP_FILES -> R.drawable.ic_cat_temp
        Category.THUMBNAILS -> R.drawable.ic_cat_image
        Category.EMPTY_FOLDERS -> R.drawable.ic_cat_folder
        Category.OLD_APKS -> R.drawable.ic_cat_apk
        Category.LOG_FILES -> R.drawable.ic_cat_log
    }

/** Only measured numbers; null when nothing could be measured. */
@Composable
private fun sizeLine(category: Category, scan: CategoryScan?): String? {
    if (scan == null) return stringResource(R.string.home_scanning)
    val size = formatSize(scan.bytes)
    return when {
        scan.availability == Availability.NeedsStorageAccess -> null
        category == Category.EMPTY_FOLDERS ->
            if (scan.count == 0) stringResource(R.string.nothing_found)
            else pluralStringResource(R.plurals.folder_count, scan.count, scan.count)
        category == Category.APP_CACHE ->
            if (scan.availability == Availability.Ready) stringResource(R.string.size_all_apps, size)
            else stringResource(R.string.size_this_app, size)
        scan.count == 0 -> stringResource(R.string.nothing_found)
        else -> stringResource(R.string.size_and_files, size, pluralStringResource(R.plurals.file_count, scan.count, scan.count))
    }
}

@Composable
private fun Status(availability: Availability?, actions: AccessActions) {
    val blocker = when (availability) {
        Availability.NeedsStorageAccess ->
            Blocker(R.string.storage_needed, R.string.storage_needed_body, R.string.allow) { it.requestStorage() }
        is Availability.OwnCacheOnly -> appCacheBlocker(availability.shizuku, availability.usageAccess)
        else -> null
    } ?: return
    Column(Modifier.padding(top = 4.dp)) {
        Text(
            stringResource(blocker.label),
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.tertiary,
        )
        Text(stringResource(blocker.body), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        TextButton(onClick = { blocker.run(actions) }, contentPadding = PaddingValues(horizontal = 0.dp)) {
            Text(stringResource(blocker.action))
        }
    }
}
