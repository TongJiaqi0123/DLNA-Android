package com.dlna.android.player

/**
 * 测试用的 PlayerAdapter 实现。
 * 可以手动控制播放器状态，验证 ExoPlayerController 的行为。
 */
class FakePlayerAdapter : PlayerAdapter {

    var setMediaItemCalled = false
    var prepareCalled = false
    var playCalled = false
    var pauseCalled = false
    var stopCalled = false
    var seekToPosition: Long = -1L
    var releaseCalled = false

    private var currentUri = ""
    private var _currentPosition = 0L
    private var _duration = 0L
    private var _isPlaying = false
    private var _playbackState = PlayerAdapter.STATE_IDLE

    override var listener: PlayerAdapter.Listener? = null

    override fun setMediaItem(uri: String) {
        currentUri = uri
        setMediaItemCalled = true
    }

    override fun prepare() {
        prepareCalled = true
        simulateStateChange(PlayerAdapter.STATE_BUFFERING)
        // 模拟真实行为：prepare 后自动变为播放状态
        _isPlaying = true
        simulateStateChange(PlayerAdapter.STATE_READY)
        listener?.onIsPlayingChanged(true)
    }

    override fun play() {
        playCalled = true
        _isPlaying = true
        listener?.onIsPlayingChanged(true)
    }

    override fun pause() {
        pauseCalled = true
        _isPlaying = false
        listener?.onIsPlayingChanged(false)
    }

    override fun stop() {
        stopCalled = true
        _isPlaying = false
        simulateStateChange(PlayerAdapter.STATE_IDLE)
    }

    override fun seekTo(positionMs: Long) {
        seekToPosition = positionMs
        _currentPosition = positionMs
    }

    override fun release() {
        releaseCalled = true
        listener = null
    }

    override val currentPosition: Long get() = _currentPosition
    override val duration: Long get() = _duration
    override val isPlaying: Boolean get() = _isPlaying

    // -- 测试辅助方法 --

    /** 模拟设置时长（毫秒） */
    fun simulateDuration(ms: Long) {
        _duration = ms
    }

    /** 模拟播放位置更新 */
    fun simulatePosition(ms: Long) {
        _currentPosition = ms
    }

    /** 模拟状态变化 */
    fun simulateStateChange(state: Int) {
        _playbackState = state
        listener?.onPlaybackStateChanged(state)
    }

    /** 模拟播放错误 */
    fun simulateError(message: String) {
        listener?.onPlayerError(message)
    }

    /** 模拟播放完成 */
    fun simulateEnded() {
        _isPlaying = false
        simulateStateChange(PlayerAdapter.STATE_ENDED)
    }
}
