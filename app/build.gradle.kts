import java.util.Properties

plugins {
    id("com.android.application")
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

val appVersionName = providers.gradleProperty("appVersionName")
    .orElse("0.3.1")
    .get()
val appVersionCode = providers.gradleProperty("appVersionCode")
    .orElse("31")
    .get()
    .toInt()

android {
    namespace = "io.tesoro.telemetrydisabler"
    compileSdk = 37
    buildToolsVersion = "37.0.0"

    defaultConfig {
        applicationId = "io.tesoro.telemetrydisabler"
        minSdk = 28
        targetSdk = 36
        versionCode = appVersionCode
        versionName = appVersionName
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

    implementation("io.github.libxposed:service:102.0.0")
    compileOnly("io.github.libxposed:api:102.0.0")

}
