package com.tivipro.ui.screens

import com.tivipro.ui.screens.settings.SettingsCard
import androidx.activity.compose.BackHandler
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import com.tivipro.ui.components.FocusableCard
import com.tivipro.ui.components.TiviProLogo
import com.tivipro.ui.theme.OrangeGlow
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.layout.heightIn
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.TextButton
import androidx.compose.material3.Surface
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AspectRatio
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.ListAlt
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Send
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.ui.text.TextStyle
import com.tivipro.ui.theme.GoldAccent
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import com.tivipro.data.repository.DataSourceMode
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.launch
import kotlinx.coroutines.isActive
import com.tivipro.data.network.UpdateInfo
import com.tivipro.data.network.UpdateManager
import com.tivipro.ui.components.UpdateDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tivipro.ui.theme.DarkBackground
import com.tivipro.ui.theme.OrangePrimary
import com.tivipro.ui.theme.StatusError
import com.tivipro.ui.theme.StatusSuccess
import com.tivipro.ui.theme.SurfaceDark
import com.tivipro.ui.theme.SurfaceDarkCard
import com.tivipro.ui.theme.TextMuted
import com.tivipro.ui.theme.TextSecondary
import com.tivipro.ui.viewmodel.AppScreen
import com.tivipro.ui.viewmodel.MainViewModel
import coil.compose.AsyncImage
import com.tivipro.ui.components.FocusBlue

enum class AppSettingsTab(val title: String, val icon: androidx.compose.ui.graphics.vector.ImageVector) {
    PLAYER("Reproductor", Icons.Rounded.Memory),
    SERVER("Servidor", Icons.Rounded.ListAlt),
    CLOUD("Servicios Online", Icons.Rounded.Cloud),
    ABOUT("Info y Soporte", Icons.Rounded.Info)
}

@Composable
fun SettingsScreen(
    viewModel: MainViewModel,
    onLogoutClick: () -> Unit,
    onBackClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler {
        onBackClick()
    }

    val isPremium by viewModel.repository.isPremium.collectAsState()
    val context = LocalContext.current
    val settingsScope = rememberCoroutineScope()

    var selectedTab by remember { mutableStateOf(AppSettingsTab.PLAYER) }
    val contentScrollState = rememberScrollState()

    val backButtonFocusRequester = remember { FocusRequester() }
    val tabFocusRequesters = remember { List(AppSettingsTab.entries.size) { FocusRequester() } }
    val contentFirstFocusRequester = remember { FocusRequester() }
    var isBackButtonFocused by remember { mutableStateOf(false) }

    // Player settings state
    var selectedDecoder by remember { mutableStateOf("Hardware (HW)") }
    var selectedAspectRatio by remember { mutableStateOf("Ajustar a Pantalla") }
    var selectedBuffer by remember { mutableStateOf("Mediano (3s)") }

    // Server settings state
    val currentEpgSource by viewModel.repository.epgSourceMode.collectAsState()
    var savedPlaylists by remember { mutableStateOf<List<com.tivipro.model.SavedPlaylist>>(emptyList()) }
    var showAddPlaylistDialog by remember { mutableStateOf(false) }
    var editingPlaylist by remember { mutableStateOf<com.tivipro.model.SavedPlaylist?>(null) }
    var playlistStatusMessage by remember { mutableStateOf<String?>(null) }
    var categories by remember { mutableStateOf<List<com.tivipro.model.Category>>(emptyList()) }
    var hiddenCategoryIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var showCategoryDialog by remember { mutableStateOf(false) }

    // Cloud & alerts state
    val isDriveSupported = remember(context) { com.tivipro.data.gdrive.DriveUtils.isGoogleDriveSupported(context) }
    val driveViewModel: com.tivipro.data.gdrive.DriveViewModel = androidx.lifecycle.viewmodel.compose.viewModel()
    val driveUiState by driveViewModel.uiState.collectAsState()
    var showDriveDialog by remember { mutableStateOf(false) }
    var showRestoreConfirmDialog by remember { mutableStateOf(false) }

    val traktViewModel: com.tivipro.data.trakt.TraktViewModel = androidx.lifecycle.viewmodel.compose.viewModel()
    val traktUiState by traktViewModel.uiState.collectAsState()
    var showTraktDeviceDialog by remember { mutableStateOf(false) }
    var isTraktSyncing by remember { mutableStateOf(false) }

    var telegramUser by remember { mutableStateOf(com.tivipro.data.network.TelegramAlertManager.getTelegramUser(context)) }
    var telegramLeadMinutes by remember { mutableIntStateOf(com.tivipro.data.network.TelegramAlertManager.getLeadTimeMinutes(context)) }
    var isTestingTelegramAlert by remember { mutableStateOf(false) }
    var telegramTestMessage by remember { mutableStateOf<String?>(null) }
    var telegramTestIsError by remember { mutableStateOf(false) }
    var showTelegramQrDialog by remember { mutableStateOf(false) }

    // Info & support state
    var isCheckingUpdate by remember { mutableStateOf(false) }
    var updateStatusMessage by remember { mutableStateOf<String?>(null) }
    var manualUpdateInfo by remember { mutableStateOf<UpdateInfo?>(null) }
    var showCurrentReleaseNotes by remember { mutableStateOf(false) }
    var dynamicReleaseNotesInfo by remember { mutableStateOf<UpdateInfo?>(null) }
    var showAboutDialog by remember { mutableStateOf(false) }
    var showSupportQrDialog by remember { mutableStateOf(false) }

    val deviceId = remember { com.tivipro.data.network.DeviceManager.getDeviceId(context) }
    val appVersionName = remember {
        try {
            val pInfo = context.packageManager.getPackageInfo(context.packageName, 0)
            pInfo.versionName ?: "1.6"
        } catch (_: Exception) {
            "1.6"
        }
    }
    val currentReleaseNotesInfo = remember(appVersionName) {
        UpdateInfo(
            isUpdateAvailable = false,
            versionCode = 22,
            versionName = appVersionName,
            apkUrl = "",
            changelog = "🚀 TiviPro v$appVersionName - Novedades y Mejoras Principales\n\n" +
                    "📺 Mejora en Televisión en Directo:\n" +
                    "• Reutilización de ExoPlayer/Media3 entre la ventana pequeña y la pantalla completa.\n" +
                    "• Transición fluida al salir de pantalla completa: la emisión continúa sin cortes ni recargas en la vista previa.\n" +
                    "• Restauración automática del foco del mando a distancia (D-Pad) al volver a la lista de canales.\n" +
                    "• Liberación completa de recursos al salir de la sección de TV sin audio en segundo plano.\n\n" +
                    "🎭 Búsqueda Avanzada por Actores en Cine y Series:\n" +
                    "• Los buscadores de Películas y Series ahora encuentran títulos por el nombre real de los actores del reparto (ej: «Tom Hanks» o «Penélope Cruz»).\n" +
                    "• Búsqueda insensible a acentos y orden de palabras con etiquetado claro «con <Actor>».\n" +
                    "• Índice local persistente de reparto para resultados instantáneos en sesiones siguientes.\n\n" +
                    "☁️ Servicios Online y Google Drive:\n" +
                    "• Copia de seguridad y restauración en la nube de tus ajustes, favoritos y categorías.\n" +
                    "• Enlace táctil interactivo directo para vincular en navegador web.\n\n" +
                    "⚙️ Rediseño de Ajustes y Trakt.tv:\n" +
                    "• Botón único de vinculación con Trakt.tv con QR y enlace directo para navegador web."
        )
    }

    LaunchedEffect(Unit) {
        try {
            tabFocusRequesters[selectedTab.ordinal].requestFocus()
        } catch (_: Exception) {}
    }

    LaunchedEffect(selectedTab) {
        contentScrollState.scrollTo(0)
    }

    LaunchedEffect(Unit) {
        try {
            val status = com.tivipro.data.network.DeviceManager.verificarDispositivo(context)
            viewModel.repository.setPremiumStatus(status.isPremium)
            if (!viewModel.repository.isPremium.value) {
                val playlists = viewModel.repository.getSavedPlaylists()
                val active = playlists.firstOrNull { it.isActive }
                if (active != null) {
                    playlists.forEach {
                        if (it.id != active.id) {
                            viewModel.repository.deletePlaylist(it.id)
                        }
                    }
                }
            }
            categories = viewModel.repository.getAllLiveCategories()
            hiddenCategoryIds = viewModel.repository.getHiddenCategoryIds()
            telegramUser = com.tivipro.data.network.TelegramAlertManager.getTelegramUser(context)
        } catch (_: Exception) {}
    }

    LaunchedEffect(isPremium) {
        if (!isPremium) {
            if (com.tivipro.data.network.TelegramAlertManager.isConfigured(context)) {
                com.tivipro.data.network.TelegramAlertManager.clearTelegramConfig(context)
                telegramUser = ""
            }
        }
        try {
            if (!isPremium) {
                val playlists = viewModel.repository.getSavedPlaylists()
                if (playlists.size > 1) {
                    val active = playlists.firstOrNull { it.isActive } ?: playlists.firstOrNull()
                    if (active != null) {
                        playlists.forEach {
                            if (it.id != active.id) {
                                viewModel.repository.deletePlaylist(it.id)
                            }
                        }
                    }
                }
            }
            savedPlaylists = viewModel.repository.getSavedPlaylists()
        } catch (_: Exception) {}
    }

    // Dialogs
    if (showTraktDeviceDialog) {
        com.tivipro.ui.screens.settings.TraktDeviceSyncDialog(
            deviceCodeInfo = traktUiState.deviceCodeInfo,
            statusMessage = traktUiState.statusMessage,
            isLoggedIn = traktUiState.isLoggedIn,
            onDismiss = { showTraktDeviceDialog = false }
        )
    }

    if (showAddPlaylistDialog) {
        AddPlaylistDialog(
            initialPlaylist = editingPlaylist,
            onSave = { newPl ->
                viewModel.repository.savePlaylist(newPl)
                savedPlaylists = viewModel.repository.getSavedPlaylists()
                showAddPlaylistDialog = false
                editingPlaylist = null
                settingsScope.launch {
                    playlistStatusMessage = "Conectando a ${newPl.name}..."
                    val ok = viewModel.repository.switchPlaylist(newPl.id)
                    playlistStatusMessage = if (ok) "Conectado con éxito a ${newPl.name}" else "Error al conectar a ${newPl.name}"
                    savedPlaylists = viewModel.repository.getSavedPlaylists()
                }
            },
            onDismiss = {
                showAddPlaylistDialog = false
                editingPlaylist = null
            }
        )
    }

    if (showCategoryDialog) {
        CategoryManagementDialog(
            categories = categories,
            hiddenCategoryIds = hiddenCategoryIds,
            isPremium = isPremium,
            onToggleHidden = { catId ->
                viewModel.repository.toggleCategoryHidden(catId)
                hiddenCategoryIds = viewModel.repository.getHiddenCategoryIds()
            },
            onToggleAllHidden = { hideAll ->
                viewModel.repository.setAllCategoriesHidden(categories.map { it.id }, hideAll)
                hiddenCategoryIds = viewModel.repository.getHiddenCategoryIds()
            },
            onReorder = { newOrderList ->
                categories = newOrderList
                viewModel.repository.saveCategoryOrder(newOrderList.map { it.id })
            },
            onDismiss = { showCategoryDialog = false }
        )
    }

    if (showDriveDialog) {
        com.tivipro.ui.screens.settings.DriveDeviceSyncDialog(
            deviceCodeInfo = driveUiState.deviceCodeInfo,
            statusMessage = driveUiState.statusMessage,
            isLoggedIn = driveUiState.isLoggedIn,
            onDismiss = { showDriveDialog = false }
        )
    }

    if (showRestoreConfirmDialog) {
        AlertDialog(
            onDismissRequest = { showRestoreConfirmDialog = false },
            title = { Text("Restaurar desde Google Drive", color = Color.White, fontWeight = FontWeight.Bold) },
            text = { Text("¿Deseas restaurar la copia de seguridad de Google Drive? Esto sobrescribirá tus favoritos y categorías actuales.", color = TextMuted) },
            confirmButton = {
                Button(
                    onClick = {
                        showRestoreConfirmDialog = false
                        driveViewModel.downloadBackup()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF4285F4))
                ) {
                    Text("Restaurar", color = Color.White)
                }
            },
            dismissButton = {
                TextButton(onClick = { showRestoreConfirmDialog = false }) {
                    Text("Cancelar", color = TextMuted)
                }
            },
            containerColor = Color(0xFF1B1B2C)
        )
    }

    if (showCurrentReleaseNotes) {
        UpdateDialog(
            updateInfo = dynamicReleaseNotesInfo ?: currentReleaseNotesInfo,
            onDismiss = { showCurrentReleaseNotes = false },
            isReleaseNotesOnly = true
        )
    }

    if (manualUpdateInfo != null) {
        UpdateDialog(
            updateInfo = manualUpdateInfo!!,
            onDismiss = { manualUpdateInfo = null }
        )
    }

    if (showTelegramQrDialog) {
        TelegramSetupDialog(
            onDismiss = {
                telegramUser = com.tivipro.data.network.TelegramAlertManager.getTelegramUser(context)
                showTelegramQrDialog = false
            }
        )
    }

    if (showAboutDialog) {
        AboutInstructionsDialog(
            onDismiss = { showAboutDialog = false }
        )
    }

    if (showSupportQrDialog) {
        SupportQrDialog(
            onDismiss = { showSupportQrDialog = false }
        )
    }

    val activeTabFocusRequester = tabFocusRequesters[selectedTab.ordinal]

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(DarkBackground)
            .safeDrawingPadding()
            .padding(horizontal = 28.dp, vertical = 16.dp)
    ) {
        // Fixed Header
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 10.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = onBackClick,
                    modifier = Modifier
                        .focusRequester(backButtonFocusRequester)
                        .focusProperties {
                            down = activeTabFocusRequester
                        }
                        .onFocusChanged { isBackButtonFocused = it.isFocused || it.hasFocus }
                        .border(
                            width = if (isBackButtonFocused) 2.dp else 0.dp,
                            color = if (isBackButtonFocused) FocusBlue else Color.Transparent,
                            shape = RoundedCornerShape(24.dp)
                        )
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Volver",
                        tint = Color.White
                    )
                }
                Spacer(modifier = Modifier.width(6.dp))
                Icon(
                    imageVector = Icons.Rounded.Settings,
                    contentDescription = "Ajustes",
                    tint = OrangePrimary,
                    modifier = Modifier.size(26.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "Ajustes de Reproductor y Servidor",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
            }
            TiviProLogo(sizeScale = 0.75f, showGlow = false)
        }

        // Fixed Top Option Bar (does not scroll)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(SurfaceDarkCard, RoundedCornerShape(14.dp))
                .padding(6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            val tabs = AppSettingsTab.entries
            tabs.forEachIndexed { index, tab ->
                val isSelected = selectedTab == tab
                var isFocused by remember { mutableStateOf(false) }

                FocusableCard(
                    onClick = { selectedTab = tab },
                    shape = RoundedCornerShape(10.dp),
                    enableScale = false,
                    colors = CardDefaults.cardColors(
                        containerColor = if (isSelected) OrangePrimary else Color(0xFF1B1B2C)
                    ),
                    focusedBorderColor = FocusBlue,
                    unfocusedBorder = if (isSelected) {
                        BorderStroke(1.5.dp, OrangeGlow)
                    } else {
                        BorderStroke(1.dp, Color(0xFF2E2E40))
                    },
                    modifier = Modifier
                        .weight(1f)
                        .height(40.dp)
                        .focusRequester(tabFocusRequesters[index])
                        .focusProperties {
                            up = backButtonFocusRequester
                            left = if (index > 0) tabFocusRequesters[index - 1] else FocusRequester.Cancel
                            right = if (index < tabs.lastIndex) tabFocusRequesters[index + 1] else FocusRequester.Cancel
                            down = contentFirstFocusRequester
                        }
                        .onFocusChanged { focusState ->
                            val nowFocused = focusState.isFocused || focusState.hasFocus
                            isFocused = nowFocused
                            if (nowFocused && selectedTab != tab) {
                                selectedTab = tab
                            }
                        }
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            tab.icon,
                            contentDescription = null,
                            tint = if (isSelected || isFocused) Color.White else TextMuted,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            tab.title,
                            color = if (isSelected || isFocused) Color.White else TextSecondary,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // Scrollable Content Area (only this section scrolls)
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(contentScrollState),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            when (selectedTab) {
                AppSettingsTab.PLAYER -> {
                    PlayerSettingsSection(
                        selectedDecoder = selectedDecoder,
                        onDecoderSelected = { selectedDecoder = it },
                        selectedAspectRatio = selectedAspectRatio,
                        onAspectRatioSelected = { selectedAspectRatio = it },
                        selectedBuffer = selectedBuffer,
                        onBufferSelected = { selectedBuffer = it },
                        firstItemFocusRequester = contentFirstFocusRequester,
                        topTabFocusRequester = activeTabFocusRequester
                    )
                }

                AppSettingsTab.SERVER -> {
                    ServerSettingsSection(
                        savedPlaylists = savedPlaylists,
                        playlistStatusMessage = playlistStatusMessage,
                        onSwitchPlaylist = { pl ->
                            settingsScope.launch {
                                playlistStatusMessage = "Conectando a ${pl.name}..."
                                val ok = viewModel.repository.switchPlaylist(pl.id)
                                playlistStatusMessage = if (ok) "Cambiado con éxito a ${pl.name}" else "Error al conectar a ${pl.name}"
                                savedPlaylists = viewModel.repository.getSavedPlaylists()
                            }
                        },
                        onEditPlaylist = { pl ->
                            editingPlaylist = pl
                            showAddPlaylistDialog = true
                        },
                        onDeletePlaylist = { pl ->
                            viewModel.repository.deletePlaylist(pl.id)
                            savedPlaylists = viewModel.repository.getSavedPlaylists()
                        },
                        onAddPlaylistClick = {
                            val maxAllowed = if (isPremium) 5 else 1
                            if (savedPlaylists.size >= maxAllowed) {
                                playlistStatusMessage = if (isPremium) {
                                    "Límite de listas Premium alcanzado (máximo 5 listas)."
                                } else {
                                    "Límite alcanzado: La versión gratuita permite 1 lista. Pásate a Premium para añadir hasta 5 listas."
                                }
                            } else {
                                editingPlaylist = null
                                showAddPlaylistDialog = true
                            }
                        },
                        currentEpgSource = currentEpgSource,
                        onEpgSourceSelected = { viewModel.repository.setEpgSourceMode(it) },
                        hasCategories = categories.isNotEmpty(),
                        onManageCategoriesClick = { showCategoryDialog = true },
                        firstItemFocusRequester = contentFirstFocusRequester,
                        topTabFocusRequester = activeTabFocusRequester
                    )
                }

                AppSettingsTab.CLOUD -> {
                    CloudSettingsSection(
                        isDriveSupported = isDriveSupported,
                        driveUiState = driveUiState,
                        isPremium = isPremium,
                        onDriveUpload = { driveViewModel.uploadBackup() },
                        onDriveRestore = { showRestoreConfirmDialog = true },
                        onDriveLogout = { driveViewModel.logout() },
                        onDriveConnect = {
                            if (isPremium) {
                                showDriveDialog = true
                                driveViewModel.startDeviceCodeFlow()
                            }
                        },
                        onDriveAutoBackupChange = { driveViewModel.setAutoBackup(it, context) },
                        traktUiState = traktUiState,
                        isTraktSyncing = isTraktSyncing,
                        onTraktSync = {
                            settingsScope.launch {
                                isTraktSyncing = true
                                com.tivipro.data.trakt.TraktScrobbleHelper.syncTraktHistoryToApp(
                                    context = context,
                                    dataRepo = viewModel.repository,
                                    force = true
                                )
                                isTraktSyncing = false
                            }
                        },
                        onTraktLogout = { traktViewModel.logout() },
                        onTraktMobileLogin = { traktViewModel.loginWithMobileBrowser(context) },
                        onTraktDeviceLogin = {
                            showTraktDeviceDialog = true
                            traktViewModel.startDeviceCodeFlow()
                        },
                        telegramUser = telegramUser,
                        telegramLeadMinutes = telegramLeadMinutes,
                        onTelegramLeadMinutesChange = { mins ->
                            telegramLeadMinutes = mins
                            com.tivipro.data.network.TelegramAlertManager.setLeadTimeMinutes(context, mins)
                        },
                        isTestingTelegramAlert = isTestingTelegramAlert,
                        telegramTestMessage = telegramTestMessage,
                        telegramTestIsError = telegramTestIsError,
                        onTestTelegramAlert = {
                            if (!isPremium) {
                                telegramTestMessage = "La función de alertas por Telegram está disponible solo en la versión Premium"
                                telegramTestIsError = true
                            } else if (telegramUser.isBlank()) {
                                telegramTestMessage = "Primero vincula tu cuenta de Telegram"
                                telegramTestIsError = true
                            } else if (!isTestingTelegramAlert) {
                                isTestingTelegramAlert = true
                                telegramTestMessage = null
                                settingsScope.launch {
                                    val result = com.tivipro.data.network.ServerAlertManager.registerTestAlert(context)
                                    isTestingTelegramAlert = false
                                    when (result) {
                                        is com.tivipro.data.network.ServerAlertResult.Registered -> {
                                            telegramTestMessage = "Alerta de prueba registrada en el servidor. Recibirás el aviso en Telegram en aproximadamente 1 minuto."
                                            telegramTestIsError = false
                                        }
                                        is com.tivipro.data.network.ServerAlertResult.Error -> {
                                            telegramTestMessage = "Error al registrar alerta de prueba: ${result.message}"
                                            telegramTestIsError = true
                                        }
                                        else -> Unit
                                    }
                                }
                            }
                        },
                        onConfigureTelegram = {
                            if (!isPremium) {
                                android.widget.Toast.makeText(
                                    context,
                                    "La función de alertas por Telegram está disponible solo en la versión Premium",
                                    android.widget.Toast.LENGTH_SHORT
                                ).show()
                            } else {
                                showTelegramQrDialog = true
                            }
                        },
                        onClearTelegram = {
                            com.tivipro.data.network.TelegramAlertManager.clearTelegramConfig(context)
                            telegramUser = ""
                            telegramTestMessage = null
                            settingsScope.launch {
                                try {
                                    com.tivipro.data.network.DeviceManager.syncTelegramUserToDatabase(context, "")
                                } catch (_: Exception) {}
                            }
                        },
                        firstItemFocusRequester = contentFirstFocusRequester,
                        topTabFocusRequester = activeTabFocusRequester
                    )
                }

                AppSettingsTab.ABOUT -> {
                    AboutSettingsSection(
                        isPremium = isPremium,
                        appVersionName = appVersionName,
                        deviceId = deviceId,
                        isCheckingUpdate = isCheckingUpdate,
                        updateStatusMessage = updateStatusMessage,
                        onShowReleaseNotes = {
                            settingsScope.launch {
                                val notes = UpdateManager.fetchCurrentReleaseNotes(context)
                                dynamicReleaseNotesInfo = notes
                                showCurrentReleaseNotes = true
                            }
                        },
                        onCheckUpdate = {
                            isCheckingUpdate = true
                            updateStatusMessage = null
                            settingsScope.launch {
                                val info = UpdateManager.checkForUpdate(context)
                                isCheckingUpdate = false
                                if (info.isUpdateAvailable) {
                                    manualUpdateInfo = info
                                } else {
                                    updateStatusMessage = "TiviPro está actualizado a la última versión."
                                }
                            }
                        },
                        onShowAboutDialog = { showAboutDialog = true },
                        onShowSupportDialog = { showSupportQrDialog = true },
                        onAccountClick = { viewModel.navigateTo(AppScreen.LOGIN) },
                        onLogoutClick = onLogoutClick,
                        firstItemFocusRequester = contentFirstFocusRequester,
                        topTabFocusRequester = activeTabFocusRequester
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
        }
    }
}

@Composable
private fun PlayerSettingsSection(
    selectedDecoder: String,
    onDecoderSelected: (String) -> Unit,
    selectedAspectRatio: String,
    onAspectRatioSelected: (String) -> Unit,
    selectedBuffer: String,
    onBufferSelected: (String) -> Unit,
    firstItemFocusRequester: FocusRequester,
    topTabFocusRequester: FocusRequester
) {
    // Section 1: Player Decoder Settings
    SettingsCard(
        title = "MODO DE DECODIFICADOR",
        icon = Icons.Rounded.Memory
    ) {
        val decoders = listOf("Hardware (HW)", "Software (SW)", "Automático")
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            decoders.forEachIndexed { index, mode ->
                val isSelected = selectedDecoder == mode
                FocusableCard(
                    onClick = { onDecoderSelected(mode) },
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier
                        .then(if (index == 0) Modifier.focusRequester(firstItemFocusRequester) else Modifier)
                        .focusProperties { up = topTabFocusRequester }
                ) {
                    Box(
                        modifier = Modifier
                            .background(if (isSelected) OrangePrimary else Color(0xFF222232))
                            .border(
                                width = if (isSelected) 2.dp else 1.dp,
                                color = if (isSelected) OrangeGlow else Color(0xFF33334A),
                                shape = RoundedCornerShape(18.dp)
                            )
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = mode,
                            color = if (isSelected) Color.White else TextSecondary,
                            fontSize = 12.sp,
                            fontWeight = if (isSelected) FontWeight.ExtraBold else FontWeight.Medium
                        )
                    }
                }
            }
        }
    }

    // Section 2: Aspect Ratio Preference
    SettingsCard(
        title = "RELACIÓN DE ASPECTO",
        icon = Icons.Rounded.AspectRatio
    ) {
        val aspectRatios = listOf("Ajustar a Pantalla", "16:9", "Zoom", "Estirar")
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            aspectRatios.forEach { ratio ->
                val isSelected = selectedAspectRatio == ratio
                FocusableCard(
                    onClick = { onAspectRatioSelected(ratio) },
                    shape = RoundedCornerShape(18.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .background(if (isSelected) OrangePrimary else Color(0xFF222232))
                            .border(
                                width = if (isSelected) 2.dp else 1.dp,
                                color = if (isSelected) OrangeGlow else Color(0xFF33334A),
                                shape = RoundedCornerShape(18.dp)
                            )
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = ratio,
                            color = if (isSelected) Color.White else TextSecondary,
                            fontSize = 12.sp,
                            fontWeight = if (isSelected) FontWeight.ExtraBold else FontWeight.Medium
                        )
                    }
                }
            }
        }
    }

    // Section 3: Buffer Settings
    SettingsCard(
        title = "TAMAÑO DE BÚFER",
        icon = Icons.Rounded.Speed
    ) {
        val buffers = listOf("Pequeño (1s)", "Mediano (3s)", "Grande (5s)")
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            buffers.forEach { buf ->
                val isSelected = selectedBuffer == buf
                FocusableCard(
                    onClick = { onBufferSelected(buf) },
                    shape = RoundedCornerShape(18.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .background(if (isSelected) OrangePrimary else Color(0xFF222232))
                            .border(
                                width = if (isSelected) 2.dp else 1.dp,
                                color = if (isSelected) OrangeGlow else Color(0xFF33334A),
                                shape = RoundedCornerShape(18.dp)
                            )
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = buf,
                            color = if (isSelected) Color.White else TextSecondary,
                            fontSize = 12.sp,
                            fontWeight = if (isSelected) FontWeight.ExtraBold else FontWeight.Medium
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ServerSettingsSection(
    savedPlaylists: List<com.tivipro.model.SavedPlaylist>,
    playlistStatusMessage: String?,
    onSwitchPlaylist: (com.tivipro.model.SavedPlaylist) -> Unit,
    onEditPlaylist: (com.tivipro.model.SavedPlaylist) -> Unit,
    onDeletePlaylist: (com.tivipro.model.SavedPlaylist) -> Unit,
    onAddPlaylistClick: () -> Unit,
    currentEpgSource: com.tivipro.data.repository.EpgSourceMode,
    onEpgSourceSelected: (com.tivipro.data.repository.EpgSourceMode) -> Unit,
    hasCategories: Boolean,
    onManageCategoriesClick: () -> Unit,
    firstItemFocusRequester: FocusRequester,
    topTabFocusRequester: FocusRequester
) {
    // Gestión de Múltiples Playlists
    SettingsCard(
        title = "GESTIÓN DE MÚLTIPLES PLAYLISTS / LISTAS",
        icon = Icons.Rounded.ListAlt
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = "Añade varios servidores o listas M3U/M3U8 y cambia entre ellos rápidamente.",
                fontSize = 12.sp,
                color = TextMuted
            )

            savedPlaylists.forEachIndexed { plIndex, pl ->
                val isFirstRow = plIndex == 0
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(SurfaceDarkCard, RoundedCornerShape(8.dp))
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = pl.name,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                                fontSize = 13.sp
                            )
                            if (pl.isActive) {
                                Surface(color = Color(0xFF00C853), shape = RoundedCornerShape(4.dp)) {
                                    Text(
                                        "ACTIVA",
                                        color = Color.White,
                                        fontSize = 9.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                                    )
                                }
                            }
                        }
                        Text(
                            text = if (pl.mode == DataSourceMode.XTREAM) "Xtream: ${pl.serverUrl}" else "M3U: ${pl.m3uUrl}",
                            fontSize = 10.sp,
                            color = TextMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        if (!pl.isActive) {
                            FocusableCard(
                                onClick = { onSwitchPlaylist(pl) },
                                shape = RoundedCornerShape(6.dp),
                                colors = CardDefaults.cardColors(containerColor = OrangePrimary),
                                modifier = Modifier
                                    .then(if (isFirstRow) Modifier.focusRequester(firstItemFocusRequester).focusProperties { up = topTabFocusRequester } else Modifier)
                            ) {
                                Box(modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)) {
                                    Text("USAR", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = Color.White)
                                }
                            }
                        }

                        FocusableCard(
                            onClick = { onEditPlaylist(pl) },
                            shape = RoundedCornerShape(6.dp),
                            colors = CardDefaults.cardColors(containerColor = Color(0xFF2A2A40)),
                            modifier = Modifier
                                .then(
                                    if (isFirstRow) {
                                        Modifier
                                            .then(if (pl.isActive) Modifier.focusRequester(firstItemFocusRequester) else Modifier)
                                            .focusProperties { up = topTabFocusRequester }
                                    } else Modifier
                                )
                        ) {
                            Box(modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)) {
                                Text("EDITAR", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = Color.White)
                            }
                        }

                        if (!pl.isActive) {
                            FocusableCard(
                                onClick = { onDeletePlaylist(pl) },
                                shape = RoundedCornerShape(6.dp),
                                colors = CardDefaults.cardColors(containerColor = Color(0xFF3A1E28)),
                                modifier = Modifier.then(if (isFirstRow) Modifier.focusProperties { up = topTabFocusRequester } else Modifier)
                            ) {
                                Box(modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)) {
                                    Text("BORRAR", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = Color(0xFFFF3366))
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(4.dp))

            FocusableCard(
                onClick = onAddPlaylistClick,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(42.dp)
                    .then(
                        if (savedPlaylists.isEmpty()) {
                            Modifier
                                .focusRequester(firstItemFocusRequester)
                                .focusProperties { up = topTabFocusRequester }
                        } else Modifier
                    ),
                shape = RoundedCornerShape(8.dp),
                colors = CardDefaults.cardColors(containerColor = Color(0xFF2A2A40))
            ) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text("+ AÑADIR NUEVA LISTA / SERVIDOR", fontWeight = FontWeight.Bold, fontSize = 12.sp, color = Color.White)
                }
            }

            playlistStatusMessage?.let { msg ->
                Text(text = msg, color = OrangeGlow, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            }
        }
    }

    // Fuente de Guía de Programación (EPG)
    SettingsCard(
        title = "FUENTE DE GUÍA DE PROGRAMACIÓN (EPG)",
        icon = Icons.Rounded.Schedule,
        iconTint = Color(0xFF0088FF)
    ) {
        Column {
            Text(
                text = "Selecciona el origen de la guía EPG para la lista de canales de TV:",
                fontSize = 12.sp,
                color = TextMuted
            )
            Spacer(modifier = Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                val sources = listOf(
                    com.tivipro.data.repository.EpgSourceMode.TIVIPRO to "TiviPro (Guía Integrada)",
                    com.tivipro.data.repository.EpgSourceMode.PROVIDER to "Proveedor IPTV (Servidor)"
                )
                sources.forEach { (mode, label) ->
                    val isSelected = currentEpgSource == mode
                    FocusableCard(
                        onClick = { onEpgSourceSelected(mode) },
                        shape = RoundedCornerShape(20.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .background(if (isSelected) Color(0xFF0088FF) else Color(0xFF1F1F30))
                                .border(
                                    width = if (isSelected) 0.dp else 1.dp,
                                    color = if (isSelected) Color.Transparent else Color(0xFF33334A),
                                    shape = RoundedCornerShape(20.dp)
                                )
                                .padding(horizontal = 14.dp, vertical = 8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = label,
                                color = if (isSelected) Color.White else TextSecondary,
                                fontSize = 13.sp,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                            )
                        }
                    }
                }
            }
        }
    }

    // Gestión y Orden de Categorías de TV
    if (hasCategories) {
        SettingsCard(
            title = "GESTIÓN Y ORDEN DE CATEGORÍAS DE TV",
            icon = Icons.Rounded.VisibilityOff
        ) {
            Column {
                Text(
                    text = "Ordena las categorías de canales a tu gusto y oculta las que no te interesen.",
                    fontSize = 12.sp,
                    color = TextMuted
                )
                Spacer(modifier = Modifier.height(10.dp))
                FocusableCard(
                    onClick = onManageCategoriesClick,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(44.dp),
                    shape = RoundedCornerShape(10.dp),
                    enableScale = false,
                    colors = CardDefaults.cardColors(containerColor = Color(0xFF2A2A40))
                ) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text("GESTIONAR Y ORDENAR CATEGORÍAS", fontWeight = FontWeight.Bold, fontSize = 13.sp, color = Color.White)
                    }
                }
            }
        }
    }
}

@Composable
private fun CloudSettingsSection(
    isDriveSupported: Boolean,
    driveUiState: com.tivipro.data.gdrive.DriveUiState,
    isPremium: Boolean,
    onDriveUpload: () -> Unit,
    onDriveRestore: () -> Unit,
    onDriveLogout: () -> Unit,
    onDriveConnect: () -> Unit,
    onDriveAutoBackupChange: (Boolean) -> Unit,
    traktUiState: com.tivipro.data.trakt.TraktUiState,
    isTraktSyncing: Boolean,
    onTraktSync: () -> Unit,
    onTraktLogout: () -> Unit,
    onTraktMobileLogin: () -> Unit,
    onTraktDeviceLogin: () -> Unit,
    telegramUser: String,
    telegramLeadMinutes: Int,
    onTelegramLeadMinutesChange: (Int) -> Unit,
    isTestingTelegramAlert: Boolean,
    telegramTestMessage: String?,
    telegramTestIsError: Boolean,
    onTestTelegramAlert: () -> Unit,
    onConfigureTelegram: () -> Unit,
    onClearTelegram: () -> Unit,
    firstItemFocusRequester: FocusRequester,
    topTabFocusRequester: FocusRequester
) {
    // Google Drive
    SettingsCard(
        title = "COPIA DE SEGURIDAD EN GOOGLE DRIVE (NUBE)",
        icon = Icons.Rounded.Cloud,
        iconTint = if (isDriveSupported) Color(0xFF4285F4) else Color.Gray
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (!isDriveSupported) {
                Text(
                    text = "Google Drive no está disponible en este dispositivo (Android TV / Fire TV).",
                    fontSize = 12.sp,
                    color = OrangeGlow
                )
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (driveUiState.isLoggedIn) "Conectado a Google Drive" else "Desconectado de Google Drive",
                            color = if (driveUiState.isLoggedIn) Color(0xFF4285F4) else TextMuted,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = if (!driveUiState.lastModifiedTime.isNullOrBlank()) "Última copia en Drive: ${driveUiState.lastModifiedTime}" else "Sin copia en Drive todavía.",
                            fontSize = 11.sp,
                            color = TextMuted
                        )
                    }

                    if (driveUiState.isLoggedIn) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FocusableCard(
                                onClick = onDriveUpload,
                                shape = RoundedCornerShape(12.dp),
                                colors = CardDefaults.cardColors(containerColor = Color(0xFF1B2B3C)),
                                modifier = Modifier
                                    .focusRequester(firstItemFocusRequester)
                                    .focusProperties { up = topTabFocusRequester }
                            ) {
                                Text("GUARDAR COPIA", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp))
                            }
                            FocusableCard(
                                onClick = onDriveRestore,
                                shape = RoundedCornerShape(12.dp),
                                colors = CardDefaults.cardColors(containerColor = Color(0xFF1B2B3C)),
                                modifier = Modifier.focusProperties { up = topTabFocusRequester }
                            ) {
                                Text("RESTAURAR", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp))
                            }
                            FocusableCard(
                                onClick = onDriveLogout,
                                shape = RoundedCornerShape(12.dp),
                                colors = CardDefaults.cardColors(containerColor = Color(0xFF3A1C1C)),
                                modifier = Modifier.focusProperties { up = topTabFocusRequester }
                            ) {
                                Text("DESCONECTAR", color = Color(0xFFFF5252), fontSize = 11.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp))
                            }
                        }
                    } else {
                        FocusableCard(
                            onClick = onDriveConnect,
                            shape = RoundedCornerShape(12.dp),
                            colors = CardDefaults.cardColors(containerColor = Color(0xFF4285F4)),
                            modifier = Modifier
                                .focusRequester(firstItemFocusRequester)
                                .focusProperties { up = topTabFocusRequester }
                        ) {
                            Text("VINCULAR GOOGLE", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp))
                        }
                    }
                }

                if (driveUiState.isLoggedIn) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Copia automática en Drive (cada 24h)",
                            color = Color.White,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium
                        )
                        Switch(
                            checked = driveUiState.isAutoBackupEnabled,
                            onCheckedChange = onDriveAutoBackupChange,
                            colors = SwitchDefaults.colors(checkedThumbColor = Color(0xFF4285F4))
                        )
                    }
                }

                if (!driveUiState.errorMessage.isNullOrBlank()) {
                    Text(text = driveUiState.errorMessage, color = Color(0xFFFF5252), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
                if (!driveUiState.successMessage.isNullOrBlank()) {
                    Text(text = driveUiState.successMessage, color = Color(0xFF00E676), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }

    // Trakt.tv
    val traktGetsInitialFocus = !isDriveSupported
    SettingsCard(
        title = "SINCRONIZACIÓN CON TRAKT.TV",
        icon = Icons.Rounded.Movie,
        iconTint = Color(0xFFED1C24)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        val userText = if (traktUiState.isLoggedIn) {
                            val u = traktUiState.userProfile
                            if (u != null && u.name.isNullOrBlank().not()) "Conectado como ${u.name} (@${u.username})" else "Conectado como @${u?.username ?: "Usuario"}"
                        } else "Estado: Desconectado"

                        Text(
                            text = userText,
                            color = if (traktUiState.isLoggedIn) Color(0xFF00E676) else TextMuted,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold
                        )

                        if (traktUiState.userProfile?.isVip == true) {
                            Surface(
                                color = Color(0xFFED1C24),
                                shape = RoundedCornerShape(4.dp)
                            ) {
                                Text(
                                    text = "VIP",
                                    color = Color.White,
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Black,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(2.dp))

                    Text(
                        text = "Sincroniza tus películas y series vistas, listas personalizadas e historial con tu cuenta de Trakt.tv.",
                        fontSize = 11.5.sp,
                        color = TextMuted
                    )
                }

                if (traktUiState.isLoggedIn) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FocusableCard(
                            onClick = onTraktSync,
                            shape = RoundedCornerShape(12.dp),
                            colors = CardDefaults.cardColors(containerColor = Color(0xFF1B2B3C)),
                            modifier = Modifier.then(
                                if (traktGetsInitialFocus) {
                                    Modifier
                                        .focusRequester(firstItemFocusRequester)
                                        .focusProperties { up = topTabFocusRequester }
                                } else Modifier
                            )
                        ) {
                            Text(
                                text = if (isTraktSyncing) "SINCRONIZANDO..." else "SINCRONIZAR AHORA",
                                color = Color.White,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }

                        FocusableCard(
                            onClick = onTraktLogout,
                            shape = RoundedCornerShape(12.dp),
                            colors = CardDefaults.cardColors(containerColor = Color(0xFF3A1C1C)),
                            modifier = Modifier.then(
                                if (traktGetsInitialFocus) Modifier.focusProperties { up = topTabFocusRequester } else Modifier
                            )
                        ) {
                            Text(
                                text = "DESCONECTAR",
                                color = Color(0xFFFF5252),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                    }
                } else {
                    FocusableCard(
                        onClick = onTraktDeviceLogin,
                        shape = RoundedCornerShape(12.dp),
                        colors = CardDefaults.cardColors(containerColor = Color(0xFFED1C24)),
                        modifier = Modifier.then(
                            if (traktGetsInitialFocus) {
                                Modifier
                                    .focusRequester(firstItemFocusRequester)
                                    .focusProperties { up = topTabFocusRequester }
                            } else Modifier
                        )
                    ) {
                        Text(
                            text = "VINCULAR CUENTA TRAKT",
                            color = Color.White,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                        )
                    }
                }
            }

            if (!traktUiState.errorMessage.isNullOrBlank()) {
                Text(
                    text = traktUiState.errorMessage!!,
                    color = Color(0xFFFF5252),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }

    // Alertas de Eventos Deportivos (Telegram)
    SettingsCard(
        title = "ALERTAS DE EVENTOS DEPORTIVOS (@tivipro_bot)",
        icon = Icons.Rounded.Send
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (!isPremium) {
                Surface(
                    color = Color(0xFF2B1A0E),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, OrangePrimary),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(text = "⭐", fontSize = 15.sp)
                        Text(
                            text = "La función de alertas automáticas por Telegram está disponible exclusivamente para usuarios Premium.",
                            color = OrangeGlow,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            if (telegramUser.isNotBlank()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(SurfaceDarkCard, RoundedCornerShape(10.dp))
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "ID DE TELEGRAM VINCULADO:",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = TextMuted
                        )
                        Spacer(modifier = Modifier.height(3.dp))
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Surface(color = Color(0xFF00C853), shape = RoundedCornerShape(4.dp)) {
                                Text("ACTIVO", color = Color.White, fontSize = 9.sp, fontWeight = FontWeight.Black, modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp))
                            }
                            Text(
                                text = telegramUser,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FocusableCard(
                            onClick = onConfigureTelegram,
                            shape = RoundedCornerShape(6.dp),
                            colors = CardDefaults.cardColors(containerColor = Color(0xFF2A2A40))
                        ) {
                            Box(modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp), contentAlignment = Alignment.Center) {
                                Text("CAMBIAR", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = Color.White)
                            }
                        }

                        FocusableCard(
                            onClick = onClearTelegram,
                            shape = RoundedCornerShape(6.dp),
                            colors = CardDefaults.cardColors(containerColor = Color(0xFF3A1E28))
                        ) {
                            Box(modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp), contentAlignment = Alignment.Center) {
                                Text("ELIMINAR", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = Color(0xFFFF3366))
                            }
                        }
                    }
                }
            } else {
                Text(
                    text = "Vincula tu dispositivo TiviPro para recibir avisos automáticos en Telegram antes del comienzo de tus eventos deportivos favoritos:",
                    fontSize = 12.sp,
                    color = TextMuted
                )

                FocusableCard(
                    onClick = onConfigureTelegram,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(44.dp),
                    shape = RoundedCornerShape(10.dp),
                    enableScale = false,
                    colors = CardDefaults.cardColors(containerColor = OrangePrimary)
                ) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text(
                            text = "CONFIGURAR ALERTAS DE TELEGRAM",
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp,
                            color = Color.White
                        )
                    }
                }
            }

            // Explanation that alerts are sent from server even if TV is off
            Text(
                text = "Los avisos los envía nuestro servidor por Telegram aunque la tele esté apagada.",
                fontSize = 11.5.sp,
                color = TextMuted
            )

            // Lead time selector (5 / 10 / 15 minutes)
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "ANTELACIÓN DEL AVISO",
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    color = TextMuted
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    com.tivipro.data.network.ServerAlertManager.VALID_LEAD_TIMES.forEach { mins ->
                        val isSelected = telegramLeadMinutes == mins
                        FocusableCard(
                            onClick = { onTelegramLeadMinutesChange(mins) },
                            shape = RoundedCornerShape(18.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .background(if (isSelected) OrangePrimary else Color(0xFF222232))
                                    .border(
                                        width = if (isSelected) 2.dp else 1.dp,
                                        color = if (isSelected) OrangeGlow else Color(0xFF33334A),
                                        shape = RoundedCornerShape(18.dp)
                                    )
                                    .padding(horizontal = 14.dp, vertical = 6.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "$mins min",
                                    color = if (isSelected) Color.White else TextSecondary,
                                    fontSize = 12.sp,
                                    fontWeight = if (isSelected) FontWeight.ExtraBold else FontWeight.Medium
                                )
                            }
                        }
                    }
                }
            }

            // Test alert button (registers a test event starting in 11 minutes -> Telegram arrives in ~1 min)
            FocusableCard(
                onClick = onTestTelegramAlert,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(42.dp),
                shape = RoundedCornerShape(10.dp),
                enableScale = false,
                colors = CardDefaults.cardColors(containerColor = Color(0xFF2A2A40))
            ) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    if (isTestingTelegramAlert) {
                        CircularProgressIndicator(color = Color.White, modifier = Modifier.size(18.dp))
                    } else {
                        Text(
                            text = "PROBAR ALERTA",
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp,
                            color = Color.White
                        )
                    }
                }
            }

            telegramTestMessage?.let { msg ->
                Text(
                    text = msg,
                    color = if (telegramTestIsError) Color(0xFFFF5252) else StatusSuccess,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
private fun AboutSettingsSection(
    isPremium: Boolean,
    appVersionName: String,
    deviceId: String,
    isCheckingUpdate: Boolean,
    updateStatusMessage: String?,
    onShowReleaseNotes: () -> Unit,
    onCheckUpdate: () -> Unit,
    onShowAboutDialog: () -> Unit,
    onShowSupportDialog: () -> Unit,
    onAccountClick: () -> Unit,
    onLogoutClick: () -> Unit,
    firstItemFocusRequester: FocusRequester,
    topTabFocusRequester: FocusRequester
) {
    // Actualización de Software
    SettingsCard(
        title = "ACTUALIZACIÓN DE SOFTWARE",
        icon = Icons.Rounded.SystemUpdate
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Comprueba si existe una versión más reciente de TiviPro:",
                    fontSize = 12.sp,
                    color = TextMuted,
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 8.dp)
                )

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (isPremium) {
                        androidx.compose.foundation.Image(
                            painter = androidx.compose.ui.res.painterResource(id = com.tivipro.R.drawable.logoprem),
                            contentDescription = "Logo Premium",
                            modifier = Modifier.size(44.dp)
                        )
                    }

                    Column(
                        horizontalAlignment = Alignment.End,
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        FocusableCard(
                            onClick = onShowReleaseNotes,
                            shape = RoundedCornerShape(6.dp),
                            modifier = Modifier
                                .focusRequester(firstItemFocusRequester)
                                .focusProperties { up = topTabFocusRequester }
                        ) {
                            Box(
                                modifier = Modifier
                                    .background(Color(0xFF2A2A40))
                                    .padding(horizontal = 8.dp, vertical = 4.dp)
                            ) {
                                Text(
                                    text = "Versión actual: v$appVersionName",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White
                                )
                            }
                        }

                        Text(
                            text = "ID: $deviceId",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = OrangeGlow
                        )
                    }
                }
            }

            FocusableCard(
                onClick = onCheckUpdate,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(44.dp),
                shape = RoundedCornerShape(10.dp),
                enableScale = false,
                colors = CardDefaults.cardColors(containerColor = Color(0xFF2A2A40))
            ) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    if (isCheckingUpdate) {
                        CircularProgressIndicator(color = Color.White, modifier = Modifier.size(20.dp))
                    } else {
                        Text("BUSCAR ACTUALIZACIÓN", fontWeight = FontWeight.Bold, fontSize = 13.sp, color = Color.White)
                    }
                }
            }

            updateStatusMessage?.let { msg ->
                Text(
                    text = msg,
                    color = StatusSuccess,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }

    // Guía de uso / Soporte
    SettingsCard(
        title = "GUÍA DE USO/SOPORTE",
        icon = Icons.Rounded.Info
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = "Consulta las instrucciones de uso, trucos de navegación D-Pad y soporte técnico oficial.",
                fontSize = 12.sp,
                color = TextMuted
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                FocusableCard(
                    onClick = onShowAboutDialog,
                    modifier = Modifier
                        .weight(1f)
                        .height(44.dp),
                    shape = RoundedCornerShape(10.dp),
                    enableScale = false,
                    colors = CardDefaults.cardColors(containerColor = Color(0xFF2A2A40))
                ) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text("CÓMO USAR LA APP", fontWeight = FontWeight.Bold, fontSize = 12.sp, color = Color.White)
                    }
                }

                FocusableCard(
                    onClick = onShowSupportDialog,
                    modifier = Modifier
                        .weight(1f)
                        .height(44.dp),
                    shape = RoundedCornerShape(10.dp),
                    enableScale = false,
                    colors = CardDefaults.cardColors(containerColor = OrangePrimary)
                ) {
                    Row(
                        modifier = Modifier.fillMaxSize(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Text("SOPORTE", fontWeight = FontWeight.Bold, fontSize = 12.sp, color = Color.White)
                    }
                }
            }
        }
    }

    // Gestión de Servidor / Cuenta y Cierre de Sesión
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = SurfaceDark)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text(
                text = "GESTIÓN DE SERVIDOR",
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                color = TextMuted
            )

            Spacer(modifier = Modifier.height(10.dp))

            FocusableCard(
                onClick = onAccountClick,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(44.dp),
                shape = RoundedCornerShape(10.dp),
                enableScale = false,
                colors = CardDefaults.cardColors(containerColor = Color(0xFF2A2A40))
            ) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text("MI CUENTA", fontWeight = FontWeight.Bold, fontSize = 13.sp, color = Color.White)
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            FocusableCard(
                onClick = onLogoutClick,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(44.dp),
                shape = RoundedCornerShape(10.dp),
                enableScale = false,
                colors = CardDefaults.cardColors(containerColor = StatusError),
                focusedBorderColor = Color(0xFFFFD700)
            ) {
                Row(
                    modifier = Modifier.fillMaxSize(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PowerSettingsNew,
                        contentDescription = "Cerrar Sesión",
                        tint = Color.White
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "DESCONECTARSE DE LA CUENTA",
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        fontSize = 13.sp
                    )
                }
            }
        }
    }
}



@Composable
fun CategoryManagementDialog(
    categories: List<com.tivipro.model.Category>,
    hiddenCategoryIds: Set<String>,
    isPremium: Boolean,
    onToggleHidden: (String) -> Unit,
    onToggleAllHidden: (Boolean) -> Unit,
    onReorder: (List<com.tivipro.model.Category>) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current

    Dialog(
        onDismissRequest = onDismiss,
        properties = androidx.compose.ui.window.DialogProperties(
            usePlatformDefaultWidth = false
        )
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.96f)
                .clip(RoundedCornerShape(20.dp)),
            color = SurfaceDark
        ) {
            Column(modifier = Modifier.padding(18.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "GESTIÓN DE CATEGORÍAS",
                        color = Color.White,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold
                    )
                    IconButton(onClick = onDismiss) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Cerrar",
                            tint = Color.White
                        )
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                Text(
                    text = "Ordena las categorías de canales a tu gusto y oculta las que no te interesen.",
                    fontSize = 12.sp,
                    color = TextMuted
                )

                if (!isPremium) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Surface(
                        color = Color(0xFF2B1A0E),
                        shape = RoundedCornerShape(10.dp),
                        border = androidx.compose.foundation.BorderStroke(1.dp, OrangePrimary),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(text = "⭐", fontSize = 15.sp)
                            Text(
                                text = "La opción de ordenar las categorías solo está disponible para usuarios Premium.",
                                color = OrangeGlow,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                val allHidden = categories.isNotEmpty() && categories.all { hiddenCategoryIds.contains(it.id) }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "CATEGORÍAS (${categories.size})",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = TextMuted
                    )

                    FocusableCard(
                        onClick = {
                            val hide = !allHidden
                            onToggleAllHidden(hide)
                        },
                        shape = RoundedCornerShape(6.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = if (allHidden) Color(0xFF0C2B1D) else Color(0xFF2B0C15)
                        )
                    ) {
                        Box(
                            modifier = Modifier
                                .border(
                                    1.dp,
                                    if (allHidden) Color(0xFF00E676) else Color(0xFFFF3366),
                                    RoundedCornerShape(6.dp)
                                )
                                .padding(horizontal = 10.dp, vertical = 4.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = if (allHidden) "👁 MOSTRAR TODAS" else "👁 OCULTAR TODAS",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (allHidden) Color(0xFF00E676) else Color(0xFFFF3366)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                LazyColumn(
                    modifier = Modifier.heightIn(max = 420.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    itemsIndexed(categories) { index, cat ->
                        val isHidden = hiddenCategoryIds.contains(cat.id)

                        fun handleReorderAction(action: () -> Unit) {
                            if (!isPremium) {
                                android.widget.Toast.makeText(
                                    context,
                                    "La ordenación de categorías solo está disponible en la versión Premium",
                                    android.widget.Toast.LENGTH_SHORT
                                ).show()
                            } else {
                                action()
                            }
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(SurfaceDarkCard, RoundedCornerShape(8.dp))
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = cat.name,
                                color = if (isHidden) TextMuted else Color.White,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(end = 12.dp)
                            )

                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                var focusRequestedByReorder by remember { mutableStateOf(false) }
                                val cardFocusRequester = remember(cat.id) { androidx.compose.ui.focus.FocusRequester() }

                                LaunchedEffect(focusRequestedByReorder) {
                                    if (focusRequestedByReorder) {
                                        try {
                                            cardFocusRequester.requestFocus()
                                        } catch (_: Exception) {}
                                        focusRequestedByReorder = false
                                    }
                                }

                                if (isPremium) {
                                    // 1. Move to Top (⏫)
                                    FocusableCard(
                                        onClick = {
                                            if (index > 0) {
                                                focusRequestedByReorder = true
                                                val mutable = categories.toMutableList()
                                                val item = mutable.removeAt(index)
                                                mutable.add(0, item)
                                                onReorder(mutable)
                                            }
                                        },
                                        shape = RoundedCornerShape(4.dp),
                                        modifier = Modifier.size(28.dp).focusRequester(cardFocusRequester),
                                        colors = CardDefaults.cardColors(containerColor = Color(0xFF1B1B2C))
                                    ) {
                                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                            Text("⏫", fontSize = 11.sp)
                                        }
                                    }

                                    // 2. Move Up (↑)
                                    FocusableCard(
                                        onClick = {
                                            if (index > 0) {
                                                focusRequestedByReorder = true
                                                val mutable = categories.toMutableList()
                                                val item = mutable.removeAt(index)
                                                mutable.add(index - 1, item)
                                                onReorder(mutable)
                                            }
                                        },
                                        shape = RoundedCornerShape(4.dp),
                                        modifier = Modifier.size(28.dp).focusRequester(cardFocusRequester),
                                        colors = CardDefaults.cardColors(containerColor = Color(0xFF1B1B2C))
                                    ) {
                                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                            Text("↑", fontSize = 12.sp, color = OrangePrimary, fontWeight = FontWeight.Bold)
                                        }
                                    }

                                    // 3. Move Down (↓)
                                    FocusableCard(
                                        onClick = {
                                            if (index < categories.size - 1) {
                                                focusRequestedByReorder = true
                                                val mutable = categories.toMutableList()
                                                val item = mutable.removeAt(index)
                                                mutable.add(index + 1, item)
                                                onReorder(mutable)
                                            }
                                        },
                                        shape = RoundedCornerShape(4.dp),
                                        modifier = Modifier.size(28.dp).focusRequester(cardFocusRequester),
                                        colors = CardDefaults.cardColors(containerColor = Color(0xFF1B1B2C))
                                    ) {
                                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                            Text("↓", fontSize = 12.sp, color = OrangePrimary, fontWeight = FontWeight.Bold)
                                        }
                                    }

                                    // 4. Move to Bottom (⏬)
                                    FocusableCard(
                                        onClick = {
                                            if (index < categories.size - 1) {
                                                focusRequestedByReorder = true
                                                val mutable = categories.toMutableList()
                                                val item = mutable.removeAt(index)
                                                mutable.add(item)
                                                onReorder(mutable)
                                            }
                                        },
                                        shape = RoundedCornerShape(4.dp),
                                        modifier = Modifier.size(28.dp).focusRequester(cardFocusRequester),
                                        colors = CardDefaults.cardColors(containerColor = Color(0xFF1B1B2C))
                                    ) {
                                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                            Text("⏬", fontSize = 11.sp)
                                        }
                                    }

                                    Spacer(modifier = Modifier.width(6.dp))
                                }

                                // 5. Visibility Toggle Button (👁️ Visible / 👁️ Oculta)
                                val visBgColor = if (!isHidden) Color(0xFF0C2B1D) else Color(0xFF2B0C15)
                                val visBorderColor = if (!isHidden) Color(0xFF00E676) else Color(0xFFFF3366)
                                val visText = if (!isHidden) "👁 Visible" else "👁 Oculta"

                                FocusableCard(
                                    onClick = { 
                                        focusRequestedByReorder = true
                                        onToggleHidden(cat.id) 
                                    },
                                    shape = RoundedCornerShape(8.dp),
                                    modifier = Modifier.height(30.dp).focusRequester(cardFocusRequester),
                                    colors = CardDefaults.cardColors(containerColor = visBgColor)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .border(1.dp, visBorderColor, RoundedCornerShape(8.dp))
                                            .padding(horizontal = 10.dp, vertical = 4.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = visText,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = visBorderColor
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun AddPlaylistDialog(
    initialPlaylist: com.tivipro.model.SavedPlaylist? = null,
    onSave: (com.tivipro.model.SavedPlaylist) -> Unit,
    onDismiss: () -> Unit
) {
    var name by remember { mutableStateOf(initialPlaylist?.name ?: "") }
    var selectedTab by remember { mutableStateOf(if (initialPlaylist?.mode == DataSourceMode.M3U) com.tivipro.ui.viewmodel.LoginTab.M3U else com.tivipro.ui.viewmodel.LoginTab.XTREAM) }
    var serverUrl by remember { mutableStateOf(initialPlaylist?.serverUrl ?: "") }
    var username by remember { mutableStateOf(initialPlaylist?.username ?: "") }
    var password by remember { mutableStateOf(initialPlaylist?.password ?: "") }
    var m3uUrl by remember { mutableStateOf(initialPlaylist?.m3uUrl ?: "") }

    val context = LocalContext.current
    val deviceId = remember { com.tivipro.data.network.DeviceManager.getDeviceId(context) }
    val qrUrl = remember(deviceId) { "https://tivipro.duckdns.org/tivipro/config.php?id=$deviceId" }
    val qrCodeApiUrl = remember(qrUrl) { com.tivipro.ui.components.QrCodeGenerator.getQrCodeUrl(qrUrl) }

    LaunchedEffect(selectedTab) {
        if (selectedTab == com.tivipro.ui.viewmodel.LoginTab.QR) {
            while (isActive) {
                kotlinx.coroutines.delay(2000)
                try {
                    val creds = com.tivipro.data.network.DeviceManager.pollQrLoginCredentials(context)
                    if (creds != null) {
                        if (creds.usuario.isNotBlank() && creds.password.isNotBlank()) {
                            val sUrl = if (creds.url.isNotBlank()) creds.url else "https://tivipro.duckdns.org"
                            val plName = name.ifBlank { "Xtream Playlist" }
                            val targetId = initialPlaylist?.id ?: java.util.UUID.randomUUID().toString()
                            val isCurrentlyActive = initialPlaylist?.isActive ?: false
                            val newPl = com.tivipro.model.SavedPlaylist(
                                id = targetId,
                                name = plName,
                                mode = DataSourceMode.XTREAM,
                                serverUrl = sUrl,
                                username = creds.usuario,
                                password = creds.password,
                                m3uUrl = "",
                                isActive = isCurrentlyActive
                            )
                            onSave(newPl)
                            break
                        } else if (creds.url.isNotBlank()) {
                            val plName = name.ifBlank { "M3U Playlist" }
                            val targetId = initialPlaylist?.id ?: java.util.UUID.randomUUID().toString()
                            val isCurrentlyActive = initialPlaylist?.isActive ?: false
                            val newPl = com.tivipro.model.SavedPlaylist(
                                id = targetId,
                                name = plName,
                                mode = DataSourceMode.M3U,
                                serverUrl = "",
                                username = "",
                                password = "",
                                m3uUrl = creds.url,
                                isActive = isCurrentlyActive
                            )
                            onSave(newPl)
                            break
                        }
                    }
                } catch (_: Exception) {}
            }
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false)
    ) {
        BoxWithConstraints {
            val isCompactHeight = maxHeight < 480.dp
            val dialogWidth = if (isCompactHeight) 0.88f else 0.70f

            Surface(
                modifier = Modifier
                    .fillMaxWidth(dialogWidth)
                    .clip(RoundedCornerShape(18.dp)),
                color = SurfaceDark
            ) {
                Column(
                    modifier = Modifier
                        .padding(if (isCompactHeight) 12.dp else 18.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(if (isCompactHeight) 6.dp else 10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (initialPlaylist != null) "EDITAR PLAYLIST" else "AÑADIR NUEVA PLAYLIST",
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            fontSize = if (isCompactHeight) 13.sp else 15.sp
                        )
                        IconButton(onClick = onDismiss, modifier = Modifier.size(32.dp)) {
                            Icon(Icons.Rounded.Close, contentDescription = "Cerrar", tint = Color.White, modifier = Modifier.size(18.dp))
                        }
                    }

                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text("Nombre de la lista (ej: Servidor 2)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = OrangePrimary, unfocusedBorderColor = TextMuted)
                    )

                    val xtreamTabFocus = remember { FocusRequester() }
                    val m3uTabFocus = remember { FocusRequester() }
                    val qrTabFocus = remember { FocusRequester() }

                    LaunchedEffect(Unit) {
                        try {
                            xtreamTabFocus.requestFocus()
                        } catch (_: Exception) {}
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FocusableCard(
                            onClick = { selectedTab = com.tivipro.ui.viewmodel.LoginTab.XTREAM },
                            modifier = Modifier
                                .weight(1f)
                                .height(if (isCompactHeight) 32.dp else 36.dp)
                                .focusRequester(xtreamTabFocus)
                                .focusProperties { right = m3uTabFocus }
                                .onFocusChanged { if (it.isFocused) selectedTab = com.tivipro.ui.viewmodel.LoginTab.XTREAM },
                            shape = RoundedCornerShape(8.dp),
                            colors = CardDefaults.cardColors(containerColor = if (selectedTab == com.tivipro.ui.viewmodel.LoginTab.XTREAM) OrangePrimary else Color(0xFF2A2A40))
                        ) {
                            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                Text("Xtream Codes", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = Color.White)
                            }
                        }
                        FocusableCard(
                            onClick = { selectedTab = com.tivipro.ui.viewmodel.LoginTab.M3U },
                            modifier = Modifier
                                .weight(1f)
                                .height(if (isCompactHeight) 32.dp else 36.dp)
                                .focusRequester(m3uTabFocus)
                                .focusProperties {
                                    left = xtreamTabFocus
                                    right = qrTabFocus
                                }
                                .onFocusChanged { if (it.isFocused) selectedTab = com.tivipro.ui.viewmodel.LoginTab.M3U },
                            shape = RoundedCornerShape(8.dp),
                            colors = CardDefaults.cardColors(containerColor = if (selectedTab == com.tivipro.ui.viewmodel.LoginTab.M3U) OrangePrimary else Color(0xFF2A2A40))
                        ) {
                            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                Text("Enlace M3U", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = Color.White)
                            }
                        }
                        FocusableCard(
                            onClick = { selectedTab = com.tivipro.ui.viewmodel.LoginTab.QR },
                            modifier = Modifier
                                .weight(1f)
                                .height(if (isCompactHeight) 32.dp else 36.dp)
                                .focusRequester(qrTabFocus)
                                .focusProperties { left = m3uTabFocus }
                                .onFocusChanged { if (it.isFocused) selectedTab = com.tivipro.ui.viewmodel.LoginTab.QR },
                            shape = RoundedCornerShape(8.dp),
                            colors = CardDefaults.cardColors(containerColor = if (selectedTab == com.tivipro.ui.viewmodel.LoginTab.QR) OrangePrimary else Color(0xFF2A2A40))
                        ) {
                            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                Text("Iniciar con QR", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = Color.White)
                            }
                        }
                    }

                    when (selectedTab) {
                        com.tivipro.ui.viewmodel.LoginTab.XTREAM -> {
                            OutlinedTextField(
                                value = serverUrl,
                                onValueChange = { serverUrl = it },
                                label = { Text("URL del Servidor (http://...)") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth(),
                                colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = OrangePrimary, unfocusedBorderColor = TextMuted)
                            )
                            OutlinedTextField(
                                value = username,
                                onValueChange = { username = it },
                                label = { Text("Usuario") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth(),
                                colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = OrangePrimary, unfocusedBorderColor = TextMuted)
                            )
                            OutlinedTextField(
                                value = password,
                                onValueChange = { password = it },
                                label = { Text("Contraseña") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth(),
                                colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = OrangePrimary, unfocusedBorderColor = TextMuted)
                            )

                            FocusableCard(
                                onClick = {
                                    val plName = name.ifBlank { "Xtream Playlist" }
                                    val targetId = initialPlaylist?.id ?: java.util.UUID.randomUUID().toString()
                                    val isCurrentlyActive = initialPlaylist?.isActive ?: false
                                    val newPl = com.tivipro.model.SavedPlaylist(
                                        id = targetId,
                                        name = plName,
                                        mode = DataSourceMode.XTREAM,
                                        serverUrl = serverUrl,
                                        username = username,
                                        password = password,
                                        m3uUrl = m3uUrl,
                                        isActive = isCurrentlyActive
                                    )
                                    onSave(newPl)
                                },
                                modifier = Modifier.fillMaxWidth().height(if (isCompactHeight) 38.dp else 42.dp),
                                shape = RoundedCornerShape(8.dp),
                                colors = CardDefaults.cardColors(containerColor = OrangePrimary)
                            ) {
                                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                    Text("GUARDAR Y CONECTAR", fontWeight = FontWeight.Bold, fontSize = 12.sp, color = Color.White)
                                }
                            }
                        }
                        com.tivipro.ui.viewmodel.LoginTab.M3U -> {
                            OutlinedTextField(
                                value = m3uUrl,
                                onValueChange = { m3uUrl = it },
                                label = { Text("URL de la lista M3U") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth(),
                                colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = OrangePrimary, unfocusedBorderColor = TextMuted)
                            )

                            FocusableCard(
                                onClick = {
                                    val plName = name.ifBlank { "M3U Playlist" }
                                    val targetId = initialPlaylist?.id ?: java.util.UUID.randomUUID().toString()
                                    val isCurrentlyActive = initialPlaylist?.isActive ?: false
                                    val newPl = com.tivipro.model.SavedPlaylist(
                                        id = targetId,
                                        name = plName,
                                        mode = DataSourceMode.M3U,
                                        serverUrl = serverUrl,
                                        username = username,
                                        password = password,
                                        m3uUrl = m3uUrl,
                                        isActive = isCurrentlyActive
                                    )
                                    onSave(newPl)
                                },
                                modifier = Modifier.fillMaxWidth().height(if (isCompactHeight) 38.dp else 42.dp),
                                shape = RoundedCornerShape(8.dp),
                                colors = CardDefaults.cardColors(containerColor = OrangePrimary)
                            ) {
                                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                    Text("GUARDAR Y CONECTAR", fontWeight = FontWeight.Bold, fontSize = 12.sp, color = Color.White)
                                }
                            }
                        }
                        com.tivipro.ui.viewmodel.LoginTab.QR -> {
                            Column(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = "Añadir Playlist escaneando código QR",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White
                                )

                                Box(
                                    modifier = Modifier
                                        .size(if (isCompactHeight) 120.dp else 160.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(Color.White)
                                        .padding(6.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    AsyncImage(
                                        model = qrCodeApiUrl,
                                        contentDescription = "Código QR de inicio de sesión",
                                        modifier = Modifier.fillMaxSize()
                                    )
                                }

                                Text(
                                    text = "Escanea con el móvil e introduce los datos",
                                    color = OrangeGlow,
                                    fontSize = 11.sp
                                )
                            }
                        }
                        else -> {}
                    }
                }
            }
        }
    }
}

@Composable
fun AboutInstructionsDialog(
    onDismiss: () -> Unit
) {
    val firstItemFocusRequester = remember { FocusRequester() }

    LaunchedEffect(Unit) {
        try {
            firstItemFocusRequester.requestFocus()
        } catch (_: Exception) {}
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false)
    ) {
        BoxWithConstraints {
            val isCompactHeight = maxHeight < 480.dp
            val surfaceWidth = if (isCompactHeight) 0.95f else 0.90f
            val surfaceHeight = if (isCompactHeight) 0.95f else 0.85f
            val outerPadding = if (isCompactHeight) 12.dp else 20.dp
            val itemSpacing = if (isCompactHeight) 4.dp else 8.dp

            Surface(
                modifier = Modifier
                    .fillMaxWidth(surfaceWidth)
                    .fillMaxHeight(surfaceHeight)
                    .clip(RoundedCornerShape(18.dp)),
                color = SurfaceDark
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(outerPadding)
                ) {
                    // Header
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(
                                imageVector = Icons.Rounded.Info,
                                contentDescription = null,
                                tint = OrangePrimary,
                                modifier = Modifier.size(if (isCompactHeight) 20.dp else 24.dp)
                            )
                            Text(
                                text = "GUÍA RÁPIDA DE USO",
                                color = Color.White,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = if (isCompactHeight) 14.sp else 16.sp
                            )
                        }
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier.size(if (isCompactHeight) 32.dp else 40.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Cerrar",
                                tint = Color.White,
                                modifier = Modifier.size(if (isCompactHeight) 18.dp else 24.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(if (isCompactHeight) 6.dp else 10.dp))

                    // Instruction Items List
                    val instructions = remember {
                        listOf(
                            "⚡ Salto de 10 canales con doble toque" to "Al pulsar dos veces rápido hacia Arriba (▲) o hacia Abajo (▼) en la lista de canales (doble toque en la cruceta D-Pad o teclado), la lista salta automáticamente 10 elementos dentro de la categoría activa (ejemplo: del canal 4 al 14).",
                            "📺 Guía de canales durante la reproducción" to "Durante la emisión de TV en directo, al pulsar la tecla OK / Enter en el mando o tocar la pantalla, se despliega el menú lateral superpuesto de canales con tu canal activo enfocado sin detener la emisión del video.",
                            "⭐ Marcado rápido de Favoritos" to "Mueve la cruceta D-Pad hacia la Derecha (►) desde la tarjeta del canal para enfocar el botón de corazón y presiona OK para marcarlo o desmarcarlo de Favoritos.",
                            "🔔 Alertas de eventos deportivos por Telegram" to "Abre la web mediante el código QR y sigue estos pasos:\n1. Inicia conversación con @tivipro_bot y pulsa INICIAR.\n2. Consulta tu ID numérico en @userinfobot, pulsa INICIAR y copia el ID.\n3. Introduce tu ID en la web y pulsa guardar para vincularlo a TiviPro.",
                            "👁️ Orden y visibilidad de categorías" to "En Gestión de Categorías: usa las flechas dobles (⏫ / ⏬) para enviar la categoría al principio o al final de la lista, las flechas simples (↑ / ↓) para subir o bajar un solo elemento, y el botón Visible/Oculta para mostrar u ocultar la categoría.",
                            "🎥 Modo Multiview (2 Canales)" to "Activa el botón Multiview en la cabecera de Televisión para sintonizar y ver dos canales simultáneos en pantalla dividida con conmutación de audio.",
                            "🔄 Múltiples Playlists" to "Añade y gestiona hasta 5 servidores o listas M3U diferentes desde la sección Ajustes de Servidor."
                        )
                    }

                    LazyColumn(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(itemSpacing)
                    ) {
                        itemsIndexed(instructions) { index, (title, desc) ->
                            InstructionItem(
                                title = title,
                                description = desc,
                                isCompact = isCompactHeight,
                                modifier = if (index == 0) Modifier.focusRequester(firstItemFocusRequester) else Modifier
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(if (isCompactHeight) 8.dp else 12.dp))

                    // Bottom Close Button
                    FocusableCard(
                        onClick = onDismiss,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(if (isCompactHeight) 36.dp else 42.dp),
                        shape = RoundedCornerShape(10.dp),
                        colors = CardDefaults.cardColors(containerColor = Color(0xFF2A2A40))
                    ) {
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Text(
                                text = "ENTENDIDO",
                                fontWeight = FontWeight.Bold,
                                fontSize = if (isCompactHeight) 11.sp else 12.sp,
                                color = Color.White
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun InstructionItem(
    title: String,
    description: String,
    isCompact: Boolean = false,
    modifier: Modifier = Modifier
) {
    FocusableCard(
        onClick = {},
        shape = RoundedCornerShape(8.dp),
        colors = CardDefaults.cardColors(containerColor = SurfaceDarkCard),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(if (isCompact) 8.dp else 12.dp)) {
            Text(
                text = title,
                fontSize = if (isCompact) 12.sp else 13.sp,
                fontWeight = FontWeight.Bold,
                color = Color.White
            )
            Spacer(modifier = Modifier.height(if (isCompact) 2.dp else 4.dp))
            Text(
                text = description,
                fontSize = if (isCompact) 10.5.sp else 11.sp,
                color = TextMuted,
                lineHeight = if (isCompact) 13.sp else 15.sp
            )
        }
    }
}

@Composable
fun SupportQrDialog(
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val telegramUrl = "https://t.me/TiviProapp"
    val qrCodeUrl = remember { com.tivipro.ui.components.QrCodeGenerator.getQrCodeUrl(telegramUrl) }

    fun openTelegramLink() {
        try {
            val intent = android.content.Intent(
                android.content.Intent.ACTION_VIEW,
                android.net.Uri.parse(telegramUrl)
            )
            context.startActivity(intent)
        } catch (_: Exception) {}
    }

    Dialog(onDismissRequest = onDismiss) {
        BoxWithConstraints {
            val isCompactHeight = maxHeight < 480.dp
            val qrSize = if (isCompactHeight) 130.dp else 190.dp
            val outerPadding = if (isCompactHeight) 12.dp else 20.dp

            Surface(
                modifier = Modifier
                    .fillMaxWidth(if (isCompactHeight) 0.85f else 0.9f)
                    .clip(RoundedCornerShape(18.dp)),
                color = SurfaceDark
            ) {
                Column(
                    modifier = Modifier
                        .padding(outerPadding)
                        .verticalScroll(rememberScrollState()),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(if (isCompactHeight) 8.dp else 12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "SOPORTE TÉCNICO TELEGRAM",
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            fontSize = if (isCompactHeight) 13.sp else 15.sp
                        )
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier.size(if (isCompactHeight) 32.dp else 40.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Cerrar",
                                tint = Color.White,
                                modifier = Modifier.size(if (isCompactHeight) 18.dp else 24.dp)
                            )
                        }
                    }

                    Text(
                        text = "Escanea el código QR o pulsa el enlace para ponerte en contacto con nosotros:",
                        color = TextMuted,
                        fontSize = if (isCompactHeight) 11.sp else 12.sp,
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center
                    )

                    FocusableCard(
                        onClick = { openTelegramLink() },
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(containerColor = Color.White),
                        modifier = Modifier.size(qrSize)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(6.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            AsyncImage(
                                model = qrCodeUrl,
                                contentDescription = "Código QR Soporte Telegram",
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                    }

                    FocusableCard(
                        onClick = { openTelegramLink() },
                        shape = RoundedCornerShape(8.dp),
                        colors = CardDefaults.cardColors(containerColor = Color(0xFF1B2B3C))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "https://t.me/TiviProapp",
                                color = Color(0xFF29B6F6),
                                fontSize = if (isCompactHeight) 12.sp else 13.sp,
                                fontWeight = FontWeight.Bold,
                                textDecoration = androidx.compose.ui.text.style.TextDecoration.Underline
                            )
                        }
                    }

                    FocusableCard(
                        onClick = onDismiss,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(if (isCompactHeight) 36.dp else 42.dp),
                        shape = RoundedCornerShape(10.dp),
                        colors = CardDefaults.cardColors(containerColor = Color(0xFF2A2A40))
                    ) {
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Text(
                                text = "CERRAR",
                                fontWeight = FontWeight.Bold,
                                fontSize = if (isCompactHeight) 11.sp else 12.sp,
                                color = Color.White
                            )
                        }
                    }
                }
            }
        }
    }
}
