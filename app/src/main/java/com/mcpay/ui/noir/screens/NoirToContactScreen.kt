package com.mcpay.ui.noir.screens

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mcpay.McPayApplication
import com.mcpay.data.repository.ContactsRepository
import com.mcpay.domain.ContactFunnelLogic
import com.mcpay.domain.RawContactItem
import com.mcpay.ui.noir.DashedDivider
import com.mcpay.ui.noir.LetterSquare
import com.mcpay.ui.noir.NoirBg
import com.mcpay.ui.noir.NoirBorderInput
import com.mcpay.ui.noir.NoirCard
import com.mcpay.ui.noir.NoirHeader
import com.mcpay.ui.noir.NoirListRow
import com.mcpay.ui.noir.NoirMuted
import com.mcpay.ui.noir.NoirSearchField
import com.mcpay.ui.noir.NoirShape
import com.mcpay.ui.noir.NoirText
import com.mcpay.ui.noir.NoirTypography
import com.mcpay.ui.noir.PlunkButton
import com.mcpay.ui.noir.PlunkSecondaryButton
import com.mcpay.ui.noir.SectionLabel
import com.mcpay.util.ContactUtils
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch

/**
 * Noir To Contact Screen (UI_REDESIGN_SPEC.md §5.2 / design/02_to_contact.jpg).
 *
 * One LazyColumn scrolling:
 * - Header ("Pay to contact" + back)
 * - NoirSearchField (with 200ms debounce & keyboard hide)
 * - FAVOURITES row (below search, when query empty and favourites exist)
 * - RECENT section (last 3 distinct people paid by phone, when query empty and history exists)
 * - ALL CONTACTS section (in-app contact list, or permission card if READ_CONTACTS denied)
 * - Empty states: "No contacts match '$query'" or "No contacts with a mobile number"
 */
@Composable
fun NoirToContactScreen(
    onBack: () -> Unit,
    onPayeeSelected: (phone: String, name: String) -> Unit,
    onUseToNumber: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val app = context.applicationContext as? McPayApplication
    val contactsRepo = remember { app?.contactsRepository ?: ContactsRepository(context) }
    val txRepo = app?.transactionRepository
    val coroutineScope = rememberCoroutineScope()
    val keyboardController = LocalSoftwareKeyboardController.current

    var hasPermission by remember {
        mutableStateOf(contactsRepo.hasContactsPermission())
    }
    var permissionRequestedOnce by rememberSaveable { mutableStateOf(false) }

    var rawContacts by remember { mutableStateOf<List<RawContactItem>>(emptyList()) }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        hasPermission = isGranted
        if (isGranted) {
            coroutineScope.launch {
                rawContacts = contactsRepo.getContacts(forceRefresh = true)
            }
        }
    }

    // Refresh contacts and permission on resume
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                val granted = contactsRepo.hasContactsPermission()
                hasPermission = granted
                if (granted) {
                    coroutineScope.launch {
                        rawContacts = contactsRepo.getContacts(forceRefresh = true)
                    }
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    // Initial load when permission is granted
    LaunchedEffect(hasPermission) {
        if (hasPermission) {
            rawContacts = contactsRepo.getContacts(forceRefresh = false)
        }
    }

    // Process contact rows
    val contactRows = remember(rawContacts) {
        ContactFunnelLogic.buildContactRows(rawContacts)
    }

    // Fast phone-to-name lookup map
    val contactNameMap = remember(contactRows) {
        contactRows.associate { it.cleanPhone to it.name }
    }

    // Search with 200ms debounce
    var searchQuery by remember { mutableStateOf("") }
    var debouncedQuery by remember { mutableStateOf("") }

    LaunchedEffect(searchQuery) {
        if (searchQuery.isEmpty()) {
            debouncedQuery = ""
        } else {
            delay(200)
            debouncedQuery = searchQuery
        }
    }

    val filteredContacts = remember(contactRows, debouncedQuery) {
        if (debouncedQuery.isBlank()) {
            contactRows
        } else {
            contactRows.filter { ContactFunnelLogic.matchesContact(row = it, query = debouncedQuery) }
        }
    }

    // Favourites from Room
    val allFavourites by (txRepo?.getAllFavouritesFlow() ?: flowOf(emptyList()))
        .collectAsStateWithLifecycle(initialValue = emptyList())
    val phoneFavourites = remember(allFavourites) {
        ContactFunnelLogic.filterFavouritesForContactScreen(allFavourites)
    }

    // Recent people from Room (last 20 transactions)
    val allTransactions by (txRepo?.getAllTransactionsFlow() ?: flowOf(emptyList()))
        .collectAsStateWithLifecycle(initialValue = emptyList())
    val recentPeople = remember(allTransactions, contactNameMap) {
        val recentTxs = allTransactions.take(20)
        ContactFunnelLogic.buildRecentPeople(
            transactions = recentTxs,
            max = 3,
            contactNameLookup = { phone -> contactNameMap[phone] }
        )
    }

    val isSearchActive = searchQuery.isNotBlank()

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(NoirBg)
            .navigationBarsPadding()
            .imePadding()
            .padding(horizontal = 20.dp)
    ) {
        // ── 1. Header ─────────────────────────────────────────────
        item(key = "header") {
            NoirHeader(
                title = "Pay to contact",
                onBack = onBack
            )
            Spacer(Modifier.height(4.dp))
        }

        // ── 2. Search Field ───────────────────────────────────────
        item(key = "search") {
            NoirSearchField(
                query = searchQuery,
                onQueryChange = { searchQuery = it },
                placeholder = "Search name or number",
                onSearchAction = { keyboardController?.hide() }
            )
            Spacer(Modifier.height(16.dp))
        }

        // ── 3. Favourites Row (Only when search is empty) ──────────
        if (!isSearchActive && phoneFavourites.isNotEmpty()) {
            item(key = "favourites_section") {
                SectionLabel(text = "FAVOURITES")
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    phoneFavourites.forEach { fav ->
                        val cleanPhone = ContactFunnelLogic.normalizeIndianMobile(fav.payeeKey) ?: return@forEach
                        val displayName = contactNameMap[cleanPhone]
                            ?: ContactUtils.resolveDisplayName(context, fav.payeeKey)
                        val firstName = ContactUtils.getFirstName(displayName)
                        val initial = displayName.take(1).uppercase()

                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .clickable { onPayeeSelected(cleanPhone, displayName) }
                                .padding(vertical = 4.dp)
                        ) {
                            LetterSquare(
                                letter = initial,
                                size = 44.dp
                            )
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = firstName,
                                style = NoirTypography.bodySecondary.copy(
                                    fontSize = 11.sp,
                                    color = NoirMuted
                                ),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.widthIn(max = 56.dp),
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
                Spacer(Modifier.height(20.dp))
            }
        }

        // ── 4. Recent Section (Only when search is empty) ─────────
        if (!isSearchActive && recentPeople.isNotEmpty()) {
            item(key = "recent_header") {
                SectionLabel(text = "RECENT")
                Spacer(Modifier.height(8.dp))
            }
            itemsIndexed(
                items = recentPeople,
                key = { _, person -> "recent_${person.cleanPhone}" }
            ) { index, person ->
                NoirListRow(
                    letter = person.name.take(1),
                    title = person.name,
                    subtitle = person.displayPhone,
                    onClick = {
                        val clean = ContactFunnelLogic.normalizeIndianMobile(person.cleanPhone) ?: person.cleanPhone
                        onPayeeSelected(clean, person.name)
                    }
                )
                if (index < recentPeople.size - 1) {
                    DashedDivider()
                }
            }
            item(key = "recent_spacer") {
                Spacer(Modifier.height(20.dp))
            }
        }

        // ── 5. All Contacts Section ───────────────────────────────
        item(key = "all_contacts_header") {
            SectionLabel(text = "ALL CONTACTS")
            Spacer(Modifier.height(8.dp))
        }

        if (hasPermission) {
            if (filteredContacts.isEmpty()) {
                item(key = "empty_contacts") {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 32.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = if (debouncedQuery.isNotBlank()) {
                                "No contacts match '$debouncedQuery'"
                            } else {
                                "No contacts with a mobile number"
                            },
                            style = NoirTypography.bodySecondary.copy(fontSize = 14.sp),
                            color = NoirMuted,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            } else {
                itemsIndexed(
                    items = filteredContacts,
                    key = { _, contact -> "contact_${contact.cleanPhone}_${contact.name}" }
                ) { index, contact ->
                    NoirListRow(
                        letter = contact.name.take(1),
                        title = contact.name,
                        subtitle = contact.displayPhone,
                        onClick = {
                            val clean = ContactFunnelLogic.normalizeIndianMobile(contact.cleanPhone) ?: contact.cleanPhone
                            onPayeeSelected(clean, contact.name)
                        }
                    )
                    if (index < filteredContacts.size - 1) {
                        DashedDivider()
                    }
                }
            }
        } else {
            // Permission Denied Rationale Card
            item(key = "permission_card") {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(NoirShape)
                        .background(NoirCard)
                        .border(1.dp, NoirBorderInput, NoirShape)
                        .padding(18.dp)
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = "Allow contacts to see your people",
                            style = NoirTypography.bodyName.copy(
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            color = NoirText
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "Grant contacts access to quickly pick friends and family without typing their numbers.",
                            style = NoirTypography.bodySecondary.copy(
                                fontSize = 13.sp,
                                lineHeight = 18.sp
                            ),
                            color = NoirMuted
                        )
                        Spacer(Modifier.height(16.dp))
                        PlunkButton(
                            text = "ALLOW CONTACTS",
                            onClick = {
                                val activity = context as? Activity
                                val shouldShowRationale = activity != null &&
                                    ActivityCompat.shouldShowRequestPermissionRationale(
                                        activity,
                                        Manifest.permission.READ_CONTACTS
                                    )
                                if (permissionRequestedOnce && !shouldShowRationale) {
                                    val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                                        data = Uri.fromParts("package", context.packageName, null)
                                    }
                                    context.startActivity(intent)
                                } else {
                                    permissionRequestedOnce = true
                                    permissionLauncher.launch(Manifest.permission.READ_CONTACTS)
                                }
                            }
                        )
                        Spacer(Modifier.height(10.dp))
                        PlunkSecondaryButton(
                            text = "USE TO NUMBER INSTEAD",
                            onClick = onUseToNumber
                        )
                    }
                }
            }
        }

        item(key = "bottom_spacer") {
            Spacer(Modifier.height(32.dp))
        }
    }
}
