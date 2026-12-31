package com.bili.core.data

import com.bili.core.model.LiveArea
import com.bili.core.model.LiveRoom
import com.bili.core.model.LiveRoomInfo
import com.bili.core.model.LiveStreamInfo
import com.bili.core.network.LiveApi
import javax.inject.Inject
import javax.inject.Singleton

/** 直播数据仓库。 */
@Singleton
class LiveRepository
    @Inject
    constructor(
        private val liveApi: LiveApi,
    ) {
        suspend fun areas(): List<LiveArea> = liveApi.areaList()

        suspend fun rooms(
            page: Int,
            parentAreaId: Long,
            areaId: Long = 0,
        ): List<LiveRoom> = liveApi.secondList(page, parentAreaId, areaId)

        suspend fun streamInfo(roomId: Long, qn: Int = 10000): LiveStreamInfo = liveApi.roomPlayInfo(roomId, qn)

        suspend fun roomInfo(roomId: Long): LiveRoomInfo = liveApi.roomInfo(roomId)
    }
