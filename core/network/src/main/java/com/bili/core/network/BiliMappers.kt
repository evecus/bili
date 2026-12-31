package com.bili.core.network

import com.bili.core.model.AccountInfo
import com.bili.core.model.ChapterSegment
import com.bili.core.model.CommentContent
import com.bili.core.model.CommentItem
import com.bili.core.model.DanmakuItem
import com.bili.core.model.DashStream
import com.bili.core.model.FavFolder
import com.bili.core.model.MediaTrack
import com.bili.core.model.Owner
import com.bili.core.model.PlaybackInfo
import com.bili.core.model.SubtitleTrack
import com.bili.core.model.VideoCard
import com.bili.core.model.VideoDetail
import com.bili.core.model.VideoPage
import com.bili.core.model.VideoStat
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.longOrNull

fun JsonObject.toVideoCard(): VideoCard {
    val stat = obj("stat")
    val owner = obj("owner")
    val reason = obj("rcmd_reason")
    val durationRaw = this["duration"]
    val durationSeconds =
        when {
            (durationRaw as? kotlinx.serialization.json.JsonPrimitive)?.longOrNull != null -> int("duration").toLong()
            else -> parseDurationSeconds(str("duration", str("length")))
        }
    return VideoCard(
        bvid = str("bvid"),
        aid = long("aid", long("id", long("avid"))),
        title = str("title"),
        pic = BiliImages.cover(str("pic", str("cover"))),
        duration = str("duration", str("length")),
        durationSeconds = durationSeconds,
        pubdate = long("pubdate", long("create_time", long("release_time"))),
        ownerMid = owner?.long("mid", long("mid")) ?: long("mid"),
        ownerName = owner?.str("name", str("author")) ?: str("author", str("uname")),
        ownerFace = BiliImages.avatar(owner?.str("face", str("avatar")) ?: str("face", str("avatar"))),
        play = stat?.long("view", long("play")) ?: long("play"),
        danmaku = stat?.long("danmaku", long("video_review")) ?: long("video_review", long("danmaku")),
        rcmdReason = reason?.str("content")?.takeIf { it.isNotBlank() },
    )
}

fun JsonArray.toVideoCards(): List<VideoCard> =
    mapNotNull { (it as? JsonObject)?.toVideoCard()?.takeIf { card -> card.bvid.isNotBlank() || card.title.isNotBlank() } }

fun JsonObject.toVideoDetail(): VideoDetail {
    val owner = obj("owner") ?: JsonObject(emptyMap())
    val stat = obj("stat") ?: JsonObject(emptyMap())
    val pages = arr("pages").mapNotNull { it as? JsonObject }.map {
        VideoPage(
            cid = it.long("cid"),
            page = it.int("page"),
            part = it.str("part"),
            duration = it.long("duration"),
        )
    }
    return VideoDetail(
        bvid = str("bvid"),
        aid = long("aid"),
        cid = long("cid", pages.firstOrNull()?.cid ?: 0L),
        title = str("title"),
        desc = str("desc"),
        pic = BiliImages.cover(str("pic")),
        duration = long("duration"),
        pubdate = long("pubdate"),
        tname = str("tname"),
        owner = Owner(owner.long("mid"), owner.str("name"), BiliImages.avatar(owner.str("face"))),
        stat =
            VideoStat(
                view = stat.long("view"),
                danmaku = stat.long("danmaku"),
                reply = stat.long("reply"),
                like = stat.long("like"),
                coin = stat.long("coin"),
                favorite = stat.long("favorite"),
                share = stat.long("share"),
            ),
        pages = pages,
        related = arr("related").toVideoCards(),
        dynamicId = long("dynamic_id", long("dyn_id")),
    )
}

/** 章节分段（x/player/wbi/v2 的 view_points）。 */
fun JsonObject.toViewPoints(): List<ChapterSegment> =
    arr("view_points").mapNotNull { el ->
        val o = el as? JsonObject ?: return@mapNotNull null
        val from = o.double("from")
        val to = o.double("to")
        val title = o.str("content")
        if (to <= from || title.isBlank()) null else ChapterSegment((from * 1000).toLong(), (to * 1000).toLong(), title)
    }

/**
 * B 站 CDN（upos/akamai/mirror 直链）全部支持 https，但 playurl 的 durl 与
 * dash 流地址可能返回 `http://` 明文，而 App 禁止 cleartext（usesCleartextTraffic=false），
 * 会直接导致 ExoPlayer 网络错误黑屏。统一归一化为 https。
 */
private fun fixUrl(url: String): String =
    if (url.startsWith("http://")) "https://" + url.removePrefix("http://") else url

/**
 * durl 主链常被分配到 PCDN 边缘节点（如 edge.xxx.cn 非标准端口），对 UA 敏感且经常 403；
 * backup_url 中才是稳定的 bilivideo.com 正规 CDN。合并主链与备链后，正规域名优先、保持相对顺序。
 */
private fun isStableCdn(url: String): Boolean =
    runCatching {
        val host = java.net.URI(url).host ?: return@runCatching false
        host == "bilivideo.com" || host.endsWith(".bilivideo.com") ||
            host == "bilibili.com" || host.endsWith(".bilibili.com") ||
            host == "akamaized.net" || host.endsWith(".akamaized.net")
    }.getOrDefault(false)

fun JsonObject.toPlaybackInfo(): PlaybackInfo {
    val dashObj = obj("dash")
    val dash =
        dashObj?.let {
            DashStream(
                videos = it.arr("video").mapNotNull { track -> (track as? JsonObject)?.toMediaTrack() },
                audios = it.arr("audio").mapNotNull { track -> (track as? JsonObject)?.toMediaTrack() },
            )
        }
    val durls =
        arr("durl").mapNotNull { it as? JsonObject }.flatMap { o ->
            val backups =
                (o.arr("backupUrl").mapNotNull { (it as? JsonPrimitive)?.contentOrNull } +
                    o.arr("backup_url").mapNotNull { (it as? JsonPrimitive)?.contentOrNull })
                    .map(::fixUrl)
            val main = o.str("url")?.takeIf(String::isNotBlank)?.let(::fixUrl)
            backups + listOfNotNull(main)
        }
    return PlaybackInfo(
        dash = dash,
        durlUrls = durls.sortedByDescending(::isStableCdn),
        quality = int("quality"),
        format = str("format"),
        message = str("message"),
    )
}

private fun JsonObject.toMediaTrack(): MediaTrack =
    MediaTrack(
        id = long("id"),
        baseUrl = fixUrl(str("baseUrl", str("base_url"))),
        backupUrls = (arr("backupUrl").mapNotNull { (it as? JsonPrimitive)?.contentOrNull } +
            arr("backup_url").mapNotNull { (it as? JsonPrimitive)?.contentOrNull }).map(::fixUrl),
        bandwidth = long("bandwidth"),
        mimeType = str("mimeType", str("mime_type")),
        codecs = str("codecs"),
        width = int("width"),
        height = int("height"),
        frameRate = str("frameRate", str("frame_rate")),
    )

fun JsonObject.toSubtitleTracks(): List<SubtitleTrack> {
    val root = obj("subtitle") ?: this
    return root.arr("subtitles").mapNotNull { item ->
        val o = item as? JsonObject ?: return@mapNotNull null
        val url = o.str("subtitle_url").ifBlank { o.str("url") }
        if (url.isBlank()) return@mapNotNull null
        SubtitleTrack(
            lan = o.str("lan"),
            lanDoc = o.str("lan_doc", o.str("lan")),
            subtitleUrl = if (url.startsWith("//")) "https:$url" else url,
        )
    }
}

fun JsonObject.toCommentItem(): CommentItem {
    val member = obj("member") ?: JsonObject(emptyMap())
    val content = obj("content") ?: JsonObject(emptyMap())
    val control = obj("reply_control")
    val emotes = content.obj("emote")?.let { e ->
        e.entries.mapNotNull { (k, v) ->
            val url = (v as? JsonObject)?.str("url") ?: return@mapNotNull null
            k to url
        }.toMap()
    } ?: emptyMap()
    // 官方样式评论序号（reply_control.no_comment，数字或 "NO.x" 字符串）
    val noRaw = control?.get("no_comment")
    val noComment =
        when (val primitive = noRaw as? JsonPrimitive) {
            null -> ""
            else ->
                when {
                    primitive.content.toLongOrNull() != null -> "NO.%06d".format(primitive.content.toLongOrNull()!!)
                    primitive.content.startsWith("NO") -> primitive.content
                    else -> ""
                }
        }
    return CommentItem(
        rpid = long("rpid"),
        mid = member.long("mid"),
        name = member.str("uname"),
        face = BiliImages.avatar(member.str("face")),
        level = member.obj("level_info")?.int("current_level") ?: 0,
        content = CommentContent(content.str("message"), emotes),
        like = long("like"),
        replyCount = int("rcount"),
        timeText = formatRelativeTime(long("ctime")),
        isUpLiked = bool("is_up_liked", bool("up_like")),
        location = control?.str("location")?.removePrefix("IP属地：").orEmpty(),
        noComment = noComment,
        replies = arr("replies").mapNotNull { (it as? JsonObject)?.toCommentItem() },
    )
}

fun JsonObject.toAccountInfo(): AccountInfo =
    AccountInfo(
        mid = long("mid"),
        name = str("uname"),
        face = BiliImages.avatar(str("face")),
        level = int("level", obj("level_info")?.int("current_level") ?: 0),
        isLogin = bool("isLogin"),
        coinBalance = double("money").toFloat(),
        currentExp = obj("level_info")?.long("current_exp") ?: 0L,
        nextExp = obj("level_info")?.long("next_exp") ?: 0L,
        vipStatus = int("vipStatus"),
    )

fun JsonObject.toFavFolder(): FavFolder =
    FavFolder(
        id = long("id"),
        title = str("title"),
        count = int("media_count"),
        cover = BiliImages.cover(str("cover")),
    )

fun parseDanmakuXml(xml: String): List<DanmakuItem> {
    val regex = Regex("""<d\s+p="([^"]*)"\s*>([\s\S]*?)</d>""")
    return regex.findAll(xml).mapNotNull { m ->
        val parts = m.groupValues[1].split(',')
        if (parts.size < 4) return@mapNotNull null
        val timeSec = parts[0].toDoubleOrNull() ?: return@mapNotNull null
        val mode = parts[1].toIntOrNull() ?: 1
        val size = parts[2].toIntOrNull() ?: 25
        val color = parts[3].toLongOrNull()?.toInt() ?: 0xFFFFFF
        val sendTime = parts.getOrNull(4)?.toLongOrNull() ?: 0L
        DanmakuItem(
            timeMs = (timeSec * 1000).toLong(),
            mode = mode,
            fontSize = size,
            color = color,
            content = decodeXmlEntities(m.groupValues[2]),
            sendTimeMs = sendTime * 1000L,
        )
    }.toList()
}

private fun decodeXmlEntities(raw: String): String =
    raw.replace("&quot;", "\"")
        .replace("&apos;", "'")
        .replace("&lt;", "<")
        .replace("&gt;", ">")
        .replace("&amp;", "&")

private fun parseDurationSeconds(raw: String): Long {
    if (raw.isBlank()) return 0L
    val parts = raw.split(':').mapNotNull { it.toLongOrNull() }
    return when (parts.size) {
        1 -> parts[0]
        2 -> parts[0] * 60 + parts[1]
        3 -> parts[0] * 3600 + parts[1] * 60 + parts[2]
        else -> 0L
    }
}

private fun formatRelativeTime(epochSec: Long): String {
    if (epochSec <= 0L) return ""
    val diff = System.currentTimeMillis() / 1000 - epochSec
    return when {
        diff < 60 -> "刚刚"
        diff < 3600 -> "${diff / 60}分钟前"
        diff < 86400 -> "${diff / 3600}小时前"
        diff < 86400 * 30 -> "${diff / 86400}天前"
        else -> java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.CHINA)
            .format(java.util.Date(epochSec * 1000L))
    }
}
