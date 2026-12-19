package com.mcpay.ui.noir.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mcpay.McPayApplication
import com.mcpay.ui.history.HistoryController
import com.mcpay.ui.history.HistoryPaymentCardUi
import com.mcpay.ui.history.HistoryPersonUi
import com.mcpay.ui.history.HistoryTab
import com.mcpay.ui.noir.InstrumentSerif
import com.mcpay.ui.noir.LetterSquare
import com.mcpay.ui.noir.NoirBg
import com.mcpay.ui.noir.NoirBorder
import com.mcpay.ui.noir.NoirCard
import com.mcpay.ui.noir.NoirHeader
import com.mcpay.ui.noir.NoirLavender
import com.mcpay.ui.noir.NoirLavenderEdge
import com.mcpay.ui.noir.NoirMuted
import com.mcpay.ui.noir.NoirSearchField
import com.mcpay.ui.noir.NoirShape
import com.mcpay.ui.noir.NoirText
import com.mcpay.ui.noir.NoirTypography
import com.mcpay.ui.noir.Plunk
import com.mcpay.ui.noir.SectionLabel
import com.mcpay.ui.noir.Sora
import com.mcpay.ui.noir.statusLabelFor
import com.mcpay.util.ContactUtils
import kotlinx.coroutines.flow.flowOf

/**
 * Noir History Screen (UI_REDESIGN_SPEC.md §5.8, design/08_history.jpg).
 * - Search across All and People tabs with 200ms debounce, cleared on leaving.
 * - Side-by-side Plunk All | People toggle buttons.
 * - Date sections (TODAY, YESTERDAY, "3 NOV") and single LazyColumn.
 */
@Composable
fun NoirHistoryScreen(
    onBack: () -> Unit,
    onPaymentClick: (transactionId: Long) -> Unit,
    onPersonClick: (payeeKey: String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val app = context.applicationContext as? McPayApplication
    val repository = app?.transactionRepository
    val scope = rememberCoroutineScope()
    val focusManager = LocalFocusManager.current

    var savedQuery by rememberSaveable { androidx.compose.runtime.mutableStateOf("") }
    var savedTabIndex by rememberSaveable { mutableIntStateOf(0) }

    val controller = remember(repository, scope) {
        HistoryController(
            transactionsFlow = repository?.getAllTransactionsFlow() ?: flowOf(emptyList()),
            nameResolver = { tx ->
                ContactUtils.resolveDisplayName(context, tx.payeeKey, tx.payeeName, tx.payeePhone)
            },
            scope = scope,
        )
    }

    // Restore saved state after configuration changes / rotation
    LaunchedEffect(controller) {
        val targetTab = if (savedTabIndex == 1) HistoryTab.PEOPLE else HistoryTab.ALL
        controller.setTab(targetTab)
        if (savedQuery.isNotEmpty()) {
            controller.setSearchQuery(savedQuery, immediate = true)
        }
    }

    // Clear search text when leaving History screen (U6.3a)
    DisposableEffect(controller) {
        onDispose {
            savedQuery = ""
            controller.resetSearch()
        }
    }

    val uiState by controller.uiState.collectAsStateWithLifecycle()

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(NoirBg)
            .navigationBarsPadding()
            .padding(horizontal = 20.dp)
    ) {
        NoirHeader(
            title = "History",
            onBack = onBack
        )

        Spacer(Modifier.height(4.dp))

        NoirSearchField(
            query = savedQuery,
            onQueryChange = { newText ->
                savedQuery = newText
                controller.setSearchQuery(newText)
            },
            placeholder = "Search payments",
            onSearchAction = { focusManager.clearFocus() }
        )

        Spacer(Modifier.height(14.dp))

        // Side-by-side All | People Plunk toggle buttons (>= 48dp tall)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            HistoryTabPlunkButton(
                label = "All",
                selected = uiState.selectedTab == HistoryTab.ALL,
                onClick = {
                    savedTabIndex = 0
                    controller.setTab(HistoryTab.ALL)
                },
                modifier = Modifier.weight(1f)
            )
            HistoryTabPlunkButton(
                label = "People",
                selected = uiState.selectedTab == HistoryTab.PEOPLE,
                onClick = {
                    savedTabIndex = 1
                    controller.setTab(HistoryTab.PEOPLE)
                },
                modifier = Modifier.weight(1f)
            )
        }

        Spacer(Modifier.height(12.dp))

        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            val emptyMsg = uiState.emptyMessage
            if (emptyMsg != null) {
                item(key = "empty_state") {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 64.dp, horizontal = 16.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = emptyMsg,
                            style = NoirTypography.bodySecondary.copy(fontSize = 14.sp),
                            color = NoirMuted,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            } else if (uiState.selectedTab == HistoryTab.ALL) {
                uiState.sections.forEach { section ->
                    item(key = "section_${section.label}") {
                        SectionLabel(
                            text = section.label,
                            modifier = Modifier.padding(top = 8.dp, bottom = 2.dp)
                        )
                    }

                    items(
                        items = section.items,
                        key = { item -> "tx_${item.id}" }
                    ) { item ->
                        NoirPaymentCard(
                            item = item,
                            onClick = { onPaymentClick(item.id) }
                        )
                    }
                }
            } else {
                items(
                    items = uiState.peopleRows,
                    key = { person -> "person_${person.payeeKey}" }
                ) { person ->
                    NoirPersonCard(
                        person = person,
                        onClick = { onPersonClick(person.payeeKey) }
                    )
                }
            }
        }
    }
}

@Composable
private fun HistoryTabPlunkButton(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Plunk(
        modifier = modifier,
        faceColor = if (selected) NoirLavender else NoirCard,
        edgeColor = if (selected) NoirLavenderEdge else NoirBorder,
        onClick = onClick
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = label,
                style = NoirTypography.bodyName.copy(
                    fontFamily = Sora,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp
                ),
                color = if (selected) NoirBg else NoirText
            )
        }
    }
}

@Composable
internal fun NoirPaymentCard(
    item: HistoryPaymentCardUi,
    onClick: () -> Unit,
    subtitleOverride: String? = null,
) {
    val statusInfo = statusLabelFor(item.status)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 68.dp)
            .clip(NoirShape)
            .background(NoirCard)
            .border(1.dp, NoirBorder, NoirShape)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(end = 12.dp)
        ) {
            Text(
                text = item.displayName,
                style = NoirTypography.bodyName,
                color = NoirText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            Spacer(Modifier.height(6.dp))

            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(statusInfo.color)
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = statusInfo.word,
                    style = NoirTypography.label.copy(
                        fontSize = 10.sp,
                        letterSpacing = 1.2.sp,
                        fontWeight = FontWeight.Bold,
                        color = statusInfo.color
                    )
                )
                Text(
                    text = " · ${subtitleOverride ?: item.timeCapsLabel}",
                    style = NoirTypography.label.copy(
                        fontSize = 10.sp,
                        letterSpacing = 1.2.sp,
                        color = NoirMuted
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        if (item.isAmountUnknown) {
            Text(
                text = item.amountText,
                style = NoirTypography.bodySecondary.copy(fontSize = 12.sp),
                color = NoirMuted
            )
        } else {
            Text(
                text = item.amountText,
                style = NoirTypography.bigAmount.copy(
                    fontFamily = InstrumentSerif,
                    fontSize = 28.sp,
                    color = NoirText
                )
            )
        }
    }
}

@Composable
private fun NoirPersonCard(
    person: HistoryPersonUi,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 72.dp)
            .clip(NoirShape)
            .background(NoirCard)
            .border(1.dp, NoirBorder, NoirShape)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            modifier = Modifier
                .weight(1f)
                .padding(end = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            LetterSquare(letter = person.displayName)
            Spacer(Modifier.width(14.dp))
            Column {
                Text(
                    text = person.displayName,
                    style = NoirTypography.bodyName,
                    color = NoirText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(3.dp))
                val countLabel = if (person.paymentCount == 1) "1 payment" else "${person.paymentCount} payments"
                Text(
                    text = countLabel,
                    style = NoirTypography.bodySecondary,
                    color = NoirMuted
                )
            }
        }

        if (person.isTotalUnknown) {
            Text(
                text = person.totalSentText,
                style = NoirTypography.bodySecondary.copy(fontSize = 12.sp),
                color = NoirMuted
            )
        } else {
            Text(
                text = person.totalSentText,
                style = NoirTypography.bigAmount.copy(
                    fontFamily = InstrumentSerif,
                    fontSize = 26.sp,
                    color = NoirText
                )
            )
        }
    }
}
