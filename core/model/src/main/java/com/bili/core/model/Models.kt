package com.bili.core.model

/** 统一视频卡片，抹平推荐/热门/排行/搜索/历史等接口的字段差异。 */
data class VideoCard(
    val bvid: String,
    val aid: Long = 0L,
    val title: String,
    val pic: String = "",
    val duration: String = "",
    val durationSeconds: Long = 0L,
    val pubdate: Long = 0L,
    val ownerMid: Long = 0L,
    val ownerName: String = "",
    val ownerFace: String = "",
    val play: Long = 0L,
    val danmaku: Long = 0L,
    val rcmdReason: String? = null,
    val tag: String? = null,
)

data class Owner(
    val mid: Long = 0L,
    val name: String = "",
    val face: String = "",
)

data class VideoStat(
    val view: Long = 0L,
    val danmaku: Long = 0L,
    val reply: Long = 0L,
    val like: Long = 0L,
    val coin: Long = 0L,
    val favorite: Long = 0L,
    val share: Long = 0L,
)

data class VideoPage(
    val cid: Long,
    val page: Int,
    val part: String,
    val duration: Long = 0L,
)

data class VideoDetail(
    val bvid: String,
    val aid: Long,
    val cid: Long,
    val title: String,
    val desc: String = "",
    val pic: String = "",
    val duration: Long = 0L,
    val pubdate: Long = 0L,
    val tname: String = "",
    val owner: Owner = Owner(),
    val stat: VideoStat = VideoStat(),
    val pages: List<VideoPage> = emptyList(),
    val related: List<VideoCard> = emptyList(),
    val dynamicId: Long = 0L,
)

/** 视频章节分段（x/player/wbi/v2 view_points），毫秒区间。 */
data class ChapterSegment(
    val fromMs: Long = 0L,
    val toMs: Long = 0L,
    val title: String = "",
)

data class MediaTrack(
    val id: Long,
    val baseUrl: String,
    val backupUrls: List<String> = emptyList(),
    val bandwidth: Long = 0L,
    val mimeType: String = "",
    val codecs: String = "",
    val width: Int = 0,
    val height: Int = 0,
    val frameRate: String = "",
)

data class DashStream(
    val videos: List<MediaTrack> = emptyList(),
    val audios: List<MediaTrack> = emptyList(),
)

data class SubtitleTrack(
    val lan: String,
    val lanDoc: String,
    val subtitleUrl: String,
)

data class SubtitleCue(
    val fromMs: Long,
    val toMs: Long,
    val text: String,
)

data class PlaybackInfo(
    val dash: DashStream? = null,
    val durlUrls: List<String> = emptyList(),
    val subtitles: List<SubtitleTrack> = emptyList(),
    val quality: Int = 0,
    val format: String = "",
    val message: String = "",
)

data class DanmakuItem(
    val timeMs: Long,
    val mode: Int = 1, // 1 滚动 4 底部 5 顶部
    val fontSize: Int = 25,
    val color: Int = 0xFFFFFF,
    val content: String,
    val sendTimeMs: Long = 0L,
)

data class DanmakuConfig(
    val enabled: Boolean = true,
    val opacity: Float = 1f,
    val scale: Float = 1f,
    val lines: Int = 3,
    val topMargin: Int = 0, // dp
    val speed: Float = 1f,
    val blockWords: Set<String> = emptySet(),
)

data class CommentContent(
    val message: String = "",
    val emotes: Map<String, String> = emptyMap(),
)

data class CommentItem(
    val rpid: Long,
    val mid: Long = 0L,
    val name: String = "",
    val face: String = "",
    val level: Int = 0,
    val content: CommentContent = CommentContent(),
    val like: Long = 0L,
    val replyCount: Int = 0,
    val timeText: String = "",
    val isUpLiked: Boolean = false,
    val location: String = "",
    val noComment: String = "",
    val replies: List<CommentItem> = emptyList(),
)

data class PageResult<T>(
    val items: List<T>,
    val hasMore: Boolean,
    val nextPage: Int,
)

data class QrCodeInfo(
    val url: String,
    val authCode: String,
)

enum class QrLoginState {
    WAITING, SCANNED, CONFIRMED, EXPIRED, ERROR
}

data class AccountInfo(
    val mid: Long = 0L,
    val name: String = "",
    val face: String = "",
    val level: Int = 0,
    val isLogin: Boolean = false,
    val coinBalance: Float = 0f,
    val currentExp: Long = 0L,
    val nextExp: Long = 0L,
    val vipStatus: Int = 0,
) {
    val isVip: Boolean get() = vipStatus > 0
    val expProgress: Float get() = if (nextExp > 0) (currentExp.toFloat() / nextExp).coerceIn(0f, 1f) else 0f
}

data class FavFolder(
    val id: Long,
    val title: String,
    val count: Int = 0,
    val cover: String = "",
)

data class DynamicItem(
    val id: String = "",
    val mid: Long = 0L,
    val authorName: String = "",
    val authorFace: String = "",
    val pubTime: String = "",
    val text: String = "",
    val cardTitle: String = "",
    val cardCover: String = "",
    val cardBvid: String = "",
    val cardDuration: String = "",
    val images: List<String> = emptyList(),
    val forwardCount: Long = 0L,
    val commentCount: Long = 0L,
    val likeCount: Long = 0L,
    val interaction: String = "",
    val orig: DynamicItem? = null,
)

/** 动态页顶部关注 UP 列表项（portal.up_list）。 */
data class DynUp(
    val mid: Long = 0L,
    val uname: String = "",
    val face: String = "",
    val hasUpdate: Boolean = false,
)

/** 我的页用户统计（/x/web-interface/nav/stat）。 */
data class UserStat(
    val following: Long = 0L,
    val follower: Long = 0L,
    val dynamicCount: Long = 0L,
)

data class DynamicPage(
    val items: List<DynamicItem> = emptyList(),
    val offset: String = "",
    val hasMore: Boolean = false,
)

// ==================== 直播 ====================

/** 直播卡片（second/getList）。 */
data class LiveRoom(
    val roomId: Long = 0,
    val uid: Long = 0,
    val title: String = "",
    val uname: String = "",
    val face: String = "",
    val cover: String = "",
    val areaName: String = "",
    val parentAreaName: String = "",
    val watchedText: String = "",
)

/** 直播一级分区。 */
data class LiveArea(
    val id: Long = 0,
    val name: String = "",
)

/** 直播清晰度描述。 */
data class LiveQuality(
    val qn: Int = 0,
    val desc: String = "",
)

/** 直播流信息（getRoomPlayInfo v2），urls 按 HLS ts → HLS fmp4 → FLV、avc 优先排序。 */
data class LiveStreamInfo(
    val roomId: Long = 0,
    val liveStatus: Int = 0,
    val urls: List<String> = emptyList(),
    val currentQn: Int = 0,
    val acceptQns: List<Int> = emptyList(),
    val qnDescs: List<LiveQuality> = emptyList(),
)

/** 直播间信息（getH5InfoByRoom）。 */
data class LiveRoomInfo(
    val title: String = "",
    val uname: String = "",
    val face: String = "",
    val areaName: String = "",
    val liveStatus: Int = 0,
    val watchedText: String = "",
)

// ==================== UP 主主页 ====================

/** UP 主资料（/x/space/wbi/acc/info）。 */
data class MemberInfo(
    val mid: Long = 0L,
    val name: String = "",
    val face: String = "",
    val sign: String = "",
    val level: Int = 0,
    val officialTitle: String = "",
    val isVip: Boolean = false,
    val vipLabel: String = "",
    val isFollowed: Boolean = false,
    val topPhoto: String = "",
)

/** UP 主统计（/x/web-interface/card）：粉丝/关注/获赞/投稿数。 */
data class MemberStats(
    val following: Long = 0L,
    val follower: Long = 0L,
    val likeNum: Long = 0L,
    val archiveCount: Long = 0L,
)

/** UP 主投稿视频（/x/space/wbi/arc/search vlist）。 */
data class MemberArc(
    val bvid: String = "",
    val title: String = "",
    val pic: String = "",
    val pubdate: Long = 0L,
    val play: Long = 0L,
    val danmaku: Long = 0L,
    val length: String = "",
)

// ==================== 离线缓存 ====================

/** 已完成的缓存条目元数据（持久化到 cache/{bvid}_{cid}/entry.json）。 */
@kotlinx.serialization.Serializable
data class DownloadEntry(
    val bvid: String = "",
    val cid: Long = 0L,
    val aid: Long = 0L,
    val title: String = "",
    val cover: String = "",
    val upName: String = "",
    val qualityDesc: String = "",
    val durationMs: Long = 0L,
    val sizeBytes: Long = 0L,
    val savedAt: Long = 0L,
    val filePath: String = "",
    val danmakuPath: String = "",
)

/** 进行中的缓存任务状态（仅内存）。 */
data class DownloadTask(
    val bvid: String = "",
    val cid: Long = 0L,
    val title: String = "",
    val cover: String = "",
    val progress: Float = 0f,
    val phase: String = "",
    val finished: Boolean = false,
    val error: String? = null,
)
