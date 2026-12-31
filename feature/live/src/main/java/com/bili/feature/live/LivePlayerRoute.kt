package com.bili.feature.live

import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.WindowInsets
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CloseFullscreen
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.HighQuality
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.media3.ui.PlayerView
import coil.compose.AsyncImage
import com.bili.core.designsystem.FullscreenEffect
import com.bili.core.designsystem.LoadingPanel

/** 直播间播放页：全宽播放器 + 房间信息 + 清晰度切换 + 全屏；退出页面即停播（不做后台播放）。 */
@Composable
fun LivePlayerRoute(
    onBack: () -> Unit,
    viewModel: LivePlayerViewModel = hiltViewModel(),
) {
    val info by viewModel.info.collectAsState()
    val stream by viewModel.stream.collectAsState()
    val loading by viewModel.loading.collectAsState()
    val error by viewModel.error.collectAsState()
    val qn by viewModel.qn.collectAsState()
    val playerError by viewModel.player.error.collectAsState()
    var fullscreen by rememberSaveable { mutableStateOf(false) }

    // 播放器错误 → 自动切换候选直链
    LaunchedEffect(playerError) {
        if (playerError != null && viewModel.player.isPlaying.not()) {
            viewModel.onPlaybackError()
        }
    }
    // 只有前台在播放页才播放：退后台暂停、回前台续播；退出页面彻底停止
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
    FullscreenEffect(fullscreen)
    BackHandler(enabled = fullscreen) { fullscreen = false }

    Column(Modifier.fillMaxSize().background(Color.Black)) {
        Box(
            if (fullscreen) {
                Modifier.fillMaxSize().background(Color.Black)
            } else {
                Modifier.fillMaxWidth().aspectRatio(16f / 9f).background(Color.Black)
            },
        ) {
            AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { context ->
                    PlayerView(context).apply {
                        useController = false
                        player = viewModel.player.exoPlayer
                    }
                },
                update = { it.player = viewModel.player.exoPlayer },
                onRelease = { it.player = null },
            )
            // 顶部返回浮层
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .windowInsetsPadding(WindowInsets.displayCutout.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal))
                        .padding(horizontal = 4.dp),
            ) {
                IconButton(onClick = { if (fullscreen) fullscreen = false else onBack() }) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "返回", tint = Color.White)
                }
                Text(
                    info?.title.orEmpty(),
                    color = Color.White,
                    fontSize = 14.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f).padding(end = 12.dp),
                )
                IconButton(onClick = { fullscreen = !fullscreen }) {
                    Icon(
                        if (fullscreen) Icons.Rounded.CloseFullscreen else Icons.Rounded.Fullscreen,
                        contentDescription = "全屏",
                        tint = Color.White,
                    )
                }
            }
            if (loading) {
                Box(Modifier.fillMaxSize().background(Color(0x66000000)), contentAlignment = Alignment.Center) {
                    LoadingPanel()
                }
            }
            if (error != null) {
                Box(Modifier.fillMaxSize().background(Color(0xCC000000)), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(error!!, color = Color.White, style = MaterialTheme.typography.bodyMedium)
                        Spacer(Modifier.height(12.dp))
                        Button(onClick = viewModel::retry) { Text("重试") }
                    }
                }
            }
        }
        // 房间信息区
        Surface(color = MaterialTheme.colorScheme.surface, modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (info?.face?.isNotBlank() == true) {
                        AsyncImage(
                            model = info?.face,
                            contentDescription = null,
                            modifier = Modifier.size(36.dp).background(MaterialTheme.colorScheme.surfaceVariant, CircleShape),
                        )
                        Spacer(Modifier.width(10.dp))
                    }
                    Column(Modifier.weight(1f)) {
                        Text(
                            info?.uname.orEmpty().ifBlank { "未知主播" },
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        val watched = info?.watchedText.orEmpty()
                        if (watched.isNotBlank()) {
                            Text(watched + " 人观看", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    // 清晰度切换
                    Box {
                        var menuOpen by remember { mutableStateOf(false) }
                        val currentStream = stream
                        val desc =
                            currentStream?.qnDescs?.firstOrNull { it.qn == currentStream.currentQn }?.desc
                                ?: currentStream?.currentQn?.toString().orEmpty()
                        if ((currentStream?.acceptQns?.size ?: 0) > 1) {
                            OutlinedButton(onClick = { menuOpen = true }) {
                                Icon(Icons.Rounded.HighQuality, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(qn?.let { selected -> currentStream?.qnDescs?.firstOrNull { it.qn == selected }?.desc } ?: desc)
                            }
                            DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                                currentStream?.acceptQns?.forEach { candidate ->
                                    val text = currentStream.qnDescs?.firstOrNull { it.qn == candidate }?.desc ?: candidate.toString()
                                    DropdownMenuItem(
                                        text = { Text(text) },
                                        onClick = {
                                            menuOpen = false
                                            viewModel.switchQn(candidate)
                                        },
                                    )
                                }
                            }
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    info?.title.orEmpty(),
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(4.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (info?.areaName?.isNotBlank() == true) {
                        Text(
                            info?.areaName.orEmpty(),
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.background(MaterialTheme.colorScheme.primaryContainer, RoundedCornerShape(4.dp)).padding(horizontal = 6.dp, vertical = 2.dp),
                        )
                    }
                    Text(
                        "LIVE",
                        fontSize = 11.sp,
                        color = Color.White,
                        modifier = Modifier.background(Color(0xFFFB7299), RoundedCornerShape(4.dp)).padding(horizontal = 6.dp, vertical = 2.dp),
                    )
                }
            }
        }
    }
}
