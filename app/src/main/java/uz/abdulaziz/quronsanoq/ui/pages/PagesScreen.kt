package uz.abdulaziz.quronsanoq.ui.pages

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import uz.abdulaziz.quronsanoq.R
import uz.abdulaziz.quronsanoq.data.PageEntity
import uz.abdulaziz.quronsanoq.ui.components.ConfirmDialog
import uz.abdulaziz.quronsanoq.ui.components.NumberInputDialog
import uz.abdulaziz.quronsanoq.ui.components.appViewModel
import uz.abdulaziz.quronsanoq.ui.components.progressColors
import uz.abdulaziz.quronsanoq.ui.theme.LocalProgressPalette
import uz.abdulaziz.quronsanoq.ui.theme.NumberTextStyle

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PagesScreen(contentPadding: PaddingValues, focusPage: Int?) {
    val vm = appViewModel { PagesViewModel(it) }
    val state by vm.state.collectAsStateWithLifecycle()

    var detailPage by rememberSaveable { mutableStateOf<Int?>(null) }
    var showRange by remember { mutableStateOf(false) }
    var showSetValue by remember { mutableStateOf(false) }
    var confirmIncrement by remember { mutableStateOf(false) }
    var pendingSetValue by remember { mutableStateOf<Int?>(null) }

    LaunchedEffect(focusPage) {
        if (focusPage != null && focusPage > 0) detailPage = focusPage
    }

    Scaffold(
        modifier = Modifier.padding(bottom = contentPadding.calculateBottomPadding()),
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            if (state.selectionMode) {
                TopAppBar(
                    title = { Text(stringResource(R.string.pages_selected, state.selected.size)) },
                    navigationIcon = {
                        IconButton(onClick = { vm.clearSelection() }) {
                            Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.action_cancel))
                        }
                    },
                    actions = {
                        IconButton(onClick = { vm.selectAllVisible() }) {
                            Icon(Icons.Filled.Check, contentDescription = stringResource(R.string.pages_select_all))
                        }
                        IconButton(onClick = { confirmIncrement = true }) {
                            Icon(Icons.Filled.Add, contentDescription = stringResource(R.string.pages_plus_one))
                        }
                        IconButton(onClick = { showSetValue = true }) {
                            Icon(Icons.Filled.Edit, contentDescription = stringResource(R.string.pages_set_value))
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.secondaryContainer
                    )
                )
            } else {
                TopAppBar(
                    title = { Text(stringResource(R.string.tab_pages)) },
                    actions = {
                        TextButton(onClick = { showRange = true }) {
                            Text(stringResource(R.string.pages_range_button))
                        }
                    }
                )
            }
        }
    ) { inner ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(inner)
        ) {
            OutlinedTextField(
                value = state.query,
                onValueChange = { vm.setQuery(it) },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                singleLine = true,
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                placeholder = { Text(stringResource(R.string.pages_search_hint)) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                shape = RoundedCornerShape(16.dp)
            )
            Spacer(Modifier.height(8.dp))
            JuzFilterRow(selected = state.juzFilter, onSelect = { vm.setJuzFilter(it) })
            Spacer(Modifier.height(4.dp))
            if (!state.selectionMode) {
                Text(
                    text = stringResource(R.string.pages_long_press_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
            }
            if (state.pages.isEmpty()) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(
                        text = stringResource(R.string.pages_empty),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = 64.dp),
                    contentPadding = PaddingValues(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    items(state.pages, key = { it.pageNumber }) { page ->
                        PageCell(
                            page = page,
                            target = state.target,
                            selected = page.pageNumber in state.selected,
                            onClick = {
                                if (state.selectionMode) vm.toggleSelect(page.pageNumber) else detailPage = page.pageNumber
                            },
                            onLongClick = { vm.toggleSelect(page.pageNumber) }
                        )
                    }
                }
            }
        }
    }

    val detail = detailPage
    if (detail != null) {
        val entity = state.pages.firstOrNull { it.pageNumber == detail }
            ?: PageEntity(pageNumber = detail, juz = 0, readCount = 0)
        PageDetailSheet(
            page = entity,
            target = state.target,
            totalPages = state.totalPages,
            readingsFlow = remember(detail) { vm.readingsFor(detail) },
            onSetCount = { vm.setCount(detail, it) },
            onDismiss = { detailPage = null }
        )
    }

    if (showRange) {
        RangeDialog(
            totalPages = state.totalPages,
            onConfirm = { from, to, value ->
                vm.setRange(from, to, value)
                showRange = false
            },
            onDismiss = { showRange = false }
        )
    }

    if (confirmIncrement) {
        ConfirmDialog(
            title = stringResource(R.string.confirm_title),
            message = stringResource(R.string.pages_confirm_plus, state.selected.size),
            onConfirm = {
                vm.incrementSelected()
                confirmIncrement = false
            },
            onDismiss = { confirmIncrement = false }
        )
    }

    if (showSetValue) {
        NumberInputDialog(
            title = stringResource(R.string.pages_set_value),
            label = stringResource(R.string.pages_value_label),
            initial = null,
            range = 0..100_000,
            onConfirm = {
                pendingSetValue = it
                showSetValue = false
            },
            onDismiss = { showSetValue = false }
        )
    }

    val pending = pendingSetValue
    if (pending != null) {
        ConfirmDialog(
            title = stringResource(R.string.confirm_title),
            message = stringResource(R.string.pages_confirm_set, state.selected.size, pending),
            destructive = true,
            onConfirm = {
                vm.setSelectedValue(pending)
                pendingSetValue = null
            },
            onDismiss = { pendingSetValue = null }
        )
    }
}

@Composable
private fun JuzFilterRow(selected: Int, onSelect: (Int) -> Unit) {
    val allLabel = stringResource(R.string.pages_filter_all)
    LazyRow(
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        items((0..30).toList(), key = { it }) { juz ->
            FilterChip(
                selected = selected == juz,
                onClick = { onSelect(juz) },
                label = { Text(if (juz == 0) allLabel else stringResource(R.string.juz_short, juz)) }
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun PageCell(
    page: PageEntity,
    target: Int,
    selected: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit
) {
    val palette = LocalProgressPalette.current
    val (bg, fg) = progressColors(page.readCount, target, palette)
    val shape = RoundedCornerShape(14.dp)
    Box(
        modifier = Modifier
            .aspectRatio(1f)
            .clip(shape)
            .background(bg)
            .then(
                if (selected) {
                    Modifier.border(BorderStroke(3.dp, MaterialTheme.colorScheme.primary), shape)
                } else {
                    Modifier
                }
            )
            .combinedClickable(onClick = onClick, onLongClick = onLongClick),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = page.pageNumber.toString(),
                style = MaterialTheme.typography.titleMedium.merge(NumberTextStyle),
                color = fg
            )
            Text(
                text = page.readCount.toString(),
                style = MaterialTheme.typography.labelSmall.merge(NumberTextStyle),
                color = fg.copy(alpha = 0.8f),
                textAlign = TextAlign.Center
            )
        }
        if (selected) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(4.dp)
                    .size(16.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(MaterialTheme.colorScheme.primary),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    Icons.Filled.Check,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.size(12.dp)
                )
            }
        }
    }
}

@Composable
private fun RangeDialog(totalPages: Int, onConfirm: (Int, Int, Int) -> Unit, onDismiss: () -> Unit) {
    var from by remember { mutableStateOf("") }
    var to by remember { mutableStateOf("") }
    var value by remember { mutableStateOf("") }
    var confirmStep by remember { mutableStateOf(false) }
    val f = from.toIntOrNull()
    val t = to.toIntOrNull()
    val v = value.toIntOrNull()
    val valid = f != null && t != null && v != null && f in 1..totalPages && t in 1..totalPages && v >= 0

    if (confirmStep && f != null && t != null && v != null) {
        val lo = minOf(f, t)
        val hi = maxOf(f, t)
        ConfirmDialog(
            title = stringResource(R.string.confirm_title),
            message = stringResource(R.string.range_confirm, lo, hi, hi - lo + 1, v),
            destructive = true,
            onConfirm = { onConfirm(lo, hi, v) },
            onDismiss = { confirmStep = false }
        )
        return
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.range_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = from,
                        onValueChange = { from = it.filter { c -> c.isDigit() }.take(4) },
                        label = { Text(stringResource(R.string.range_from)) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = to,
                        onValueChange = { to = it.filter { c -> c.isDigit() }.take(4) },
                        label = { Text(stringResource(R.string.range_to)) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f)
                    )
                }
                OutlinedTextField(
                    value = value,
                    onValueChange = { value = it.filter { c -> c.isDigit() }.take(6) },
                    label = { Text(stringResource(R.string.pages_value_label)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth()
                )
                Text(
                    text = stringResource(R.string.input_range, 1, totalPages),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        confirmButton = {
            TextButton(enabled = valid, onClick = { confirmStep = true }) {
                Text(stringResource(R.string.action_apply))
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } }
    )
}
