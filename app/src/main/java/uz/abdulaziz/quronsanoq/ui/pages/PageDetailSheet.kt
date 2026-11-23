package uz.abdulaziz.quronsanoq.ui.pages

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import java.time.Instant
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.flow.Flow
import uz.abdulaziz.quronsanoq.R
import uz.abdulaziz.quronsanoq.data.DayMath
import uz.abdulaziz.quronsanoq.data.PageEntity
import uz.abdulaziz.quronsanoq.data.ReadingEntity
import uz.abdulaziz.quronsanoq.engine.DurationFormat
import uz.abdulaziz.quronsanoq.engine.QuranLayout
import uz.abdulaziz.quronsanoq.engine.SpeedStats
import uz.abdulaziz.quronsanoq.ui.components.ConfirmDialog
import uz.abdulaziz.quronsanoq.ui.components.NumberInputDialog
import uz.abdulaziz.quronsanoq.ui.components.StatTile
import uz.abdulaziz.quronsanoq.ui.theme.NumberTextStyle

private val READING_TIME_FORMAT: DateTimeFormatter = DateTimeFormatter.ofPattern("dd.MM HH:mm")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PageDetailSheet(
    page: PageEntity,
    target: Int,
    totalPages: Int,
    readingsFlow: Flow<List<ReadingEntity>>,
    onSetCount: (Int) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val readings by readingsFlow.collectAsStateWithLifecycle(initialValue = emptyList())
    var pendingCount by remember { mutableStateOf<Int?>(null) }
    var showManual by remember { mutableStateOf(false) }

    val summary = SpeedStats.summarize(readings.map { it.durationMillis })
    val juz = QuranLayout.juzForPage(page.pageNumber, totalPages)
    val zone = DayMath.zone()

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .navigationBarsPadding()
        ) {
            Text(
                text = stringResource(R.string.detail_title, page.pageNumber),
                style = MaterialTheme.typography.headlineSmall
            )
            Text(
                text = stringResource(R.string.detail_juz, juz),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(20.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.detail_count, page.readCount, target),
                        style = MaterialTheme.typography.displaySmall.merge(NumberTextStyle),
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = stringResource(R.string.detail_count_label),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                OutlinedButton(
                    onClick = { pendingCount = (page.readCount - 1).coerceAtLeast(0) },
                    enabled = page.readCount > 0
                ) { Text(stringResource(R.string.symbol_minus_one)) }
                Spacer(Modifier.width(8.dp))
                FilledTonalButton(onClick = { onSetCount(page.readCount + 1) }) {
                    Text(stringResource(R.string.symbol_plus_one))
                }
            }
            Spacer(Modifier.height(8.dp))
            OutlinedButton(onClick = { showManual = true }, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.detail_manual))
            }

            Spacer(Modifier.height(20.dp))
            HorizontalDivider()
            Spacer(Modifier.height(16.dp))
            Text(stringResource(R.string.detail_speed_title), style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(10.dp))
            if (summary == null) {
                Text(
                    text = stringResource(R.string.detail_speed_empty),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    StatTile(
                        label = stringResource(R.string.stat_average),
                        value = DurationFormat.clock(summary.averageMillis),
                        modifier = Modifier.weight(1f)
                    )
                    StatTile(
                        label = stringResource(R.string.stat_best),
                        value = DurationFormat.clock(summary.bestMillis),
                        modifier = Modifier.weight(1f),
                        accent = MaterialTheme.colorScheme.tertiary
                    )
                    StatTile(
                        label = stringResource(R.string.stat_readings),
                        value = summary.count.toString(),
                        modifier = Modifier.weight(1f),
                        accent = MaterialTheme.colorScheme.secondary
                    )
                }
                Spacer(Modifier.height(12.dp))
                Text(
                    text = stringResource(R.string.detail_recent),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                readings.take(8).forEach { r ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp)
                    ) {
                        Text(
                            text = Instant.ofEpochMilli(r.readAt).atZone(zone).format(READING_TIME_FORMAT),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = DurationFormat.clock(r.durationMillis),
                            style = MaterialTheme.typography.bodyMedium.merge(NumberTextStyle)
                        )
                    }
                }
            }
            Spacer(Modifier.height(24.dp))
        }
    }

    val pending = pendingCount
    if (pending != null) {
        ConfirmDialog(
            title = stringResource(R.string.confirm_title),
            message = stringResource(R.string.detail_confirm_change, page.pageNumber, page.readCount, pending),
            destructive = pending < page.readCount,
            onConfirm = {
                onSetCount(pending)
                pendingCount = null
            },
            onDismiss = { pendingCount = null }
        )
    }

    if (showManual) {
        NumberInputDialog(
            title = stringResource(R.string.detail_manual),
            label = stringResource(R.string.pages_value_label),
            initial = page.readCount,
            range = 0..100_000,
            onConfirm = {
                showManual = false
                pendingCount = it
            },
            onDismiss = { showManual = false }
        )
    }
}
