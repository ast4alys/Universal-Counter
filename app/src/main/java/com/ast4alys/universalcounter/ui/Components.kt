package com.ast4alys.universalcounter.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.ast4alys.universalcounter.Counter
import com.ast4alys.universalcounter.TapEntry
import com.ast4alys.universalcounter.formatFullDayWithYear
import com.ast4alys.universalcounter.money
import com.ast4alys.universalcounter.ui.theme.CounterTheme

enum class BottomTab(val label: String, val icon: ImageVector) {
    TODAY("Today", AppIcons.Today),
    HISTORY("History", AppIcons.History),
    SETTINGS("Settings", AppIcons.Settings),
}

@Composable
fun HeroSummaryCard(
    topLabel: String,
    amountText: String,
    bottomLabel: String? = null,
    minHeight: Dp = 132.dp,
    modifier: Modifier = Modifier,
) {
    val palette = CounterTheme.palette
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = minHeight),
        shape = RoundedCornerShape(22.dp),
        color = palette.hero,
        contentColor = palette.onHero,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = topLabel,
                style = MaterialTheme.typography.bodyMedium,
                color = palette.onHero,
            )
            Text(
                text = amountText,
                style = MaterialTheme.typography.displayLarge,
                color = palette.onHero,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (bottomLabel != null) {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = bottomLabel,
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Normal),
                    color = palette.onHero,
                )
            }
        }
    }
}

@Composable
fun PrimaryActionButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val palette = CounterTheme.palette
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp),
        shape = RoundedCornerShape(14.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = palette.action,
            contentColor = palette.onAction,
            disabledContainerColor = palette.track,
            disabledContentColor = palette.supportingText,
        ),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        elevation = ButtonDefaults.buttonElevation(
            defaultElevation = 0.dp,
            pressedElevation = 0.dp,
            disabledElevation = 0.dp,
        ),
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
fun CounterBottomBar(
    selectedTab: BottomTab,
    onSelectTab: (BottomTab) -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = CounterTheme.palette
    Surface(
        modifier = modifier.fillMaxWidth(),
        color = palette.surface,
        tonalElevation = 0.dp,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.navigationBars)
                .height(80.dp),
            verticalAlignment = Alignment.Top,
        ) {
            BottomTab.entries.forEach { tab ->
                val isSelected = tab == selectedTab
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .height(80.dp)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = { onSelectTab(tab) },
                        )
                        .semantics {
                            role = Role.Tab
                            selected = isSelected
                            contentDescription = tab.label
                        }
                        .padding(top = 7.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Box(
                        modifier = Modifier
                            .width(58.dp)
                            .height(30.dp)
                            .clip(RoundedCornerShape(15.dp))
                            .background(if (isSelected) palette.track else palette.surface),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = tab.icon,
                            contentDescription = null,
                            tint = if (isSelected) palette.bodyText else palette.supportingText,
                            modifier = Modifier.size(24.dp),
                        )
                    }
                    Spacer(modifier = Modifier.height(5.dp))
                    Text(
                        text = tab.label,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                            fontSize = 12.sp,
                        ),
                        color = palette.bodyText,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

@Composable
fun RemoveCounterDialog(
    counter: Counter,
    isCommitting: Boolean,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
) {
    val palette = CounterTheme.palette
    Dialog(onDismissRequest = { if (!isCommitting) onDismiss() }) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(24.dp),
            color = palette.surface,
            contentColor = palette.bodyText,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 22.dp),
            ) {
                Text(
                    text = "Remove ${counter.name}?",
                    style = MaterialTheme.typography.headlineSmall,
                    color = palette.bodyText,
                )
                Spacer(modifier = Modifier.height(14.dp))
                Text(
                    text = "${counter.name} will leave your active counters.\nIts past expenses stay in History.",
                    style = MaterialTheme.typography.bodyLarge.copy(
                        fontWeight = FontWeight.Normal,
                        lineHeight = 24.sp,
                    ),
                    color = palette.bodyText,
                )
                Spacer(modifier = Modifier.height(24.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Button(
                        onClick = onDismiss,
                        enabled = !isCommitting,
                        modifier = Modifier
                            .weight(0.8f)
                            .heightIn(min = 48.dp),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = palette.track,
                            contentColor = palette.bodyText,
                        ),
                        elevation = ButtonDefaults.buttonElevation(0.dp, 0.dp),
                    ) {
                        Text("Cancel", style = MaterialTheme.typography.labelLarge, maxLines = 1)
                    }
                    Button(
                        onClick = onConfirm,
                        enabled = !isCommitting,
                        modifier = Modifier
                            .weight(1.2f)
                            .heightIn(min = 48.dp),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = palette.destructive,
                            contentColor = palette.onDestructive,
                            disabledContainerColor = palette.track,
                            disabledContentColor = palette.supportingText,
                        ),
                        elevation = ButtonDefaults.buttonElevation(0.dp, 0.dp),
                    ) {
                        Text("Remove counter", style = MaterialTheme.typography.labelLarge, maxLines = 1)
                    }
                }
            }
        }
    }
}

@Composable
fun DeleteEntryDialog(
    entry: TapEntry,
    isCommitting: Boolean,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
) {
    val palette = CounterTheme.palette
    Dialog(onDismissRequest = { if (!isCommitting) onDismiss() }) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(24.dp),
            color = palette.surface,
            contentColor = palette.bodyText,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 22.dp),
            ) {
                Text(
                    text = "Delete entry?",
                    style = MaterialTheme.typography.headlineSmall,
                    color = palette.bodyText,
                )
                Spacer(modifier = Modifier.height(14.dp))
                Text(
                    text = "${entry.counterName}\n${formatFullDayWithYear(entry.day)}\n${money(entry.cost)}",
                    style = MaterialTheme.typography.bodyLarge.copy(
                        fontWeight = FontWeight.Normal,
                        lineHeight = 24.sp,
                    ),
                    color = palette.bodyText,
                )
                Spacer(modifier = Modifier.height(24.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Button(
                        onClick = onDismiss,
                        enabled = !isCommitting,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = palette.track,
                            contentColor = palette.bodyText,
                        ),
                        elevation = ButtonDefaults.buttonElevation(0.dp, 0.dp),
                    ) {
                        Text("Cancel", style = MaterialTheme.typography.labelLarge, maxLines = 1)
                    }
                    Button(
                        onClick = onConfirm,
                        enabled = !isCommitting,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = palette.destructive,
                            contentColor = palette.onDestructive,
                            disabledContainerColor = palette.track,
                            disabledContentColor = palette.supportingText,
                        ),
                        elevation = ButtonDefaults.buttonElevation(0.dp, 0.dp),
                    ) {
                        Text(
                            if (isCommitting) "Deleting…" else "Delete",
                            style = MaterialTheme.typography.labelLarge,
                            maxLines = 1,
                        )
                    }
                }
            }
        }
    }
}
