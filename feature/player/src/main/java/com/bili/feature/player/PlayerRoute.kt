package com.bili.feature.player

import kotlin.math.roundToInt
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.WindowInsets
import androidx.activity.compose.BackHandler
import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.res.Configuration
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.MonetizationOn
import androidx.compose.material.icons.outlined.ThumbDown
import androidx.compose.material.icons.outlined.ThumbUp
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.FullscreenExit
import androidx.compose.material.icons.rounded.InsertEmoticon
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.MonetizationOn
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.OpenInFull
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PlayCircleOutline
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Sort
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material.icons.rounded.ThumbDown
import androidx.compose.material.icons.rounded.ThumbUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import coil.compose.AsyncImage
import com.bili.core.danmaku.DanmakuCanvasView
import com.bili.core.data.AppSettings
import com.bili.core.designsystem.ErrorPanel
import com.bili.core.designsystem.ImmersiveEffect
import com.bili.core.designsystem.LandscapeEffect
import com.bili.core.designsystem.LoadingPanel
import com.bili.core.designsystem.findActivity
import com.bili.core.model.ChapterSegment
import com.bili.core.model.CommentItem
import com.bili.core.model.MemberStats
import com.bili.core.model.VideoCard
import com.bili.core.model.VideoDetail
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive

// ==================== 官方播放页配色 ====================
private val BiliPink = Color(0xFFFB7299)
private val TextDark = Color(0xFF212121)
private val TextGray = Color(0xFF61666D)
private val TextLightGray = Color(0xFF9499A0)
private val BgGray = Color(0xFFF1F2F3)
private val LvOrange = Color(0xFFFF7F24)
private val ReplyLinkBlue = Color(0xFF5090CC)

private val qualities = listOf(16, 32, 64, 80)
private val speeds = listOf(0.75f, 1f, 1.25f, 1.5f, 2f)
private val commentPlaceholders =
    listOf(
        "宫廷玉液酒，评论走一走",
        "前方高能，请注意护体",
        "弹幕护体，路过留个爪",
        "来了来了，名场面预定",
        "有被锐评到",
    )

@Composable
fun PlayerRoute(
    bvid: String,
    cid: Long,
    settings: AppSettings,
    onBack: () -> Unit,
    onLogin: () -> Unit,
    onOpenMember: (Long) -> Unit = {},
    onOpenVideo: (String, Long) -> Unit = { _, _ -> },
    viewModel: PlayerViewModel = hiltViewModel(),
) {
    LaunchedEffect(bvid, cid) { viewModel.load(bvid, cid, settings) }

    val detail by viewModel.detail.collectAsState()
    val danmaku by viewModel.danmaku.collectAsState()
    val danmakuConfig by viewModel.danmakuConfig.collectAsState()
    val quality by viewModel.quality.collectAsState()
    val speed by viewModel.speed.collectAsState()
    val subtitles by viewModel.subtitles.collectAsState()
    val selectedSubtitle by viewModel.selectedSubtitle.collectAsState()
    val error by viewModel.error.collectAsState()
    val loading by viewModel.loading.collectAsState()
    val playerError by viewModel.player.error.collectAsState()
    val comments by viewModel.comments.collectAsState()
    val commentLoading by viewModel.commentLoading.collectAsState()
    val commentSort by viewModel.commentSort.collectAsState()
    val upStats by viewModel.upStats.collectAsState()
    val isFollowed by viewModel.isFollowed.collectAsState()
    val onlineText by viewModel.onlineText.collectAsState()
    val chapters by viewModel.chapters.collectAsState()
    val tags by viewModel.tags.collectAsState()
    val liked by viewModel.liked.collectAsState()
    val coinAdded by viewModel.coinAdded.collectAsState()
    val toast by viewModel.toast.collectAsState()
    val isLoggedIn = viewModel.account.isLoggedIn

    var positionMs by remember { mutableLongStateOf(0L) }
    var playing by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        while (isActive) {
            positionMs = viewModel.player.currentPosition
            playing = viewModel.player.isPlaying
            delay(250L)
        }
    }
    LaunchedEffect(subtitles) {
        if (selectedSubtitle == null && subtitles.isNotEmpty()) viewModel.selectSubtitle(subtitles.first())
    }

    val context = LocalContext.current
    toast?.let { msg ->
        LaunchedEffect(msg) {
            Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
            viewModel.consumeToast()
        }
    }

    val configuration = LocalConfiguration.current
    val landscape = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
    // 全屏状态：0=普通 / 1=竖屏全屏（不旋转屏幕）/ 2=横屏全屏；手动旋转也进入横屏态
    var fullscreen by rememberSaveable { mutableIntStateOf(0) }
    val portraitFullscreen = fullscreen == 1 && !landscape
    val immersive = fullscreen != 0 || landscape
    // 返回时是否先退出全屏（平板横持时的普通浏览不拦截返回）
    val canExitFullscreen = fullscreen != 0 || (landscape && configuration.smallestScreenWidthDp < 600)
    fun exitFullscreen() {
        fullscreen = 0
        // 手动旋转进入的横屏也要能退回竖屏
        if (landscape) context.findActivity()?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
    }
    BackHandler(enabled = canExitFullscreen) { exitFullscreen() }

    // 视频控制层显隐 + 自动隐藏（对齐官方：3.5s 无操作收起）
    var controlsVisible by rememberSaveable { mutableStateOf(true) }
    LaunchedEffect(controlsVisible) {
        if (controlsVisible) {
            delay(3500L)
            controlsVisible = false
        }
    }

    var tab by rememberSaveable { mutableIntStateOf(0) }
    var showQualityMenu by remember { mutableStateOf(false) }
    var showSpeedMenu by remember { mutableStateOf(false) }
    var showSubtitleMenu by remember { mutableStateOf(false) }
    var showDanmakuSettings by remember { mutableStateOf(false) }
    var showMoreMenu by remember { mutableStateOf(false) }
    var showDanmakuDialog by remember { mutableStateOf(false) }
    var titleExpanded by rememberSaveable { mutableStateOf(false) }

    // 只有前台在播放页才播放：App 退后台即暂停、回前台续播；退出播放页彻底停止（不做后台播放）
    val lifecycleOwner = LocalLifecycleOwner.current
    var resumeOnActive by remember { mutableStateOf(false) }
    DisposableEffect(lifecycleOwner) {
        val observer =
            LifecycleEventObserver { _, event ->
                when (event) {
                    Lifecycle.Event.ON_PAUSE -> {
                        if (viewModel.player.isPlaying) {
                            resumeOnActive = true
                            viewModel.player.exoPlayer.pause()
                        }
                    }
                    Lifecycle.Event.ON_RESUME -> {
                        if (resumeOnActive) {
                            resumeOnActive = false
                            viewModel.player.exoPlayer.play()
                        }
                    }
                    else -> Unit
                }
            }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            viewModel.player.stop()
        }
    }

    // 全屏副作用拆分：沉浸式跟随竖/横全屏，旋转仅横屏全屏（竖屏全屏不旋转屏幕）
    ImmersiveEffect(immersive)
    LandscapeEffect(fullscreen == 2)

    val durationMs = viewModel.player.duration.coerceAtLeast(1L)

    Column(
        modifier =
            Modifier
                .fillMaxSize()
                .background(if (immersive) Color.Black else Color.White),
    ) {
        Box(
            modifier =
                (
                    if (immersive) {
                        Modifier.fillMaxWidth().fillMaxHeight()
                    } else {
                        Modifier.fillMaxWidth().aspectRatio(16f / 9f)
                    }
                ).background(Color.Black),
        ) {
            // 播放器画面
            AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { ctx ->
                    PlayerView(ctx).apply {
                        useController = false
                        resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
                        player = viewModel.player.exoPlayer
                    }
                },
                update = { view ->
                    // 横屏全屏时裁剪铺满（对齐官方默认效果），其余模式保持比例
                    view.resizeMode =
                        if (landscape) {
                            AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                        } else {
                            AspectRatioFrameLayout.RESIZE_MODE_FIT
                        }
                },
                onRelease = { it.player = null },
            )
            // 弹幕层
            AndroidView(
                modifier = Modifier.fillMaxSize().padding(top = danmakuConfig.topMargin.dp),
                factory = { DanmakuCanvasView(it) },
                update = { view ->
                    view.positionProvider = { viewModel.player.currentPosition }
                    view.playingProvider = { viewModel.player.isPlaying }
                    view.speedProvider = { viewModel.speed.value }
                    view.applyConfig(danmakuConfig)
                    view.submit(danmaku)
                },
                onRelease = { it.release() },
            )
            // 字幕
            val currentCue = viewModel.currentSubtitle(positionMs)
            if (!currentCue.isNullOrBlank()) {
                Text(
                    text = currentCue,
                    color = Color.White,
                    fontSize = 16.sp,
                    textAlign = TextAlign.Center,
                    modifier =
                        Modifier
                            .align(Alignment.BottomCenter)
                            .padding(bottom = 52.dp, start = 24.dp, end = 24.dp)
                            .background(Color(0x99000000), MaterialTheme.shapes.small)
                            .padding(horizontal = 10.dp, vertical = 4.dp),
                )
            }
            // 点击画面：显隐控制层（对齐官方）
            Box(
                modifier =
                    Modifier
                        .fillMaxSize()
                        .pointerInput(Unit) { detectTapGestures { controlsVisible = !controlsVisible } },
            )
            // 播放失败
            if (playerError != null) {
                Surface(
                    modifier = Modifier.align(Alignment.Center).padding(horizontal = 24.dp),
                    shape = MaterialTheme.shapes.medium,
                    color = Color(0xB3000000),
                ) {
                    Column(
                        Modifier.padding(16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(playerError!!, color = Color.White, fontSize = 13.sp)
                        Spacer(Modifier.height(8.dp))
                        TextButton(onClick = { viewModel.retryPlayback() }) { Text("重试", color = Color.White) }
                    }
                }
            }

            // ===== 控制层隐藏时：底部章节分段条（对齐官方） =====
            if (!controlsVisible && chapters.isNotEmpty()) {
                ChapterStrip(
                    chapters = chapters,
                    positionMs = positionMs,
                    onChapterClick = onChapterClick@{ fromMs ->
                        viewModel.player.exoPlayer.seekTo(fromMs)
                        controlsVisible = true
                    },
                    modifier = Modifier.align(Alignment.BottomStart).fillMaxWidth(),
                )
            }

            // ===== 控制层（对齐官方样式） =====
            if (controlsVisible) {
                // 顶部渐隐 + 返回 / 更多
                Row(
                    modifier =
                        Modifier
                            .align(Alignment.TopStart)
                            .fillMaxWidth()
                            .background(
                                Brush.verticalGradient(listOf(Color(0x66000000), Color.Transparent)),
                            )
                            .windowInsetsPadding(WindowInsets.displayCutout.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal))
                            .padding(horizontal = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(onClick = { if (canExitFullscreen) exitFullscreen() else onBack() }) {
                        Icon(
                            Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "返回",
                            tint = Color.White,
                            modifier = Modifier.size(24.dp),
                        )
                    }
                    Spacer(Modifier.weight(1f))
                    IconButton(onClick = { showMoreMenu = true }) {
                        Icon(
                            Icons.Rounded.MoreVert,
                            contentDescription = "更多",
                            tint = Color.White,
                            modifier = Modifier.size(24.dp),
                        )
                    }
                    DropdownMenu(expanded = showMoreMenu, onDismissRequest = { showMoreMenu = false }) {
                        DropdownMenuItem(
                            text = { Text("画质 · ${qualityLabel(quality)}") },
                            onClick = { showMoreMenu = false; showQualityMenu = true },
                        )
                        DropdownMenuItem(
                            text = { Text("倍速 · ${speed}x") },
                            onClick = { showMoreMenu = false; showSpeedMenu = true },
                        )
                        DropdownMenuItem(
                            text = { Text(if (selectedSubtitle == null) "字幕 · 关闭" else "字幕 · ${selectedSubtitle!!.lanDoc}") },
                            onClick = { showMoreMenu = false; showSubtitleMenu = true },
                        )
                        DropdownMenuItem(
                            text = { Text(if (danmakuConfig.enabled) "关闭弹幕" else "开启弹幕") },
                            onClick = { showMoreMenu = false; viewModel.setDanmakuEnabled(!danmakuConfig.enabled) },
                        )
                        DropdownMenuItem(
                            text = { Text("弹幕设置") },
                            onClick = { showMoreMenu = false; showDanmakuSettings = true },
                        )
                        CacheMenuItem(viewModel)
                    }
                }

                // 底部渐隐 + 章节标签 / 控制条（竖屏全屏使用专属底部信息条，见下方 overlay）
                if (!portraitFullscreen) {
                Column(
                    modifier =
                        Modifier
                            .align(Alignment.BottomStart)
                            .fillMaxWidth()
                            .background(
                                Brush.verticalGradient(listOf(Color.Transparent, Color(0x88000000))),
                            )
                            .windowInsetsPadding(WindowInsets.displayCutout.only(WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal))
                            .padding(horizontal = 12.dp),
                ) {
                    Spacer(Modifier.height(20.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        val chapterLabel = viewModel.currentChapterTitle(positionMs)
                        if (!chapterLabel.isNullOrBlank()) {
                            Text(
                                text = "章节 · $chapterLabel",
                                color = Color.White,
                                fontSize = 13.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false),
                            )
                            if (chapters.size > 1) {
                                Icon(
                                    Icons.Rounded.KeyboardArrowDown,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                        Spacer(Modifier.weight(1f))
                        if (!landscape) {
                            Text(
                                text = "竖屏",
                                color = Color.White,
                                fontSize = 11.sp,
                                modifier =
                                    Modifier
                                        .background(Color.White.copy(alpha = 0.2f), RoundedCornerShape(4.dp))
                                        .padding(horizontal = 6.dp, vertical = 2.dp),
                            )
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = {
                            if (playing) viewModel.player.exoPlayer.pause() else viewModel.player.exoPlayer.play()
                        }) {
                            Icon(
                                if (playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                contentDescription = "播放/暂停",
                                tint = Color.White,
                                modifier = Modifier.size(30.dp),
                            )
                        }
                        if (landscape) {
                            // 官方横屏条：弹开关 + 弹幕输入 + 倍速 + 画质 + 退出全屏
                            DanmakuToggle(enabled = danmakuConfig.enabled, onClick = { viewModel.setDanmakuEnabled(!danmakuConfig.enabled) })
                            Spacer(Modifier.width(8.dp))
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier =
                                    Modifier
                                        .weight(1f)
                                        .height(36.dp)
                                        .clip(RoundedCornerShape(18.dp))
                                        .background(Color.White.copy(alpha = 0.25f))
                                        .clickable { if (isLoggedIn) showDanmakuDialog = true else onLogin() }
                                        .padding(horizontal = 14.dp),
                            ) {
                                Text(
                                    "发个友善的弹幕见证当下",
                                    color = Color.White.copy(alpha = 0.8f),
                                    fontSize = 14.sp,
                                    maxLines = 1,
                                )
                            }
                            Spacer(Modifier.width(10.dp))
                            Text(
                                "倍速",
                                color = Color.White,
                                fontSize = 15.sp,
                                modifier = Modifier.clickable { showSpeedMenu = true },
                            )
                            Spacer(Modifier.width(14.dp))
                            Text(
                                qualityLabel(quality),
                                color = Color.White,
                                fontSize = 15.sp,
                                modifier = Modifier.clickable { showQualityMenu = true },
                            )
                            Spacer(Modifier.width(6.dp))
                            IconButton(onClick = { exitFullscreen() }) {
                                Icon(
                                    Icons.Rounded.FullscreenExit,
                                    contentDescription = "退出全屏",
                                    tint = Color.White,
                                    modifier = Modifier.size(24.dp),
                                )
                            }
                        } else {
                            Slider(
                                value = positionMs.toFloat().coerceIn(0f, durationMs.toFloat()),
                                onValueChange = { viewModel.player.exoPlayer.seekTo(it.toLong()) },
                                valueRange = 0f..durationMs.toFloat(),
                                colors =
                                    SliderDefaults.colors(
                                        thumbColor = BiliPink,
                                        activeTrackColor = BiliPink,
                                        inactiveTrackColor = Color.White.copy(alpha = 0.35f),
                                    ),
                                modifier = Modifier.weight(1f),
                            )
                            Text(
                                text = "${formatClock(positionMs)}/${formatClock(durationMs)}",
                                color = Color.White,
                                fontSize = 12.sp,
                            )
                            // 官方双全屏按钮：竖屏全屏（不旋转屏幕）+ 横屏全屏
                            IconButton(onClick = { fullscreen = 1 }) {
                                Icon(
                                    Icons.Rounded.Fullscreen,
                                    contentDescription = "竖屏全屏",
                                    tint = Color.White,
                                    modifier = Modifier.size(22.dp),
                                )
                            }
                            IconButton(onClick = {
                                // 同步请求横屏：立即设置方向，避免 Compose effect 调度延迟导致部分设备不旋转
                                context.findActivity()?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                                fullscreen = 2
                            }) {
                                Icon(
                                    Icons.Rounded.OpenInFull,
                                    contentDescription = "横屏全屏",
                                    tint = Color.White,
                                    modifier = Modifier.size(22.dp),
                                )
                            }
                        }
                    }
                }
                }

            // ===== 竖屏全屏专属 overlay（官方样式：不旋转屏幕，右侧互动栏 + 底部信息条） =====
            if (portraitFullscreen) {
                val d = detail
                // 右侧互动竖栏：评论 / 投币 / 收藏 / 分享
                Column(
                    modifier = Modifier.align(Alignment.CenterEnd).padding(end = 2.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(20.dp),
                ) {
                    PortraitAction(
                        icon = Icons.Outlined.ChatBubbleOutline,
                        label = com.bili.core.designsystem.BiliFormat.count(d?.stat?.reply ?: 0L),
                    )
                    PortraitAction(
                        icon = Icons.Outlined.MonetizationOn,
                        label = com.bili.core.designsystem.BiliFormat.count(d?.stat?.coin ?: 0L),
                    )
                    PortraitAction(
                        icon = Icons.Rounded.StarBorder,
                        label = com.bili.core.designsystem.BiliFormat.count(d?.stat?.favorite ?: 0L),
                    )
                    PortraitAction(
                        icon = Icons.Rounded.Share,
                        label = com.bili.core.designsystem.BiliFormat.count(d?.stat?.share ?: 0L),
                    )
                }
                // 底部信息条：UP 行 + 标题 + 进度 + 弹幕输入
                if (d != null) {
                    Column(
                        modifier =
                            Modifier
                                .align(Alignment.BottomStart)
                                .fillMaxWidth()
                                .windowInsetsPadding(WindowInsets.displayCutout.only(WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal))
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            AsyncImage(
                                model = d.owner.face,
                                contentDescription = d.owner.name,
                                contentScale = ContentScale.Crop,
                                modifier =
                                    Modifier
                                        .size(30.dp)
                                        .clip(CircleShape)
                                        .background(BgGray)
                                        .clickable(enabled = d.owner.mid > 0L) { onOpenMember(d.owner.mid) },
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                d.owner.name,
                                color = Color.White,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Spacer(Modifier.width(10.dp))
                            Text(
                                if (isFollowed) "已关注" else "+ 关注",
                                color = if (isFollowed) Color.White.copy(alpha = 0.7f) else Color.White,
                                fontSize = 13.sp,
                                modifier =
                                    Modifier
                                        .background(if (isFollowed) Color.White.copy(alpha = 0.25f) else BiliPink, RoundedCornerShape(14.dp))
                                        .clickable { if (isLoggedIn) viewModel.toggleFollow() else onLogin() }
                                        .padding(horizontal = 12.dp, vertical = 5.dp),
                            )
                        }
                        Spacer(Modifier.height(8.dp))
                        Text(
                            "${d.title}  ${com.bili.core.designsystem.BiliFormat.count(d.stat.view)}播放",
                            color = Color.White,
                            fontSize = 15.sp,
                            lineHeight = 21.sp,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Spacer(Modifier.height(6.dp))
                        Slider(
                            value = positionMs.toFloat().coerceIn(0f, durationMs.toFloat()),
                            onValueChange = { viewModel.player.exoPlayer.seekTo(it.toLong()) },
                            valueRange = 0f..durationMs.toFloat(),
                            colors =
                                SliderDefaults.colors(
                                    thumbColor = BiliPink,
                                    activeTrackColor = BiliPink,
                                    inactiveTrackColor = Color.White.copy(alpha = 0.35f),
                                ),
                            modifier = Modifier.fillMaxWidth().height(22.dp),
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier =
                                    Modifier
                                        .weight(1f)
                                        .height(40.dp)
                                        .clip(RoundedCornerShape(20.dp))
                                        .background(Color.White.copy(alpha = 0.22f))
                                        .clickable { if (isLoggedIn) showDanmakuDialog = true else onLogin() }
                                        .padding(horizontal = 14.dp),
                            ) {
                                Text(
                                    "发个友善的弹幕见证当下",
                                    color = Color.White.copy(alpha = 0.85f),
                                    fontSize = 14.sp,
                                    maxLines = 1,
                                )
                            }
                            Spacer(Modifier.width(10.dp))
                            DanmakuToggle(enabled = danmakuConfig.enabled, onClick = { viewModel.setDanmakuEnabled(!danmakuConfig.enabled) })
                            Spacer(Modifier.width(6.dp))
                            Text(
                                "详情页",
                                color = Color.White,
                                fontSize = 11.sp,
                                modifier =
                                    Modifier
                                        .background(Color.White.copy(alpha = 0.22f), RoundedCornerShape(4.dp))
                                        .clickable { fullscreen = 0 }
                                        .padding(horizontal = 6.dp, vertical = 3.dp),
                            )
                            IconButton(onClick = {
                                context.findActivity()?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                                fullscreen = 2
                            }) {
                                Icon(
                                    Icons.Rounded.OpenInFull,
                                    contentDescription = "横屏全屏",
                                    tint = Color.White,
                                    modifier = Modifier.size(22.dp),
                                )
                            }
                            IconButton(onClick = { fullscreen = 0 }) {
                                Icon(
                                    Icons.Rounded.FullscreenExit,
                                    contentDescription = "退出竖屏全屏",
                                    tint = Color.White,
                                    modifier = Modifier.size(22.dp),
                                )
                            }
                        }
                    }
                }
            }
            }

            // 画质 / 倍速 / 字幕菜单（由 ⋮ 菜单转发）
            DropdownMenu(expanded = showQualityMenu, onDismissRequest = { showQualityMenu = false }) {
                qualities.forEach { qn ->
                    DropdownMenuItem(
                        text = { Text(qualityLabel(qn) + if (qn == quality) "  ✓" else "") },
                        onClick = { showQualityMenu = false; viewModel.changeQuality(qn) },
                    )
                }
            }
            DropdownMenu(expanded = showSpeedMenu, onDismissRequest = { showSpeedMenu = false }) {
                speeds.forEach { s ->
                    DropdownMenuItem(
                        text = { Text("${s}x" + if (s == speed) "  ✓" else "") },
                        onClick = { showSpeedMenu = false; viewModel.changeSpeed(s) },
                    )
                }
            }
            DropdownMenu(expanded = showSubtitleMenu, onDismissRequest = { showSubtitleMenu = false }) {
                DropdownMenuItem(text = { Text("关闭字幕") }, onClick = {
                    showSubtitleMenu = false
                    viewModel.selectSubtitle(null)
                })
                subtitles.forEach { track ->
                    DropdownMenuItem(
                        text = { Text(track.lanDoc.ifBlank { track.lan }) },
                        onClick = { showSubtitleMenu = false; viewModel.selectSubtitle(track) },
                    )
                }
            }
            if (showDanmakuSettings) {
                Surface(
                    modifier = Modifier.align(Alignment.Center),
                    shape = MaterialTheme.shapes.medium,
                    shadowElevation = 8.dp,
                ) {
                    Column(
                        Modifier.verticalScroll(rememberScrollState()).padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text("弹幕设置", style = MaterialTheme.typography.titleMedium)
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(
                                checked = danmakuConfig.enabled,
                                onCheckedChange = viewModel::setDanmakuEnabled,
                            )
                            Text("开启弹幕")
                        }
                        Text("字号 ${"%.1f".format(danmakuConfig.scale)}x")
                        Slider(
                            value = danmakuConfig.scale,
                            onValueChange = viewModel::setDanmakuScale,
                            valueRange = 0.5f..2.5f,
                        )
                        Text("显示行数 ${danmakuConfig.lines} 行")
                        Slider(
                            value = danmakuConfig.lines.toFloat(),
                            onValueChange = { viewModel.setDanmakuLines(it.roundToInt()) },
                            valueRange = 1f..10f,
                            steps = 8,
                        )
                        Text("顶边距 ${danmakuConfig.topMargin}dp")
                        Slider(
                            value = danmakuConfig.topMargin.toFloat(),
                            onValueChange = { viewModel.setDanmakuTopMargin(it.roundToInt()) },
                            valueRange = 0f..120f,
                            steps = 23,
                        )
                        Text("不透明度 ${"%.0f".format(danmakuConfig.opacity * 100)}%")
                        Slider(
                            value = danmakuConfig.opacity,
                            onValueChange = viewModel::setDanmakuOpacity,
                            valueRange = 0.2f..1f,
                        )
                        TextButton(onClick = { showDanmakuSettings = false }) { Text("完成") }
                    }
                }
            }
        }

        if (!immersive) {
            // ===== 官方样式 Tab 行：简介 / 评论 + 弹幕入口 =====
            SectionTabBar(
                tab = tab,
                onSelectTab = { tab = it },
                commentCount = detail?.stat?.reply ?: 0L,
                danmakuEnabled = danmakuConfig.enabled,
                onToggleDanmaku = { viewModel.setDanmakuEnabled(!danmakuConfig.enabled) },
                onOpenDanmakuInput = { if (isLoggedIn) showDanmakuDialog = true else onLogin() },
            )
            HorizontalDivider(thickness = 0.5.dp, color = Color(0x14000000))

            if (tab == 0) {
                IntroPanel(
                    detail = detail,
                    loading = loading,
                    error = error,
                    upStats = upStats,
                    isFollowed = isFollowed,
                    isLoggedIn = isLoggedIn,
                    onlineText = onlineText,
                    tags = tags,
                    liked = liked,
                    coinAdded = coinAdded,
                    titleExpanded = titleExpanded,
                    onToggleTitle = { titleExpanded = !titleExpanded },
                    onRetry = { viewModel.load(bvid, cid, settings, positionMs) },
                    onLogin = onLogin,
                    onToggleFollow = { viewModel.toggleFollow() },
                    onOpenMember = onOpenMember,
                    onOpenVideo = onOpenVideo,
                    onToggleLike = { viewModel.toggleLike() },
                    onAddCoin = { viewModel.addCoin() },
                    onFavorite = { viewModel.favoriteDefault() },
                    onShare = {
                        val d = detail ?: return@IntroPanel
                        val send =
                            Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_TEXT, "【${d.title}】https://www.bilibili.com/video/$bvid")
                            }
                        context.startActivity(Intent.createChooser(send, "分享"))
                    },
                )
            } else {
                CommentPanel(
                    comments = comments,
                    loading = commentLoading,
                    sort = commentSort,
                    onSetSort = viewModel::setCommentSort,
                    onLoadMore = viewModel::loadMoreComments,
                    onOpenMember = onOpenMember,
                )
            }
        }
    }

    // 发弹幕对话框
    if (showDanmakuDialog) {
        var input by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showDanmakuDialog = false },
            title = { Text("发个弹幕见证现场") },
            text = {
                OutlinedTextField(
                    value = input,
                    onValueChange = { input = it },
                    placeholder = { Text("友善是交流的起点", color = TextLightGray) },
                    singleLine = true,
                )
            },
            confirmButton = {
                TextButton(
                    enabled = input.isNotBlank(),
                    onClick = {
                        showDanmakuDialog = false
                        viewModel.sendDanmaku(input)
                    },
                ) { Text("发送", color = BiliPink) }
            },
            dismissButton = {
                TextButton(onClick = { showDanmakuDialog = false }) { Text("取消", color = TextGray) }
            },
        )
    }
}

/** ⋮ 菜单里的缓存项（对齐官方：缓存入口在播放器更多菜单）。 */
@Composable
private fun CacheMenuItem(viewModel: PlayerViewModel) {
    val cached by viewModel.cached.collectAsState()
    val task by viewModel.downloadTask().collectAsState()
    LaunchedEffect(task?.finished) {
        if (task?.finished == true && task?.error == null) viewModel.refreshCached()
    }
    val enabled = !cached && (task?.finished != false)
    val label =
        when {
            cached -> "缓存 · 已缓存"
            task != null && task?.finished == false ->
                "缓存 · ${task?.phase} ${(task?.progress?.times(100))?.toInt() ?: 0}%"
            task?.error != null -> "缓存 · 重试"
            else -> "缓存"
        }
    DropdownMenuItem(
        text = { Text(label) },
        enabled = enabled,
        onClick = { viewModel.startDownload() },
    )
}

// ==================== 章节分段条 ====================

/** 官方播放页底部章节分段条：分段宽度按时长占比，当前段高亮，点击跳转。 */
@Composable
private fun ChapterStrip(
    chapters: List<ChapterSegment>,
    positionMs: Long,
    onChapterClick: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(modifier.height(30.dp).background(Color(0xE6000000))) {
        chapters.forEachIndexed { index, seg ->
            val active = positionMs >= seg.fromMs && positionMs < seg.toMs
            Box(
                modifier =
                    Modifier
                        .weight(((seg.toMs - seg.fromMs).coerceAtLeast(1L)).toFloat())
                        .fillMaxHeight()
                        .background(if (active) Color.White.copy(alpha = 0.25f) else Color.Transparent)
                        .clickable { onChapterClick(seg.fromMs) },
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = seg.title,
                    color = Color.White,
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 6.dp),
                )
            }
            if (index != chapters.lastIndex) {
                Box(Modifier.width(1.dp).fillMaxHeight().background(Color.White.copy(alpha = 0.4f)))
            }
        }
    }
}

// ==================== Tab 行 ====================

/** 官方样式：左侧 简介 / 评论 N（选中粉色下划线），右侧 点我发弹幕 + 弹幕开关。 */
@Composable
private fun SectionTabBar(
    tab: Int,
    onSelectTab: (Int) -> Unit,
    commentCount: Long,
    danmakuEnabled: Boolean,
    onToggleDanmaku: () -> Unit,
    onOpenDanmakuInput: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth().height(48.dp).padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        TabItem("简介", selected = tab == 0, onClick = { onSelectTab(0) })
        Spacer(Modifier.width(28.dp))
        TabItem("评论 ${commentCount.coerceAtLeast(0)}", selected = tab == 1, onClick = { onSelectTab(1) })
        Spacer(Modifier.weight(1f))
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier =
                Modifier
                    .height(34.dp)
                    .clip(RoundedCornerShape(17.dp))
                    .background(BgGray)
                    .clickable(onClick = onOpenDanmakuInput)
                    .padding(horizontal = 14.dp),
        ) {
            Text("点我发弹幕", color = TextLightGray, fontSize = 14.sp)
        }
        Spacer(Modifier.width(10.dp))
        DanmakuToggle(enabled = danmakuEnabled, onClick = onToggleDanmaku)
    }
}

@Composable
private fun TabItem(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.clickable(onClick = onClick),
    ) {
        Text(
            text = text,
            color = if (selected) BiliPink else TextDark,
            fontSize = 17.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
        )
        Spacer(Modifier.height(4.dp))
        Box(
            modifier =
                Modifier
                    .width(if (selected) 28.dp else 0.dp)
                    .height(3.dp)
                    .background(BiliPink, RoundedCornerShape(2.dp)),
        )
    }
}

/** 弹幕开关：官方 "弹" 图标带 ✓。 */
@Composable
private fun DanmakuToggle(
    enabled: Boolean,
    onClick: () -> Unit,
) {
    Box(
        modifier =
            Modifier
                .size(30.dp)
                .border(1.5.dp, if (enabled) BiliPink else TextLightGray, RoundedCornerShape(6.dp))
                .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text("弹", color = if (enabled) BiliPink else TextLightGray, fontSize = 15.sp, fontWeight = FontWeight.Bold)
        if (enabled) {
            Icon(
                Icons.Rounded.Check,
                contentDescription = null,
                tint = BiliPink,
                modifier = Modifier.align(Alignment.BottomEnd).size(12.dp),
            )
        }
    }
}

// ==================== 简介 Tab ====================

@Composable
private fun IntroPanel(
    detail: VideoDetail?,
    loading: Boolean,
    error: String?,
    upStats: MemberStats?,
    isFollowed: Boolean,
    isLoggedIn: Boolean,
    onlineText: String,
    tags: List<String>,
    liked: Boolean,
    coinAdded: Boolean,
    titleExpanded: Boolean,
    onToggleTitle: () -> Unit,
    onRetry: () -> Unit,
    onLogin: () -> Unit,
    onToggleFollow: () -> Unit,
    onOpenMember: (Long) -> Unit,
    onOpenVideo: (String, Long) -> Unit,
    onToggleLike: () -> Unit,
    onAddCoin: () -> Unit,
    onFavorite: () -> Unit,
    onShare: () -> Unit,
) {
    LazyColumn(Modifier.fillMaxSize()) {
        if (loading && detail == null) {
            item { LoadingPanel() }
        }
        if (error != null && detail == null) {
            item { ErrorPanel(error ?: "", onRetry = onRetry) }
        }
        detail?.let { d ->
            // UP 行：头像 / 名字 / 粉丝·视频数 / 关注按钮
            item {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    AsyncImage(
                        model = d.owner.face,
                        contentDescription = d.owner.name,
                        contentScale = ContentScale.Crop,
                        modifier =
                            Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .background(BgGray)
                                .clickable(enabled = d.owner.mid > 0L) { onOpenMember(d.owner.mid) },
                    )
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            d.owner.name,
                            color = TextDark,
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.clickable(enabled = d.owner.mid > 0L) { onOpenMember(d.owner.mid) },
                        )
                        val follower = upStats?.follower ?: 0L
                        val arcs = upStats?.archiveCount ?: 0L
                        Text(
                            "${com.bili.core.designsystem.BiliFormat.count(follower)}粉丝 ${com.bili.core.designsystem.BiliFormat.count(arcs)}视频",
                            color = TextLightGray,
                            fontSize = 12.sp,
                        )
                    }
                    val followed = isFollowed
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier =
                            Modifier
                                .height(34.dp)
                                .clip(RoundedCornerShape(17.dp))
                                .background(if (followed) BgGray else BiliPink)
                                .clickable { if (isLoggedIn) onToggleFollow() else onLogin() }
                                .padding(horizontal = 16.dp),
                    ) {
                        Text(
                            if (followed) "已关注" else "+ 关注",
                            color = if (followed) TextLightGray else Color.White,
                            fontSize = 14.sp,
                        )
                    }
                }
            }

            // 标题行：分类 chip + 标题（1 行 / 展开全量）+ 箭头
            item {
                Column(Modifier.fillMaxWidth().clickable(onClick = onToggleTitle).padding(horizontal = 16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (d.tname.isNotBlank()) {
                            Text(
                                d.tname,
                                color = BiliPink,
                                fontSize = 13.sp,
                                modifier =
                                    Modifier
                                        .background(Color(0x14FB7299), RoundedCornerShape(4.dp))
                                        .padding(horizontal = 6.dp, vertical = 2.dp),
                            )
                            Spacer(Modifier.width(8.dp))
                        }
                        Text(
                            d.title,
                            color = TextDark,
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Bold,
                            lineHeight = 24.sp,
                            maxLines = if (titleExpanded) Int.MAX_VALUE else 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        Spacer(Modifier.width(6.dp))
                        Icon(
                            if (titleExpanded) Icons.Rounded.KeyboardArrowUp else Icons.Rounded.KeyboardArrowDown,
                            contentDescription = null,
                            tint = TextLightGray,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                    if (titleExpanded) {
                        Spacer(Modifier.height(8.dp))
                        Text(d.bvid, color = TextLightGray, fontSize = 13.sp)
                        if (d.desc.isNotBlank()) {
                            Spacer(Modifier.height(8.dp))
                            Text(
                                d.desc,
                                color = TextGray,
                                fontSize = 15.sp,
                                lineHeight = 23.sp,
                            )
                        }
                    }
                }
            }

            // 统计行：播放 / 弹幕 / 发布时间 / 在线人数
            item {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Rounded.PlayCircleOutline,
                            contentDescription = null,
                            tint = TextLightGray,
                            modifier = Modifier.size(15.dp),
                        )
                        Spacer(Modifier.width(3.dp))
                        Text(com.bili.core.designsystem.BiliFormat.count(d.stat.view), color = TextLightGray, fontSize = 13.sp)
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Outlined.ChatBubbleOutline,
                            contentDescription = null,
                            tint = TextLightGray,
                            modifier = Modifier.size(15.dp),
                        )
                        Spacer(Modifier.width(3.dp))
                        Text(com.bili.core.designsystem.BiliFormat.count(d.stat.danmaku), color = TextLightGray, fontSize = 13.sp)
                    }
                    Text(formatDate(d.pubdate), color = TextLightGray, fontSize = 13.sp)
                    if (onlineText.isNotBlank()) {
                        Text(onlineText, color = TextLightGray, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }

            // 互动行：点赞 / 不喜欢 / 投币 / 收藏 / 分享（官方五宫格）
            item {
                Row(Modifier.fillMaxWidth().padding(vertical = 14.dp)) {
                    ActionItem(
                        icon = { tint -> Icon(if (liked) Icons.Rounded.ThumbUp else Icons.Outlined.ThumbUp, null, tint = tint, modifier = Modifier.size(26.dp)) },
                        label = com.bili.core.designsystem.BiliFormat.count(d.stat.like),
                        tint = if (liked) BiliPink else TextGray,
                        onClick = { if (isLoggedIn) onToggleLike() else onLogin() },
                        modifier = Modifier.weight(1f),
                    )
                    ActionItem(
                        icon = { tint -> Icon(Icons.Outlined.ThumbDown, null, tint = tint, modifier = Modifier.size(26.dp)) },
                        label = "不喜欢",
                        tint = TextGray,
                        onClick = {},
                        modifier = Modifier.weight(1f),
                    )
                    ActionItem(
                        icon = { tint -> Icon(if (coinAdded) Icons.Rounded.MonetizationOn else Icons.Outlined.MonetizationOn, null, tint = tint, modifier = Modifier.size(26.dp)) },
                        label = com.bili.core.designsystem.BiliFormat.count(d.stat.coin),
                        tint = if (coinAdded) BiliPink else TextGray,
                        onClick = { if (isLoggedIn) onAddCoin() else onLogin() },
                        modifier = Modifier.weight(1f),
                    )
                    ActionItem(
                        icon = { tint -> Icon(Icons.Rounded.StarBorder, null, tint = tint, modifier = Modifier.size(26.dp)) },
                        label = com.bili.core.designsystem.BiliFormat.count(d.stat.favorite),
                        tint = TextGray,
                        onClick = { if (isLoggedIn) onFavorite() else onLogin() },
                        modifier = Modifier.weight(1f),
                    )
                    ActionItem(
                        icon = { tint -> Icon(Icons.Rounded.Share, null, tint = tint, modifier = Modifier.size(26.dp)) },
                        label = com.bili.core.designsystem.BiliFormat.count(d.stat.share),
                        tint = TextGray,
                        onClick = onShare,
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            // 标签 chips（官方 "# 标签"）
            if (tags.isNotEmpty()) {
                item {
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.padding(horizontal = 16.dp),
                    ) {
                        items(tags.take(8)) { tag ->
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier =
                                    Modifier
                                        .height(30.dp)
                                        .clip(RoundedCornerShape(15.dp))
                                        .background(BgGray)
                                        .padding(horizontal = 12.dp),
                            ) {
                                Text("# $tag", color = TextGray, fontSize = 13.sp, maxLines = 1)
                            }
                        }
                    }
                }
            }

            // 分 P
            if (d.pages.size > 1) {
                item {
                    Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                        Text("分 P（${d.pages.size}）", color = TextDark, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(8.dp))
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(d.pages) { page ->
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier =
                                        Modifier
                                            .height(32.dp)
                                            .clip(RoundedCornerShape(6.dp))
                                            .background(BgGray)
                                            .clickable { }
                                            .padding(horizontal = 10.dp),
                                ) {
                                    Text(
                                        "P${page.page} ${page.part}",
                                        color = TextGray,
                                        fontSize = 13.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.width(160.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 相关推荐（官方样式：左封面右标题 / UP / 播放量）
            items(d.related) { card ->
                RelatedVideoRow(card = card, onClick = { if (card.bvid.isNotBlank()) onOpenVideo(card.bvid, 0L) })
            }
            item { Spacer(Modifier.height(24.dp)) }
        }
    }
}

/** 官方五宫格互动项：大图标 + 下方计数。 */
@Composable
private fun ActionItem(
    icon: @Composable (Color) -> Unit,
    label: String,
    tint: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
        modifier = modifier.clip(RoundedCornerShape(8.dp)).clickable(onClick = onClick).padding(vertical = 4.dp),
    ) {
        icon(tint)
        Text(label, color = TextGray, fontSize = 12.sp)
    }
}

/** 官方相关推荐行：16:10 封面 + 时长角标，右侧两行标题 / UP / 播放·弹幕 / ⋮。 */
@Composable
private fun RelatedVideoRow(
    card: VideoCard,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 10.dp),
    ) {
        Box(
            modifier =
                Modifier
                    .width(148.dp)
                    .aspectRatio(16f / 10f)
                    .clip(RoundedCornerShape(8.dp))
                    .background(BgGray),
        ) {
            if (card.pic.isNotBlank()) {
                AsyncImage(
                    model = card.pic,
                    contentDescription = card.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            }
            Text(
                text = formatDuration(card),
                color = Color.White,
                fontSize = 11.sp,
                modifier =
                    Modifier
                        .align(Alignment.BottomEnd)
                        .padding(end = 6.dp, bottom = 5.dp)
                        .background(Color(0x99000000), RoundedCornerShape(4.dp))
                        .padding(horizontal = 5.dp, vertical = 1.dp),
            )
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                card.title,
                color = TextDark,
                fontSize = 15.sp,
                lineHeight = 21.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(6.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "UP",
                    color = TextLightGray,
                    fontSize = 9.sp,
                    modifier =
                        Modifier
                            .border(1.dp, TextLightGray.copy(alpha = 0.6f), RoundedCornerShape(3.dp))
                            .padding(horizontal = 3.dp, vertical = 1.dp),
                )
                Spacer(Modifier.width(4.dp))
                Text(
                    card.ownerName.ifBlank { "UP主" },
                    color = TextLightGray,
                    fontSize = 13.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
            }
            Spacer(Modifier.height(4.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    Icons.Rounded.PlayCircleOutline,
                    contentDescription = null,
                    tint = TextLightGray,
                    modifier = Modifier.size(14.dp),
                )
                Spacer(Modifier.width(3.dp))
                Text(com.bili.core.designsystem.BiliFormat.count(card.play), color = TextLightGray, fontSize = 13.sp)
                Spacer(Modifier.width(10.dp))
                Icon(
                    Icons.Outlined.ChatBubbleOutline,
                    contentDescription = null,
                    tint = TextLightGray,
                    modifier = Modifier.size(14.dp),
                )
                Spacer(Modifier.width(3.dp))
                Text(com.bili.core.designsystem.BiliFormat.count(card.danmaku), color = TextLightGray, fontSize = 13.sp)
                Spacer(Modifier.weight(1f))
                Icon(
                    Icons.Rounded.MoreVert,
                    contentDescription = "更多",
                    tint = TextLightGray,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}

// ==================== 评论 Tab ====================

/** 官方评论样式：热门评论 + 按热度/按时间，底部固定评论输入条。 */
@Composable
private fun CommentPanel(
    comments: List<CommentItem>,
    loading: Boolean,
    sort: String,
    onSetSort: (String) -> Unit,
    onLoadMore: () -> Unit,
    onOpenMember: (Long) -> Unit,
) {
    val placeholder = remember { commentPlaceholders.random() }
    Column(Modifier.fillMaxSize()) {
        LazyColumn(Modifier.fillMaxSize().weight(1f)) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("热门评论", color = TextDark, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.weight(1f))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.clickable { onSetSort(if (sort == "2") "0" else "2") },
                    ) {
                        Icon(Icons.Rounded.Sort, contentDescription = null, tint = TextLightGray, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(if (sort == "2") "按热度" else "按时间", color = TextLightGray, fontSize = 13.sp)
                    }
                }
            }
            if (comments.isEmpty() && !loading) {
                item {
                    Box(Modifier.fillMaxWidth().padding(vertical = 40.dp), contentAlignment = Alignment.Center) {
                        Text("暂无评论", color = TextLightGray, fontSize = 14.sp)
                    }
                }
            }
            items(comments, key = { it.rpid }) { comment ->
                CommentRow(comment = comment, onOpenMember = onOpenMember)
                HorizontalDivider(thickness = 0.5.dp, color = Color(0x0F000000))
            }
            item {
                if (loading) {
                    LoadingPanel()
                } else if (comments.isNotEmpty()) {
                    TextButton(
                        onClick = onLoadMore,
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text(if (comments.isNotEmpty()) "加载更多评论" else "", color = TextGray) }
                } else {
                    Spacer(Modifier.height(20.dp))
                }
            }
        }
        HorizontalDivider(thickness = 0.5.dp, color = Color(0x14000000))
        // 底部评论输入条（官方样式，仅展示）
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                modifier =
                    Modifier
                        .weight(1f)
                        .height(44.dp)
                        .clip(RoundedCornerShape(22.dp))
                        .background(BgGray)
                        .padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(placeholder, color = TextLightGray, fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Spacer(Modifier.width(12.dp))
            Icon(
                Icons.Rounded.InsertEmoticon,
                contentDescription = "表情",
                tint = TextLightGray,
                modifier = Modifier.size(28.dp),
            )
        }
    }
}

/** 官方评论行：头像 / 名字+LV 徽章 / 时间·IP属地 / 内容 / 互动小图标 / 盖楼引用。 */
@Composable
private fun CommentRow(
    comment: CommentItem,
    onOpenMember: (Long) -> Unit,
) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp)) {
        Row {
            AsyncImage(
                model = comment.face,
                contentDescription = comment.name,
                contentScale = ContentScale.Crop,
                modifier =
                    Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(BgGray)
                        .clickable(enabled = comment.mid > 0L) { onOpenMember(comment.mid) },
            )
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(comment.name, color = TextDark, fontSize = 15.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    if (comment.level > 0) {
                        Spacer(Modifier.width(6.dp))
                        Text(
                            "LV${comment.level}",
                            color = Color.White,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                            modifier =
                                Modifier
                                    .background(LvOrange, RoundedCornerShape(3.dp))
                                    .padding(horizontal = 4.dp, vertical = 1.dp),
                        )
                    }
                }
                Spacer(Modifier.height(2.dp))
                Text(
                    buildString {
                        append(comment.timeText)
                        if (comment.location.isNotBlank()) append(" IP属地：${comment.location}")
                    },
                    color = TextLightGray,
                    fontSize = 12.sp,
                )
            }
            if (comment.noComment.isNotBlank()) {
                Text(comment.noComment, color = LvOrange, fontSize = 11.sp)
            }
        }
        Spacer(Modifier.height(8.dp))
        Text(
            comment.content.message,
            color = TextDark,
            fontSize = 17.sp,
            lineHeight = 24.sp,
        )
        // 盖楼引用（官方灰底圆角框，用户名蓝色）
        if (comment.replies.isNotEmpty()) {
            Spacer(Modifier.height(8.dp))
            Column(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color(0xFFF6F7F8))
                        .padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                comment.replies.take(3).forEach { reply ->
                    Text(
                        buildAnnotatedString {
                            withStyle(SpanStyle(color = ReplyLinkBlue, fontWeight = FontWeight.Medium)) {
                                append("${reply.name}: ")
                            }
                            withStyle(SpanStyle(color = TextDark)) { append(reply.content.message) }
                        },
                        fontSize = 14.sp,
                        lineHeight = 20.sp,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Outlined.ThumbUp, contentDescription = null, tint = TextLightGray, modifier = Modifier.size(16.dp))
            if (comment.like > 0) {
                Spacer(Modifier.width(3.dp))
                Text(com.bili.core.designsystem.BiliFormat.count(comment.like), color = TextLightGray, fontSize = 12.sp)
            }
            Spacer(Modifier.width(28.dp))
            Icon(Icons.Outlined.ThumbDown, contentDescription = null, tint = TextLightGray, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(28.dp))
            Icon(Icons.Rounded.Share, contentDescription = null, tint = TextLightGray, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(28.dp))
            Icon(Icons.Outlined.ChatBubbleOutline, contentDescription = null, tint = TextLightGray, modifier = Modifier.size(16.dp))
            Spacer(Modifier.weight(1f))
            Icon(Icons.Rounded.MoreVert, contentDescription = "更多", tint = TextLightGray, modifier = Modifier.size(18.dp))
        }
    }
}

// ==================== 工具 ====================

/** 竖屏全屏右侧互动项：白色圆框图标 + 下方计数（官方样式）。 */
@Composable
private fun PortraitAction(
    icon: ImageVector,
    label: String,
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            modifier = Modifier.size(42.dp).border(2.dp, Color.White, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(22.dp))
        }
        Spacer(Modifier.height(4.dp))
        Text(label, color = Color.White, fontSize = 12.sp)
    }
}

private fun qualityLabel(qn: Int): String =
    when (qn) {
        16 -> "360P"
        32 -> "480P"
        64 -> "720P"
        80 -> "1080P"
        else -> "$qn"
    }

/** mm:ss（超过 1 小时自动 h:mm:ss），对齐官方 00:26/02:02。 */
private fun formatClock(ms: Long): String {
    val total = (ms / 1000).coerceAtLeast(0L)
    val h = total / 3600
    val m = (total % 3600) / 60
    val s = total % 60
    return if (h > 0) "%d:%02d:%02d".format(h, m, s) else "%02d:%02d".format(m, s)
}

/** 发布时间：官方样式 2026年12月30日 02:51。 */
private fun formatDate(epochSec: Long): String {
    if (epochSec <= 0L) return ""
    return java.text.SimpleDateFormat("yyyy年M月d日 HH:mm", java.util.Locale.CHINA)
        .format(java.util.Date(epochSec * 1000L))
}

/** 相关推荐封面时长：view 接口 related 的 duration 可能是秒数字符串，统一格式化。 */
private fun formatDuration(card: VideoCard): String {
    val raw = card.duration
    if (raw.isNotBlank() && !raw.matches(Regex("\\d+"))) return raw
    val sec = if (raw.isNotBlank()) raw.toLongOrNull() ?: 0L else card.durationSeconds
    if (sec <= 0L) return ""
    return formatClock(sec * 1000L)
}
