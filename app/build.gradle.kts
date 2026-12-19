// 👉 把 import 放最顶部！！！
import java.util.Properties
import java.io.FileInputStream

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("com.google.devtools.ksp")
}

// 从 local.properties 读取高德地图 API Key
val localProps = Properties()
val localPropsFile = rootProject.file("local.properties")
if (localPropsFile.exists()) {
    FileInputStream(localPropsFile).use {
        localProps.load(it)
    }
}

android {
    namespace = "com.mockloc"
    compileSdk = 36

    // 签名配置：从 local.properties 读取，避免密钥信息提交到版本控制
    signingConfigs {
        create("release") {
            val storeFilePath = localProps.getProperty("RELEASE_STORE_FILE", "")
            val storePwd = localProps.getProperty("RELEASE_STORE_PASSWORD", "")
            val keyAliasName = localProps.getProperty("RELEASE_KEY_ALIAS", "")
            val keyPwd = localProps.getProperty("RELEASE_KEY_PASSWORD", "")

            if (storeFilePath.isNotEmpty()) {
                try {
                    storeFile = file(storeFilePath)
                    storePassword = storePwd
                    keyAlias = keyAliasName
                    keyPassword = keyPwd
                } catch (e: Exception) {
                    // 如果密钥文件不存在，记录警告但不中断构建
                    println("Warning: Release signing config failed - ${e.message}")
                }
            }
        }
    }

    defaultConfig {
        applicationId = "com.mockloc"
        minSdk = 29
        targetSdk = 36
        versionCode = 11
        versionName = "1.7.0"  // 依赖注入优化 + 代码质量提升

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"

        // 高德地图 Key
        val amapKey = localProps.getProperty("AMAP_API_KEY", "")
        manifestPlaceholders["AMAP_KEY"] = amapKey
        buildConfigField("String", "AMAP_API_KEY", "\"$amapKey\"")
        
        // ✅ Room schema 导出目录配置
        javaCompileOptions {
            annotationProcessorOptions {
                arguments += mapOf(
                    "room.schemaLocation" to "$projectDir/schemas"
                )
            }
        }
    }

    buildTypes {
        release {
            // ⚠️ 暂时禁用代码混淆，高德地图 SDK 在混淆后可能出现兼容性问题
            // TODO: 待高德地图 SDK 升级或找到更完善的 ProGuard 规则后启用
            isMinifyEnabled = false
            
            // ⚠️ 资源压缩需要代码混淆同时启用，因此暂时禁用
            // 参考：https://developer.android.com/studio/build/shrink-code#shrink-resources
            isShrinkResources = false
            
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
            
            // ✅ 使用 Release 签名配置
            signingConfig = signingConfigs.getByName("release")
            
            // ⚠️ 禁用 Lint 检查以避免 Metaspace 内存不足问题
            lint {
                checkReleaseBuilds = false
            }
        }
        debug {
            isMinifyEnabled = false
            isShrinkResources = false
            // Debug 版本始终使用 debug 签名
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
    }

    buildFeatures {
        viewBinding = true
        buildConfig = true
    }

    packaging {
        jniLibs {
            pickFirsts += setOf("lib/*/libAMapSDKMAP.so", "lib/*/libAMapSDKLOC.so")
        }
        resources {
            excludes += setOf("META-INF/DEPENDENCIES")
        }
    }
}

dependencies {
    // AndroidX Core
    implementation("androidx.core:core-ktx:1.17.0")
    implementation("androidx.appcompat:appcompat:1.7.1")
    implementation("androidx.activity:activity-ktx:1.11.0")
    implementation("androidx.fragment:fragment-ktx:1.8.6")

    // Material Design 3
    implementation("com.google.android.material:material:1.12.0")

    // Dynamic Animation (Spring Animation)
    implementation("androidx.dynamicanimation:dynamicanimation:1.0.0")

    // ConstraintLayout
    implementation("androidx.constraintlayout:constraintlayout:2.2.1")

    // Lifecycle
    implementation("androidx.lifecycle:lifecycle-viewmodel-ktx:2.8.7")
    implementation("androidx.lifecycle:lifecycle-livedata-ktx:2.8.7")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.7")
    implementation("androidx.lifecycle:lifecycle-process:2.8.7")

    // Koin DI
    implementation("io.insert-koin:koin-android:3.5.6")

    // Room Database
    val roomVersion = "2.7.0"
    implementation("androidx.room:room-runtime:$roomVersion")
    implementation("androidx.room:room-ktx:$roomVersion")
    ksp("androidx.room:room-compiler:$roomVersion")

    // Coroutines
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.10.2")

    // 高德地图 SDK（锁定版本以确保构建稳定性）
    implementation("com.amap.api:3dmap-location-search:11.1.001_loc11.1.001_sea9.7.4")

    // Timber
    implementation("com.jakewharton.timber:timber:5.0.1")

    // OkHttp - 网络请求
    implementation("com.squareup.okhttp3:okhttp:4.12.0")
    
    // Gson - JSON解析
    implementation("com.google.code.gson:gson:2.11.0")

    // LeakCanary - 内存泄漏检测 (仅debug版本)
    debugImplementation("com.squareup.leakcanary:leakcanary-android:2.14")

    // Testing
    testImplementation("junit:junit:4.13.2")
    androidTestImplementation("androidx.test.ext:junit:1.2.1")
    androidTestImplementation("androidx.test.espresso:espresso-core:3.6.1")
}