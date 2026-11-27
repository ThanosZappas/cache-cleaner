package com.cachecleaner.ui.home

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.cachecleaner.R
import com.cachecleaner.ui.BrandMark
import com.cachecleaner.ui.CleanUiState
import com.cachecleaner.ui.CleanViewModel
import com.cachecleaner.ui.Confirmation
import com.cachecleaner.ui.InfoCard
import com.cachecleaner.ui.Phase
import com.cachecleaner.ui.formatDateTime
import com.cachecleaner.ui.formatSize
import com.cachecleaner.ui.rememberAccessActions
import kotlin.math.roundToInt

@Composable
fun HomeScreen(vm: CleanViewModel, nextRun: Long?) {
    val state by vm.state.collectAsStateWithLifecycle()
    val actions = rememberAccessActions()

    Column(
        Modifier
            .fillMaxSize()
            .padding(horizontal = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        AppHeader()
        Spacer(Modifier.weight(1f))
        Headline(state)
        Spacer(Modifier.height(40.dp))
        CleanButton(state, onClick = vm::onCleanClick)
        Spacer(Modifier.weight(1f))
        if (!state.storageAccess) {
            InfoCard(
                title = stringResource(R.string.storage_card_title),
                text = stringResource(R.string.storage_card_body),
                actions = listOf(stringResource(R.string.allow_access) to actions.requestStorage),
            )
            Spacer(Modifier.height(16.dp))
        }
        NextRunLine(nextRun)
        Spacer(Modifier.height(16.dp))
    }

    state.confirmation?.let {
        ConfirmDialog(it, onConfirm = vm::confirmClean, onDismiss = vm::dismissConfirmation)
    }
}

@Composable
private fun AppHeader() {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(top = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        BrandMark(36.dp)
        Text(stringResource(R.string.app_name), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun Headline(state: CleanUiState) {
    val phase = state.phase
    val big: String
    val small: String
    var extra: String? = null
    when {
        phase is Phase.Done -> {
            big = formatSize(phase.result.freedBytes)
            small = stringResource(R.string.home_freed)
            extra = listOfNotNull(
                phase.result.foldersDeleted.takeIf { it > 0 }
                    ?.let { pluralStringResource(R.plurals.folders_removed, it, it) },
                phase.result.failed.takeIf { it > 0 }
                    ?.let { pluralStringResource(R.plurals.items_failed, it, it) },
            ).joinToString(" · ").ifEmpty { null }
        }
        phase is Phase.Cleaning -> {
            big = formatSize(state.reclaimableBytes)
            small = stringResource(R.string.home_cleaning)
        }
        state.scan == null -> {
            big = " "
            small = stringResource(R.string.home_scanning)
        }
        !state.canClean && !state.scanning -> {
            big = stringResource(R.string.home_all_clean)
            small = stringResource(R.string.home_nothing)
        }
        else -> {
            big = formatSize(state.reclaimableBytes)
            small = stringResource(if (state.scanning) R.string.home_scanning else R.string.home_can_be_cleaned)
            extra = state.emptyFolders.takeIf { it > 0 }
                ?.let { pluralStringResource(R.plurals.plus_empty_folders, it, it) }
        }
    }
    AnimatedContent(
        targetState = Triple(big, small, extra),
        transitionSpec = { fadeIn(tween(250)) togetherWith fadeOut(tween(150)) },
        label = "headline",
    ) { (b, s, e) ->
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(b, style = MaterialTheme.typography.displayMedium, fontWeight = FontWeight.SemiBold)
            Text(s, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            // Always reserve the line so the button doesn't jump.
            Text(
                e ?: " ",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun CleanButton(state: CleanUiState, onClick: () -> Unit) {
    val phase = state.phase
    val colors = MaterialTheme.colorScheme
    val progress by animateFloatAsState(
        targetValue = when (phase) {
            is Phase.Cleaning -> phase.progress
            is Phase.Done -> 1f
            Phase.Idle -> 0f
        },
        animationSpec = tween(durationMillis = 450, easing = FastOutSlowInEasing),
        label = "progress",
    )
    val scale by animateFloatAsState(
        targetValue = if (phase is Phase.Cleaning) 0.94f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
        label = "scale",
    )
    val enabled = state.canClean || phase is Phase.Done

    Box(Modifier.size(248.dp), contentAlignment = Alignment.Center) {
        // Soft halo between the ring and the button.
        Box(
            Modifier
                .size(232.dp)
                .background(if (enabled) colors.primary.copy(alpha = 0.12f) else colors.surfaceContainer, CircleShape),
        )
        val ring = Modifier.fillMaxSize()
        if (state.scanning && phase == Phase.Idle) {
            CircularProgressIndicator(
                modifier = ring, strokeWidth = 8.dp,
                trackColor = colors.surfaceContainerHighest, strokeCap = StrokeCap.Round,
            )
        } else {
            CircularProgressIndicator(
                progress = { progress }, modifier = ring, strokeWidth = 8.dp,
                trackColor = colors.surfaceContainerHighest, strokeCap = StrokeCap.Round, gapSize = 0.dp,
            )
        }
        Surface(
            onClick = onClick,
            enabled = enabled,
            shape = CircleShape,
            color = if (enabled) colors.primary else colors.surfaceContainerHigh,
            contentColor = if (enabled) colors.onPrimary else colors.onSurfaceVariant,
            shadowElevation = if (enabled) 6.dp else 0.dp,
            modifier = Modifier
                .size(184.dp)
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                },
        ) {
            Box(contentAlignment = Alignment.Center) {
                val key = when (phase) {
                    Phase.Idle -> 0
                    is Phase.Cleaning -> 1
                    is Phase.Done -> 2
                }
                AnimatedContent(
                    targetState = key,
                    transitionSpec = { (fadeIn() + scaleIn(initialScale = 0.8f)) togetherWith fadeOut() },
                    label = "button",
                ) { k ->
                    when (k) {
                        0 -> Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(painterResource(R.drawable.ic_broom), contentDescription = null, modifier = Modifier.size(44.dp))
                            Spacer(Modifier.height(4.dp))
                            Text(stringResource(R.string.clean), style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.SemiBold)
                        }
                        1 -> Text("${(progress * 100).roundToInt()}%", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.SemiBold)
                        else -> Icon(
                            painterResource(R.drawable.ic_check),
                            contentDescription = stringResource(R.string.done),
                            modifier = Modifier.size(64.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun NextRunLine(nextRun: Long?) {
    if (nextRun == null) return
    val context = LocalContext.current
    val text = if (nextRun <= System.currentTimeMillis()) {
        stringResource(R.string.next_clean_due)
    } else {
        stringResource(R.string.next_clean, formatDateTime(context, nextRun))
    }
    Surface(shape = CircleShape, color = MaterialTheme.colorScheme.surfaceContainerLow) {
        Row(
            Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                painterResource(R.drawable.ic_schedule),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp),
            )
            Text(
                text,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
private fun ConfirmDialog(confirmation: Confirmation, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.confirm_title)) },
        text = {
            Column(
                Modifier
                    .fillMaxWidth()
                    .heightIn(max = 320.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                val apks = confirmation.apkNames
                if (apks.isNotEmpty()) {
                    Text(pluralStringResource(R.plurals.confirm_apks, apks.size, apks.size))
                    apks.forEach {
                        Text(
                            "• $it",
                            style = MaterialTheme.typography.bodySmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                if (confirmation.emptyFolders > 0) {
                    Text(pluralStringResource(R.plurals.confirm_folders, confirmation.emptyFolders, confirmation.emptyFolders))
                }
                Text(
                    stringResource(R.string.confirm_note),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        confirmButton = { TextButton(onClick = onConfirm) { Text(stringResource(R.string.delete)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}
