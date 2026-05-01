package dev.carnager.noteriouscompanion.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import dev.carnager.noteriouscompanion.AppDestination
import dev.carnager.noteriouscompanion.AppLink
import dev.carnager.noteriouscompanion.data.AppSettings
import dev.carnager.noteriouscompanion.data.CompanionRepository
import dev.carnager.noteriouscompanion.data.PageConflictException
import dev.carnager.noteriouscompanion.data.SettingsRepository
import dev.carnager.noteriouscompanion.data.ShoppingNotes
import dev.carnager.noteriouscompanion.model.ShoppingCatalogDocument
import dev.carnager.noteriouscompanion.model.ShoppingCatalogItem
import dev.carnager.noteriouscompanion.model.ShoppingListDocument
import dev.carnager.noteriouscompanion.reminder.ReminderScheduler
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class MainUiState(
    val settings: AppSettings = AppSettings(),
    val selectedScreen: AppDestination = AppDestination.Shopping,
    val isLoading: Boolean = false,
    val shoppingList: ShoppingListDocument = ShoppingListDocument(),
    val shoppingCatalog: ShoppingCatalogDocument = ShoppingCatalogDocument(),
    val shoppingListBaseMarkdown: String = "",
    val shoppingCatalogBaseMarkdown: String = "",
    val shoppingListDirty: Boolean = false,
    val shoppingCatalogDirty: Boolean = false,
    val shoppingError: String? = null,
    val error: String? = null,
)

private data class LoadedShoppingData(
    val listMarkdown: String,
    val catalogMarkdown: String,
    val shoppingList: ShoppingListDocument,
    val shoppingCatalog: ShoppingCatalogDocument,
)

class MainViewModel(application: Application) : AndroidViewModel(application) {
    private val companionRepository = CompanionRepository()
    private val settingsRepository = SettingsRepository(application)
    private val reminderScheduler = ReminderScheduler(application)

    private val _uiState = MutableStateFlow(MainUiState())
    val uiState: StateFlow<MainUiState> = _uiState.asStateFlow()
    private var settingsLoaded = false
    private var initialRefreshDone = false
    private var pendingShoppingSyncJob: Job? = null

    init {
        viewModelScope.launch {
            settingsRepository.settings.collect { settings ->
                settingsLoaded = true
                _uiState.update { it.copy(settings = settings) }
                maybeInitialRefresh()
            }
        }
    }

    fun refresh() {
        if (_uiState.value.isLoading) {
            return
        }
        viewModelScope.launch {
            val settings = settingsRepository.settings.first()
            if (settings.baseUrl.isBlank()) {
                _uiState.update { it.copy(error = "Set the companion base URL first.") }
                return@launch
            }
            _uiState.update { it.copy(isLoading = true, error = null) }
            loadShoppingData(settings)
            syncReminders(settings)
            _uiState.update { it.copy(isLoading = false) }
        }
    }

    fun saveSettings(
        baseUrl: String,
        scopePrefix: String,
        shoppingListPage: String,
        shoppingCatalogPage: String,
        appNotificationsEnabled: Boolean,
        username: String,
        password: String,
        bearerToken: String,
        refreshAfterSave: Boolean = false,
    ) {
        viewModelScope.launch {
            val nextSettings = AppSettings(
                baseUrl = baseUrl,
                scopePrefix = scopePrefix,
                shoppingListPage = shoppingListPage,
                shoppingCatalogPage = shoppingCatalogPage,
                appNotificationsEnabled = appNotificationsEnabled,
                username = username,
                password = password,
                bearerToken = bearerToken,
            )
            settingsRepository.save(nextSettings)
            if (refreshAfterSave) {
                refresh()
            } else {
                if (nextSettings.baseUrl.isNotBlank()) {
                    loadShoppingData(nextSettings)
                }
                syncReminders(nextSettings)
            }
        }
    }

    fun onAppForegrounded() {
        if (_uiState.value.settings.baseUrl.isNotBlank()) {
            refresh()
        }
    }

    fun openScreen(destination: AppDestination) {
        _uiState.update { it.copy(selectedScreen = destination) }
    }

    fun handleAppLink(link: AppLink?) {
        link?.let { openScreen(it.destination) }
    }

    fun addCatalogItemToShoppingList(item: ShoppingCatalogItem) {
        val updatedList = ShoppingNotes.addCatalogItemToList(_uiState.value.shoppingList, item)
        persistShoppingDocuments(updatedList = updatedList, updatedCatalog = null)
    }

    fun toggleShoppingListItem(itemId: String) {
        val updatedList = ShoppingNotes.toggleListItem(_uiState.value.shoppingList, itemId)
        persistShoppingDocuments(updatedList = updatedList, updatedCatalog = null)
    }

    fun removeShoppingListItem(itemId: String) {
        val updatedList = ShoppingNotes.removeListItem(_uiState.value.shoppingList, itemId)
        persistShoppingDocuments(updatedList = updatedList, updatedCatalog = null)
    }

    fun updateShoppingListItem(
        itemId: String,
        category: String,
        name: String,
        value: String,
        note: String,
    ) {
        val updatedList = ShoppingNotes.updateListItem(
            document = _uiState.value.shoppingList,
            itemId = itemId,
            category = category,
            name = name,
            value = value,
            note = note,
        )
        persistShoppingDocuments(updatedList = updatedList, updatedCatalog = null)
    }

    fun updateShoppingReminder(reminder: String?) {
        val updatedList = _uiState.value.shoppingList.copy(
            reminder = reminder?.takeIf(String::isNotBlank),
        )
        persistShoppingDocuments(
            updatedList = updatedList,
            updatedCatalog = null,
            saveDelayMs = 0L,
        )
    }

    fun addOrUpdateCatalogItem(category: String, name: String, value: String, favorite: Boolean) {
        val updatedCatalog = ShoppingNotes.addOrUpdateCatalogItem(
            document = _uiState.value.shoppingCatalog,
            category = category,
            name = name,
            value = value,
            favorite = favorite,
        )
        persistShoppingDocuments(updatedList = null, updatedCatalog = updatedCatalog)
    }

    fun deleteCatalogItem(itemId: String) {
        val updatedCatalog = ShoppingNotes.deleteCatalogItem(_uiState.value.shoppingCatalog, itemId)
        persistShoppingDocuments(updatedList = null, updatedCatalog = updatedCatalog)
    }

    private fun maybeInitialRefresh() {
        if (initialRefreshDone || !settingsLoaded) {
            return
        }
        initialRefreshDone = true
        val settings = _uiState.value.settings
        if (settings.baseUrl.isBlank()) {
            return
        }
        refresh()
    }

    private suspend fun loadShoppingData(settings: AppSettings) {
        if (settings.baseUrl.isBlank()) {
            _uiState.update {
                it.copy(
                    shoppingList = ShoppingListDocument(),
                    shoppingCatalog = ShoppingCatalogDocument(),
                    shoppingListBaseMarkdown = "",
                    shoppingCatalogBaseMarkdown = "",
                    shoppingListDirty = false,
                    shoppingCatalogDirty = false,
                    shoppingError = null,
                )
            }
            return
        }
        if (settings.shoppingListPage.isBlank() || settings.shoppingCatalogPage.isBlank()) {
            _uiState.update {
                it.copy(
                    shoppingError = "Configure shopping list and catalog notes in Settings.",
                )
            }
            return
        }

        runCatching {
            val listMarkdown = companionRepository.fetchOptionalPageContent(
                url = settings.baseUrl,
                pagePath = settings.shoppingListPage,
                scopePrefix = settings.scopePrefix,
                bearerToken = settings.bearerToken,
                username = settings.username,
                password = settings.password,
            )
            val catalogMarkdown = companionRepository.fetchPageContent(
                url = settings.baseUrl,
                pagePath = settings.shoppingCatalogPage,
                scopePrefix = settings.scopePrefix,
                bearerToken = settings.bearerToken,
                username = settings.username,
                password = settings.password,
            )
            LoadedShoppingData(
                listMarkdown = listMarkdown.orEmpty(),
                catalogMarkdown = catalogMarkdown,
                shoppingList = ShoppingNotes.parseList(listMarkdown, settings.shoppingListPage),
                shoppingCatalog = ShoppingNotes.parseCatalog(catalogMarkdown, settings.shoppingCatalogPage),
            )
        }.onSuccess { loaded ->
            val nextError = when {
                loaded.shoppingCatalog.sections.isEmpty() ->
                    "Der Shopping-Katalog wurde geladen, aber es wurden keine Artikel erkannt. Erwartet werden Listenzeilen wie `- Milch [value: 1x]` unter `##`-Kategorien."
                else -> null
            }
            _uiState.update {
                it.copy(
                    shoppingList = loaded.shoppingList,
                    shoppingCatalog = loaded.shoppingCatalog,
                    shoppingListBaseMarkdown = loaded.listMarkdown,
                    shoppingCatalogBaseMarkdown = loaded.catalogMarkdown,
                    shoppingListDirty = false,
                    shoppingCatalogDirty = false,
                    shoppingError = nextError,
                )
            }
        }.onFailure { error ->
            _uiState.update {
                it.copy(
                    shoppingError = shoppingLoadErrorMessage(settings, error),
                )
            }
        }
    }

    private suspend fun syncReminders(settings: AppSettings) {
        if (settings.baseUrl.isBlank() || !settings.appNotificationsEnabled) {
            reminderScheduler.cancelAll()
            return
        }

        runCatching {
            val reminders = companionRepository.fetchReminders(
                url = settings.baseUrl,
                scopePrefix = settings.scopePrefix,
                bearerToken = settings.bearerToken,
                username = settings.username,
                password = settings.password,
            )
            reminderScheduler.scheduleFrom(reminders)
        }.onFailure { error ->
            _uiState.update {
                it.copy(
                    error = error.message ?: "Unable to refresh reminders.",
                )
            }
        }
    }

    private fun persistShoppingDocuments(
        updatedList: ShoppingListDocument?,
        updatedCatalog: ShoppingCatalogDocument?,
        saveDelayMs: Long = 2_000L,
    ) {
        val settings = _uiState.value.settings
        val currentState = _uiState.value
        if (settings.baseUrl.isBlank()) {
            _uiState.update { it.copy(shoppingError = "Set the companion base URL first.") }
            return
        }
        if (settings.shoppingListPage.isBlank() || settings.shoppingCatalogPage.isBlank()) {
            _uiState.update { it.copy(shoppingError = "Configure shopping list and catalog notes in Settings.") }
            return
        }

        val nextShoppingList = updatedList ?: _uiState.value.shoppingList
        val nextShoppingCatalog = updatedCatalog ?: _uiState.value.shoppingCatalog
        val nextShoppingListDirty = currentState.shoppingListDirty || updatedList != null
        val nextShoppingCatalogDirty = currentState.shoppingCatalogDirty || updatedCatalog != null

        _uiState.update {
            it.copy(
                shoppingList = nextShoppingList,
                shoppingCatalog = nextShoppingCatalog,
                shoppingListDirty = nextShoppingListDirty,
                shoppingCatalogDirty = nextShoppingCatalogDirty,
                shoppingError = null,
            )
        }

        pendingShoppingSyncJob?.cancel()
        pendingShoppingSyncJob = viewModelScope.launch {
            if (saveDelayMs > 0L) {
                delay(saveDelayMs)
            }
            saveShoppingPages(settings, nextShoppingList, nextShoppingCatalog, nextShoppingListDirty, nextShoppingCatalogDirty)
        }
    }

    private suspend fun saveShoppingPages(
        settings: AppSettings,
        localList: ShoppingListDocument,
        localCatalog: ShoppingCatalogDocument,
        listDirty: Boolean,
        catalogDirty: Boolean,
    ) {
        val baseState = _uiState.value
        runCatching {
            trySaveShoppingPages(settings, localList, localCatalog, listDirty, catalogDirty, baseState)
        }.onFailure { error ->
            if (error is PageConflictException) {
                handleSaveConflict(settings, localList, localCatalog, listDirty, catalogDirty)
            } else {
                _uiState.update {
                    it.copy(shoppingError = shoppingSaveErrorMessage(error))
                }
            }
        }
    }

    private suspend fun trySaveShoppingPages(
        settings: AppSettings,
        localList: ShoppingListDocument,
        localCatalog: ShoppingCatalogDocument,
        listDirty: Boolean,
        catalogDirty: Boolean,
        baseState: MainUiState,
    ) {
        var savedList = localList
        var savedCatalog = localCatalog
        var savedListBaseMarkdown = baseState.shoppingListBaseMarkdown
        var savedCatalogBaseMarkdown = baseState.shoppingCatalogBaseMarkdown
        var savedListDirty = listDirty
        var savedCatalogDirty = catalogDirty

        if (listDirty) {
            val savedMarkdown = companionRepository.savePageContent(
                url = settings.baseUrl,
                pagePath = settings.shoppingListPage,
                scopePrefix = settings.scopePrefix,
                bearerToken = settings.bearerToken,
                username = settings.username,
                password = settings.password,
                rawMarkdown = ShoppingNotes.renderList(localList),
                baseRawMarkdown = baseState.shoppingListBaseMarkdown,
            )
            savedList = ShoppingNotes.parseList(savedMarkdown, settings.shoppingListPage)
            savedListBaseMarkdown = savedMarkdown
            savedListDirty = false
        }

        if (catalogDirty) {
            val savedMarkdown = companionRepository.savePageContent(
                url = settings.baseUrl,
                pagePath = settings.shoppingCatalogPage,
                scopePrefix = settings.scopePrefix,
                bearerToken = settings.bearerToken,
                username = settings.username,
                password = settings.password,
                rawMarkdown = ShoppingNotes.renderCatalog(localCatalog),
                baseRawMarkdown = baseState.shoppingCatalogBaseMarkdown,
            )
            savedCatalog = ShoppingNotes.parseCatalog(savedMarkdown, settings.shoppingCatalogPage)
            savedCatalogBaseMarkdown = savedMarkdown
            savedCatalogDirty = false
        }

        _uiState.update {
            it.copy(
                shoppingList = savedList,
                shoppingCatalog = savedCatalog,
                shoppingListBaseMarkdown = savedListBaseMarkdown,
                shoppingCatalogBaseMarkdown = savedCatalogBaseMarkdown,
                shoppingListDirty = savedListDirty,
                shoppingCatalogDirty = savedCatalogDirty,
                shoppingError = null,
            )
        }
        syncReminders(settings)
    }

    private suspend fun handleSaveConflict(
        settings: AppSettings,
        localList: ShoppingListDocument,
        localCatalog: ShoppingCatalogDocument,
        listDirty: Boolean,
        catalogDirty: Boolean,
    ) {
        _uiState.update {
            it.copy(shoppingError = "Aenderungen auf dem Server erkannt. Deine Aenderungen werden erneut gespeichert\u2026")
        }

        // Fetch latest remote markdown to update the base
        loadShoppingData(settings)

        // Re-apply local dirty state on top of the fresh base
        _uiState.update {
            it.copy(
                shoppingList = if (listDirty) localList else it.shoppingList,
                shoppingCatalog = if (catalogDirty) localCatalog else it.shoppingCatalog,
                shoppingListDirty = listDirty,
                shoppingCatalogDirty = catalogDirty,
            )
        }

        // Retry save once with updated base
        val freshBase = _uiState.value
        runCatching {
            trySaveShoppingPages(settings, localList, localCatalog, listDirty, catalogDirty, freshBase)
        }.onFailure { retryError ->
            val message = if (retryError is PageConflictException) {
                "Konflikt: Deine Aenderungen ueberschneiden sich mit Aenderungen auf dem Server. Lade die Seite neu."
            } else {
                shoppingSaveErrorMessage(retryError)
            }
            _uiState.update {
                it.copy(shoppingError = message)
            }
        }
    }

    private fun shoppingLoadErrorMessage(settings: AppSettings, error: Throwable): String {
        val message = error.message.orEmpty()
        return when {
            message.startsWith("API endpoint not found:") || message.startsWith("HTTP 404 from") ->
                "Shopping-Katalog `${settings.shoppingCatalogPage}` wurde im Scope `${settings.scopePrefix.ifBlank { "(root)" }}` nicht gefunden."
            else -> message.ifBlank { "Unable to load shopping notes." }
        }
    }

    private fun shoppingSaveErrorMessage(error: Throwable): String {
        val message = error.message.orEmpty()
        return message.ifBlank { "Unable to update shopping notes." }
    }
}
