package su.kernelpatch.deepcode.ui.module

import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.lazy.staggeredgrid.items
import androidx.compose.foundation.lazy.staggeredgrid.rememberLazyStaggeredGridState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.compose.dropUnlessResumed
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import su.kernelpatch.deepcode.R
import su.kernelpatch.deepcode.core.Info
import su.kernelpatch.deepcode.core.di.ServiceLocator
import su.kernelpatch.deepcode.core.download.DownloadEngine
import su.kernelpatch.deepcode.core.model.module.OnlineModule
import su.kernelpatch.deepcode.ui.LocalFloatingBarPadding
import su.kernelpatch.deepcode.ui.MainActivity
import su.kernelpatch.deepcode.ui.component.ConfirmResult
import su.kernelpatch.deepcode.ui.component.KernelPatchDialog
import su.kernelpatch.deepcode.ui.component.MarkdownTextAsync
import su.kernelpatch.deepcode.ui.component.onlyHorizontal
import su.kernelpatch.deepcode.ui.component.rememberConfirmDialog
import su.kernelpatch.deepcode.utils.textHolder
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.FloatingActionButton
import top.yukonga.miuix.kmp.basic.HorizontalDivider
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.Switch
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TopAppBar
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Delete
import top.yukonga.miuix.kmp.icon.symbol.Undo
import top.yukonga.miuix.kmp.icon.symbol.UploadCloud
import top.yukonga.miuix.kmp.symbol.toImageVector
import top.yukonga.miuix.kmp.theme.ColorSchemeMode
import top.yukonga.miuix.kmp.theme.LocalContentColor
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.theme.MiuixTheme.colorScheme
import top.yukonga.miuix.kmp.theme.ThemeColorSpec
import top.yukonga.miuix.kmp.theme.ThemeController
import top.yukonga.miuix.kmp.theme.ThemePaletteStyle
import su.kernelpatch.deepcode.core.R as CoreR

/**
 * Modules page drawn in the Miuix (HyperOS) style, the same look as the default
 * KernelSU Manager: collapsing large title, flat rounded cards, 17sp bold names,
 * 12sp summary lines, hairline divider and pill shaped action buttons.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ModuleScreen(
    viewModel: ModuleViewModel,
    isFabAtBottom: Boolean,
    modifier: Modifier = Modifier,
    onRegisterFab: (((() -> Unit)?) -> Unit)? = null,
    contentFocusRequester: FocusRequester? = null,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val resources = LocalResources.current
    val scope = rememberCoroutineScope()

    val localInstallDialog = rememberConfirmDialog()
    val confirmInstallTitle = stringResource(CoreR.string.confirm_install_title)

    var pendingOnlineModule by remember { mutableStateOf<OnlineModule?>(null) }
    var showOnlineDialog by rememberSaveable { mutableStateOf(false) }

    val filePicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) {
            val displayName = context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (cursor.moveToFirst() && idx >= 0) cursor.getString(idx) else null
            } ?: uri.lastPathSegment ?: "module.zip"
            scope.launch {
                val result = localInstallDialog.awaitConfirm(
                    title = confirmInstallTitle,
                    content = resources.getString(CoreR.string.confirm_install, displayName),
                )
                if (result == ConfirmResult.Confirmed) {
                    viewModel.confirmLocalInstall(uri)
                }
            }
        }
    }

    DisposableEffect(onRegisterFab) {
        onRegisterFab?.invoke { filePicker.launch("application/zip") }
        onDispose {
            onRegisterFab?.invoke(null)
        }
    }

    if (showOnlineDialog && pendingOnlineModule != null) {
        OnlineModuleDialog(
            item = pendingOnlineModule!!,
            onDownload = { install ->
                showOnlineDialog = false
                (context as? MainActivity)?.let { activity ->
                    DownloadEngine.startWithActivity(
                        activity,
                        OnlineModuleSubject(pendingOnlineModule!!, install)
                    )
                }
                pendingOnlineModule = null
            },
            onDismiss = {
                showOnlineDialog = false
                pendingOnlineModule = null
            }
        )
    }

    var searching by rememberSaveable { mutableStateOf(false) }
    var query by rememberSaveable { mutableStateOf("") }
    val searchFocus = remember { FocusRequester() }
    var refreshing by remember { mutableStateOf(false) }
    LaunchedEffect(searching) {
        if (searching) searchFocus.requestFocus()
    }

    val dark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val controller = remember(dark) {
        ThemeController(
            colorSchemeMode = if (dark) ColorSchemeMode.Dark else ColorSchemeMode.Light,
            keyColor = null,
            isDark = dark,
            paletteStyle = ThemePaletteStyle.TonalSpot,
            colorSpec = ThemeColorSpec.Spec2025,
        )
    }

    MiuixTheme(controller = controller) {
        CompositionLocalProvider(LocalContentColor provides colorScheme.onBackground) {
            val scrollBehavior = MiuixScrollBehavior()
            val floatingBar = LocalFloatingBarPadding.current

            Scaffold(
                modifier = modifier,
                topBar = {
                    TopAppBar(
                        title = stringResource(CoreR.string.modules),
                        scrollBehavior = scrollBehavior,
                        actions = {
                            IconButton(
                                onClick = {
                                    if (searching) query = ""
                                    searching = !searching
                                },
                            ) {
                                Icon(
                                    imageVector = if (searching) Icons.Default.Close else Icons.Default.Search,
                                    contentDescription = stringResource(android.R.string.search_go),
                                    tint = colorScheme.onSurface,
                                )
                            }
                        },
                    )
                },
                floatingActionButton = {
                    if (onRegisterFab == null) {
                        FloatingActionButton(
                            modifier = Modifier.padding(bottom = floatingBar + 12.dp, end = 12.dp),
                            onClick = { filePicker.launch("application/zip") },
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = stringResource(CoreR.string.module_action_install_external),
                                modifier = Modifier.size(28.dp),
                                tint = colorScheme.onPrimary,
                            )
                        }
                    }
                },
                popupHost = {},
            ) { padding ->
                if (uiState.loading) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(padding),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator()
                    }
                    return@Scaffold
                }

                if (uiState.modules.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(padding)
                            .padding(bottom = floatingBar),
                        contentAlignment = Alignment.Center
                    ) {
                        ModuleEmptyState(text = stringResource(CoreR.string.module_empty))
                    }
                    return@Scaffold
                }

                val filtered = remember(uiState.modules, query) {
                    val q = query.trim()
                    if (q.isEmpty()) uiState.modules
                    else uiState.modules.filter {
                        it.module.name.contains(q, ignoreCase = true) ||
                            it.module.author.contains(q, ignoreCase = true) ||
                            it.module.base.name.contains(q, ignoreCase = true) ||
                            it.module.description.contains(q, ignoreCase = true)
                    }
                }

                val listBottomPadding = padding.calculateBottomPadding() + floatingBar +
                    if (isFabAtBottom) 88.dp else 12.dp

                PullToRefreshBox(
                    isRefreshing = refreshing,
                    onRefresh = {
                        refreshing = true
                        viewModel.reload()
                        scope.launch {
                            delay(900)
                            refreshing = false
                        }
                    },
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(top = padding.calculateTopPadding()),
                ) {
                    val gridState = rememberLazyStaggeredGridState()
                    LazyVerticalStaggeredGrid(
                        columns = StaggeredGridCells.Adaptive(360.dp),
                        state = gridState,
                        modifier = Modifier
                            .fillMaxSize()
                            .nestedScroll(scrollBehavior.nestedScrollConnection)
                            .consumeWindowInsets(padding)
                            .padding(padding.onlyHorizontal()),
                        contentPadding = PaddingValues(
                            start = 12.dp,
                            top = 6.dp,
                            end = 12.dp,
                            bottom = listBottomPadding,
                        ),
                        verticalItemSpacing = 12.dp,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        if (searching) {
                            item(key = "search", span = androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridItemSpan.FullLine) {
                                ModuleSearchField(
                                    query = query,
                                    onQueryChange = { query = it },
                                    focusRequester = searchFocus,
                                    hint = stringResource(CoreR.string.module_search_hint),
                                )
                            }
                        }
                        if (filtered.isEmpty()) {
                            item(key = "empty", span = androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridItemSpan.FullLine) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 48.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    ModuleEmptyState(text = stringResource(CoreR.string.module_no_match))
                                }
                            }
                        }
                        items(
                            items = filtered,
                            key = { it.module.base.name },
                            contentType = { "ModuleCard" }
                        ) { item ->
                            val isLast = item == filtered.lastOrNull()
                            ModuleCard(
                                item = item,
                                viewModel = viewModel,
                                modifier = if (isLast && contentFocusRequester != null) {
                                    Modifier.focusRequester(contentFocusRequester)
                                } else Modifier,
                                onUpdateClick = { onlineModule ->
                                    if (onlineModule != null && Info.isConnected.value == true) {
                                        pendingOnlineModule = onlineModule
                                        showOnlineDialog = true
                                    }
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ModuleSearchField(
    query: String,
    onQueryChange: (String) -> Unit,
    focusRequester: FocusRequester,
    hint: String,
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(colorScheme.secondaryContainer.copy(alpha = 0.6f))
            .padding(horizontal = 16.dp, vertical = 14.dp),
    ) {
        if (query.isEmpty()) {
            Text(
                text = hint,
                fontSize = 16.sp,
                color = colorScheme.onSurfaceVariantSummary,
            )
        }
        BasicTextField(
            value = query,
            onValueChange = onQueryChange,
            modifier = Modifier
                .fillMaxWidth()
                .focusRequester(focusRequester),
            singleLine = true,
            textStyle = TextStyle(fontSize = 16.sp, color = colorScheme.onSurface),
            cursorBrush = SolidColor(colorScheme.primary),
        )
    }
}

@Composable
private fun ModuleEmptyState(text: String) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp),
        modifier = Modifier.padding(horizontal = 32.dp)
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_module),
            contentDescription = null,
            tint = colorScheme.onSurfaceVariantSummary.copy(alpha = 0.6f),
            modifier = Modifier.size(64.dp)
        )
        Text(
            text = text,
            fontSize = 15.sp,
            color = colorScheme.onSurfaceVariantSummary,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun ModuleCard(
    item: ModuleItem,
    viewModel: ModuleViewModel,
    onUpdateClick: (OnlineModule?) -> Unit,
    modifier: Modifier = Modifier
) {
    val secondaryContainer = colorScheme.secondaryContainer.copy(alpha = 0.8f)
    val actionIconTint = colorScheme.onSurface.copy(alpha = if (colorScheme.background.luminance() < 0.5f) 0.7f else 0.9f)
    val updateBg = colorScheme.tertiaryContainer.copy(alpha = 0.6f)
    val updateTint = colorScheme.onTertiaryContainer.copy(alpha = 0.8f)
    val hasUpdate = item.showUpdate && item.updateReady
    val textDecoration = if (item.isRemoved) TextDecoration.LineThrough else null
    val hasDescription = item.module.description.isNotBlank()
    val dim = if (!item.isRemoved && item.isEnabled && !item.showNotice) 1f else 0.6f
    var expanded by rememberSaveable(item.module.base.name) { mutableStateOf(false) }

    Card(
        modifier = modifier.fillMaxWidth(),
        insideMargin = PaddingValues(16.dp),
        onClick = if (hasDescription) {
            { expanded = !expanded }
        } else null
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 4.dp)
            ) {
                Text(
                    text = item.module.name,
                    fontSize = 17.sp,
                    fontWeight = FontWeight(550),
                    color = colorScheme.onSurface.copy(alpha = dim),
                    textDecoration = textDecoration,
                )
                Text(
                    text = stringResource(CoreR.string.home_version_fmt, item.module.version),
                    fontSize = 12.sp,
                    modifier = Modifier.padding(top = 2.dp),
                    fontWeight = FontWeight(550),
                    color = colorScheme.onSurfaceVariantSummary.copy(alpha = dim),
                    textDecoration = textDecoration,
                )
                Text(
                    text = stringResource(CoreR.string.module_author_fmt, item.module.author),
                    fontSize = 12.sp,
                    modifier = Modifier.padding(bottom = 1.dp),
                    fontWeight = FontWeight(550),
                    color = colorScheme.onSurfaceVariantSummary.copy(alpha = dim),
                    textDecoration = textDecoration,
                )
            }
            Switch(
                enabled = !item.isUpdated,
                checked = item.isEnabled,
                onCheckedChange = {
                    if (it != item.isEnabled) viewModel.toggleEnabled(item)
                }
            )
        }

        if (hasDescription) {
            Text(
                text = item.module.description,
                fontSize = 14.sp,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 2.dp)
                    .animateContentSize(),
                color = colorScheme.onSurfaceVariantSummary.copy(alpha = dim),
                textDecoration = textDecoration,
                overflow = if (expanded) TextOverflow.Clip else TextOverflow.Ellipsis,
                maxLines = if (expanded) Int.MAX_VALUE else 4,
            )
        }

        if (item.showNotice) {
            Text(
                text = textHolder(item.noticeText),
                fontSize = 12.sp,
                fontWeight = FontWeight(550),
                modifier = Modifier.padding(top = 6.dp),
                color = colorScheme.primary,
            )
        }

        HorizontalDivider(
            modifier = Modifier.padding(vertical = 8.dp),
            thickness = 0.5.dp,
            color = colorScheme.outline.copy(alpha = 0.5f)
        )

        Row {
            AnimatedVisibility(
                visible = item.isEnabled && !item.isRemoved && item.showAction,
                enter = fadeIn(),
                exit = fadeOut()
            ) {
                Row(
                    modifier = Modifier
                        .heightIn(min = 35.dp)
                        .widthIn(min = 35.dp)
                        .clip(CircleShape)
                        .background(secondaryContainer)
                        .clickable(
                            onClick = dropUnlessResumed {
                                viewModel.runAction(item.module.base.name, item.module.name)
                            }
                        )
                        .padding(
                            start = if (!hasUpdate) 6.dp else 0.dp,
                            end = if (!hasUpdate) 8.dp else 0.dp,
                        ),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Icon(
                        modifier = Modifier.size(24.dp),
                        imageVector = Icons.Rounded.PlayArrow,
                        tint = actionIconTint,
                        contentDescription = stringResource(CoreR.string.module_action)
                    )
                    if (!hasUpdate) {
                        Text(
                            modifier = Modifier.padding(start = 3.dp, end = 4.dp),
                            text = stringResource(CoreR.string.module_action),
                            color = actionIconTint,
                            fontWeight = FontWeight.Medium,
                            fontSize = 15.sp,
                        )
                    }
                }
            }

            Spacer(Modifier.weight(1f))

            AnimatedVisibility(
                visible = hasUpdate,
                enter = fadeIn(),
                exit = fadeOut()
            ) {
                IconButton(
                    modifier = Modifier.padding(end = 8.dp),
                    backgroundColor = updateBg,
                    enabled = !item.isRemoved,
                    minHeight = 35.dp,
                    minWidth = 35.dp,
                    onClick = { onUpdateClick(item.module.updateInfo) },
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Icon(
                            modifier = Modifier.size(20.dp),
                            imageVector = MiuixIcons.Symbol.UploadCloud.toImageVector(),
                            tint = updateTint,
                            contentDescription = stringResource(CoreR.string.update),
                        )
                        Text(
                            modifier = Modifier.padding(start = 4.dp, end = 3.dp),
                            text = stringResource(CoreR.string.update),
                            color = updateTint,
                            fontWeight = FontWeight.Medium,
                            fontSize = 15.sp
                        )
                    }
                }
            }

            IconButton(
                minHeight = 35.dp,
                minWidth = 35.dp,
                enabled = !item.isUpdated,
                onClick = { viewModel.toggleRemove(item) },
                backgroundColor = if (item.isRemoved) secondaryContainer.copy(alpha = 0.8f) else secondaryContainer,
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = if (!hasUpdate) 10.dp else 0.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        modifier = Modifier.size(20.dp),
                        imageVector = if (item.isRemoved) {
                            MiuixIcons.Symbol.Undo.toImageVector()
                        } else {
                            MiuixIcons.Symbol.Delete.toImageVector()
                        },
                        tint = actionIconTint,
                        contentDescription = null
                    )
                    if (!hasUpdate) {
                        Text(
                            modifier = Modifier.padding(start = 4.dp, end = 3.dp),
                            text = stringResource(
                                if (item.isRemoved) CoreR.string.module_state_restore
                                else CoreR.string.module_state_remove
                            ),
                            color = actionIconTint,
                            fontWeight = FontWeight.Medium,
                            fontSize = 15.sp
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun OnlineModuleDialog(
    item: OnlineModule,
    onDownload: (install: Boolean) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val svc = ServiceLocator.networkService
    val title = stringResource(
        CoreR.string.repo_install_title,
        item.name, item.version, item.versionCode
    )

    KernelPatchDialog(
        modifier = modifier,
        onDismissRequest = onDismiss,
        title = title,
        confirmText = stringResource(CoreR.string.install),
        onConfirm = { onDownload(true) },
        dismissText = stringResource(android.R.string.cancel),
        onDismiss = onDismiss,
        neutralText = stringResource(CoreR.string.download),
        onNeutral = { onDownload(false) },
        scrollable = true,
    ) {
        MarkdownTextAsync {
            val str = svc.fetchString(item.changelog)
            if (str.length > 1000) str.substring(0, 1000) else str
        }
    }
}
