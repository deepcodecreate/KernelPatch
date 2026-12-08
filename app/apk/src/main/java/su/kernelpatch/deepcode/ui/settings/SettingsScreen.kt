package su.kernelpatch.deepcode.ui.settings

import su.kernelpatch.deepcode.ui.LocalFloatingBarPadding
import android.webkit.URLUtil
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.ColorLens
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.People
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Update
import su.kernelpatch.deepcode.ui.component.SettingsGroup
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.compose.dropUnlessResumed
import su.kernelpatch.deepcode.core.utils.LocaleSetting
import su.kernelpatch.deepcode.core.utils.MediaStoreUtils
import su.kernelpatch.deepcode.ui.component.AdaptiveColumns
import su.kernelpatch.deepcode.ui.component.KernelPatchDialog
import su.kernelpatch.deepcode.ui.component.SettingsArrow
import su.kernelpatch.deepcode.ui.component.SettingsDropdown
import su.kernelpatch.deepcode.ui.component.SettingsSwitch
import su.kernelpatch.deepcode.ui.component.SmallTitle
import su.kernelpatch.deepcode.ui.component.onlyHorizontal
import su.kernelpatch.deepcode.ui.component.rememberBiometricAuth
import su.kernelpatch.deepcode.ui.component.rememberNotificationPermissionLauncher
import su.kernelpatch.deepcode.ui.component.verticalScrollbar
import su.kernelpatch.deepcode.core.R as CoreR

@Composable
fun SettingsScreen(
    viewModel: SettingsViewModel,
    modifier: Modifier = Modifier,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val requireAuth = rememberBiometricAuth()
    val enableCheckUpdate = rememberNotificationPermissionLauncher { viewModel.setCheckUpdate(true) }

    LifecycleResumeEffect(viewModel) {
        viewModel.refreshEnvironment()
        onPauseOrDispose {}
    }

    SettingsContent(
        uiState = uiState,
        onOpenSystemLocale = {
            context.startActivity(LocaleSetting.localeSettingsIntent)
        },
        onLanguageSelected = viewModel::setLanguage,
        onColorModeSelected = viewModel::setColorMode,
        onAccentSelected = viewModel::setAccentPalette,
        onUpdateChannelSelected = viewModel::setUpdateChannel,
        onOpenCustomUrlDialog = viewModel::openCustomChannelUrlDialog,
        onSaveCustomUrl = viewModel::saveCustomChannelUrl,
        onToggleDoh = viewModel::setDoh,
        onToggleCheckUpdate = { enabled ->
            if (enabled) enableCheckUpdate() else viewModel.setCheckUpdate(false)
        },
        onOpenDownloadPathDialog = viewModel::openDownloadPathDialog,
        onSaveDownloadPath = viewModel::saveDownloadPath,
        onToggleRandomPackageName = viewModel::setRandomPackageName,
        onCreateHosts = viewModel::createHosts,
        onToggleZygisk = viewModel::toggleZygisk,
        onToggleDenyList = viewModel::toggleDenyList,
        onNavigateToDenyList = dropUnlessResumed { viewModel.navigateToDenyList() },
        onToggleSuAuth = { newValue ->
            requireAuth(force = true) {
                viewModel.setSuAuth(newValue)
            }
        },
        onMultiuserModeSelected = viewModel::setMultiuserMode,
        onNamespaceModeSelected = viewModel::setNamespaceMode,
        onNotificationModeSelected = viewModel::setNotificationMode,
        onToggleSuRestrict = viewModel::setSuRestrict,
        onDismissDialog = viewModel::dismissDialog,
        modifier = modifier,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsContent(
    uiState: SettingsUiState,
    onOpenSystemLocale: () -> Unit,
    onLanguageSelected: (Int) -> Unit,
    onColorModeSelected: (Int) -> Unit,
    onAccentSelected: (Int) -> Unit,
    onUpdateChannelSelected: (Int) -> Unit,
    onOpenCustomUrlDialog: () -> Unit,
    onSaveCustomUrl: (String) -> Unit,
    onToggleDoh: (Boolean) -> Unit,
    onToggleCheckUpdate: (Boolean) -> Unit,
    onOpenDownloadPathDialog: () -> Unit,
    onSaveDownloadPath: (String) -> Unit,
    onToggleRandomPackageName: (Boolean) -> Unit,
    onCreateHosts: () -> Unit,
    onToggleZygisk: (Boolean) -> Unit,
    onToggleDenyList: (Boolean) -> Unit,
    onNavigateToDenyList: () -> Unit,
    onToggleSuAuth: (Boolean) -> Unit,
    onMultiuserModeSelected: (Int) -> Unit,
    onNamespaceModeSelected: (Int) -> Unit,
    onNotificationModeSelected: (Int) -> Unit,
    onToggleSuRestrict: (Boolean) -> Unit,
    onDismissDialog: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()
    val scrollState = rememberScrollState()

    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                title = { Text(stringResource(CoreR.string.settings)) },
                scrollBehavior = scrollBehavior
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
            spacing = 16.dp,
            first = {
                Column {
                    CustomizationSection(
                        uiState = uiState,
                        onOpenSystemLocale = onOpenSystemLocale,
                        onLanguageSelected = onLanguageSelected,
                        onColorModeSelected = onColorModeSelected,
                        onAccentSelected = onAccentSelected,
                    )
                }
                if (uiState.hasRootSections) {
                    Column {
                        AppSettingsSection(
                            uiState = uiState,
                            onUpdateChannelSelected = onUpdateChannelSelected,
                            onOpenCustomUrlDialog = onOpenCustomUrlDialog,
                            onToggleDoh = onToggleDoh,
                            onToggleCheckUpdate = onToggleCheckUpdate,
                            onOpenDownloadPathDialog = onOpenDownloadPathDialog,
                            onToggleRandomPackageName = onToggleRandomPackageName,
                        )
                    }
                }
            },
            second = {
                if (!uiState.hasRootSections) {
                    Column {
                        AppSettingsSection(
                            uiState = uiState,
                            onUpdateChannelSelected = onUpdateChannelSelected,
                            onOpenCustomUrlDialog = onOpenCustomUrlDialog,
                            onToggleDoh = onToggleDoh,
                            onToggleCheckUpdate = onToggleCheckUpdate,
                            onOpenDownloadPathDialog = onOpenDownloadPathDialog,
                            onToggleRandomPackageName = onToggleRandomPackageName,
                        )
                    }
                }
                if (uiState.isKernelPatchInstalled) {
                    Column {
                        KernelPatchSection(
                            uiState = uiState,
                            onCreateHosts = onCreateHosts,
                            onToggleZygisk = onToggleZygisk,
                            onToggleDenyList = onToggleDenyList,
                            onNavigateToDenyList = onNavigateToDenyList,
                        )
                    }
                }
                if (uiState.isSuperUserAvailable) {
                    Column {
                        SuperuserSection(
                            uiState = uiState,
                            onToggleSuAuth = onToggleSuAuth,
                            onMultiuserModeSelected = onMultiuserModeSelected,
                            onNamespaceModeSelected = onNamespaceModeSelected,
                            onNotificationModeSelected = onNotificationModeSelected,
                            onToggleSuRestrict = onToggleSuRestrict,
                        )
                    }
                }
            },
        )
    }

    when (val dialog = uiState.activeDialog) {
        is SettingsDialog.CustomChannelUrl -> {
            UpdateChannelUrlDialog(
                initialUrl = dialog.initialUrl,
                onConfirm = onSaveCustomUrl,
                onDismiss = onDismissDialog,
            )
        }
        is SettingsDialog.DownloadPath -> {
            DownloadPathDialog(
                initialPath = dialog.initialPath,
                onConfirm = onSaveDownloadPath,
                onDismiss = onDismissDialog,
            )
        }
        null -> Unit
    }
}

@Composable
private fun CustomizationSection(
    uiState: SettingsUiState,
    onOpenSystemLocale: () -> Unit,
    onLanguageSelected: (Int) -> Unit,
    onColorModeSelected: (Int) -> Unit,
    onAccentSelected: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    SmallTitle(text = stringResource(CoreR.string.settings_customization))
    SettingsGroup(modifier = modifier.fillMaxWidth()) {
        if (uiState.useLocaleManager) {
            val appLocale = LocaleSetting.instance.appLocale
            SettingsArrow(
                title = stringResource(CoreR.string.language),
                icon = Icons.Rounded.Language,
                summary = appLocale?.getDisplayName(appLocale)
                    ?: stringResource(CoreR.string.system_default),
                onClick = onOpenSystemLocale
            )
        } else {
            SettingsDropdown(
                title = stringResource(CoreR.string.language),
                icon = Icons.Rounded.Language,
                items = uiState.availableLanguages,
                selectedIndex = uiState.selectedLanguageIndex,
                onSelectedIndexChange = onLanguageSelected
            )
        }

        val colorModes = stringArrayResource(CoreR.array.color_mode).asList()
        SettingsDropdown(
            title = stringResource(CoreR.string.settings_color_mode),
            icon = Icons.Rounded.Palette,
            items = if (uiState.isDynamicColorSupported) colorModes else colorModes.drop(3),
            selectedIndex = uiState.selectedColorModeIndex,
            onSelectedIndexChange = onColorModeSelected
        )
        SettingsDropdown(
            title = stringResource(CoreR.string.settings_accent_color),
            icon = Icons.Rounded.ColorLens,
            items = stringArrayResource(CoreR.array.accent_palette).asList(),
            selectedIndex = uiState.selectedAccentIndex,
            onSelectedIndexChange = onAccentSelected
        )
    }
}

@Composable
private fun AppSettingsSection(
    uiState: SettingsUiState,
    onUpdateChannelSelected: (Int) -> Unit,
    onOpenCustomUrlDialog: () -> Unit,
    onToggleDoh: (Boolean) -> Unit,
    onToggleCheckUpdate: (Boolean) -> Unit,
    onOpenDownloadPathDialog: () -> Unit,
    onToggleRandomPackageName: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    SmallTitle(text = stringResource(CoreR.string.home_app_title))
    SettingsGroup(modifier = modifier.fillMaxWidth()) {
        SettingsDropdown(
            title = stringResource(CoreR.string.settings_update_channel_title),
            icon = Icons.Rounded.SystemUpdate,
            items = stringArrayResource(CoreR.array.update_channel).asList(),
            selectedIndex = uiState.selectedUpdateChannelIndex,
            onSelectedIndexChange = onUpdateChannelSelected
        )

        if (uiState.isCustomChannel) {
            SettingsArrow(
                title = stringResource(CoreR.string.settings_update_custom),
                icon = Icons.Rounded.Link,
                summary = uiState.customChannelUrl.ifBlank { null },
                onClick = onOpenCustomUrlDialog
            )
        }

        SettingsSwitch(
            title = stringResource(CoreR.string.settings_doh_title),
            icon = Icons.Rounded.Dns,
            summary = stringResource(CoreR.string.settings_doh_description),
            checked = uiState.dohEnabled,
            onCheckedChange = onToggleDoh
        )

        SettingsSwitch(
            title = stringResource(CoreR.string.settings_check_update_title),
            icon = Icons.Rounded.Update,
            summary = stringResource(CoreR.string.settings_check_update_summary),
            checked = uiState.checkUpdateEnabled,
            onCheckedChange = onToggleCheckUpdate
        )

        SettingsArrow(
            title = stringResource(CoreR.string.settings_download_path_title),
            icon = Icons.Rounded.Folder,
            summary = uiState.downloadPathDisplay,
            onClick = onOpenDownloadPathDialog
        )

        SettingsSwitch(
            title = stringResource(CoreR.string.settings_random_name_title),
            icon = Icons.Rounded.Shuffle,
            summary = stringResource(CoreR.string.settings_random_name_description),
            checked = uiState.randomPackageNameEnabled,
            onCheckedChange = onToggleRandomPackageName
        )
    }
}

@Composable
private fun KernelPatchSection(
    uiState: SettingsUiState,
    onCreateHosts: () -> Unit,
    onToggleZygisk: (Boolean) -> Unit,
    onToggleDenyList: (Boolean) -> Unit,
    onNavigateToDenyList: () -> Unit,
    modifier: Modifier = Modifier
) {
    SmallTitle(text = stringResource(CoreR.string.kernelpatch))
    SettingsGroup(modifier = modifier.fillMaxWidth()) {
        SettingsArrow(
            title = stringResource(CoreR.string.settings_hosts_title),
            icon = Icons.Rounded.Description,
            summary = stringResource(CoreR.string.settings_hosts_summary),
            onClick = onCreateHosts
        )

        if (uiState.isZygiskSupported) {
            SettingsSwitch(
                title = stringResource(CoreR.string.zygisk),
                icon = Icons.Rounded.Bolt,
                summary = stringResource(
                    if (uiState.isZygiskPendingReboot) CoreR.string.reboot_apply_change
                    else CoreR.string.settings_zygisk_summary
                ),
                checked = uiState.zygiskEnabled,
                onCheckedChange = onToggleZygisk
            )

            SettingsSwitch(
                title = stringResource(CoreR.string.settings_denylist_title),
                icon = Icons.Rounded.Block,
                summary = stringResource(CoreR.string.settings_denylist_summary),
                checked = uiState.denyListEnabled,
                onCheckedChange = onToggleDenyList
            )

            SettingsArrow(
                title = stringResource(CoreR.string.settings_denylist_config_title),
                icon = Icons.Rounded.Tune,
                summary = stringResource(CoreR.string.settings_denylist_config_summary),
                onClick = onNavigateToDenyList
            )
        }
    }
}

@Composable
private fun SuperuserSection(
    uiState: SettingsUiState,
    onToggleSuAuth: (Boolean) -> Unit,
    onMultiuserModeSelected: (Int) -> Unit,
    onNamespaceModeSelected: (Int) -> Unit,
    onNotificationModeSelected: (Int) -> Unit,
    onToggleSuRestrict: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    SmallTitle(text = stringResource(CoreR.string.superuser))
    SettingsGroup(modifier = modifier.fillMaxWidth()) {
        SettingsSwitch(
            title = stringResource(CoreR.string.settings_su_auth_title),
            icon = Icons.Rounded.Fingerprint,
            summary = stringResource(
                if (uiState.isDeviceSecure) CoreR.string.settings_su_auth_summary
                else CoreR.string.settings_su_auth_insecure
            ),
            checked = uiState.suAuthEnabled,
            enabled = uiState.isDeviceSecure,
            onCheckedChange = onToggleSuAuth
        )

        if (uiState.isMultiuserSupported) {
            val multiuserSummaries = stringArrayResource(CoreR.array.multiuser_summary)
            SettingsDropdown(
                title = stringResource(CoreR.string.multiuser_mode),
                icon = Icons.Rounded.People,
                summary = multiuserSummaries.getOrElse(uiState.selectedMultiuserModeIndex) { "" },
                items = stringArrayResource(CoreR.array.multiuser_mode).asList(),
                selectedIndex = uiState.selectedMultiuserModeIndex,
                enabled = uiState.isMultiuserEditable,
                onSelectedIndexChange = onMultiuserModeSelected
            )
        }

        val namespaceSummaries = stringArrayResource(CoreR.array.namespace_summary)
        SettingsDropdown(
            title = stringResource(CoreR.string.mount_namespace_mode),
            icon = Icons.Rounded.Layers,
            summary = namespaceSummaries.getOrElse(uiState.selectedNamespaceModeIndex) { "" },
            items = stringArrayResource(CoreR.array.namespace).asList(),
            selectedIndex = uiState.selectedNamespaceModeIndex,
            onSelectedIndexChange = onNamespaceModeSelected
        )

        SettingsDropdown(
            title = stringResource(CoreR.string.superuser_notification),
            icon = Icons.Rounded.Notifications,
            items = stringArrayResource(CoreR.array.su_notification).asList(),
            selectedIndex = uiState.selectedNotificationModeIndex,
            onSelectedIndexChange = onNotificationModeSelected
        )

        if (uiState.isSuRestrictSupported) {
            SettingsSwitch(
                title = stringResource(CoreR.string.settings_su_restrict_title),
                icon = Icons.Rounded.Shield,
                summary = stringResource(CoreR.string.settings_su_restrict_summary),
                checked = uiState.suRestrictEnabled,
                onCheckedChange = onToggleSuRestrict
            )
        }
    }
}

@Composable
private fun UpdateChannelUrlDialog(
    initialUrl: String,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    var url by rememberSaveable(initialUrl) { mutableStateOf(initialUrl) }
    val isValidUrl = remember(url) {
        url.isBlank() || (
            (url.startsWith("http://", ignoreCase = true) || url.startsWith("https://", ignoreCase = true)) &&
            URLUtil.isValidUrl(url)
        )
    }

    KernelPatchDialog(
        modifier = modifier,
        onDismissRequest = onDismiss,
        title = stringResource(CoreR.string.settings_update_custom_msg),
        confirmText = stringResource(android.R.string.ok),
        confirmEnabled = isValidUrl,
        onConfirm = {
            if (isValidUrl) {
                onConfirm(url)
            }
        },
        dismissText = stringResource(android.R.string.cancel),
        onDismiss = onDismiss,
        scrollable = true,
    ) {
        Column(modifier = Modifier.padding(top = 8.dp)) {
            OutlinedTextField(
                value = url,
                onValueChange = { url = it },
                isError = !isValidUrl,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
private fun DownloadPathDialog(
    initialPath: String,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    var path by rememberSaveable(initialPath) { mutableStateOf(initialPath) }

    KernelPatchDialog(
        modifier = modifier,
        onDismissRequest = onDismiss,
        title = stringResource(CoreR.string.settings_download_path_title),
        confirmText = stringResource(android.R.string.ok),
        onConfirm = {
            onConfirm(path.trim())
        },
        dismissText = stringResource(android.R.string.cancel),
        onDismiss = onDismiss,
        scrollable = true,
    ) {
        Column {
            Text(
                text = stringResource(CoreR.string.settings_download_path_message, MediaStoreUtils.fullPath(path)),
                modifier = Modifier.padding(bottom = 8.dp)
            )
            OutlinedTextField(
                value = path,
                onValueChange = { path = it },
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}
