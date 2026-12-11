import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import org.gradle.api.DefaultTask
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.tasks.InputDirectory
import org.gradle.api.tasks.Optional
import org.gradle.api.tasks.TaskAction

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.ksp)
}

android {
    namespace = "com.example.linkloom"
    compileSdk {
        version = release(37)
    }

    defaultConfig {
        applicationId = "com.example.linkloom"
        // 任务目标用户多在 Android 13~15 真机上使用，36 会导致只有 Android 16+ 才能安装
        minSdk = 26
        targetSdk = 37
        versionCode = 1
        versionName = "1.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    buildTypes {
        release {
            optimization {
                enable = true
                packageScope = setOf("androidx.**", "kotlin.**", "kotlinx.**")
            }
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    buildFeatures {
        compose = true
    }
}

dependencies {
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons.core)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)

    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    ksp(libs.androidx.room.compiler)

    testImplementation(libs.junit)
    // Android 的 org.json 在 JVM 单测里是空实现，这里换成真实实现以便测试备份编解码
    testImplementation(libs.org.json)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.junit)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
    debugImplementation(libs.androidx.compose.ui.tooling)
}

// ---------- 带时间戳的 APK 副本 ----------
// 每次 assembleDebug 结束后，额外复制一份 `LinkLoom-debug-<时间戳>.apk`，
// 这样在文件管理器里一眼就能挑出最新的包发到手机。
//
// 用独立 Task 类而不是 doLast 闭包：闭包会捕获脚本对象，
// 开启 configuration cache 后会因无法序列化而构建失败。

abstract class StampApkTask : DefaultTask() {

    @get:InputDirectory
    @get:Optional
    abstract val apkDir: DirectoryProperty

    @TaskAction
    fun stamp() {
        val dir = apkDir.orNull?.asFile ?: return
        val apk = dir.resolve("app-debug.apk")
        if (!apk.exists()) {
            logger.warn("未找到 app-debug.apk，跳过")
            return
        }
        val stamp = SimpleDateFormat("yyyyMMdd-HHmmss", Locale.CHINA).format(Date())
        val target = dir.resolve("LinkLoom-debug-$stamp.apk")
        apk.copyTo(target, overwrite = true)
        logger.lifecycle("已生成带时间戳的安装包：${target.absolutePath}")
    }
}

val stampDebugApk = tasks.register<StampApkTask>("stampDebugApk") {
    group = "build"
    description = "为 Debug APK 生成一份带时间戳的副本"
    apkDir.set(layout.buildDirectory.dir("outputs/apk/debug"))
}

tasks.matching { it.name == "assembleDebug" }.configureEach {
    finalizedBy(stampDebugApk)
}

