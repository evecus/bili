package com.bili.core.data

import androidx.paging.PagingSource
import androidx.paging.PagingState
import com.bili.core.model.PageResult
import com.bili.core.model.VideoCard

class VideoCardPagingSource(
    private val loader: suspend (Int) -> PageResult<VideoCard>,
) : PagingSource<Int, VideoCard>() {
    override fun getRefreshKey(state: PagingState<Int, VideoCard>): Int? =
        state.anchorPosition?.let { anchor ->
            state.closestPageToPosition(anchor)?.prevKey?.plus(1)
                ?: state.closestPageToPosition(anchor)?.nextKey?.minus(1)
        }

    override suspend fun load(params: LoadParams<Int>): LoadResult<Int, VideoCard> {
        val page = params.key ?: 1
        return try {
            val result = loader(page)
            LoadResult.Page(
                data = result.items,
                prevKey = if (page == 1) null else page - 1,
                nextKey = if (result.hasMore && result.items.isNotEmpty()) result.nextPage else null,
            )
        } catch (e: Exception) {
            LoadResult.Error(e)
        }
    }
}
