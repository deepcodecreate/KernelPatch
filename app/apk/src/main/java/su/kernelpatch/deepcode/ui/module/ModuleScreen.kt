package su.kernelpatch.deepcode.ui.module

import su.kernelpatch.deepcode.ui.LocalFloatingBarPadding
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.IconButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import kotlinx.coroutines.delay
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.lazy.staggeredgrid.items
import androidx.compose.foundation.lazy.staggeredgrid.rememberLazyStaggeredGridState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.compose.dropUnlessResumed
import su.kernelpatch.deepcode.R
import su.kernelpatch.deepcode.core.Info
import su.kernelpatch.deepcode.core.di.ServiceLocator
import su.kernelpatch.deepcode.core.download.DownloadEngine
import su.kernelpatch.deepcode.core.model.module.OnlineModule
import su.kernelpatch.deepcode.ui.MainActivity
import su.kernelpatch.deepcode.ui.component.ConfirmResult
import su.kernelpatch.deepcode.ui.component.KernelPatchDialog
import su.kernelpatch.deepcode.ui.component.MarkdownTextAsync
import su.kernelpatch.deepcode.ui.component.onlyHorizontal
import su.kernelpatch.deepcode.ui.component.rememberConfirmDialog
import su.kernelpatch.deepcode.ui.component.verticalScrollbar
import su.kernelpatch.deepcode.utils.textHolder
import kotlinx.coroutines.launch
import su.kernelpatch.deepcode.core.R as CoreR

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
    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()
    val colorScheme = MaterialTheme.colorScheme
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

    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                title = {
                    if (searching) {
                        TextField(
                            value = query,
                            onValueChange = { query = it },
                            modifier = Modifier
                                .fillMaxWidth()
                                .focusRequester(searchFocus),
                            placeholder = { Text(stringResource(CoreR.string.module_search_hint)) },
                            singleLine = true,
                            colors = TextFieldDefaults.colors(
                                focusedContainerColor = Color.Transparent,
                                unfocusedContainerColor = Color.Transparent,
                                focusedIndicatorColor = Color.Transparent,
                                unfocusedIndicatorColor = Color.Transparent,
                            ),
                        )
                    } else {
                        Text(stringResource(CoreR.string.modules))
                    }
                },
                actions = {
                    IconButton(
                        onClick = {
                            if (searching) query = ""
                            searching = !searching
                        }
                    ) {
                        Icon(
                            imageVector = if (searching) Icons.Default.Close else Icons.Default.Search,
                            contentDescription = stringResource(android.R.string.search_go),
                        )
                    }
                },
                scrollBehavior = scrollBehavior
            )
        },
        floatingActionButton = {
            if (onRegisterFab == null) {
                FloatingActionButton(
                    onClick = { filePicker.launch("application/zip") },
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    content = {
                        Icon(
                            imageVector = Icons.Default.Add,
                            contentDescription = stringResource(CoreR.string.module_action_install_external),
                            modifier = Modifier.size(28.dp),
                        )
                    },
                )
            }
        }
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
                    .padding(bottom = LocalFloatingBarPadding.current),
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

        val floatingBar = LocalFloatingBarPadding.current
        val listBottomPadding = padding.calculateBottomPadding() + floatingBar + if (isFabAtBottom) 76.dp else 12.dp
        val scrollbarBottomPadding = padding.calculateBottomPadding() + floatingBar + 12.dp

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
            if (filtered.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(bottom = floatingBar),
                    contentAlignment = Alignment.Center
                ) {
                    ModuleEmptyState(text = stringResource(CoreR.string.module_no_match))
                }
                return@PullToRefreshBox
            }

            val gridState = rememberLazyStaggeredGridState()
            LazyVerticalStaggeredGrid(
                columns = StaggeredGridCells.Adaptive(360.dp),
                state = gridState,
                modifier = Modifier
                    .fillMaxSize()
                    .nestedScroll(scrollBehavior.nestedScrollConnection)
                    .consumeWindowInsets(padding)
                    .padding(padding.onlyHorizontal())
                    .verticalScrollbar(
                        gridState,
                        contentPadding = PaddingValues(
                            top = 4.dp,
                            bottom = scrollbarBottomPadding,
                        ),
                    ),
                contentPadding = PaddingValues(
                    start = 16.dp,
                    top = 8.dp,
                    end = 16.dp,
                    bottom = listBottomPadding,
                ),
                verticalItemSpacing = 12.dp,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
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

@Composable
private fun ModuleEmptyState(text: String) {
    val colorScheme = MaterialTheme.colorScheme
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp),
        modifier = Modifier.padding(horizontal = 32.dp)
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_module),
            contentDescription = null,
            tint = colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
            modifier = Modifier.size(64.dp)
        )
        Text(
            text = text,
            style = MaterialTheme.typography.bodyLarge,
            color = colorScheme.onSurfaceVariant,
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
    val infoAlpha = if (!item.isRemoved && item.isEnabled && !item.showNotice) 1f else 0.5f
    val strikeThrough = if (item.isRemoved) TextDecoration.LineThrough else TextDecoration.None
    val colorScheme = MaterialTheme.colorScheme
    var expanded by rememberSaveable(item.module.base.name) { mutableStateOf(false) }
    val hasDescription = item.module.description.isNotBlank()
    val buttonPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp)
    val buttonMin = Modifier.defaultMinSize(minWidth = 52.dp, minHeight = 36.dp)

    Card(
        onClick = { expanded = !expanded },
        enabled = hasDescription,
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(
            containerColor = colorScheme.surfaceContainerHigh,
            disabledContainerColor = colorScheme.surfaceContainerHigh,
        ),
    ) {
        Column(modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 12.dp)) {
            Column(modifier = Modifier.alpha(infoAlpha)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.Top
                ) {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .padding(end = 12.dp)
                    ) {
                        Text(
                            text = item.module.name,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            textDecoration = strikeThrough,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = stringResource(CoreR.string.home_version_fmt, item.module.version),
                            style = MaterialTheme.typography.bodySmall,
                            color = colorScheme.onSurfaceVariant,
                            textDecoration = strikeThrough,
                        )
                        Text(
                            text = stringResource(CoreR.string.module_author_fmt, item.module.author),
                            style = MaterialTheme.typography.bodySmall,
                            color = colorScheme.onSurfaceVariant,
                            textDecoration = strikeThrough,
                        )
                    }
                    Switch(
                        checked = item.isEnabled,
                        onCheckedChange = { viewModel.toggleEnabled(item) },
                        modifier = Modifier.semantics { contentDescription = item.module.name },
                    )
                }

                if (hasDescription) {
                    Box(
                        modifier = Modifier
                            .padding(top = 8.dp)
                            .animateContentSize(
                                animationSpec = spring(
                                    dampingRatio = Spring.DampingRatioLowBouncy,
                                    stiffness = Spring.StiffnessMedium
                                )
                            )
                    ) {
                        Text(
                            text = item.module.description,
                            style = MaterialTheme.typography.bodySmall,
                            color = colorScheme.onSurfaceVariant,
                            textDecoration = strikeThrough,
                            overflow = if (expanded) TextOverflow.Clip else TextOverflow.Ellipsis,
                            maxLines = if (expanded) Int.MAX_VALUE else 4,
                        )
                    }
                }

                if (item.showNotice) {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = textHolder(item.noticeText),
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Medium,
                        color = colorScheme.primary,
                    )
                }
            }

            HorizontalDivider(
                modifier = Modifier.padding(top = 12.dp, bottom = 8.dp),
                thickness = Dp.Hairline,
                color = colorScheme.outline.copy(alpha = 0.5f),
            )

            Row(verticalAlignment = Alignment.CenterVertically) {
                AnimatedVisibility(
                    visible = item.isEnabled && !item.isRemoved && item.showAction,
                    enter = fadeIn(),
                    exit = fadeOut()
                ) {
                    FilledTonalButton(
                        modifier = buttonMin.padding(end = 8.dp),
                        contentPadding = buttonPadding,
                        onClick = dropUnlessResumed {
                            viewModel.runAction(item.module.base.name, item.module.name)
                        },
                    ) {
                        Icon(
                            modifier = Modifier.size(18.dp),
                            imageVector = Icons.Default.PlayArrow,
                            contentDescription = null
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = stringResource(CoreR.string.module_action),
                            style = MaterialTheme.typography.labelMedium,
                        )
                    }
                }

                AnimatedVisibility(
                    visible = item.showUpdate && item.updateReady,
                    enter = fadeIn(),
                    exit = fadeOut()
                ) {
                    FilledTonalButton(
                        modifier = buttonMin.padding(end = 8.dp),
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = colorScheme.tertiaryContainer,
                            contentColor = colorScheme.onTertiaryContainer
                        ),
                        contentPadding = buttonPadding,
                        onClick = { onUpdateClick(item.module.updateInfo) },
                    ) {
                        Icon(
                            modifier = Modifier.size(18.dp),
                            imageVector = Icons.Default.CloudUpload,
                            contentDescription = null,
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = stringResource(CoreR.string.update),
                            style = MaterialTheme.typography.labelMedium,
                        )
                    }
                }

                Spacer(Modifier.weight(1f))

                FilledTonalButton(
                    modifier = buttonMin,
                    colors = if (item.isRemoved) {
                        ButtonDefaults.filledTonalButtonColors()
                    } else {
                        ButtonDefaults.filledTonalButtonColors(
                            containerColor = colorScheme.errorContainer,
                            contentColor = colorScheme.onErrorContainer
                        )
                    },
                    contentPadding = buttonPadding,
                    onClick = { viewModel.toggleRemove(item) },
                    enabled = !item.isUpdated
                ) {
                    Icon(
                        modifier = Modifier.size(18.dp),
                        imageVector = if (item.isRemoved) Icons.AutoMirrored.Filled.Undo else Icons.Default.Delete,
                        contentDescription = null
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = stringResource(
                            if (item.isRemoved) CoreR.string.module_state_restore
                            else CoreR.string.module_state_remove
                        ),
                        style = MaterialTheme.typography.labelMedium,
                    )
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
