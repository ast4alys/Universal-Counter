package com.ast4alys.universalcounter.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ast4alys.universalcounter.Counter
import com.ast4alys.universalcounter.CounterUiState
import com.ast4alys.universalcounter.DaySummary
import com.ast4alys.universalcounter.HistoryMetric
import com.ast4alys.universalcounter.HistoryPeriod
import com.ast4alys.universalcounter.HistorySelection
import com.ast4alys.universalcounter.LedgerSnapshot
import com.ast4alys.universalcounter.MAX_COUNTER_NAME_LENGTH
import com.ast4alys.universalcounter.NotificationStatus
import com.ast4alys.universalcounter.TapEntry
import com.ast4alys.universalcounter.computeSpendingAxisScale
import com.ast4alys.universalcounter.computeUnitsAxisScale
import com.ast4alys.universalcounter.entriesLabel
import com.ast4alys.universalcounter.formatDaySummaryLine
import com.ast4alys.universalcounter.formatFullDayHeading
import com.ast4alys.universalcounter.formatFullDayWithYear
import com.ast4alys.universalcounter.formatPeriodTitle
import com.ast4alys.universalcounter.money
import com.ast4alys.universalcounter.parsePrice
import com.ast4alys.universalcounter.periodLength
import com.ast4alys.universalcounter.periodStart
import com.ast4alys.universalcounter.ui.theme.CounterTheme
import com.ast4alys.universalcounter.ui.theme.UniversalCounterTheme
import com.ast4alys.universalcounter.unitsLabel
import com.ast4alys.universalcounter.validateCounterName
import com.ast4alys.universalcounter.validateCounterPrice
import java.time.LocalDate

private val ContentHorizontalPadding = 20.dp
private val MaxContentWidth = 680.dp

@Composable
private fun EyebrowHeader(title: String, subtitle: String? = null) {
    val palette = CounterTheme.palette
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = "Universal Counter",
            style = MaterialTheme.typography.labelMedium,
            color = palette.supportingText,
        )
        Spacer(modifier = Modifier.height(14.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.headlineLarge,
            color = palette.bodyText,
        )
        if (subtitle != null) {
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelMedium,
                color = palette.supportingText,
            )
        }
    }
}

@Composable
fun TodayScreen(
    snapshot: LedgerSnapshot,
    onIncrement: (Long) -> Unit,
    onDecrement: (Long) -> Unit,
    onRequestRemove: (Counter) -> Unit,
    onOpenNewCounter: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = CounterTheme.palette
    LazyColumn(
        modifier = modifier
            .fillMaxWidth()
            .widthIn(max = MaxContentWidth),
        contentPadding = PaddingValues(
            start = ContentHorizontalPadding,
            end = ContentHorizontalPadding,
            top = 24.dp,
            bottom = 24.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            EyebrowHeader(
                title = "Today",
                subtitle = formatFullDayHeading(snapshot.today),
            )
            Spacer(modifier = Modifier.height(22.dp))
            HeroSummaryCard(
                topLabel = "Spent today",
                amountText = money(snapshot.todaySpent),
                bottomLabel = unitsLabel(snapshot.todayUnits),
                minHeight = 132.dp,
            )
        }

        item {
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = "Your counters",
                style = MaterialTheme.typography.titleLarge,
                color = palette.bodyText,
            )
            Spacer(modifier = Modifier.height(4.dp))
        }

        if (snapshot.counters.isEmpty()) {
            item {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = palette.surface,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = "Add your first counter. Try Tea at BDT 10.00 per cup.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.supportingText,
                        modifier = Modifier.padding(18.dp),
                    )
                }
            }
        } else {
            items(snapshot.counters, key = { it.id }) { counter ->
                CounterCard(
                    counter = counter,
                    onIncrement = { onIncrement(counter.id) },
                    onDecrement = { onDecrement(counter.id) },
                    onRemove = { onRequestRemove(counter) },
                )
            }
        }

        item {
            Spacer(modifier = Modifier.height(8.dp))
            PrimaryActionButton(
                text = "+   Add counter",
                onClick = onOpenNewCounter,
            )
        }
    }
}

@Composable
fun CounterCard(
    counter: Counter,
    onIncrement: () -> Unit,
    onDecrement: () -> Unit,
    onRemove: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = CounterTheme.palette
    var menuExpanded by remember { mutableStateOf(false) }
    val minusEnabled = counter.units > 0L

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 104.dp),
        shape = RoundedCornerShape(20.dp),
        color = palette.surface,
        contentColor = palette.bodyText,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 6.dp, top = 6.dp, bottom = 10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = counter.name,
                    style = MaterialTheme.typography.titleMedium,
                    color = palette.bodyText,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Box {
                    IconButton(
                        onClick = { menuExpanded = true },
                        modifier = Modifier
                            .size(48.dp)
                            .semantics { contentDescription = "More options for ${counter.name}" },
                    ) {
                        Icon(
                            imageVector = AppIcons.MoreVert,
                            contentDescription = null,
                            tint = palette.supportingText,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                    DropdownMenu(
                        expanded = menuExpanded,
                        onDismissRequest = { menuExpanded = false },
                        containerColor = palette.surface,
                    ) {
                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = "Remove counter",
                                    color = palette.destructive,
                                    style = MaterialTheme.typography.labelLarge,
                                )
                            },
                            onClick = {
                                menuExpanded = false
                                onRemove()
                            },
                        )
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(end = 10.dp),
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "${money(counter.price)} each",
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.supportingText,
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = money(counter.spent),
                        style = MaterialTheme.typography.bodyLarge,
                        color = palette.bodyText,
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    // Minus button: visually & semantically disabled at 0
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(
                                if (minusEnabled) palette.track else palette.track.copy(alpha = 0.65f),
                            )
                            .clickable(enabled = minusEnabled, onClick = onDecrement)
                            .semantics {
                                role = Role.Button
                                contentDescription = "Remove one ${counter.name}"
                                if (!minusEnabled) {
                                    stateDescription = "Disabled at zero"
                                }
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = AppIcons.Minus,
                            contentDescription = null,
                            tint = if (minusEnabled) palette.bodyText else palette.supportingText.copy(alpha = 0.6f),
                            modifier = Modifier.size(16.dp),
                        )
                    }

                    Text(
                        text = counter.units.toString(),
                        style = MaterialTheme.typography.bodyLarge,
                        color = palette.bodyText,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .widthIn(min = 42.dp)
                            .padding(horizontal = 4.dp)
                            .semantics { contentDescription = unitsLabel(counter.units) },
                    )

                    // Plus button
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(palette.action)
                            .clickable(onClick = onIncrement)
                            .semantics {
                                role = Role.Button
                                contentDescription = "Add one ${counter.name}"
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = AppIcons.Plus,
                            contentDescription = null,
                            tint = palette.onAction,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun NewCounterScreen(
    isSubmitting: Boolean,
    storageError: String?,
    onClearError: () -> Unit,
    onSubmit: (String, Long) -> Unit,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = CounterTheme.palette
    var name by rememberSaveable { mutableStateOf("") }
    var price by rememberSaveable { mutableStateOf("") }
    var nameTouched by rememberSaveable { mutableStateOf(false) }
    var priceTouched by rememberSaveable { mutableStateOf(false) }
    var submitAttempted by rememberSaveable { mutableStateOf(false) }

    val nameError = if (nameTouched || submitAttempted) validateCounterName(name) else null
    val priceError = if (priceTouched || submitAttempted) validateCounterPrice(price) else null
    val parsedPrice = parsePrice(price)
    val isValid = validateCounterName(name) == null && parsedPrice != null

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedContainerColor = palette.background,
        unfocusedContainerColor = palette.background,
        disabledContainerColor = palette.background,
        focusedBorderColor = palette.action,
        unfocusedBorderColor = Color.Transparent,
        errorBorderColor = palette.destructive,
        focusedTextColor = palette.bodyText,
        unfocusedTextColor = palette.bodyText,
        cursorColor = palette.action,
        errorCursorColor = palette.destructive,
        focusedPrefixColor = palette.supportingText,
        unfocusedPrefixColor = palette.supportingText,
        errorSupportingTextColor = palette.destructive,
    )

    Column(
        modifier = modifier
            .fillMaxSize()
            .widthIn(max = MaxContentWidth)
            .navigationBarsPadding()
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = ContentHorizontalPadding, vertical = 24.dp),
    ) {
        EyebrowHeader(
            title = "New counter",
            subtitle = "One tap records one unit.",
        )

        Spacer(modifier = Modifier.height(26.dp))

        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            color = palette.surface,
            contentColor = palette.bodyText,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 20.dp),
            ) {
                Text(
                    text = "Counter name",
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.supportingText,
                )
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = name,
                    onValueChange = {
                        name = it.take(MAX_COUNTER_NAME_LENGTH)
                        onClearError()
                    },
                    singleLine = true,
                    isError = nameError != null,
                    supportingText = nameError?.let { err -> { Text(err) } },
                    placeholder = { Text("e.g. Tea", color = palette.supportingText.copy(alpha = 0.6f)) },
                    shape = RoundedCornerShape(14.dp),
                    colors = fieldColors,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 56.dp)
                        .onFocusChanged { if (it.isFocused) nameTouched = true },
                )

                Spacer(modifier = Modifier.height(18.dp))

                Text(
                    text = "Unit price",
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.supportingText,
                )
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = price,
                    onValueChange = {
                        price = it
                        onClearError()
                    },
                    singleLine = true,
                    isError = priceError != null,
                    supportingText = priceError?.let { err -> { Text(err) } },
                    prefix = {
                        Text(
                            text = "BDT   ",
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.supportingText,
                        )
                    },
                    placeholder = { Text("0.00", color = palette.supportingText.copy(alpha = 0.6f)) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    shape = RoundedCornerShape(14.dp),
                    colors = fieldColors,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 56.dp)
                        .onFocusChanged { if (it.isFocused) priceTouched = true },
                )

                Spacer(modifier = Modifier.height(22.dp))

                Text(
                    text = "Per unit",
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.supportingText,
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = parsedPrice?.let { money(it) } ?: "BDT —",
                    style = MaterialTheme.typography.titleLarge,
                    color = palette.bodyText,
                )
            }
        }

        if (storageError != null) {
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = storageError,
                style = MaterialTheme.typography.bodyMedium,
                color = palette.destructive,
                modifier = Modifier.padding(horizontal = 4.dp),
            )
        }

        Spacer(modifier = Modifier.height(24.dp))

        PrimaryActionButton(
            text = if (isSubmitting) "Saving…" else "Add counter",
            enabled = isValid && !isSubmitting,
            onClick = {
                submitAttempted = true
                if (parsedPrice != null && validateCounterName(name) == null) {
                    onSubmit(name.trim(), parsedPrice)
                }
            },
        )

        Spacer(modifier = Modifier.height(10.dp))

        TextButton(
            onClick = onCancel,
            enabled = !isSubmitting,
            modifier = Modifier
                .align(Alignment.CenterHorizontally)
                .heightIn(min = 48.dp),
        ) {
            Text(
                text = "Cancel",
                style = MaterialTheme.typography.labelLarge,
                color = palette.supportingText,
            )
        }
    }
}

@Composable
fun HistoryScreen(
    state: CounterUiState,
    onSetPeriod: (HistoryPeriod) -> Unit,
    onShiftPeriod: (Long) -> Unit,
    onSetMetric: (HistoryMetric) -> Unit,
    onSelectDay: (LocalDate) -> Unit,
    onOpenDayEntries: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = CounterTheme.palette
    val selection = state.selection
    val days = state.snapshot.days
    val totalUnits = days.sumOf { it.units }
    val totalSpent = days.sumOf { it.spent }
    val selectedSummary = days.firstOrNull { it.date == selection.selectedDay }
        ?: DaySummary(selection.selectedDay, 0L, 0L)
    val isFutureSelected = selectedSummary.date.isAfter(state.snapshot.today)

    LazyColumn(
        modifier = modifier
            .fillMaxWidth()
            .widthIn(max = MaxContentWidth),
        contentPadding = PaddingValues(
            start = ContentHorizontalPadding,
            end = ContentHorizontalPadding,
            top = 24.dp,
            bottom = 24.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            EyebrowHeader(title = "History")
            Spacer(modifier = Modifier.height(22.dp))

            // Week / Month segmented control
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp),
                shape = RoundedCornerShape(20.dp),
                color = palette.surface,
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    listOf(
                        HistoryPeriod.WEEK to "Week",
                        HistoryPeriod.MONTH to "Month",
                    ).forEach { (period, label) ->
                        val active = selection.period == period
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxSize()
                                .clip(RoundedCornerShape(14.dp))
                                .background(if (active) palette.action else Color.Transparent)
                                .clickable { onSetPeriod(period) }
                                .semantics {
                                    role = Role.Tab
                                    selected = active
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelLarge,
                                color = if (active) palette.onAction else palette.supportingText,
                                maxLines = 1,
                            )
                        }
                    }
                }
            }
        }

        // Date range switcher
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(
                    onClick = { onShiftPeriod(-1) },
                    modifier = Modifier
                        .size(48.dp)
                        .semantics { contentDescription = "Previous ${selection.period.name.lowercase()}" },
                ) {
                    Icon(
                        imageVector = AppIcons.ChevronLeft,
                        contentDescription = null,
                        tint = palette.bodyText,
                    )
                }
                Text(
                    text = state.periodTitle,
                    style = MaterialTheme.typography.bodyLarge,
                    color = palette.bodyText,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                val canGoForward = selection.offset < 0L
                IconButton(
                    onClick = { onShiftPeriod(1) },
                    enabled = canGoForward,
                    modifier = Modifier
                        .size(48.dp)
                        .semantics { contentDescription = "Next ${selection.period.name.lowercase()}" },
                ) {
                    Icon(
                        imageVector = AppIcons.ChevronRight,
                        contentDescription = null,
                        tint = if (canGoForward) palette.bodyText else palette.supportingText.copy(alpha = 0.5f),
                    )
                }
            }
        }

        // Main activity chart card
        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                color = palette.surface,
                contentColor = palette.bodyText,
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 16.dp),
                ) {
                    Text(
                        text = if (selection.period == HistoryPeriod.WEEK) "Weekly activity" else "Monthly activity",
                        style = MaterialTheme.typography.titleSmall,
                        color = palette.bodyText,
                    )
                    Spacer(modifier = Modifier.height(12.dp))

                    // Metric chips
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(
                            HistoryMetric.UNITS to "Units",
                            HistoryMetric.SPENDING to "Spending",
                        ).forEach { (metric, label) ->
                            val active = selection.metric == metric
                            Box(
                                modifier = Modifier
                                    .heightIn(min = 36.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(if (active) palette.track else Color.Transparent)
                                    .clickable { onSetMetric(metric) }
                                    .semantics {
                                        role = Role.Tab
                                        selected = active
                                    }
                                    .padding(horizontal = 18.dp, vertical = 8.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = palette.bodyText,
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    Text(
                        text = if (selection.metric == HistoryMetric.UNITS) {
                            unitsLabel(totalUnits)
                        } else {
                            money(totalSpent)
                        },
                        style = MaterialTheme.typography.displaySmall,
                        color = palette.bodyText,
                    )

                    Spacer(modifier = Modifier.height(18.dp))

                    ActivityBarChart(
                        days = days,
                        period = selection.period,
                        metric = selection.metric,
                        axisScale = state.axisScale,
                        today = state.snapshot.today,
                        selectedDay = selection.selectedDay,
                        onSelectDay = onSelectDay,
                    )

                    if (totalUnits == 0L) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "No activity recorded in this period.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.supportingText,
                        )
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    Text(
                        text = formatDaySummaryLine(selectedSummary, state.snapshot.today),
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                        color = palette.bodyText,
                    )
                }
            }
        }

        // Selected day card -> opens Day entries
        item {
            Spacer(modifier = Modifier.height(2.dp))
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 90.dp)
                    .clickable(enabled = !isFutureSelected, onClick = onOpenDayEntries)
                    .semantics {
                        role = Role.Button
                        contentDescription = "${formatFullDayHeading(selectedSummary.date)}. " +
                            if (isFutureSelected) "Upcoming date." else "View ${entriesLabel(selectedSummary.units)}."
                    },
                shape = RoundedCornerShape(20.dp),
                color = palette.surface,
                contentColor = palette.bodyText,
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 18.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = formatFullDayHeading(selectedSummary.date),
                            style = MaterialTheme.typography.titleSmall,
                            color = palette.bodyText,
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = when {
                                isFutureSelected -> "Upcoming"
                                selectedSummary.units == 0L -> "No entries"
                                else -> "View ${entriesLabel(selectedSummary.units)}"
                            },
                            style = MaterialTheme.typography.labelLarge,
                            color = if (isFutureSelected || selectedSummary.units == 0L) {
                                palette.supportingText
                            } else {
                                palette.action
                            },
                        )
                    }
                    if (!isFutureSelected) {
                        Icon(
                            imageVector = AppIcons.ChevronRight,
                            contentDescription = null,
                            tint = palette.supportingText,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun DayEntriesScreen(
    date: LocalDate,
    entries: List<TapEntry>,
    onBack: () -> Unit,
    onRequestDelete: (TapEntry) -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = CounterTheme.palette
    val totalSpent = entries.sumOf { it.cost }

    LazyColumn(
        modifier = modifier
            .fillMaxWidth()
            .widthIn(max = MaxContentWidth),
        contentPadding = PaddingValues(
            start = ContentHorizontalPadding,
            end = ContentHorizontalPadding,
            top = 24.dp,
            bottom = 24.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Text(
                text = "Universal Counter",
                style = MaterialTheme.typography.labelMedium,
                color = palette.supportingText,
            )
            Spacer(modifier = Modifier.height(10.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth(),
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier
                        .offset(x = (-12).dp)
                        .size(48.dp)
                        .semantics { contentDescription = "Back to History" },
                ) {
                    Icon(
                        imageVector = AppIcons.ChevronLeft,
                        contentDescription = null,
                        tint = palette.bodyText,
                    )
                }
                Text(
                    text = "Day entries",
                    style = MaterialTheme.typography.headlineLarge,
                    color = palette.bodyText,
                    modifier = Modifier.offset(x = (-8).dp),
                )
            }
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = formatFullDayWithYear(date),
                style = MaterialTheme.typography.labelMedium,
                color = palette.supportingText,
            )
            Spacer(modifier = Modifier.height(20.dp))
            HeroSummaryCard(
                topLabel = entriesLabel(entries.size.toLong()),
                amountText = money(totalSpent),
                minHeight = 104.dp,
            )
            Spacer(modifier = Modifier.height(8.dp))
        }

        if (entries.isEmpty()) {
            item {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = palette.surface,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = "No entries recorded on this date.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.supportingText,
                        modifier = Modifier.padding(18.dp),
                    )
                }
            }
        } else {
            items(entries, key = { it.id }) { entry ->
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 76.dp),
                    shape = RoundedCornerShape(20.dp),
                    color = palette.surface,
                    contentColor = palette.bodyText,
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 16.dp, end = 8.dp, top = 14.dp, bottom = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (entry.counterArchived) {
                                    "${entry.counterName} (removed)"
                                } else {
                                    entry.counterName
                                },
                                style = MaterialTheme.typography.titleSmall,
                                color = palette.bodyText,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "1 unit  ·  ${money(entry.cost)}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = palette.supportingText,
                            )
                        }
                        TextButton(
                            onClick = { onRequestDelete(entry) },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .semantics {
                                    contentDescription = "Delete ${entry.counterName} entry, ${money(entry.cost)}"
                                },
                        ) {
                            Text(
                                text = "Delete",
                                style = MaterialTheme.typography.labelLarge,
                                color = palette.destructive,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun SettingsScreen(
    notificationStatus: NotificationStatus,
    notificationPreferenceOn: Boolean,
    onToggleNotifications: (Boolean) -> Unit,
    onOpenAppSettings: () -> Unit,
    onOpenChannelSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = CounterTheme.palette
    val statusText = when (notificationStatus) {
        NotificationStatus.ENABLED -> "Enabled"
        NotificationStatus.OFF -> "Off"
        NotificationStatus.PERMISSION_REQUIRED -> "Notification permission required"
        NotificationStatus.APP_BLOCKED -> "Blocked in system notification settings"
        NotificationStatus.CHANNEL_BLOCKED -> "Counter buttons channel is turned off"
    }
    val statusColor = when (notificationStatus) {
        NotificationStatus.ENABLED -> palette.action
        NotificationStatus.OFF -> palette.supportingText
        NotificationStatus.PERMISSION_REQUIRED,
        NotificationStatus.APP_BLOCKED,
        NotificationStatus.CHANNEL_BLOCKED,
        -> palette.destructive
    }

    LazyColumn(
        modifier = modifier
            .fillMaxWidth()
            .widthIn(max = MaxContentWidth),
        contentPadding = PaddingValues(
            start = ContentHorizontalPadding,
            end = ContentHorizontalPadding,
            top = 24.dp,
            bottom = 24.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            EyebrowHeader(title = "Settings")
            Spacer(modifier = Modifier.height(26.dp))
            Text(
                text = "Quick controls",
                style = MaterialTheme.typography.labelMedium,
                color = palette.supportingText,
            )
            Spacer(modifier = Modifier.height(4.dp))
        }

        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                color = palette.surface,
                contentColor = palette.bodyText,
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 18.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "Notification controls",
                            style = MaterialTheme.typography.titleSmall,
                            color = palette.bodyText,
                            modifier = Modifier.weight(1f),
                        )
                        Switch(
                            checked = notificationPreferenceOn,
                            onCheckedChange = onToggleNotifications,
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = palette.onAction,
                                checkedTrackColor = palette.action,
                                uncheckedThumbColor = palette.supportingText,
                                uncheckedTrackColor = palette.track,
                                uncheckedBorderColor = Color.Transparent,
                            ),
                            modifier = Modifier.semantics {
                                contentDescription = "Notification controls"
                            },
                        )
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Add a unit from the notification panel.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.supportingText,
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                    Text(
                        text = statusText,
                        style = MaterialTheme.typography.labelLarge,
                        color = statusColor,
                    )
                    when (notificationStatus) {
                        NotificationStatus.PERMISSION_REQUIRED,
                        NotificationStatus.APP_BLOCKED,
                        -> {
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = "Allow notifications in Android settings so quick buttons can appear. App and widget counters still work while notifications are off.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = palette.supportingText,
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            TextButton(
                                onClick = onOpenAppSettings,
                                contentPadding = PaddingValues(0.dp),
                                modifier = Modifier.heightIn(min = 48.dp),
                            ) {
                                Text(
                                    text = "Open notification settings",
                                    color = palette.action,
                                    style = MaterialTheme.typography.labelLarge,
                                )
                            }
                        }

                        NotificationStatus.CHANNEL_BLOCKED -> {
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = "The \"Counter buttons\" notification channel is disabled in system settings.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = palette.supportingText,
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            TextButton(
                                onClick = onOpenChannelSettings,
                                contentPadding = PaddingValues(0.dp),
                                modifier = Modifier.heightIn(min = 48.dp),
                            ) {
                                Text(
                                    text = "Open channel settings",
                                    color = palette.action,
                                    style = MaterialTheme.typography.labelLarge,
                                )
                            }
                        }

                        NotificationStatus.OFF,
                        NotificationStatus.ENABLED,
                        -> Unit
                    }
                }
            }
        }
    }
}

// --- Previews (frozen Friday 25 Dec 2026 fixture for visual checks ONLY; never seeded in DB) ---

private fun previewSnapshot(period: HistoryPeriod): LedgerSnapshot {
    val friday = LocalDate.of(2026, 12, 25)
    val start = periodStart(friday, period, 0L)
    val length = periodLength(start, period)
    val activity = mapOf(
        LocalDate.of(2026, 12, 21) to (2L to 2_000L), // Tea x2
        LocalDate.of(2026, 12, 22) to (5L to 7_000L), // Tea x3 + Water x2
        LocalDate.of(2026, 12, 23) to (1L to 1_000L), // Tea x1
        LocalDate.of(2026, 12, 24) to (4L to 5_000L), // Tea x3 + Water x1
        friday to (3L to 3_000L),                     // Tea x3
    )
    val days = List(length) { idx ->
        val date = start.plusDays(idx.toLong())
        val pair = activity[date] ?: (0L to 0L)
        DaySummary(date, pair.first, pair.second)
    }
    return LedgerSnapshot(
        today = friday,
        counters = listOf(
            Counter(1, "Tea", 1_000L, 3, 3_000L),
            Counter(2, "Water", 2_000L, 0, 0L),
        ),
        todayUnits = 3,
        todaySpent = 3_000L,
        days = days,
        selectedDay = friday,
        selectedDayEntries = listOf(
            TapEntry(3, 1, "Tea", friday, 1_000L, false),
            TapEntry(2, 1, "Tea", friday, 1_000L, false),
            TapEntry(1, 1, "Tea", friday, 1_000L, false),
        ),
    )
}

private fun previewState(period: HistoryPeriod, metric: HistoryMetric): CounterUiState {
    val snapshot = previewSnapshot(period)
    val start = snapshot.days.first().date
    val scale = if (metric == HistoryMetric.UNITS) {
        computeUnitsAxisScale(snapshot.days)
    } else {
        computeSpendingAxisScale(snapshot.days)
    }
    return CounterUiState(
        selection = HistorySelection(period = period, offset = 0L, metric = metric, selectedDay = snapshot.today),
        periodStart = start,
        periodTitle = formatPeriodTitle(start, period),
        snapshot = snapshot,
        axisScale = scale,
        notificationsEnabled = true,
        isAddingCounter = false,
        addCounterError = null,
        isDeletingTapId = null,
        isArchivingCounterId = null,
    )
}

@Preview(name = "Today (Dark)", widthDp = 390, heightDp = 844)
@Composable
fun TodayDarkPreview() {
    UniversalCounterTheme(darkTheme = true) {
        Column(Modifier.fillMaxSize().background(CounterTheme.palette.background)) {
            TodayScreen(previewSnapshot(HistoryPeriod.WEEK), {}, {}, {}, {}, Modifier.weight(1f))
            CounterBottomBar(BottomTab.TODAY, {})
        }
    }
}

@Preview(name = "Today (Light)", widthDp = 390, heightDp = 844)
@Composable
fun TodayLightPreview() {
    UniversalCounterTheme(darkTheme = false) {
        Column(Modifier.fillMaxSize().background(CounterTheme.palette.background)) {
            TodayScreen(previewSnapshot(HistoryPeriod.WEEK), {}, {}, {}, {}, Modifier.weight(1f))
            CounterBottomBar(BottomTab.TODAY, {})
        }
    }
}

@Preview(name = "History Week (Dark)", widthDp = 390, heightDp = 844)
@Composable
fun HistoryWeekDarkPreview() {
    UniversalCounterTheme(darkTheme = true) {
        Column(Modifier.fillMaxSize().background(CounterTheme.palette.background)) {
            HistoryScreen(previewState(HistoryPeriod.WEEK, HistoryMetric.UNITS), {}, {}, {}, {}, {}, Modifier.weight(1f))
            CounterBottomBar(BottomTab.HISTORY, {})
        }
    }
}

@Preview(name = "History Month (Light)", widthDp = 390, heightDp = 844)
@Composable
fun HistoryMonthLightPreview() {
    UniversalCounterTheme(darkTheme = false) {
        Column(Modifier.fillMaxSize().background(CounterTheme.palette.background)) {
            HistoryScreen(previewState(HistoryPeriod.MONTH, HistoryMetric.SPENDING), {}, {}, {}, {}, {}, Modifier.weight(1f))
            CounterBottomBar(BottomTab.HISTORY, {})
        }
    }
}

@Preview(name = "New Counter (Dark)", widthDp = 390, heightDp = 844)
@Composable
fun NewCounterDarkPreview() {
    UniversalCounterTheme(darkTheme = true) {
        Box(Modifier.fillMaxSize().background(CounterTheme.palette.background)) {
            NewCounterScreen(false, null, {}, { _, _ -> }, {})
        }
    }
}

@Preview(name = "Day Entries (Light)", widthDp = 390, heightDp = 844)
@Composable
fun DayEntriesLightPreview() {
    val snap = previewSnapshot(HistoryPeriod.WEEK)
    UniversalCounterTheme(darkTheme = false) {
        Column(Modifier.fillMaxSize().background(CounterTheme.palette.background)) {
            DayEntriesScreen(snap.selectedDay, snap.selectedDayEntries, {}, {}, Modifier.weight(1f))
            CounterBottomBar(BottomTab.HISTORY, {})
        }
    }
}

@Preview(name = "Settings (Dark)", widthDp = 390, heightDp = 844)
@Composable
fun SettingsDarkPreview() {
    UniversalCounterTheme(darkTheme = true) {
        Column(Modifier.fillMaxSize().background(CounterTheme.palette.background)) {
            SettingsScreen(NotificationStatus.ENABLED, true, {}, {}, {}, Modifier.weight(1f))
            CounterBottomBar(BottomTab.SETTINGS, {})
        }
    }
}

@Preview(name = "Remove Counter (Light)", widthDp = 390, heightDp = 844)
@Composable
fun RemoveCounterLightPreview() {
    UniversalCounterTheme(darkTheme = false) {
        Box(Modifier.fillMaxSize().background(CounterTheme.palette.background)) {
            RemoveCounterDialog(Counter(1, "Tea", 1_000L, 3, 3_000L), false, {}, {})
        }
    }
}
