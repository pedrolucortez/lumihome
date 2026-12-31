import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.ksp)
    alias(libs.plugins.hilt)
}

if (file("google-services.json").exists()) {
    apply(plugin = "com.google.gms.google-services")
}

val dotEnv: Map<String, String> = run {
    val envFile = rootProject.file(".env")
    if (!envFile.exists()) return@run emptyMap()
    envFile.readLines()
        .map { it.trim() }
        .filter { it.isNotEmpty() && !it.startsWith("#") && '=' in it }
        .associate { line ->
            val key = line.substringBefore('=').trim()
            val rawVal = line.substringAfter('=').trim().removeSurrounding("\"").removeSurrounding("'")
            key to rawVal
        }
}

fun escapeBuildConfig(value: String): String =
    value.replace("\\", "\\\\").replace("\"", "\\\"")

android {
    namespace = "com.personalcontrol.center"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.personalcontrol.center"
        minSdk = 31
        targetSdk = 36
        versionCode = (project.findProperty("appVersionCode") as? String)?.toIntOrNull() ?: 11
        versionName = (project.findProperty("appVersionName") as? String) ?: "1.0.11"

        buildConfigField("String", "OTA_S3_ENDPOINT", "\"${escapeBuildConfig(dotEnv["S3_ENDPOINT"].orEmpty())}\"")
        buildConfigField("String", "OTA_S3_REGION", "\"${escapeBuildConfig(dotEnv["S3_REGION"].orEmpty().ifBlank { "us-east-1" })}\"")
        buildConfigField("String", "OTA_S3_BUCKET", "\"${escapeBuildConfig(dotEnv["S3_BUCKET"].orEmpty())}\"")
        buildConfigField("String", "OTA_S3_PREFIX", "\"${escapeBuildConfig(dotEnv["S3_PREFIX"].orEmpty())}\"")
        // Read-only credentials only — NEVER embed S3_WRITE_* keys in the APK.
        buildConfigField("String", "OTA_S3_ACCESS_KEY", "\"${escapeBuildConfig(dotEnv["S3_READ_ACCESS_KEY_ID"].orEmpty())}\"")
        buildConfigField("String", "OTA_S3_SECRET_KEY", "\"${escapeBuildConfig(dotEnv["S3_READ_SECRET_ACCESS_KEY"].orEmpty())}\"")

        // Gate API configuration from .env
        buildConfigField("String", "GATE_API_URL", "\"${escapeBuildConfig(dotEnv["GATE_API_URL"].orEmpty())}\"")
        buildConfigField("String", "GATE_API_TOKEN", "\"${escapeBuildConfig(dotEnv["GATE_API_TOKEN"].orEmpty())}\"")
        buildConfigField("String", "GATE_API_METHOD", "\"${escapeBuildConfig(dotEnv["GATE_API_METHOD"].orEmpty().ifBlank { "POST" })}\"")
        buildConfigField("String", "GATE_API_AUTH_HEADER", "\"${escapeBuildConfig(dotEnv["GATE_API_AUTH_HEADER"].orEmpty().ifBlank { "Authorization" })}\"")
        buildConfigField("String", "GATE_API_AUTH_PREFIX", "\"${escapeBuildConfig(dotEnv["GATE_API_AUTH_PREFIX"] ?: "Bearer")}\"")
        buildConfigField("String", "GATE_API_BODY", "\"${escapeBuildConfig(dotEnv["GATE_API_BODY"].orEmpty())}\"")

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            signingConfig = signingConfigs.getByName("debug")
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlin {
        compilerOptions {
            jvmTarget.set(JvmTarget.JVM_17)
        }
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
}

ksp {
    arg("room.schemaLocation", "$projectDir/schemas")
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.androidx.browser)

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons.extended)
    implementation(libs.androidx.compose.material3.window.size)

    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.kotlinx.serialization.json)

    implementation(libs.ktor.client.core)
    implementation(libs.ktor.client.okhttp)
    implementation(libs.ktor.client.content.negotiation)
    implementation(libs.ktor.serialization.kotlinx.json)
    implementation(libs.ktor.client.logging)

    implementation(libs.room.runtime)
    implementation(libs.room.ktx)
    ksp(libs.room.compiler)

    implementation(libs.datastore.preferences)

    implementation(libs.hilt.android)
    ksp(libs.hilt.compiler)
    implementation(libs.androidx.hilt.navigation.compose)
    implementation(libs.androidx.hilt.work)
    ksp(libs.androidx.hilt.compiler)

    implementation(libs.work.runtime.ktx)

    implementation(platform(libs.firebase.bom))
    implementation(libs.firebase.messaging)

    implementation(libs.media3.exoplayer)
    implementation("androidx.media3:media3-exoplayer-rtsp:1.7.1")
    implementation("androidx.media3:media3-exoplayer-hls:1.7.1")
    implementation(libs.media3.common)

    implementation(libs.coil.compose)
    implementation(libs.coil.network.okhttp)

    testImplementation(libs.junit)
    testImplementation(libs.mockk)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.turbine)

    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.test.ext.junit)
    androidTestImplementation(libs.androidx.espresso.core)

    debugImplementation(libs.androidx.compose.ui.tooling)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
}
