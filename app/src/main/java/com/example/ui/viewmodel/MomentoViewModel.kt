package com.example.ui.viewmodel

import android.content.Context
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.ai.VoiceAiParser
import com.example.data.model.CalendarEvent
import com.example.data.model.CalendarZoomMode
import com.example.data.model.DefaultCatalog
import com.example.data.model.EventCategory
import com.example.data.model.EventType
import com.example.data.model.MessageTemplate
import com.example.data.model.ParsedNaturalLanguageEvent
import com.example.data.preferences.ThemeMode
import com.example.data.preferences.ThemePreferences
import com.example.data.preferences.UserPreferencesState
import com.example.data.repository.EventRepository
import com.example.util.CalendarSyncHelper
import com.example.util.ReminderScheduler
import com.example.widget.MomentoAppWidgetProvider
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.YearMonth

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

sealed interface VoiceAiState {
    data object Idle : VoiceAiState
    data object Parsing : VoiceAiState
    data class Parsed(val rawText: String, val result: ParsedNaturalLanguageEvent) : VoiceAiState
    data class Error(val message: String) : VoiceAiState
}

sealed interface WishCraftState {
    data object Idle : WishCraftState
    data object Generating : WishCraftState
    data class Success(val message: String) : WishCraftState
    data class Error(val error: String) : WishCraftState
}

class MomentoViewModel(
    private val repository: EventRepository,
    private val themePreferences: ThemePreferences,
    private val voiceAiParser: VoiceAiParser,
    val currentUserId: String
) : ViewModel() {

    val eventsState: StateFlow<UiState<List<CalendarEvent>>> = repository.observeEvents(currentUserId)
        .map<List<CalendarEvent>, UiState<List<CalendarEvent>>> { list ->
            val sorted = list.sortedWith(compareBy<CalendarEvent> { it.dateIso }.thenBy { it.time24 })
            UiState.Success(sorted)
        }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            Log.w(TAG, "Error observing events", rootError)
            emit(UiState.Error(rootError.message ?: "Failed to load events from Cloud Firestore"))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = UiState.Loading
        )

    val categoriesState: StateFlow<List<EventCategory>> = repository.observeCategories(currentUserId)
        .map { customList ->
            val customByName = customList.associateBy { it.name.lowercase() }
            val merged = DefaultCatalog.builtInCategories.filter {
                it.name.lowercase() !in customByName
            } + customList
            merged
        }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            emit(DefaultCatalog.builtInCategories)
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = DefaultCatalog.builtInCategories
        )

    val templatesState: StateFlow<List<MessageTemplate>> = repository.observeTemplates(currentUserId)
        .map { customList ->
            DefaultCatalog.builtInTemplates + customList
        }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            emit(DefaultCatalog.builtInTemplates)
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = DefaultCatalog.builtInTemplates
        )

    val userPreferences: StateFlow<UserPreferencesState> = themePreferences.preferencesFlow
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = UserPreferencesState()
        )

    private val _selectedDate = MutableStateFlow(LocalDate.now())
    val selectedDate: StateFlow<LocalDate> = _selectedDate.asStateFlow()

    private val _currentYearMonth = MutableStateFlow(YearMonth.now())
    val currentYearMonth: StateFlow<YearMonth> = _currentYearMonth.asStateFlow()

    private val _zoomMode = MutableStateFlow(CalendarZoomMode.MONTH_1)
    val zoomMode: StateFlow<CalendarZoomMode> = _zoomMode.asStateFlow()

    private val _selectedCategoryFilter = MutableStateFlow<String?>(null)
    val selectedCategoryFilter: StateFlow<String?> = _selectedCategoryFilter.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _voiceAiState = MutableStateFlow<VoiceAiState>(VoiceAiState.Idle)
    val voiceAiState: StateFlow<VoiceAiState> = _voiceAiState.asStateFlow()

    private val _wishCraftState = MutableStateFlow<WishCraftState>(WishCraftState.Idle)
    val wishCraftState: StateFlow<WishCraftState> = _wishCraftState.asStateFlow()

    private val _statusBanner = MutableStateFlow<String?>(null)
    val statusBanner: StateFlow<String?> = _statusBanner.asStateFlow()

    val totalEventsCount: StateFlow<Int> = eventsState
        .map { state -> (state as? UiState.Success)?.data?.size ?: 0 }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), 0)

    val filteredEventsFlow: StateFlow<List<CalendarEvent>> = combine(
        eventsState,
        _selectedCategoryFilter
    ) { state, categoryFilter ->
        val all = (state as? UiState.Success)?.data.orEmpty()
        if (categoryFilter.isNullOrBlank()) {
            all
        } else {
            all.filter {
                it.categoryId == categoryFilter ||
                    it.categoryName.equals(categoryFilter, ignoreCase = true) ||
                    it.eventType.equals(categoryFilter, ignoreCase = true)
            }
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val searchResultsFlow: StateFlow<List<CalendarEvent>> = combine(
        eventsState,
        _searchQuery
    ) { state, query ->
        val q = query.trim().lowercase()
        val all = (state as? UiState.Success)?.data.orEmpty()
        if (q.isEmpty()) {
            emptyList()
        } else {
            all.filter {
                it.title.lowercase().contains(q) ||
                    it.contactName.lowercase().contains(q) ||
                    it.categoryName.lowercase().contains(q) ||
                    it.notes.lowercase().contains(q) ||
                    it.dateIso.contains(q)
            }
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    fun setSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun dismissBanner() {
        _statusBanner.value = null
    }

    fun showBanner(message: String) {
        _statusBanner.value = message
    }

    fun setZoomMode(mode: CalendarZoomMode) {
        _zoomMode.value = mode
    }

    /**
     * Handles pinch-to-zoom gestures:
     * zoomIn (pinch out, scale > 1) moves towards more detailed views: 12M -> 4M -> 1M -> Day Detail
     * zoomOut (pinch in, scale < 1) moves towards broader overview: Day Detail -> 1M -> 4M -> 12M
     */
    fun stepZoom(zoomIn: Boolean) {
        val current = _zoomMode.value
        val next = if (zoomIn) {
            when (current) {
                CalendarZoomMode.YEAR_12 -> CalendarZoomMode.QUARTER_4
                CalendarZoomMode.QUARTER_4 -> CalendarZoomMode.MONTH_1
                CalendarZoomMode.MONTH_1 -> CalendarZoomMode.DAY_DETAIL
                CalendarZoomMode.DAY_DETAIL -> CalendarZoomMode.DAY_DETAIL
            }
        } else {
            when (current) {
                CalendarZoomMode.DAY_DETAIL -> CalendarZoomMode.MONTH_1
                CalendarZoomMode.MONTH_1 -> CalendarZoomMode.QUARTER_4
                CalendarZoomMode.QUARTER_4 -> CalendarZoomMode.YEAR_12
                CalendarZoomMode.YEAR_12 -> CalendarZoomMode.YEAR_12
            }
        }
        _zoomMode.value = next
    }

    fun selectMonthAndExpand(yearMonth: YearMonth) {
        _currentYearMonth.value = yearMonth
        val day = _selectedDate.value.dayOfMonth.coerceAtMost(yearMonth.lengthOfMonth())
        _selectedDate.value = yearMonth.atDay(day)
        _zoomMode.value = CalendarZoomMode.MONTH_1
    }

    fun selectDate(date: LocalDate, openDayDetail: Boolean = false) {
        _selectedDate.value = date
        _currentYearMonth.value = YearMonth.from(date)
        if (openDayDetail) {
            _zoomMode.value = CalendarZoomMode.DAY_DETAIL
        }
    }

    fun navigatePeriod(forward: Boolean) {
        val delta = if (forward) 1L else -1L
        when (_zoomMode.value) {
            CalendarZoomMode.YEAR_12 -> {
                _currentYearMonth.value = _currentYearMonth.value.plusYears(delta)
            }
            CalendarZoomMode.QUARTER_4 -> {
                _currentYearMonth.value = _currentYearMonth.value.plusMonths(delta * 4)
            }
            CalendarZoomMode.MONTH_1 -> {
                val nextYm = _currentYearMonth.value.plusMonths(delta)
                _currentYearMonth.value = nextYm
                _selectedDate.value = nextYm.atDay(1)
            }
            CalendarZoomMode.DAY_DETAIL -> {
                val nextDate = _selectedDate.value.plusDays(delta)
                _selectedDate.value = nextDate
                _currentYearMonth.value = YearMonth.from(nextDate)
            }
        }
    }

    fun jumpToToday() {
        val today = LocalDate.now()
        _selectedDate.value = today
        _currentYearMonth.value = YearMonth.from(today)
    }

    fun setCategoryFilter(categoryIdOrType: String?) {
        _selectedCategoryFilter.value = if (_selectedCategoryFilter.value == categoryIdOrType) {
            null
        } else {
            categoryIdOrType
        }
    }

    fun saveEvent(
        context: Context,
        event: CalendarEvent,
        syncToGoogleCalendar: Boolean,
        onComplete: () -> Unit = {}
    ) {
        viewModelScope.launch {
            val isUpdate = event.id.isNotBlank() && event.createdAt != null
            val result = if (isUpdate) {
                repository.updateEvent(event.copy(syncedToGoogleCalendar = syncToGoogleCalendar || event.syncedToGoogleCalendar))
                    .map { event.id }
            } else {
                repository.createEvent(event.copy(syncedToGoogleCalendar = syncToGoogleCalendar))
            }

            result.onSuccess { savedId ->
                val fullEvent = event.copy(id = savedId)
                val prefs = userPreferences.value
                if (prefs.pushNotificationsEnabled) {
                    ReminderScheduler.scheduleReminderForEvent(
                        context = context,
                        event = fullEvent,
                        includeWhatsAppAction = prefs.whatsappAutoRemind
                    )
                } else {
                    ReminderScheduler.cancelReminderForEvent(context, savedId)
                }
                if (syncToGoogleCalendar) {
                    val calRes = CalendarSyncHelper.exportEventToDeviceCalendar(context, fullEvent)
                    if (calRes.isFailure) {
                        CalendarSyncHelper.launchGoogleCalendarInsertIntent(context, fullEvent)
                    } else {
                        themePreferences.recordGoogleCalendarSyncTimestamp()
                    }
                }
                themePreferences.recordCloudSyncTimestamp()
                refreshHomeWidget(context)
                _statusBanner.value = if (isUpdate) {
                    "Updated \"${event.title}\" & backed up to Cloud!"
                } else {
                    "Saved \"${event.title}\" with reminders & Cloud backup!"
                }
                onComplete()
            }.onFailure { err ->
                _statusBanner.value = "Could not save event: ${err.localizedMessage}"
            }
        }
    }

    fun toggleTaskCompleted(context: Context, event: CalendarEvent) {
        viewModelScope.launch {
            repository.toggleEventCompleted(event).onSuccess {
                refreshHomeWidget(context)
            }
        }
    }

    fun deleteEvent(context: Context, eventId: String) {
        viewModelScope.launch {
            repository.deleteEvent(eventId).onSuccess {
                ReminderScheduler.cancelReminderForEvent(context, eventId)
                refreshHomeWidget(context)
                _statusBanner.value = "Event removed from Calendar & Cloud."
            }
        }
    }

    fun addCustomCategory(name: String, colorHex: String, iconName: String) {
        viewModelScope.launch {
            repository.createCategory(
                EventCategory(
                    userId = currentUserId,
                    name = name,
                    colorHex = colorHex,
                    iconName = iconName
                )
            ).onSuccess {
                _statusBanner.value = "Category \"$name\" created!"
            }.onFailure { e ->
                _statusBanner.value = "Failed to create category: ${e.localizedMessage}"
            }
        }
    }

    fun deleteCustomCategory(categoryId: String) {
        viewModelScope.launch {
            repository.deleteCategory(categoryId)
        }
    }

    fun addCustomTemplate(title: String, eventType: EventType, messageBody: String) {
        viewModelScope.launch {
            repository.createTemplate(
                MessageTemplate(
                    userId = currentUserId,
                    title = title,
                    eventType = eventType.name,
                    messageBody = messageBody
                )
            ).onSuccess {
                _statusBanner.value = "WhatsApp template \"$title\" saved to Cloud!"
            }.onFailure { e ->
                _statusBanner.value = "Failed to save template: ${e.localizedMessage}"
            }
        }
    }

    fun deleteCustomTemplate(templateId: String) {
        viewModelScope.launch {
            repository.deleteTemplate(templateId)
        }
    }

    fun parseVoiceNaturalLanguage(utterance: String) {
        if (utterance.isBlank()) return
        viewModelScope.launch {
            _voiceAiState.value = VoiceAiState.Parsing
            val result = voiceAiParser.parseNaturalLanguageToEvent(
                utterance = utterance,
                referenceDate = _selectedDate.value
            )
            result.onSuccess { parsed ->
                _voiceAiState.value = VoiceAiState.Parsed(utterance, parsed)
            }.onFailure { err ->
                _voiceAiState.value = VoiceAiState.Error(err.localizedMessage ?: "Failed to parse voice command")
            }
        }
    }

    fun resetVoiceAiState() {
        _voiceAiState.value = VoiceAiState.Idle
    }

    fun craftAiWhatsAppWish(
        recipientName: String,
        eventType: EventType,
        tone: String,
        extraDetails: String
    ) {
        viewModelScope.launch {
            _wishCraftState.value = WishCraftState.Generating
            val res = voiceAiParser.craftPersonalizedWhatsAppWish(
                recipientName = recipientName,
                eventType = eventType,
                tone = tone,
                extraDetails = extraDetails
            )
            res.onSuccess { msg ->
                _wishCraftState.value = WishCraftState.Success(msg)
            }.onFailure { err ->
                _wishCraftState.value = WishCraftState.Error(err.localizedMessage ?: "Failed to generate wish")
            }
        }
    }

    fun resetWishCraftState() {
        _wishCraftState.value = WishCraftState.Idle
    }

    fun importFromGoogleCalendar(context: Context) {
        viewModelScope.launch {
            val res = CalendarSyncHelper.importDeviceCalendarEvents(context, currentUserId)
            res.onSuccess { importedList ->
                if (importedList.isEmpty()) {
                    _statusBanner.value = "Connected to Google Calendar! No new device events found in the next 12 months."
                    themePreferences.recordGoogleCalendarSyncTimestamp()
                } else {
                    val existingTitles = (eventsState.value as? UiState.Success)?.data
                        .orEmpty()
                        .map { "${it.title.lowercase()}_${it.dateIso}" }
                        .toSet()

                    var added = 0
                    for (item in importedList) {
                        val key = "${item.title.lowercase()}_${item.dateIso}"
                        if (key !in existingTitles) {
                            repository.createEvent(item)
                            added++
                        }
                    }
                    themePreferences.recordGoogleCalendarSyncTimestamp()
                    themePreferences.recordCloudSyncTimestamp()
                    refreshHomeWidget(context)
                    _statusBanner.value = "Synced $added new events from Google Calendar to WishDay Calendar!"
                }
            }.onFailure { err ->
                _statusBanner.value = "Calendar sync note: ${err.localizedMessage}"
            }
        }
    }

    fun syncAllEventsToGoogleCalendar(context: Context) {
        viewModelScope.launch {
            val allEvents = (eventsState.value as? UiState.Success)?.data.orEmpty()
            if (allEvents.isEmpty()) {
                _statusBanner.value = "No events to export yet. Add a birthday, anniversary, or event first!"
                return@launch
            }
            var syncedCount = 0
            for (ev in allEvents.filter { !it.syncedToGoogleCalendar }) {
                val res = CalendarSyncHelper.exportEventToDeviceCalendar(context, ev)
                if (res.isSuccess) {
                    repository.updateEvent(ev.copy(syncedToGoogleCalendar = true))
                    syncedCount++
                }
            }
            themePreferences.recordGoogleCalendarSyncTimestamp()
            if (syncedCount > 0) {
                _statusBanner.value = "Exported $syncedCount events directly to Google Calendar!"
            } else {
                // Open the next upcoming event in Google Calendar insert intent as fallback
                val first = allEvents.first()
                CalendarSyncHelper.launchGoogleCalendarInsertIntent(context, first)
                _statusBanner.value = "Opened Google Calendar to save \"${first.title}\"!"
            }
        }
    }

    fun verifyCloudBackupNow(context: Context) {
        viewModelScope.launch {
            val res = repository.getUserEventsOnce(currentUserId)
            res.onSuccess { list ->
                themePreferences.recordCloudSyncTimestamp()
                refreshHomeWidget(context)
                _statusBanner.value = "Cloud Backup Verified: ${list.size} events safely synced in Cloud Firestore!"
            }.onFailure { err ->
                _statusBanner.value = "Cloud Backup check failed: ${err.localizedMessage}"
            }
        }
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch {
            themePreferences.setThemeMode(mode)
        }
    }

    fun setWhatsappAutoRemind(enabled: Boolean) {
        viewModelScope.launch {
            themePreferences.setWhatsappAutoRemind(enabled)
        }
    }

    fun setPushNotificationsEnabled(enabled: Boolean) {
        viewModelScope.launch {
            themePreferences.setPushNotificationsEnabled(enabled)
        }
    }

    fun seedSampleCelebrations(context: Context) {
        viewModelScope.launch {
            val today = LocalDate.now()
            val samples = listOf(
                CalendarEvent(
                    userId = currentUserId,
                    title = "Priya's Birthday",
                    dateIso = today.plusDays(2).toString(),
                    time24 = "09:00",
                    eventType = EventType.BIRTHDAY.name,
                    categoryId = "cat_birthday",
                    categoryName = "Birthday",
                    colorHex = "#FF6B7A",
                    notes = "Order Belgian chocolate cake & send morning WhatsApp wish",
                    contactName = "Priya Sharma",
                    contactPhone = "+15552345678",
                    whatsappTemplate = "Happy Birthday, {name}! 🎂✨ Wishing you a joyful year ahead!",
                    whatsappReminderEnabled = true,
                    reminderDaysBefore = 1L,
                    recurringYearly = true,
                    originYear = 1998L
                ),
                CalendarEvent(
                    userId = currentUserId,
                    title = "Rahul & Neha Wedding Anniversary",
                    dateIso = today.plusDays(5).toString(),
                    time24 = "19:30",
                    eventType = EventType.ANNIVERSARY.name,
                    categoryId = "cat_anniversary",
                    categoryName = "Anniversary",
                    colorHex = "#FFD166",
                    notes = "Rooftop dinner reservation & bouquet delivery",
                    contactName = "Rahul & Neha",
                    contactPhone = "+15558765432",
                    whatsappTemplate = "Happy Anniversary, {name}! 💍🥂 Cheers to many more years of happiness!",
                    whatsappReminderEnabled = true,
                    reminderDaysBefore = 1L,
                    recurringYearly = true,
                    originYear = 2020L
                ),
                CalendarEvent(
                    userId = currentUserId,
                    title = "Product Launch Milestone Review",
                    dateIso = today.toString(),
                    time24 = "14:00",
                    eventType = EventType.EVENT.name,
                    categoryId = "cat_work",
                    categoryName = "Work & Milestone",
                    colorHex = "#60A5FA",
                    notes = "Review Q4 roadmap & sync calendar invites",
                    contactName = "Design Team",
                    contactPhone = "",
                    whatsappTemplate = "Hi {name}! Quick reminder for {event} today at {time}.",
                    whatsappReminderEnabled = true,
                    reminderDaysBefore = 0L,
                    recurringYearly = false,
                    originYear = 0L
                ),
                CalendarEvent(
                    userId = currentUserId,
                    title = "Send Holiday Gift Hampers",
                    dateIso = today.toString(),
                    time24 = "17:00",
                    eventType = EventType.TASK.name,
                    categoryId = "cat_task",
                    categoryName = "Daily Task",
                    colorHex = "#B398FF",
                    notes = "Confirm courier tracking numbers for family",
                    contactName = "",
                    contactPhone = "",
                    whatsappTemplate = "",
                    whatsappReminderEnabled = false,
                    reminderDaysBefore = 0L,
                    recurringYearly = false,
                    originYear = 0L
                )
            )
            for (sample in samples) {
                repository.createEvent(sample)
            }
            themePreferences.recordCloudSyncTimestamp()
            refreshHomeWidget(context)
            _statusBanner.value = "Added 4 starter birthdays, anniversaries & tasks to your calendar!"
        }
    }

    fun refreshHomeWidget(context: Context) {
        val currentList = (eventsState.value as? UiState.Success)?.data.orEmpty()
        val upcoming = com.example.data.model.filterUpcomingEvents(currentList).take(3)
        MomentoAppWidgetProvider.pushEventsToWidget(context, upcoming.ifEmpty { currentList.take(3) })
    }

    companion object {
        private const val TAG = "MomentoViewModel"
    }
}
