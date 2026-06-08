package com.dlna.android.core.lyrics

/**
 * LRC 歌词解析器。
 *
 * 将标准 LRC 格式的文本解析为按时间排序的 [LyricLine] 列表。
 * 支持的 LRC 时间标签格式：[mm:ss.xx] 或 [mm:ss]，其中 xx 为小数秒。
 *
 * 使用示例：
 * ```
 * val parser = LrcParser()
 * val lines = parser.parse("[00:12.50]Hello World\n[00:15.00]Second Line")
 * // lines[0] = LyricLine(time=12.5f, text="Hello World")
 * ```
 */
class LrcParser {
    /**
     * LRC 时间标签正则：
     * - 第1组：分钟数（\d+）
     * - 第2组：秒数，可带小数（\d+(?:\.\d+)?）
     * - 第3组：歌词文本内容（.*）
     * 例如 "[01:23.45]歌词" 匹配后 → min="01", sec="23.45", text="歌词"
     */
    private val pattern = Regex("""\[(\d+):(\d+(?:\.\d+)?)](.*)""")

    /**
     * 解析 LRC 文本，返回按时间升序排列的歌词行列表。
     *
     * @param lrcText 完整的 LRC 格式歌词文本（多行）
     * @return 歌词行列表，已按时间排序；空文本返回空列表
     */
    fun parse(lrcText: String): List<LyricLine> {
        if (lrcText.isBlank()) return emptyList()
        return lrcText.lines()
            .mapNotNull { line ->
                // 逐行匹配时间标签，跳过不匹配的行（如 [ti:xxx] 等元信息标签）
                pattern.matchEntire(line.trim())?.let { m ->
                    val (min, sec, text) = m.destructured
                    // 将 mm:ss.xx 转换为总秒数
                    val time = min.toInt() * 60 + sec.toFloat()
                    val content = text.trim()
                    // 过滤掉空歌词行（有些 LRC 文件会有空内容的时间标签）
                    if (content.isEmpty()) null else LyricLine(time, content)
                }
            }
            .sortedBy { it.time }
    }
}
