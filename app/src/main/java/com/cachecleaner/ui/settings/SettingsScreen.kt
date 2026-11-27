package com.cachecleaner.ui.settings

import android.os.Build
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.cachecleaner.BuildConfig
import com.cachecleaner.R
import com.cachecleaner.data.AppSettings
import com.cachecleaner.data.ThemeMode
import com.cachecleaner.shizuku.ShizukuState
import com.cachecleaner.system.SystemScreens
import com.cachecleaner.ui.BrandMark
import com.cachecleaner.ui.PrefsViewModel
import com.cachecleaner.ui.ScreenTitle
import com.cachecleaner.ui.SectionLabel
import com.cachecleaner.ui.SettingsGroup
import com.cachecleaner.ui.SwitchRow
import com.cachecleaner.ui.ValueRow
import com.cachecleaner.ui.rememberAccessActions
import com.cachecleaner.ui.shizukuStateLabel

@Composable
fun SettingsScreen(settings: AppSettings, vm: PrefsViewModel) {
    val access by vm.access.collectAsStateWithLifecycle()
    val shizuku by vm.shizuku.collectAsStateWithLifecycle()
    val actions = rememberAccessActions()
    val context = LocalContext.current
    val allowed = stringResource(R.string.status_allowed)
    val notAllowed = stringResource(R.string.status_not_allowed)

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        ScreenTitle(stringResource(R.string.nav_settings))

        SectionLabel(R.string.settings_appearance)
        SettingsGroup {
            Column(Modifier.padding(horizontal = 20.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(stringResource(R.string.settings_theme), style = MaterialTheme.typography.bodyLarge)
                val labels = listOf(R.string.theme_system, R.string.theme_light, R.string.theme_dark)
                SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                    ThemeMode.entries.forEachIndexed { index, mode ->
                        SegmentedButton(
                            selected = settings.theme == mode,
                            onClick = { vm.setTheme(mode) },
                            shape = SegmentedButtonDefaults.itemShape(index, ThemeMode.entries.size),
                        ) { Text(stringResource(labels[index])) }
                    }
                }
            }
            if (Build.VERSION.SDK_INT >= 31) {
                SwitchRow(
                    title = stringResource(R.string.settings_dynamic),
                    description = stringResource(R.string.settings_dynamic_desc),
                    checked = settings.dynamicColor,
                    onCheckedChange = vm::setDynamicColor,
                )
            }
        }

        SectionLabel(R.string.settings_permissions)
        SettingsGroup {
            ValueRow(
                stringResource(R.string.perm_storage),
                if (access.storage) allowed else notAllowed,
                stringResource(R.string.perm_storage_desc),
                actions.requestStorage,
            )
            ValueRow(
                stringResource(R.string.perm_shizuku),
                stringResource(shizukuStateLabel(shizuku)),
                stringResource(R.string.perm_shizuku_desc),
            ) { actions.shizuku(shizuku) }
            // Only matters once Shizuku can clean; hidden before to keep the list short.
            if (shizuku == ShizukuState.Ready) {
                ValueRow(
                    stringResource(R.string.perm_usage),
                    if (access.usage) allowed else notAllowed,
                    stringResource(R.string.perm_usage_desc),
                    actions.openUsageAccess,
                )
            }
            ValueRow(
                stringResource(R.string.perm_notifications),
                if (access.notifications) allowed else notAllowed,
                stringResource(R.string.perm_notifications_desc),
                actions.requestNotifications,
            )
        }

        SectionLabel(R.string.settings_about)
        SettingsGroup {
            Row(
                Modifier.padding(horizontal = 20.dp, vertical = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                BrandMark(56.dp)
                Column {
                    Text(stringResource(R.string.app_name), style = MaterialTheme.typography.titleMedium)
                    Text(
                        "${stringResource(R.string.about_version)} ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            ValueRow(stringResource(R.string.about_shizuku_guide), "", stringResource(R.string.about_opens_browser)) {
                SystemScreens.shizukuGuide(context)
            }
            Text(
                stringResource(R.string.about_privacy),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp),
            )
        }
    }
}
