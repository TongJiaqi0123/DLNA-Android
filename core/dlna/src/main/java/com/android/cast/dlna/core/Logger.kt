package com.android.cast.dlna.core

import android.util.Log
import com.android.cast.dlna.core.Logger.Printer

/**
 * 便捷函数：创建一个 Logger 实例。
 * @param tag 日志标签，最终输出时会加上 "DLNA_" 前缀
 */
fun getLogger(tag: String): Logger = Logger.create(tag)

/**
 * 日志级别常量，数值越大级别越高。
 * 日志输出时，只有当前级别 >= 设定的最低级别才会输出。
 */
object Level {
    const val V = 10  // Verbose（详细）
    const val D = 20  // Debug（调试）
    const val I = 30  // Info（信息）
    const val W = 40  // Warning（警告）
    const val E = 50  // Error（错误）
}

/**
 * DLNA 模块的统一日志工具类。
 *
 * 特点：
 * - 所有日志自动加上 "DLNA_" 前缀，方便在 logcat 中过滤
 * - 支持设置最低日志级别，低于该级别的日志不会输出
 * - 可选输出线程名，方便多线程调试
 * - 支持自定义 Printer，可替换日志输出目标（如写入文件）
 * - 支持惰性消息：只有日志级别满足时才执行 lambda 构造消息，避免不必要的字符串拼接
 *
 * 使用示例：
 * ```
 * val logger = Logger.create("MyTag")
 * logger.i("播放开始")
 * logger.d("当前位置: ${position}ms")  // 仅在 DEBUG 级别时执行
 * ```
 *
 * @param tag 日志标签（不含前缀）
 */
class Logger(private val tag: String) {
    companion object {
        /** 日志标签前缀，所有 Logger 共享，默认 "DLNA_" */
        var prefixTag: String = "DLNA_"

        /** 全局开关，false 时所有日志都不会输出 */
        var enabled: Boolean = true

        /** 最低日志级别，低于此级别的日志被丢弃，默认 Info */
        var level: Int = Level.I

        /** 是否在日志中输出当前线程名，默认关闭 */
        var printThread: Boolean = false

        /**
         * 日志输出器，默认输出到 Android Logcat。
         * 可替换为自定义实现（如写文件、发送到远程服务器等）。
         */
        var printer: Printer = Printer { level, tag, message, throwable ->
            if (throwable != null) {
                when (level) {
                    Level.V -> Log.v(tag, message.toString(), throwable)
                    Level.D -> Log.d(tag, message.toString(), throwable)
                    Level.I -> Log.i(tag, message.toString(), throwable)
                    Level.W -> Log.w(tag, message.toString(), throwable)
                    Level.E -> Log.e(tag, message.toString(), throwable)
                }
            } else {
                when (level) {
                    Level.V -> Log.v(tag, message.toString())
                    Level.D -> Log.d(tag, message.toString())
                    Level.I -> Log.i(tag, message.toString())
                    Level.W -> Log.w(tag, message.toString())
                    Level.E -> Log.e(tag, message.toString())
                }
            }
        }

        fun create(tag: String) = Logger(tag)
    }

    // ---- Verbose 级别 ----

    fun v(message: CharSequence, throwable: Throwable? = null) {
        if (enabled && Level.V >= level) {
            printer.print(Level.V, getTag(), message, throwable)
        }
    }

    /** 惰性版本：仅在 V 级别满足时才调用 lambda 构造消息 */
    fun v(throwable: Throwable?, function: () -> CharSequence) {
        if (enabled && Level.V >= level) {
            printer.print(Level.V, getTag(), function(), throwable)
        }
    }

    // ---- Debug 级别 ----

    fun d(message: CharSequence, throwable: Throwable? = null) {
        if (enabled && Level.D >= level) {
            printer.print(Level.D, getTag(), message, throwable)
        }
    }

    fun d(throwable: Throwable?, function: () -> CharSequence) {
        if (enabled && Level.D >= level) {
            printer.print(Level.D, getTag(), function(), throwable)
        }
    }

    // ---- Info 级别 ----

    fun i(message: CharSequence, throwable: Throwable? = null) {
        if (enabled && Level.I >= level) {
            printer.print(Level.I, getTag(), message, throwable)
        }
    }

    fun i(throwable: Throwable?, function: () -> CharSequence) {
        if (enabled && Level.I >= level) {
            printer.print(Level.I, getTag(), function(), throwable)
        }
    }

    // ---- Warning 级别 ----

    fun w(message: CharSequence, throwable: Throwable? = null) {
        if (enabled && Level.W >= level) {
            printer.print(Level.W, getTag(), message, throwable)
        }
    }

    fun w(throwable: Throwable?, function: () -> CharSequence) {
        if (enabled && Level.W >= level) {
            printer.print(Level.W, getTag(), function(), throwable)
        }
    }

    // ---- Error 级别 ----

    fun e(message: CharSequence, throwable: Throwable? = null) {
        if (enabled && Level.E >= level) {
            printer.print(Level.E, getTag(), message, throwable)
        }
    }

    fun e(throwable: Throwable?, function: () -> CharSequence) {
        if (enabled && Level.E >= level) {
            printer.print(Level.E, getTag(), function(), throwable)
        }
    }

    /**
     * 生成最终的 logcat 标签。
     * 格式：DLNA_ + 自定义tag + [线程名]（可选）
     */
    private fun getTag(): String {
        return prefixTag + tag + (if (printThread) "[${Thread.currentThread().name}]" else "")
    }

    /**
     * 日志输出器函数接口（SAM 接口）。
     * 实现此接口可自定义日志的输出目的地。
     */
    fun interface Printer {
        fun print(level: Int, tag: String, message: CharSequence, throwable: Throwable?)
    }
}
