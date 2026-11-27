package com.cachecleaner.ui.schedule

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.text.format.DateFormat
import android.text.format.DateUtils
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.BasicAlertDialog
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.cachecleaner.R
import com.cachecleaner.container
import com.cachecleaner.data.AppSettings
import com.cachecleaner.schedule.Repeat
import com.cachecleaner.schedule.ScheduleConfig
import com.cachecleaner.schedule.ScheduleMode
import com.cachecleaner.system.SystemScreens
import com.cachecleaner.ui.InfoCard
import com.cachecleaner.ui.PrefsViewModel
import com.cachecleaner.ui.ScreenTitle
import com.cachecleaner.ui.SettingsGroup
import com.cachecleaner.ui.SwitchRow
import com.cachecleaner.ui.ValueRow
import com.cachecleaner.ui.formatDateTime
import com.cachecleaner.ui.rememberAccessActions
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.ZonedDateTime
import java.util.Calendar

private enum class Picker { DAILY_TIME, CUSTOM_DATE, CUSTOM_TIME }

@Composable
fun ScheduleScreen(settings: AppSettings, vm: PrefsViewModel, nextRun: Long?) {
    val cfg = settings.schedule
    val access by vm.access.collectAsStateWithLifecycle()
    val actions = rememberAccessActions()
    val context = LocalContext.current
    val zone = ZoneId.systemDefault()
    var picker by rememberSaveable { mutableStateOf<Picker?>(null) }
    // Asked once when a schedule is first turned on. No settings fallback here: a silent "no" is fine.
    val notificationPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        context.container.access.refresh()
    }

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        ScreenTitle(stringResource(R.string.nav_schedule), stringResource(R.string.schedule_subtitle))

        ModeSelector(cfg.mode) { mode ->
            vm.updateSchedule { old ->
                val customAt = if (mode == ScheduleMode.CUSTOM && old.customAt == 0L) {
                    ScheduleConfig.defaultCustomAt(Instant.now(), zone, old.dailyMinuteOfDay)
                } else {
                    old.customAt
                }
                old.copy(mode = mode, customAt = customAt)
            }
            if (cfg.mode == ScheduleMode.OFF && mode != ScheduleMode.OFF && settings.notifyOnScheduledClean &&
                Build.VERSION.SDK_INT >= 33 &&
                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
            ) {
                notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }

        when (cfg.mode) {
            ScheduleMode.OFF -> Text(
                stringResource(R.string.schedule_off_hint),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            ScheduleMode.DAILY -> SettingsGroup {
                ValueRow(stringResource(R.string.schedule_time), formatMinute(context, cfg.dailyMinuteOfDay)) {
                    picker = Picker.DAILY_TIME
                }
            }
            ScheduleMode.CUSTOM -> {
                val at = Instant.ofEpochMilli(cfg.customAt).atZone(zone)
                SettingsGroup {
                    ValueRow(stringResource(R.string.schedule_date), formatDate(context, cfg.customAt)) {
                        picker = Picker.CUSTOM_DATE
                    }
                    ValueRow(stringResource(R.string.schedule_time), formatMinute(context, at.hour * 60 + at.minute)) {
                        picker = Picker.CUSTOM_TIME
                    }
                    RepeatRow(cfg.repeat) { repeat -> vm.updateSchedule { it.copy(repeat = repeat) } }
                }
            }
        }

        if (cfg.mode != ScheduleMode.OFF) {
            val upcoming = cfg.nextRun(Instant.now(), zone)
            Text(
                when {
                    upcoming == null -> stringResource(R.string.schedule_in_past)
                    nextRun != null && nextRun <= System.currentTimeMillis() -> stringResource(R.string.next_clean_due)
                    else -> stringResource(R.string.next_clean, formatDateTime(context, nextRun ?: upcoming.toEpochMilli()))
                },
                style = MaterialTheme.typography.bodyLarge,
                color = if (upcoming == null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
            )

            SettingsGroup {
                SwitchRow(
                    title = stringResource(R.string.schedule_notify),
                    checked = settings.notifyOnScheduledClean,
                    onCheckedChange = { on ->
                        vm.setNotify(on)
                        if (on && !access.notifications) actions.requestNotifications()
                    },
                )
            }

            if (access.backgroundRestricted) {
                InfoCard(
                    title = stringResource(R.string.bg_restricted_title),
                    text = stringResource(R.string.bg_restricted_body),
                    warning = true,
                    actions = listOf(stringResource(R.string.open_app_settings) to { SystemScreens.appDetails(context) }),
                )
            }
            if (SystemScreens.isXiaomi) {
                InfoCard(
                    title = stringResource(R.string.xiaomi_title),
                    text = stringResource(R.string.xiaomi_body),
                    actions = listOf(
                        stringResource(R.string.xiaomi_autostart) to { SystemScreens.xiaomiAutostart(context) },
                        stringResource(R.string.xiaomi_battery) to { SystemScreens.xiaomiBattery(context) },
                    ),
                )
            }
            if (settings.notifyOnScheduledClean && !access.notifications) {
                InfoCard(
                    text = stringResource(R.string.notifications_off),
                    actions = listOf(stringResource(R.string.allow) to actions.requestNotifications),
                )
            }
            Text(
                stringResource(R.string.schedule_notes),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }

    when (picker) {
        Picker.DAILY_TIME -> TimeDialog(cfg.dailyMinuteOfDay, onDismiss = { picker = null }) { minute ->
            picker = null
            vm.updateSchedule { it.copy(dailyMinuteOfDay = minute) }
        }
        Picker.CUSTOM_TIME -> {
            val at = Instant.ofEpochMilli(cfg.customAt).atZone(zone)
            TimeDialog(at.hour * 60 + at.minute, onDismiss = { picker = null }) { minute ->
                picker = null
                vm.updateSchedule { old ->
                    val time = LocalTime.of(minute / 60, minute % 60)
                    old.copy(customAt = Instant.ofEpochMilli(old.customAt).atZone(zone).with(time).toInstant().toEpochMilli())
                }
            }
        }
        Picker.CUSTOM_DATE -> DateDialog(cfg.customAt, zone, onDismiss = { picker = null }) { date ->
            picker = null
            vm.updateSchedule { old ->
                val time = Instant.ofEpochMilli(old.customAt).atZone(zone).toLocalTime()
                old.copy(customAt = ZonedDateTime.of(date, time, zone).toInstant().toEpochMilli())
            }
        }
        null -> Unit
    }
}

@Composable
private fun ModeSelector(selected: ScheduleMode, onSelect: (ScheduleMode) -> Unit) {
    val labels = listOf(R.string.schedule_mode_off, R.string.schedule_mode_daily, R.string.schedule_mode_custom)
    SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
        ScheduleMode.entries.forEachIndexed { index, mode ->
            SegmentedButton(
                selected = mode == selected,
                onClick = { if (mode != selected) onSelect(mode) },
                shape = SegmentedButtonDefaults.itemShape(index, ScheduleMode.entries.size),
            ) { Text(stringResource(labels[index])) }
        }
    }
}

@Composable
private fun RepeatRow(repeat: Repeat, onSelect: (Repeat) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box(Modifier.fillMaxWidth()) {
        ValueRow(stringResource(R.string.schedule_repeat), stringResource(repeat.label)) { open = true }
        Box(Modifier.align(Alignment.TopEnd)) {
            DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
                Repeat.entries.forEach { option ->
                    DropdownMenuItem(
                        text = { Text(stringResource(option.label)) },
                        onClick = {
                            open = false
                            onSelect(option)
                        },
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TimeDialog(initialMinute: Int, onDismiss: () -> Unit, onConfirm: (Int) -> Unit) {
    val context = LocalContext.current
    val state = rememberTimePickerState(initialMinute / 60, initialMinute % 60, DateFormat.is24HourFormat(context))
    BasicAlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.wrapContentSize(),
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            shape = MaterialTheme.shapes.extraLarge,
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            modifier = Modifier.padding(16.dp),
        ) {
            Column(Modifier.padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    stringResource(R.string.schedule_pick_time),
                    style = MaterialTheme.typography.labelLarge,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 20.dp),
                )
                TimePicker(state)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) }
                    TextButton(onClick = { onConfirm(state.hour * 60 + state.minute) }) { Text(stringResource(R.string.ok)) }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DateDialog(currentMillis: Long, zone: ZoneId, onDismiss: () -> Unit, onConfirm: (LocalDate) -> Unit) {
    // The date picker works in UTC midnights; convert to and from the local date.
    val today = LocalDate.now(zone)
    val initial = Instant.ofEpochMilli(currentMillis).atZone(zone).toLocalDate()
        .atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
    val state = rememberDatePickerState(
        initialSelectedDateMillis = initial,
        selectableDates = object : SelectableDates {
            override fun isSelectableDate(utcTimeMillis: Long) =
                !Instant.ofEpochMilli(utcTimeMillis).atZone(ZoneOffset.UTC).toLocalDate().isBefore(today)

            override fun isSelectableYear(year: Int) = year >= today.year
        },
    )
    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(onClick = {
                state.selectedDateMillis?.let { onConfirm(Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate()) }
                    ?: onDismiss()
            }) { Text(stringResource(R.string.ok)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    ) { DatePicker(state) }
}

private fun formatMinute(context: Context, minuteOfDay: Int): String {
    val calendar = Calendar.getInstance().apply {
        set(Calendar.HOUR_OF_DAY, minuteOfDay / 60)
        set(Calendar.MINUTE, minuteOfDay % 60)
    }
    return DateFormat.getTimeFormat(context).format(calendar.time)
}

private fun formatDate(context: Context, millis: Long): String = DateUtils.formatDateTime(
    context, millis,
    DateUtils.FORMAT_SHOW_DATE or DateUtils.FORMAT_SHOW_WEEKDAY or DateUtils.FORMAT_SHOW_YEAR or DateUtils.FORMAT_ABBREV_MONTH,
)
