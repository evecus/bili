package com.bili.feature.member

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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.Mail
import androidx.compose.material.icons.rounded.PlayCircleOutline
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import com.bili.core.designsystem.BiliFormat
import com.bili.core.designsystem.ErrorPanel
import com.bili.core.designsystem.LoadingPanel
import com.bili.core.model.MemberArc
import com.bili.feature.dynamics.DynamicCard

/** UP 主主页，对齐 PiliNara MemberPage：横幅 + 头像/粉丝关注获赞 + 关注按钮 + 认证/简介 + 主页/动态/投稿。 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MemberRoute(
    mid: Long,
    onOpenVideo: (String) -> Unit,
    onOpenMember: (Long) -> Unit,
    onBack: () -> Unit,
    onLogin: () -> Unit,
    viewModel: MemberViewModel = hiltViewModel(),
) {
    LaunchedEffect(mid) { viewModel.load(mid) }

    val info by viewModel.info.collectAsState()
    val stats by viewModel.stats.collectAsState()
    val loading by viewModel.loading.collectAsState()
    val error by viewModel.error.collectAsState()
    val tab by viewModel.tab.collectAsState()
    val arcs by viewModel.arcs.collectAsState()
    val arcOrder by viewModel.arcOrder.collectAsState()
    val arcLoading by viewModel.arcLoading.collectAsState()
    val arcHasMore by viewModel.arcHasMore.collectAsState()
    val dyns by viewModel.dyns.collectAsState()
    val dynLoading by viewModel.dynLoading.collectAsState()
    val dynHasMore by viewModel.dynHasMore.collectAsState()

    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        HeaderSection(
            info = info,
            stats = stats,
            loading = loading,
            error = error,
            tab = tab,
            onTab = viewModel::setTab,
            onFollow = viewModel::toggleFollow,
            onBack = onBack,
            onRetry = { viewModel.load(mid) },
        )
        when {
            loading && info == null -> {}
            error != null && info == null -> {}
            info != null -> {
                when (tab) {
                    MemberTab.HOME -> HomePanel(info!!)
                    MemberTab.DYNAMICS ->
                        DynList(
                            items = dyns,
                            loading = dynLoading,
                            hasMore = dynHasMore,
                            onOpenVideo = onOpenVideo,
                            onOpenMember = onOpenMember,
                            onLoadMore = viewModel::loadMoreDynamics,
                        )
                    MemberTab.ARCHIVE ->
                        ArchiveList(
                            arcs = arcs,
                            order = arcOrder,
                            loading = arcLoading,
                            hasMore = arcHasMore,
                            onOrder = viewModel::setArcOrder,
                            onOpenVideo = onOpenVideo,
                            onLoadMore = { viewModel.loadArcs(reset = false) },
                        )
                }
            }
        }
    }
}

/** 横幅 + 头像/统计 + 关注按钮 + 昵称/认证/简介 + 主页/动态/投稿 Tab。 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun HeaderSection(
    info: com.bili.core.model.MemberInfo?,
    stats: com.bili.core.model.MemberStats,
    loading: Boolean,
    error: String?,
    tab: MemberTab,
    onTab: (MemberTab) -> Unit,
    onFollow: () -> Unit,
    onBack: () -> Unit,
    onRetry: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Box(Modifier.fillMaxWidth().height(150.dp)) {
        if (info?.topPhoto?.isNotBlank() == true) {
            AsyncImage(
                model = info.topPhoto,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            Box(Modifier.fillMaxSize().background(colors.surfaceVariant))
        }
        Row(Modifier.fillMaxWidth().padding(4.dp), horizontalArrangement = Arrangement.SpaceBetween) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "返回", tint = Color.White)
            }
            IconButton(onClick = {}) {
                Icon(Icons.Rounded.Search, contentDescription = "搜索", tint = Color.White)
            }
        }
    }
    if (loading && info == null) {
        LoadingPanel()
        return
    }
    if (error != null && info == null) {
        ErrorPanel(error, onRetry = onRetry)
        return
    }
    val m = info ?: return
    Column(Modifier.padding(horizontal = 16.dp)) {
        // 头像（压横幅 40dp）+ 粉丝/关注/获赞
        Row(verticalAlignment = Alignment.Bottom) {
            Box(
                Modifier
                    .offset(y = (-24).dp)
                    .size(88.dp)
                    .clip(CircleShape)
                    .background(colors.surfaceVariant),
                contentAlignment = Alignment.Center,
            ) {
                if (m.face.isNotBlank()) {
                    AsyncImage(
                        model = m.face,
                        contentDescription = m.name,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize().clip(CircleShape),
                    )
                } else {
                    Icon(Icons.Rounded.AccountCircle, contentDescription = null, modifier = Modifier.size(56.dp), tint = colors.onSurfaceVariant)
                }
            }
            Spacer(Modifier.width(12.dp))
            StatCell(BiliFormat.count(stats.follower), "粉丝", Modifier.weight(1f))
            VerticalDivider()
            StatCell(BiliFormat.count(stats.following), "关注", Modifier.weight(1f))
            VerticalDivider()
            StatCell(BiliFormat.count(stats.likeNum), "获赞", Modifier.weight(1f))
        }
        Spacer(Modifier.height(8.dp))
        // 私信 + 关注按钮
        Row(verticalAlignment = Alignment.CenterVertically) {
            Spacer(Modifier.width(8.dp))
            OutlinedButton(
                onClick = {},
                modifier = Modifier.size(44.dp),
                shape = CircleShape,
                contentPadding = PaddingValues(0.dp),
            ) {
                Icon(Icons.Rounded.Mail, contentDescription = "私信", modifier = Modifier.size(20.dp))
            }
            Spacer(Modifier.width(14.dp))
            Button(
                onClick = onFollow,
                modifier = Modifier.weight(1f).height(44.dp),
                shape = RoundedCornerShape(22.dp),
                colors =
                    if (m.isFollowed) {
                        ButtonDefaults.buttonColors(containerColor = colors.surfaceVariant, contentColor = colors.onSurfaceVariant)
                    } else {
                        ButtonDefaults.buttonColors()
                    },
            ) {
                if (m.isFollowed) {
                    Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                }
                Text(if (m.isFollowed) "已关注" else "关注")
            }
        }
        Spacer(Modifier.height(14.dp))
        // 昵称 + Lv + 大会员
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(m.name, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = if (m.isVip) Color(0xFFFB7299) else colors.onSurface)
            if (m.level > 0) {
                Text("Lv${m.level}", fontSize = 11.sp, color = colors.primary, modifier = Modifier.background(colors.primary.copy(alpha = 0.12f), RoundedCornerShape(3.dp)).padding(horizontal = 4.dp, vertical = 1.dp))
            }
            if (m.vipLabel.isNotBlank()) {
                Text(m.vipLabel, fontSize = 11.sp, color = Color.White, modifier = Modifier.background(Color(0xFFFB7299), RoundedCornerShape(10.dp)).padding(horizontal = 8.dp, vertical = 2.dp))
            }
        }
        // 认证 / 简介 / UID
        if (m.officialTitle.isNotBlank()) {
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Bolt, contentDescription = null, tint = Color(0xFFF7BA2E), modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text(m.officialTitle, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
            }
        }
        if (m.sign.isNotBlank()) {
            Spacer(Modifier.height(6.dp))
            Text(m.sign, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
        }
        Spacer(Modifier.height(6.dp))
        Text("UID: ${m.mid}", style = MaterialTheme.typography.bodySmall, color = colors.outline)
        Spacer(Modifier.height(10.dp))
        // 主页 / 动态 / 投稿
        TabRow(
            selectedTabIndex = tab.ordinal,
            containerColor = Color.Transparent,
            divider = {},
        ) {
            MemberTab.entries.forEach { t ->
                Tab(
                    selected = tab == t,
                    onClick = { onTab(t) },
                    text = { Text(t.label, fontSize = 14.sp) },
                    unselectedContentColor = colors.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun VerticalDivider() {
    Box(Modifier.width(1.dp).height(28.dp).background(MaterialTheme.colorScheme.outlineVariant))
}

@Composable
private fun StatCell(value: String, label: String, modifier: Modifier = Modifier) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.outline)
    }
}

/** 主页 Tab：简介与数据汇总。 */
@Composable
private fun HomePanel(info: com.bili.core.model.MemberInfo) {
    Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("简介", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        Text(info.sign.ifBlank { "TA还没有填写简介" }, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        HorizontalDivider()
        Text("UID: ${info.mid}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.outline)
        Text("等级: Lv${info.level}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.outline)
    }
}

/** 动态 Tab：复用 DynamicCard，滚动到底加载更多。 */
@Composable
private fun DynList(
    items: List<com.bili.core.model.DynamicItem>,
    loading: Boolean,
    hasMore: Boolean,
    onOpenVideo: (String) -> Unit,
    onOpenMember: (Long) -> Unit,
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
    LaunchedEffect(nearEnd, hasMore, loading) { if (nearEnd && hasMore && !loading) onLoadMore() }
    Box(Modifier.fillMaxSize()) {
        when {
            loading && items.isEmpty() -> LoadingPanel()
            items.isEmpty() -> Text("暂无动态", modifier = Modifier.padding(16.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
            else ->
                LazyColumn(
                    state = listState,
                    contentPadding = PaddingValues(12.dp, 8.dp, 12.dp, 24.dp),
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

/** 投稿 Tab：排序 chips（最新发布/最多播放）+ 视频列表。 */
@Composable
private fun ArchiveList(
    arcs: List<MemberArc>,
    order: String,
    loading: Boolean,
    hasMore: Boolean,
    onOrder: (String) -> Unit,
    onOpenVideo: (String) -> Unit,
    onLoadMore: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val listState = rememberLazyListState()
    val nearEnd by remember {
        derivedStateOf {
            val info = listState.layoutInfo
            val last = info.visibleItemsInfo.lastOrNull()?.index ?: 0
            info.totalItemsCount > 0 && last >= info.totalItemsCount - 4
        }
    }
    LaunchedEffect(nearEnd, hasMore, loading) { if (nearEnd && hasMore && !loading) onLoadMore() }
    Column(Modifier.fillMaxSize()) {
        // 排序行（对齐截图"播放全部 / 最新发布"位置）
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
        ) {
            OrderChip("最新发布", order == "pubdate") { onOrder("pubdate") }
            Spacer(Modifier.width(8.dp))
            OrderChip("最多播放", order == "play") { onOrder("play") }
            Spacer(Modifier.width(8.dp))
            OrderChip("最多弹幕", order == "stow") { onOrder("stow") }
        }
        when {
            loading && arcs.isEmpty() -> LoadingPanel()
            arcs.isEmpty() -> Text("暂无投稿", modifier = Modifier.padding(16.dp), color = colors.onSurfaceVariant)
            else ->
                LazyColumn(state = listState, contentPadding = PaddingValues(16.dp, 0.dp, 16.dp, 24.dp)) {
                    items(arcs, key = { it.bvid }) { arc ->
                        ArcRow(arc, onOpenVideo)
                        HorizontalDivider(color = colors.outlineVariant)
                    }
                    if (loading) item { LoadingPanel() }
                }
        }
    }
}

@Composable
private fun OrderChip(label: String, selected: Boolean, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Text(
        label,
        fontSize = 13.sp,
        color = if (selected) colors.onPrimaryContainer else colors.onSurfaceVariant,
        modifier =
            Modifier
                .clip(RoundedCornerShape(16.dp))
                .background(if (selected) colors.primaryContainer else colors.surfaceVariant)
                .clickable(onClick = onClick)
                .padding(horizontal = 12.dp, vertical = 5.dp),
    )
}

/** 投稿行（对齐截图：左封面时长 + 右标题/日期/播放/弹幕）。 */
@Composable
private fun ArcRow(
    arc: MemberArc,
    onOpenVideo: (String) -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth().clickable { onOpenVideo(arc.bvid) }.padding(vertical = 10.dp),
    ) {
        Box(
            Modifier
                .width(140.dp)
                .aspectRatio(16f / 10f)
                .clip(RoundedCornerShape(8.dp))
                .background(colors.surfaceVariant),
        ) {
            if (arc.pic.isNotBlank()) {
                AsyncImage(model = arc.pic, contentDescription = arc.title, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
            }
            if (arc.length.isNotBlank()) {
                Text(
                    arc.length,
                    color = Color.White,
                    fontSize = 10.sp,
                    modifier = Modifier.align(Alignment.BottomEnd).padding(4.dp).background(Color(0x99000000), RoundedCornerShape(3.dp)).padding(horizontal = 4.dp, vertical = 1.dp),
                )
            }
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(arc.title, style = MaterialTheme.typography.bodyMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.height(6.dp))
            Text(formatDate(arc.pubdate), style = MaterialTheme.typography.bodySmall, color = colors.outline)
            Spacer(Modifier.height(4.dp))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.PlayCircleOutline, contentDescription = null, modifier = Modifier.size(14.dp), tint = colors.outline)
                    Spacer(Modifier.width(3.dp))
                    Text(BiliFormat.count(arc.play), style = MaterialTheme.typography.labelSmall, color = colors.outline)
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.ChatBubbleOutline, contentDescription = null, modifier = Modifier.size(13.dp), tint = colors.outline)
                    Spacer(Modifier.width(3.dp))
                    Text(BiliFormat.count(arc.danmaku), style = MaterialTheme.typography.labelSmall, color = colors.outline)
                }
            }
        }
    }
}

private fun formatDate(epochSec: Long): String {
    if (epochSec <= 0) return ""
    val cal = java.util.Calendar.getInstance().apply { timeInMillis = epochSec * 1000L }
    val now = java.util.Calendar.getInstance()
    val y = cal.get(java.util.Calendar.YEAR)
    val m = cal.get(java.util.Calendar.MONTH) + 1
    val d = cal.get(java.util.Calendar.DAY_OF_MONTH)
    return if (y == now.get(java.util.Calendar.YEAR)) "${m}月${d}日" else "${y}年${m}月${d}日"
}
