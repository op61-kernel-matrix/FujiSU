package com.fujisu.manager.ui.screen

import android.app.Activity
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.res.stringResource
import com.fujisu.manager.ui.LocalScrollState
import com.fujisu.manager.ui.rememberScrollConnection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.dropUnlessResumed
import android.widget.Toast
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import com.maxkeppeker.sheets.core.models.base.Header
import com.maxkeppeker.sheets.core.models.base.rememberUseCaseState
import com.maxkeppeler.sheets.list.ListDialog
import com.maxkeppeler.sheets.list.models.ListOption
import com.maxkeppeler.sheets.list.models.ListSelection
import com.ramcosta.composedestinations.annotation.Destination
import com.ramcosta.composedestinations.annotation.RootGraph
import com.ramcosta.composedestinations.generated.destinations.FlashScreenDestination
import com.ramcosta.composedestinations.navigation.DestinationsNavigator
import com.ramcosta.composedestinations.navigation.EmptyDestinationsNavigator
import com.fujisu.manager.*
import com.fujisu.manager.R
import com.fujisu.manager.ui.component.DialogHandle
import com.fujisu.manager.ui.component.FujiGlassCard
import com.fujisu.manager.ui.component.FujiIcons
import com.fujisu.manager.ui.component.SwitchItem
import com.fujisu.manager.ui.component.fujiGlassBorder
import com.fujisu.manager.ui.component.fujiGlassContainer
import com.fujisu.manager.ui.component.rememberConfirmDialog
import com.fujisu.manager.ui.component.rememberCustomDialog
import com.fujisu.manager.ui.util.*
import java.util.Locale

/**
 * FujiSU install screen: LKM / AnyKernel3 tabs, glass cards, and a
 * colored FujiSU symbol per method. No third-party root-solution built-ins
 * (zygisk engines, VFS/no-mount redirection) - LKM patching only.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Destination<RootGraph>
@Composable
fun InstallScreen(navigator: DestinationsNavigator) {

    // 0 = LKM, 1 = AnyKernel3
    var installTab by rememberSaveable { mutableStateOf(0) }

    var installMethod by remember {
        mutableStateOf<InstallMethod?>(null)
    }

    var lkmSelection by remember {
        mutableStateOf<LkmSelection>(LkmSelection.KmiNone)
    }

    var advancedOptionsShown by rememberSaveable { mutableStateOf(false) }
    var allowShell by rememberSaveable { mutableStateOf(false) }
    var enableAdb by rememberSaveable { mutableStateOf(false) }

    // "Download a file and patch": set when the user confirms the URL dialog,
    // cleared when the completed download has been handed to the extractor.
    var awaitingDownload by rememberSaveable { mutableStateOf(false) }

    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val urlDialog = rememberCustomDialog { dismiss ->
        var url by rememberSaveable { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { dismiss() },
            title = { Text(stringResource(R.string.download_url_title)) },
            text = {
                Column {
                    Text(
                        text = stringResource(R.string.download_url_hint),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = url,
                        onValueChange = { url = it },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                TextButton(
                    enabled = url.trim().startsWith("http"),
                    onClick = {
                        val target = url.trim()
                        dismiss()
                        download(
                            context,
                            target,
                            target.substringAfterLast('/').ifBlank { "fujisu-firmware.zip" },
                            context.getString(R.string.download_and_patch)
                        )
                        awaitingDownload = true
                        Toast.makeText(context, R.string.download_started, Toast.LENGTH_LONG)
                            .show()
                    }
                ) { Text(stringResource(R.string.download_url_start)) }
            },
            dismissButton = {
                TextButton(onClick = { dismiss() }) {
                    Text(stringResource(R.string.download_url_cancel))
                }
            }
        )
    }

    // Firmware download finished: pull boot / init_boot out of the archive and
    // go straight to the patch screen with the extracted image.
    DownloadListener(context) { uri ->
        if (!awaitingDownload) return@DownloadListener
        awaitingDownload = false
        Toast.makeText(context, R.string.download_extracting, Toast.LENGTH_LONG).show()
        scope.launch {
            val img = withContext(Dispatchers.IO) { extractBootImageFromZip(uri) }
            if (img != null) {
                installMethod = InstallMethod.SelectFile(
                    Uri.fromFile(img),
                    summary = img.name
                )
                navigator.navigate(
                    FlashScreenDestination(
                        FlashIt.FlashBoot(
                            boot = Uri.fromFile(img),
                            lkm = lkmSelection,
                            ota = false,
                            allowShell = allowShell,
                            enableAdb = enableAdb
                        )
                    )
                )
            } else {
                Toast.makeText(context, R.string.download_extract_failed, Toast.LENGTH_LONG)
                    .show()
            }
        }
    }

    val onInstall = {
        installMethod?.let { method ->
            // Late-load is exactly what late-load mode wants; it bypasses the gate below.
            if (method is InstallMethod.LateLoad) {
                navigator.navigate(FlashScreenDestination(FlashIt.FlashLateLoad(allowShell)))
                return@let
            }

            if (Natives.isLateLoadMode && method !is InstallMethod.SelectFile) {
                return@let
            }

            if (method is InstallMethod.AnyKernel) {
                method.uri?.let {
                    navigator.navigate(
                        FlashScreenDestination(FlashIt.FlashAnyKernel(it))
                    )
                }
                return@let
            }

            val flashIt = FlashIt.FlashBoot(
                boot = if (method is InstallMethod.SelectFile) method.uri else null,
                lkm = lkmSelection,
                ota = method is InstallMethod.DirectInstallToInactiveSlot,
                allowShell = allowShell,
                enableAdb = enableAdb
            )
            navigator.navigate(FlashScreenDestination(flashIt))
        }
    }

    val currentKmi by produceState(initialValue = "") {
        value = runCatching { getCurrentKmi().trim() }.getOrDefault("")
    }

    val onClickNext: () -> Unit = {
        when (installMethod) {
            is InstallMethod.AnyKernel -> {
                onInstall()
            }

            else -> {
                // FujiSU never interrupts the flow with a KMI picker: fujisud silently
                // auto-detects the correct KMI from the boot image, uname, or kernel
                // at patch time, so we always proceed straight to patching.
                onInstall()
            }
        }
    }

    val selectLkmLauncher =
        rememberLauncherForActivityResult(contract = ActivityResultContracts.StartActivityForResult()) {
            if (it.resultCode == Activity.RESULT_OK) {
                it.data?.data?.let { uri ->
                    lkmSelection = LkmSelection.LkmUri(uri)
                }
            }
        }

    val onLkmUpload = {
        selectLkmLauncher.launch(Intent(Intent.ACTION_GET_CONTENT).apply {
            type = "application/octet-stream"
        })
    }

    val kernelVersion = getKernelVersion()

    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior(rememberTopAppBarState())

    // Bottom bar scroll tracking
    val bottomBarScrollState = LocalScrollState.current
    val bottomBarScrollConnection = if (bottomBarScrollState != null) {
        rememberScrollConnection(
            isScrollingDown = bottomBarScrollState.isScrollingDown,
            scrollOffset = bottomBarScrollState.scrollOffset,
            previousScrollOffset = bottomBarScrollState.previousScrollOffset,
            threshold = 30f
        )
    } else null

    // Switching tabs drops a selection that does not belong to the new tab.
    fun onTabSelected(tab: Int) {
        installTab = tab
        val keep = when (tab) {
            1 -> installMethod is InstallMethod.AnyKernel
            else -> installMethod !is InstallMethod.AnyKernel
        }
        if (!keep) installMethod = null
    }

    Scaffold(
        topBar = {
            TopBar(
                onBack = dropUnlessResumed { navigator.popBackStack() },
                onLkmUpload = if (kernelVersion.isGKI()) onLkmUpload else null,
                scrollBehavior = scrollBehavior
            )
        },
        contentWindowInsets = WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .padding(innerPadding)
                .let { modifier ->
                    if (bottomBarScrollConnection != null) {
                        modifier
                            .nestedScroll(bottomBarScrollConnection)
                            .nestedScroll(scrollBehavior.nestedScrollConnection)
                    } else {
                        modifier.nestedScroll(scrollBehavior.nestedScrollConnection)
                    }
                }
                .verticalScroll(rememberScrollState())
        ) {
            // LKM / AnyKernel3 segmented selector
            InstallTabSelector(
                selectedTab = installTab,
                onTabSelected = ::onTabSelected
            )

            if (installTab == 0) {
                LkmInstallTab(
                    selectedMethod = installMethod,
                    onMethodSelected = { installMethod = it },
                    onDownloadClick = { urlDialog.show() },
                    onLkmUpload = onLkmUpload,
                    lkmFileName = (lkmSelection as? LkmSelection.LkmUri)?.uri?.lastPathSegment,
                    advancedOptionsShown = advancedOptionsShown,
                    onToggleAdvanced = { advancedOptionsShown = !advancedOptionsShown },
                    allowShell = allowShell,
                    onAllowShellChange = { allowShell = it },
                    enableAdb = enableAdb,
                    onEnableAdbChange = { enableAdb = it },
                    lkmSelection = lkmSelection,
                    currentKmi = currentKmi,
                    onFlashModulesRequested = { uri ->
                        navigator.navigate(FlashScreenDestination(FlashIt.FlashModules(listOf(uri))))
                    },
                    onClickNext = onClickNext
                )
            } else {
                Ak3InstallTab(
                    selectedMethod = installMethod,
                    onMethodSelected = { installMethod = it },
                    onFlashModulesRequested = { uri ->
                        navigator.navigate(FlashScreenDestination(FlashIt.FlashModules(listOf(uri))))
                    }
                )
            }
        }
    }
}

sealed class InstallMethod {
    data class SelectFile(
        val uri: Uri? = null,
        @param:StringRes override val label: Int = R.string.patch_and_save,
        override val summary: String?
    ) : InstallMethod()

    data class AnyKernel(
        val uri: Uri? = null,
        @param:StringRes override val label: Int = R.string.flash_anykernel,
        override val summary: String? = null
    ) : InstallMethod()

    data object DirectInstall : InstallMethod() {
        override val label: Int
            get() = R.string.direct_install
    }

    data object DirectInstallToInactiveSlot : InstallMethod() {
        override val label: Int
            get() = R.string.install_inactive_slot
    }

    data object LateLoad : InstallMethod() {
        override val label: Int
            get() = R.string.late_load_title
    }

    abstract val label: Int
    open val summary: String? = null
}

@Composable
private fun InstallTabSelector(
    selectedTab: Int,
    onTabSelected: (Int) -> Unit
) {
    val tabs = listOf(
        R.string.install_tab_lkm to R.string.install_tab_lkm_summary,
        R.string.install_tab_anykernel3 to R.string.install_tab_ak3_summary
    )
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 8.dp)
            .clip(RoundedCornerShape(24.dp))
            .background(fujiGlassContainer())
            .border(1.dp, fujiGlassBorder(), RoundedCornerShape(24.dp))
            .padding(6.dp)
    ) {
        tabs.forEachIndexed { index, (labelRes, _) ->
            val selected = selectedTab == index
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(18.dp))
                    .background(
                        if (selected) MaterialTheme.colorScheme.primaryContainer
                        else Color.Transparent
                    )
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = androidx.compose.foundation.LocalIndication.current
                    ) { onTabSelected(index) }
                    .padding(vertical = 10.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = stringResource(labelRes),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                    color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer
                    else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

/** One glass install-method card with its own colored FujiSU symbol. */
@Composable
private fun MethodCard(
    icon: ImageVector,
    tint: Color,
    title: String,
    summary: String? = null,
    selected: Boolean,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    val borderColor = when {
        selected -> MaterialTheme.colorScheme.primary
        else -> fujiGlassBorder()
    }
    FujiGlassCard(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 16.dp, bottom = 12.dp)
            .border(
                width = if (selected) 1.5.dp else 1.dp,
                color = borderColor,
                shape = RoundedCornerShape(28.dp)
            )
            .clickable(enabled = enabled, onClick = onClick)
            .alphaCompat(enabled)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(tint.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = tint,
                    modifier = Modifier.size(26.dp)
                )
            }
            Spacer(Modifier.width(16.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
                summary?.let {
                    Text(
                        text = it,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 2.dp)
                    )
                }
            }
            if (selected) {
                Icon(
                    imageVector = Icons.Filled.Check,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(22.dp)
                )
            }
        }
    }
}

private fun Modifier.alphaCompat(enabled: Boolean): Modifier =
    if (enabled) this else this.then(Modifier.graphicsLayer { alpha = 0.4f })

@Composable
private fun LkmInstallTab(
    selectedMethod: InstallMethod?,
    onMethodSelected: (InstallMethod) -> Unit,
    onDownloadClick: () -> Unit,
    onLkmUpload: () -> Unit,
    lkmFileName: String?,
    advancedOptionsShown: Boolean,
    onToggleAdvanced: () -> Unit,
    allowShell: Boolean,
    onAllowShellChange: (Boolean) -> Unit,
    enableAdb: Boolean,
    onEnableAdbChange: (Boolean) -> Unit,
    lkmSelection: LkmSelection,
    currentKmi: String,
    onFlashModulesRequested: (Uri) -> Unit = {},
    onClickNext: () -> Unit
) {
    val context = LocalContext.current
    val rootAvailable = rootAvailable()
    val isAbDevice = produceState(initialValue = false) {
        value = isAbDevice()
    }.value
    val kernelVersion = getKernelVersion()
    val selectFileTip = stringResource(
        id = R.string.select_file_tip,
        if (kernelVersion.isKernel510())
            "boot"
        else
            "init_boot/vendor_boot"
    )

    val selectImageLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) {
        if (it.resultCode == Activity.RESULT_OK) {
            it.data?.data?.let { uri ->
                onMethodSelected(InstallMethod.SelectFile(uri, summary = selectFileTip))
            }
        }
    }

    val selectAnyKernelLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) {
        if (it.resultCode == Activity.RESULT_OK) {
            it.data?.data?.let { uri ->
                // auto-detect: a module zip picked here flashes as module(s)
                if (ZipUtils.isAnyKernel3Zip(context, uri)) {
                    onMethodSelected(InstallMethod.AnyKernel(uri))
                } else {
                    onFlashModulesRequested(uri)
                }
            }
        }
    }

    val confirmDialog = rememberConfirmDialog(onConfirm = {
        onMethodSelected(InstallMethod.DirectInstallToInactiveSlot)
    }, onDismiss = null)
    val dialogTitle = stringResource(id = android.R.string.dialog_alert_title)
    val dialogContent = stringResource(id = R.string.install_inactive_slot_warning)

    Text(
        text = stringResource(R.string.install_tab_lkm_summary),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 12.dp)
    )

    // Late-load card: offered when the kernel supports on-demand loading and we
    // hold a root shell to actually perform it.
    if (Natives.isLateLoadMode && rootAvailable) {
        MethodCard(
            icon = FujiIcons.LateLoad,
            tint = Color(0xFFEF5350),
            title = stringResource(R.string.late_load_title),
            summary = stringResource(R.string.late_load_summary),
            selected = selectedMethod is InstallMethod.LateLoad,
            onClick = { onMethodSelected(InstallMethod.LateLoad) }
        )
    }

    // Patch and save image - always available
    MethodCard(
        icon = FujiIcons.InstallFile,
        tint = Color(0xFF42A5F5),
        title = stringResource(R.string.patch_and_save),
        summary = selectFileTip,
        selected = selectedMethod is InstallMethod.SelectFile,
        onClick = {
            selectImageLauncher.launch(Intent(Intent.ACTION_GET_CONTENT).apply {
                type = "application/octet-stream"
            })
        }
    )

    // Download a full OTA / factory image and patch the boot image inside it.
    MethodCard(
        icon = FujiIcons.Download,
        tint = Color(0xFF26C6DA),
        title = stringResource(R.string.download_and_patch),
        summary = stringResource(R.string.download_and_patch_summary),
        selected = false,
        onClick = onDownloadClick
    )

    // Local LKM override, surfaced as a row like the other methods.
    if (kernelVersion.isGKI()) {
        MethodCard(
            icon = Icons.Filled.FileUpload,
            tint = Color(0xFF7E57C2),
            title = stringResource(R.string.install_local_lkm),
            summary = lkmFileName ?: stringResource(R.string.install_local_lkm_summary),
            selected = lkmFileName != null,
            onClick = onLkmUpload
        )
    }

    val lkmGated = Natives.isLateLoadMode
    if (rootAvailable && !lkmGated && kernelVersion.isGKI()) {
        MethodCard(
            icon = FujiIcons.DirectFlash,
            tint = Color(0xFFFFA726),
            title = stringResource(R.string.direct_install),
            summary = null,
            selected = selectedMethod is InstallMethod.DirectInstall,
            onClick = { onMethodSelected(InstallMethod.DirectInstall) }
        )
        if (isAbDevice) {
            MethodCard(
                icon = FujiIcons.InactiveSlot,
                tint = Color(0xFFBA68C8),
                title = stringResource(R.string.install_inactive_slot),
                summary = null,
                selected = selectedMethod is InstallMethod.DirectInstallToInactiveSlot,
                onClick = {
                    confirmDialog.showConfirm(dialogTitle, dialogContent)
                }
            )
        }
    }

    // Advanced options fold - glass card
    val rotationState by animateFloatAsState(
        targetValue = if (advancedOptionsShown) 180f else 0f,
        label = "RotationAnimation"
    )
    FujiGlassCard(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 16.dp, bottom = 12.dp)
            .clickable(onClick = onToggleAdvanced)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(Color(0xFF4DD0E1).copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = FujiIcons.ManagerVersion,
                    contentDescription = null,
                    tint = Color(0xFF4DD0E1),
                    modifier = Modifier.size(26.dp)
                )
            }
            Spacer(Modifier.width(16.dp))
            Text(
                text = stringResource(R.string.advanced_options),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f)
            )
            Icon(
                imageVector = Icons.Filled.ExpandMore,
                contentDescription = stringResource(R.string.expand),
                modifier = Modifier.graphicsLayer { rotationZ = rotationState }
            )
        }
        AnimatedVisibility(
            visible = advancedOptionsShown,
            enter = expandVertically() + fadeIn(),
            exit = shrinkVertically() + fadeOut()
        ) {
            Column {
                SwitchItem(
                    title = stringResource(id = R.string.allow_shell),
                    summary = stringResource(id = R.string.allow_shell_summary),
                    checked = allowShell,
                    onCheckedChange = onAllowShellChange
                )
                SwitchItem(
                    title = stringResource(id = R.string.enable_adb),
                    summary = stringResource(id = R.string.enable_adb_summary),
                    checked = enableAdb,
                    onCheckedChange = onEnableAdbChange
                )
            }
        }
    }

    // SUSFS guard card: per-KMI auto-load. The matching guard module for the
    // detected KMI ships inside the manager; fujisud picks it at boot.
    if (rootAvailable) {
        val scope = rememberCoroutineScope()
        var susfsAutoload by remember { mutableStateOf<Boolean?>(null) }
        LaunchedEffect(Unit) {
            susfsAutoload = runCatching { getSusfsAutoLoadEnabled() }.getOrDefault(false)
        }
        var susfsBusy by remember { mutableStateOf(false) }

        FujiGlassCard(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 16.dp, bottom = 12.dp)
        ) {
            SwitchItem(
                icon = FujiIcons.SusfsShield,
                title = stringResource(R.string.susfs_autoload_card_title),
                summary = stringResource(R.string.susfs_autoload_card_summary),
                checked = susfsAutoload == true,
                enabled = !susfsBusy,
                onCheckedChange = { enable ->
                    scope.launch {
                        susfsBusy = true
                        val ok = withContext(Dispatchers.IO) {
                            runCatching {
                                if (enable) {
                                    val fallback = currentKmi.ifBlank { null }
                                    setSusfsAutoLoadEnabled(true, fallback)
                                } else {
                                    setSusfsAutoLoadEnabled(false)
                                }
                            }.getOrDefault(false)
                        }
                        susfsBusy = false
                        if (ok) {
                            susfsAutoload = enable
                        } else {
                            Toast.makeText(
                                context,
                                R.string.susfs_auto_load_failed,
                                Toast.LENGTH_LONG
                            ).show()
                        }
                    }
                }
            )
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp)
    ) {
        (lkmSelection as? LkmSelection.LkmUri)?.let {
            Text(
                stringResource(
                    id = R.string.selected_lkm,
                    it.uri.lastPathSegment ?: "(file)"
                )
            )
        }

        // Read-only KMI confirmation: fujisud resolves the exact KMI itself,
        // this is only shown so the user knows what will be used.
        if (lkmSelection == LkmSelection.KmiNone && currentKmi.isNotBlank()) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(bottom = 8.dp)
            ) {
                Icon(
                    imageVector = FujiIcons.KmiTag,
                    contentDescription = null,
                    tint = Color(0xFF66BB6A),
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = stringResource(id = R.string.detected_kmi, currentKmi),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
        Button(modifier = Modifier.fillMaxWidth(),
            enabled = selectedMethod != null && selectedMethod !is InstallMethod.AnyKernel,
            onClick = {
                onClickNext()
            }) {
            Text(
                stringResource(id = R.string.install_next),
                fontSize = MaterialTheme.typography.bodyMedium.fontSize
            )
        }
    }
}

@Composable
private fun Ak3InstallTab(
    selectedMethod: InstallMethod?,
    onMethodSelected: (InstallMethod) -> Unit,
    onFlashModulesRequested: (Uri) -> Unit = {}
) {
    val context = LocalContext.current
    val rootAvailable = rootAvailable()

    val selectAnyKernelLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) {
        if (it.resultCode == Activity.RESULT_OK) {
            it.data?.data?.let { uri ->
                // auto-detect: a module zip picked here flashes as module(s)
                if (ZipUtils.isAnyKernel3Zip(context, uri)) {
                    onMethodSelected(InstallMethod.AnyKernel(uri))
                } else {
                    onFlashModulesRequested(uri)
                }
            }
        }
    }

    Text(
        text = stringResource(R.string.install_tab_ak3_summary),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 12.dp)
    )

    MethodCard(
        icon = FujiIcons.Ak3Zip,
        tint = Color(0xFFAEEA00),
        title = stringResource(R.string.flash_anykernel),
        summary = null,
        selected = selectedMethod is InstallMethod.AnyKernel,
        enabled = rootAvailable,
        onClick = {
            selectAnyKernelLauncher.launch(Intent(Intent.ACTION_GET_CONTENT).apply {
                type = "application/zip"
                putExtra(Intent.EXTRA_MIME_TYPES, arrayOf("application/zip", "application/x-zip-compressed", "application/octet-stream"))
                addCategory(Intent.CATEGORY_OPENABLE)
            })
        }
    )

    FujiGlassCard(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 16.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = FujiIcons.About,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp)
            )
            Spacer(Modifier.width(12.dp))
            Text(
                text = stringResource(R.string.ak3_notice),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

// Kept for the Settings screen's SUSFS autoload fallback-KMI picker. The boot
// patch flow itself never shows this — fujisud auto-detects the KMI silently.
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun rememberSelectKmiDialog(onSelected: (String?) -> Unit): DialogHandle {
    return rememberCustomDialog { dismiss ->
        val supportedKmi by produceState(initialValue = emptyList()) {
            value = getSupportedKmis()
        }
        val options = supportedKmi.map { value ->
            ListOption(
                titleText = value
            )
        }

        var selection by remember { mutableStateOf<String?>(null) }
        ListDialog(state = rememberUseCaseState(visible = true, onFinishedRequest = {
            onSelected(selection)
        }, onCloseRequest = {
            dismiss()
        }), header = Header.Default(
            title = stringResource(R.string.select_kmi),
        ), selection = ListSelection.Single(
            showRadioButtons = true,
            options = options,
        ) { _, option ->
            selection = option.titleText
        })
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TopBar(
    onBack: () -> Unit = {},
    onLkmUpload: (() -> Unit)? = null,
    scrollBehavior: TopAppBarScrollBehavior? = null
) {
    TopAppBar(
        title = { Text(
                text = stringResource(R.string.install),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Black,
            ) }, navigationIcon = {
            IconButton(
                onClick = onBack
            ) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null) }
        }, actions = {
            onLkmUpload?.let { action ->
                IconButton(onClick = action) {
                    Icon(Icons.Filled.FileUpload, contentDescription = null)
                }
            }
        },
        windowInsets = WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal),
        scrollBehavior = scrollBehavior
    )
}

@Composable
@Preview
fun SelectInstallPreview() {
    InstallScreen(EmptyDestinationsNavigator)
}
