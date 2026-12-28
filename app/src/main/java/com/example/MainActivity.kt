package com.example

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.screens.DownloadsScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.theme.ClipGrabTheme
import com.example.ui.theme.EmeraldColors
import com.example.ui.viewmodel.ClipGrabViewModel
import kotlinx.coroutines.launch

private enum class ClipGrabTab { HOME, DOWNLOADS, SETTINGS }

class MainActivity : ComponentActivity() {

    private val viewModel: ClipGrabViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        handleIncomingIntent(intent)

        setContent {
            ClipGrabTheme {
                ClipGrabApp(viewModel = viewModel)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIncomingIntent(intent)
    }

    override fun onResume() {
        super.onResume()
        viewModel.refreshOverlayPermission()
        viewModel.checkClipboardOnResume()
    }

    private fun handleIncomingIntent(intent: Intent?) {
        if (intent == null) return
        val extraUrl = intent.getStringExtra(EXTRA_SHARED_URL)
        val sharedText = if (intent.action == Intent.ACTION_SEND && intent.type == "text/plain") {
            intent.getStringExtra(Intent.EXTRA_TEXT)
        } else {
            null
        }
        val candidate = extraUrl ?: sharedText
        if (!candidate.isNullOrBlank()) {
            viewModel.analyzeUrl(candidate, triggerAutoDownload = true)
            intent.removeExtra(EXTRA_SHARED_URL)
        }
    }

    companion object {
        const val EXTRA_SHARED_URL = "clipgrab_extra_shared_url"
    }
}

@Composable
private fun ClipGrabApp(viewModel: ClipGrabViewModel) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    var activeTab by rememberSaveable { mutableStateOf(ClipGrabTab.HOME) }
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    val notifPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        scope.launch {
            snackbarHostState.showSnackbar(
                if (granted) "تم تفعيل إشعارات المراقبة"
                else "الإشعارات معطلة — يمكنك تفعيلها من إعدادات النظام"
            )
        }
    }

    LaunchedEffect(Unit) {
        viewModel.events.collect { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    BackHandler(enabled = activeTab != ClipGrabTab.HOME) {
        activeTab = ClipGrabTab.HOME
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = EmeraldColors.Background,
        contentWindowInsets = WindowInsets.safeDrawing,
        snackbarHost = {
            SnackbarHost(hostState = snackbarHostState) { data ->
                Snackbar(
                    snackbarData = data,
                    containerColor = EmeraldColors.SurfaceElevated,
                    contentColor = EmeraldColors.TextPrimary,
                    actionColor = EmeraldColors.MintPrimary
                )
            }
        },
        bottomBar = {
            NavigationBar(
                containerColor = EmeraldColors.SurfaceCard,
                contentColor = EmeraldColors.TextPrimary
            ) {
                NavigationBarItem(
                    selected = activeTab == ClipGrabTab.HOME,
                    onClick = { activeTab = ClipGrabTab.HOME },
                    icon = {
                        Icon(
                            imageVector = if (activeTab == ClipGrabTab.HOME) Icons.Rounded.Home else Icons.Outlined.Home,
                            contentDescription = stringResource(R.string.nav_home)
                        )
                    },
                    label = { Text(stringResource(R.string.nav_home)) },
                    colors = navItemColors(),
                    modifier = Modifier.testTag("nav_home")
                )
                NavigationBarItem(
                    selected = activeTab == ClipGrabTab.DOWNLOADS,
                    onClick = { activeTab = ClipGrabTab.DOWNLOADS },
                    icon = {
                        BadgedBox(
                            badge = {
                                if (uiState.activeCount > 0) {
                                    Badge(
                                        containerColor = EmeraldColors.MintPrimary,
                                        contentColor = EmeraldColors.OnMint
                                    ) {
                                        Text("${uiState.activeCount}")
                                    }
                                }
                            }
                        ) {
                            Icon(
                                imageVector = if (activeTab == ClipGrabTab.DOWNLOADS) Icons.Rounded.Download else Icons.Outlined.Download,
                                contentDescription = stringResource(R.string.nav_downloads)
                            )
                        }
                    },
                    label = { Text(stringResource(R.string.nav_downloads)) },
                    colors = navItemColors(),
                    modifier = Modifier.testTag("nav_downloads")
                )
                NavigationBarItem(
                    selected = activeTab == ClipGrabTab.SETTINGS,
                    onClick = { activeTab = ClipGrabTab.SETTINGS },
                    icon = {
                        Icon(
                            imageVector = if (activeTab == ClipGrabTab.SETTINGS) Icons.Rounded.Settings else Icons.Outlined.Settings,
                            contentDescription = stringResource(R.string.nav_settings)
                        )
                    },
                    label = { Text(stringResource(R.string.nav_settings)) },
                    colors = navItemColors(),
                    modifier = Modifier.testTag("nav_settings")
                )
            }
        }
    ) { innerPadding ->
        Crossfade(
            targetState = activeTab,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            label = "clipgrabTabNav"
        ) { tab ->
            when (tab) {
                ClipGrabTab.HOME -> HomeScreen(
                    uiState = uiState,
                    onToggleAutoMax = viewModel::toggleAutoMax,
                    onInstallRootModule = viewModel::installRootModuleNow,
                    onExportMagiskZip = viewModel::exportMagiskModuleZip,
                    onUrlInputChange = viewModel::onUrlInputChange,
                    onAnalyzeUrl = { viewModel.analyzeUrl(it, triggerAutoDownload = false) },
                    onPasteFromClipboard = viewModel::pasteFromClipboard,
                    onSelectFormat = viewModel::selectFormat,
                    onStartDownload = viewModel::startPendingDownload,
                    onDismissPending = viewModel::dismissPendingLink,
                    onOpenDownloadsTab = { activeTab = ClipGrabTab.DOWNLOADS },
                    onOpenSettingsTab = { activeTab = ClipGrabTab.SETTINGS },
                    onOpenItem = viewModel::openDownload,
                    onRetryItem = viewModel::retryDownload,
                    onCancelItem = viewModel::cancelDownload,
                    onDeleteItem = viewModel::deleteDownload
                )

                ClipGrabTab.DOWNLOADS -> DownloadsScreen(
                    uiState = uiState,
                    onSelectFilter = viewModel::setFilter,
                    onClearCompleted = viewModel::clearCompleted,
                    onOpenItem = viewModel::openDownload,
                    onRetryItem = viewModel::retryDownload,
                    onCancelItem = viewModel::cancelDownload,
                    onDeleteItem = viewModel::deleteDownload
                )

                ClipGrabTab.SETTINGS -> {
                    val context = androidx.compose.ui.platform.LocalContext.current
                    SettingsScreen(
                        uiState = uiState,
                        onRecheckRoot = viewModel::recheckRoot,
                        onToggleWatcher = { enabled ->
                            if (enabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                val granted = ContextCompat.checkSelfPermission(
                                    context,
                                    Manifest.permission.POST_NOTIFICATIONS
                                ) == PackageManager.PERMISSION_GRANTED
                                if (!granted) {
                                    notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                }
                            }
                            viewModel.toggleWatcherService(enabled)
                        },
                        onToggleOverlayOnCopy = viewModel::toggleOverlayOnCopy,
                        onToggleAutoMax = viewModel::toggleAutoMax,
                        onSelectDefaultQuality = viewModel::setDefaultQuality,
                        onSaveYtDlpPath = viewModel::updateYtDlpPath,
                        onRequestNotificationPermission = {
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            } else {
                                scope.launch {
                                    snackbarHostState.showSnackbar("الإشعارات مفعّلة تلقائياً على هذا الإصدار")
                                }
                            }
                        },
                        onCopyMessage = { msg ->
                            scope.launch { snackbarHostState.showSnackbar(msg) }
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun navItemColors() = NavigationBarItemDefaults.colors(
    selectedIconColor = EmeraldColors.OnMint,
    selectedTextColor = EmeraldColors.MintPrimary,
    indicatorColor = EmeraldColors.MintPrimary,
    unselectedIconColor = EmeraldColors.TextSecondary,
    unselectedTextColor = EmeraldColors.TextSecondary
)
