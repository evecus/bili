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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.PlayCircleOutline
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import coil.compose.AsyncImage
import com.bili.core.model.DownloadEntry
import com.bili.core.model.DownloadTask

/** 离线缓存列表：进行中任务（进度条）+ 已完成条目（点击直接播本地 MP4，可删除）。 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DownloadsRoute(
    onOpenVideo: (String, Long) -> Unit,
    onBack: () -> Unit,
    viewModel: DownloadsViewModel = hiltViewModel(),
) {
    val entries by viewModel.entries.collectAsState()
    val tasks by viewModel.tasks.collectAsState()
    val colors = MaterialTheme.colorScheme

    LaunchedEffect(Unit) { viewModel.refresh() }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("离线缓存") },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "返回") } },
            )
        },
    ) { padding ->
        LazyColumn(
            modifier = Modifier.padding(padding).fillMaxSize(),
            contentPadding = PaddingValues(12.dp, 4.dp, 12.dp, 24.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            // 进行中的任务
            val downloading = tasks.filter { !it.finished }
            items(downloading, key = { "task_" + it.bvid + "_" + it.cid }) { task ->
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                    TaskCover(task.cover, progress = task.progress)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(task.title, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Spacer(Modifier.height(6.dp))
                        LinearProgressIndicator(progress = { task.progress }, modifier = Modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(2.dp)))
                        Spacer(Modifier.height(4.dp))
                        Text("${task.phase}  ${(task.progress * 100).toInt()}%", style = MaterialTheme.typography.labelSmall, color = colors.outline)
                    }
                }
            }
            // 已完成的缓存
            items(entries, key = { it.bvid + "_" + it.cid }) { entry ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth().clickable { onOpenVideo(entry.bvid, entry.cid) },
                ) {
                    Box(
                        Modifier
                            .width(140.dp)
                            .aspectRatio(16f / 10f)
                            .clip(RoundedCornerShape(8.dp))
                            .background(colors.surfaceVariant),
                    ) {
                        if (entry.cover.isNotBlank()) {
                            AsyncImage(model = entry.cover, contentDescription = entry.title, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                        }
                        Icon(
                            Icons.Rounded.PlayCircleOutline,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.align(Alignment.Center).size(32.dp).background(Color(0x66000000), RoundedCornerShape(16.dp)),
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(entry.title, style = MaterialTheme.typography.bodyMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        Spacer(Modifier.height(4.dp))
                        Text(entry.upName, style = MaterialTheme.typography.labelSmall, color = colors.outline, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Spacer(Modifier.height(4.dp))
                        Text(
                            listOfNotNull(
                                entry.qualityDesc.ifBlank { null },
                                formatSize(entry.sizeBytes),
                            ).joinToString(" · "),
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.outline,
                        )
                    }
                    IconButton(onClick = { viewModel.delete(entry) }) {
                        Icon(Icons.Rounded.DeleteOutline, contentDescription = "删除", tint = colors.onSurfaceVariant)
                    }
                }
            }
            if (downloading.isEmpty() && entries.isEmpty()) {
                item {
                    Text(
                        "暂无离线缓存\n\n在视频播放页点「缓存」即可离线（自动合成 MP4）",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.onSurfaceVariant,
                        lineHeight = 22.sp,
                        modifier = Modifier.padding(vertical = 48.dp).fillMaxWidth(),
                    )
                }
            }
        }
    }
}

@Composable
private fun TaskCover(cover: String, progress: Float) {
    val colors = MaterialTheme.colorScheme
    Box(
        Modifier
            .width(140.dp)
            .aspectRatio(16f / 10f)
            .clip(RoundedCornerShape(8.dp))
            .background(colors.surfaceVariant),
    ) {
        if (cover.isNotBlank()) {
            AsyncImage(model = cover, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize(), alpha = 0.5f)
        }
        LinearProgressIndicator(
            progress = { progress },
            modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(4.dp),
        )
    }
}

private fun formatSize(bytes: Long): String =
    when {
        bytes >= 1L shl 30 -> "%.1f GB".format(bytes.toDouble() / (1L shl 30))
        bytes >= 1L shl 20 -> "%.1f MB".format(bytes.toDouble() / (1L shl 20))
        bytes >= 1L shl 10 -> "%.0f KB".format(bytes.toDouble() / (1L shl 10))
        else -> "$bytes B"
    }
