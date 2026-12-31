package com.bili.core.data

import android.content.ContentValues
import android.content.Context
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMuxer
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import com.bili.core.common.AppLog
import com.bili.core.common.BiliException
import com.bili.core.model.DownloadEntry
import com.bili.core.model.DownloadTask
import com.bili.core.model.MediaTrack
import com.bili.core.network.BiliApi
import com.bili.core.network.BiliHttpClient
import com.bili.core.network.parseDanmakuXml
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import java.io.File
import java.nio.ByteBuffer
import javax.inject.Inject
import javax.inject.Singleton

/**
 * 离线缓存：下载 DASH 视频轨 + 音频轨 + 弹幕，自动用 MediaMuxer 合成单个 MP4。
 * 参考 PiliNara DownloadManager（断点续传）+ BiliDroid 的本地缓存目录布局。
 */
@Singleton
class DownloadRepository
    @Inject
    constructor(
        @ApplicationContext private val context: Context,
        private val http: BiliHttpClient,
        private val api: BiliApi,
    ) {
        private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        private val json = Json { ignoreUnknownKeys = true }

        private val _tasks = MutableStateFlow<List<DownloadTask>>(emptyList())
        val tasks: StateFlow<List<DownloadTask>> = _tasks.asStateFlow()

        /** 单 worker 顺序消费下载请求，避免并发拉 CDN。 */
        private val queue = Channel<DownloadJob>(Channel.UNLIMITED)

        init {
            scope.launch {
                for (job in queue) {
                    runCatching { execute(job) }
                        .onFailure { e ->
                            AppLog.w("Download", "task failed bvid=${job.bvid}", e)
                            update(job.bvid, job.cid) { t -> t.copy(finished = true, error = e.message ?: "下载失败") }
                        }
                }
            }
        }

        private data class DownloadJob(
            val bvid: String,
            val cid: Long,
            val aid: Long,
            val title: String,
            val cover: String,
            val upName: String,
            val qn: Int,
            val durationSec: Long = 0L,
        )

        // ---- 对外查询 ----

        fun cacheRoot(): File = File(context.getExternalFilesDir(null) ?: context.filesDir, "cache")

        /** MP4 成品保存到公共目录 /sdcard/Download/bili；API 29+ 走 MediaStore（无需权限），返回可播放的 uri 或文件路径。 */
        private fun saveToPublicDownloads(
            fileName: String,
            source: File,
        ): String? =
            runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    val values =
                        ContentValues().apply {
                            put(MediaStore.MediaColumns.DISPLAY_NAME, fileName)
                            put(MediaStore.MediaColumns.MIME_TYPE, "video/mp4")
                            put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS + "/bili")
                        }
                    val uri =
                        context.contentResolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                            ?: return null
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        source.inputStream().use { it.copyTo(out) }
                    } ?: return null
                    uri.toString()
                } else {
                    val dir = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS), "bili")
                    dir.mkdirs()
                    val out = File(dir, fileName)
                    source.copyTo(out, overwrite = true)
                    out.absolutePath
                }
            }.getOrNull()

        /** 文件名清洗：标题 + BV 号，去掉文件系统非法字符。 */
        private fun publicFileName(
            title: String,
            bvid: String,
        ): String = "${title.replace(Regex("[\\\\/:*?\"<>|\\n]"), "_").take(60)}_$bvid.mp4"

        fun isCached(bvid: String, cid: Long): DownloadEntry? {
            val entryFile = File(File(cacheRoot(), "$bvid-$cid"), "entry.json")
            if (!entryFile.exists()) return null
            return runCatching {
                val entry = json.decodeFromString<DownloadEntry>(entryFile.readText())
                // content:// 信任登记；file 路径校验存在
                if (entry.filePath.startsWith("content://") || File(entry.filePath).exists()) entry else null
            }.getOrNull()
        }

        fun entries(): List<DownloadEntry> {
            val out = mutableListOf<DownloadEntry>()
            cacheRoot().listFiles()?.forEach { dir ->
                val entryFile = File(dir, "entry.json")
                if (entryFile.exists()) {
                    runCatching {
                        val entry = json.decodeFromString<DownloadEntry>(entryFile.readText())
                        if (entry.filePath.startsWith("content://") || File(entry.filePath).exists()) {
                            out += entry
                        }
                    }
                }
            }
            return out.sortedByDescending { it.savedAt }
        }

        fun cachedDanmaku(path: String): List<com.bili.core.model.DanmakuItem> {
            val file = File(path)
            if (!file.exists()) return emptyList()
            return runCatching { parseDanmakuXml(String(file.readBytes(), Charsets.UTF_8)) }.getOrDefault(emptyList())
        }

        fun delete(entry: DownloadEntry) {
            // 成品可能在公共 Download/bili（content uri）或旧版私有目录
            runCatching {
                if (entry.filePath.startsWith("content://")) {
                    context.contentResolver.delete(android.net.Uri.parse(entry.filePath), null, null)
                } else {
                    File(entry.filePath).delete()
                }
            }
            runCatching { File(cacheRoot(), "${entry.bvid}-${entry.cid}").deleteRecursively() }
            _tasks.value = _tasks.value.filterNot { it.bvid == entry.bvid && it.cid == entry.cid }
        }

        /** 已有任务进行中则忽略；完成/失败的任务重新发起。 */
        fun enqueue(
            bvid: String,
            cid: Long,
            aid: Long,
            title: String,
            cover: String,
            upName: String,
            qn: Int,
            durationSec: Long = 0L,
        ) {
            if (_tasks.value.any { it.bvid == bvid && it.cid == cid && !it.finished }) return
            if (isCached(bvid, cid) != null) return
            val task = DownloadTask(bvid = bvid, cid = cid, title = title, cover = cover, phase = "排队中")
            _tasks.value = _tasks.value.filterNot { it.bvid == bvid && it.cid == cid } + task
            queue.trySend(DownloadJob(bvid, cid, aid, title, cover, upName, qn, durationSec))
        }

        private fun update(
            bvid: String,
            cid: Long,
            transform: (DownloadTask) -> DownloadTask,
        ) {
            _tasks.value = _tasks.value.map { if (it.bvid == bvid && it.cid == cid) transform(it) else it }
        }

        // ---- 执行 ----

        private suspend fun execute(job: DownloadJob) {
            val dir = File(cacheRoot(), "${job.bvid}-${job.cid}")
            dir.mkdirs()
            val dash =
                api.playUrl(job.bvid, job.cid, job.qn, fnval = 16).dash
                    ?: throw BiliException.Parse("该视频不支持 DASH 流，无法缓存")
            val video = pickVideo(dash.videos, job.qn)
                ?: throw BiliException.Parse("没有可用的视频轨")
            val audio = dash.audios.firstOrNull()
            update(job.bvid, job.cid) { it.copy(phase = "下载视频") }

            val videoTmp = File(dir, "video.m4s")
            val audioTmp = File(dir, "audio.m4s")
            try {
                download(video, videoTmp) { r, t ->
                    update(job.bvid, job.cid) { it.copy(progress = r * 0.8f / t.coerceAtLeast(1L)) }
                }
                if (audio != null) {
                    update(job.bvid, job.cid) { it.copy(phase = "下载音频", progress = 0.8f) }
                    download(audio, audioTmp) { r, t ->
                        update(job.bvid, job.cid) { it.copy(progress = 0.8f + r * 0.1f / t.coerceAtLeast(1L)) }
                    }
                }
                update(job.bvid, job.cid) { it.copy(phase = "合成 MP4", progress = 0.9f) }
                update(job.bvid, job.cid) { it.copy(phase = "保存到 Download/bili", progress = 0.95f) }
                val outFile = File(dir, "video.mp4")
                if (audio != null) {
                    muxToMp4(videoTmp, audioTmp, outFile)
                } else {
                    videoTmp.renameTo(outFile)
                }
                // 成品保存到公共目录 /sdcard/Download/bili；失败则保留私有副本兜底
                val savedPath =
                    saveToPublicDownloads(publicFileName(job.title, job.bvid), outFile)
                        ?: outFile.absolutePath
                if (savedPath != outFile.absolutePath) outFile.delete()
                // 弹幕
                val danmakuFile = File(dir, "danmaku.xml")
                runCatching { danmakuFile.writeBytes(api.danmakuXmlBytes(job.cid, job.durationSec)) }
                val entry =
                    DownloadEntry(
                        bvid = job.bvid,
                        cid = job.cid,
                        aid = job.aid,
                        title = job.title,
                        cover = job.cover,
                        upName = job.upName,
                        qualityDesc = qualityLabel(video.id.toInt()),
                        durationMs = 0L,
                        sizeBytes = outFile.length(),
                        savedAt = System.currentTimeMillis(),
                        filePath = savedPath,
                        danmakuPath = if (danmakuFile.exists()) danmakuFile.absolutePath else "",
                    )
                File(dir, "entry.json").writeText(json.encodeToString(entry))
                update(job.bvid, job.cid) {
                    it.copy(phase = "完成", progress = 1f, finished = true)
                }
            } finally {
                videoTmp.delete()
                audioTmp.delete()
            }
        }

        /** 视频轨优先 avc（兼容性最好）且清晰度最接近目标 qn；无 avc 时取第一条 hevc。 */
        private fun pickVideo(videos: List<MediaTrack>, qn: Int): MediaTrack? {
            if (videos.isEmpty()) return null
            val avc = videos.filter { it.codecs.startsWith("avc") }
            val pool = avc.ifEmpty { videos }
            return pool.minByOrNull { kotlin.math.abs(it.id - qn) } ?: pool.first()
        }

        /** CDN 下载（走 media 客户端，带 UA/Referer），支持断点续传，onProgress(received, total)。 */
        private suspend fun download(
            track: MediaTrack,
            out: File,
            onProgress: suspend (Long, Long) -> Unit,
        ) {
            val client = http.mediaOkHttpClient()
            val urls = listOf(track.baseUrl) + track.backupUrls
            var lastError: Throwable? = null
            for (url in urls) {
                try {
                    val start = if (out.exists()) out.length() else 0L
                    val request =
                        okhttp3.Request.Builder()
                            .url(url)
                            .header("Range", "bytes=$start-")
                            .build()
                    client.newCall(request).execute().use { response ->
                        if (!response.isSuccessful && response.code != 416) {
                            throw BiliException.Http(response.code, "CDN ${response.code}")
                        }
                        val body = response.body ?: throw BiliException.Http(0, "空响应体")
                        val append = response.code == 206 && start > 0L
                        val total = if (append) body.contentLength() + start else body.contentLength()
                        java.io.FileOutputStream(out, append).use { sink ->
                            body.byteStream().use { input ->
                                val buf = ByteArray(64 * 1024)
                                var received = if (append) start else 0L
                                while (true) {
                                    val n = input.read(buf)
                                    if (n <= 0) break
                                    sink.write(buf, 0, n)
                                    received += n
                                    onProgress(received, total)
                                }
                            }
                        }
                    }
                    return
                } catch (e: Throwable) {
                    lastError = e
                }
            }
            throw lastError ?: BiliException.Http(0, "下载失败")
        }

        /** MediaExtractor 抽帧 + MediaMuxer 合成单个 MP4（纯系统 API，无第三方依赖）。 */
        private suspend fun muxToMp4(
            videoFile: File,
            audioFile: File,
            out: File,
        ) = withContext(Dispatchers.IO) {
            val videoExtractor = MediaExtractor().apply { setDataSource(videoFile.absolutePath) }
            val audioExtractor = MediaExtractor().apply { setDataSource(audioFile.absolutePath) }
            val muxer = MediaMuxer(out.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
            try {
                var videoTrack = -1
                for (i in 0 until videoExtractor.trackCount) {
                    val format = videoExtractor.getTrackFormat(i)
                    val mime = format.getString(MediaFormat.KEY_MIME) ?: continue
                    if (mime.startsWith("video/")) {
                        videoExtractor.selectTrack(i)
                        videoTrack = muxer.addTrack(format)
                        break
                    }
                }
                if (videoTrack < 0) throw BiliException.Parse("视频流中没有视频轨")
                var audioTrack = -1
                for (i in 0 until audioExtractor.trackCount) {
                    val format = audioExtractor.getTrackFormat(i)
                    val mime = format.getString(MediaFormat.KEY_MIME) ?: continue
                    if (mime.startsWith("audio/")) {
                        audioExtractor.selectTrack(i)
                        audioTrack = muxer.addTrack(format)
                        break
                    }
                }
                muxer.start()
                val buffer = ByteBuffer.allocate(1 shl 20)
                val info = MediaCodec.BufferInfo()
                fun pump(extractor: MediaExtractor, track: Int) {
                    while (true) {
                        buffer.clear()
                        val size = extractor.readSampleData(buffer, 0)
                        if (size < 0) break
                        val flags =
                            if (extractor.sampleFlags and MediaExtractor.SAMPLE_FLAG_SYNC != 0) {
                                MediaCodec.BUFFER_FLAG_KEY_FRAME
                            } else {
                                0
                            }
                        info.set(0, size, extractor.sampleTime, flags)
                        muxer.writeSampleData(track, buffer, info)
                        extractor.advance()
                    }
                }
                pump(videoExtractor, videoTrack)
                if (audioTrack >= 0) pump(audioExtractor, audioTrack)
                muxer.stop()
            } finally {
                muxer.release()
                videoExtractor.release()
                audioExtractor.release()
            }
        }

        private fun qualityLabel(qn: Int): String =
            when (qn) {
                16 -> "360P"
                32 -> "480P"
                64 -> "720P"
                80 -> "1080P"
                112 -> "1080P+"
                116 -> "1080P60"
                120 -> "4K"
                125 -> "HDR"
                126 -> "杜比视界"
                127 -> "超清 8K"
                else -> qn.toString()
            }
    }
