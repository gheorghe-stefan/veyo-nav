import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
}

val localProps = Properties().apply {
    val file = rootProject.file("local.properties")
    if (file.exists()) {
        file.inputStream().use { load(it) }
    }
}

fun escapeBuildConfigString(value: String): String =
    value.replace("\\", "\\\\").replace("\"", "\\\"")

val defaultTomTomKey = escapeBuildConfigString(localProps.getProperty("veyo.tomtom.apiKey", "").trim())
val defaultMapTilerKey = escapeBuildConfigString(localProps.getProperty("veyo.maptiler.apiKey", "").trim())

val signingStorePath = (System.getenv("VEYO_KEYSTORE_PATH") ?: localProps.getProperty("veyo.keystore.path", "")).trim()
val signingStorePassword = (System.getenv("VEYO_KEYSTORE_PASSWORD") ?: localProps.getProperty("veyo.keystore.password", "")).trim()
val signingKeyAlias = (System.getenv("VEYO_KEY_ALIAS") ?: localProps.getProperty("veyo.key.alias", "")).trim()
val signingKeyPassword = (System.getenv("VEYO_KEY_PASSWORD") ?: localProps.getProperty("veyo.key.password", "")).trim()
val hasVeyoSigningKey = signingStorePath.isNotBlank() &&
    file(signingStorePath).exists() &&
    signingStorePassword.isNotBlank() &&
    signingKeyAlias.isNotBlank() &&
    signingKeyPassword.isNotBlank()

android {
    namespace = "com.veyo.nav"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.veyo.nav"
        minSdk = 26
        targetSdk = 35
        versionCode = 100
        versionName = "1.0.0"
        buildConfigField("String", "DEFAULT_TOMTOM_API_KEY", "\"$defaultTomTomKey\"")
        buildConfigField("String", "DEFAULT_MAPTILER_API_KEY", "\"$defaultMapTilerKey\"")
        ndk {
            abiFilters += listOf("arm64-v8a")
        }
    }

    signingConfigs {
        if (hasVeyoSigningKey) {
            create("veyoRelease") {
                storeFile = file(signingStorePath)
                storePassword = signingStorePassword
                keyAlias = signingKeyAlias
                keyPassword = signingKeyPassword
            }
        }
    }

    packaging {
        jniLibs {
            useLegacyPackaging = false
        }
    }

    buildTypes {
        debug {
            if (hasVeyoSigningKey) {
                signingConfig = signingConfigs.getByName("veyoRelease")
            }
        }
        release {
            isMinifyEnabled = false
            if (hasVeyoSigningKey) {
                signingConfig = signingConfigs.getByName("veyoRelease")
            }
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
        compose = true
        buildConfig = true
    }

    testOptions {
        unitTests.all {
            it.useJUnitPlatform()
        }
    }
}

dependencies {
    implementation(project(":domain"))
    implementation(project(":data"))
    implementation(project(":native-core"))

    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons)
    implementation(libs.androidx.graphics.path)
    implementation(libs.maplibre.android.sdk)
    implementation(libs.valhalla.mobile)
    implementation(libs.androidx.car.app)
    implementation(libs.androidx.car.app.projected)

    testImplementation(libs.junit.jupiter.api)
    testRuntimeOnly(libs.junit.jupiter.engine)
    testRuntimeOnly(libs.junit.platform.launcher)
    testImplementation(libs.kotlinx.coroutines.test)
}
