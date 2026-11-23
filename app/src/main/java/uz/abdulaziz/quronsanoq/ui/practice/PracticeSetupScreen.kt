package uz.abdulaziz.quronsanoq.ui.practice

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import uz.abdulaziz.quronsanoq.R
import uz.abdulaziz.quronsanoq.engine.PracticePlan
import uz.abdulaziz.quronsanoq.engine.QuranLayout
import uz.abdulaziz.quronsanoq.ui.components.SectionCard
import uz.abdulaziz.quronsanoq.ui.components.SectionTitle
import uz.abdulaziz.quronsanoq.ui.components.Stepper
import uz.abdulaziz.quronsanoq.ui.components.appContainer

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PracticeSetupScreen(
    initialStart: Int,
    onBack: () -> Unit,
    onStart: (start: Int, count: Int, reps: Int) -> Unit
) {
    val settings = appContainer().settings.current
    val total = settings.totalPages
    var startText by rememberSaveable { mutableStateOf(initialStart.coerceIn(1, total).toString()) }
    var count by rememberSaveable { mutableIntStateOf(settings.practicePageCount.coerceIn(1, MAX_PAGES)) }
    var reps by rememberSaveable { mutableIntStateOf(settings.practiceReps.coerceIn(1, MAX_REPS)) }

    val start = startText.toIntOrNull()
    val validStart = start != null && start in 1..total
    val plan = PracticePlan.create(start ?: 1, count, reps, total)
    val first = plan.pages.first()
    val last = plan.pages.last()

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.setup_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.action_back))
                    }
                }
            )
        }
    ) { inner ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(inner)
                .verticalScroll(rememberScrollState())
                .padding(16.dp)
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = stringResource(R.string.setup_intro),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            SectionCard {
                OutlinedTextField(
                    value = startText,
                    onValueChange = { startText = it.filter { c -> c.isDigit() }.take(4) },
                    label = { Text(stringResource(R.string.setup_start_page)) },
                    isError = !validStart,
                    supportingText = { Text(stringResource(R.string.input_range, 1, total)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                Stepper(
                    label = stringResource(R.string.setup_page_count),
                    value = count,
                    range = 1..MAX_PAGES,
                    onChange = { count = it }
                )
                Spacer(Modifier.height(4.dp))
                Stepper(
                    label = stringResource(R.string.setup_reps),
                    value = reps,
                    range = 1..MAX_REPS,
                    onChange = { reps = it }
                )
            }

            SectionCard(containerColor = MaterialTheme.colorScheme.secondaryContainer) {
                SectionTitle(stringResource(R.string.setup_plan_title))
                Spacer(Modifier.height(6.dp))
                Text(
                    text = stringResource(
                        R.string.setup_plan_pages,
                        first,
                        last,
                        QuranLayout.juzForPage(first, total),
                        QuranLayout.juzForPage(last, total)
                    ),
                    style = MaterialTheme.typography.bodyLarge
                )
                Text(
                    text = stringResource(R.string.setup_plan_total, plan.pages.size, plan.repsPerPage, plan.totalReadings),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSecondaryContainer
                )
            }

            Button(
                onClick = { if (validStart) onStart(first, plan.pages.size, plan.repsPerPage) },
                enabled = validStart,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp)
            ) {
                Icon(Icons.Filled.PlayArrow, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.setup_go), style = MaterialTheme.typography.titleMedium)
            }
        }
    }
}

private const val MAX_PAGES = 30
private const val MAX_REPS = 50
