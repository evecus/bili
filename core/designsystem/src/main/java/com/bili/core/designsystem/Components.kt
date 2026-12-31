package com.bili.core.designsystem

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PlayCircleOutline
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.bili.core.model.VideoCard

/** 官方 App 首页卡片：白底 8dp 圆角、16:11 封面（左下播放/弹幕、右下时长）、两行大标题、UP 行 + ⋮。 */
@Composable
fun VideoCardItem(
    card: VideoCard,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    onMore: (() -> Unit)? = null,
) {
    val colors = MaterialTheme.colorScheme
    Column(
        modifier
            .clip(RoundedCornerShape(8.dp))
            .background(colors.surface)
            .clickable(onClick = onClick),
    ) {
        Box(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 11f)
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
            // 左下：播放数 / 弹幕数（官方样式，白色图标 + 数量）
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier =
                    Modifier
                        .align(Alignment.BottomStart)
                        .padding(start = 8.dp, bottom = 6.dp),
            ) {
                Icon(
                    Icons.Rounded.PlayCircleOutline,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(15.dp),
                )
                Spacer(Modifier.width(3.dp))
                Text(
                    text = BiliFormat.count(card.play),
                    color = Color.White,
                    fontSize = 12.sp,
                )
                if (card.danmaku > 0) {
                    Spacer(Modifier.width(10.dp))
                    Icon(
                        Icons.Rounded.ChatBubbleOutline,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(14.dp),
                    )
                    Spacer(Modifier.width(3.dp))
                    Text(
                        text = BiliFormat.count(card.danmaku),
                        color = Color.White,
                        fontSize = 12.sp,
                    )
                }
            }
            // 右下：时长
            if (card.duration.isNotBlank()) {
                Text(
                    text = card.duration,
                    color = Color.White,
                    fontSize = 11.sp,
                    modifier =
                        Modifier
                            .align(Alignment.BottomEnd)
                            .padding(end = 7.dp, bottom = 6.dp)
                            .background(Color(0x99000000), RoundedCornerShape(4.dp))
                            .padding(horizontal = 5.dp, vertical = 2.dp),
                )
            }
        }
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(start = 10.dp, end = 6.dp, top = 10.dp, bottom = 8.dp),
        ) {
            Text(
                text = card.title,
                color = Color(0xFF212121),
                fontSize = 16.sp,
                lineHeight = 22.sp,
                maxLines = 2,
                minLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(9.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                // "UP" 描边徽章 + UP 名
                Text(
                    text = "UP",
                    color = colors.outline,
                    fontSize = 9.sp,
                    modifier =
                        Modifier
                            .border(1.dp, colors.outlineVariant, RoundedCornerShape(3.dp))
                            .padding(horizontal = 3.dp, vertical = 1.dp),
                )
                Text(
                    text = card.ownerName.ifBlank { "UP主" },
                    color = colors.outline,
                    fontSize = 13.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                if (onMore != null) {
                    IconButton(onClick = onMore, modifier = Modifier.size(26.dp)) {
                        Icon(
                            Icons.Rounded.MoreVert,
                            contentDescription = "更多",
                            tint = colors.outline,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }
        }
    }
}

enum class BiliBadgeType { SECONDARY, PRIMARY_OUTLINE, ERROR }

@Composable
fun BiliBadge(
    text: String,
    type: BiliBadgeType = BiliBadgeType.SECONDARY,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val bg =
        when (type) {
            BiliBadgeType.SECONDARY -> colors.secondaryContainer
            BiliBadgeType.PRIMARY_OUTLINE -> colors.primaryContainer
            BiliBadgeType.ERROR -> colors.errorContainer
        }
    val fg =
        when (type) {
            BiliBadgeType.SECONDARY -> colors.onSecondaryContainer
            BiliBadgeType.PRIMARY_OUTLINE -> colors.onPrimaryContainer
            BiliBadgeType.ERROR -> colors.onErrorContainer
        }
    Text(
        text = text,
        color = fg,
        fontSize = 10.sp,
        maxLines = 1,
        modifier =
            modifier
                .background(bg, RoundedCornerShape(4.dp))
                .padding(horizontal = 5.dp, vertical = 1.dp),
    )
}

/** 官方首页顶栏搜索胶囊：白底描边、44dp 高、圆角 22、显示默认热搜词。 */
@Composable
fun BiliSearchBar(
    hint: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier =
            modifier
                .height(44.dp)
                .clip(RoundedCornerShape(22.dp))
                .background(colors.surface)
                .border(1.dp, colors.outlineVariant, RoundedCornerShape(22.dp))
                .clickable(onClick = onClick)
                .padding(horizontal = 14.dp),
    ) {
        Icon(
            Icons.Rounded.Search,
            contentDescription = "搜索",
            tint = colors.outline,
            modifier = Modifier.size(22.dp),
        )
        Spacer(Modifier.width(10.dp))
        Text(
            text = hint.ifBlank { "搜索你感兴趣的内容" },
            style = MaterialTheme.typography.bodyLarge,
            color = colors.outline,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
fun CoverImage(
    url: String,
    contentDescription: String?,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier =
            modifier
                .clip(RoundedCornerShape(12.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant),
    ) {
        if (url.isNotBlank()) {
            AsyncImage(
                model = url,
                contentDescription = contentDescription,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}

@Composable
fun LoadingPanel(modifier: Modifier = Modifier) {
    Box(modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
        CircularProgressIndicator(modifier = Modifier.size(28.dp), strokeWidth = 2.dp)
    }
}

@Composable
fun ErrorPanel(
    message: String,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.fillMaxWidth().padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = message,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.error,
        )
        TextButton(onClick = onRetry) {
            Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text("重试")
        }
    }
}

object BiliFormat {
    fun count(value: Long): String =
        when {
            value >= 100_000_000 -> "%.1f亿".format(value / 100_000_000.0)
            value >= 10_000 -> "%.1f万".format(value / 10_000.0)
            else -> value.toString()
        }
}
