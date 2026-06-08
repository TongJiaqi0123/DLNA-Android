package com.dlna.android

import android.app.Application
import dagger.hilt.android.HiltAndroidApp

/**
 * 应用入口类。
 *
 * @HiltAndroidApp 注解触发 Hilt 的代码生成，创建依赖注入的容器。
 * 整个应用的生命周期内，Hilt 容器负责管理和注入所有标记了 @Inject 的依赖。
 */
@HiltAndroidApp
class DlnaAndroidApp : Application()
