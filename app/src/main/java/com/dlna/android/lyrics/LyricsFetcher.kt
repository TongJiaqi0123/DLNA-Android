package com.dlna.android.lyrics

import com.dlna.android.core.lyrics.LyricLine
import com.dlna.android.core.lyrics.LrcParser
import io.ktor.client.*
import io.ktor.client.engine.android.*
import io.ktor.client.request.*
import io.ktor.client.statement.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.*

/**
 * 歌词获取器，通过网易云音乐 API 获取歌词。
 *
 * 工作流程：
 * 1. 根据歌曲标题/歌手名调用网易云搜索 API 获取歌曲 ID
 * 2. 根据歌曲 ID 调用歌词 API 获取 LRC 格式歌词
 * 3. 使用 [LrcParser] 解析为 [LyricLine] 列表
 *
 * 支持两种查询方式：
 * - [fetch]：通过标题+歌手名搜索（通用）
 * - [fetchByMusicId]：直接通过网易云音乐 ID 获取（精确）
 *
 * 内置内存缓存，避免同一首歌重复请求网络。
 *
 * 注意：此 object 是单例，HttpClient 在整个应用生命周期内复用。
 */
object LyricsFetcher {

    /** Ktor HTTP 客户端，使用 Android 引擎 */
    private val client = HttpClient(Android)

    /** LRC 歌词解析器 */
    private val parser = LrcParser()

    /** 内存缓存：key 为 "id:xxx" 或 "标题 - 歌手"，value 为解析后的歌词列表 */
    private val cache = mutableMapOf<String, List<LyricLine>>()

    /**
     * 通过网易云音乐 ID 直接获取歌词。
     *
     * @param musicId 网易云音乐的歌曲 ID
     * @return 歌词列表（已按时间排序）；获取失败时返回空列表
     */
    suspend fun fetchByMusicId(musicId: String): List<LyricLine> {
        val key = "id:$musicId"
        cache[key]?.let { return it }
        return withContext(Dispatchers.IO) {
            try {
                val id = musicId.toLongOrNull() ?: return@withContext emptyList()
                val lrc = fetchLrc(id)
                val lyrics = parser.parse(lrc)
                cache[key] = lyrics
                lyrics
            } catch (_: Exception) {
                emptyList()
            }
        }
    }

    /**
     * 通过歌曲标题和歌手名获取歌词。
     *
     * 先搜索歌曲获取 ID，再根据 ID 获取歌词。
     *
     * @param title  歌曲标题
     * @param artist 歌手名（可为空字符串）
     * @return 歌词列表（已按时间排序）；搜索或获取失败时返回空列表
     */
    suspend fun fetch(title: String, artist: String): List<LyricLine> {
        val key = "$title - $artist"
        cache[key]?.let { return it }
        return withContext(Dispatchers.IO) {
            try {
                val songId = searchSong(title, artist) ?: return@withContext emptyList()
                val lrc = fetchLrc(songId)
                val lyrics = parser.parse(lrc)
                cache[key] = lyrics
                lyrics
            } catch (_: Exception) {
                emptyList()
            }
        }
    }

    /**
     * 调用网易云音乐搜索 API 搜索歌曲。
     *
     * @return 匹配的第一首歌曲的 ID，未找到时返回 null
     */
    private suspend fun searchSong(title: String, artist: String): Long? {
        val query = if (artist.isNotBlank()) "$title $artist" else title
        val resp = client.post("https://music.163.com/api/search/get/web") {
            parameter("s", query)
            parameter("type", 1)       // type=1 表示搜索歌曲
            parameter("limit", 1)      // 只取第一条结果
        }.bodyAsText()
        val json = Json.parseToJsonElement(resp)
        return json.jsonObject["result"]
            ?.jsonObject?.get("songs")
            ?.jsonArray?.firstOrNull()
            ?.jsonObject?.get("id")
            ?.jsonPrimitive?.long
    }

    /**
     * 调用网易云音乐歌词 API 获取 LRC 格式歌词。
     *
     * @param songId 歌曲 ID
     * @return LRC 格式的歌词文本；获取失败时返回空字符串
     */
    private suspend fun fetchLrc(songId: Long): String {
        val resp = client.get("https://music.163.com/api/song/lyric") {
            parameter("id", songId)
            parameter("lv", 1)  // lv=1 返回 LRC 格式歌词
        }.bodyAsText()
        val json = Json.parseToJsonElement(resp)
        return json.jsonObject["lrc"]
            ?.jsonObject?.get("lyric")
            ?.jsonPrimitive?.content ?: ""
    }
}
