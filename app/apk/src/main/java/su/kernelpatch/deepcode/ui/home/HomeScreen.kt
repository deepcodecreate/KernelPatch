package su.kernelpatch.deepcode.ui.home

import android.os.Build
import android.os.PowerManager
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.filled.BatteryFull
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Smartphone
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.Color
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import androidx.compose.ui.text.style.TextOverflow
import kotlinx.coroutines.delay
import su.kernelpatch.deepcode.ui.LocalFloatingBarPadding
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Android
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Security
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import androidx.core.content.getSystemService
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.compose.dropUnlessResumed
import su.kernelpatch.deepcode.R
import su.kernelpatch.deepcode.core.BuildConfig
import su.kernelpatch.deepcode.core.Config
import su.kernelpatch.deepcode.core.Const
import su.kernelpatch.deepcode.core.Info
import su.kernelpatch.deepcode.core.ktx.reboot
import su.kernelpatch.deepcode.ui.MainActivity
import su.kernelpatch.deepcode.ui.component.AdaptiveColumns
import su.kernelpatch.deepcode.ui.component.LoadingDialog
import su.kernelpatch.deepcode.ui.component.KernelPatchDialog
import su.kernelpatch.deepcode.ui.component.onlyHorizontal
import su.kernelpatch.deepcode.ui.component.verticalScrollbar
import su.kernelpatch.deepcode.ui.install.InstallDialog
import su.kernelpatch.deepcode.ui.install.InstallViewModel
import su.kernelpatch.deepcode.ui.navigation.LocalNavigator
import su.kernelpatch.deepcode.ui.navigation.Route
import java.io.File
import su.kernelpatch.deepcode.core.R as CoreR

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    viewModel: HomeViewModel,
    installVm: InstallViewModel,
    modifier: Modifier = Modifier,
    isCurrentPage: Boolean = true,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val lifecycleOwner = LocalLifecycleOwner.current

    LaunchedEffect(isCurrentPage, lifecycleOwner) {
        if (!isCurrentPage) return@LaunchedEffect
        lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            while (true) {
                delay(3_000)
                viewModel.refreshLive()
            }
        }
    }
    val context = LocalContext.current
    val navigator = LocalNavigator.current
    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()

    var showUninstallDialog by rememberSaveable { mutableStateOf(false) }
    var showEnvFixDialog by rememberSaveable { mutableStateOf(false) }
    var showInstallDialog by rememberSaveable { mutableStateOf(false) }
    var envFixCode by rememberSaveable { mutableIntStateOf(0) }

    LaunchedEffect(uiState.showUninstall) {
        if (uiState.showUninstall) {
            showUninstallDialog = true
            viewModel.onUninstallConsumed()
        }
    }
    LaunchedEffect(uiState.envFixCode) {
        if (uiState.envFixCode != 0) {
            envFixCode = uiState.envFixCode
            showEnvFixDialog = true
            viewModel.onEnvFixConsumed()
        }
    }

    LoadingDialog(visible = uiState.showLoading)

    if (showUninstallDialog) {
        UninstallComposableDialog(
            onDismiss = { showUninstallDialog = false },
            onCompleteUninstall = dropUnlessResumed {
                showUninstallDialog = false
                navigator.push(Route.Flash(Const.Value.UNINSTALL))
            },
            onRestoreImage = {
                showUninstallDialog = false
                viewModel.restoreImages()
            }
        )
    }

    if (showEnvFixDialog) {
        EnvFixComposableDialog(
            code = envFixCode,
            onDismiss = { showEnvFixDialog = false },
            onNavigateInstall = {
                showEnvFixDialog = false
                showInstallDialog = true
            },
            onFixEnv = {
                showEnvFixDialog = false
                viewModel.fixEnv()
            }
        )
    }

    val scrollState = rememberScrollState()

    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                title = { Text(stringResource(CoreR.string.section_home)) },
                scrollBehavior = scrollBehavior,
                actions = {
                    if (Info.env.isActive) {
                        IconButton(onClick = { viewModel.onDeletePressed() }) {
                            Icon(
                                imageVector = Icons.Default.Delete,
                                contentDescription = stringResource(CoreR.string.uninstall_kernelpatch_title),
                            )
                        }
                    }
                    if (Info.isRooted) {
                        RebootButton()
                    }
                }
            )
        }
    ) { padding ->
        AdaptiveColumns(
            modifier = Modifier
                .fillMaxSize()
                .nestedScroll(scrollBehavior.nestedScrollConnection)
                .consumeWindowInsets(padding)
                .padding(padding.onlyHorizontal())
                .verticalScrollbar(
                    scrollState,
                    contentPadding = PaddingValues(
                        top = padding.calculateTopPadding() + 12.dp,
                        bottom = padding.calculateBottomPadding() + 12.dp + LocalFloatingBarPadding.current,
                    ),
                )
                .verticalScroll(scrollState)
                .padding(
                    start = 16.dp,
                    top = padding.calculateTopPadding() + 12.dp,
                    end = 16.dp,
                    bottom = padding.calculateBottomPadding() + 12.dp + LocalFloatingBarPadding.current,
                ),
            spacing = 12.dp,
            first = {
                if (uiState.isNoticeVisible) {
                    NoticeCard(onHide = viewModel::hideNotice)
                }

                StatusCard(
                    modifier = Modifier.fillMaxWidth(),
                    state = uiState.kernelpatchState,
                    version = uiState.kernelpatchInstalledVersion,
                    isExternal = uiState.isExternalMagisk,
                    kernel = uiState.live.kernel,
                    selinux = uiState.live.selinux,
                    onInstallClicked = { showInstallDialog = true }
                )

                if (uiState.kernelpatchState != HomeViewModel.State.INVALID) {
                    StatGrid(
                        superuserCount = uiState.superuserCount,
                        moduleCount = uiState.moduleCount,
                        selinux = uiState.live.selinux,
                        uptime = uiState.live.uptime,
                    )
                }

                if (uiState.live.meters.isNotEmpty()) {
                    ResourcesCard(meters = uiState.live.meters)
                }
            },
            second = {
                uiState.infoSections.forEach { section ->
                    InfoSectionCard(section)
                }
            },
        )
    }

    InstallDialog(
        show = showInstallDialog,
        onDismiss = { showInstallDialog = false },
        installVm = installVm,
    )
}

@Composable
private fun RebootButton(
    modifier: Modifier = Modifier
) {
    var showMenu by remember { mutableStateOf(false) }
    val context = LocalContext.current
    var safeModeEnabled by remember { mutableIntStateOf(Config.bootloop) }

    val showUserspace = Build.VERSION.SDK_INT >= Build.VERSION_CODES.R &&
        context.getSystemService<PowerManager>()?.isRebootingUserspaceSupported == true
    val showSafeMode = Const.Version.atLeast_28_0()

    val items = buildList {
        add(RebootOption(CoreR.string.reboot, Icons.Default.RestartAlt) { reboot() })
        if (showUserspace) {
            add(RebootOption(CoreR.string.reboot_userspace, Icons.Default.Refresh) { reboot("userspace") })
        }
        add(RebootOption(CoreR.string.reboot_recovery, Icons.Default.Build) { reboot("recovery") })
        add(RebootOption(CoreR.string.reboot_bootloader, Icons.Default.Android) { reboot("bootloader") })
        add(RebootOption(CoreR.string.reboot_download, Icons.Default.Download) { reboot("download") })
        add(RebootOption(CoreR.string.reboot_edl, Icons.Default.Memory) { reboot("edl") })
        if (showSafeMode) {
            add(RebootOption(CoreR.string.reboot_safe_mode, Icons.Default.Security) {
                val newVal = if (safeModeEnabled >= 2) 0 else 2
                Config.bootloop = newVal
                safeModeEnabled = newVal
            })
        }
    }

    Box(modifier = modifier) {
        IconButton(
            onClick = { showMenu = true },
        ) {
            Icon(
                imageVector = Icons.Default.PowerSettingsNew,
                contentDescription = stringResource(CoreR.string.reboot),
            )
        }
        DropdownMenu(
            expanded = showMenu,
            onDismissRequest = { showMenu = false },
            offset = DpOffset(x = (-8).dp, y = 0.dp),
            shape = RoundedCornerShape(16.dp)
        ) {
            items.forEach { item ->
                val isSafeMode = item.labelRes == CoreR.string.reboot_safe_mode
                if (isSafeMode) {
                    HorizontalDivider(
                        modifier = Modifier.padding(vertical = 4.dp),
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                    )
                }
                DropdownMenuItem(
                    modifier = if (isSafeMode) {
                        Modifier.semantics { toggleableState = ToggleableState(safeModeEnabled >= 2) }
                    } else Modifier,
                    text = {
                        Text(
                            text = stringResource(item.labelRes),
                            style = MaterialTheme.typography.bodyLarge
                        )
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = item.icon,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp)
                        )
                    },
                    trailingIcon = if (isSafeMode && safeModeEnabled >= 2) {
                        {
                            Icon(
                                imageVector = Icons.Default.Check,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    } else null,
                    onClick = {
                        item.action()
                        if (!isSafeMode) showMenu = false
                    }
                )
            }
        }
    }
}

private class RebootOption(val labelRes: Int, val icon: ImageVector, val action: () -> Unit)

@Composable
private fun NoticeCard(
    onHide: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(28.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer)
    ) {
        Row(
            modifier = Modifier.padding(start = 16.dp, top = 6.dp, bottom = 6.dp, end = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = stringResource(CoreR.string.home_notice_content),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onTertiaryContainer,
                modifier = Modifier
                    .weight(1f)
                    .padding(vertical = 6.dp)
            )
            IconButton(onClick = onHide) {
                Icon(
                    imageVector = Icons.Default.Close,
                    contentDescription = stringResource(CoreR.string.hide),
                    modifier = Modifier.size(18.dp),
                    tint = MaterialTheme.colorScheme.onTertiaryContainer,
                )
            }
        }
    }
}

@Composable
private fun InstallButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    isPrimary: Boolean = false,
) {
    val buttonContent = @Composable {
        Icon(
            painter = painterResource(R.drawable.ic_download),
            contentDescription = null,
            modifier = Modifier.size(ButtonDefaults.IconSize),
        )
        Spacer(Modifier.width(ButtonDefaults.IconSpacing))
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
        )
    }

    if (isPrimary) {
        Button(
            onClick = onClick,
            contentPadding = ButtonDefaults.ButtonWithIconContentPadding,
            modifier = modifier,
        ) {
            buttonContent()
        }
    } else {
        FilledTonalButton(
            onClick = onClick,
            contentPadding = ButtonDefaults.ButtonWithIconContentPadding,
            modifier = modifier,
        ) {
            buttonContent()
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun StatusCard(
    state: HomeViewModel.State,
    version: String,
    isExternal: Boolean,
    kernel: String,
    selinux: String,
    onInstallClicked: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val isInstalled = state != HomeViewModel.State.INVALID
    val actionLabel = when (state) {
        HomeViewModel.State.OUTDATED -> stringResource(CoreR.string.update)
        HomeViewModel.State.INVALID -> stringResource(CoreR.string.install)
        HomeViewModel.State.UP_TO_DATE -> stringResource(CoreR.string.reinstall)
        HomeViewModel.State.LOADING -> null
    }
    val containerColor = if (isInstalled) MaterialTheme.colorScheme.primaryContainer
    else MaterialTheme.colorScheme.errorContainer
    val contentColor = if (isInstalled) MaterialTheme.colorScheme.onPrimaryContainer
    else MaterialTheme.colorScheme.onErrorContainer

    Card(
        modifier = modifier,
        shape = RoundedCornerShape(28.dp),
        colors = CardDefaults.cardColors(
            containerColor = containerColor,
            contentColor = contentColor,
        ),
    ) {
        Column(modifier = Modifier.padding(20.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = if (isInstalled) Icons.Default.CheckCircle else Icons.Default.Warning,
                    contentDescription = null,
                    modifier = Modifier.size(40.dp),
                )
                Spacer(Modifier.width(16.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(
                            when (state) {
                                HomeViewModel.State.INVALID -> CoreR.string.not_installed
                                HomeViewModel.State.OUTDATED -> CoreR.string.home_status_outdated
                                else -> if (isExternal) CoreR.string.home_status_external
                                else CoreR.string.home_status_working
                            }
                        ),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.SemiBold,
                    )
                    if (isInstalled) {
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = stringResource(
                                CoreR.string.home_version_fmt,
                                version.ifEmpty { stringResource(CoreR.string.not_available) }
                            ),
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                }
                if (actionLabel != null) {
                    Spacer(Modifier.width(12.dp))
                    InstallButton(
                        label = actionLabel,
                        onClick = onInstallClicked,
                        isPrimary = !isInstalled,
                    )
                }
            }

            val chips = buildList {
                if (kernel.isNotBlank()) add(Icons.Default.Code to kernel)
                if (selinux.isNotBlank()) add(Icons.Default.Security to "SELinux: $selinux")
                add(Icons.Default.Android to "Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})")
                add(Icons.Default.Memory to (Build.SUPPORTED_ABIS.firstOrNull() ?: "-"))
                add(Icons.Default.Smartphone to "${Build.MANUFACTURER} ${Build.MODEL}")
            }
            Spacer(Modifier.height(14.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                chips.forEach { (icon, text) -> InfoChip(icon, text, contentColor) }
            }
        }
    }
}

@Composable
private fun InfoChip(icon: ImageVector, text: String, contentColor: Color) {
    Surface(
        shape = RoundedCornerShape(50),
        color = contentColor.copy(alpha = 0.12f),
        contentColor = contentColor,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(AssistChipDefaults.IconSize))
            Spacer(Modifier.width(6.dp))
            Text(
                text = text,
                style = MaterialTheme.typography.labelMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun StatGrid(
    superuserCount: Int,
    moduleCount: Int,
    selinux: String,
    uptime: String,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Min),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            StatTile(
                modifier = Modifier.weight(1f).fillMaxHeight(),
                label = stringResource(CoreR.string.superuser),
                value = superuserCount.toString(),
                container = MaterialTheme.colorScheme.secondaryContainer,
                content = MaterialTheme.colorScheme.onSecondaryContainer,
            )
            StatTile(
                modifier = Modifier.weight(1f).fillMaxHeight(),
                label = stringResource(CoreR.string.modules),
                value = moduleCount.toString(),
                container = MaterialTheme.colorScheme.secondaryContainer,
                content = MaterialTheme.colorScheme.onSecondaryContainer,
            )
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Min),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            StatTile(
                modifier = Modifier.weight(1f).fillMaxHeight(),
                label = stringResource(CoreR.string.home_info_selinux),
                value = selinux.ifBlank { "-" },
                container = MaterialTheme.colorScheme.tertiaryContainer,
                content = MaterialTheme.colorScheme.onTertiaryContainer,
                compact = true,
            )
            StatTile(
                modifier = Modifier.weight(1f).fillMaxHeight(),
                label = stringResource(CoreR.string.info_uptime),
                value = uptime.ifBlank { "-" },
                container = MaterialTheme.colorScheme.tertiaryContainer,
                content = MaterialTheme.colorScheme.onTertiaryContainer,
                compact = true,
            )
        }
    }
}

@Composable
private fun StatTile(
    label: String,
    value: String,
    container: Color,
    content: Color,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = container, contentColor = content),
    ) {
        Column(modifier = Modifier.padding(horizontal = 20.dp, vertical = 16.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium,
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = value,
                style = if (compact) MaterialTheme.typography.titleLarge
                else MaterialTheme.typography.headlineMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun ResourcesCard(
    meters: List<Meter>,
    modifier: Modifier = Modifier,
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
    ) {
        Column(modifier = Modifier.padding(horizontal = 20.dp, vertical = 16.dp)) {
            SectionHeader(icon = Icons.Default.Memory, title = stringResource(CoreR.string.home_sec_resources))
            Spacer(Modifier.height(8.dp))
            meters.forEachIndexed { index, meter ->
                MeterRow(meter)
                if (index < meters.lastIndex) Spacer(Modifier.height(14.dp))
            }
        }
    }
}

@Composable
private fun MeterRow(meter: Meter) {
    val progress by animateFloatAsState(targetValue = meter.fraction, label = "meter")
    val color = if (meter.fraction > 0.9f && meter.label != CoreR.string.meter_battery) MaterialTheme.colorScheme.error
    else if (meter.fraction < 0.15f && meter.label == CoreR.string.meter_battery) MaterialTheme.colorScheme.error
    else MaterialTheme.colorScheme.primary
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(meter.label),
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.weight(1f),
            )
            Text(
                text = meter.primary,
                style = MaterialTheme.typography.bodyMedium,
            )
        }
        Spacer(Modifier.height(6.dp))
        LinearProgressIndicator(
            progress = { progress },
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp),
            color = color,
            trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = meter.secondary,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun SectionHeader(icon: ImageVector, title: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            modifier = Modifier.size(20.dp),
            tint = MaterialTheme.colorScheme.primary,
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.primary,
        )
    }
}

private fun sectionIcon(@androidx.annotation.StringRes title: Int): ImageVector = when (title) {
    CoreR.string.home_sec_root -> Icons.Default.Security
    CoreR.string.home_sec_kernel -> Icons.Default.Code
    CoreR.string.home_sec_security -> Icons.Default.Lock
    CoreR.string.home_sec_android -> Icons.Default.Android
    CoreR.string.home_sec_device -> Icons.Default.Smartphone
    CoreR.string.home_sec_battery -> Icons.Default.BatteryFull
    else -> Icons.Default.Info
}

@Composable
private fun InfoSectionCard(
    section: InfoSection,
    modifier: Modifier = Modifier,
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
    ) {
        SelectionContainer {
            Column(modifier = Modifier.padding(horizontal = 20.dp, vertical = 16.dp)) {
                SectionHeader(icon = sectionIcon(section.title), title = stringResource(section.title))
                Spacer(Modifier.height(4.dp))
                section.rows.forEachIndexed { index, row ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 8.dp),
                        verticalAlignment = Alignment.Top,
                    ) {
                        Text(
                            text = stringResource(row.label),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(0.4f),
                        )
                        Spacer(Modifier.width(12.dp))
                        Text(
                            text = row.value,
                            style = MaterialTheme.typography.bodyMedium,
                            textAlign = TextAlign.End,
                            modifier = Modifier.weight(0.6f),
                        )
                    }
                    if (index < section.rows.lastIndex) {
                        HorizontalDivider(
                            thickness = 0.5.dp,
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun UninstallComposableDialog(
    onDismiss: () -> Unit,
    onCompleteUninstall: () -> Unit,
    onRestoreImage: () -> Unit,
    modifier: Modifier = Modifier
) {
    KernelPatchDialog(
        modifier = modifier,
        onDismissRequest = onDismiss,
        title = stringResource(CoreR.string.uninstall_kernelpatch_title),
        confirmText = stringResource(CoreR.string.complete_uninstall),
        onConfirm = onCompleteUninstall,
        dismissText = stringResource(CoreR.string.restore_img),
        onDismiss = onRestoreImage,
    ) {
        Text(text = stringResource(CoreR.string.uninstall_kernelpatch_msg))
    }
}

@Composable
private fun EnvFixComposableDialog(
    code: Int,
    onDismiss: () -> Unit,
    onNavigateInstall: () -> Unit,
    onFixEnv: () -> Unit,
    modifier: Modifier = Modifier
) {
    val needsFullFix = code == 2 ||
        Info.env.versionCode != BuildConfig.APP_VERSION_CODE ||
        Info.env.versionString != BuildConfig.APP_VERSION_NAME

    KernelPatchDialog(
        modifier = modifier,
        onDismissRequest = onDismiss,
        title = stringResource(CoreR.string.env_fix_title),
        confirmText = stringResource(android.R.string.ok),
        onConfirm = {
            if (needsFullFix) onNavigateInstall() else onFixEnv()
        },
        dismissText = stringResource(android.R.string.cancel),
        onDismiss = onDismiss,
    ) {
        Text(
            text = stringResource(
                if (needsFullFix) CoreR.string.env_full_fix_msg else CoreR.string.env_fix_msg
            )
        )
    }
}
