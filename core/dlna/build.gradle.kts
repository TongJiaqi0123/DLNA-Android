plugins {
    id("com.android.library")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "com.android.cast.dlna.core"
    compileSdk = 34

    defaultConfig {
        minSdk = 26
        targetSdk = 34
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
}

dependencies {
    // Cling 库
    api("org.fourthline.cling:cling-core:2.1.1")
    api("org.fourthline.cling:cling-support:2.1.1")
    // Servlet
    api("javax.servlet:javax.servlet-api:3.1.0")
    // Jetty（cling 内置 HTTP 服务器）
    api("org.eclipse.jetty:jetty-server:8.1.21.v20160908")
    api("org.eclipse.jetty:jetty-servlet:8.1.21.v20160908")
    api("org.eclipse.jetty:jetty-client:8.1.21.v20160908")
    // NanoHTTPD
    api("org.nanohttpd:nanohttpd:2.3.1")
}
