import com.android.build.api.variant.FilterConfiguration
import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

val versionFile = rootProject.file("version.json")
val (appVersionName, appVersionCode) = if (versionFile.exists()) {
    val text = versionFile.readText()
    val vMatch = Regex("\"version\"\\s*:\\s*\"([^\"]+)\"").find(text)?.groupValues?.get(1) ?: "0.0.1"
    val cMatch = Regex("\"versionCode\"\\s*:\\s*(\\d+)").find(text)?.groupValues?.get(1)?.toIntOrNull() ?: 1
    vMatch to cMatch
} else {
    "0.0.1" to 1
}

fun resolveReleaseSigningProperties(): Properties {
    val props = Properties()
    val candidates = listOf(
        rootProject.file("keystore/keystore.properties"),
        rootProject.file("keystore.properties")
    )
    for (candidate in candidates) {
        if (candidate.exists()) {
            candidate.inputStream().use { props.load(it) }
            break
        }
    }
    (System.getenv("RELEASE_STORE_FILE") ?: System.getenv("ANDROID_KEYSTORE_PATH"))
        ?.takeIf { it.isNotBlank() }?.let { props["storeFile"] = it }
    (System.getenv("RELEASE_STORE_PASSWORD") ?: System.getenv("ANDROID_KEYSTORE_PASSWORD"))
        ?.takeIf { it.isNotBlank() }?.let { props["storePassword"] = it }
    (System.getenv("RELEASE_KEY_ALIAS") ?: System.getenv("ANDROID_KEY_ALIAS"))
        ?.takeIf { it.isNotBlank() }?.let { props["keyAlias"] = it }
    (System.getenv("RELEASE_KEY_PASSWORD") ?: System.getenv("ANDROID_KEY_PASSWORD"))
        ?.takeIf { it.isNotBlank() }?.let { props["keyPassword"] = it }
    return props
}

val releaseSigningProps = resolveReleaseSigningProperties()
val releaseStoreFilePath = releaseSigningProps.getProperty("storeFile")?.trim().orEmpty()
val releaseStoreFile = if (releaseStoreFilePath.isNotEmpty()) rootProject.file(releaseStoreFilePath) else null
val releaseStorePassword = releaseSigningProps.getProperty("storePassword")?.trim().orEmpty()
val releaseKeyAlias = releaseSigningProps.getProperty("keyAlias")?.trim().orEmpty()
val releaseKeyPassword = releaseSigningProps.getProperty("keyPassword")?.trim().orEmpty()
val hasCompleteReleaseSigning = releaseStoreFile != null &&
    releaseStoreFile.exists() &&
    releaseStorePassword.isNotEmpty() &&
    releaseKeyAlias.isNotEmpty() &&
    releaseKeyPassword.isNotEmpty()

val allowUnsignedRelease = providers.gradleProperty("allowUnsignedRelease")
    .map { it.toBoolean() }
    .orElse(false)
    .get()

android {
    namespace = "io.github.frank94chan.androidhidemulator"
    compileSdk {
        version = release(37) {
            minorApiLevel = 1
        }
    }

    defaultConfig {
        applicationId = "io.github.frank94chan.androidhidemulator"
        minSdk = 28
        targetSdk = 37
        versionCode = appVersionCode
        versionName = appVersionName

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        vectorDrawables {
            useSupportLibrary = true
        }
    }

    splits {
        abi {
            isEnable = true
            reset()
            include("arm64-v8a", "armeabi-v7a", "x86_64")
            isUniversalApk = true
        }
    }

    signingConfigs {
        create("release") {
            if (hasCompleteReleaseSigning) {
                storeFile = releaseStoreFile
                storePassword = releaseStorePassword
                keyAlias = releaseKeyAlias
                keyPassword = releaseKeyPassword
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            signingConfig = if (hasCompleteReleaseSigning) {
                signingConfigs.getByName("release")
            } else {
                null
            }
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
        debug {
            applicationIdSuffix = ".debug"
            isDebuggable = true
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
    }

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }

    testOptions {
        unitTests.isReturnDefaultValues = true
        unitTests.all {
            it.useJUnitPlatform()
        }
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_17)
    }
}

val releaseAbiVersionOffsets = mapOf(
    "armeabi-v7a" to 1,
    "arm64-v8a" to 2,
    "x86_64" to 4
)

androidComponents {
    onVariants(selector().withBuildType("release")) { variant ->
        variant.outputs.forEach { output ->
            val abi = output.filters
                .find { it.filterType == FilterConfiguration.FilterType.ABI }
                ?.identifier
            val offset = if (abi == null) 0 else (releaseAbiVersionOffsets[abi] ?: 9)
            output.versionCode.set(appVersionCode * 10 + offset)
        }
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.activity.compose)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.ui)
    implementation(libs.androidx.ui.graphics)
    implementation(libs.androidx.ui.tooling.preview)
    implementation(libs.androidx.material3)
    implementation(libs.kotlinx.coroutines.core)
    implementation(libs.kotlinx.coroutines.android)

    debugImplementation(libs.androidx.ui.tooling)
    testImplementation(platform(libs.junit.bom))
    testImplementation(libs.junit.jupiter)
    testRuntimeOnly(libs.junit.platform.launcher)
}

val verifyReleaseSigningConfig = tasks.register("verifyReleaseSigningConfig") {
    group = "verification"
    description = "Fails release builds cleanly if release keystore or credentials are missing"
    doLast {
        if (!hasCompleteReleaseSigning && !allowUnsignedRelease) {
            throw GradleException(
                "Missing valid Release signing configuration. Provide keystore/keystore.properties " +
                    "or RELEASE_STORE_FILE / RELEASE_STORE_PASSWORD / RELEASE_KEY_ALIAS / RELEASE_KEY_PASSWORD " +
                    "(or ANDROID_KEYSTORE_* env vars). Pass -PallowUnsignedRelease=true only for unsigned verification."
            )
        }
    }
}

tasks.matching {
    it.name.contains("Release", ignoreCase = false) &&
        (it.name.startsWith("assemble") || it.name.startsWith("bundle") || it.name.startsWith("package") || it.name.startsWith("sign"))
}.configureEach {
    dependsOn(verifyReleaseSigningConfig)
}
