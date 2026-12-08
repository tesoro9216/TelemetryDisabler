import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

val signingProperties = Properties().apply {
    val file = rootProject.file("signing.properties")
    if (file.isFile) {
        file.inputStream().use { load(it) }
    }
}

fun signingValue(propertyName: String, environmentName: String): String? =
    signingProperties.getProperty(propertyName)?.takeIf { it.isNotBlank() }
        ?: System.getenv(environmentName)?.takeIf { it.isNotBlank() }

val storeFileValue = signingValue("storeFile", "STORE_FILE")
val storePasswordValue = signingValue("storePassword", "STORE_PASSWORD")
val keyAliasValue = signingValue("keyAlias", "KEY_ALIAS")
val keyPasswordValue = signingValue("keyPassword", "KEY_PASSWORD")
val hasCustomSigning = listOf(
    storeFileValue,
    storePasswordValue,
    keyAliasValue,
    keyPasswordValue
).all { !it.isNullOrBlank() }

android {
    namespace = "io.tesoro.telemetrydisabler"
    compileSdk = 36
    buildToolsVersion = "36.0.0"

    defaultConfig {
        applicationId = "io.tesoro.telemetrydisabler"
        minSdk = 28
        targetSdk = 34
        versionCode = 10
        versionName = "0.1.0"
    }

    signingConfigs {
        if (hasCustomSigning) {
            create("tesoro") {
                storeFile = rootProject.file(storeFileValue!!)
                storePassword = storePasswordValue
                keyAlias = keyAliasValue
                keyPassword = keyPasswordValue
                enableV1Signing = false
                enableV2Signing = false
                enableV3Signing = true
                enableV4Signing = false
            }
        }
    }

    buildTypes {
        val selectedSigning = signingConfigs.findByName("tesoro")
            ?: signingConfigs.getByName("debug")

        debug {
            signingConfig = selectedSigning
        }

        release {
            signingConfig = selectedSigning
            isMinifyEnabled = false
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

    kotlinOptions {
        jvmTarget = "17"
    }

    buildFeatures {
        viewBinding = true
    }

    packaging {
        resources {
            merges += "META-INF/xposed/*"
        }
    }

    lint {
        abortOnError = false
    }
}

dependencies {
    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.appcompat:appcompat:1.7.0")
    implementation("com.google.android.material:material:1.12.0")
    implementation("androidx.fragment:fragment-ktx:1.8.5")
    implementation("androidx.recyclerview:recyclerview:1.3.2")

    implementation("io.github.libxposed:service:101.0.0")
    compileOnly("io.github.libxposed:api:101.0.0")

}
