// CI（GitHub Actions）访问阿里云镜像可能 502：设 YUNX_USE_MIRROR=false 时跳过国内镜像直接走官方源
pluginManagement {
    repositories {
        if (System.getenv("YUNX_USE_MIRROR") != "false") {
            // 国内镜像优先（本机无法直连 dl.google.com）
            maven("https://maven.aliyun.com/repository/gradle-plugin")
            maven("https://maven.aliyun.com/repository/google")
            maven("https://maven.aliyun.com/repository/central")
        }
        gradlePluginPortal()
        mavenCentral()
        google()
    }
}

dependencyResolutionManagement {
    repositories {
        if (System.getenv("YUNX_USE_MIRROR") != "false") {
            maven("https://maven.aliyun.com/repository/google")
            maven("https://maven.aliyun.com/repository/central")
        }
        mavenCentral()
        google()
    }
}

rootProject.name = "YunX-Desktop"
include(":desktop")
