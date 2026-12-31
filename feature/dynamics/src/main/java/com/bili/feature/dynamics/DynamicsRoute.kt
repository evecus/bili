package com.bili.feature.dynamics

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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.AddCircle
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.ThumbUp
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import coil.compose.AsyncImage
import com.bili.core.designsystem.ErrorPanel
import com.bili.core.designsystem.LoadingPanel
import com.bili.core.model.DynUp
import com.bili.core.model.DynamicItem

/** 对齐 PiliNara DynamicsPage：顶部 Tab（全部/投稿/番剧/专栏）+ UP 头像条 + 完整动态卡。 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DynamicsRoute(
    onOpenVideo: (String) -> Unit,
    onOpenMember: (Long) -> Unit = {},
    onLogin: () -> Unit,
    viewModel: DynamicsViewModel = hiltViewModel(),
) {
    val isLogin by viewModel.isLogin.collectAsState()
    val tab by viewModel.tab.collectAsState()
    val ups by viewModel.ups.collectAsState()
    val upMid by viewModel.upMid.collectAsState()
    val items by viewModel.items.collectAsState()
    val loading by viewModel.loading.collectAsState()
    val error by viewModel.error.collectAsState()
    val hasMore by viewModel.hasMore.collectAsState()

    LaunchedEffect(isLogin) { if (isLogin) viewModel.refresh() }

    Scaffold { padding ->
        Column(Modifier.padding(padding).fillMaxSize()) {
            // 顶栏：可滚动 Tab + 刷新（对齐 PiliNara AppBar 内 TabBar）
            androidx.compose.material3.TopAppBar(
                title = {
                    TabRow(
                        selectedTabIndex = tab.ordinal,
                        containerColor = Color.Transparent,
                        contentColor = MaterialTheme.colorScheme.onSurface,
                        divider = {},
                    ) {
                        DynTab.entries.forEach { t ->
                            Tab(
                                selected = tab == t,
                                onClick = { viewModel.setTab(t) },
                                text = { Text(t.label, fontSize = 13.sp) },
                                unselectedContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                },
                actions = {
                    if (isLogin) {
                        IconButton(onClick = viewModel::refresh) {
                            Icon(Icons.Rounded.Refresh, contentDescription = "刷新")
                        }
                    }
                },
            )
            when {
                !isLogin ->
                    Column(
                        Modifier.fillMaxSize().padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Icon(Icons.Rounded.AccountCircle, contentDescription = null, modifier = Modifier.size(56.dp), tint = MaterialTheme.colorScheme.outline)
                        Spacer(Modifier.height(12.dp))
                        Text("登录后查看关注 UP 主的动态", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(Modifier.height(16.dp))
                        Button(onClick = onLogin) { Text("扫码登录") }
                    }
                else -> {
                    // UP 头像条（PiliNara upPanelPart，高度 76）
                    if (ups.isNotEmpty()) UpPanel(ups, upMid, viewModel::setUp)
                    DynamicFeed(
                        items = items,
                        loading = loading,
                        error = error,
                        hasMore = hasMore,
                        onOpenVideo = onOpenVideo,
                        onOpenMember = onOpenMember,
                        onRefresh = viewModel::refresh,
                        onLoadMore = viewModel::loadMore,
                    )
                }
            }
        }
    }
}

/** 关注 UP 横向头像条：首位"全部"，has_update 显示小蓝点，选中加主色描边。 */
@Composable
private fun UpPanel(
    ups: List<DynUp>,
    selectedMid: Long,
    onSelect: (Long) -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    LazyRow(
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        item(key = 0L) {
            UpAvatar(
                face = "",
                name = "全部",
                selected = selectedMid == 0L,
                hasUpdate = ups.any { it.hasUpdate },
                onClick = { onSelect(0L) },
            )
        }
        items(ups, key = { it.mid }) { up ->
            UpAvatar(
                face = up.face,
                name = up.uname,
                selected = selectedMid == up.mid,
                hasUpdate = up.hasUpdate,
                onClick = { onSelect(up.mid) },
            )
        }
    }
    androidx.compose.material3.HorizontalDivider(color = colors.outlineVariant)
}

@Composable
private fun UpAvatar(
    face: String,
    name: String,
    selected: Boolean,
    hasUpdate: Boolean,
    onClick: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.width(48.dp)) {
        Box {
            Box(
                Modifier
                    .size(52.dp)
                    .clip(CircleShape)
                    .background(
                        if (selected) colors.primary.copy(alpha = 0.18f) else Color.Transparent,
                    )
                    .clickable(onClick = onClick)
                    .padding(4.dp),
            ) {
                if (face.isNotBlank()) {
                    AsyncImage(
                        model = face,
                        contentDescription = name,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize().clip(CircleShape).background(colors.surfaceVariant),
                    )
                } else {
                    Icon(Icons.Rounded.AddCircle, contentDescription = name, modifier = Modifier.align(Alignment.Center).size(32.dp), tint = colors.primary)
                }
            }
            if (hasUpdate) {
                Box(
                    Modifier
                        .align(Alignment.TopEnd)
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(colors.primary),
                )
            }
        }
        Spacer(Modifier.height(4.dp))
        Text(
            name,
            fontSize = 10.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            color = if (selected) colors.primary else colors.onSurfaceVariant,
        )
    }
}

/** 动态流：滚动到底自动加载更多。 */
@Composable
private fun DynamicFeed(
    items: List<DynamicItem>,
    loading: Boolean,
    error: String?,
    hasMore: Boolean,
    onOpenVideo: (String) -> Unit,
    onOpenMember: (Long) -> Unit,
    onRefresh: () -> Unit,
    onLoadMore: () -> Unit,
) {
    val listState = rememberLazyListState()
    val nearEnd by remember {
        derivedStateOf {
            val info = listState.layoutInfo
            val last = info.visibleItemsInfo.lastOrNull()?.index ?: 0
            info.totalItemsCount > 0 && last >= info.totalItemsCount - 4
        }
    }
    LaunchedEffect(nearEnd, hasMore, loading) {
        if (nearEnd && hasMore && !loading) onLoadMore()
    }
    Box(Modifier.fillMaxSize()) {
        when {
            loading && items.isEmpty() -> LoadingPanel()
            error != null && items.isEmpty() -> ErrorPanel(error, onRetry = onRefresh)
            items.isEmpty() ->
                Text(
                    "暂无动态",
                    modifier = Modifier.padding(16.dp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            else ->
                LazyColumn(
                    state = listState,
                    contentPadding = PaddingValues(12.dp, 8.dp, 12.dp, 100.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(items, key = { it.id.ifBlank { it.authorName + it.pubTime } }) { item ->
                        DynamicCard(item, onOpenVideo, onOpenMember)
                    }
                    if (loading) item { LoadingPanel() }
                }
        }
    }
}
