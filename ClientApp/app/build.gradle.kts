import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    // 自动读取并使用 version.properties 中的版本信息
    val versionFile = rootProject.file("../version.properties")
    if (!versionFile.exists()) {
        versionFile.writeText("VERSION_CODE=1\nVERSION_NAME=1.0")
    }
    val props = Properties()
    versionFile.inputStream().use { props.load(it) }
    val code = props.getProperty("VERSION_CODE")?.toIntOrNull() ?: 1
    val name = props.getProperty("VERSION_NAME") ?: "1.0"

    defaultConfig {
        versionCode = code
        versionName = name
        applicationId = "com.location.client"
        minSdk = 29
        targetSdk = 34
    }

    namespace = "com.location.client"
    compileSdk = 34

    buildTypes {
        release {
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_1_8
        targetCompatibility = JavaVersion.VERSION_1_8
    }

    kotlinOptions {
        jvmTarget = "1.8"
    }
}

android.applicationVariants.all {
    val buildType = buildType.name
    val versionName = android.defaultConfig.versionName
    outputs.all {
        val output = this as com.android.build.gradle.internal.api.BaseVariantOutputImpl
        val apkName = "定位客户端_v${versionName}_${buildType}.apk"
        output.outputFileName = apkName
    }
}

dependencies {
    // AndroidX Core
    implementation("androidx.core:core-ktx:1.12.0")
    implementation("androidx.appcompat:appcompat:1.6.1")
    implementation("com.google.android.material:material:1.11.0")
    implementation("androidx.constraintlayout:constraintlayout:2.1.4")

    // Lifecycle
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.7.0")
    implementation("androidx.lifecycle:lifecycle-viewmodel-ktx:2.7.0")

    // Coroutines
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.7.3")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-core:1.7.3")

    // MQTT - Paho Android
    implementation("org.eclipse.paho:org.eclipse.paho.client.mqttv3:1.2.5")
    implementation("org.eclipse.paho:org.eclipse.paho.android.service:1.1.1")

    // Google Play Services Location
    implementation("com.google.android.gms:play-services-location:21.1.0")

    // JSON
    implementation("com.google.code.gson:gson:2.10.1")

    // Testing
    testImplementation("junit:junit:4.13.2")
    androidTestImplementation("androidx.test.ext:junit:1.5")
    androidTestImplementation("androidx.test.espresso:espresso-core:3.5.1")
}

// 版本自增任务（与 ControlApp 相同）

tasks.register("bumpVersion") {
    doLast {
        val versionFile = rootProject.file("../version.properties")
        val props = Properties()
        versionFile.inputStream().use { props.load(it) }
        val currentCode = props.getProperty("VERSION_CODE")?.toIntOrNull() ?: 1
        val currentName = props.getProperty("VERSION_NAME") ?: "1.0"
        val newCode = currentCode + 1
        val nameParts = currentName.split(".")
        val major = nameParts.getOrNull(0) ?: "1"
        val minor = (nameParts.getOrNull(1)?.toIntOrNull() ?: 0) + 1
        val newName = "$major.$minor"
        versionFile.writeText("VERSION_CODE=$newCode\nVERSION_NAME=$newName")
        println("Version bumped to $newName ($newCode)")
    }
}

// 在 assembleDebug 完成后自动执行自增
gradle.projectsEvaluated {
    tasks.named("assembleDebug") {
        finalizedBy("bumpVersion")
    }
}
