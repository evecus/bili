package com.bili.feature.dynamics

import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.ThumbUp
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.bili.core.designsystem.BiliFormat
import com.bili.core.model.DynamicItem

/** 对齐 PiliNara DynamicPanel：作者区 + 文本 + 图片/视频 + 转发块 + 互动 + 动作条；供动态页与 UP 主页复用。 */
@Composable
fun DynamicCard(
    item: DynamicItem,
    onOpenVideo: (String) -> Unit,
    onOpenMember: (Long) -> Unit = {},
) {
    val colors = MaterialTheme.colorScheme
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(colors.surfaceContainerLowest)
            .clickable(enabled = item.cardBvid.isNotBlank()) { onOpenVideo(item.cardBvid) },
    ) {
        // author_panel：40dp 头像 + 昵称 + 发布时间（点击进 UP 主页）
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier =
                Modifier
                    .padding(12.dp, 12.dp, 12.dp, 6.dp)
                    .clickable(enabled = item.mid != 0L) { onOpenMember(item.mid) },
        ) {
            if (item.authorFace.isNotBlank()) {
                AsyncImage(
                    model = item.authorFace,
                    contentDescription = item.authorName,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.size(40.dp).clip(CircleShape).background(colors.surfaceVariant),
                )
            } else {
                Box(Modifier.size(40.dp).clip(CircleShape).background(colors.surfaceVariant), contentAlignment = Alignment.Center) {
                    Icon(Icons.Rounded.AccountCircle, contentDescription = null, modifier = Modifier.size(30.dp))
                }
            }
            Spacer(Modifier.width(10.dp))
            Column {
                Text(item.authorName, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Medium)
                Text(item.pubTime, style = MaterialTheme.typography.labelSmall, color = colors.outline)
            }
        }
        if (item.text.isNotBlank()) {
            Text(
                item.text,
                style = MaterialTheme.typography.bodyMedium,
                maxLines = 6,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(12.dp, 0.dp, 12.dp, 4.dp),
            )
        }
        // 转发内容（forward_panel）：@原作者 + 原动态卡片
        item.orig?.let { orig ->
            Spacer(Modifier.height(6.dp))
            Column(
                Modifier
                    .fillMaxWidth()
                    .padding(12.dp, 0.dp, 12.dp, 0.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(colors.surfaceVariant)
                    .clickable(enabled = orig.cardBvid.isNotBlank()) { onOpenVideo(orig.cardBvid) }
                    .padding(10.dp),
            ) {
                Text(
                    "@${orig.authorName}: ${orig.text}",
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(6.dp))
                DynMedia(orig)
            }
        } ?: run { item.takeIf { it.cardBvid.isNotBlank() || it.images.isNotEmpty() }?.let { DynMedia(it, innerPadding = 12) } }
        // module_interaction：热门评论预览
        if (item.interaction.isNotBlank()) {
            Spacer(Modifier.height(6.dp))
            Text(
                item.interaction,
                style = MaterialTheme.typography.bodySmall,
                color = colors.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(12.dp, 0.dp, 12.dp, 0.dp),
            )
        }
        // action_panel：转发 / 评论 / 点赞
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 10.dp),
        ) {
            ActionStat(Icons.Rounded.Share, "转发", item.forwardCount, Modifier.weight(1f))
            ActionStat(Icons.Rounded.ChatBubbleOutline, "评论", item.commentCount, Modifier.weight(1f))
            ActionStat(Icons.Rounded.ThumbUp, "点赞", item.likeCount, Modifier.weight(1f))
        }
    }
}

/** video_panel / 图片宫格；innerPadding 为媒体区左右留白。 */
@Composable
private fun DynMedia(
    item: DynamicItem,
    innerPadding: Int = 0,
) {
    val colors = MaterialTheme.colorScheme
    if (item.cardCover.isNotBlank()) {
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = innerPadding.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(colors.surfaceVariant),
        ) {
            Box(Modifier.width(112.dp).aspectRatio(16f / 10f)) {
                AsyncImage(model = item.cardCover, contentDescription = item.cardTitle, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                if (item.cardDuration.isNotBlank()) {
                    Text(
                        item.cardDuration,
                        color = Color.White,
                        fontSize = 10.sp,
                        modifier = Modifier.align(Alignment.BottomEnd).padding(4.dp).background(Color(0x99000000), RoundedCornerShape(3.dp)).padding(horizontal = 4.dp, vertical = 1.dp),
                    )
                }
            }
            Column(Modifier.weight(1f).padding(8.dp)) {
                Text(item.cardTitle, style = MaterialTheme.typography.labelMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
        }
        Spacer(Modifier.height(if (innerPadding > 0) 8.dp else 0.dp))
    }
    // 图片宫格（draw.pictures）：1 张大图，多张三列
    if (item.images.isNotEmpty()) {
        Spacer(Modifier.height(4.dp))
        item.images.take(9).chunked(3).forEach { row ->
            Row(
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier.padding(horizontal = innerPadding.dp),
            ) {
                row.forEach { img ->
                    AsyncImage(
                        model = img,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier =
                            Modifier
                                .weight(1f)
                                .aspectRatio(1f)
                                .clip(RoundedCornerShape(8.dp))
                                .background(colors.surfaceVariant),
                    )
                }
                repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
            }
            Spacer(Modifier.height(4.dp))
        }
    }
}

@Composable
private fun ActionStat(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    count: Long,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = label, modifier = Modifier.size(16.dp), tint = colors.onSurfaceVariant)
        Spacer(Modifier.width(4.dp))
        Text(
            if (count > 0) BiliFormat.count(count) else label,
            fontSize = 12.sp,
            color = colors.onSurfaceVariant,
        )
    }
}
