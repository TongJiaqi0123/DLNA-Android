package com.dlna.android.core.lyrics

/**
 * 歌词行数据模型。
 *
 * @property time 歌词出现的时间点（单位：秒，从歌曲开头计算，支持小数精度）
 * @property text 歌词文本内容
 *
 * 示例：LyricLine(time=12.5f, text="Hello World") 表示在 12.5 秒时显示 "Hello World"
 */
data class LyricLine(val time: Float, val text: String)
