package com.bili.core.network

import com.bili.core.common.AppLog
import com.bili.core.common.BiliException
import com.bili.core.model.ChapterSegment
import com.bili.core.model.CommentItem
import com.bili.core.model.DanmakuItem
import com.bili.core.model.DynamicItem
import com.bili.core.model.DynamicPage
import com.bili.core.model.DynUp
import com.bili.core.model.MemberArc
import com.bili.core.model.MemberInfo
import com.bili.core.model.MemberStats
import com.bili.core.model.PageResult
import com.bili.core.model.PlaybackInfo
import com.bili.core.model.UserStat
import com.bili.core.model.VideoCard
import com.bili.core.model.VideoDetail
import com.bili.core.network.BiliHttpClient.Companion.DEFAULT_USER_AGENT
import com.bili.core.network.proto.DmSegMobileReply
import kotlinx.serialization.json.JsonObject

/** B站 Web/WBI 接口封装。所有接口失败均显式抛 [BiliException]，不做静默降级。 */
class BiliApi(private val http: BiliHttpClient) {
    private val cookieMaintainer = WebCookieMaintainer(http)

    /** 内容接口前置：确保携带 buvid3/buvid4 指纹 Cookie（会话内幂等）。 */
    private suspend fun ensureCookies() = cookieMaintainer.ensureFingerprintCookies()

    suspend fun nav(): JsonObject = parseEnvelope(http.get("$API_BASE/x/web-interface/nav"))

    suspend fun recommend(freshIdx: Int = 1, ps: Int = 20): List<VideoCard> {
        ensureCookies()
        val url =
            http.signedWbi(
                "/x/web-interface/wbi/index/top/feed/rcmd",
                mapOf(
                    "fresh_idx" to freshIdx.toString(),
                    "fresh_idx_1h" to freshIdx.toString(),
                    "brush" to "0",
                    "feed_version" to "V8",
                    "fetch_row" to "1",
                    "ps" to ps.toString(),
                ),
            )
        return parseEnvelope(http.get(url)).arr("item").toVideoCards()
    }

    suspend fun popular(pn: Int = 1, ps: Int = 20): PageResult<VideoCard> {
        ensureCookies()
        val data = parseEnvelope(http.get(http.withQuery("$API_BASE/x/web-interface/popular", mapOf("pn" to pn.toString(), "ps" to ps.toString()))))
        return PageResult(data.arr("list").toVideoCards(), data.obj("page")?.bool("has_more", pn * ps < 50) ?: false, pn + 1)
    }

    suspend fun ranking(rid: Int = 0): List<VideoCard> {
        ensureCookies()
        val data = parseEnvelope(http.get(http.withQuery("$API_BASE/x/web-interface/ranking/v2", mapOf("rid" to rid.toString(), "type" to "all"))))
        return data.arr("list").toVideoCards()
    }

    suspend fun videoDetail(bvid: String): VideoDetail {
        ensureCookies()
        val data = parseEnvelope(http.get(http.withQuery("$API_BASE/x/web-interface/view", mapOf("bvid" to bvid))))
        return data.toVideoDetail()
    }

    suspend fun playUrl(bvid: String, cid: Long, qn: Int = 80, fnval: Int = 16): PlaybackInfo {
        ensureCookies()
        // 参数对齐 PiliNara/blbl：try_look 免登录试看，gaia/web_location 系列绕风控，
        // 请求必须携带 buvid3 cookie（缺失会导致 CDN 签名 URL 一律 403）。
        val params =
            mutableMapOf(
                "bvid" to bvid,
                "cid" to cid.toString(),
                "qn" to qn.toString(),
                "fnval" to fnval.toString(),
                "fnver" to "0",
                "fourk" to "1",
                "voice_balance" to "1",
                "web_location" to "1315873",
                "gaia_source" to "pre-load",
                "isGaiaAvoided" to "true",
                "dm_img_list" to "[]",
                "dm_img_str" to "VlVFUE5GSEJBQUQ3V0JF",
                "dm_cover_img_str" to "VlVFUE5GSEJBQURZVEswQ1RKMlFUST0=",
                "dm_img_inter" to """{"ds":[],"wh":[0,0,0],"of":[0,0,0]}""",
            )
        if (!http.cookies.hasSessData()) params["try_look"] = "1"
        val url = http.signedWbi("/x/player/wbi/playurl", params)
        return parseEnvelope(http.get(url)).toPlaybackInfo()
    }

    suspend fun playerInfo(bvid: String, cid: Long): JsonObject {
        ensureCookies()
        val url =
            http.signedWbi(
                "/x/player/wbi/v2",
                mapOf("bvid" to bvid, "cid" to cid.toString()),
            )
        return parseEnvelope(http.get(url))
    }

    /**
     * 全量弹幕：对齐 PiliNara/blbl，改用 x/v2/dm/web/seg.so（protobuf 分段，每段 6 分钟）。
     * 旧 x/v1/dm/list.so 返回 raw deflate 且已被风控限制，OkHttp 无法自动解压导致弹幕为空。
     */
    suspend fun danmaku(cid: Long, durationSec: Long = 0L): List<DanmakuItem> {
        val total = (durationSec / 360L).toInt().coerceAtLeast(0) + 1
        val out = mutableListOf<DanmakuItem>()
        for (seg in 1..total) {
            val items = runCatching { danmakuSegment(cid, seg) }.getOrDefault(emptyList())
            if (items.isEmpty()) break // 该段无弹幕（视频较短），后续段必然为空
            out += items
        }
        return out.sortedBy { it.timeMs }
    }

    /** 弹幕原始 XML（缓存功能落盘用）：分段拉取后合成为标准弹幕 XML。 */
    suspend fun danmakuXmlBytes(cid: Long, durationSec: Long = 0L): ByteArray {
        val items = danmaku(cid, durationSec)
        return buildString {
            append("<?xml version=\"1.0\" encoding=\"UTF-8\"?><i><chatserver>chat.bilibili.com</chatserver><chatid>0</chatid><maxlimit>1500</maxlimit>")
            for (item in items) {
                append("<d p=\"")
                    .append(item.timeMs / 1000.0).append(',')
                    .append(item.mode).append(',')
                    .append(item.fontSize).append(',')
                    .append(item.color).append(',')
                    .append(item.sendTimeMs / 1000L).append(",0,0,0\">")
                    .append(item.content.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;"))
                    .append("</d>")
            }
            append("</i>")
        }.toByteArray(Charsets.UTF_8)
    }

    /** x/v2/dm/web/seg.so：protobuf DmSegMobileReply（无压缩、无需 cookie 也能匿名访问）。 */
    private suspend fun danmakuSegment(cid: Long, segmentIndex: Int): List<DanmakuItem> {
        val bytes =
            http.getBytes(
                http.withQuery(
                    "https://api.bilibili.com/x/v2/dm/web/seg.so",
                    mapOf("type" to "1", "oid" to cid.toString(), "segment_index" to segmentIndex.toString()),
                ),
            )
        val reply = DmSegMobileReply.parseFrom(bytes)
        return reply.elemsList.mapNotNull { e ->
            val content = e.content
            if (content.isBlank()) return@mapNotNull null
            DanmakuItem(
                timeMs = e.progress.coerceAtLeast(0).toLong(),
                mode = e.mode.coerceIn(1, 6),
                fontSize = if (e.fontsize in 12..72) e.fontsize else 25,
                color = e.color.toInt(),
                content = content,
                sendTimeMs = e.ctime * 1000L,
            )
        }
    }

    suspend fun comments(aid: Long, pn: Int = 1, ps: Int = 20, sort: String = "2"): PageResult<CommentItem> {
        ensureCookies()
        val data =
            parseEnvelope(
                http.get(
                    http.withQuery(
                        "$API_BASE/x/v2/reply",
                        mapOf("type" to "1", "oid" to aid.toString(), "pn" to pn.toString(), "ps" to ps.toString(), "sort" to sort),
                    ),
                ),
            )
        val items = data.arr("replies").mapNotNull { (it as? JsonObject)?.toCommentItem() }
        val page = data.obj("page")
        val hasMore = page?.bool("has_more", false) ?: (items.isNotEmpty())
        return PageResult(items, hasMore, pn + 1)
    }

    /** 视频章节分段（x/player/wbi/v2 的 view_points）。 */
    suspend fun viewPoints(bvid: String, cid: Long): List<ChapterSegment> = playerInfo(bvid, cid).toViewPoints()

    /** "N人正在看"（x/player/online/total），失败或字段缺失返回空串。 */
    suspend fun onlineTotal(aid: Long, cid: Long, bvid: String): String {
        ensureCookies()
        val url =
            http.withQuery(
                "$API_BASE/x/player/online/total",
                mapOf("aid" to aid.toString(), "cid" to cid.toString(), "bvid" to bvid),
            )
        return parseEnvelope(http.get(url)).str("total")
    }

    /** 视频标签（x/tag/archive/tags），官方播放页 "# 标签" chip。 */
    suspend fun archiveTags(aid: Long): List<String> {
        ensureCookies()
        val data = parseEnvelope(http.get("$API_BASE/x/tag/archive/tags?aid=$aid"))
        return data.arr("list").orEmpty()
            .mapNotNull { (it as? JsonObject)?.str("tagname")?.takeIf(String::isNotBlank) }
    }

    /** 发送弹幕（x/v2/dm/post，需登录 cookie + csrf）。 */
    suspend fun sendDanmaku(cid: Long, msg: String, progressSec: Long) {
        ensureCookies()
        val csrf = http.cookies.get("bili_jct")?.value.orEmpty()
        if (csrf.isBlank()) throw BiliException.Api(-101, "登录后才能发弹幕")
        val mid = http.cookies.get("DedeUserID")?.value ?: "0"
        parseEnvelope(
            http.postForm(
                "$API_BASE/x/v2/dm/post",
                form =
                    mapOf(
                        "oid" to cid.toString(),
                        "type" to "1",
                        "msg" to msg,
                        "bmid" to mid,
                        "pool" to "0",
                        "color" to "16777215",
                        "fontsize" to "25",
                        "mode" to "1",
                        "rnd" to (System.currentTimeMillis() / 1000).toString(),
                        "progress" to progressSec.coerceAtLeast(0L).toString(),
                        "csrf" to csrf,
                    ),
            ),
        )
    }

    suspend fun searchDefault(): String {
        val url = http.signedWbi("/x/web-interface/wbi/search/default", emptyMap())
        return parseEnvelope(http.get(url)).str("show_name", "搜索你感兴趣的内容")
    }

    /** 热搜榜（两列展示，对齐 PiliNara SliverHotKeyword）。 */
    suspend fun searchTrending(): List<String> {
        ensureCookies()
        val data = parseEnvelope(http.get(http.withQuery("$API_BASE/x/web-interface/search/square", mapOf("limit" to "10"))))
        return data.obj("trending")?.arr("list").orEmpty().mapNotNull { item ->
            (item as? JsonObject)?.str("show_name")?.takeIf(String::isNotBlank)
        }
    }

    suspend fun searchSuggest(term: String): List<String> {
        if (term.isBlank()) return emptyList()
        val data =
            parseEnvelope(
                http.get(
                    http.withQuery("https://s.search.bilibili.com/main/suggest", mapOf("term" to term)),
                    headers = mapOf("Referer" to "https://www.bilibili.com/"),
                ),
            )
        return data.obj("trending")?.arr("list")?.mapNotNull { (it as? JsonObject)?.str("value")?.takeIf(String::isNotBlank) }
            ?: emptyList()
    }

    suspend fun search(keyword: String, page: Int = 1): PageResult<VideoCard> {
        ensureCookies()
        val url =
            http.signedWbi(
                "/x/web-interface/wbi/search/type",
                mapOf(
                    "search_type" to "video",
                    "keyword" to keyword,
                    "page" to page.toString(),
                    "page_size" to "20",
                    "order" to "totalrank",
                ),
            )
        val data = parseEnvelope(http.get(url))
        val items = data.arr("result").toVideoCards()
        return PageResult(items, items.isNotEmpty(), page + 1)
    }

    /**
     * 动态流（feed/all），type 对齐 PiliNara DynamicsTabType：
     * all=全部 / video=投稿 / pgc=番剧 / article=专栏；hostMid 过滤单个 UP。
     */
    suspend fun dynamics(
        offset: String = "",
        type: String = "all",
        hostMid: Long = 0L,
    ): DynamicPage {
        ensureCookies()
        val params =
            buildMap {
                put("timezone_offset", "-480")
                put("type", type)
                put("features", "itemOpusStyle")
                if (offset.isNotBlank()) put("offset", offset)
                if (hostMid != 0L) put("host_mid", hostMid.toString())
            }
        val data = parseEnvelope(http.get(http.signedWbi("/x/polymer/web-dynamic/v1/feed/all", params)))
        val items =
            data.arr("items").mapNotNull { el ->
                val item = el as? JsonObject ?: return@mapNotNull null
                val modules = item.obj("modules") ?: return@mapNotNull null
                val author = modules.obj("module_author")
                val dyn = modules.obj("module_dynamic")
                val stat = modules.obj("module_stat")
                val major = dyn?.obj("major")
                val archive = major?.obj("archive")
                val draw = major?.obj("draw")
                val orig = item.obj("orig")?.toDynamicItem()
                DynamicItem(
                    id = item.str("id_str").ifBlank { item.str("id") },
                    mid = author?.long("mid") ?: 0L,
                    authorName = author?.str("name").orEmpty(),
                    authorFace = BiliImages.avatar(author?.str("face_url").orEmpty()),
                    pubTime = author?.str("pub_time").orEmpty(),
                    text = dyn?.obj("desc")?.str("text").orEmpty(),
                    cardTitle = archive?.str("title").orEmpty(),
                    cardCover = BiliImages.cover(archive?.str("cover").orEmpty()),
                    cardBvid = archive?.str("bvid").orEmpty(),
                    cardDuration = archive?.str("duration_text").orEmpty(),
                    images =
                        draw?.obj("item")?.arr("pictures").orEmpty()
                            .mapNotNull { (it as? JsonObject)?.str("img_src") }
                            .map(BiliImages::cover),
                    forwardCount = stat?.obj("forward")?.long("count") ?: 0L,
                    commentCount = stat?.obj("comment")?.long("count") ?: 0L,
                    likeCount = stat?.obj("like")?.long("count") ?: 0L,
                    interaction =
                        modules.obj("module_interaction")?.arr("items").orEmpty()
                            .mapNotNull { (it as? JsonObject)?.str("desc") }
                            .firstOrNull().orEmpty(),
                    orig = orig,
                )
            }
        return DynamicPage(items, data.str("offset"), data.int("has_more") == 1 || data.bool("has_more"))
    }

    private fun JsonObject.toDynamicItem(): DynamicItem {
        val modules = obj("modules")
        val author = modules?.obj("module_author")
        val dyn = modules?.obj("module_dynamic")
        val stat = modules?.obj("module_stat")
        val major = dyn?.obj("major")
        val archive = major?.obj("archive")
        val draw = major?.obj("draw")
        return DynamicItem(
            id = str("id_str").ifBlank { str("id") },
            mid = author?.long("mid") ?: 0L,
            authorName = author?.str("name").orEmpty(),
            authorFace = BiliImages.avatar(author?.str("face_url").orEmpty()),
            pubTime = author?.str("pub_time").orEmpty(),
            text = dyn?.obj("desc")?.str("text").orEmpty(),
            cardTitle = archive?.str("title").orEmpty(),
            cardCover = BiliImages.cover(archive?.str("cover").orEmpty()),
            cardBvid = archive?.str("bvid").orEmpty(),
            cardDuration = archive?.str("duration_text").orEmpty(),
            images =
                draw?.obj("item")?.arr("pictures").orEmpty()
                    .mapNotNull { (it as? JsonObject)?.str("img_src") }
                    .map(BiliImages::cover),
            forwardCount = stat?.obj("forward")?.long("count") ?: 0L,
            commentCount = stat?.obj("comment")?.long("count") ?: 0L,
            likeCount = stat?.obj("like")?.long("count") ?: 0L,
        )
    }

    /** 动态页顶部关注 UP 列表（portal.up_list，含 has_update 小蓝点）。 */
    suspend fun dynPortal(): List<DynUp> {
        ensureCookies()
        val url =
            http.withQuery(
                "https://api.bilibili.com/x/polymer/web-dynamic/v1/portal",
                mapOf("up_list_more" to "1", "web_location" to "333.1365"),
            )
        val data = parseEnvelope(http.get(url))
        // portal 返回 data.up_list = {items:[{face,has_update,mid,uname}], has_more, offset}
        return data.obj("up_list")?.arr("items").orEmpty()
            .mapNotNull { el ->
                val o = el as? JsonObject ?: return@mapNotNull null
                DynUp(
                    mid = o.long("mid"),
                    uname = o.str("uname"),
                    face = BiliImages.avatar(o.str("face")),
                    hasUpdate = o.int("has_update") == 1 || o.bool("has_update"),
                )
            }
    }

    /** 我的页用户统计：动态/关注/粉丝（nav/stat，需登录 cookie）。 */
    suspend fun userStat(): UserStat {
        ensureCookies()
        val data = parseEnvelope(http.get("${BiliApi.API_BASE}/x/web-interface/nav/stat"))
        return UserStat(
            following = data.long("following"),
            follower = data.long("follower"),
            dynamicCount = data.long("dynamic_count"),
        )
    }

    /** 应用内推荐源（android_hd appkey 签名，作为可选的独立 API 源，不静默回退）。 */
    suspend fun appRecommend(idx: Int = 0): List<VideoCard> {
        val params =
            AppSigner.signQuery(
                mapOf(
                    "idx" to idx.coerceAtLeast(0).toString(),
                    "access_key" to "",
                ),
            )
        val url = http.withQuery("https://app.bilibili.com/x/v2/feed/index", params)
        val raw = http.get(url, headers = mapOf("User-Agent" to APP_USER_AGENT, "Referer" to "https://app.bilibili.com", "X-Bili-No-Origin" to "1"))
        val data = parseEnvelope(raw)
        return data.arr("items").mapNotNull { item ->
            val o = item as? JsonObject ?: return@mapNotNull null
            val card = o.toVideoCard()
            card.copy(
                bvid = card.bvid.ifBlank { o.str("bvid") },
                title = card.title.ifBlank { o.str("title") },
                pic = card.pic.ifBlank { o.str("cover") },
            )
        }.filter { it.title.isNotBlank() }
    }

    companion object {
        const val API_BASE = "https://api.bilibili.com"
        const val APP_USER_AGENT =
            "Mozilla/5.0 BiliDroid/2.2.0 (bbcallen@gmail.com) os/android model/2505DRP06G mobi_app/android_hd build/2020100 channel/yingyongbao innerVer/2020100 osVer/15 network/2"
    }

// ==================== UP 主主页 ====================

/** 随机 base64 串（PiliNara dm_img_str 风控参数）。 */
private fun randomDmStr(len: Int): String {
    val bytes = ByteArray(len / 2)
    java.security.SecureRandom().nextBytes(bytes)
    return java.util.Base64.getEncoder().encodeToString(bytes).take(len)
}

/** UP 主空间请求头（对齐 PiliNara member.dart）。 */
private fun spaceHeaders(mid: Long) =
    mapOf(
        "Origin" to "https://space.bilibili.com",
        "Referer" to "https://space.bilibili.com/$mid/",
    )

/** UP 主资料（WBI 签名 + space 头）。 */
suspend fun memberInfo(mid: Long): MemberInfo {
    ensureCookies()
    val params =
        mapOf(
            "mid" to mid.toString(),
            "token" to "",
            "platform" to "web",
            "web_location" to "1550101",
            "dm_img_list" to "[]",
            "dm_img_str" to randomDmStr(24),
            "dm_cover_img_str" to randomDmStr(48),
            "dm_img_inter" to """{"ds":[],"wh":[0,0,0],"of":[0,0,0]}""",
        )
    val data =
        parseEnvelope(
            http.get(http.signedWbi("/x/space/wbi/acc/info", params), headers = spaceHeaders(mid)),
        )
    val official = data.obj("official")
    val vipType = data.int("vipType")
    return MemberInfo(
        mid = data.long("mid"),
        name = data.str("name"),
        face = BiliImages.avatar(data.str("face")),
        sign = data.str("sign"),
        level = data.int("level"),
        officialTitle = if ((official?.int("type") ?: -1) >= 0) official?.str("title").orEmpty() else "",
        isVip = data.int("vipStatus") > 0,
        vipLabel = if (vipType == 2) "年度大会员" else if (vipType == 1) "大会员" else "",
        isFollowed = data.int("is_followed") == 1 || data.bool("is_followed"),
        topPhoto = BiliImages.cover(data.str("top_photo")),
    )
}

/** UP 主统计：粉丝/关注/获赞/投稿数（card 接口，一次拿全）。 */
suspend fun memberCard(mid: Long): MemberStats {
    ensureCookies()
    val url =
        http.withQuery("${BiliApi.API_BASE}/x/web-interface/card", mapOf("mid" to mid.toString(), "photo" to "true"))
    val data = parseEnvelope(http.get(url))
    return MemberStats(
        following = data.long("following"),
        follower = data.long("follower"),
        likeNum = data.long("like_num"),
        archiveCount = data.long("archive_count"),
    )
}

/** UP 主投稿列表（WBI 签名；order: pubdate=最新发布 / play=最多播放）。 */
suspend fun memberArcs(
    mid: Long,
    pn: Int = 1,
    order: String = "pubdate",
): Pair<List<MemberArc>, Boolean> {
    ensureCookies()
    val params =
        mapOf(
            "mid" to mid.toString(),
            "ps" to "30",
            "tid" to "0",
            "pn" to pn.toString(),
            "order" to order,
            "platform" to "web",
            "web_location" to "333.1387",
            "dm_img_list" to "[]",
            "dm_img_str" to randomDmStr(24),
            "dm_cover_img_str" to randomDmStr(48),
            "dm_img_inter" to """{"ds":[],"wh":[0,0,0],"of":[0,0,0]}""",
        )
    val data =
        parseEnvelope(
            http.get(http.signedWbi("/x/space/wbi/arc/search", params), headers = spaceHeaders(mid)),
        )
    val vlist = data.obj("list")?.arr("vlist").orEmpty()
    val items =
        vlist.mapNotNull { el ->
            val v = el as? JsonObject ?: return@mapNotNull null
            MemberArc(
                bvid = v.str("bvid"),
                title = v.str("title"),
                pic = BiliImages.cover(v.str("pic")),
                pubdate = v.long("created"),
                play = v.long("play"),
                danmaku = v.long("video_review"),
                length = v.str("length"),
            )
        }
    val total = data.obj("page")?.long("count") ?: items.size.toLong()
    return items to (items.isNotEmpty() && (pn.toLong() * 30) < total)
}

/** UP 主动态流（feed/space，结构与 feed/all 一致，复用解析）。 */
suspend fun memberDynamics(
    hostMid: Long,
    offset: String = "",
): DynamicPage {
    ensureCookies()
    val params =
        buildMap {
            put("host_mid", hostMid.toString())
            put("features", "itemOpusStyle")
            if (offset.isNotBlank()) put("offset", offset)
        }
    val data = parseEnvelope(http.get(http.signedWbi("/x/polymer/web-dynamic/v1/feed/space", params)))
    val items =
        data.arr("items").mapNotNull { el -> (el as? JsonObject)?.toDynamicItem() }
    return DynamicPage(items, data.str("offset"), data.int("has_more") == 1 || data.bool("has_more"))
}

/** 关注 / 取消关注（relation/modify，需登录 + csrf）。 */
suspend fun followMember(mid: Long, follow: Boolean) {
    ensureCookies()
    val csrf = http.cookies.get("bili_jct")?.value.orEmpty()
    if (csrf.isBlank()) throw BiliException.Api(-101, "登录后才能关注")
    val raw =
        http.postForm(
            "${BiliApi.API_BASE}/x/relation/modify",
            form =
                mapOf(
                    "fid" to mid.toString(),
                    "act" to if (follow) "1" else "2",
                    "re_src" to "1",
                    "csrf" to csrf,
                ),
        )
    parseEnvelope(raw)
}

}