package com.bili.core.network

import com.bili.core.common.BiliException
import com.bili.core.model.LiveArea
import com.bili.core.model.LiveQuality
import com.bili.core.model.LiveRoom
import com.bili.core.model.LiveRoomInfo
import com.bili.core.model.LiveStreamInfo
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

/**
 * B 站直播接口（对齐 PiliNara live.dart）：
 * - 分区列表 / 分区：App 端口（android 粉版 appkey 签名）
 * - 播放地址：getRoomPlayInfo v2（WBI 签名，未登录可访问，需 buvid3 cookie）
 * - 房间信息：getH5InfoByRoom（web 端口）
 */
class LiveApi(private val http: BiliHttpClient) {

    /** 一级分区列表（"推荐" id=0 在首位）。 */
    suspend fun areaList(): List<LiveArea> {
        val signed =
            AppSigner.signQuery(
                mapOf(
                    "actionKey" to "appkey",
                    "build" to "8430300",
                    "device" to "android",
                    "mobi_app" to "android",
                    "platform" to "android",
                ),
                appKey = APP_KEY_ANDROID,
                appSec = APP_SEC_ANDROID,
            )
        val raw =
            http.get(
                http.withQuery("$LIVE_BASE/xlive/app-interface/v2/index/getAreaList", signed),
                headers = appLiveHeaders(),
            )
        // data 为 {list:[{id,name}]}，非 envelope 对象，手动解析
        val root = BiliJson.parseToJsonElement(raw) as? JsonObject ?: throw BiliException.Parse("分区响应异常")
        val code = (root["code"] as? JsonPrimitive)?.content?.toIntOrNull() ?: -1
        if (code != 0) throw BiliException.Api(code, root.str("message"))
        val list = (root["data"] as? JsonObject)?.arr("list").orEmpty()
        return list.mapNotNull { (it as? JsonObject)?.toArea() }
    }

    /** 分区房间列表（second/getList，parent_area_id=0 为推荐混合流）。 */
    suspend fun secondList(
        page: Int,
        parentAreaId: Long,
        areaId: Long = 0,
        sortType: String = "sort_type_online",
    ): List<LiveRoom> {
        val signed =
            AppSigner.signQuery(
                mapOf(
                    "actionKey" to "appkey",
                    "area_id" to areaId.toString(),
                    "build" to "8430300",
                    "channel" to "master",
                    "c_locale" to "zh_CN",
                    "device" to "android",
                    "device_name" to "android",
                    "device_type" to "0",
                    "disable_rcmd" to "0",
                    "fnval" to "912",
                    "https_url_req" to "1",
                    "mobi_app" to "android",
                    "module_select" to "0",
                    "network" to "wifi",
                    "page" to page.toString(),
                    "page_size" to "20",
                    "parent_area_id" to parentAreaId.toString(),
                    "platform" to "android",
                    "qn" to "0",
                    "s_locale" to "zh_CN",
                    "scale" to "2",
                    "sort_type" to sortType,
                    "tag_version" to "1",
                    "version" to "8.43.0",
                ),
                appKey = APP_KEY_ANDROID,
                appSec = APP_SEC_ANDROID,
            )
        val data =
            parseEnvelope(
                http.get(
                    http.withQuery("$LIVE_BASE/xlive/app-interface/v2/second/getList", signed),
                    headers = appLiveHeaders(),
                ),
            )
        return data.arr("list").mapNotNull { (it as? JsonObject)?.toLiveRoom() }
    }

    /** 直播流地址（getRoomPlayInfo v2，WBI 签名）。 */
    suspend fun roomPlayInfo(roomId: Long, qn: Int = 10000): LiveStreamInfo {
        val url =
            http.signedWbiAbsolute(
                "$LIVE_BASE/xlive/web-room/v2/index/getRoomPlayInfo",
                mapOf(
                    "room_id" to roomId.toString(),
                    "protocol" to "0,1",
                    "format" to "0,1,2",
                    "codec" to "0,1,2",
                    "qn" to qn.toString(),
                    "platform" to "web",
                    "ptype" to "8",
                    "dolby" to "5",
                    "panorama" to "1",
                    "web_location" to "444.8",
                ),
            )
        val data = parseEnvelope(http.get(url, headers = webLiveHeaders()))
        val liveStatus = data.int("live_status")
        val playurl = data.obj("playurl_info")?.obj("playurl")
        val qnDescs =
            playurl?.arr("g_qn_desc").orEmpty()
                .mapNotNull { (it as? JsonObject) }
                .map { LiveQuality(qn = it.int("qn"), desc = it.str("desc")) }
        // stream 矩阵展开，按协议/格式/编码排序：HLS ts → HLS fmp4 → FLV；avc 优先于 hevc
        val candidates = mutableListOf<Pair<Int, String>>()
        for (stream in data.obj("playurl_info")?.obj("playurl")?.arr("stream").orEmpty().filterIsInstance<JsonObject>()) {
            val protocol = stream.str("protocol_name").lowercase()
            for (format in stream.arr("format").filterIsInstance<JsonObject>()) {
                val fmt = format.str("format_name").lowercase()
                for (codec in format.arr("codec").filterIsInstance<JsonObject>()) {
                    val codecName = codec.str("codec_name").lowercase()
                    val rank =
                        streamRank(protocol, fmt, codecName)
                    val baseUrl = codec.str("base_url")
                    if (baseUrl.isBlank()) continue
                    for (info in codec.arr("url_info").filterIsInstance<JsonObject>()) {
                        val host = info.str("host")
                        if (host.isBlank()) continue
                        candidates += rank to (host + baseUrl + info.str("extra"))
                    }
                }
            }
        }
        val urls = candidates.sortedBy { it.first }.map { it.second }.distinct()
        return LiveStreamInfo(
            roomId = data.long("room_id"),
            liveStatus = liveStatus,
            urls = urls,
            currentQn = playurl?.int("current_qn") ?: 0,
            acceptQns =
                playurl?.arr("accept_qn").orEmpty()
                    .mapNotNull { (it as? JsonPrimitive)?.content?.toIntOrNull() },
            qnDescs = qnDescs,
        )
    }

    /** 房间信息（getH5InfoByRoom）：标题 / 主播 / 人气。 */
    suspend fun roomInfo(roomId: Long): LiveRoomInfo {
        val data =
            parseEnvelope(
                http.get(
                    "$LIVE_BASE/xlive/web-room/v1/index/getH5InfoByRoom?room_id=$roomId",
                    headers = webLiveHeaders(),
                ),
            )
        val room = data.obj("room_info") ?: JsonObject(emptyMap())
        val anchor = (data.obj("anchor_info")?.obj("base_info")) ?: JsonObject(emptyMap())
        val watched = data.obj("watched_show") ?: JsonObject(emptyMap())
        return LiveRoomInfo(
            title = room.str("title"),
            uname = anchor.str("uname"),
            face = anchor.str("face"),
            areaName = room.str("area_name"),
            liveStatus = room.int("live_status"),
            watchedText = watched.str("text_small").ifBlank { watched.str("text_list") },
        )
    }

    private fun streamRank(protocol: String, format: String, codec: String): Int {
        val protocolScore = if (protocol.contains("hls")) 0 else 1
        val formatScore =
            when {
                format.contains("ts") -> 0
                format.contains("fmp4") -> 1
                else -> 2
            }
        val codecScore = if (codec.contains("avc") || codec.contains("h264")) 0 else 1
        return protocolScore * 100 + formatScore * 10 + codecScore
    }

    private fun JsonObject.toArea(): LiveArea =
        LiveArea(id = long("id"), name = str("name"))

    private fun JsonObject.toLiveRoom(): LiveRoom? {
        val roomId = long("roomid").takeIf { it > 0 } ?: long("id").takeIf { it > 0 } ?: return null
        val watched = obj("watched_show")
        return LiveRoom(
            roomId = roomId,
            uid = long("uid"),
            title = str("title"),
            uname = str("uname"),
            face = str("face"),
            cover = str("cover"),
            areaName = str("area_name"),
            parentAreaName = str("area_v2_parent_name"),
            watchedText = watched?.str("text_small").orEmpty(),
        )
    }

    private fun appLiveHeaders(): Map<String, String> =
        mapOf(
            "User-Agent" to APP_LIVE_USER_AGENT,
            "Referer" to "https://live.bilibili.com/",
            "app-key" to "android",
            "env" to "prod",
            "buvid" to http.cookies.getOrCreateBuvid3(),
            "x-bili-trace-id" to "11111111111111111111111111111111:1111111111111111:0:0",
            "bili-http-engine" to "cronet",
        )

    private fun webLiveHeaders(): Map<String, String> =
        mapOf(
            "User-Agent" to BiliHttpClient.DEFAULT_USER_AGENT,
            "Referer" to "https://live.bilibili.com/",
            "Origin" to "https://live.bilibili.com",
        )

    private companion object {
        const val LIVE_BASE = "https://api.live.bilibili.com"

        /** android 粉版 appkey（直播 App 端口仅可用此组，见 bilibili-API-collect）。 */
        const val APP_KEY_ANDROID = "783bbb7264451d82"
        const val APP_SEC_ANDROID = "2653583c8873dea268ab9386918b1d65"
        const val APP_LIVE_USER_AGENT =
            "Mozilla/5.0 BiliDroid/8.43.0 (bbcallen@gmail.com) os/android model/Android mobi_app/android build/8430300 channel/master innerVer/8430300 osVer/15 network/2"
    }
}
