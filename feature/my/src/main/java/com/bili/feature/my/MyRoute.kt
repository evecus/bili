package com.bili.feature.my

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items as gridItems
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForwardIos
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material.icons.rounded.WatchLater
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import coil.compose.AsyncImage
import com.bili.core.designsystem.ErrorPanel
import com.bili.core.designsystem.LoadingPanel
import com.bili.core.designsystem.VideoCardItem
import com.bili.core.model.FavFolder
import com.bili.core.model.PageResult
import com.bili.core.model.VideoCard
import kotlinx.coroutines.launch

private enum class ListKind {
    HISTORY, TOVIEW, FAVORITES, FAV_DETAIL
}

/** 对齐 PiliNara MinePage：搜索/设置头部 + 头像/等级/硬币/经验进度条 + 动态关注粉丝 + 功能宫格 + 收藏/历史/稍后横向预览。 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MyRoute(
    onLogin: () -> Unit,
    onNavigate: (String) -> Unit,
    onOpenVideo: (String) -> Unit,
    viewModel: MyViewModel = hiltViewModel(),
) {
    val account by viewModel.account.collectAsState()
    val settings by viewModel.settings.collectAsState()
    val userStat by viewModel.userStat.collectAsState()

    LaunchedEffect(Unit) { viewModel.refreshAccount() }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {},
                actions = {
                    IconButton(onClick = { onNavigate("search") }) {
                        Icon(Icons.Rounded.Search, contentDescription = "搜索")
                    }
                    val themeIcon: ImageVector =
                        when (settings.darkMode) {
                            1 -> Icons.Rounded.LightMode
                            2 -> Icons.Rounded.DarkMode
                            else -> Icons.Rounded.Settings
                        }
                    IconButton(
                        onClick = {
                            val next = when (settings.darkMode) { 1 -> 2; 2 -> 0; else -> 1 }
                            viewModel.setDarkMode(next)
                        },
                    ) { Icon(themeIcon, contentDescription = "切换主题") }
                    IconButton(onClick = { onNavigate("settings") }) {
                        Icon(Icons.Rounded.Settings, contentDescription = "设置")
                    }
                    Spacer(Modifier.width(8.dp))
                },
            )
        },
    ) { padding ->
        Column(
            Modifier
                .padding(padding)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 12.dp),
        ) {
            Spacer(Modifier.height(10.dp))
            // PiliNara _buildUserInfo：55dp 圆头像 + 昵称/Lv + 硬币/经验 + 等级进度条
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth().clickable { if (!account.isLogin) onLogin() },
            ) {
                Spacer(Modifier.width(8.dp))
                if (account.face.isNotBlank()) {
                    AsyncImage(
                        model = account.face,
                        contentDescription = account.name,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.size(55.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surfaceVariant),
                    )
                } else {
                    Box(
                        Modifier.size(55.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surfaceVariant),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(Icons.Rounded.AccountCircle, contentDescription = null, modifier = Modifier.size(42.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                Spacer(Modifier.width(16.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = if (account.isLogin) account.name else "点击登录",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color =
                                if (account.isVip) androidx.compose.ui.graphics.Color(0xFFFB7299)
                                else MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (account.level > 0) {
                            Box(
                                Modifier
                                    .background(MaterialTheme.colorScheme.primaryContainer, RoundedCornerShape(3.dp))
                                    .padding(horizontal = 4.dp, vertical = 1.dp),
                            ) {
                                Text("Lv${account.level}", fontSize = 10.sp, color = MaterialTheme.colorScheme.onPrimaryContainer)
                            }
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(0.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            "硬币 ${if (account.isLogin) "%.1f".format(account.coinBalance) else "-"}      经验 ${if (account.isLogin) account.currentExp else "-"}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.outline,
                        )
                        Text(
                            if (account.isLogin && account.nextExp > 0) "/${account.nextExp}" else "",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.outline,
                        )
                    }
                    Spacer(Modifier.height(4.dp))
                    LinearProgressIndicator(
                        progress = { account.expProgress },
                        modifier = Modifier.fillMaxWidth(0.75f).height(3.dp).clip(RoundedCornerShape(2.dp)),
                        trackColor = MaterialTheme.colorScheme.outlineVariant,
                    )
                }
                Spacer(Modifier.width(8.dp))
            }
            Spacer(Modifier.height(12.dp))
            // PiliNara _buildUserInfo 尾部：动态 / 关注 / 粉丝 计数行
            Row(
                horizontalArrangement = Arrangement.SpaceEvenly,
                modifier = Modifier.fillMaxWidth(),
            ) {
                StatButton(userStat.dynamicCount, "动态")
                StatButton(userStat.following, "关注")
                StatButton(userStat.follower, "粉丝")
            }
            Spacer(Modifier.height(12.dp))
            // PiliNara _buildActions：功能宫格 1:1（weight 均分防溢出；离线缓存/扫一扫无需登录）
            data class GridAction(val icon: ImageVector, val title: String, val requireLogin: Boolean, val action: () -> Unit)
            val actions =
                listOf(
                    GridAction(Icons.Rounded.Download, "离线缓存", false) { onNavigate("downloads") },
                    GridAction(Icons.Rounded.History, "观看记录", true) { onNavigate("history") },
                    GridAction(Icons.Rounded.WatchLater, "稍后再看", true) { onNavigate("toview") },
                    GridAction(Icons.Rounded.VideoLibrary, "我的收藏", true) { onNavigate("favorites") },
                    GridAction(Icons.Rounded.QrCodeScanner, "扫一扫授权", false) { onNavigate("qr_scan") },
                )
            Row(horizontalArrangement = Arrangement.SpaceEvenly, modifier = Modifier.fillMaxWidth()) {
                actions.forEach { a ->
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier =
                            Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable {
                                    if (a.requireLogin && !account.isLogin) onLogin() else a.action()
                                }
                                .padding(vertical = 6.dp),
                    ) {
                        Icon(a.icon, contentDescription = a.title, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(24.dp))
                        Spacer(Modifier.height(6.dp))
                        Text(a.title, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            if (account.isLogin) {
                MineTabSections(viewModel, onNavigate, onOpenVideo)
            } else {
                Spacer(Modifier.height(16.dp))
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                TextButton(onClick = onLogin, modifier = Modifier.fillMaxWidth()) { Text("扫码登录以查看收藏与历史") }
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

/** 动态/关注/粉丝 三连计数（PiliNara _btn：数字上、名称下）。 */
@Composable
private fun StatButton(count: Long, name: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.width(80.dp)) {
        Text(count.toString(), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(2.dp))
        Text(name, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.outline)
    }
}

/** PiliNara mineTabs：收藏 / 历史 / 稍后再看 横向滚动预览区（高 180，含"标题 N >"头 + 刷新）。 */
@Composable
private fun MineTabSections(
    viewModel: MyViewModel,
    onNavigate: (String) -> Unit,
    onOpenVideo: (String) -> Unit,
) {
    val mid = viewModel.account.value.mid
    var folders by remember { mutableStateOf<List<FavFolder>>(emptyList()) }
    var history by remember { mutableStateOf<List<VideoCard>>(emptyList()) }
    var toview by remember { mutableStateOf<List<VideoCard>>(emptyList()) }
    var refreshKey by remember { mutableIntStateOf(0) }

    LaunchedEffect(refreshKey, mid) {
        if (mid == 0L) return@LaunchedEffect
        runCatching { viewModel.favFolders(mid) }.onSuccess { folders = it }
        runCatching { viewModel.history(1).items.take(10) }.onSuccess { history = it }
        runCatching { viewModel.toview().take(10) }.onSuccess { toview = it }
    }

    Spacer(Modifier.height(12.dp))
    if (folders.isNotEmpty()) {
        TabSectionHeader("我的收藏", folders.size, onNavigate = { onNavigate("favorites") }, onRefresh = { refreshKey++ })
        LazyRow(
            contentPadding = PaddingValues(horizontal = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            items(folders, key = { it.id }) { folder ->
                FavFolderCard(folder) { onNavigate("favorites/${folder.id}") }
            }
        }
    }
    if (history.isNotEmpty()) {
        Spacer(Modifier.height(12.dp))
        TabSectionHeader("观看记录", onNavigate = { onNavigate("history") }, onRefresh = { refreshKey++ })
        HorizontalCardRow(history, onOpenVideo)
    }
    if (toview.isNotEmpty()) {
        Spacer(Modifier.height(12.dp))
        TabSectionHeader("稍后再看", onNavigate = { onNavigate("toview") }, onRefresh = { refreshKey++ })
        HorizontalCardRow(toview, onOpenVideo)
    }
}

@Composable
private fun TabSectionHeader(
    title: String,
    count: Int? = null,
    onNavigate: () -> Unit,
    onRefresh: () -> Unit,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth().clickable(onClick = onNavigate).padding(vertical = 4.dp),
    ) {
        Spacer(Modifier.width(4.dp))
        Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        if (count != null) {
            Spacer(Modifier.width(6.dp))
            Text(count.toString(), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.secondary)
        }
        Spacer(Modifier.width(4.dp))
        Icon(
            Icons.AutoMirrored.Rounded.ArrowForwardIos,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.secondary,
            modifier = Modifier.size(14.dp),
        )
        Spacer(Modifier.weight(1f))
        IconButton(onClick = onRefresh, modifier = Modifier.size(32.dp)) {
            Icon(Icons.Rounded.Refresh, contentDescription = "刷新", modifier = Modifier.size(18.dp))
        }
    }
}

/** 收藏夹横向卡片（PiliNara FavFolderItem）。 */
@Composable
private fun FavFolderCard(
    folder: FavFolder,
    onClick: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Column(
        Modifier
            .width(160.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(colors.surfaceContainerLowest)
            .clickable(onClick = onClick),
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 10f)
                .background(colors.surfaceVariant),
        ) {
            if (folder.cover.isNotBlank()) {
                AsyncImage(
                    model = folder.cover,
                    contentDescription = folder.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
        Column(Modifier.padding(8.dp)) {
            Text(folder.title, style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text("${folder.count} 个视频", style = MaterialTheme.typography.labelSmall, color = colors.outline)
        }
    }
}

/** 视频/稍后横向卡片行（PiliNara MineHistoryItem / MineLaterItem）。 */
@Composable
private fun HorizontalCardRow(
    cards: List<VideoCard>,
    onOpenVideo: (String) -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    LazyRow(
        contentPadding = PaddingValues(horizontal = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        items(cards, key = { it.bvid + "_" + it.title }) { card ->
            Column(
                Modifier
                    .width(160.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(colors.surfaceContainerLowest)
                    .clickable { onOpenVideo(card.bvid) },
            ) {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .aspectRatio(16f / 10f)
                        .background(colors.surfaceVariant),
                ) {
                    if (card.pic.isNotBlank()) {
                        AsyncImage(
                            model = card.pic,
                            contentDescription = card.title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                }
                Column(Modifier.padding(8.dp)) {
                    Text(card.title, style = MaterialTheme.typography.labelMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Text(card.ownerName, style = MaterialTheme.typography.labelSmall, color = colors.outline, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HistoryRoute(
    onOpenVideo: (String) -> Unit,
    onBack: () -> Unit,
    viewModel: MyViewModel = hiltViewModel(),
) = VideoListContent(ListKind.HISTORY, null, "观看历史", onOpenVideo, onBack, viewModel)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ToviewRoute(
    onOpenVideo: (String) -> Unit,
    onBack: () -> Unit,
    viewModel: MyViewModel = hiltViewModel(),
) = VideoListContent(ListKind.TOVIEW, null, "稍后再看", onOpenVideo, onBack, viewModel)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FavoritesRoute(
    folderId: Long?,
    onOpenVideo: (String) -> Unit,
    onFolder: (Long) -> Unit,
    onBack: () -> Unit,
    viewModel: MyViewModel = hiltViewModel(),
) {
    if (folderId == null) {
        var folders by remember { mutableStateOf<List<FavFolder>>(emptyList()) }
        var loading by remember { mutableStateOf(true) }
        var error by remember { mutableStateOf<String?>(null) }
        LaunchedEffect(Unit) {
            val mid = viewModel.account.value.mid
            runCatching { if (mid != 0L) viewModel.favFolders(mid) else emptyList() }
                .onSuccess { folders = it }
                .onFailure { error = it.message ?: "加载收藏夹失败" }
            loading = false
        }
        Scaffold(
            topBar = {
                TopAppBar(
                    title = { Text("我的收藏") },
                    navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "返回") } },
                )
            },
        ) { padding ->
            Column(Modifier.padding(padding).fillMaxSize()) {
                when {
                    loading -> LoadingPanel()
                    error != null -> ErrorPanel(error!!, onRetry = { error = null; loading = true })
                    folders.isEmpty() -> Text("暂无收藏夹", modifier = Modifier.padding(16.dp))
                    else -> folders.forEach { folder ->
                        ListItem(
                            headlineContent = { Text(folder.title) },
                            supportingContent = { Text("${folder.count} 个视频") },
                            trailingContent = { Icon(Icons.Rounded.ChevronRight, contentDescription = null) },
                            modifier = Modifier.fillMaxWidth().clickable { onFolder(folder.id) },
                        )
                    }
                }
            }
        }
    } else {
        VideoListContent(ListKind.FAV_DETAIL, folderId, "收藏夹", onOpenVideo, onBack, viewModel)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun VideoListContent(
    kind: ListKind,
    folderId: Long?,
    title: String,
    onOpenVideo: (String) -> Unit,
    onBack: () -> Unit,
    viewModel: MyViewModel,
) {
    var items by remember { mutableStateOf<List<VideoCard>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var page by remember { mutableIntStateOf(1) }
    var hasMore by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    suspend fun fetch(p: Int): PageResult<VideoCard> =
        when (kind) {
            ListKind.HISTORY -> viewModel.history(p)
            ListKind.TOVIEW -> viewModel.toview().let { PageResult(it, false, 1) }
            ListKind.FAV_DETAIL -> viewModel.favResources(folderId ?: 0L, p)
            ListKind.FAVORITES -> PageResult(emptyList(), false, 1)
        }

    LaunchedEffect(kind, folderId) {
        loading = true
        runCatching { fetch(1) }
            .onSuccess { items = it.items; hasMore = it.hasMore; page = it.nextPage }
            .onFailure { error = it.message ?: "加载失败" }
        loading = false
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(title) },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "返回") } },
            )
        },
    ) { padding ->
        Column(Modifier.padding(padding).fillMaxSize()) {
            when {
                loading && items.isEmpty() -> LoadingPanel()
                error != null && items.isEmpty() -> ErrorPanel(error!!, onRetry = {
                    error = null
                    loading = true
                })
                items.isEmpty() -> Text("暂无内容", modifier = Modifier.padding(16.dp))
                else -> {
                    LazyVerticalGrid(
                        columns = GridCells.Adaptive(minSize = 210.dp),
                        contentPadding = PaddingValues(12.dp, 8.dp, 12.dp, 16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.weight(1f),
                    ) {
                        gridItems(items, key = { it.bvid + "_" + it.title }) { card ->
                            VideoCardItem(card, onClick = { onOpenVideo(card.bvid) })
                        }
                    }
                    Row {
                        if (hasMore) {
                            TextButton(onClick = {
                                loading = true
                                scope.launch {
                                    runCatching { fetch(page) }
                                        .onSuccess { items = items + it.items; hasMore = it.hasMore; page = it.nextPage }
                                        .onFailure { error = it.message }
                                    loading = false
                                }
                            }, modifier = Modifier.fillMaxWidth()) {
                                Text(if (loading) "加载中..." else "加载更多")
                            }
                        }
                    }
                }
            }
        }
    }
}
