package com.dlna.android.feature.renderer

/**
 * 歌词展示模式枚举。
 */
enum class LyricsStyle(val displayName: String) {
    /** 悬浮透明歌词：纯黑背景，当前行大字居中，上下各1行预览 */
    CLASSIC_FLOATING("悬浮透明"),

    /** 情绪歌词：深色渐变背景平滑过渡，歌词带发光和呼吸动画 */
    MOOD_LYRIC("情绪歌词"),

    /** 专辑封面场景：模糊封面背景，封面靠右，歌词在左 */
    ALBUM_COVER("专辑封面"),

    /** 卡拉OK：深蓝黑背景，单行逐字渐进填充 */
    KARAOKE("卡拉OK"),

    /** 水波涟漪：深蓝背景，同心圆水波扩散，金色光点漂浮 */
    RIPPLES("水波涟漪"),

    /** 壁炉火焰：暖色背景，80+火焰粒子+火星+木柴 */
    FIREPLACE("壁炉火焰"),

    /** 水墨琉璃：浅色背景，墨色字，透明质感 */
    INK_GLASS("水墨琉璃")
}
