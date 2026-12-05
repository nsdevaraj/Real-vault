package com.example

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color as AndroidColor
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.VaultViewModel
import com.example.ui.components.VideoDetailBottomSheet
import com.example.ui.screens.FoldersAndQueueScreen
import com.example.ui.screens.RulesSettingsScreen
import com.example.ui.screens.VaultDashboardScreen
import com.example.ui.theme.ReelVaultTheme

private enum class VaultTab(
    val titleRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTagName: String
) {
    VAULT(R.string.nav_vault, Icons.Filled.Shield, Icons.Outlined.Shield, "nav_tab_vault"),
    FOLDERS(R.string.nav_folders, Icons.Filled.Folder, Icons.Outlined.Folder, "nav_tab_folders"),
    RULES(R.string.nav_settings, Icons.Filled.Tune, Icons.Outlined.Tune, "nav_tab_rules")
}

class MainActivity : ComponentActivity() {

    private val viewModel: VaultViewModel by viewModels {
        VaultViewModel.factory(application as ReelVaultApplication)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT)
        )

        setContent {
            ReelVaultTheme {
                ReelVaultRoot(
                    viewModel = viewModel,
                    onOpenExternalUrl = { url -> openExternalUrl(url) }
                )
            }
        }
    }

    private fun openExternalUrl(url: String) {
        val uri = Uri.parse(url)
        if (uri.scheme == "https") {
            val intent = Intent(Intent.ACTION_VIEW, uri)
            try {
                startActivity(intent)
            } catch (_: Exception) {
                // No handler installed
            }
        }
    }
}

@Composable
private fun ReelVaultRoot(
    viewModel: VaultViewModel,
    onOpenExternalUrl: (String) -> Unit
) {
    val context = LocalContext.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    var currentTab by rememberSaveable { mutableStateOf(VaultTab.VAULT) }

    // Return to Vault home tab when pressing back on secondary tabs
    BackHandler(enabled = currentTab != VaultTab.VAULT) {
        currentTab = VaultTab.VAULT
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { /* Notification progress updates work when granted and degrade silently if denied */ }

    fun ensureNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    // SAF OpenDocumentTree for scoped Camera folder watching (zero broad storage permissions)
    val folderPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { treeUri ->
        if (treeUri != null) {
            try {
                context.contentResolver.takePersistableUriPermission(
                    treeUri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            } catch (_: SecurityException) {
                // Some providers grant temporary read access without persistable flag
            }
            ensureNotificationPermissionIfNeeded()
            viewModel.onFolderLinked(treeUri)
        }
    }

    // Zero-permission Android Photo Picker for quick one-off video imports
    val videoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia()
    ) { uris ->
        if (uris.isNotEmpty()) {
            for (uri in uris) {
                try {
                    context.contentResolver.takePersistableUriPermission(
                        uri,
                        Intent.FLAG_GRANT_READ_URI_PERMISSION
                    )
                } catch (_: Exception) {
                    // Photo Picker URIs may be session-scoped
                }
            }
            ensureNotificationPermissionIfNeeded()
            viewModel.onVideosImported(uris)
        }
    }

    // Google Play Services AuthorizationClient consent intent launcher
    val youtubeConsentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartIntentSenderForResult()
    ) { activityResult ->
        viewModel.handleYouTubeConsentResult(activityResult.data)
    }

    LaunchedEffect(uiState.pendingConsentIntent) {
        val pending = uiState.pendingConsentIntent ?: return@LaunchedEffect
        viewModel.consumeConsentIntent()
        youtubeConsentLauncher.launch(IntentSenderRequest.Builder(pending).build())
    }

    LaunchedEffect(uiState.snackbarMessage) {
        val message = uiState.snackbarMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(message)
        viewModel.clearSnackbar()
    }

    val launchFolderPicker = { folderPickerLauncher.launch(null) }
    val launchVideoPicker = {
        videoPickerLauncher.launch(
            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)
        )
    }
    val startConnectYouTube = {
        ensureNotificationPermissionIfNeeded()
        viewModel.connectYouTube()
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        val useNavigationRail = maxWidth >= 600.dp

        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = MaterialTheme.colorScheme.background,
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            floatingActionButton = {
                if (currentTab == VaultTab.VAULT) {
                    ExtendedFloatingActionButton(
                        onClick = launchVideoPicker,
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                        icon = {
                            Icon(
                                imageVector = Icons.Filled.Add,
                                contentDescription = stringResource(R.string.cd_import_videos_fab)
                            )
                        },
                        text = { Text(stringResource(R.string.action_import_videos)) },
                        modifier = Modifier.testTag("import_videos_fab")
                    )
                }
            },
            bottomBar = {
                if (!useNavigationRail) {
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surface,
                        contentColor = MaterialTheme.colorScheme.onSurface
                    ) {
                        VaultTab.entries.forEach { tab ->
                            val selected = currentTab == tab
                            NavigationBarItem(
                                selected = selected,
                                onClick = { currentTab = tab },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = stringResource(tab.titleRes)
                                    )
                                },
                                label = { Text(stringResource(tab.titleRes)) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                    selectedTextColor = MaterialTheme.colorScheme.onSurface,
                                    indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                ),
                                modifier = Modifier.testTag(tab.testTagName)
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useNavigationRail) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface,
                        contentColor = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.fillMaxHeight()
                    ) {
                        VaultTab.entries.forEach { tab ->
                            val selected = currentTab == tab
                            NavigationRailItem(
                                selected = selected,
                                onClick = { currentTab = tab },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = stringResource(tab.titleRes)
                                    )
                                },
                                label = { Text(stringResource(tab.titleRes)) },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                    selectedTextColor = MaterialTheme.colorScheme.onSurface,
                                    indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                ),
                                modifier = Modifier.testTag(tab.testTagName)
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.TopCenter
                ) {
                    val contentModifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = 880.dp)

                    when (currentTab) {
                        VaultTab.VAULT -> VaultDashboardScreen(
                            uiState = uiState,
                            onConnectYouTube = startConnectYouTube,
                            onLinkCameraFolder = launchFolderPicker,
                            onImportVideos = launchVideoPicker,
                            onScanAndSyncNow = {
                                ensureNotificationPermissionIfNeeded()
                                viewModel.scanAndSyncNow(overrideNetworkPolicy = false)
                            },
                            onUploadOverCellularOverride = {
                                ensureNotificationPermissionIfNeeded()
                                viewModel.scanAndSyncNow(overrideNetworkPolicy = true)
                            },
                            onTogglePauseQueue = { viewModel.togglePauseQueue() },
                            onSelectFilter = { viewModel.selectFilter(it) },
                            onVideoClick = { viewModel.openVideoDetail(it) },
                            onDismissOnboarding = { viewModel.dismissOnboarding() },
                            modifier = contentModifier
                        )

                        VaultTab.FOLDERS -> FoldersAndQueueScreen(
                            uiState = uiState,
                            onLinkCameraFolder = launchFolderPicker,
                            onToggleFolderEnabled = { uri, enabled ->
                                viewModel.toggleFolderEnabled(uri, enabled)
                            },
                            onRescanFolder = { viewModel.rescanFolder(it) },
                            onRemoveFolder = { viewModel.removeFolder(it) },
                            onRetryAllFailed = { viewModel.retryAllFailed() },
                            onPrioritizeVideo = { viewModel.prioritizeVideo(it) },
                            onToggleSkipVideo = { viewModel.toggleSkipVideo(it) },
                            onVideoClick = { viewModel.openVideoDetail(it) },
                            modifier = contentModifier
                        )

                        VaultTab.RULES -> RulesSettingsScreen(
                            uiState = uiState,
                            onConnectYouTube = startConnectYouTube,
                            onDisconnectYouTube = { viewModel.disconnectYouTube() },
                            onOpenPlaylistOnYouTube = { playlistId ->
                                onOpenExternalUrl("https://www.youtube.com/playlist?list=${Uri.encode(playlistId)}")
                            },
                            onUpdatePlaylistTitle = { viewModel.updatePlaylistTarget(it) },
                            onSyncPlaylistNow = { viewModel.syncPlaylistNow() },
                            onSetAutoBackupEnabled = { viewModel.setAutoBackupEnabled(it) },
                            onSetNetworkPolicy = { viewModel.setNetworkPolicy(it) },
                            onSetDefaultPrivacy = { viewModel.setDefaultPrivacy(it) },
                            onSetScanIntervalMinutes = { viewModel.setScanIntervalMinutes(it) },
                            onSetTitleFormat = { viewModel.setTitleFormat(it) },
                            modifier = contentModifier
                        )
                    }
                }
            }
        }

        uiState.selectedVideo?.let { selectedVideo ->
            VideoDetailBottomSheet(
                video = selectedVideo,
                playlistTitle = uiState.settings.playlistTitle,
                onDismiss = { viewModel.closeVideoDetail() },
                onSaveMetadata = { title, privacy ->
                    viewModel.updateVideoMetadata(selectedVideo.dedupeKey, title, privacy)
                },
                onOpenOnYouTube = { ytId ->
                    onOpenExternalUrl("https://youtu.be/${Uri.encode(ytId)}")
                },
                onPrioritizeOrRetry = { viewModel.prioritizeVideo(selectedVideo.dedupeKey) },
                onToggleSkip = { viewModel.toggleSkipVideo(selectedVideo) },
                onDeleteRecord = { viewModel.deleteVideoRecord(selectedVideo.dedupeKey) }
            )
        }
    }
}
