package com.bili.core.data

import com.bili.core.model.CommentItem
import com.bili.core.model.ChapterSegment
import com.bili.core.model.DanmakuItem
import com.bili.core.model.DynamicPage
import com.bili.core.model.DynUp
import com.bili.core.model.FavFolder
import com.bili.core.model.MemberArc
import com.bili.core.model.MemberInfo
import com.bili.core.model.MemberStats
import com.bili.core.model.PageResult
import com.bili.core.model.PlaybackInfo
import com.bili.core.model.SubtitleCue
import com.bili.core.model.SubtitleTrack
import com.bili.core.model.UserStat
import com.bili.core.model.VideoCard
import com.bili.core.model.VideoDetail
import com.bili.core.network.AccountApi
import com.bili.core.network.BiliApi
import com.bili.core.network.BiliHttpClient
import com.bili.core.network.BiliJson
import com.bili.core.network.arr
import com.bili.core.network.toSubtitleTracks
import com.bili.core.network.double
import com.bili.core.network.str
import kotlinx.coroutines.flow.first
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class BiliRepository @Inject constructor(
    private val api: BiliApi,
    private val accountApi: AccountApi,
    private val settingsRepository: SettingsRepository,
    private val http: BiliHttpClient,
) {
    suspend fun recommend(freshIdx: Int = 1): List<VideoCard> =
        when (settingsRepository.settings.first().apiSource) {
            ApiSource.WEB -> api.recommend(freshIdx)
            ApiSource.APP -> api.appRecommend(maxOf(0, freshIdx - 1))
        }

    suspend fun popular(pn: Int = 1): PageResult<VideoCard> = api.popular(pn)
    suspend fun ranking(rid: Int = 0): List<VideoCard> = api.ranking(rid)
    suspend fun videoDetail(bvid: String): VideoDetail = api.videoDetail(bvid)
    suspend fun playUrl(bvid: String, cid: Long, qn: Int, fnval: Int = 16): PlaybackInfo = api.playUrl(bvid, cid, qn, fnval)
    suspend fun playerInfo(bvid: String, cid: Long) = api.playerInfo(bvid, cid)
    suspend fun subtitles(bvid: String, cid: Long): List<SubtitleTrack> = api.playerInfo(bvid, cid).toSubtitleTracks()
    suspend fun danmaku(cid: Long, durationSec: Long = 0L): List<DanmakuItem> = api.danmaku(cid, durationSec)
    suspend fun comments(aid: Long, pn: Int, sort: String = "2"): PageResult<CommentItem> = api.comments(aid, pn, sort = sort)
    suspend fun viewPoints(bvid: String, cid: Long): List<ChapterSegment> = api.viewPoints(bvid, cid)
    suspend fun onlineTotal(aid: Long, cid: Long, bvid: String): String = api.onlineTotal(aid, cid, bvid)
    suspend fun archiveTags(aid: Long): List<String> = api.archiveTags(aid)
    suspend fun sendDanmaku(cid: Long, msg: String, progressSec: Long) = api.sendDanmaku(cid, msg, progressSec)

    suspend fun searchDefault(): String = api.searchDefault()
    suspend fun searchTrending(): List<String> = api.searchTrending()
    suspend fun dynamics(
        offset: String = "",
        type: String = "all",
        hostMid: Long = 0L,
    ): DynamicPage = api.dynamics(offset, type, hostMid)
    suspend fun dynPortal(): List<DynUp> = api.dynPortal()
    suspend fun userStat(): UserStat = api.userStat()
    suspend fun memberInfo(mid: Long) = api.memberInfo(mid)
    suspend fun memberCard(mid: Long) = api.memberCard(mid)
    suspend fun memberArcs(mid: Long, pn: Int, order: String) = api.memberArcs(mid, pn, order)
    suspend fun memberDynamics(mid: Long, offset: String = "") = api.memberDynamics(hostMid = mid, offset = offset)
    suspend fun followMember(mid: Long, follow: Boolean) = api.followMember(mid, follow)
    suspend fun searchSuggest(term: String): List<String> = api.searchSuggest(term)
    suspend fun search(keyword: String, pn: Int): PageResult<VideoCard> = api.search(keyword, pn)

    suspend fun accountInfo() = accountApi.accountInfo()
    suspend fun msgUnread(): Int = accountApi.msgUnread()
    suspend fun qrGenerate() = accountApi.qrGenerate()
    suspend fun qrPoll(authCode: String) = accountApi.qrPoll(authCode)
    suspend fun smsSend(countryCode: Int, tel: String) = accountApi.smsSend(countryCode, tel)
    suspend fun smsLogin(countryCode: Int, tel: String, code: String, token: String) =
        accountApi.smsLogin(countryCode, tel, code, token)
    suspend fun history(pn: Int) = accountApi.history(pn)
    suspend fun toview() = accountApi.toview()
    suspend fun favFolders(mid: Long): List<FavFolder> = accountApi.favFolders(mid)
    suspend fun favResources(folderId: Long, pn: Int) = accountApi.favResources(folderId, pn)
    suspend fun addToView(bvid: String) = accountApi.addToView(bvid)
    suspend fun removeFromView(bvid: String) = accountApi.removeFromView(bvid)
    suspend fun like(aid: Long, liked: Boolean) = accountApi.like(aid, liked)
    suspend fun addCoin(aid: Long) = accountApi.addCoin(aid)
    suspend fun favorite(aid: Long, folderId: Long, add: Boolean) = accountApi.favorite(aid, folderId, add)
    suspend fun reportPlayProgress(bvid: String, cid: Long, progress: Long) =
        accountApi.reportPlayProgress(bvid, cid, progress)

    /** B站字幕为 JSON `{body:[{from,to,content}]}` 格式，转换为按毫秒索引的时间轴。 */
    suspend fun subtitleCues(url: String): List<SubtitleCue> {
        val root = BiliJson.parseToJsonElement(http.get(url)) as? kotlinx.serialization.json.JsonObject ?: return emptyList()
        return root.arr("body").mapNotNull { item ->
            val o = item as? kotlinx.serialization.json.JsonObject ?: return@mapNotNull null
            val text = o.str("content").trim()
            if (text.isBlank()) return@mapNotNull null
            SubtitleCue(
                fromMs = (o.double("from") * 1000).toLong(),
                toMs = (o.double("to") * 1000).toLong(),
                text = text,
            )
        }
    }
}
