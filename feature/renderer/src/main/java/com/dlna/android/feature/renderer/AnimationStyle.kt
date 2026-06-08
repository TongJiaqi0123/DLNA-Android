package com.dlna.android.feature.renderer

/** 歌词动画风格枚举。
 *
 * 目前支持两种动画效果：
 * - [KARAOKE]：卡拉 OK 风格，逐字高亮并带有发光效果
 * - [FADE]：淡入淡出风格，整行歌词渐显渐隐
 */
enum class AnimationStyle(val displayName: String) {
    KARAOKE("卡拉OK"),
    FADE("淡入淡出")
}
