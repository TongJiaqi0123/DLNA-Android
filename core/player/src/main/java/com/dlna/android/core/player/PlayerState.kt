package com.dlna.android.core.player

/**
 * 播放器状态快照，通过 StateFlow 驱动 UI 更新。
 *
 * 使用 data class 实现不可变状态，每次状态变更通过 copy() 生成新实例，
 * 配合 Compose 的 State 机制自动触发界面重组。
 *
 * @property playbackState 当前播放状态
 * @property uri            当前媒体资源的 URI
 * @property title          歌曲标题
 * @property artist         歌手名
 * @property album          专辑名
 * @property positionMs     当前播放位置（毫秒）
 * @property durationMs     媒体总时长（毫秒），未确定时为 0
 * @property errorMessage   错误信息，仅在 playbackState == ERROR 时有值
 */
data class PlayerState(
    val playbackState: PlaybackState = PlaybackState.IDLE,
    val uri: String = "",
    val title: String = "",
    val artist: String = "",
    val album: String = "",
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val errorMessage: String? = null
)
