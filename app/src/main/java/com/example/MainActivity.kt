package com.example

import android.Manifest
import android.content.Intent
import android.graphics.Color as AndroidColor
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.DisposableEffect
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Event
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.ai.VoiceAiParser
import com.example.data.model.CalendarEvent
import com.example.data.model.CalendarZoomMode
import com.example.data.model.DefaultCatalog
import com.example.data.model.EventType
import com.example.data.preferences.ThemeMode
import com.example.data.preferences.ThemePreferences
import com.example.data.repository.EventRepository
import com.example.ui.auth.AuthScreen
import com.example.ui.auth.signOut
import com.example.ui.components.AddEditEventSheet
import com.example.ui.components.DetailedEventCard
import com.example.ui.components.MultiZoomCalendarSection
import com.example.ui.components.VoiceAiEntrySheet
import com.example.ui.screens.CelebrationsAndCategoriesScreen
import com.example.ui.screens.SyncCloudAndWidgetScreen
import com.example.ui.screens.WhatsAppTemplatesHubScreen
import com.example.ui.theme.ChampagneGold
import com.example.ui.theme.MintEvent
import com.example.ui.theme.MomentoOrbitTheme
import com.example.ui.viewmodel.MomentoViewModel
import com.example.ui.viewmodel.UiState
import com.example.util.ReminderScheduler
import com.example.util.WhatsAppHelper
import com.example.util.configureAppCheck
import com.example.widget.MomentoAppWidgetProvider
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.callbackFlow

internal fun FirebaseAuth.authStateFlow(): Flow<FirebaseUser?> = callbackFlow {
    val listener = FirebaseAuth.AuthStateListener { auth ->
        trySend(auth.currentUser)
    }
    addAuthStateListener(listener)
    awaitClose { removeAuthStateListener(listener) }
}

class MainActivity : ComponentActivity() {
    private val widgetActionFlow = MutableStateFlow<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // STEP 1: Mandatory App Check configuration with launch intent before any UI or Firebase calls
        configureAppCheck(this, intent)

        enableEdgeToEdge()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            window.isNavigationBarContrastEnforced = false
        }

        widgetActionFlow.value = intent?.getStringExtra(MomentoAppWidgetProvider.EXTRA_WIDGET_ACTION)

        setContent {
            val themePrefs = remember { ThemePreferences(applicationContext) }
            val prefsState by themePrefs.preferencesFlow.collectAsStateWithLifecycle(
                initialValue = com.example.data.preferences.UserPreferencesState()
            )
            val pendingWidgetAction by widgetActionFlow.collectAsStateWithLifecycle()
            val systemDark = isSystemInDarkTheme()
            val useDark = when (prefsState.themeMode) {
                ThemeMode.DARK -> true
                ThemeMode.LIGHT -> false
                ThemeMode.SYSTEM -> systemDark
            }

            DisposableEffect(useDark) {
                val style = if (useDark) {
                    SystemBarStyle.dark(AndroidColor.TRANSPARENT)
                } else {
                    SystemBarStyle.light(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT)
                }
                enableEdgeToEdge(
                    statusBarStyle = style,
                    navigationBarStyle = style
                )
                onDispose {}
            }

            MomentoOrbitTheme(themeMode = prefsState.themeMode) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    AppNavigation(
                        initialWidgetAction = pendingWidgetAction,
                        onWidgetActionConsumed = { widgetActionFlow.value = null }
                    )
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        widgetActionFlow.value = intent.getStringExtra(MomentoAppWidgetProvider.EXTRA_WIDGET_ACTION)
    }
}

@Composable
fun AppNavigation(
    auth: FirebaseAuth = Firebase.auth,
    initialWidgetAction: String? = null,
    onWidgetActionConsumed: () -> Unit = {}
) {
    val currentUser by auth.authStateFlow().collectAsStateWithLifecycle(initialValue = auth.currentUser)
    val user = currentUser

    if (user == null) {
        AuthScreen(
            onAuthSuccess = { /* AuthStateListener automatically updates currentUser */ }
        )
    } else {
        val uid = user.uid
        key(uid) {
            MainFeatureScreen(
                currentUserId = uid,
                initialWidgetAction = initialWidgetAction,
                onWidgetActionConsumed = onWidgetActionConsumed
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainFeatureScreen(
    currentUserId: String,
    initialWidgetAction: String? = null,
    onWidgetActionConsumed: () -> Unit = {}
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val viewModel: MomentoViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                MomentoViewModel(
                    repository = EventRepository(db),
                    themePreferences = ThemePreferences(app),
                    voiceAiParser = VoiceAiParser(),
                    currentUserId = currentUserId
                )
            }
        }
    )

    val eventsUiState by viewModel.eventsState.collectAsStateWithLifecycle()
    val filteredEvents by viewModel.filteredEventsFlow.collectAsStateWithLifecycle()
    val totalEventsCount by viewModel.totalEventsCount.collectAsStateWithLifecycle()
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val searchResults by viewModel.searchResultsFlow.collectAsStateWithLifecycle()
    val categories by viewModel.categoriesState.collectAsStateWithLifecycle()
    val templates by viewModel.templatesState.collectAsStateWithLifecycle()
    val userPrefs by viewModel.userPreferences.collectAsStateWithLifecycle()
    val selectedDate by viewModel.selectedDate.collectAsStateWithLifecycle()
    val currentYearMonth by viewModel.currentYearMonth.collectAsStateWithLifecycle()
    val zoomMode by viewModel.zoomMode.collectAsStateWithLifecycle()
    val selectedCategoryFilter by viewModel.selectedCategoryFilter.collectAsStateWithLifecycle()
    val voiceAiState by viewModel.voiceAiState.collectAsStateWithLifecycle()
    val wishCraftState by viewModel.wishCraftState.collectAsStateWithLifecycle()
    val statusBanner by viewModel.statusBanner.collectAsStateWithLifecycle()

    var currentTab by rememberSaveable { mutableIntStateOf(0) }
    var showAddEditModal by rememberSaveable { mutableStateOf(false) }
    var editingEvent by remember { mutableStateOf<CalendarEvent?>(null) }
    var showVoiceAiModal by rememberSaveable { mutableStateOf(false) }
    var isSearchOpen by rememberSaveable { mutableStateOf(false) }
    var pendingDeleteEventId by remember { mutableStateOf<String?>(null) }

    val scrollState = rememberScrollState()

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { /* Handled gracefully */ }

    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    LaunchedEffect(initialWidgetAction) {
        if (initialWidgetAction == MomentoAppWidgetProvider.ACTION_OPEN_ADD) {
            editingEvent = null
            showAddEditModal = true
            onWidgetActionConsumed()
        } else if (initialWidgetAction == MomentoAppWidgetProvider.ACTION_OPEN_VOICE) {
            showVoiceAiModal = true
            onWidgetActionConsumed()
        }
    }

    // Reset scroll cleanly when switching tabs
    LaunchedEffect(currentTab) {
        scrollState.scrollTo(0)
    }

    // Auto-dismiss status banner after 4s
    LaunchedEffect(statusBanner) {
        if (statusBanner != null) {
            delay(4000L)
            viewModel.dismissBanner()
        }
    }

    // BackHandler for search bar, secondary tabs, or zoomed-in day view
    BackHandler(enabled = isSearchOpen || currentTab != 0 || zoomMode != CalendarZoomMode.MONTH_1) {
        when {
            isSearchOpen -> {
                isSearchOpen = false
                viewModel.setSearchQuery("")
            }
            currentTab != 0 -> currentTab = 0
            else -> viewModel.setZoomMode(CalendarZoomMode.MONTH_1)
        }
    }

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            TopAppBar(
                title = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Image(
                            painter = painterResource(
                                id = R.drawable.ic_daykith_logo
                            ),
                            contentDescription = "Eventos Logo",
                            modifier = Modifier
                                .size(34.dp)
                                .clip(RoundedCornerShape(10.dp))
                        )
                        Column {
                            Text(
                                text = "Eventos",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = when (currentTab) {
                                    0 -> "Calendar · $totalEventsCount saved"
                                    1 -> "Events, Birthdays & Anniversaries"
                                    2 -> "WhatsApp Wishes & AI"
                                    else -> "Sync, Cloud & Settings"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                },
                actions = {
                    IconButton(
                        onClick = {
                            isSearchOpen = !isSearchOpen
                            if (!isSearchOpen) viewModel.setSearchQuery("")
                        },
                        modifier = Modifier.testTag("top_bar_search_button")
                    ) {
                        Icon(
                            imageVector = if (isSearchOpen) Icons.Default.Close else Icons.Default.Search,
                            contentDescription = if (isSearchOpen) "Close Search" else "Search Events",
                            tint = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    IconButton(
                        onClick = { showVoiceAiModal = true },
                        modifier = Modifier.testTag("top_bar_voice_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Mic,
                            contentDescription = "Voice Natural Language Entry",
                            tint = MintEvent
                        )
                    }
                    IconButton(
                        onClick = {
                            val nextTheme = when (userPrefs.themeMode) {
                                ThemeMode.DARK -> ThemeMode.LIGHT
                                ThemeMode.LIGHT -> ThemeMode.DARK
                                ThemeMode.SYSTEM -> ThemeMode.DARK
                            }
                            viewModel.setThemeMode(nextTheme)
                        },
                        modifier = Modifier.testTag("top_bar_theme_toggle")
                    ) {
                        Icon(
                            imageVector = if (userPrefs.themeMode == ThemeMode.DARK) {
                                Icons.Default.LightMode
                            } else {
                                Icons.Default.DarkMode
                            },
                            contentDescription = "Toggle Dark/Light Theme",
                            tint = ChampagneGold
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                    scrolledContainerColor = MaterialTheme.colorScheme.background
                )
            )
        },
        bottomBar = {
            NavigationBar(
                containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                tonalElevation = 2.dp
            ) {
                NavigationBarItem(
                    selected = currentTab == 0,
                    onClick = { currentTab = 0 },
                    icon = { Icon(Icons.Default.CalendarMonth, contentDescription = null) },
                    label = { Text("Calendar") },
                    modifier = Modifier.testTag("nav_tab_calendar")
                )
                NavigationBarItem(
                    selected = currentTab == 1,
                    onClick = { currentTab = 1 },
                    icon = { Icon(Icons.Default.Event, contentDescription = null) },
                    label = { Text("Event") },
                    modifier = Modifier.testTag("nav_tab_celebrations")
                )
                NavigationBarItem(
                    selected = currentTab == 2,
                    onClick = { currentTab = 2 },
                    icon = { Icon(Icons.AutoMirrored.Filled.Chat, contentDescription = null) },
                    label = { Text("Wishes") },
                    modifier = Modifier.testTag("nav_tab_whatsapp")
                )
                NavigationBarItem(
                    selected = currentTab == 3,
                    onClick = { currentTab = 3 },
                    icon = { Icon(Icons.Default.CloudSync, contentDescription = null) },
                    label = { Text("Cloud") },
                    modifier = Modifier.testTag("nav_tab_sync")
                )
            }
        },
        floatingActionButton = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                SmallFloatingActionButton(
                    onClick = { showVoiceAiModal = true },
                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                    shape = CircleShape,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("fab_voice_entry")
                ) {
                    Icon(
                        imageVector = Icons.Default.Mic,
                        contentDescription = "Speak to Add Event",
                        modifier = Modifier.size(22.dp)
                    )
                }

                ExtendedFloatingActionButton(
                    onClick = {
                        editingEvent = null
                        showAddEditModal = true
                    },
                    icon = { Icon(Icons.Default.Add, contentDescription = "Add Event") },
                    text = { Text("Add Event", fontWeight = FontWeight.Bold) },
                    shape = RoundedCornerShape(16.dp),
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("fab_add_event")
                )
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(scrollState)
        ) {
            // Global Instant Search Bar
            AnimatedVisibility(
                visible = isSearchOpen,
                enter = fadeIn(),
                exit = fadeOut()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { viewModel.setSearchQuery(it) },
                        placeholder = { Text("Search birthdays, contacts, notes, dates...") },
                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                        trailingIcon = {
                            if (searchQuery.isNotEmpty()) {
                                IconButton(onClick = { viewModel.setSearchQuery("") }) {
                                    Icon(Icons.Default.Close, contentDescription = "Clear search")
                                }
                            }
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("global_search_input")
                    )

                    if (searchQuery.isNotBlank()) {
                        if (searchResults.isEmpty()) {
                            Text(
                                text = "No events match \"$searchQuery\"",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp)
                            )
                        } else {
                            Text(
                                text = "${searchResults.size} matching result(s)",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Bold
                            )
                            searchResults.forEach { ev ->
                                DetailedEventCard(
                                    event = ev,
                                    onEdit = {
                                        editingEvent = ev
                                        showAddEditModal = true
                                    },
                                    onDelete = { pendingDeleteEventId = ev.id },
                                    onToggleCompleted = { viewModel.toggleTaskCompleted(context, ev) },
                                    onSendWhatsAppWish = {
                                        val msg = DefaultCatalog.formatTemplate(
                                            ev.whatsappTemplate.ifBlank {
                                                DefaultCatalog.builtInTemplates.first().messageBody
                                            },
                                            ev
                                        )
                                        WhatsAppHelper.sendWhatsAppWish(context, ev.contactPhone, msg)
                                    },
                                    onSendWhatsAppReminder = {
                                        WhatsAppHelper.sendWhatsAppSelfReminder(context, ev)
                                    },
                                    onTestPush = {
                                        ReminderScheduler.triggerInstantNotificationPreview(
                                            context,
                                            ev,
                                            includeWhatsAppAction = userPrefs.whatsappAutoRemind
                                        )
                                        viewModel.showBanner("Sent push alert for \"${ev.title}\"!")
                                    }
                                )
                            }
                        }
                    }
                }
            }

            // Floating Status Banner with icon & auto-dismiss
            AnimatedVisibility(visible = statusBanner != null) {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 6.dp),
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.primaryContainer
                    )
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.CheckCircle,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = statusBanner ?: "",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(
                            onClick = { viewModel.dismissBanner() },
                            modifier = Modifier.size(28.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Dismiss Banner",
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }

            if (!isSearchOpen || searchQuery.isBlank()) {
                when (val state = eventsUiState) {
                    is UiState.Loading -> {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 64.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator()
                        }
                    }
                    is UiState.Error -> {
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            shape = RoundedCornerShape(18.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.errorContainer
                            )
                        ) {
                            Text(
                                text = state.message,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.padding(16.dp)
                            )
                        }
                    }
                    is UiState.Success -> {
                        when (currentTab) {
                            0 -> MultiZoomCalendarSection(
                                zoomMode = zoomMode,
                                currentYearMonth = currentYearMonth,
                                selectedDate = selectedDate,
                                events = filteredEvents,
                                totalEventsCount = state.data.size,
                                categories = categories,
                                selectedCategoryFilter = selectedCategoryFilter,
                                onSelectCategoryFilter = { viewModel.setCategoryFilter(it) },
                                onZoomModeChange = { viewModel.setZoomMode(it) },
                                onStepZoom = { viewModel.stepZoom(it) },
                                onNavigatePeriod = { viewModel.navigatePeriod(it) },
                                onJumpToToday = { viewModel.jumpToToday() },
                                onSelectMonthAndExpand = { viewModel.selectMonthAndExpand(it) },
                                onSelectDate = { date, openDay -> viewModel.selectDate(date, openDay) },
                                onAddEventForDate = { date ->
                                    viewModel.selectDate(date, false)
                                    editingEvent = null
                                    showAddEditModal = true
                                },
                                onEditEvent = { ev ->
                                    editingEvent = ev
                                    showAddEditModal = true
                                },
                                onDeleteEvent = { id -> pendingDeleteEventId = id },
                                onToggleTaskCompleted = { ev -> viewModel.toggleTaskCompleted(context, ev) },
                                onSendWhatsAppWish = { ev ->
                                    val msg = DefaultCatalog.formatTemplate(
                                        ev.whatsappTemplate.ifBlank {
                                            DefaultCatalog.builtInTemplates.first().messageBody
                                        },
                                        ev
                                    )
                                    WhatsAppHelper.sendWhatsAppWish(context, ev.contactPhone, msg)
                                },
                                onSendWhatsAppReminder = { ev ->
                                    WhatsAppHelper.sendWhatsAppSelfReminder(context, ev)
                                },
                                onTestPushNotification = { ev ->
                                    ReminderScheduler.triggerInstantNotificationPreview(
                                        context,
                                        ev,
                                        includeWhatsAppAction = userPrefs.whatsappAutoRemind
                                    )
                                    viewModel.showBanner("Sent push alert for \"${ev.title}\"!")
                                },
                                onSeedSampleData = { viewModel.seedSampleCelebrations(context) }
                            )

                            1 -> CelebrationsAndCategoriesScreen(
                                events = state.data,
                                categories = categories,
                                onCreateCategory = { name, hex ->
                                    viewModel.addCustomCategory(name, hex, "label")
                                },
                                onDeleteCategory = { id -> viewModel.deleteCustomCategory(id) },
                                onEditEvent = { ev ->
                                    editingEvent = ev
                                    showAddEditModal = true
                                },
                                onDeleteEvent = { id -> pendingDeleteEventId = id },
                                onToggleCompleted = { ev -> viewModel.toggleTaskCompleted(context, ev) },
                                onSendWhatsAppWish = { ev ->
                                    val msg = DefaultCatalog.formatTemplate(
                                        ev.whatsappTemplate.ifBlank {
                                            DefaultCatalog.builtInTemplates.first().messageBody
                                        },
                                        ev
                                    )
                                    WhatsAppHelper.sendWhatsAppWish(context, ev.contactPhone, msg)
                                },
                                onSendWhatsAppReminder = { ev ->
                                    WhatsAppHelper.sendWhatsAppSelfReminder(context, ev)
                                },
                                onTestPushNotification = { ev ->
                                    ReminderScheduler.triggerInstantNotificationPreview(
                                        context,
                                        ev,
                                        includeWhatsAppAction = userPrefs.whatsappAutoRemind
                                    )
                                    viewModel.showBanner("Triggered push reminder for \"${ev.title}\"!")
                                }
                            )

                            2 -> WhatsAppTemplatesHubScreen(
                                events = state.data,
                                templates = templates,
                                wishCraftState = wishCraftState,
                                onCraftAiWish = { name, occ, tone, extra ->
                                    viewModel.craftAiWhatsAppWish(name, occ, tone, extra)
                                },
                                onSaveCustomTemplate = { title, type, body ->
                                    viewModel.addCustomTemplate(title, type, body)
                                },
                                onDeleteCustomTemplate = { id ->
                                    viewModel.deleteCustomTemplate(id)
                                },
                                onShowBanner = { msg -> viewModel.showBanner(msg) }
                            )

                            3 -> SyncCloudAndWidgetScreen(
                                events = state.data,
                                categories = categories,
                                templates = templates,
                                userPreferences = userPrefs,
                                onImportGoogleCalendar = { viewModel.importFromGoogleCalendar(context) },
                                onExportAllToGoogleCalendar = { viewModel.syncAllEventsToGoogleCalendar(context) },
                                onVerifyCloudBackup = { viewModel.verifyCloudBackupNow(context) },
                                onRefreshWidget = {
                                    viewModel.refreshHomeWidget(context)
                                    viewModel.showBanner("Home widget synced with latest upcoming events!")
                                },
                                onThemeModeChange = { viewModel.setThemeMode(it) },
                                onPushToggle = { viewModel.setPushNotificationsEnabled(it) },
                                onWhatsAppRemindToggle = { viewModel.setWhatsappAutoRemind(it) },
                                onTestPushNotification = {
                                    val sampleEvent = state.data.firstOrNull() ?: CalendarEvent(
                                        title = "Priya's Birthday",
                                        dateIso = selectedDate.toString(),
                                        time24 = "09:00",
                                        eventType = EventType.BIRTHDAY.name,
                                        categoryName = "Birthday",
                                        contactName = "Priya",
                                        whatsappTemplate = "Happy Birthday Priya! 🎂✨"
                                    )
                                    ReminderScheduler.triggerInstantNotificationPreview(
                                        context,
                                        sampleEvent,
                                        includeWhatsAppAction = userPrefs.whatsappAutoRemind
                                    )
                                    viewModel.showBanner("Sent live push notification preview!")
                                },
                                onOpenAddEvent = {
                                    editingEvent = null
                                    showAddEditModal = true
                                },
                                onOpenVoiceEntry = { showVoiceAiModal = true },
                                onSignOut = {
                                    signOut(credentialManager = credentialManager, scope = scope)
                                },
                                onShowBanner = { msg -> viewModel.showBanner(msg) }
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(84.dp))
        }
    }

    // Delete Confirmation Dialog (prevents accidental deletion)
    if (pendingDeleteEventId != null) {
        AlertDialog(
            onDismissRequest = { pendingDeleteEventId = null },
            title = { Text("Delete this entry?", fontWeight = FontWeight.Bold) },
            text = { Text("This will remove the event and its scheduled reminder from your calendar and Cloud Firestore.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        pendingDeleteEventId?.let { viewModel.deleteEvent(context, it) }
                        pendingDeleteEventId = null
                    },
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
                ) {
                    Text("Delete", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteEventId = null }) {
                    Text("Cancel")
                }
            }
        )
    }

    if (showAddEditModal) {
        val currentSavedEvents = (eventsUiState as? UiState.Success)?.data.orEmpty()
        AddEditEventSheet(
            initialDate = selectedDate,
            existingEvent = editingEvent,
            categories = categories,
            templates = templates,
            savedEvents = currentSavedEvents,
            onDismiss = {
                showAddEditModal = false
                editingEvent = null
            },
            onCreateCustomCategory = { name, hex ->
                viewModel.addCustomCategory(name, hex, "label")
            },
            onSaveEvent = { event, syncGoogle ->
                viewModel.saveEvent(context, event, syncGoogle) {
                    showAddEditModal = false
                    editingEvent = null
                }
            }
        )
    }

    if (showVoiceAiModal) {
        VoiceAiEntrySheet(
            voiceAiState = voiceAiState,
            categories = categories,
            onDismiss = {
                showVoiceAiModal = false
                viewModel.resetVoiceAiState()
            },
            onParseUtterance = { text ->
                viewModel.parseVoiceNaturalLanguage(text)
            },
            onConfirmParsedEvent = { parsedEvent ->
                viewModel.saveEvent(context, parsedEvent, syncToGoogleCalendar = false) {
                    showVoiceAiModal = false
                    viewModel.resetVoiceAiState()
                }
            },
            onResetVoiceState = { viewModel.resetVoiceAiState() }
        )
    }
}
