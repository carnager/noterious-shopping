package dev.carnager.noteriouscompanion.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.NotificationsNone
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Today
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.carnager.noteriouscompanion.AppDestination
import dev.carnager.noteriouscompanion.model.ShoppingCatalogItem
import dev.carnager.noteriouscompanion.model.ShoppingListItem
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CompanionApp(viewModel: MainViewModel) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val screen = uiState.selectedScreen
    var showCatalogPicker by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(uiState.error) {
        uiState.error?.let { snackbarHostState.showSnackbar(it) }
    }
    LaunchedEffect(uiState.shoppingError) {
        uiState.shoppingError?.let { snackbarHostState.showSnackbar(it) }
    }

    if (showCatalogPicker) {
        CatalogPickerSheet(
            uiState = uiState,
            onDismiss = { showCatalogPicker = false },
            onAddCatalogItemToList = { item ->
                viewModel.addCatalogItemToShoppingList(item)
            },
        )
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                    titleContentColor = MaterialTheme.colorScheme.onBackground,
                ),
                title = { Text("Noterious Shopping") },
                actions = {
                    if (uiState.isLoading) {
                        CircularProgressIndicator(
                            modifier = Modifier.padding(12.dp),
                            strokeWidth = 2.dp,
                        )
                    } else {
                        IconButton(onClick = viewModel::refresh) {
                            Icon(Icons.Filled.Refresh, contentDescription = "Refresh")
                        }
                    }
                },
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
        floatingActionButton = {
            if (screen == AppDestination.Shopping) {
                FloatingActionButton(onClick = { showCatalogPicker = true }) {
                    Icon(Icons.Filled.Add, contentDescription = "Artikel hinzufuegen")
                }
            }
        },
        bottomBar = {
            NavigationBar(
                containerColor = MaterialTheme.colorScheme.surface,
            ) {
                AppDestination.entries.forEach { destination ->
                    NavigationBarItem(
                        selected = screen == destination,
                        onClick = { viewModel.openScreen(destination) },
                        icon = { Icon(destination.icon, contentDescription = destination.label) },
                        label = { Text(destination.label) },
                    )
                }
            }
        },
    ) { innerPadding ->
        when (screen) {
            AppDestination.Shopping -> ShoppingScreen(
                innerPadding = innerPadding,
                uiState = uiState,
                onToggleListItem = viewModel::toggleShoppingListItem,
                onRemoveListItem = viewModel::removeShoppingListItem,
                onUpdateListItem = viewModel::updateShoppingListItem,
                onUpdateReminder = viewModel::updateShoppingReminder,
            )
            AppDestination.Catalog -> CatalogManagementScreen(
                innerPadding = innerPadding,
                uiState = uiState,
                onAddOrUpdateCatalogItem = viewModel::addOrUpdateCatalogItem,
                onDeleteCatalogItem = viewModel::deleteCatalogItem,
            )
            AppDestination.Settings -> SettingsScreen(
                innerPadding = innerPadding,
                uiState = uiState,
                onSave = { baseUrl, scopePrefix, shoppingListPage, shoppingCatalogPage, appNotificationsEnabled, username, password, bearerToken ->
                    viewModel.saveSettings(
                        baseUrl = baseUrl,
                        scopePrefix = scopePrefix,
                        shoppingListPage = shoppingListPage,
                        shoppingCatalogPage = shoppingCatalogPage,
                        appNotificationsEnabled = appNotificationsEnabled,
                        username = username,
                        password = password,
                        bearerToken = bearerToken,
                        refreshAfterSave = true,
                    )
                },
            )
        }
    }
}

private val AppDestination.label: String
    get() = when (this) {
        AppDestination.Shopping -> "Shopping"
        AppDestination.Catalog -> "Katalog"
        AppDestination.Settings -> "Settings"
    }

private val AppDestination.icon: ImageVector
    get() = when (this) {
        AppDestination.Shopping -> Icons.Filled.ShoppingCart
        AppDestination.Catalog -> Icons.AutoMirrored.Filled.List
        AppDestination.Settings -> Icons.Filled.Settings
    }

@Composable
private fun ShoppingScreen(
    innerPadding: PaddingValues,
    uiState: MainUiState,
    onToggleListItem: (String) -> Unit,
    onRemoveListItem: (String) -> Unit,
    onUpdateListItem: (String, String, String, String, String) -> Unit,
    onUpdateReminder: (String?) -> Unit,
) {
    var selectedItem by rememberSaveable { mutableStateOf<String?>(null) }
    var showReminderPicker by rememberSaveable { mutableStateOf(false) }
    var doneExpanded by rememberSaveable { mutableStateOf(false) }
    val selectedListItem = uiState.shoppingList.sections
        .flatMap { it.items }
        .firstOrNull { it.id == selectedItem }

    selectedListItem?.let { item ->
        ShoppingListItemNumpadSheet(
            item = item,
            onDismiss = { selectedItem = null },
            onConfirm = { newValue ->
                onUpdateListItem(item.id, item.category, item.name, newValue, item.note.orEmpty())
                selectedItem = null
            },
        )
    }

    if (showReminderPicker) {
        ReminderPickerSheet(
            currentReminder = uiState.shoppingList.reminder,
            onDismiss = { showReminderPicker = false },
            onConfirm = { newReminder ->
                onUpdateReminder(newReminder)
                showReminderPicker = false
            },
        )
    }

    val activeSections = remember(uiState.shoppingList) {
        uiState.shoppingList.sections.mapNotNull { section ->
            val active = section.items
                .filter { !it.checked }
                .sortedBy { it.name.lowercase() }
            if (active.isEmpty()) null else section.copy(items = active)
        }.sortedBy { it.title.lowercase() }
    }
    val doneItems = remember(uiState.shoppingList) {
        uiState.shoppingList.sections.flatMap { section ->
            section.items.filter { it.checked }
        }.sortedBy { it.name.lowercase() }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(innerPadding),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                ScreenHeader(
                    title = "Shopping",
                    subtitle = "${uiState.shoppingList.sections.sumOf { it.items.size }} Artikel",
                )
                IconButton(onClick = { showReminderPicker = true }) {
                    Icon(
                        if (uiState.shoppingList.reminder != null) {
                            Icons.Filled.Notifications
                        } else {
                            Icons.Filled.NotificationsNone
                        },
                        contentDescription = "Erinnerung",
                        tint = if (uiState.shoppingList.reminder != null) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                    )
                }
            }
        }
        activeSections.forEach { section ->
            item(key = "header-${section.title}") {
                Text(
                    text = section.title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }
            items(section.items, key = { it.id }) { item ->
                SwipeToDeleteRow(
                    key = item.id,
                    onDelete = { onRemoveListItem(item.id) },
                    modifier = Modifier.animateItem(),
                ) {
                    ShoppingListItemRow(
                        item = item,
                        onToggle = { onToggleListItem(item.id) },
                        onOpenDetails = { selectedItem = item.id },
                    )
                }
            }
        }
        if (doneItems.isNotEmpty()) {
            item(key = "done-header") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { doneExpanded = !doneExpanded }
                        .padding(top = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Erledigt (${doneItems.size})",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Icon(
                        if (doneExpanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            if (doneExpanded) {
                items(doneItems, key = { it.id }) { item ->
                    SwipeToDeleteRow(
                        key = item.id,
                        onDelete = { onRemoveListItem(item.id) },
                        modifier = Modifier.animateItem(),
                    ) {
                        ShoppingListItemRow(
                            item = item,
                            onToggle = { onToggleListItem(item.id) },
                            onOpenDetails = { selectedItem = item.id },
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CatalogPickerSheet(
    uiState: MainUiState,
    onDismiss: () -> Unit,
    onAddCatalogItemToList: (ShoppingCatalogItem) -> Unit,
) {
    var query by rememberSaveable { mutableStateOf("") }
    var favoritesOnly by rememberSaveable { mutableStateOf(false) }

    val listItemNames = remember(uiState.shoppingList) {
        uiState.shoppingList.sections
            .flatMap { it.items }
            .filter { !it.checked }
            .map { it.name.lowercase().trim() }
            .toSet()
    }

    val filteredSections = remember(uiState.shoppingCatalog, query, favoritesOnly) {
        uiState.shoppingCatalog.sections.mapNotNull { section ->
            val items = section.items.filter { item ->
                (query.isBlank() || item.name.contains(query, ignoreCase = true)) &&
                    (!favoritesOnly || item.favorite)
            }
            if (items.isEmpty()) null else section.copy(items = items)
        }
    }

    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 24.dp),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    text = "Artikel hinzufuegen",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                )
                SearchField(
                    value = query,
                    onValueChange = { query = it },
                    label = "Katalog durchsuchen",
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = favoritesOnly,
                        onClick = { favoritesOnly = !favoritesOnly },
                        label = { Text("Favoriten") },
                    )
                }
                if (filteredSections.isEmpty()) {
                    EmptyStateCard("Keine passenden Katalogartikel gefunden.")
                } else {
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        filteredSections.forEach { section ->
                            item(key = "picker-${section.title}") {
                                CompanionCard {
                                    Text(
                                        text = section.title,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                    section.items.forEach { item ->
                                        val alreadyInList = item.name.lowercase().trim() in listItemNames
                                        CatalogPickerItemRow(
                                            item = item,
                                            alreadyInList = alreadyInList,
                                            onAddToList = { onAddCatalogItemToList(item) },
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
            FloatingActionButton(
                onClick = onDismiss,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(16.dp),
            ) {
                Icon(Icons.Filled.Check, contentDescription = "Fertig")
            }
        }
    }
}

@Composable
private fun CatalogManagementScreen(
    innerPadding: PaddingValues,
    uiState: MainUiState,
    onAddOrUpdateCatalogItem: (String, String, String, Boolean) -> Unit,
    onDeleteCatalogItem: (String) -> Unit,
) {
    var catalogQuery by rememberSaveable { mutableStateOf("") }
    var favoritesOnly by rememberSaveable { mutableStateOf(false) }
    var showAddDialog by rememberSaveable { mutableStateOf(false) }
    var pendingDeleteId by rememberSaveable { mutableStateOf<String?>(null) }
    var newName by rememberSaveable { mutableStateOf("") }
    var newCategory by rememberSaveable { mutableStateOf("Allgemein") }
    var newValue by rememberSaveable { mutableStateOf("") }
    var newFavorite by rememberSaveable { mutableStateOf(false) }

    val catalogSections = remember(uiState.shoppingCatalog, catalogQuery, favoritesOnly) {
        uiState.shoppingCatalog.sections.mapNotNull { section ->
            val items = section.items.filter { item ->
                (catalogQuery.isBlank() || item.name.contains(catalogQuery, ignoreCase = true)) &&
                    (!favoritesOnly || item.favorite)
            }
            if (items.isEmpty()) null else section.copy(items = items)
        }
    }

    if (showAddDialog) {
        AlertDialog(
            onDismissRequest = { showAddDialog = false },
            title = { Text("Artikel anlegen") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    AppTextField(
                        value = newName,
                        onValueChange = { newName = it },
                        label = "Name",
                        singleLine = true,
                    )
                    AppTextField(
                        value = newCategory,
                        onValueChange = { newCategory = it },
                        label = "Kategorie",
                        singleLine = true,
                    )
                    AppTextField(
                        value = newValue,
                        onValueChange = { newValue = it },
                        label = "Standardmenge",
                        singleLine = true,
                        keyboardType = KeyboardType.Number,
                        selectAllOnFocus = true,
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Checkbox(checked = newFavorite, onCheckedChange = { newFavorite = it })
                        Text("Favorit")
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onAddOrUpdateCatalogItem(newCategory, newName, newValue, newFavorite)
                        showAddDialog = false
                        newName = ""
                        newCategory = "Allgemein"
                        newValue = ""
                        newFavorite = false
                    },
                    enabled = newName.isNotBlank(),
                ) {
                    Text("Speichern")
                }
            },
            dismissButton = {
                TextButton(onClick = { showAddDialog = false }) {
                    Text("Abbrechen")
                }
            },
        )
    }

    pendingDeleteId?.let { deleteId ->
        AlertDialog(
            onDismissRequest = { pendingDeleteId = null },
            title = { Text("Artikel loeschen?") },
            text = { Text("Soll dieser Katalogartikel wirklich geloescht werden?") },
            confirmButton = {
                Button(onClick = {
                    onDeleteCatalogItem(deleteId)
                    pendingDeleteId = null
                }) {
                    Text("Loeschen")
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteId = null }) {
                    Text("Abbrechen")
                }
            },
        )
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(innerPadding),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            ScreenHeader(
                title = "Katalog",
                subtitle = "${uiState.shoppingCatalog.sections.sumOf { it.items.size }} verfuegbare Artikel",
            )
        }
        item {
            CompanionCard {
                SearchField(
                    value = catalogQuery,
                    onValueChange = { catalogQuery = it },
                    label = "Katalog durchsuchen",
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilledTonalButton(onClick = { favoritesOnly = !favoritesOnly }) {
                        Text(if (favoritesOnly) "Alle zeigen" else "Nur Favoriten")
                    }
                    FilledTonalButton(onClick = { showAddDialog = true }) {
                        Icon(Icons.Filled.Add, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Neu")
                    }
                }
            }
        }

        if (catalogSections.isEmpty()) {
            item {
                EmptyStateCard("Keine Katalogartikel gefunden.")
            }
        }
        catalogSections.forEach { section ->
            item(key = "shopping-catalog-${section.title}") {
                CompanionCard {
                    Text(
                        text = section.title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                    section.items.forEach { item ->
                        CatalogManagementItemRow(
                            item = item,
                            onDelete = { pendingDeleteId = item.id },
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ShoppingListItemRow(
    item: ShoppingListItem,
    onToggle: () -> Unit,
    onOpenDetails: () -> Unit,
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .combinedClickable(
                onClick = onToggle,
                onLongClick = onOpenDetails,
            ),
        shape = RoundedCornerShape(18.dp),
        color = if (item.checked) {
            MaterialTheme.colorScheme.secondaryContainer
        } else {
            MaterialTheme.colorScheme.surfaceVariant
        },
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Checkbox(
                checked = item.checked,
                onCheckedChange = { onToggle() },
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = item.name,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                )
                val meta = listOfNotNull(item.value, item.note).joinToString(" • ")
                if (meta.isNotBlank()) {
                    Text(
                        text = meta,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ReminderPickerSheet(
    currentReminder: String?,
    onDismiss: () -> Unit,
    onConfirm: (String?) -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    val now = LocalDateTime.now()
    val parsed = currentReminder?.let { raw ->
        try {
            LocalDateTime.parse(raw, DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm"))
        } catch (_: DateTimeParseException) {
            try {
                java.time.LocalDate.parse(raw, DateTimeFormatter.ofPattern("yyyy-MM-dd"))
                    .atTime(9, 0)
            } catch (_: DateTimeParseException) {
                null
            }
        }
    }
    val initial = parsed ?: now.plusHours(1).withMinute(0).withSecond(0)

    var selectedDate by rememberSaveable(currentReminder) { mutableStateOf(initial.toLocalDate().toString()) }
    var selectedHour by rememberSaveable(currentReminder) { mutableStateOf(initial.hour) }
    var selectedMinute by rememberSaveable(currentReminder) { mutableStateOf(initial.minute) }
    var showDateDialog by rememberSaveable(currentReminder) { mutableStateOf(false) }
    var showTimeDialog by rememberSaveable(currentReminder) { mutableStateOf(false) }

    val displayDate = try {
        val d = java.time.LocalDate.parse(selectedDate)
        "${d.dayOfMonth.toString().padStart(2, '0')}.${d.monthValue.toString().padStart(2, '0')}.${d.year}"
    } catch (_: Exception) { selectedDate }
    val displayTime = "${selectedHour.toString().padStart(2, '0')}:${selectedMinute.toString().padStart(2, '0')}"

    if (showDateDialog) {
        val millis = java.time.LocalDate.parse(selectedDate)
            .atStartOfDay(ZoneId.of("UTC")).toInstant().toEpochMilli()
        val datePickerState = rememberDatePickerState(initialSelectedDateMillis = millis)
        DatePickerDialog(
            onDismissRequest = { showDateDialog = false },
            confirmButton = {
                TextButton(onClick = {
                    datePickerState.selectedDateMillis?.let { m ->
                        selectedDate = Instant.ofEpochMilli(m)
                            .atZone(ZoneId.of("UTC"))
                            .toLocalDate()
                            .toString()
                    }
                    showDateDialog = false
                }) { Text("OK") }
            },
            dismissButton = {
                TextButton(onClick = { showDateDialog = false }) { Text("Abbrechen") }
            },
        ) {
            DatePicker(state = datePickerState, showModeToggle = false)
        }
    }

    if (showTimeDialog) {
        val timePickerState = rememberTimePickerState(
            initialHour = selectedHour,
            initialMinute = selectedMinute,
            is24Hour = true,
        )
        AlertDialog(
            onDismissRequest = { showTimeDialog = false },
            title = { Text("Uhrzeit") },
            text = {
                Box(
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = Alignment.Center,
                ) {
                    TimePicker(state = timePickerState)
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    selectedHour = timePickerState.hour
                    selectedMinute = timePickerState.minute
                    showTimeDialog = false
                }) { Text("OK") }
            },
            dismissButton = {
                TextButton(onClick = { showTimeDialog = false }) { Text("Abbrechen") }
            },
        )
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text(
                text = "Erinnerung",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .clickable { showDateDialog = true },
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer,
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            Icons.Filled.Today,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSecondaryContainer,
                        )
                        Text(
                            text = displayDate,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                        )
                    }
                }
                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .clickable { showTimeDialog = true },
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer,
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            Icons.Filled.Notifications,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSecondaryContainer,
                        )
                        Text(
                            text = displayTime,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                        )
                    }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (currentReminder != null) {
                    TextButton(onClick = { onConfirm(null) }) {
                        Text("Entfernen")
                    }
                }
                Spacer(modifier = Modifier.weight(1f))
                TextButton(onClick = onDismiss) {
                    Text("Abbrechen")
                }
                Button(
                    onClick = {
                        val d = java.time.LocalDate.parse(selectedDate)
                        val result = LocalDateTime.of(
                            d,
                            java.time.LocalTime.of(selectedHour, selectedMinute),
                        )
                        onConfirm(result.format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")))
                    },
                ) {
                    Text("Speichern")
                }
            }
        }
    }
}

private val valueUnitRegex = Regex("""^(\d*)(.*)$""")

private fun splitValueUnit(raw: String): Pair<String, String> {
    val match = valueUnitRegex.matchEntire(raw.trim()) ?: return "" to raw
    return match.groupValues[1] to match.groupValues[2].trim()
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ShoppingListItemNumpadSheet(
    item: ShoppingListItem,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit,
) {
    val (initialDigits, unit) = remember(item.id) { splitValueUnit(item.value.orEmpty()) }
    var digits by rememberSaveable(item.id) { mutableStateOf("") }

    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text(
                text = item.name,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
            )
            val displayValue = digits.ifEmpty { initialDigits }
            Text(
                text = if (displayValue.isNotEmpty()) "$displayValue$unit" else unit.ifEmpty { "-" },
                style = MaterialTheme.typography.displaySmall,
                fontWeight = FontWeight.SemiBold,
                color = if (digits.isNotEmpty()) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
            )
            NumpadGrid(
                onDigit = { digit -> if (digits.length < 6) digits += digit },
                onBackspace = { if (digits.isNotEmpty()) digits = digits.dropLast(1) },
                onConfirm = {
                    val finalDigits = digits.ifEmpty { initialDigits }
                    onConfirm(if (finalDigits.isNotEmpty()) "$finalDigits$unit" else "")
                },
            )
        }
    }
}

@Composable
private fun NumpadGrid(
    onDigit: (String) -> Unit,
    onBackspace: () -> Unit,
    onConfirm: () -> Unit,
) {
    val buttonShape = RoundedCornerShape(16.dp)
    Column(
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        listOf(
            listOf("1", "2", "3"),
            listOf("4", "5", "6"),
            listOf("7", "8", "9"),
        ).forEach { row ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                row.forEach { digit ->
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .aspectRatio(1.6f)
                            .clickable { onDigit(digit) },
                        shape = buttonShape,
                        color = MaterialTheme.colorScheme.surfaceVariant,
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = digit,
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }
                }
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Surface(
                modifier = Modifier
                    .weight(1f)
                    .aspectRatio(1.6f)
                    .clickable(onClick = onBackspace),
                shape = buttonShape,
                color = MaterialTheme.colorScheme.surfaceVariant,
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(Icons.AutoMirrored.Filled.Backspace, contentDescription = "Backspace")
                }
            }
            Surface(
                modifier = Modifier
                    .weight(1f)
                    .aspectRatio(1.6f)
                    .clickable { onDigit("0") },
                shape = buttonShape,
                color = MaterialTheme.colorScheme.surfaceVariant,
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        text = "0",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
            Surface(
                modifier = Modifier
                    .weight(1f)
                    .aspectRatio(1.6f)
                    .clickable(onClick = onConfirm),
                shape = buttonShape,
                color = MaterialTheme.colorScheme.primary,
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        Icons.Filled.Check,
                        contentDescription = "Bestaetigen",
                        tint = MaterialTheme.colorScheme.onPrimary,
                    )
                }
            }
        }
    }
}

@Composable
private fun SwipeToDeleteRow(
    key: Any,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val revealWidthPx = with(LocalDensity.current) { 72.dp.toPx() }
    val offsetX = remember { Animatable(0f) }
    val coroutineScope = rememberCoroutineScope()

    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp)),
    ) {
        val revealed = offsetX.value < -1f
        val pastThreshold = offsetX.value <= -revealWidthPx * 0.5f
        val deleteBackground by animateColorAsState(
            targetValue = if (pastThreshold) {
                MaterialTheme.colorScheme.error
            } else {
                MaterialTheme.colorScheme.errorContainer
            },
            label = "deleteBackground",
        )
        val deleteIconTint by animateColorAsState(
            targetValue = if (pastThreshold) {
                MaterialTheme.colorScheme.onError
            } else {
                MaterialTheme.colorScheme.onErrorContainer
            },
            label = "deleteIconTint",
        )
        if (revealed) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(deleteBackground)
                    .padding(end = 20.dp),
                contentAlignment = Alignment.CenterEnd,
            ) {
                Icon(
                    Icons.Filled.Delete,
                    contentDescription = "Loeschen",
                    tint = deleteIconTint,
                    modifier = if (pastThreshold) Modifier.size(28.dp) else Modifier.size(24.dp),
                )
            }
        }

        Box(
            modifier = Modifier
                .offset { IntOffset(offsetX.value.toInt(), 0) }
                .pointerInput(key) {
                    detectHorizontalDragGestures(
                        onDragEnd = {
                            coroutineScope.launch {
                                if (offsetX.value <= -revealWidthPx * 0.5f) {
                                    offsetX.animateTo(
                                        targetValue = -size.width.toFloat(),
                                        animationSpec = tween(200),
                                    )
                                    onDelete()
                                } else {
                                    offsetX.animateTo(
                                        targetValue = 0f,
                                        animationSpec = spring(
                                            dampingRatio = Spring.DampingRatioMediumBouncy,
                                            stiffness = Spring.StiffnessMedium,
                                        ),
                                    )
                                }
                            }
                        },
                        onDragCancel = {
                            coroutineScope.launch {
                                offsetX.animateTo(
                                    targetValue = 0f,
                                    animationSpec = spring(stiffness = Spring.StiffnessMedium),
                                )
                            }
                        },
                        onHorizontalDrag = { _, dragAmount ->
                            coroutineScope.launch {
                                val newOffset = (offsetX.value + dragAmount)
                                    .coerceAtMost(0f)
                                offsetX.snapTo(newOffset)
                            }
                        },
                    )
                },
        ) {
            content()
        }
    }
}

@Composable
private fun CatalogPickerItemRow(
    item: ShoppingCatalogItem,
    alreadyInList: Boolean,
    onAddToList: () -> Unit,
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = !alreadyInList, onClick = onAddToList),
        shape = RoundedCornerShape(18.dp),
        color = if (alreadyInList) {
            MaterialTheme.colorScheme.secondaryContainer
        } else {
            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
        },
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = item.name,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                    if (item.favorite) {
                        Icon(
                            Icons.Filled.Star,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.tertiary,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }
                item.value?.let {
                    Text(
                        text = it,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            if (alreadyInList) {
                Icon(
                    Icons.Filled.Check,
                    contentDescription = "Bereits auf der Liste",
                    tint = MaterialTheme.colorScheme.primary,
                )
            } else {
                Icon(Icons.Filled.Add, contentDescription = "Zur Liste")
            }
        }
    }
}

@Composable
private fun CatalogManagementItemRow(
    item: ShoppingCatalogItem,
    onDelete: () -> Unit,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = item.name,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                    if (item.favorite) {
                        Icon(
                            Icons.Filled.Star,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.tertiary,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }
                item.value?.let {
                    Text(
                        text = it,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            IconButton(onClick = onDelete) {
                Icon(Icons.Filled.Delete, contentDescription = "Loeschen")
            }
        }
    }
}

@Composable
private fun SettingsScreen(
    innerPadding: PaddingValues,
    uiState: MainUiState,
    onSave: (String, String, String, String, Boolean, String, String, String) -> Unit,
) {
    var baseUrl by rememberSaveable(uiState.settings.baseUrl) { mutableStateOf(uiState.settings.baseUrl) }
    var scopePrefix by rememberSaveable(uiState.settings.scopePrefix) { mutableStateOf(uiState.settings.scopePrefix) }
    var shoppingListPage by rememberSaveable(uiState.settings.shoppingListPage) { mutableStateOf(uiState.settings.shoppingListPage) }
    var shoppingCatalogPage by rememberSaveable(uiState.settings.shoppingCatalogPage) { mutableStateOf(uiState.settings.shoppingCatalogPage) }
    var appNotificationsEnabled by rememberSaveable(uiState.settings.appNotificationsEnabled) {
        mutableStateOf(uiState.settings.appNotificationsEnabled)
    }
    var username by rememberSaveable(uiState.settings.username) { mutableStateOf(uiState.settings.username) }
    var password by rememberSaveable(uiState.settings.password) { mutableStateOf(uiState.settings.password) }
    var bearerToken by rememberSaveable(uiState.settings.bearerToken) { mutableStateOf(uiState.settings.bearerToken) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(innerPadding),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            ScreenHeader(
                title = "Settings",
                subtitle = "Connection",
            )
        }
        item {
            CompanionCard {
                AppTextField(
                    value = baseUrl,
                    onValueChange = { baseUrl = it },
                    label = "Server Base URL",
                    supportingText = "Use the Noterious site root like https://notes.example.com. The app reads /api/tasks and /api/pages.",
                )
                AppTextField(
                    value = scopePrefix,
                    onValueChange = { scopePrefix = it },
                    label = "Shopping Scope",
                    singleLine = true,
                    supportingText = "Use a top-level folder like Private when the shopping notes live in a separate Noterious scope.",
                )
                AppTextField(
                    value = shoppingListPage,
                    onValueChange = { shoppingListPage = it },
                    label = "Shopping-Liste",
                    singleLine = true,
                    supportingText = "Seitename fuer die aktive Einkaufsliste.",
                )
                AppTextField(
                    value = shoppingCatalogPage,
                    onValueChange = { shoppingCatalogPage = it },
                    label = "Shopping-Katalog",
                    singleLine = true,
                    supportingText = "Seitename fuer den wiederverwendbaren Artikelkatalog.",
                )
                SettingsToggleRow(
                    checked = appNotificationsEnabled,
                    onCheckedChange = { appNotificationsEnabled = it },
                    title = "App Notifications",
                    subtitle = "Local Android reminders from this companion. Turn this off if you want to rely only on ntfy/server notifications.",
                )
                AppTextField(
                    value = username,
                    onValueChange = { username = it },
                    label = "Username (optional)",
                    singleLine = true,
                )
                AppTextField(
                    value = password,
                    onValueChange = { password = it },
                    label = "Password (optional)",
                    singleLine = true,
                    isPassword = true,
                )
                AppTextField(
                    value = bearerToken,
                    onValueChange = { bearerToken = it },
                    label = "Bearer Token (optional)",
                    isPassword = true,
                    supportingText = "Use either a bearer token or normal API login. Username/password now log in through /api/auth/login.",
                )
                Button(
                    onClick = {
                        onSave(
                            baseUrl,
                            scopePrefix,
                            shoppingListPage,
                            shoppingCatalogPage,
                            appNotificationsEnabled,
                            username,
                            password,
                            bearerToken,
                        )
                    },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text("Speichern")
                }
            }
        }
    }
}

@Composable
private fun SettingsToggleRow(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    title: String,
    subtitle: String,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .clickable { onCheckedChange(!checked) }
            .padding(horizontal = 4.dp, vertical = 2.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Checkbox(
            checked = checked,
            onCheckedChange = onCheckedChange,
        )
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun ScreenHeader(title: String, subtitle: String) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
        )
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun SearchField(value: String, onValueChange: (String) -> Unit, label: String) {
    AppTextField(
        value = value,
        onValueChange = onValueChange,
        label = label,
        singleLine = true,
    )
}

@Composable
private fun AppTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    singleLine: Boolean = false,
    supportingText: String? = null,
    keyboardType: KeyboardType = KeyboardType.Text,
    isPassword: Boolean = false,
    selectAllOnFocus: Boolean = false,
    modifier: Modifier = Modifier,
) {
    var fieldValue by remember { mutableStateOf(TextFieldValue(value)) }
    var selectAllArmed by remember(value, selectAllOnFocus) {
        mutableStateOf(selectAllOnFocus && value.isNotEmpty())
    }

    LaunchedEffect(value) {
        if (fieldValue.text != value) {
            fieldValue = TextFieldValue(value)
        }
    }

    OutlinedTextField(
        value = fieldValue,
        onValueChange = {
            fieldValue = it
            onValueChange(it.text)
        },
        modifier = modifier
            .fillMaxWidth()
            .onFocusChanged { focusState ->
                if (!selectAllOnFocus) {
                    return@onFocusChanged
                }
                if (focusState.isFocused && selectAllArmed && fieldValue.text.isNotEmpty()) {
                    fieldValue = fieldValue.copy(selection = TextRange(0, fieldValue.text.length))
                    selectAllArmed = false
                } else if (!focusState.isFocused) {
                    selectAllArmed = fieldValue.text.isNotEmpty()
                }
            },
        label = { Text(label) },
        singleLine = singleLine,
        keyboardOptions = KeyboardOptions(keyboardType = if (isPassword) KeyboardType.Password else keyboardType),
        visualTransformation = if (isPassword) PasswordVisualTransformation() else VisualTransformation.None,
        supportingText = supportingText?.let { text -> { Text(text) } },
        shape = RoundedCornerShape(18.dp),
        colors = OutlinedTextFieldDefaults.colors(
            unfocusedContainerColor = MaterialTheme.colorScheme.surface,
            focusedContainerColor = MaterialTheme.colorScheme.surface,
        ),
    )
}

@Composable
private fun EmptyStateCard(text: String) {
    CompanionCard {
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun CompanionCard(content: @Composable ColumnScope.() -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface,
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            content = content,
        )
    }
}
