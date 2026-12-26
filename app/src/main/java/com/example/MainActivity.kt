package com.example

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.EventBusy
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Newspaper
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Newspaper
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.TextButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.core.database.UserPreferences
import com.example.core.firebase.signOutWithCleanup
import com.example.core.i18n.AppStrings
import com.example.core.i18n.LocalAppStrings
import com.example.core.util.DocumentActions
import com.example.feature.auth.AuthScreen
import com.example.feature.epaper.model.ReadingPreset
import com.example.feature.epaper.ui.EpaperScreen
import com.example.feature.home.HomeScreen
import com.example.feature.home.LibraryScreen
import com.example.feature.home.MainViewModel
import com.example.feature.home.SettingsScreen
import com.example.feature.reader.ReaderViewModel
import com.example.feature.reader.ui.PdfReaderScreen
import com.example.ui.theme.QalamReaderTheme
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth

private object Routes {
    const val HOME = "home"
    const val EPAPER = "epaper"
    const val LIBRARY = "library"
    const val SETTINGS = "settings"
    const val READER = "reader/{docId}"

    fun readerRoute(docId: String): String = "reader/${Uri.encode(docId)}"
}

private data class NavDestinationItem(
    val route: String,
    val labelOf: (AppStrings) -> String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String,
)

private val TopDestinations = listOf(
    NavDestinationItem(Routes.HOME, { it.navHome }, Icons.Rounded.Home, Icons.Outlined.Home, "nav_home"),
    NavDestinationItem(Routes.EPAPER, { it.navEpaper }, Icons.Rounded.Newspaper, Icons.Outlined.Newspaper, "nav_epaper"),
    NavDestinationItem(Routes.LIBRARY, { it.navLibrary }, Icons.Rounded.Folder, Icons.Outlined.Folder, "nav_library"),
    NavDestinationItem(Routes.SETTINGS, { it.navSettings }, Icons.Rounded.Settings, Icons.Outlined.Settings, "nav_settings"),
)

class MainActivity : ComponentActivity() {
    private var incomingPdfUri by mutableStateOf<Uri?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        handleIncomingIntent(intent)

        val appContainer = (application as QalamApplication).container

        setContent {
            val prefs by appContainer.preferencesRepository.preferencesFlow
                .collectAsStateWithLifecycle(initialValue = UserPreferences())
            var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }

            DisposableEffect(Unit) {
                val listener = FirebaseAuth.AuthStateListener { auth ->
                    currentUser = auth.currentUser
                }
                Firebase.auth.addAuthStateListener(listener)
                onDispose { Firebase.auth.removeAuthStateListener(listener) }
            }

            QalamReaderTheme(
                darkTheme = prefs.darkMode,
                readingPreset = prefs.readingPreset,
                appLanguage = prefs.appLanguage,
            ) {
                val activeUser = currentUser
                if (activeUser == null) {
                    AuthScreen(
                        onAuthSuccess = { currentUser = Firebase.auth.currentUser },
                    )
                } else {
                    val uid = activeUser.uid
                    key(uid) {
                        val mainViewModel: MainViewModel = viewModel(
                            key = "main_$uid",
                            factory = MainViewModel.Factory(applicationContext, appContainer),
                        )
                        QalamRootApp(
                            appContainer = appContainer,
                            mainViewModel = mainViewModel,
                            userDisplayLabel = activeUser.displayName
                                ?: activeUser.email
                                ?: uid.take(8),
                            incomingPdfUri = incomingPdfUri,
                            onConsumeIncomingUri = { incomingPdfUri = null },
                        )
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIncomingIntent(intent)
    }

    private fun handleIncomingIntent(intent: Intent?) {
        if (intent?.action == Intent.ACTION_VIEW && intent.data != null) {
            incomingPdfUri = intent.data
        }
    }
}

@Composable
private fun QalamRootApp(
    appContainer: AppContainer,
    mainViewModel: MainViewModel,
    userDisplayLabel: String,
    incomingPdfUri: Uri?,
    onConsumeIncomingUri: () -> Unit,
) {
    val navController = rememberNavController()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val uiState by mainViewModel.uiState.collectAsStateWithLifecycle()
    val cloudSyncState by mainViewModel.cloudSyncState.collectAsStateWithLifecycle()
    val openDocEvent by mainViewModel.openReaderDocId.collectAsStateWithLifecycle()
    val notFoundNotice by mainViewModel.notFoundNotice.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val strings = LocalAppStrings.current

    val pdfPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            mainViewModel.importAndOpenPdfUri(uri, sourceType = "SAF")
        }
    }

    LaunchedEffect(incomingPdfUri) {
        if (incomingPdfUri != null) {
            mainViewModel.importAndOpenPdfUri(incomingPdfUri, sourceType = "INTENT")
            onConsumeIncomingUri()
        }
    }

    LaunchedEffect(openDocEvent) {
        val docId = openDocEvent ?: return@LaunchedEffect
        navController.navigate(Routes.readerRoute(docId)) {
            launchSingleTop = true
        }
        mainViewModel.consumeOpenReaderEvent()
    }

    LaunchedEffect(uiState.statusMessage) {
        val msg = uiState.statusMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg)
        mainViewModel.clearStatusMessage()
    }

    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route
    val showTopLevelChrome = currentRoute in TopDestinations.map { it.route }

    fun navigateTop(route: String) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isExpanded = maxWidth >= 840.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            bottomBar = {
                if (showTopLevelChrome && !isExpanded) {
                    NavigationBar(containerColor = MaterialTheme.colorScheme.surfaceContainerLow) {
                        TopDestinations.forEach { dest ->
                            val selected = currentRoute == dest.route
                            val label = dest.labelOf(strings)
                            NavigationBarItem(
                                selected = selected,
                                onClick = { navigateTop(dest.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = label,
                                    )
                                },
                                label = { Text(label, maxLines = 1) },
                                modifier = Modifier.testTag(dest.testTag),
                            )
                        }
                    }
                }
            },
            floatingActionButton = {
                if (currentRoute == Routes.LIBRARY) {
                    FloatingActionButton(
                        onClick = { pdfPickerLauncher.launch(arrayOf("application/pdf")) },
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.testTag("library_open_pdf_fab"),
                    ) {
                        Icon(Icons.Outlined.Add, contentDescription = strings.cdOpenPdf)
                    }
                }
            },
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
            ) {
                if (showTopLevelChrome && isExpanded) {
                    NavigationRail(containerColor = MaterialTheme.colorScheme.surfaceContainerLow) {
                        TopDestinations.forEach { dest ->
                            val selected = currentRoute == dest.route
                            val label = dest.labelOf(strings)
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateTop(dest.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = label,
                                    )
                                },
                                label = { Text(label, maxLines = 1) },
                                modifier = Modifier.testTag("${dest.testTag}_rail"),
                            )
                        }
                    }
                }

                NavHost(
                    navController = navController,
                    startDestination = Routes.HOME,
                    modifier = Modifier.weight(1f),
                ) {
                    composable(Routes.HOME) {
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
                            HomeScreen(
                                uiState = uiState,
                                onOpenTodayPaper = mainViewModel::openEditionInReaderOrFetch,
                                onOpenBrowser = { url -> DocumentActions.openInBrowser(context, url) },
                                onNavigateToEpaper = { navigateTop(Routes.EPAPER) },
                                onNavigateToLibrary = { navigateTop(Routes.LIBRARY) },
                                onOpenPdfPicker = { pdfPickerLauncher.launch(arrayOf("application/pdf")) },
                                onOpenDocument = { docId -> navController.navigate(Routes.readerRoute(docId)) },
                                onToggleStar = mainViewModel::toggleDocumentStar,
                            )
                        }
                    }
                    composable(Routes.EPAPER) {
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
                            EpaperScreen(
                                uiState = uiState,
                                onSelectDate = mainViewModel::selectEpaperDate,
                                onFetchOrOpen = mainViewModel::openEditionInReaderOrFetch,
                                onForceRetry = { date -> mainViewModel.fetchEdition(date, forceRefresh = true) },
                                onCheckPreviousDay = mainViewModel::checkPreviousDay,
                                onOpenBrowser = { url -> DocumentActions.openInBrowser(context, url) },
                                onToggleAutoPrefetch = mainViewModel::setAutoPrefetch,
                            )
                        }
                    }
                    composable(Routes.LIBRARY) {
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
                            LibraryScreen(
                                documents = uiState.documents,
                                onOpenDocument = { docId -> navController.navigate(Routes.readerRoute(docId)) },
                                onToggleStar = mainViewModel::toggleDocumentStar,
                                onOpenPdfPicker = { pdfPickerLauncher.launch(arrayOf("application/pdf")) },
                            )
                        }
                    }
                    composable(Routes.SETTINGS) {
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
                            SettingsScreen(
                                uiState = uiState,
                                cloudSyncState = cloudSyncState,
                                userDisplayLabel = userDisplayLabel,
                                onSelectLanguage = mainViewModel::setAppLanguage,
                                onSelectPreset = mainViewModel::setReadingPreset,
                                onToggleDarkMode = mainViewModel::setDarkMode,
                                onSelectDefaultTheme = mainViewModel::setDefaultReaderTheme,
                                onToggleAutoPrefetch = mainViewModel::setAutoPrefetch,
                                onSelectRetentionDays = mainViewModel::setRetentionDays,
                                onClearCache = mainViewModel::clearEpaperCache,
                                onSyncNow = mainViewModel::syncNow,
                                onSignOut = {
                                    signOutWithCleanup(
                                        credentialManager = credentialManager,
                                        scope = scope,
                                    )
                                },
                            )
                        }
                    }
                    composable(
                        route = Routes.READER,
                        arguments = listOf(navArgument("docId") { type = NavType.StringType }),
                    ) { entry ->
                        val docId = entry.arguments?.getString("docId")?.let { Uri.decode(it) } ?: return@composable
                        val readerVm: ReaderViewModel = viewModel(
                            key = "reader_$docId",
                            factory = ReaderViewModel.Factory(context, appContainer, docId),
                        )
                        PdfReaderScreen(
                            viewModel = readerVm,
                            highContrastPreset = uiState.preferences.readingPreset == ReadingPreset.HIGH_CONTRAST,
                            onBack = { navController.popBackStack() },
                        )
                    }
                }
            }
        }
    }

    notFoundNotice?.let { missing ->
        AlertDialog(
            onDismissRequest = mainViewModel::dismissNotFoundNotice,
            icon = {
                Icon(
                    imageVector = Icons.Outlined.EventBusy,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.tertiary,
                )
            },
            title = { Text(strings.newspaperNotFound) },
            text = {
                Text(
                    missing.lastError
                        ?: strings.defaultMissingDateMessage(missing.displayDate),
                )
            },
            confirmButton = {
                Button(onClick = { mainViewModel.checkPreviousDay(missing.editionDate) }) {
                    Text(strings.previousDay)
                }
            },
            dismissButton = {
                Row {
                    TextButton(
                        onClick = {
                            DocumentActions.openInBrowser(context, missing.editionUrl)
                            mainViewModel.dismissNotFoundNotice()
                        },
                    ) {
                        Text(strings.browser)
                    }
                    TextButton(onClick = mainViewModel::dismissNotFoundNotice) {
                        Text(strings.ok)
                    }
                }
            },
        )
    }
}
