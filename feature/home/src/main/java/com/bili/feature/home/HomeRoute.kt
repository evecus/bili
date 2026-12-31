package com.bili.feature.home

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.MailOutline
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.runtime.Composable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.paging.LoadState
import androidx.paging.compose.LazyPagingItems
import androidx.paging.compose.collectAsLazyPagingItems
import coil.compose.AsyncImage
import com.bili.core.designsystem.BiliSearchBar
import com.bili.core.designsystem.ErrorPanel
import com.bili.core.designsystem.LoadingPanel
import com.bili.core.designsystem.VideoCardItem
import com.bili.core.model.VideoCard
import com.bili.feature.live.LiveListPanel

private val tabs = listOf("直播", "推荐", "热门")
/** 官方首页浅灰页面背景，白卡片浮在上面。 */
private val PageBackground = Color(0xFFF1F2F3)
private val CardSpacing = 8.dp
private val Margin = 12.dp
private val MaxCardWidth = 240.dp

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeRoute(
    widthClass: WindowWidthSizeClass,
    showTopBar: Boolean,
    onOpenVideo: (String) -> Unit,
    onOpenLive: (Long) -> Unit,
    onSearch: () -> Unit,
    onMy: () -> Unit,
    viewModel: HomeViewModel = hiltViewModel(),
) {
    val tab by viewModel.tab.collectAsState()
    val defaultSearch by viewModel.defaultSearch.collectAsState()
    val account by viewModel.account.collectAsState()
    val unread by viewModel.unread.collectAsState()
    val recommendItems = viewModel.recommend.collectAsLazyPagingItems()
    val popularItems = viewModel.popular.collectAsLazyPagingItems()

    Scaffold(containerColor = PageBackground) {
        Column(Modifier.fillMaxSize()) {
            if (showTopBar) {
                // 官方首页顶栏：用户头像 + 搜索胶囊 + 消息（未读角标）
                Row(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .background(MaterialTheme.colorScheme.surface)
                            .padding(horizontal = 16.dp, vertical = 10.dp)
                            .height(44.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (account.face.isNotBlank()) {
                        AsyncImage(
                            model = account.face,
                            contentDescription = "我的",
                            contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                            modifier =
                                Modifier
                                    .size(44.dp)
                                    .clip(androidx.compose.foundation.shape.CircleShape)
                                    .background(MaterialTheme.colorScheme.surfaceVariant)
                                    .clickable(onClick = onMy),
                        )
                    } else {
                        IconButton(onClick = onMy, modifier = Modifier.size(44.dp)) {
                            Icon(Icons.Rounded.AccountCircle, contentDescription = "我的", modifier = Modifier.size(40.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    Spacer(Modifier.width(14.dp))
                    BiliSearchBar(hint = defaultSearch, onClick = onSearch, modifier = Modifier.weight(1f))
                    Spacer(Modifier.width(10.dp))
                    // 消息入口（官方带未读红点角标）
                    Box {
                        IconButton(onClick = onMy, modifier = Modifier.size(40.dp)) {
                            Icon(Icons.Rounded.MailOutline, contentDescription = "消息", modifier = Modifier.size(26.dp))
                        }
                        if (unread > 0) {
                            Text(
                                text = if (unread > 99) "99+" else unread.toString(),
                                color = Color.White,
                                fontSize = 9.sp,
                                modifier =
                                    Modifier
                                        .align(Alignment.TopEnd)
                                        .background(Color(0xFFFB5A62), RoundedCornerShape(8.dp))
                                        .padding(horizontal = 4.dp, vertical = 1.dp),
                            )
                        }
                    }
                }
            }
            HomeTabBar(tab, viewModel::selectTab)
            when (tab) {
                0 -> LiveListPanel(onOpenRoom = onOpenLive)
                1 -> VideoGrid(pagingItems = recommendItems, onOpenVideo = onOpenVideo, onAddToView = viewModel::addToView)
                else -> VideoGrid(pagingItems = popularItems, onOpenVideo = onOpenVideo, onAddToView = viewModel::addToView)
            }
        }
    }
}

/** PiliNara：maxCrossAxisExtent=240，间距 8，最小 2 列。 */
private fun columnsFor(width: androidx.compose.ui.unit.Dp): Int =
    (width / (MaxCardWidth + CardSpacing)).toInt().coerceAtLeast(2)

@Composable
private fun VideoGrid(
    pagingItems: LazyPagingItems<VideoCard>,
    onOpenVideo: (String) -> Unit,
    onAddToView: (String) -> Unit,
) {
    when (val refresh = pagingItems.loadState.refresh) {
        is LoadState.Loading -> LoadingPanel()
        is LoadState.Error ->
            ErrorPanel(message = refresh.error.message ?: "加载失败", onRetry = pagingItems::refresh)
        else ->
            BoxWithConstraints(Modifier.fillMaxSize()) {
                val columns = columnsFor(maxWidth)
                LazyVerticalGrid(
                    columns = GridCells.Fixed(columns),
                    contentPadding = PaddingValues(Margin, CardSpacing, Margin, 100.dp),
                    verticalArrangement = Arrangement.spacedBy(CardSpacing),
                    horizontalArrangement = Arrangement.spacedBy(CardSpacing),
                    modifier = Modifier.fillMaxSize(),
                ) {
                    items(count = pagingItems.itemCount, key = { index -> pagingItems[index]?.bvid ?: index }) { index ->
                        val card = pagingItems[index]
                        if (card != null) VideoGridCell(card, onOpenVideo, onAddToView)
                    }
                    if (pagingItems.loadState.append is LoadState.Loading) {
                        item(span = { GridItemSpan(columns) }) { LoadingPanel() }
                    }
                    if (pagingItems.loadState.append is LoadState.Error) {
                        val error = pagingItems.loadState.append as LoadState.Error
                        item(span = { GridItemSpan(columns) }) {
                            ErrorPanel(error.error.message ?: "加载更多失败", onRetry = pagingItems::retry)
                        }
                    }
                }
                if (pagingItems.itemCount == 0) {
                    Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                        Text("暂无内容", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
    }
}

@Composable
private fun VideoGridCell(
    card: VideoCard,
    onOpenVideo: (String) -> Unit,
    onAddToView: (String) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        VideoCardItem(
            card = card,
            onClick = { onOpenVideo(card.bvid) },
            onMore = { expanded = true },
        )
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            DropdownMenuItem(
                text = { Text("稍后再看") },
                onClick = { onAddToView(card.bvid); expanded = false },
            )
        }
    }
}

/** 官方样式 Tab 行：等宽三栏 + 选中粉色加粗 + 短下划线 + 右侧 ≡。 */
@Composable
private fun HomeTabBar(
    tab: Int,
    onSelect: (Int) -> Unit,
) {
    val primary = Color(0xFFFB7299)
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surface)
                .padding(start = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        tabs.forEachIndexed { index, title ->
            val selected = tab == index
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.weight(1f).clickable { onSelect(index) },
            ) {
                Box(Modifier.height(46.dp), contentAlignment = Alignment.Center) {
                    Text(
                        title,
                        fontSize = 17.sp,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                        color = if (selected) primary else Color(0xFF212121),
                    )
                }
                Box(
                    Modifier
                        .padding(bottom = 4.dp)
                        .size(width = 32.dp, height = 3.dp)
                        .background(if (selected) primary else Color.Transparent, RoundedCornerShape(1.5.dp)),
                )
            }
        }
        IconButton(onClick = { }) {
            Icon(Icons.Rounded.Menu, contentDescription = null, tint = Color(0xFF212121), modifier = Modifier.size(24.dp))
        }
    }
}
