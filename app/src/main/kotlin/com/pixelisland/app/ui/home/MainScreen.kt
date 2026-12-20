package com.pixelisland.app.ui.home

import android.Manifest
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccessibilityNew
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Earbuds
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.ScreenRotation
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LargeTopAppBar
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.pixelisland.app.data.IslandStateRepository
import com.pixelisland.app.data.SettingsRepository
import com.pixelisland.app.data.resolvePrimaryAndSecondary
import com.pixelisland.app.model.ActivePillKind
import com.pixelisland.app.service.PixelIslandAccessibilityService
import com.pixelisland.app.ui.island.DynamicIslandOverlay
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

private val SegmentTopShape = RoundedCornerShape(
    topStart = 24.dp,
    topEnd = 24.dp,
    bottomStart = 6.dp,
    bottomEnd = 6.dp
)
private val SegmentMidShape = RoundedCornerShape(6.dp)
private val SegmentBottomShape = RoundedCornerShape(
    topStart = 6.dp,
    topEnd = 6.dp,
    bottomStart = 24.dp,
    bottomEnd = 24.dp
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PixelIslandHomeScreen(
    settingsRepository: SettingsRepository
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()

    val settings by settingsRepository.settingsFlow.collectAsState(
        initial = IslandStateRepository.settings.value
    )
    val islandState by IslandStateRepository.uiState.collectAsState()

    LaunchedEffect(settings) {
        IslandStateRepository.applySettings(settings)
    }

    var accessibilityEnabled by remember { mutableStateOf(isAccessibilityServiceEnabled(context)) }
    var notificationAccessEnabled by remember { mutableStateOf(isNotificationListenerEnabled(context)) }
    var bluetoothPermissionGranted by remember { mutableStateOf(hasBluetoothConnectPermission(context)) }

    val btPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        bluetoothPermissionGranted = granted
    }

    DisposableEffect(lifecycleOwner, context) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                accessibilityEnabled = isAccessibilityServiceEnabled(context)
                notificationAccessEnabled = isNotificationListenerEnabled(context)
                bluetoothPermissionGranted = hasBluetoothConnectPermission(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val corePermissionsReady = accessibilityEnabled && notificationAccessEnabled
    val resolved = resolvePrimaryAndSecondary(islandState, settings)

    Scaffold(
        modifier = Modifier
            .fillMaxSize()
            .nestedScroll(scrollBehavior.nestedScrollConnection),
        containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
        topBar = {
            LargeTopAppBar(
                title = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "Pixel Island",
                            style = MaterialTheme.typography.headlineMedium
                        )
                        StatusPill(
                            isActive = corePermissionsReady && settings.masterEnabled
                        )
                    }
                },
                scrollBehavior = scrollBehavior,
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
                    scrolledContainerColor = MaterialTheme.colorScheme.surfaceContainer
                )
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            // 1. Expressive Hero Showcase Card
            item {
                ExpressiveHeroCard(
                    isActive = corePermissionsReady && settings.masterEnabled,
                    cutoutDetected = islandState.cutout.detected
                )
            }

            // 2. Signature Android 16 Pixel Master Toggle Pill
            item {
                ExpressiveMasterTogglePill(
                    checked = settings.masterEnabled,
                    onCheckedChange = { scope.launch { settingsRepository.setMasterEnabled(it) } }
                )
            }

            // 3. In-app Live Preview banner if Accessibility isn't enabled yet
            item {
                AnimatedVisibility(visible = !accessibilityEnabled && resolved.primary != ActivePillKind.NONE) {
                    Surface(
                        shape = RoundedCornerShape(28.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = "Vista previa (activa Accesibilidad para verla sobre tu cámara)",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            DynamicIslandOverlay(
                                isInAppPreview = true,
                                isDarkTheme = isSystemInDarkTheme()
                            )
                        }
                    }
                }
            }

            // 4. Permissions Section (prominent when pending, compact pill when ready)
            item {
                PermissionsSection(
                    accessibilityEnabled = accessibilityEnabled,
                    notificationAccessEnabled = notificationAccessEnabled,
                    bluetoothPermissionGranted = bluetoothPermissionGranted,
                    onOpenAccessibility = {
                        context.startActivity(
                            Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)
                                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        )
                    },
                    onOpenNotificationAccess = {
                        context.startActivity(
                            Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)
                                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        )
                    },
                    onRequestBluetooth = {
                        btPermissionLauncher.launch(Manifest.permission.BLUETOOTH_CONNECT)
                    }
                )
            }

            // 5. Expressive Live Simulator Grid
            item {
                SimulatorSection(
                    hasActiveIsland = resolved.primary != ActivePillKind.NONE,
                    onSimulateMedia = { IslandStateRepository.simulateMedia() },
                    onSimulateVoiceCall = { IslandStateRepository.simulateVoiceCall() },
                    onSimulateVideoCall = { IslandStateRepository.simulateVideoCall() },
                    onSimulateCharging = { IslandStateRepository.simulateCharging() },
                    onSimulateBluetooth = { IslandStateRepository.simulateBluetooth() },
                    onSimulateNotification = { IslandStateRepository.simulateNotification() },
                    onClear = { IslandStateRepository.clearSimulation() }
                )
            }

            // 6. Segmented Grouped Module Cards (Material 3 Expressive)
            item {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    SectionLabel("Módulos")
                    SegmentedSwitchRow(
                        shape = SegmentTopShape,
                        icon = Icons.Rounded.MusicNote,
                        iconContainer = MaterialTheme.colorScheme.primaryContainer,
                        iconTint = MaterialTheme.colorScheme.onPrimaryContainer,
                        title = "Música y multimedia",
                        subtitle = "Onda animada y ocultado automático en pausa",
                        checked = settings.mediaEnabled,
                        onCheckedChange = { scope.launch { settingsRepository.setMediaEnabled(it) } }
                    )
                    SegmentedSwitchRow(
                        shape = SegmentMidShape,
                        icon = Icons.Rounded.Call,
                        iconContainer = MaterialTheme.colorScheme.secondaryContainer,
                        iconTint = MaterialTheme.colorScheme.onSecondaryContainer,
                        title = "Llamadas y videollamadas",
                        subtitle = "Teléfono, WhatsApp, Meet, Zoom y Teams",
                        checked = settings.callsEnabled,
                        onCheckedChange = { scope.launch { settingsRepository.setCallsEnabled(it) } }
                    )
                    SegmentedSwitchRow(
                        shape = SegmentMidShape,
                        icon = Icons.Rounded.BatteryChargingFull,
                        iconContainer = MaterialTheme.colorScheme.tertiaryContainer,
                        iconTint = MaterialTheme.colorScheme.onTertiaryContainer,
                        title = "Indicador de carga",
                        subtitle = "Porcentaje y tipo de carga al conectar",
                        checked = settings.chargingEnabled,
                        onCheckedChange = { scope.launch { settingsRepository.setChargingEnabled(it) } }
                    )
                    SegmentedSwitchRow(
                        shape = SegmentMidShape,
                        icon = Icons.Rounded.Earbuds,
                        iconContainer = MaterialTheme.colorScheme.primaryContainer,
                        iconTint = MaterialTheme.colorScheme.onPrimaryContainer,
                        title = "Conexión Bluetooth",
                        subtitle = if (bluetoothPermissionGranted) {
                            "Íconos reales Fast Pair y batería en vivo"
                        } else {
                            "Requiere permiso Dispositivos cercanos"
                        },
                        checked = settings.bluetoothEnabled,
                        onCheckedChange = { enabled ->
                            scope.launch { settingsRepository.setBluetoothEnabled(enabled) }
                            if (enabled && !bluetoothPermissionGranted) {
                                btPermissionLauncher.launch(Manifest.permission.BLUETOOTH_CONNECT)
                            }
                        }
                    )
                    SegmentedSwitchRow(
                        shape = SegmentBottomShape,
                        icon = Icons.Rounded.Notifications,
                        iconContainer = MaterialTheme.colorScheme.surfaceContainerHighest,
                        iconTint = MaterialTheme.colorScheme.onSurfaceVariant,
                        title = "Notificaciones inteligentes",
                        subtitle = "Opcional · desactivado por defecto",
                        checked = settings.notificationsEnabled,
                        onCheckedChange = { scope.launch { settingsRepository.setNotificationsEnabled(it) } }
                    )
                }
            }

            // 7. Segmented Preferences Cards
            item {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    SectionLabel("Experiencia")
                    SegmentedSwitchRow(
                        shape = SegmentTopShape,
                        icon = Icons.Rounded.ScreenRotation,
                        iconContainer = MaterialTheme.colorScheme.secondaryContainer,
                        iconTint = MaterialTheme.colorScheme.onSecondaryContainer,
                        title = "Ocultar en horizontal",
                        subtitle = "Sin distracciones en juegos y videos",
                        checked = settings.hideInLandscape,
                        onCheckedChange = { scope.launch { settingsRepository.setHideInLandscape(it) } }
                    )
                    SegmentedSwitchRow(
                        shape = SegmentBottomShape,
                        icon = Icons.Rounded.Vibration,
                        iconContainer = MaterialTheme.colorScheme.tertiaryContainer,
                        iconTint = MaterialTheme.colorScheme.onTertiaryContainer,
                        title = "Respuesta háptica",
                        subtitle = "Vibración fina estilo Pixel al interactuar",
                        checked = settings.hapticsEnabled,
                        onCheckedChange = { scope.launch { settingsRepository.setHapticsEnabled(it) } }
                    )
                }
            }

            // 8. Segmented Calibration Section
            item {
                CalibrationSection(
                    cutoutDetected = islandState.cutout.detected,
                    cutoutSummary = if (islandState.cutout.detected) {
                        "Recorte detectado: ${islandState.cutout.widthPx} × ${islandState.cutout.heightPx} px"
                    } else {
                        "Se calibra automáticamente al activar Accesibilidad"
                    },
                    offsetXdp = settings.offsetXdp,
                    offsetYdp = settings.offsetYdp,
                    pillHeightDp = settings.pillHeightDp,
                    cornerRadiusDp = settings.cornerRadiusDp,
                    islandOpacity = settings.islandOpacity,
                    onOffsetXChange = { scope.launch { settingsRepository.setOffsetXdp(it) } },
                    onOffsetYChange = { scope.launch { settingsRepository.setOffsetYdp(it) } },
                    onPillHeightChange = { scope.launch { settingsRepository.setPillHeightDp(it) } },
                    onCornerRadiusChange = { scope.launch { settingsRepository.setCornerRadiusDp(it) } },
                    onOpacityChange = { scope.launch { settingsRepository.setIslandOpacity(it) } },
                    onReset = { scope.launch { settingsRepository.resetCalibration() } }
                )
            }

            item { Spacer(modifier = Modifier.height(28.dp)) }
        }
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(start = 12.dp, bottom = 6.dp)
    )
}

@Composable
private fun StatusPill(isActive: Boolean) {
    val bg by animateColorAsState(
        targetValue = if (isActive) {
            MaterialTheme.colorScheme.primaryContainer
        } else {
            MaterialTheme.colorScheme.surfaceContainerHighest
        },
        label = "statusPillBg"
    )
    Surface(
        shape = CircleShape,
        color = bg
    ) {
        Text(
            text = if (isActive) "Activa" else "En pausa",
            style = MaterialTheme.typography.labelSmall,
            color = if (isActive) {
                MaterialTheme.colorScheme.onPrimaryContainer
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            },
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
        )
    }
}

@Composable
private fun ExpressiveHeroCard(
    isActive: Boolean,
    cutoutDetected: Boolean
) {
    Surface(
        shape = RoundedCornerShape(32.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = Modifier.fillMaxWidth()
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.linearGradient(
                        listOf(
                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                            MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.35f)
                        )
                    )
                )
                .padding(horizontal = 20.dp, vertical = 18.dp)
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Stylized Pixel top-bezel capsule preview
                Box(
                    modifier = Modifier
                        .width(204.dp)
                        .height(44.dp)
                        .clip(CircleShape)
                        .background(Color(0xFF06080D))
                        .border(
                            width = 1.dp,
                            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.4f),
                            shape = CircleShape
                        )
                        .padding(horizontal = 14.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(22.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.2f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.MusicNote,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(13.dp)
                            )
                        }

                        // Camera punch-hole lens illustration
                        Box(
                            modifier = Modifier
                                .size(18.dp)
                                .clip(CircleShape)
                                .background(Color(0xFF1A2230))
                                .border(1.dp, Color.White.copy(alpha = 0.14f), CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(Color(0xFF4F8CC9).copy(alpha = 0.65f))
                            )
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(2.5.dp)) {
                            listOf(8.dp, 14.dp, 11.dp, 6.dp).forEach { h ->
                                Box(
                                    modifier = Modifier
                                        .width(3.dp)
                                        .height(h)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.primary)
                                )
                            }
                        }
                    }
                }

                Text(
                    text = if (isActive) {
                        "Material You vivo alrededor de tu cámara"
                    } else {
                        "Activa los permisos para encender la isla"
                    },
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )

                Text(
                    text = if (cutoutDetected) {
                        "Recorte de cámara detectado automáticamente · 0% consumo en reposo"
                    } else {
                        "Optimizada por eventos para Google Pixel"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun ExpressiveMasterTogglePill(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    val containerColor by animateColorAsState(
        targetValue = if (checked) {
            MaterialTheme.colorScheme.primaryContainer
        } else {
            MaterialTheme.colorScheme.surfaceContainerHighest
        },
        label = "masterPillColor"
    )
    val contentColor = if (checked) {
        MaterialTheme.colorScheme.onPrimaryContainer
    } else {
        MaterialTheme.colorScheme.onSurface
    }

    Surface(
        shape = RoundedCornerShape(28.dp),
        color = containerColor,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(28.dp))
            .clickable { onCheckedChange(!checked) }
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 22.dp, vertical = 18.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Usar Pixel Island",
                    style = MaterialTheme.typography.titleMedium,
                    color = contentColor
                )
                Text(
                    text = if (checked) "Encendida en tu barra superior" else "Pausada temporalmente",
                    style = MaterialTheme.typography.bodySmall,
                    color = contentColor.copy(alpha = 0.78f)
                )
            }
            ExpressiveSwitch(
                checked = checked,
                onCheckedChange = onCheckedChange
            )
        }
    }
}

@Composable
private fun ExpressiveSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Switch(
        checked = checked,
        onCheckedChange = onCheckedChange,
        thumbContent = {
            Icon(
                imageVector = if (checked) Icons.Rounded.Check else Icons.Rounded.Close,
                contentDescription = null,
                modifier = Modifier.size(SwitchDefaults.IconSize)
            )
        }
    )
}

@Composable
private fun PermissionsSection(
    accessibilityEnabled: Boolean,
    notificationAccessEnabled: Boolean,
    bluetoothPermissionGranted: Boolean,
    onOpenAccessibility: () -> Unit,
    onOpenNotificationAccess: () -> Unit,
    onRequestBluetooth: () -> Unit
) {
    val allGranted = accessibilityEnabled && notificationAccessEnabled && bluetoothPermissionGranted
    if (allGranted) {
        Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 18.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.CheckCircle,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = "Todos los permisos activos en tu Pixel",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
            }
        }
        return
    }

    Card(
        shape = RoundedCornerShape(28.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f)
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = if (accessibilityEnabled && notificationAccessEnabled) {
                    "Permiso opcional pendiente"
                } else {
                    "Permisos necesarios"
                },
                style = MaterialTheme.typography.titleMedium
            )

            PermissionStepRow(
                icon = Icons.Rounded.AccessibilityNew,
                title = "Servicio de Accesibilidad",
                description = "Dibuja la isla alrededor de la cámara",
                granted = accessibilityEnabled,
                onAction = onOpenAccessibility
            )

            PermissionStepRow(
                icon = Icons.Rounded.NotificationsActive,
                title = "Acceso a Notificaciones",
                description = "Detecta música, llamadas y fotos Fast Pair",
                granted = notificationAccessEnabled,
                onAction = onOpenNotificationAccess
            )

            if (!bluetoothPermissionGranted) {
                PermissionStepRow(
                    icon = Icons.Rounded.Bluetooth,
                    title = "Dispositivos cercanos",
                    description = "Nombre, ícono exacto y batería Bluetooth",
                    granted = false,
                    onAction = onRequestBluetooth
                )
            }
        }
    }
}

@Composable
private fun PermissionStepRow(
    icon: ImageVector,
    title: String,
    description: String,
    granted: Boolean,
    onAction: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(
                    if (granted) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.surfaceContainerHighest
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = if (granted) Icons.Rounded.CheckCircle else icon,
                contentDescription = null,
                tint = if (granted) MaterialTheme.colorScheme.onPrimary
                else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(22.dp)
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        if (!granted) {
            Button(
                onClick = onAction,
                shape = CircleShape
            ) {
                Text("Activar")
            }
        }
    }
}

@Composable
private fun SimulatorSection(
    hasActiveIsland: Boolean,
    onSimulateMedia: () -> Unit,
    onSimulateVoiceCall: () -> Unit,
    onSimulateVideoCall: () -> Unit,
    onSimulateCharging: () -> Unit,
    onSimulateBluetooth: () -> Unit,
    onSimulateNotification: () -> Unit,
    onClear: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            SectionLabel("Probar Isla en vivo")
            if (hasActiveIsland) {
                TextButton(
                    onClick = onClear,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp)
                ) {
                    Icon(Icons.Rounded.CleaningServices, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Limpiar")
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            SimulatorTile(
                modifier = Modifier.weight(1f),
                icon = Icons.Rounded.MusicNote,
                label = "Música",
                tint = MaterialTheme.colorScheme.primary,
                onClick = onSimulateMedia
            )
            SimulatorTile(
                modifier = Modifier.weight(1f),
                icon = Icons.Rounded.Call,
                label = "Llamada",
                tint = Color(0xFF34C759),
                onClick = onSimulateVoiceCall
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            SimulatorTile(
                modifier = Modifier.weight(1f),
                icon = Icons.Rounded.Videocam,
                label = "Videollamada",
                tint = Color(0xFF64D2FF),
                onClick = onSimulateVideoCall
            )
            SimulatorTile(
                modifier = Modifier.weight(1f),
                icon = Icons.Rounded.Bolt,
                label = "Carga",
                tint = Color(0xFF4CD964),
                onClick = onSimulateCharging
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            SimulatorTile(
                modifier = Modifier.weight(1f),
                icon = Icons.Rounded.Earbuds,
                label = "Bluetooth",
                tint = MaterialTheme.colorScheme.secondary,
                onClick = onSimulateBluetooth
            )
            SimulatorTile(
                modifier = Modifier.weight(1f),
                icon = Icons.Rounded.Notifications,
                label = "Aviso",
                tint = MaterialTheme.colorScheme.tertiary,
                onClick = onSimulateNotification
            )
        }
    }
}

@Composable
private fun SimulatorTile(
    modifier: Modifier = Modifier,
    icon: ImageVector,
    label: String,
    tint: Color,
    onClick: () -> Unit
) {
    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(22.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surfaceContainer
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(tint.copy(alpha = 0.18f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = tint,
                    modifier = Modifier.size(18.dp)
                )
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun SegmentedSwitchRow(
    shape: Shape,
    icon: ImageVector,
    iconContainer: Color,
    iconTint: Color,
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Surface(
        shape = shape,
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .clickable { onCheckedChange(!checked) }
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(iconContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = iconTint,
                    modifier = Modifier.size(20.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyLarge
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            ExpressiveSwitch(
                checked = checked,
                onCheckedChange = onCheckedChange
            )
        }
    }
}

@Composable
private fun CalibrationSection(
    cutoutDetected: Boolean,
    cutoutSummary: String,
    offsetXdp: Float,
    offsetYdp: Float,
    pillHeightDp: Float,
    cornerRadiusDp: Float,
    islandOpacity: Float,
    onOffsetXChange: (Float) -> Unit,
    onOffsetYChange: (Float) -> Unit,
    onPillHeightChange: (Float) -> Unit,
    onCornerRadiusChange: (Float) -> Unit,
    onOpacityChange: (Float) -> Unit,
    onReset: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            SectionLabel("Apariencia y calibración")
            TextButton(onClick = onReset) {
                Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("Restablecer")
            }
        }

        Surface(
            shape = SegmentTopShape,
            color = MaterialTheme.colorScheme.surfaceContainer,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 18.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(
                            if (cutoutDetected) MaterialTheme.colorScheme.primaryContainer
                            else MaterialTheme.colorScheme.surfaceContainerHighest
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Tune,
                        contentDescription = null,
                        tint = if (cutoutDetected) MaterialTheme.colorScheme.onPrimaryContainer
                        else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                }
                Text(
                    text = cutoutSummary,
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (cutoutDetected) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        Surface(
            shape = SegmentBottomShape,
            color = MaterialTheme.colorScheme.surfaceContainer,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 18.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                CalibrationSlider(
                    label = "Opacidad expandida",
                    valueText = "${(islandOpacity * 100f).roundToInt()}%",
                    value = islandOpacity,
                    valueRange = 0.65f..0.98f,
                    onValueChange = onOpacityChange
                )
                CalibrationSlider(
                    label = "Posición vertical (Y)",
                    valueText = "${offsetYdp.roundToInt()} dp",
                    value = offsetYdp,
                    valueRange = -20f..36f,
                    onValueChange = onOffsetYChange
                )
                CalibrationSlider(
                    label = "Posición horizontal (X)",
                    valueText = "${offsetXdp.roundToInt()} dp",
                    value = offsetXdp,
                    valueRange = -36f..36f,
                    onValueChange = onOffsetXChange
                )
                CalibrationSlider(
                    label = "Altura de la píldora",
                    valueText = "${pillHeightDp.roundToInt()} dp",
                    value = pillHeightDp,
                    valueRange = 28f..48f,
                    onValueChange = onPillHeightChange
                )
                CalibrationSlider(
                    label = "Curvatura de esquinas",
                    valueText = "${cornerRadiusDp.roundToInt()} dp",
                    value = cornerRadiusDp,
                    valueRange = 14f..32f,
                    onValueChange = onCornerRadiusChange
                )
            }
        }
    }
}

@Composable
private fun CalibrationSlider(
    label: String,
    valueText: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit
) {
    Column {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(text = label, style = MaterialTheme.typography.bodyMedium)
            Text(
                text = valueText,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary
            )
        }
        Slider(
            value = value,
            onValueChange = onValueChange,
            valueRange = valueRange
        )
    }
}

private fun isAccessibilityServiceEnabled(context: Context): Boolean {
    val expected = ComponentName(context, PixelIslandAccessibilityService::class.java)
    val enabled = Settings.Secure.getString(
        context.contentResolver,
        Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
    ) ?: return false
    return enabled.split(':').any { item ->
        val component = ComponentName.unflattenFromString(item)
        component == expected
    }
}

private fun isNotificationListenerEnabled(context: Context): Boolean {
    return NotificationManagerCompat.getEnabledListenerPackages(context).contains(context.packageName)
}

private fun hasBluetoothConnectPermission(context: Context): Boolean {
    return ContextCompat.checkSelfPermission(
        context,
        Manifest.permission.BLUETOOTH_CONNECT
    ) == PackageManager.PERMISSION_GRANTED
}
